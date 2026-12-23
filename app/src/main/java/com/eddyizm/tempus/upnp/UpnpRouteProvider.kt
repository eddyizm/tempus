package com.eddyizm.tempus.upnp

import android.content.Context
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.mediarouter.media.MediaRouteDescriptor
import androidx.mediarouter.media.MediaRouteDiscoveryRequest
import androidx.mediarouter.media.MediaRouteProvider
import androidx.mediarouter.media.MediaRouteProviderDescriptor
import androidx.mediarouter.media.MediaRouter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** [forSystem] is set when Android binds it for the output switcher, and left out for the app's own list. */
class UpnpRouteProvider(
    context: Context,
    private val controlPoint: UpnpControlPoint = UpnpControlPoint(),
    private val forSystem: Boolean = false
) : MediaRouteProvider(context) {

    // Both name the device, since the framework selects the new route before unselecting the old.
    interface SelectionListener {
        fun onRendererSelected(device: UpnpDevice)
        fun onRendererUnselected(device: UpnpDevice, reason: Int)

        /** False refuses the route, so the system picker does not show a cast nothing plays on. */
        fun acceptsSelection(): Boolean = true

        /** The volume slider of the system output switcher, in the range last given to [setRouteVolume]. */
        fun onVolumeRequested(device: UpnpDevice, volume: Int) {}

        fun onVolumeAdjusted(device: UpnpDevice, delta: Int) {}
    }

    private class Volume(val level: Int, val max: Int)

    var selectionListener: SelectionListener? = null

    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    // Replaced whole, never edited in place, or publish() throws ConcurrentModificationException.
    @Volatile private var devices: Map<String, UpnpDevice> = emptyMap()

    // Main thread. Only routes whose renderer reported a level, the others stay fixed.
    private var volumes: Map<String, Volume> = emptyMap()

    // Off publishes no routes and searches for none, whatever the system asks for.
    private var enabled = true
    private var request: MediaRouteDiscoveryRequest? = null

    // The casts Android runs through this provider, told about every change of the routes.
    private var routes: Map<String, MediaRouteDescriptor> = emptyMap()
    private val casts = LinkedHashSet<SystemCast>()

    @Volatile private var asked = false
    @Volatile private var scanning = false
    private var activeScan = false
    @Volatile private var scanInFlight = false

    private val rescan = object : Runnable {
        override fun run() {
            if (!scanning) return
            startScan()
            handler.postDelayed(this, if (activeScan) ACTIVE_INTERVAL_MS else PASSIVE_INTERVAL_MS)
        }
    }

    private fun startScan() {
        // The worker's queue is unbounded, so a tick posted while a scan runs builds a backlog.
        if (scanInFlight || worker.isShutdown) return
        scanInFlight = true
        worker.execute {
            try {
                scanOnce()
            } finally {
                scanInFlight = false
            }
        }
    }

    /** The executor thread is not a daemon and the owning service cycles often, leaking one per cycle. */
    fun release() {
        asked = false
        scanning = false
        handler.removeCallbacksAndMessages(null)
        worker.shutdown()
    }

    // Searches for an active request, which the devices sheet and the system output switcher make while they are open.
    // The media service's request behind the system switcher is passive and only keeps the system asking, so a cast
    // that is running searches for nothing. Before Android 14 the switcher does not make an active one, so there a
    // passive request searches once. Without that switcher only the open sheet asks, passive once AndroidX ends its
    // active scan after 30 seconds, and the search goes on at a slower pace.
    override fun onDiscoveryRequestChanged(request: MediaRouteDiscoveryRequest?) {
        this.request = request
        applyDiscovery()
    }

    /** Main thread, like [onDiscoveryRequestChanged]. */
    fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (!enabled) {
            devices = emptyMap()
            volumes = emptyMap()
            routes = emptyMap()
            setDescriptor(null)
        }
        applyDiscovery()
    }

    private fun applyDiscovery() {
        val request = request
        val newlyAsked = !asked
        asked = enabled && request?.selector?.hasControlCategory(CATEGORY_UPNP) == true
        val active = asked && request?.isActiveScan == true
        val wanted = active || (asked && !forSystem)
        if (asked && newlyAsked && !wanted && Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) startScan()
        if (wanted == scanning && active == activeScan) return
        scanning = wanted
        activeScan = active
        handler.removeCallbacks(rescan)
        if (wanted) handler.post(rescan)
    }

    private fun scanOnce() {
        repeat(ROUNDS_PER_SCAN) {
            if (!asked) return
            val found = try {
                controlPoint.discover()
            } catch (e: Exception) {
                Log.w(TAG, "discovery failed", e)
                handler.post(::roundLanded)
                return
            }

            // Never dropped on one empty scan, since SSDP is lossy and a device may answer past a round.
            if (found.isNotEmpty()) {
                devices = LinkedHashMap(devices).apply {
                    for (device in found) put(device.routeId, device)
                }
            }
            if (devices.isNotEmpty()) handler.post { if (enabled) publish() }
            handler.post(::roundLanded)
        }
    }

    /** Main thread. Null while the renderer has not reported a level, which leaves the slider out. */
    fun setRouteVolume(routeId: String, level: Int?, max: Int) {
        val updated = LinkedHashMap(volumes)
        if (level == null || max <= 0) updated.remove(routeId) else updated[routeId] = Volume(level.coerceIn(0, max), max)
        volumes = updated
        if (enabled && devices.isNotEmpty()) publish()
    }

    private fun roundLanded() {
        landed.update { it?.plus(1) }
    }

    private fun publish() {
        val published = LinkedHashMap<String, MediaRouteDescriptor>()
        for ((id, device) in devices) {
            val volume = volumes[id]
            val route = MediaRouteDescriptor.Builder(id, device.friendlyName.ifBlank { "UPnP renderer" })
                .setDescription(device.modelName.ifBlank { device.manufacturer })
                .addControlFilter(CONTROL_FILTER)
                .setPlaybackType(MediaRouter.RouteInfo.PLAYBACK_TYPE_REMOTE)
            // The system switcher draws a fixed route's slider empty, so it is variable once UpnpPlayer knows a level.
            if (volume != null) {
                route.setVolumeHandling(MediaRouter.RouteInfo.PLAYBACK_VOLUME_VARIABLE)
                    .setVolume(volume.level)
                    .setVolumeMax(volume.max)
            } else {
                route.setVolumeHandling(MediaRouter.RouteInfo.PLAYBACK_VOLUME_FIXED)
            }
            published[id] = route
                .setEnabled(true)
                // The system picker lists routes to any app asking for their category, so only Tempus may.
                .setVisibilityRestricted(setOf(context.packageName))
                .build()
        }
        routes = published
        setDescriptor(
            MediaRouteProviderDescriptor.Builder()
                .addRoutes(published.values)
                .setSupportsDynamicGroupRoute(forSystem)
                .build()
        )
        casts.forEach { it.announce() }
    }

    // The service is exported for the system, so another app could bind it and pick a renderer for Tempus.
    private fun isForeign(options: RouteControllerOptions): Boolean =
        options.clientPackageName.let { it.isNotEmpty() && it != context.packageName }

    override fun onCreateRouteController(routeId: String, options: RouteControllerOptions): RouteController? =
        if (isForeign(options)) null else onCreateRouteController(routeId)

    override fun onCreateDynamicGroupRouteController(
        initialMemberRouteId: String,
        routeControllerOptions: RouteControllerOptions
    ): DynamicGroupRouteController? {
        if (!forSystem || isForeign(routeControllerOptions)) return null
        if (!canPlayOn(initialMemberRouteId)) return null
        return SystemCast(initialMemberRouteId).also {
            casts += it
            it.announce()
        }
    }

    private fun canPlayOn(routeId: String): Boolean =
        routeId in routes && selectionListener?.acceptsSelection() != false

    /**
     * A cast Android runs, as a group that always holds one renderer. Android lists the other renderers in its switcher
     * only when the cast names them as places it can move to, which AndroidX offers for groups alone. AndroidX selects
     * and unselects the renderer itself through [onCreateRouteController], the new one before the old.
     */
    private inner class SystemCast(private var routeId: String) : DynamicGroupRouteController() {

        /** Android learns of the cast from this too, a plain route is only announced after the next search. */
        fun announce() {
            val current = routes[routeId] ?: return
            notifyDynamicRoutesChanged(
                MediaRouteDescriptor.Builder(current).setId(CAST_ID).build(),
                routes.map { (id, route) ->
                    val playing = id == routeId
                    DynamicRouteDescriptor.Builder(route)
                        .setSelectionState(
                            if (playing) DynamicRouteDescriptor.SELECTED else DynamicRouteDescriptor.UNSELECTED
                        )
                        .setIsTransferable(!playing)
                        .build()
                }
            )
        }

        override fun onUpdateMemberRoutes(routeIds: List<String>?) {
            val next = routeIds?.firstOrNull() ?: return
            if (next == routeId || !canPlayOn(next)) return
            routeId = next
            announce()
        }

        // One renderer at a time.
        override fun onAddMemberRoute(routeId: String) = Unit

        override fun onRemoveMemberRoute(routeId: String) = Unit

        override fun onSetVolume(volume: Int) {
            devices[routeId]?.let { selectionListener?.onVolumeRequested(it, volume) }
        }

        override fun onUpdateVolume(delta: Int) {
            devices[routeId]?.let { selectionListener?.onVolumeAdjusted(it, delta) }
        }

        override fun onRelease() {
            casts -= this
        }
    }

    override fun onCreateRouteController(routeId: String): RouteController? {
        val device = devices[routeId] ?: return null
        if (selectionListener?.acceptsSelection() == false) return null
        return object : RouteController() {
            override fun onSelect() {
                selectionListener?.onRendererSelected(device)
            }

            override fun onUnselect(reason: Int) {
                selectionListener?.onRendererUnselected(device, reason)
            }

            override fun onSetVolume(volume: Int) {
                selectionListener?.onVolumeRequested(device, volume)
            }

            override fun onUpdateVolume(delta: Int) {
                selectionListener?.onVolumeAdjusted(device, delta)
            }
        }
    }

    companion object {
        private const val TAG = "UpnpRouteProvider"

        const val CATEGORY_UPNP = "com.eddyizm.tempus.UPNP"

        private val CONTROL_FILTER = IntentFilter().apply { addCategory(CATEGORY_UPNP) }

        private const val CAST_ID = "upnp-cast"

        private const val ROUNDS_PER_SCAN = 3

        private val ACTIVE_INTERVAL_MS = TimeUnit.SECONDS.toMillis(10)

        private val PASSIVE_INTERVAL_MS = TimeUnit.MINUTES.toMillis(2)

        private val landed = MutableStateFlow<Int?>(null)

        /** Search rounds finished since UPnP was turned on, null while it is off. */
        val roundsLanded: StateFlow<Int?> = landed.asStateFlow()

        /** Called by [UpnpOutput], since the system binds and drops a provider while UPnP stays on. */
        fun countRounds(on: Boolean) {
            landed.value = if (on) 0 else null
        }
    }
}
