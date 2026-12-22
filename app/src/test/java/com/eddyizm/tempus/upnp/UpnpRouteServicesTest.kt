package com.eddyizm.tempus.upnp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpnpRouteServicesTest {

    @Test
    fun bothSwitchesOnOffersTheRenderersThroughTheSystem() {
        assertTrue(UpnpRouteServices.wanted(upnpEnabled = true, switcherEnabled = true, sdkInt = 30))
        assertTrue(UpnpRouteServices.wanted(upnpEnabled = true, switcherEnabled = true, sdkInt = 36))
    }

    @Test
    fun eitherSwitchOffKeepsThemInTheApp() {
        assertFalse(UpnpRouteServices.wanted(upnpEnabled = true, switcherEnabled = false, sdkInt = 36))
        assertFalse(UpnpRouteServices.wanted(upnpEnabled = false, switcherEnabled = true, sdkInt = 36))
    }

    @Test
    fun belowAndroid11ThereIsNoSwitcher() {
        assertFalse(UpnpRouteServices.wanted(upnpEnabled = true, switcherEnabled = true, sdkInt = 29))
    }
}
