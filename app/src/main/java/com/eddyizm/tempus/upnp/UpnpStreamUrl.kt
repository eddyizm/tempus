package com.eddyizm.tempus.upnp

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * Rewrites a stream URL for a renderer that may not share the phone's resolver.
 *
 * A caller can hand an http URL over by address when the renderer cannot fetch the name. https
 * keeps the name for the certificate, and a literal address is left alone.
 */
internal object UpnpStreamUrl {

    data class HostMapping(val host: String, val address: String)

    /** Null when there is nothing to rewrite: not http, a literal address, or a name that does not resolve. */
    fun addressFor(url: String, resolve: (String) -> InetAddress? = ::addressOf): HostMapping? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!"http".equals(uri.scheme, ignoreCase = true)) return null
        val host = uri.host?.takeIf { it.isNotEmpty() } ?: return null
        if (isAddress(host)) return null
        val address = resolve(host) ?: return null
        return HostMapping(host.lowercase(), textOf(address))
    }

    /** [url]'s host replaced by its mapped address, when it has one. */
    fun withAddress(url: String, addresses: Map<String, String>): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        if (!"http".equals(uri.scheme, ignoreCase = true)) return url
        val host = uri.host?.lowercase() ?: return url
        val address = addresses[host] ?: return url
        return replaceHost(url, uri, address)
    }

    /** Rebuilds only the authority, so the path and query keep their exact encoding. */
    private fun replaceHost(url: String, uri: URI, address: String): String {
        val start = url.indexOf("://").let { if (it < 0) return url else it + 3 }
        val end = url.indexOfAny(charArrayOf('/', '?', '#'), start).let { if (it < 0) url.length else it }
        val authority = url.substring(start, end)
        val userInfo = authority.substring(0, authority.lastIndexOf('@') + 1)
        val port = if (uri.port >= 0) ":${uri.port}" else ""
        return url.substring(0, start) + userInfo + address + port + url.substring(end)
    }

    private fun textOf(address: InetAddress): String =
        if (address is Inet6Address) "[${address.hostAddress}]" else address.hostAddress

    private fun isAddress(host: String): Boolean =
        host.contains(':') || IPV4.matches(host)

    // Prefer IPv4, which a receiver on the LAN can route; fall back when the name has no A record.
    private fun addressOf(host: String): InetAddress? = runCatching {
        val all = InetAddress.getAllByName(host)
        all.firstOrNull { it is Inet4Address } ?: all.firstOrNull()
    }.getOrNull()

    // Each octet is bounded, so 999.0.0.1 is treated as a name rather than an address.
    private val IPV4 = Regex("""(25[0-5]|2[0-4]\d|1?\d?\d)(\.(25[0-5]|2[0-4]\d|1?\d?\d)){3}""")
}
