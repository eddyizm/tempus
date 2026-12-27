package com.eddyizm.tempus.upnp

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.mediarouter.media.MediaTransferReceiver
import com.eddyizm.tempus.util.Preferences

/**
 * Turns on what the system output switcher needs, only while UPnP and the switcher setting are both on. The system
 * binds an exported provider whenever any app looks for routes, which would start Tempus again right after a force
 * stop, and Google Play services search for cast devices each time an app with a MediaTransferReceiver is opened.
 */
object UpnpRouteServices {

    /**
     * Whether this process offers the renderers through the system. AndroidX looks for the MediaTransferReceiver only
     * once, so this is settled at app start and a change of the setting counts from the next one.
     */
    @Volatile var throughSystem = false
        private set

    fun wanted(upnpEnabled: Boolean, switcherEnabled: Boolean, sdkInt: Int): Boolean =
        upnpEnabled && switcherEnabled && sdkInt >= Build.VERSION_CODES.R

    /** Called once at app start, before anything uses MediaRouter. */
    fun start(context: Context) {
        throughSystem = wanted(Preferences.isUpnpEnabled(), Preferences.isUpnpOutputSwitcherEnabled(), Build.VERSION.SDK_INT)
        apply(context, throughSystem)
    }

    /** Called when the UPnP switch changes. */
    fun sync(context: Context) = apply(context, throughSystem && Preferences.isUpnpEnabled())

    private fun apply(context: Context, enabled: Boolean) {
        setEnabled(context, UpnpRouteProviderService::class.java, enabled)
        setEnabled(context, MediaTransferReceiver::class.java, enabled)
    }

    // Off is the manifest's default, so a user who never turns this on causes no write at all.
    private fun setEnabled(context: Context, component: Class<*>, enabled: Boolean) {
        val name = ComponentName(context, component)
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }
        val packageManager = context.packageManager
        if (packageManager.getComponentEnabledSetting(name) == state) return
        packageManager.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
    }
}
