package com.eddyizm.tempus.ui.login

import android.content.SharedPreferences
import com.eddyizm.tempus.App
import com.eddyizm.tempus.model.Server
import com.eddyizm.tempus.ui.login.ConnectionInformation.LocalAddressStatus
import com.eddyizm.tempus.util.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class ConnectionInformationTest {
    @Test
    fun classifiesSelectedAddress() {
        val publicUrl = "https://example.test/music"
        val local = "http://192.168.1.1:4533/music"
        val type = ConnectionInformation::addressType
        assertEquals(ConnectionInformation.AddressType.PUBLIC, type(publicUrl, null, publicUrl))
        assertEquals(ConnectionInformation.AddressType.PUBLIC, type(publicUrl, local, "$publicUrl/"))
        assertEquals(ConnectionInformation.AddressType.LOCAL, type(publicUrl, local, local))
        assertEquals(ConnectionInformation.AddressType.PUBLIC, type(publicUrl, "", publicUrl))
        assertEquals(ConnectionInformation.AddressType.PUBLIC, type(publicUrl, publicUrl, publicUrl))
        assertEquals(ConnectionInformation.AddressType.UNKNOWN, type(publicUrl, local, "http://192.168.1.1:4534/music"))
        assertEquals(ConnectionInformation.AddressType.UNKNOWN, type(publicUrl, local, "http://192.168.1.1:4533/other"))
        assertEquals(ConnectionInformation.AddressType.UNAVAILABLE, type(null, null, null))
        assertEquals(ConnectionInformation.AddressType.UNAVAILABLE, type(publicUrl, local, " "))
        assertEquals(ConnectionInformation.AddressType.UNAVAILABLE, type(publicUrl, local, "invalid?token=secret"))
        assertEquals(ConnectionInformation.AddressType.UNKNOWN, type(null, null, publicUrl))
    }

    @Test
    fun keepsAddressIdentityWhenDisplayUrlsAreIdentical() {
        val publicUrl = "https://example.test/music?route=public"
        val local = "https://example.test/music?route=local"
        assertEquals(ConnectionInformation.safeUrl(publicUrl), ConnectionInformation.safeUrl(local))
        assertEquals(ConnectionInformation.AddressType.LOCAL,
            ConnectionInformation.addressType(publicUrl, local, "https://example.test/music/?route=local"))
    }

    @Test
    fun distinguishesAnExplicitLocalUrlFromThePublicFallback() {
        val publicUrl = "https://example.test/music"
        val server = server("active")
        val status = ConnectionInformation::localAddressStatus
        assertEquals(LocalAddressStatus.NOT_CONFIGURED, status(publicUrl, null, server))
        assertEquals(LocalAddressStatus.NOT_CONFIGURED, status(publicUrl, publicUrl, server))
        assertEquals(LocalAddressStatus.CONFIGURED, status(publicUrl, publicUrl, server.copy(localAddress = publicUrl)))
        assertEquals(LocalAddressStatus.UNKNOWN, status(publicUrl, publicUrl, null))
        assertEquals(LocalAddressStatus.CONFIGURED, status(publicUrl, "http://192.0.2.1:4533/music", null))
    }

    @Test
    fun selectsOnlyTheMatchingServerAsTheActiveIdChanges() {
        val first = server("first")
        val second = server("second")
        val servers = listOf(first, second)
        assertEquals(second, ConnectionInformation.activeServer(servers, "second"))
        assertEquals(first, ConnectionInformation.activeServer(servers, "first"))
        assertNull(ConnectionInformation.activeServer(servers, "unavailable"))
        assertNull(ConnectionInformation.activeServer(servers, null))
        assertNull(ConnectionInformation.activeServer(servers, " "))
        assertNull(ConnectionInformation.activeServer(null, "second"))
    }

    @Test
    fun keepsThePublicFallbackForRequestsWithoutShowingItAsAStoredSelection() {
        val publicUrl = "https://example.test/music"
        val selected = "http://192.0.2.1:4533/music"
        val preferences = mock<SharedPreferences>()
        whenever(preferences.getString("server", null)).thenReturn(publicUrl)
        whenever(preferences.getString("in_use_server_address", null)).thenReturn(null, " ", selected)
        val app = mock<App>()
        whenever(app.preferences).thenReturn(preferences)
        mockStatic(App::class.java).use { apps ->
            apps.`when`<App> { App.getInstance() }.thenReturn(app)
            assertNull(Preferences.getLastSelectedServerAddress())
            assertEquals(publicUrl, Preferences.getInUseServerAddress())
            assertEquals(selected, Preferences.getLastSelectedServerAddress())
            assertEquals(selected, Preferences.getInUseServerAddress())
        }
    }

    @Test
    fun preservesEncodedPathsAndIpv6() {
        assertEquals("https://example.test/a%2Fb/c%20d", ConnectionInformation.safeUrl("https://user:secret@example.test/a%2Fb/c%20d?token=secret#secret"))
        assertEquals("http://[2001:db8::1]:4533/music%2Fhome", ConnectionInformation.safeUrl("http://user:secret@[2001:db8::1]:4533/music%2Fhome?token=secret#secret"))
    }

    @Test
    fun rejectsMalformedUrls() {
        assertNull(ConnectionInformation.safeUrl("http://[2001:db8::1"))
        assertNull(ConnectionInformation.safeUrl("https://bad host/music"))
        assertNull(ConnectionInformation.safeUrl("ftp://example.test/music"))
    }

    @Test
    fun removesSensitiveUrlComponents() {
        assertEquals("https://example.test:8443/music", ConnectionInformation.safeUrl("https://alice:secret@example.test:8443/music?token=secret#secret"))
        assertNull(ConnectionInformation.safeUrl("invalid?token=secret"))
        assertNull(ConnectionInformation.safeUrl(null))
    }

    private fun server(id: String) = Server(
        serverId = id,
        serverName = id,
        username = "demo",
        password = "",
        address = "https://example.test/music",
        localAddress = null,
        timestamp = 0,
        isLowSecurity = false,
        clientCert = null
    )
}
