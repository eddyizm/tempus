package com.eddyizm.tempus.upnp

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * Rewrites a stream URL for a renderer that may not share the phone's resolver.
 *
 * A renderer fetches the stream itself. http is handed over by address; https keeps the name for
 * the certificate, and a literal address is left alone.
 */
internal object UpnpStreamUrl {

    data class HostAddress(val host: String, val literal: String)

    /** Null when there is nothing to rewrite: not http, a literal address, or a name that does not resolve. */
    fun rendererHost(url: String, resolve: (String) -> InetAddress? = ::addressOf): HostAddress? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        if (!"http".equals(uri.scheme, ignoreCase = true)) return null
        val host = uri.host?.takeIf { it.isNotEmpty() } ?: return null
        if (isAddress(host)) return null
        val address = resolve(host) ?: return null
        return HostAddress(host, literalOf(address))
    }

    /** [url]'s host replaced by its mapped address, when it has one. */
    fun withAddress(url: String, addresses: Map<String, String>): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        if (!"http".equals(uri.scheme, ignoreCase = true)) return url
        val host = uri.host ?: return url
        val literal = addresses[host] ?: return url
        return withAddress(url, host, literal)
    }

    /** [host] replaced by [literal], leaving the port, user info, path and query alone. */
    fun withAddress(url: String, host: String, literal: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        if (!"http".equals(uri.scheme, ignoreCase = true)) return url
        if (!host.equals(uri.host, ignoreCase = true)) return url
        val start = url.indexOf("://").let { if (it < 0) return url else it + 3 }
        val end = url.indexOfAny(charArrayOf('/', '?', '#'), start).let { if (it < 0) url.length else it }
        val authority = url.substring(start, end)
        val userInfo = authority.substring(0, authority.lastIndexOf('@') + 1)
        val port = if (uri.port >= 0) ":${uri.port}" else ""
        return url.substring(0, start) + userInfo + literal + port + url.substring(end)
    }

    private fun literalOf(address: InetAddress): String =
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
