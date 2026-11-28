package com.eddyizm.tempus.upnp

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpnpStreamUrlTest {

    private val server = InetAddress.getByName("192.0.2.10")

    @Test
    fun aNameIsHandedOverAsItsAddress() {
        val url = "http://music.example:4533/rest/stream?u=user&p=secret&id=1"

        val host = UpnpStreamUrl.rendererHost(url) { server }!!

        assertEquals("music.example", host.host)
        assertEquals("192.0.2.10", host.literal)
        assertEquals(
            "http://192.0.2.10:4533/rest/stream?u=user&p=secret&id=1",
            UpnpStreamUrl.withAddress(url, host.host, host.literal)
        )
    }

    @Test
    fun aPortAndTheRestOfTheUrlSurvive() {
        val url = "http://music.example/rest/stream?format=raw&id=tr-1"

        assertEquals(
            "http://192.0.2.10/rest/stream?format=raw&id=tr-1",
            UpnpStreamUrl.withAddress(url, "music.example", "192.0.2.10")
        )
    }

    @Test
    fun anHttpsNameKeepsItsNameSinceTheCertificateIsIssuedToIt() {
        assertNull(UpnpStreamUrl.rendererHost("https://music.example.com/rest/stream") { server })
    }

    @Test
    fun aLiteralAddressIsLeftAlone() {
        assertNull(UpnpStreamUrl.rendererHost("http://192.0.2.10:4533/rest/stream") { server })
        assertNull(UpnpStreamUrl.rendererHost("http://[fe80::1]:4533/rest/stream") { server })
    }

    @Test
    fun aNameThatDoesNotResolveKeepsTheUrlAsItWas() {
        assertNull(UpnpStreamUrl.rendererHost("http://nowhere.example/stream") { null })
    }

    @Test
    fun anIpv6AnswerIsBracketed() {
        val host = UpnpStreamUrl.rendererHost("http://music.example:4533/stream") {
            InetAddress.getByName("fe80::1")
        }!!

        assertEquals("[fe80:0:0:0:0:0:0:1]", host.literal)
    }

    @Test
    fun aDifferentHostIsNotRewritten() {
        val url = "http://music.example:4533/rest/stream"

        assertEquals(url, UpnpStreamUrl.withAddress(url, "other.example", "192.0.2.10"))
    }

    @Test
    fun onlyAMappedHostIsRewritten() {
        val addresses = mapOf("music.example" to "192.0.2.10")

        assertEquals(
            "http://192.0.2.10:4533/rest/stream",
            UpnpStreamUrl.withAddress("http://music.example:4533/rest/stream", addresses)
        )
        assertEquals(
            "http://radio.example/stream",
            UpnpStreamUrl.withAddress("http://radio.example/stream", addresses)
        )
    }

    @Test
    fun anHttpsUrlKeepsItsNameEvenWithAMapping() {
        val url = "https://music.example:4533/rest/stream"

        assertEquals(url, UpnpStreamUrl.withAddress(url, mapOf("music.example" to "192.0.2.10")))
        assertEquals(url, UpnpStreamUrl.withAddress(url, "music.example", "192.0.2.10"))
    }
}
