package com.eddyizm.tempus.upnp

import androidx.mediarouter.media.MediaRouter
import org.junit.After
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class UpnpRoutesTest {

    private val playback = mock<UpnpRouteProvider.SelectionListener>().also { UpnpRoutes.playback = it }
    private val device = mock<UpnpDevice>()

    @After
    fun tearDown() {
        UpnpRoutes.playback = null
    }

    @Test
    fun losingTheProviderEndsTheCastOnIt() {
        UpnpRoutes.onRendererSelected(device)
        UpnpRoutes.onProviderGone()
        verify(playback).onRendererUnselected(device, MediaRouter.UNSELECT_REASON_STOPPED)
    }

    @Test
    fun losingTheProviderAfterTheCastEndedDoesNothing() {
        UpnpRoutes.onRendererSelected(device)
        UpnpRoutes.onRendererUnselected(device, MediaRouter.UNSELECT_REASON_UNKNOWN)
        UpnpRoutes.onProviderGone()
        verify(playback, never()).onRendererUnselected(any(), org.mockito.kotlin.eq(MediaRouter.UNSELECT_REASON_STOPPED))
    }
}
