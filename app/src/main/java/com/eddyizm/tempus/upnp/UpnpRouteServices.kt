package com.eddyizm.tempus.upnp

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.eddyizm.tempus.util.Preferences

/**
 * Turns the route provider services on only while UPnP is on. The system binds an exported provider whenever any
 * app looks for routes, and that would start Tempus again right after a force stop, even with UPnP off.
 */
object UpnpRouteServices {

    /** Which of the two services should run: the one the system binds from Android 11, the local one before. */
    data class Wanted(val system: Boolean, val local: Boolean)

    fun wanted(upnpEnabled: Boolean, sdkInt: Int): Wanted {
        val hasSystemSwitcher = sdkInt >= Build.VERSION_CODES.R
        return Wanted(system = upnpEnabled && hasSystemSwitcher, local = upnpEnabled && !hasSystemSwitcher)
    }

    /** Called at app start and whenever the UPnP switch changes. */
    fun sync(context: Context) {
        val wanted = wanted(Preferences.isUpnpEnabled(), Build.VERSION.SDK_INT)
        apply(context, UpnpRouteProviderService::class.java, wanted.system)
        apply(context, UpnpLocalRouteProviderService::class.java, wanted.local)
    }

    // Off is the manifest's default, so a user who never turns UPnP on causes no write at all.
    private fun apply(context: Context, service: Class<*>, enabled: Boolean) {
        val component = ComponentName(context, service)
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
        }
        val packageManager = context.packageManager
        if (packageManager.getComponentEnabledSetting(component) == state) return
        packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
}
