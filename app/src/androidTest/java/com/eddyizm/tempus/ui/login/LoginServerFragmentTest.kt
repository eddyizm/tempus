package com.eddyizm.tempus.ui.login

import android.content.Intent
import android.view.View
import android.widget.EditText
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.navigation.fragment.NavHostFragment
import androidx.preference.Preference
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eddyizm.tempus.R
import com.eddyizm.tempus.databinding.FragmentLoginServerBinding
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.ui.fragment.SettingsContainerFragment
import com.eddyizm.tempus.util.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class LoginServerFragmentTest {
    @Test
    fun settingsShowsOnlyConnectionDetailsAndReturnsWhenTheActiveServerChanges() {
        val originalId = Preferences.getServerId()
        val originalAddress = Preferences.getServer()
        val originalHeaders = Preferences.getCustomHeaders()
        val originalCertificate = Preferences.getClientCert()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                // A legacy session has no server ID, and still has its effective session URL.
                scenario.onActivity { activity ->
                    Preferences.setServerId(null)
                    Preferences.setServer("http://demo:secret@127.0.0.1:1/music?token=secret#secret")
                    Preferences.setCustomHeaders("X-Demo: secret")
                    Preferences.setClientCert("demo-certificate")
                    activity.navController.navigate(R.id.settingsFragment)
                }
                scenario.onActivity { activity ->
                    val settings = navHost(activity).childFragmentManager.primaryNavigationFragment!!
                    val preferences = settings.childFragmentManager
                        .findFragmentById(R.id.settings_container) as SettingsContainerFragment
                    preferences.findPreference<Preference>("connection_information")!!.performClick()
                }
                scenario.onActivity { activity ->
                    assertEquals(R.id.connectionInformationFragment, activity.navController.currentDestination?.id)
                    val fragment = navHost(activity).childFragmentManager.primaryNavigationFragment!!
                    val binding = FragmentLoginServerBinding.bind(fragment.requireView())
                    val unavailable = activity.getString(R.string.connection_unavailable)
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
                    val configured = activity.getString(R.string.connection_configured)
                    assertTrue(binding.connectionHeadersStatus.text.endsWith("\n$configured"))
                    assertTrue(binding.connectionCertificateStatus.text.endsWith("\n$configured"))
                    Preferences.setCustomHeaders(null)
                    Preferences.setClientCert("")
                }
                scenario.onActivity { activity ->
                    val fragment = navHost(activity).childFragmentManager.primaryNavigationFragment!!
                    val binding = FragmentLoginServerBinding.bind(fragment.requireView())
                    val notConfigured = activity.getString(R.string.connection_not_configured)
                    assertTrue(binding.connectionHeadersStatus.text.endsWith("\n$notConfigured"))
                    assertTrue(binding.connectionCertificateStatus.text.endsWith("\n$notConfigured"))
                    Preferences.setServerId("another-demo-server")
                }
                scenario.onActivity { activity ->
                    assertEquals(R.id.settingsFragment, activity.navController.currentDestination?.id)
                }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                Preferences.setServerId(originalId)
                Preferences.setServer(originalAddress)
                Preferences.setCustomHeaders(originalHeaders)
                Preferences.setClientCert(originalCertificate)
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
                assertEquals(View.GONE, activity.findViewById<View>(R.id.connectionDetails).visibility)
            }
        }
    }

    private fun navHost(activity: MainActivity) =
        activity.supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
}
