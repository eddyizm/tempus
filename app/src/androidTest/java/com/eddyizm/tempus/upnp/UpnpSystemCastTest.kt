package com.eddyizm.tempus.upnp

import androidx.mediarouter.media.MediaRouteDiscoveryRequest
import androidx.mediarouter.media.MediaRouteProvider.DynamicGroupRouteController
import androidx.mediarouter.media.MediaRouteProvider.RouteControllerOptions
import androidx.mediarouter.media.MediaRouteSelector
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The provider as Android's output switcher uses it. The renderers are faked, no packet goes out. */
@RunWith(AndroidJUnit4::class)
class UpnpSystemCastTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val kitchen = renderer("Kitchen", 1)
    private val garden = renderer("Garden", 2)
    private val volumeRequests = mutableListOf<Pair<String, Int>>()
    private var playbackReady = true
    private lateinit var provider: UpnpRouteProvider

    @Before
    fun setUp() {
        provider = provider(forSystem = true)
    }

    @After
    fun tearDown() = onMain { provider.release() }

    @Test
    fun onlyTheSystemProviderOffersCastsThatCanMove() {
        assertTrue(provider.descriptor!!.supportsDynamicGroupRoute())

        val inApp = provider(forSystem = false)
        assertFalse(inApp.descriptor!!.supportsDynamicGroupRoute())
        onMain {
            assertNull(inApp.onCreateDynamicGroupRouteController(kitchen.routeId, options(context.packageName)))
            inApp.release()
        }
    }

    @Test
    fun aMovedCastControlsTheNewRenderer() = onMain {
        val cast = cast()
        cast.onSetVolume(10)
        cast.onUpdateMemberRoutes(listOf(garden.routeId))
        cast.onSetVolume(20)

        assertEquals(listOf("Kitchen" to 10, "Garden" to 20), volumeRequests)
    }

    @Test
    fun aCastStaysWhereItIsWhenItCannotMove() = onMain {
        val cast = cast()
        cast.onUpdateMemberRoutes(listOf("unknown"))
        cast.onUpdateMemberRoutes(null)
        playbackReady = false
        cast.onUpdateMemberRoutes(listOf(garden.routeId))
        cast.onSetVolume(10)

        assertEquals(listOf("Kitchen" to 10), volumeRequests)
    }

    @Test
    fun aCastIsRefusedForAnotherAppOrWithoutPlayback() = onMain {
        assertNull(provider.onCreateDynamicGroupRouteController(kitchen.routeId, options("com.example.other")))
        assertNull(provider.onCreateDynamicGroupRouteController("unknown", options(context.packageName)))
        playbackReady = false
        assertNull(provider.onCreateDynamicGroupRouteController(kitchen.routeId, options(context.packageName)))
    }

    private fun cast(): DynamicGroupRouteController {
        val cast = provider.onCreateDynamicGroupRouteController(kitchen.routeId, options(context.packageName))
        assertNotNull("the cast was refused", cast)
        return cast!!
    }

    private fun options(client: String) = RouteControllerOptions.Builder().setClientPackageName(client).build()

    private fun provider(forSystem: Boolean): UpnpRouteProvider {
        val controlPoint = object : UpnpControlPoint() {
            override fun discover(timeoutMillis: Int) = listOf(kitchen, garden)
        }
        lateinit var provider: UpnpRouteProvider
        onMain {
            provider = UpnpRouteProvider(context, controlPoint, forSystem)
            provider.selectionListener = object : UpnpRouteProvider.SelectionListener {
                override fun onRendererSelected(device: UpnpDevice) = Unit
                override fun onRendererUnselected(device: UpnpDevice, reason: Int) = Unit
                override fun acceptsSelection() = playbackReady
                override fun onVolumeRequested(device: UpnpDevice, volume: Int) {
                    volumeRequests += device.friendlyName to volume
                }
            }
            val upnp = MediaRouteSelector.Builder().addControlCategory(UpnpRouteProvider.CATEGORY_UPNP).build()
            provider.onDiscoveryRequestChanged(MediaRouteDiscoveryRequest(upnp, true))
        }
        val deadline = System.currentTimeMillis() + 5_000
        while (provider.descriptor?.routes?.size != 2 && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertEquals("the renderers were not offered", 2, provider.descriptor?.routes?.size)
        return provider
    }

    private fun renderer(name: String, number: Int): UpnpDevice = UpnpDevice.parseDescription(
        """
        <root xmlns="urn:schemas-upnp-org:device-1-0"><device>
        <deviceType>urn:schemas-upnp-org:device:MediaRenderer:1</deviceType>
        <friendlyName>$name</friendlyName><UDN>uuid:$number</UDN><serviceList><service>
        <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType><controlURL>/av</controlURL>
        </service></serviceList></device></root>
        """.trimIndent(),
        "http://192.0.2.$number/"
    ).single()

    private fun onMain(block: () -> Unit) {
        var failure: Throwable? = null
        instrumentation.runOnMainSync { failure = runCatching(block).exceptionOrNull() }
        failure?.let { throw it }
    }
}
