package com.eddyizm.tempus.upnp

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import androidx.mediarouter.media.MediaRouterParams
import com.eddyizm.tempus.App
import com.eddyizm.tempus.output.PlaybackOutput
import com.eddyizm.tempus.util.Preferences

@UnstableApi
class UpnpOutput(
    private val context: Context,
    private val initializePlayerListener: (Player) -> Unit,
) : PlaybackOutput {

    // False only while the phone or Bluetooth is picked in the system output switcher, which keeps the music playing.
    override var pausesPhoneOnDrop = true
        private set

    override val carriesRepeatMode = true

    private var listener: PlaybackOutput.Listener? = null
    private var routesActive = false
    private var routeProvider: UpnpRouteProvider? = null
    private var upnpPlayer: UpnpPlayer? = null

    private val mainHandler = Handler(context.mainLooper)

    // Held, since AndroidX keeps only a weak reference and the callback added below would go with it. The system
    // then drops the renderers' routes, and the app takes itself to be back on the phone while the renderer plays.
    private val router by lazy { MediaRouter.getInstance(context) }

    private val switchListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Preferences.UPNP_ENABLED -> applySwitch()
            Preferences.IN_USE_SERVER_ADDRESS -> mainHandler.post {
                if (Preferences.isInUseServerAddressLocal()) upnpPlayer?.refreshStreamUrls()
            }
        }
    }

    /** Moves playback onto a renderer picked in the app or in the system output switcher. */
    private val selection = object : UpnpRouteProvider.SelectionListener {
        override fun onRendererSelected(device: UpnpDevice) {
            val player = UpnpPlayer(UpnpRoutes.controlPoint, device, context.mainLooper, context = context)
            upnpPlayer = player
            initializePlayerListener(player)
            player.addListener(volumeReporter)
            listener?.onConnected(this@UpnpOutput, player)
        }

        override fun onRendererUnselected(device: UpnpDevice, reason: Int) {
            val player = upnpPlayer
            if (player == null || player.device != device) return
            upnpPlayer = null
            UpnpRoutes.reportVolume(device, null, 0)
            pausesPhoneOnDrop = !handback.rendererLeft(player.playWhenReady, SystemClock.elapsedRealtime())
            listener?.onDropped(this@UpnpOutput, player, isSwitching(reason))
            pausesPhoneOnDrop = true
            player.release()
        }

        override fun onVolumeRequested(device: UpnpDevice, volume: Int) {
            upnpPlayer?.takeIf { it.device == device }?.setDeviceVolume(volume, 0)
        }

        override fun onVolumeAdjusted(device: UpnpDevice, delta: Int) {
            val player = upnpPlayer?.takeIf { it.device == device } ?: return
            if (player.isCommandAvailable(Player.COMMAND_GET_DEVICE_VOLUME)) {
                player.setDeviceVolume(player.deviceVolume + delta, 0)
            }
        }
    }

    // Unknown until the renderer's events settle, then the system switcher's slider follows the renderer.
    private val volumeReporter = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (!events.containsAny(
                    Player.EVENT_DEVICE_VOLUME_CHANGED,
                    Player.EVENT_DEVICE_INFO_CHANGED,
                    Player.EVENT_AVAILABLE_COMMANDS_CHANGED
                )
            ) return
            val upnp = player as? UpnpPlayer ?: return
            if (upnp !== upnpPlayer) return
            val known = upnp.isCommandAvailable(Player.COMMAND_GET_DEVICE_VOLUME)
            UpnpRoutes.reportVolume(upnp.device, if (known) upnp.deviceVolume else null, upnp.deviceInfo.maxVolume)
        }
    }

    private val handback = UpnpHandback()

    // The output switcher only exists from Android 11, and so does the transfer it reports a switch with.
    private val switchWatcher: UpnpSwitchWatcher? by lazy {
        if (Build.VERSION.SDK_INT >= 30) UpnpSwitchWatcher(context) { onSwitchedAway() } else null
    }

    private fun onSwitchedAway() {
        if (handback.switchedAway(SystemClock.elapsedRealtime())) listener?.onResumePhone(this)
    }

    // Registers the app's interest in UPnP routes with the system, which lists in its output switcher only
    // routes an app asked for. Passive, so it only keeps the request alive while nothing on screen lists devices.
    private val routeInterest = object : MediaRouter.Callback() {}

    override fun start(listener: PlaybackOutput.Listener) {
        this.listener = listener
        applySwitch()
        App.getInstance().preferences.registerOnSharedPreferenceChangeListener(switchListener)
    }

    override fun standDown(player: Player) {
        if (player === upnpPlayer) upnpPlayer = null
        (player as? UpnpPlayer)?.let { UpnpRoutes.reportVolume(it.device, null, 0) }
        player.release()
    }

    override fun release() {
        App.getInstance().preferences.unregisterOnSharedPreferenceChangeListener(switchListener)
        releaseRoutes()
    }

    private fun applySwitch() {
        when (UpnpRoutesGate.change(Preferences.isUpnpEnabled(), routesActive)) {
            UpnpRoutesGate.Change.REGISTER -> registerRoutes()
            UpnpRoutesGate.Change.RELEASE -> {
                upnpPlayer?.let { listener?.onDropped(this, it, false) }
                releaseRoutes()
            }
            UpnpRoutesGate.Change.NONE -> Unit
        }
    }

    // The system passes no reason on, but by the time it ends the renderer's session the app's own router has moved
    // to the device picked instead.
    private fun isSwitching(reason: Int): Boolean {
        if (reason == MediaRouter.UNSELECT_REASON_ROUTE_CHANGED) return true
        if (!UpnpRouteServices.throughSystem) return false
        val selected = router.selectedRoute
        return !selected.isSystemRoute && !selected.supportsControlCategory(UpnpRouteProvider.CATEGORY_UPNP)
    }

    private fun registerRoutes() {
        UpnpRouteProvider.countRounds(true)
        if (UpnpRouteServices.throughSystem) registerWithSystem() else registerInApp()
        routesActive = true
    }

    private fun registerInApp() {
        val provider = UpnpRouteProvider(context, UpnpRoutes.controlPoint)
        provider.selectionListener = selection
        router.addProvider(provider)
        routeProvider = provider
    }

    // The provider itself runs in UpnpRouteProviderService, bound by the system.
    private fun registerWithSystem() {
        UpnpRoutes.playback = selection
        // Tells the system the app can take playback back to the phone or Bluetooth, so picking one in the output
        // switcher is a transfer and not the end of the cast. The Cast SDK sets this too, the degoogled build has none.
        val params = router.routerParams
        if (params?.isTransferToLocalEnabled != true) {
            router.routerParams = (params?.let { MediaRouterParams.Builder(it) } ?: MediaRouterParams.Builder())
                .setTransferToLocalEnabled(true)
                .build()
        }
        router.addCallback(
            MediaRouteSelector.Builder().addControlCategory(UpnpRouteProvider.CATEGORY_UPNP).build(),
            routeInterest
        )
        if (Build.VERSION.SDK_INT >= 30) switchWatcher?.start()
    }

    private fun releaseRoutes() {
        if (routesActive) {
            UpnpRouteProvider.countRounds(false)
            if (UpnpRouteServices.throughSystem) releaseFromSystem()
        }
        routesActive = false
        routeProvider?.let { provider ->
            provider.selectionListener = null
            router.removeProvider(provider)
            provider.release()
        }
        routeProvider = null
        // Left playing on the renderer otherwise, with nothing left to control it.
        upnpPlayer?.release()
        upnpPlayer = null
    }

    private fun releaseFromSystem() {
        if (UpnpRoutes.playback === selection) UpnpRoutes.playback = null
        router.removeCallback(routeInterest)
        if (Build.VERSION.SDK_INT >= 30) switchWatcher?.stop()
        // Ends the system's session too, or its switcher keeps naming the renderer as the output.
        if (router.selectedRoute.supportsControlCategory(UpnpRouteProvider.CATEGORY_UPNP)) {
            router.unselect(MediaRouter.UNSELECT_REASON_STOPPED)
        }
    }
}
