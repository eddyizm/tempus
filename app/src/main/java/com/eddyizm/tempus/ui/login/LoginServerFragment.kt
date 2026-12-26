package com.eddyizm.tempus.ui.login

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.URLUtil
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.databinding.FragmentLoginServerBinding
import com.eddyizm.tempus.interfaces.SystemCallback
import com.eddyizm.tempus.model.Server
import com.eddyizm.tempus.model.ServerContext
import com.eddyizm.tempus.repository.PlaylistRepository
import com.eddyizm.tempus.repository.SystemRepository
import com.eddyizm.tempus.subsonic.utils.CacheUtil
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.util.ConnectionInformation
import com.eddyizm.tempus.util.CustomHeaders
import com.eddyizm.tempus.util.LoginFailureMessages
import com.eddyizm.tempus.util.ServerHeaders
import com.eddyizm.tempus.viewmodel.ServerViewModel
import com.google.android.material.color.MaterialColors
import com.google.android.material.textfield.TextInputLayout
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val ARG_SINGLE_PAGE_MODE = "single_page_mode"
private const val ARG_READ_ONLY = "read_only"

class LoginServerFragment : Fragment() {
    private var singlePageMode: Boolean = false
    private var readOnly = false

    private var _binding: FragmentLoginServerBinding? = null // memory-leak safe
    private val binding // only valid between onCreateView and onDestroyView.
        get() = _binding!!
    private lateinit var serverViewModel: ServerViewModel
    private lateinit var serverList: List<Server>
    private var selectedServerPosition: Int = 0
    private var isInitialSyncDone = false
    private var currentTestId = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            singlePageMode = it.getBoolean(ARG_SINGLE_PAGE_MODE)
            readOnly = it.getBoolean(ARG_READ_ONLY)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLoginServerBinding.inflate(inflater, container, false)

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        serverViewModel = ViewModelProvider(this)[ServerViewModel::class.java]
        if (readOnly) initReadOnly() else init()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (!readOnly) {
            currentTestId++
            ServerHeaders.setTestServer(null)
        }
        _binding = null // release from memory
    }

    private fun initReadOnly() = with(binding) {
        serversListContainer.isVisible = false
        serversListContainer.isSaveFromParentEnabled = false
        preScrollDivider.isVisible = false
        footer.isVisible = false
        goToLoginButton.isVisible = false

        // Keep the scroll position while rebuilding the form contents from the current session.
        serverFields.isSaveFromParentEnabled = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            serverFields.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        }
        serverPasswordFieldContainer.endIconMode = TextInputLayout.END_ICON_NONE
        serverPasswordFieldContainer.isVisible = false
        serverLocalUrlSwitch.isVisible = false
        serverLocalUrlFieldContainer.isVisible = true
        serverBasicAuthSwitch.isVisible = false
        listOf(serverPlaintextPassowrd, serverCertSwitch, serverHeadersSwitch).forEach {
            it.isEnabled = false
        }

        listOf(serverNameField, serverUserField, serverPublicUrlField, serverLocalUrlField, serverProxyUserInformation)
            .forEach { field: EditText ->
                field.inputType = InputType.TYPE_NULL
                field.keyListener = null
                field.setSingleLine(false)
                field.isFocusable = false
                field.isClickable = false
                field.isLongClickable = false
                field.isCursorVisible = false
            }

        serverViewModel.allServers.observe(viewLifecycleOwner) { renderConnectionInformation() }
        ViewModelProvider(this@LoginServerFragment)[ServerInformationViewModel::class.java].changes
            .observe(viewLifecycleOwner) { renderConnectionInformation() }
    }

    private fun renderConnectionInformation() = with(binding) {
        val preferences = App.getInstance().preferences
        val server = ConnectionInformation.activeServer(
            serverViewModel.allServers.value, preferences.getString("server_id", null)
        )
        val publicUrl = preferences.getString("server", null)
        val localUrl = preferences.getString("local_address", null)
        val unavailable = getString(R.string.la_server_information_unavailable)
        val localStatus = ConnectionInformation.localAddressStatus(publicUrl, localUrl, server)
        val configuredLocalUrl = localUrl.takeIf {
            localStatus == ConnectionInformation.LocalAddressStatus.CONFIGURED
        }
        val selectedUrl = preferences.getString("in_use_server_address", null)
            ?.takeIf { it.isNotBlank() } ?: publicUrl
        val inUse = ConnectionInformation.addressType(publicUrl, configuredLocalUrl, selectedUrl)

        serverNameField.setText(server?.serverName?.takeIf { it.isNotBlank() } ?: unavailable)
        serverUserField.setText(preferences.getString("user", null)?.takeIf { it.isNotBlank() } ?: unavailable)
        serverPublicUrlField.setText(ConnectionInformation.safeUrl(publicUrl) ?: unavailable)
        serverLocalUrlField.setText(when (localStatus) {
            ConnectionInformation.LocalAddressStatus.NOT_CONFIGURED ->
                getString(R.string.la_server_information_not_configured)
            ConnectionInformation.LocalAddressStatus.UNKNOWN -> unavailable
            ConnectionInformation.LocalAddressStatus.CONFIGURED ->
                ConnectionInformation.safeUrl(configuredLocalUrl) ?: unavailable
        })
        markAddressInUse(serverPublicUrlFieldContainer, inUse == ConnectionInformation.AddressType.PUBLIC)
        markAddressInUse(serverLocalUrlFieldContainer, inUse == ConnectionInformation.AddressType.LOCAL)

        serverPlaintextPassowrd.isChecked = preferences.getBoolean("low_security", false)
        serverCertSwitch.isChecked = !preferences.getString("client_cert", null).isNullOrBlank()
        serverHeadersSwitch.isChecked = !preferences.getString("custom_headers", null).isNullOrBlank()
        serverPlaintextPassowrd.isVisible = serverPlaintextPassowrd.isChecked
        serverCertSwitch.isVisible = serverCertSwitch.isChecked
        serverHeadersSwitch.isVisible = serverHeadersSwitch.isChecked

        val isBasicAuth = preferences.getBoolean("basic_auth", false)
        val proxyUser = preferences.getString("proxy_username", null).takeIf { isBasicAuth && !it.isNullOrBlank() }
        serverBasicAuthInformation.isVisible = isBasicAuth
        serverProxyLoginInformation.isVisible = proxyUser != null
        serverProxyUserInformationContainer.isVisible = proxyUser != null
        serverProxyUserInformation.setText(proxyUser)
    }

    private fun markAddressInUse(field: TextInputLayout, inUse: Boolean) {
        field.helperText = if (inUse) getString(R.string.la_server_address_in_use) else null
        val colorAttr = if (inUse) com.google.android.material.R.attr.colorPrimary
            else com.google.android.material.R.attr.colorOutline
        val color = MaterialColors.getColor(field, colorAttr)
        field.setBoxStrokeColorStateList(ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(color, color)
        ))
    }

    fun init() {
        setupServerDropdownSelector()
        initTestButton()
        initCreateOrUpdateButton()
        initDeleteButton()
        initOldLoginButton()
        initLocalUrlSwitch()
        initClientCertSwitch()
        initClientCertField()
        initCustomHeadersSwitch()
        initBasicAuthSwitch()
        initKeyboardListener()
    }

    @OptIn(UnstableApi::class)
    fun setupServerDropdownSelector() {
        initServerListSync()
        initServerListSelector()
    }

    /**
     * Keeps the dropdown list up-to-date with changes on the database
     */
    fun initServerListSync() {

        val defaultServer = Server(
            serverId = "Unselected",
            serverName = getString(R.string.la_server_dropdown_add_new),
            username = "",
            password = "",
            address = "",
            localAddress = "",
            timestamp = 0,
            isLowSecurity = false,
            clientCert = "",
            customHeaders = "",
            isBasicAuth = false,
            proxyUsername = "",
            proxyPassword = ""
        )

        serverViewModel.allServers.observe(viewLifecycleOwner) { servers ->
            serverList = listOf(defaultServer) + (servers?.map { server ->
                Server(
                    serverId = server.serverId,
                    serverName = server.serverName,
                    username = server.username,
                    password = server.password,
                    address = server.address,
                    localAddress = server.localAddress,
                    timestamp = server.timestamp,
                    isLowSecurity = server.isLowSecurity,
                    clientCert = server.clientCert,
                    customHeaders = server.customHeaders,
                    isBasicAuth = server.isBasicAuth,
                    proxyUsername = server.proxyUsername,
                    proxyPassword = server.proxyPassword
                )
            } ?: emptyList())
            val adapter = ArrayAdapter(
                requireContext(),
                R.layout.item_login_server2,
                serverList.map { it.serverName }.toTypedArray()
            )
            adapter.setDropDownViewResource(R.layout.item_login_server2)
            binding.serversList.setAdapter(adapter)
            // Don't start dropdown with blank item, use the first dummy item
            if (!isInitialSyncDone && serverList.isNotEmpty()) {
                binding.serversList.setText(serverList[0].serverName, false)
                binding.createOrUpdateButton.text = getString(R.string.la_server_button_create)
                binding.deleteButton.isEnabled = false
                binding.testButton.isEnabled = false
                isInitialSyncDone = true
            }
        }
    }

    /**
     * React to server selection and trigger a custom action
     */
    fun initServerListSelector() {
        binding.serversList.setOnItemClickListener { _, _, position, _ ->
            selectedServerPosition = position
            if (position == 0) {
                onFirstServerSelected()
            } else {
                onNonFirstServerSelected(position)
            }
        }
    }

    private fun onFirstServerSelected() {
        binding.createOrUpdateButton.text = getString(R.string.la_server_button_create)
        binding.deleteButton.isEnabled = false
        binding.testButton.isEnabled = false
        binding.serverNameField.setText("")
        binding.serverUserField.setText("")
        binding.serverPasswordField.setText("")
        binding.serverPublicUrlField.setText("")
        binding.serverLocalUrlField.setText("")
        binding.serverCertField.setText("")
        binding.serverHeadersSwitch.isChecked = false
        binding.serverHeadersFieldContainer.visibility = View.GONE
        binding.serverHeadersField.setText("")
        binding.serverBasicAuthSwitch.isChecked = false
        binding.serverProxyLoginSwitch.isChecked = false
        binding.serverProxyUserField.setText("")
        binding.serverProxyPasswordField.setText("")
    }

    private fun onNonFirstServerSelected(position: Int) {
        binding.createOrUpdateButton.text = getString(R.string.la_server_button_update)
        binding.deleteButton.isEnabled = true
        binding.testButton.isEnabled = true
        binding.serverNameField.setText(serverList[position].serverName)
        binding.serverUserField.setText(serverList[position].username)
        binding.serverPasswordField.setText(serverList[position].password)
        binding.serverPublicUrlField.setText(serverList[position].address)

        /* Optional field */
        val localAddress: String? = serverList[position].localAddress
        if (!localAddress.isNullOrEmpty()) {
            binding.serverLocalUrlSwitch.isChecked = true
            binding.serverLocalUrlFieldContainer.visibility = View.VISIBLE
            binding.serverLocalUrlField.setText(localAddress)
        } else {
            binding.serverLocalUrlField.setText("") // migrate old null to string
        }

        /* Optional field */
        val clientCert: String? = serverList[position].clientCert
        if (!clientCert.isNullOrEmpty()) {
            binding.serverCertSwitch.isChecked = true
            binding.serverCertFieldContainer.visibility = View.VISIBLE
            binding.serverCertField.setText(clientCert)
        } else {
            binding.serverCertField.setText("") // migrate old null to string
        }

        /* Optional field */
        val customHeaders: String? = serverList[position].customHeaders
        if (!customHeaders.isNullOrBlank()) {
            binding.serverHeadersSwitch.isChecked = true
            binding.serverHeadersFieldContainer.visibility = View.VISIBLE
            binding.serverHeadersField.setText(customHeaders)
        } else {
            binding.serverHeadersSwitch.isChecked = false
            binding.serverHeadersFieldContainer.visibility = View.GONE
            binding.serverHeadersField.setText("")
        }

        binding.serverBasicAuthSwitch.isChecked = serverList[position].isBasicAuth
        binding.serverProxyLoginSwitch.isChecked = !serverList[position].proxyUsername.isNullOrBlank()
        binding.serverProxyUserField.setText(serverList[position].proxyUsername ?: "")
        binding.serverProxyPasswordField.setText(serverList[position].proxyPassword ?: "")
    }

    private fun updateSelectedServer(position: Int) {
        if (position == 0) {
            onFirstServerSelected()
            selectedServerPosition = 0 // particularly for the delete button
        } else {
            onNonFirstServerSelected(position)
        }
        binding.serversList.setText(serverList[position].serverName, false)
        binding.serversList.performCompletion()
    }

    @OptIn(UnstableApi::class)
    fun initTestButton() {
        binding.testButton.setOnLongClickListener {
            updateLegacySharedPreferences()
            PlaylistRepository().refreshAllPlaylists()
            requireActivity().finish()
            val tempus = Intent(context, MainActivity::class.java)
            startActivity(tempus)
            return@setOnLongClickListener true
        }
        binding.testButton.setOnClickListener {
            testConnection()
        }
    }

    fun initDeleteButton() {
        binding.deleteButton.setOnClickListener {
            serverViewModel.deleteServer(serverList[selectedServerPosition])
            updateSelectedServer(0)
            Toast.makeText(
                context,
                getString(R.string.la_server_toast_deleted),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @OptIn(UnstableApi::class)
    fun initOldLoginButton() {
        binding.goToLoginButton.setOnClickListener {
            requireActivity().finish()
            val tempus = Intent(requireActivity(), MainActivity::class.java).apply {
                putExtra("LOGIN_ACTIVITY_INTENT", "open_legacy_login_fragment")
            }
            startActivity(tempus)
        }
    }

    fun initLocalUrlSwitch() {
        binding.serverLocalUrlSwitch.setOnClickListener {
            if (binding.serverLocalUrlSwitch.isChecked) {
                binding.serverLocalUrlFieldContainer.visibility = View.VISIBLE
                // elvis operator because old configs save null
                binding.serverLocalUrlField.setText(serverList[selectedServerPosition].localAddress ?: "")
            } else {
                binding.serverLocalUrlFieldContainer.visibility = View.GONE
                binding.serverLocalUrlField.setText("")
            }

        }
    }

    fun initClientCertSwitch() {
        binding.serverCertSwitch.setOnClickListener {
            if (binding.serverCertSwitch.isChecked) {
                binding.serverCertFieldContainer.visibility = View.VISIBLE
                // elvis operator because old configs save null
                binding.serverCertField.setText(serverList[selectedServerPosition].clientCert ?: "")
            } else {
                binding.serverCertFieldContainer.visibility = View.GONE
                binding.serverCertField.setText("")
            }
        }
    }

    fun initCustomHeadersSwitch() {
        binding.serverHeadersSwitch.setOnClickListener {
            if (binding.serverHeadersSwitch.isChecked) {
                binding.serverHeadersFieldContainer.visibility = View.VISIBLE
                binding.serverHeadersField.setText(serverList[selectedServerPosition].customHeaders ?: "")
            } else {
                // Turning the switch off removes the headers when the server is saved
                binding.serverHeadersFieldContainer.visibility = View.GONE
                binding.serverHeadersField.setText("")
            }
        }
    }

    private fun initKeyboardListener() {
        val footer = binding.footer
        val goToLoginButton = binding.goToLoginButton
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val isKeyboardVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            footer.isVisible = !isKeyboardVisible
            goToLoginButton.isVisible = !isKeyboardVisible
            insets
        }
        binding.root.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(view: View) = ViewCompat.requestApplyInsets(view)
            override fun onViewDetachedFromWindow(view: View) = Unit
        })
    }

    fun initBasicAuthSwitch() {
        val scrollable = binding.scrollable
        val basicAuthFields = binding.serverBasicAuthFieldContainer
        val proxyLoginFields = binding.serverProxyLoginFieldContainer
        val scrollToFields = { basicAuthFields.post { scrollable.smoothScrollTo(0, basicAuthFields.bottom) } }
        binding.serverBasicAuthSwitch.setOnCheckedChangeListener { switch, isChecked ->
            basicAuthFields.isVisible = isChecked
            if (isChecked && switch.isPressed) scrollToFields()
        }
        binding.serverProxyLoginSwitch.setOnCheckedChangeListener { switch, isChecked ->
            proxyLoginFields.isVisible = isChecked
            binding.serverProxyLoginHelp.isVisible = !isChecked
            if (isChecked && switch.isPressed) scrollToFields()
        }
    }

    private fun usesProxyLogin(): Boolean =
        binding.serverBasicAuthSwitch.isChecked && binding.serverProxyLoginSwitch.isChecked

    fun updateLegacySharedPreferences() {

        val s: Server = serverList[selectedServerPosition]

        val serverId: String = s.serverId
        val server: String = s.address
        val user: String = s.username
        val password: String = s.password
        val address: String = s.address
        val localAddress: String = s.localAddress ?: s.address
        val clientCert: String = s.clientCert ?: ""
        val customHeaders: String = s.customHeaders ?: ""
        val basicAuth: Boolean = s.isBasicAuth
        val proxyUsername: String = s.proxyUsername ?: ""
        val proxyPassword: String = s.proxyPassword ?: ""

        App.getInstance().preferences.edit { putString("server_id", serverId) }
        App.getInstance().preferences.edit { putString("server", server) }
        App.getInstance().preferences.edit { putString("user", user) }
        App.getInstance().preferences.edit { putString("password", password) }
        App.getInstance().preferences.edit { putString("in_use_server_address", address) }
        App.getInstance().preferences.edit { putString("local_address", localAddress) }
        App.getInstance().preferences.edit { putString("client_cert", clientCert) }
        App.getInstance().preferences.edit { putString("custom_headers", customHeaders) }
        App.getInstance().preferences.edit { putBoolean("basic_auth", basicAuth) }
        App.getInstance().preferences.edit { putString("proxy_username", proxyUsername) }
        App.getInstance().preferences.edit { putString("proxy_password", proxyPassword) }

        App.getSubsonicClientInstance(true)

    }

    fun initCreateOrUpdateButton() {

        binding.createOrUpdateButton.setOnClickListener {

            if (!inputSanitization()) return@setOnClickListener

            var serverId: String
            if (selectedServerPosition == 0) { // New server, we use db_row_total+1 as primary key
                serverId = (serverList.count() + 1).toString()
            } else { // Known server, we use its original primary key (whatever it is set to)
                serverId = serverList[selectedServerPosition].serverId
            }

            val newServer = serverFromForm(serverId)

            if (selectedServerPosition == 0) {
                serverViewModel.insertServer(newServer)
                Toast.makeText(
                    context,
                    getString(R.string.la_server_toast_created),
                    Toast.LENGTH_SHORT
                ).show()
                updateSelectedServer(0)
            } else {
                serverViewModel.updateServer(newServer)
                Toast.makeText(
                    context,
                    getString(R.string.la_server_toast_updated),
                    Toast.LENGTH_SHORT
                ).show()
                updateSelectedServer(0)
            }
        }
    }

    private fun inputSanitization(): Boolean {

        val errMsgEmpty: String = getString(R.string.la_server_field_server_empty_error)
        val errMsgUrl: String = getString(R.string.la_server_field_server_url_error)
        if (binding.serverNameField.text.toString().isEmpty()) {
            binding.serverNameField.error = errMsgEmpty
            return false
        } else if (binding.serverUserField.text.toString().isEmpty()) {
            binding.serverUserField.error = errMsgEmpty
            return false
        } else if (binding.serverPasswordField.text.toString().isEmpty()) {
            binding.serverPasswordField.error = errMsgEmpty
            return false
        } else if (binding.serverPublicUrlField.text.toString().isEmpty()) {
            binding.serverPublicUrlField.error = errMsgEmpty
            return false
        } else if (!urlSanitization(binding.serverPublicUrlField.text.toString())) {
            binding.serverPublicUrlField.error = errMsgUrl
            return false
        } else if (binding.serverBasicAuthSwitch.isChecked
            && !ServerHeaders.isHttps(binding.serverPublicUrlField.text.toString())
        ) {
            binding.serverPublicUrlField.error = getString(R.string.la_server_field_basic_auth_https_error)
            return false
        } else if (usesProxyLogin() && binding.serverProxyUserField.text.toString().isBlank()) {
            binding.serverProxyUserField.error = errMsgEmpty
            return false
        } else if (usesProxyLogin() && binding.serverProxyPasswordField.text.toString().isBlank()) {
            binding.serverProxyPasswordField.error = errMsgEmpty
            return false
        } else if (binding.serverLocalUrlSwitch.isChecked
            && binding.serverLocalUrlField.text.toString().isEmpty()) {
            binding.serverLocalUrlField.error = errMsgEmpty
            return false
        } else if (binding.serverLocalUrlSwitch.isChecked
            && !urlSanitization(binding.serverLocalUrlField.text.toString())
        ) {
            binding.serverLocalUrlField.error = errMsgUrl
            return false
        } else if (binding.serverHeadersSwitch.isChecked) {
            val invalidLines = CustomHeaders.invalidLineNumbers(binding.serverHeadersField.text.toString())
            if (invalidLines.isNotEmpty()) {
                binding.serverHeadersField.error =
                    getString(R.string.error_custom_headers_invalid, invalidLines.first().toString())
                return false
            }
        }
        return true
    }

    private fun urlSanitization(url: String): Boolean {
        if (!URLUtil.isValidUrl(url)) {
            return false
        } else if (url.toHttpUrlOrNull() == null) {
            return false
        }
        return true
    }

    private fun serverFromForm(serverId: String): Server = Server(
        serverId = serverId,
        serverName = binding.serverNameField.text.toString(),
        username = binding.serverUserField.text.toString(),
        password = binding.serverPasswordField.text.toString(),
        address = binding.serverPublicUrlField.text.toString(),
        localAddress = binding.serverLocalUrlField.text.toString(),
        timestamp = System.currentTimeMillis(),
        isLowSecurity = binding.serverPlaintextPassowrd.isChecked,
        clientCert = binding.serverCertField.text.toString(),
        customHeaders = binding.serverHeadersField.text.toString().trim().ifEmpty { null },
        isBasicAuth = binding.serverBasicAuthSwitch.isChecked,
        proxyUsername = binding.serverProxyUserField.text.toString().trim().takeIf { usesProxyLogin() },
        proxyPassword = binding.serverProxyPasswordField.text.toString().takeIf { usesProxyLogin() }
    )

    // TODO: Test is only enabled for a saved server. It reads the form, so it could also run for
    //  "Add new server" before the first save.
    // TODO: The test client does not use the form's client certificate; TLS uses the certificate
    //  already loaded by ClientCertManager.
    private fun testConnection() {
        if (!inputSanitization()) return

        binding.testButton.isEnabled = false
        Toast.makeText(
            context,
            getString(R.string.la_server_toast_connection_testing),
            Toast.LENGTH_SHORT
        ).show()

        val server = serverFromForm(serverList[selectedServerPosition].serverId)
        val testServer = ServerContext(
            addresses = listOf(server.address, server.localAddress),
            customHeaders = server.customHeaders,
            username = server.username,
            password = server.password,
            basicAuth = server.isBasicAuth,
            proxyUsername = server.proxyUsername,
            proxyPassword = server.proxyPassword
        )
        val testId = ++currentTestId
        ServerHeaders.setTestServer(testServer)

        SystemRepository().checkUserCredential(
            App.getSubsonicClientInstance(server),
            object : SystemCallback {
                override fun onNetworkFailure(exception: Exception) {
                    showTestResult(
                        testId,
                        testServer,
                        R.string.la_server_toast_connection_error,
                        exception.message,
                        Toast.LENGTH_LONG
                    )
                }

                override fun onError(exception: Exception) {
                    val loginFailureId = LoginFailureMessages.forFailure(exception, server.isBasicAuth, server.address)
                    // The server answered, so this is not a network fault. With no network at
                    // all it never answered, and the cache makes a 504 of its own that arrives
                    // here instead of through onNetworkFailure.
                    val messageId = loginFailureId ?: if (CacheUtil.isConnected())
                        R.string.la_server_toast_connection_failure
                    else
                        R.string.la_server_toast_connection_error
                    val detail = if (loginFailureId == null) exception.message else null

                    showTestResult(testId, testServer, messageId, detail, Toast.LENGTH_LONG)
                }

                override fun onSuccess(password: String?, token: String?, salt: String?) {
                    showTestResult(
                        testId,
                        testServer,
                        R.string.la_server_toast_connection_success,
                        null,
                        Toast.LENGTH_SHORT
                    )
                }
            }
        )
    }

    // The answer can arrive after the screen is gone, or after a newer test started. The text is
    // resolved past the guard because getString reaches requireContext, which throws once the
    // fragment is detached.
    private fun showTestResult(
        testId: Int,
        testServer: ServerContext,
        messageId: Int,
        detail: String?,
        duration: Int
    ) {
        ServerHeaders.clearTestServer(testServer)
        if (testId != currentTestId) return
        val binding = _binding ?: return
        binding.testButton.isEnabled = true

        val message = getString(messageId) + if (detail == null) "" else "\n" + detail
        Toast.makeText(context, message, duration).show()
    }

    private fun initClientCertField() {
        val onCertFieldClick = View.OnClickListener {
            val currentBinding = _binding ?: return@OnClickListener
            val currentText = currentBinding.serverCertField.text
            if (currentText.isNullOrEmpty()) {
                android.security.KeyChain.choosePrivateKeyAlias(
                    requireActivity(),
                    { alias ->
                        if (!alias.isNullOrBlank()) {
                            Handler(Looper.getMainLooper()).post {
                                val binding = _binding ?: return@post
                                binding.serverCertField.setText(alias)
                            }
                        }
                    },
                    null, null, null, null
                )
            } else {
                currentBinding.serverCertField.text = null
            }
        }

        binding.serverCertField.showSoftInputOnFocus = false
        binding.serverCertField.setOnClickListener(onCertFieldClick)
        binding.serverCertFieldContainer.setOnClickListener(onCertFieldClick)
    }

    companion object {
        @JvmStatic
        @JvmOverloads
        fun newInstance(singlePageMode: Boolean = false, readOnly: Boolean = false): LoginServerFragment =
            LoginServerFragment().apply {
                arguments = Bundle().apply {
                    putBoolean(ARG_SINGLE_PAGE_MODE, singlePageMode)
                    putBoolean(ARG_READ_ONLY, readOnly)
                }
            }
    }
}


internal class ServerInformationViewModel : ViewModel() {
    val changes: LiveData<Unit> = object : LiveData<Unit>() {
        private val preferences = App.getInstance().preferences
        private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            postValue(Unit)
        }

        override fun onActive() {
            preferences.registerOnSharedPreferenceChangeListener(listener)
            value = Unit
        }

        override fun onInactive() {
            preferences.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }
}
