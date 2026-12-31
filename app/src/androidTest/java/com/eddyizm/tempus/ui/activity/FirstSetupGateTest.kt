package com.eddyizm.tempus.ui.activity

import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.ui.login.LoginActivity
import com.eddyizm.tempus.util.Preferences
import com.google.android.material.tabs.TabLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FirstSetupGateTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext

    @Test
    fun firstSetupDefaultsToTrue() {
        val original = Preferences.isFirstSetup()
        try {
            App.getInstance().preferences.edit().remove("is_first_setup").commit()
            assertTrue(Preferences.isFirstSetup())
        } finally {
            Preferences.setFirstSetup(original)
        }
    }

    @Test
    fun mainActivityRedirectsToLoginActivityDuringFirstSetup() {
        val original = Preferences.isFirstSetup()
        val monitor = instrumentation.addMonitor(LoginActivity::class.java.name, null, false)
        try {
            Preferences.setFirstSetup(true)
            ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
                val login = monitor.waitForActivityWithTimeout(5000)
                assertNotNull("LoginActivity should be started during first setup", login)
                assertEquals(Lifecycle.State.DESTROYED, scenario.state)
                instrumentation.runOnMainSync { login!!.finish() }
            }
        } finally {
            instrumentation.removeMonitor(monitor)
            Preferences.setFirstSetup(original)
        }
    }

    @Test
    fun mainActivityStaysOpenAfterFirstSetup() {
        val original = Preferences.isFirstSetup()
        val monitor = instrumentation.addMonitor(LoginActivity::class.java.name, null, false)
        try {
            Preferences.setFirstSetup(false)
            ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
                assertEquals(Lifecycle.State.RESUMED, scenario.state)
                assertNull("LoginActivity should not be started after first setup", monitor.lastActivity)
            }
        } finally {
            instrumentation.removeMonitor(monitor)
            Preferences.setFirstSetup(original)
        }
    }

    @Test
    fun fullFormLoginActivityShowsAllTabs() {
        val intent = Intent(context, LoginActivity::class.java)
            .putExtra("HIDE_TAB_LAYOUT", false)
            .putExtra("HIDE_TOPAPPBAR_LAYOUT", true)
            .putExtra("SELECT_FRAGMENT", LoginActivity.GREETER_FRAGMENT)
            .putExtra("READ_ONLY", false)
        ActivityScenario.launch<LoginActivity>(intent).use { scenario ->
            scenario.onActivity { activity ->
                val tabs = activity.findViewById<TabLayout>(R.id.tabLayout)
                assertEquals(android.view.View.VISIBLE, tabs.visibility)
                assertEquals(5, tabs.tabCount)
            }
        }
    }
}
