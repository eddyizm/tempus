package com.eddyizm.tempus.upnp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpnpSwitchWatcherTest {

    @Test
    fun aRendererSessionIsKnownByItsFullServiceName() {
        assertTrue(UpnpSwitchWatcher.isUpnpSession(
            "com.eddyizm.degoogled.tempus/com.eddyizm.tempus.upnp.UpnpRouteProviderService:1234"))
    }

    // The GitHub release, where Android shortens the service since its package starts with the app id.
    @Test
    fun aRendererSessionIsKnownByItsShortenedServiceName() {
        assertTrue(UpnpSwitchWatcher.isUpnpSession("com.eddyizm.tempus/.upnp.UpnpRouteProviderService:1234"))
    }

    @Test
    fun aSessionOfAnotherProviderIsNot() {
        assertFalse(UpnpSwitchWatcher.isUpnpSession("com.google.android.gms/.cast.media.CastMediaRoute2ProviderService:1"))
    }
}
