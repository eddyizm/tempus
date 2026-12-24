package com.eddyizm.tempus.upnp

import android.content.Context
import android.media.MediaRouter2
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/**
 * Hears when playback is switched from a renderer to the phone or a Bluetooth device in the system output
 * switcher. The framework reports that as a transfer from the renderer's session to the system session, and a
 * stop only as the session stopping. AndroidX MediaRouter passes neither on for sessions the system started.
 */
@RequiresApi(30)
class UpnpSwitchWatcher(context: Context, private val onSwitchedAway: () -> Unit) {

    private val router = MediaRouter2.getInstance(context)
    private val executor = ContextCompat.getMainExecutor(context)

    private val callback = object : MediaRouter2.TransferCallback() {
        override fun onTransfer(oldController: MediaRouter2.RoutingController, newController: MediaRouter2.RoutingController) {
            if (newController == router.systemController && isUpnpSession(oldController.id)) onSwitchedAway()
        }
    }

    fun start() = router.registerTransferCallback(executor, callback)

    fun stop() = router.unregisterTransferCallback(callback)

    companion object {
        private const val PROVIDER_SERVICE = "UpnpRouteProviderService"

        /**
         * Session ids are "<package>/<provider service>:<id>". Android shortens the service to ".upnp.<name>" when its
         * package starts with the app id, as in the GitHub release, so only the class name is always there.
         */
        fun isUpnpSession(sessionId: String): Boolean = sessionId.contains(PROVIDER_SERVICE)
    }
}
