package com.eddyizm.tempus.upnp

import org.junit.Assert.assertEquals
import org.junit.Test

class UpnpRouteServicesTest {

    @Test
    fun upnpOffRunsNeither() {
        assertEquals(UpnpRouteServices.Wanted(system = false, local = false), UpnpRouteServices.wanted(false, 36))
        assertEquals(UpnpRouteServices.Wanted(system = false, local = false), UpnpRouteServices.wanted(false, 29))
    }

    @Test
    fun android11AndUpUsesTheSystemOne() {
        assertEquals(UpnpRouteServices.Wanted(system = true, local = false), UpnpRouteServices.wanted(true, 30))
        assertEquals(UpnpRouteServices.Wanted(system = true, local = false), UpnpRouteServices.wanted(true, 36))
    }

    @Test
    fun olderVersionsUseTheLocalOne() {
        assertEquals(UpnpRouteServices.Wanted(system = false, local = true), UpnpRouteServices.wanted(true, 29))
        assertEquals(UpnpRouteServices.Wanted(system = false, local = true), UpnpRouteServices.wanted(true, 24))
    }
}
