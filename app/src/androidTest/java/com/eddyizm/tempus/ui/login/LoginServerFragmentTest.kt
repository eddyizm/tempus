package com.eddyizm.tempus.ui.login

import android.content.Intent
import android.view.View
import android.widget.EditText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.databinding.FragmentLoginServerBinding
import com.eddyizm.tempus.util.Preferences
import com.google.android.material.appbar.MaterialToolbar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginServerFragmentTest {
    @Test
    fun showsOnlyConfiguredOptionsAndHighlightsEffectiveAddress() {
        val originalSelection = App.getInstance().preferences.getString("in_use_server_address", null)
        val originalId = Preferences.getServerId()
        val originalAddress = Preferences.getServer()
        val originalHeaders = Preferences.getCustomHeaders()
        val originalCertificate = Preferences.getClientCert()
        val originalBasicAuth = Preferences.isBasicAuth()
        val originalProxyUsername = Preferences.getProxyUsername()
        try {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.runOnMainSync {
                Preferences.setServerId(null)
                Preferences.setServer("http://demo:secret@127.0.0.1:1/music?token=secret#secret")
                Preferences.setInUseServerAddress(null)
                Preferences.setCustomHeaders("X-Demo: secret")
                Preferences.setClientCert("demo-certificate")
                Preferences.setBasicAuth(true)
                Preferences.setProxyUsername("proxy")
            }
            val intent = Intent(instrumentation.targetContext, LoginActivity::class.java)
                .putExtra("HIDE_TAB_LAYOUT", true)
                .putExtra("HIDE_TOPAPPBAR_LAYOUT", false)
                .putExtra("SELECT_FRAGMENT", LoginActivity.SERVERS_FRAGMENT)
                .putExtra("READ_ONLY", true)
            ActivityScenario.launch<LoginActivity>(intent).use { scenario ->
                scenario.onActivity { activity ->
                    val toolbar = activity.findViewById<MaterialToolbar>(R.id.topAppBar)
                    assertEquals(activity.getString(R.string.la_server_information_title), toolbar.title.toString())
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.tabLayout).visibility)
                    val fragment = activity.supportFragmentManager.fragments
                        .filterIsInstance<LoginServerFragment>().single()
                    val binding = FragmentLoginServerBinding.bind(fragment.requireView())
                    val unavailable = activity.getString(R.string.la_server_information_unavailable)
                    assertEquals(unavailable, binding.serverNameField.text.toString())
                    assertEquals("http://127.0.0.1:1/music", binding.serverPublicUrlField.text.toString())
                    assertEquals(View.GONE, binding.serversListContainer.visibility)
                    assertEquals(View.GONE, binding.footer.visibility)
                    assertEquals(View.GONE, binding.goToLoginButton.visibility)
                    assertEquals(View.GONE, binding.serverPasswordFieldContainer.visibility)
                    assertTrue(binding.serverPasswordField.text.isNullOrEmpty())
                    assertTrue(binding.serverHeadersField.text.isNullOrEmpty())
                    assertTrue(binding.serverCertField.text.isNullOrEmpty())
                    assertFalse(binding.serverPublicUrlField.isFocusable)
                    assertNull(binding.serverPublicUrlField.keyListener)
                    assertEquals(activity.getString(R.string.la_server_address_in_use),
                        binding.serverPublicUrlFieldContainer.helperText?.toString())
                    assertEquals(View.VISIBLE, binding.serverHeadersSwitch.visibility)
                    assertEquals(View.VISIBLE, binding.serverCertSwitch.visibility)
                    assertFalse(binding.serverCertSwitch.isEnabled)
                    assertEquals(View.GONE, binding.serverBasicAuthSwitch.visibility)
                    assertEquals(View.GONE, binding.serverBasicAuthFieldContainer.visibility)
                    assertEquals(View.VISIBLE, binding.serverBasicAuthInformation.visibility)
                    assertEquals(View.VISIBLE, binding.serverProxyLoginInformation.visibility)
                    assertEquals(View.VISIBLE, binding.serverProxyUserInformationContainer.visibility)
                    assertEquals("proxy", binding.serverProxyUserInformation.text.toString())
                    assertFalse(binding.serverProxyUserInformation.isFocusable)
                    Preferences.setCustomHeaders(null)
                    Preferences.setClientCert("")
                    Preferences.setBasicAuth(false)
                }
                scenario.onActivity { activity ->
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.server_headers_switch).visibility)
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.server_cert_switch).visibility)
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.server_basic_auth_information).visibility)
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.server_proxy_login_information).visibility)
                    assertEquals(View.GONE, activity.findViewById<View>(R.id.server_proxy_user_information_container).visibility)
                }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                Preferences.setServerId(originalId)
                Preferences.setServer(originalAddress)
                Preferences.setInUseServerAddress(originalSelection)
                Preferences.setCustomHeaders(originalHeaders)
                Preferences.setClientCert(originalCertificate)
                Preferences.setBasicAuth(originalBasicAuth)
                Preferences.setProxyUsername(originalProxyUsername)
            }
        }
    }

    @Test
    fun loginActivityStillShowsTheEditableServerForm() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = Intent(context, LoginActivity::class.java)
            .putExtra("SELECT_FRAGMENT", LoginActivity.SERVERS_FRAGMENT)
        ActivityScenario.launch<LoginActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val field = activity.findViewById<EditText>(R.id.server_public_url_field)
                assertTrue(field.isFocusable)
                assertTrue(field.keyListener != null)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.serversListContainer).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.server_password_field_container).visibility)
                assertEquals(View.VISIBLE, activity.findViewById<View>(R.id.footer).visibility)
            }
        }
    }
}
