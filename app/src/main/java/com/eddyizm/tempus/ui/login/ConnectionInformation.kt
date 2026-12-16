package com.eddyizm.tempus.ui.login

import com.eddyizm.tempus.model.Server
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal object ConnectionInformation {
    enum class AddressType { PUBLIC, LOCAL, UNKNOWN, UNAVAILABLE }
    enum class LocalAddressStatus { CONFIGURED, NOT_CONFIGURED, UNKNOWN }

    fun activeServer(servers: List<Server>?, serverId: String?): Server? =
        serverId?.takeIf { it.isNotBlank() }?.let { id ->
            servers?.firstOrNull { it.serverId == id }
        }

    fun addressType(publicUrl: String?, local: String?, selected: String?): AddressType {
        val current = normalized(selected) ?: return AddressType.UNAVAILABLE
        if (current == normalized(publicUrl)) return AddressType.PUBLIC
        if (current == normalized(local)) return AddressType.LOCAL
        return AddressType.UNKNOWN
    }

    fun localAddressStatus(publicUrl: String?, local: String?, server: Server?): LocalAddressStatus {
        if (local.isNullOrBlank()) return LocalAddressStatus.NOT_CONFIGURED
        if (addressType(publicUrl, null, local) != AddressType.PUBLIC) return LocalAddressStatus.CONFIGURED
        // Some sessions store the public URL in the local slot when no local URL is configured.
        return when {
            server == null -> LocalAddressStatus.UNKNOWN
            server.localAddress.isNullOrBlank() -> LocalAddressStatus.NOT_CONFIGURED
            else -> LocalAddressStatus.CONFIGURED
        }
    }

    private fun normalized(value: String?): String? =
        value?.toHttpUrlOrNull()?.let { url ->
            url.newBuilder().encodedPath(url.encodedPath.trimEnd('/').ifEmpty { "/" }).build().toString()
        }

    fun safeUrl(value: String?): String? =
        value?.toHttpUrlOrNull()?.newBuilder()
            ?.username("")
            ?.password("")
            ?.query(null)
            ?.fragment(null)
            ?.build()
            ?.toString()
}
