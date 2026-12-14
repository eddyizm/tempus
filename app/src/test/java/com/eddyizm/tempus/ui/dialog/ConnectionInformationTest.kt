package com.eddyizm.tempus.ui.dialog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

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
        assertEquals(ConnectionInformation.AddressType.UNKNOWN, type(null, null, publicUrl))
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
}
