package com.eddyizm.tempus.upnp

import androidx.mediarouter.media.MediaRouter

/**
 * Joins [UpnpRouteProviderService], which the system binds to offer renderers in its output switcher,
 * and [UpnpOutput], which plays on the renderer picked there or in the app's own devices sheet.
 * Both run in the app's process, and everything here is called on its main thread.
 */
object UpnpRoutes : UpnpRouteProvider.SelectionListener {

    // One per process, so the provider and the players share it and toggling UPnP leaves no HTTP client behind.
    val controlPoint by lazy { UpnpControlPoint() }

    /** Set by [UpnpOutput] while UPnP is on and offered through the system. */
    @Volatile var playback: UpnpRouteProvider.SelectionListener? = null

    /** Set by [UpnpRouteProviderService] while the system or the app is bound to it. */
    @Volatile var provider: UpnpRouteProvider? = null

    private var selected: UpnpDevice? = null

    override fun onRendererSelected(device: UpnpDevice) {
        selected = device
        playback?.onRendererSelected(device)
    }

    override fun onRendererUnselected(device: UpnpDevice, reason: Int) {
        if (selected == device) selected = null
        playback?.onRendererUnselected(device, reason)
    }

    /** The system dropped the provider. A cast still on it could not be ended any more, so playback comes home. */
    fun onProviderGone() {
        selected?.let { onRendererUnselected(it, MediaRouter.UNSELECT_REASON_STOPPED) }
    }

    // Without the media service, a route picked in the system switcher would show as casting with nothing playing.
    override fun acceptsSelection(): Boolean = playback != null

    override fun onVolumeRequested(device: UpnpDevice, volume: Int) {
        playback?.onVolumeRequested(device, volume)
    }

    override fun onVolumeAdjusted(device: UpnpDevice, delta: Int) {
        playback?.onVolumeAdjusted(device, delta)
    }

    /** What the renderer's player knows of its volume, for the slider in the system output switcher. */
    fun reportVolume(device: UpnpDevice, level: Int?, max: Int) {
        provider?.setRouteVolume(device.routeId, level, max)
    }
}
