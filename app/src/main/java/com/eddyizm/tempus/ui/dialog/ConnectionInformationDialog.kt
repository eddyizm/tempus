package com.eddyizm.tempus.ui.dialog

import android.app.Dialog
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.fragment.app.DialogFragment
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.model.Server
import com.eddyizm.tempus.repository.ServerRepository
import com.eddyizm.tempus.util.Preferences
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.net.URI

internal object ConnectionInformation {
    enum class AddressType { PUBLIC, LOCAL, UNKNOWN, UNAVAILABLE }

    private fun normalized(value: String?): String? = value?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }

    fun addressType(publicUrl: String?, local: String?, selected: String?): AddressType {
        val current = normalized(selected) ?: return AddressType.UNAVAILABLE
        if (current == normalized(publicUrl)) return AddressType.PUBLIC
        if (current == normalized(local)) return AddressType.LOCAL
        return AddressType.UNKNOWN
    }

    fun safeUrl(value: String?): String? {
        if (value.isNullOrBlank()) return null
        return try {
            val uri = URI(value.trim())
            if (uri.scheme !in listOf("http", "https") || uri.host.isNullOrBlank()) return null
            URI(uri.scheme, null, uri.host, uri.port, uri.path, null, null).toASCIIString()
        } catch (_: Exception) {
            null
        }
    }
}

class ConnectionInformationDialog : DialogFragment() {
    private var serverId: String? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "server_id") Handler(Looper.getMainLooper()).post {
            if (isAdded && serverId != Preferences.getServerId()) dismissAllowingStateLoss()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        serverId = Preferences.getServerId()
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.settings_connection_information_title)
            .setMessage(message(null))
            .setPositiveButton(android.R.string.ok, null)
            .create()
        ServerRepository().liveServer.observe(this) { servers ->
            if (serverId == Preferences.getServerId() && isAdded) {
                val server = servers?.firstOrNull { it.serverId == serverId && !serverId.isNullOrBlank() }
                dialog.setMessage(message(server))
            }
        }
        return dialog
    }

    override fun onStart() {
        super.onStart()
        App.getInstance().preferences.registerOnSharedPreferenceChangeListener(listener)
        if (serverId != Preferences.getServerId()) dismissAllowingStateLoss()
    }

    override fun onStop() {
        App.getInstance().preferences.unregisterOnSharedPreferenceChangeListener(listener)
        super.onStop()
    }

    private fun message(server: Server?): String {
        val publicUrl = Preferences.getServer()
        val local = Preferences.getLocalAddress()
        val selected = Preferences.getInUseServerAddress()
        val unavailable = getString(R.string.connection_unavailable)
        val notConfigured = getString(R.string.connection_not_configured)
        val localValue = when {
            local.isNullOrBlank() -> notConfigured
            server != null && server.localAddress.isNullOrBlank() && ConnectionInformation.addressType(publicUrl, null, local) == ConnectionInformation.AddressType.PUBLIC -> notConfigured
            server == null && ConnectionInformation.addressType(publicUrl, null, local) == ConnectionInformation.AddressType.PUBLIC -> unavailable
            else -> ConnectionInformation.safeUrl(local) ?: unavailable
        }
        val type = when (ConnectionInformation.addressType(publicUrl, local, selected)) {
            ConnectionInformation.AddressType.PUBLIC -> getString(R.string.la_server_field_server_public_url)
            ConnectionInformation.AddressType.LOCAL -> getString(R.string.la_server_field_server_local_url)
            ConnectionInformation.AddressType.UNKNOWN -> getString(R.string.connection_unknown)
            ConnectionInformation.AddressType.UNAVAILABLE -> unavailable
        }
        fun configured(value: String?) = getString(if (value.isNullOrBlank()) R.string.connection_not_configured else R.string.connection_configured)
        fun row(label: Int, value: String) = "${getString(label)}\n$value"
        return listOf(
            row(R.string.la_server_field_server_name, server?.serverName?.takeIf { it.isNotBlank() } ?: unavailable),
            row(R.string.la_server_field_server_user, Preferences.getUser()?.takeIf { it.isNotBlank() } ?: unavailable),
            row(R.string.la_server_field_server_public_url, ConnectionInformation.safeUrl(publicUrl) ?: unavailable),
            row(R.string.la_server_field_server_local_url, localValue),
            row(R.string.connection_selected_url, ConnectionInformation.safeUrl(selected) ?: unavailable),
            row(R.string.connection_type, type),
            row(R.string.la_server_field_plaintext_password_checkbox, getString(if (Preferences.isLowScurity()) R.string.connection_enabled else R.string.connection_disabled)),
            getString(R.string.connection_plaintext_explanation),
            row(R.string.la_server_switch_headers, configured(Preferences.getCustomHeaders())),
            row(R.string.la_server_switch_cert, configured(Preferences.getClientCert()))
        ).joinToString("\n\n")
    }
}
