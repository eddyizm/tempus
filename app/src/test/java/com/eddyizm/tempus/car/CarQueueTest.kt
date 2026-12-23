package com.eddyizm.tempus.car

import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.SessionCommands
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CarQueueTest {

    private val sessionCommands = mock<SessionCommands>()
    private val withoutQueue: Player.Commands =
        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
            .remove(Player.COMMAND_GET_TIMELINE)
            .build()
    private val player = mock<Player>()
    private val session = mock<MediaSession>()
    private val notification = mock<ControllerInfo>()
    private val carQueue = CarQueue(sessionCommands, withoutQueue)

    private fun queueOf(size: Int) {
        whenever(player.mediaItemCount).thenReturn(size)
    }

    private fun attached(): CarQueue {
        whenever(session.player).thenReturn(player)
        whenever(session.mediaNotificationControllerInfo).thenReturn(notification)
        carQueue.attach(session)
        return carQueue
    }

    private fun sentCommands(count: Int): List<Player.Commands> {
        val commands = argumentCaptor<Player.Commands>()
        verify(session, times(count))
            .setAvailableCommands(eq(notification), eq(sessionCommands), commands.capture())
        return commands.allValues
    }

    @Test
    fun carConnected_givesTheNotificationControllerTheQueue() {
        queueOf(CAR_QUEUE_LIMIT)
        attached().setCarConnected(true)

        assertSame(carQueue.withQueue, sentCommands(1).last())
    }

    @Test
    fun carConnected_withAQueueOverTheLimit_keepsTheQueueWithheld() {
        queueOf(CAR_QUEUE_LIMIT + 1)
        attached().setCarConnected(true)

        verify(session, never()).setAvailableCommands(any(), any(), any())
    }

    @Test
    fun carDisconnected_takesTheQueueBack() {
        queueOf(10)
        attached().setCarConnected(true)
        carQueue.setCarConnected(false)

        assertSame(withoutQueue, sentCommands(2).last())
    }

    @Test
    fun queueGrowingPastTheLimitInTheCar_takesTheQueueBack() {
        queueOf(10)
        attached().setCarConnected(true)
        queueOf(CAR_QUEUE_LIMIT + 1)
        carQueue.onTimelineChanged(mock<Timeline>(), Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)

        assertSame(withoutQueue, sentCommands(2).last())
    }

    @Test
    fun queueShrinkingUnderTheLimitInTheCar_showsTheQueue() {
        queueOf(CAR_QUEUE_LIMIT + 1)
        attached().setCarConnected(true)
        queueOf(CAR_QUEUE_LIMIT)
        carQueue.onTimelineChanged(mock<Timeline>(), Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)

        assertSame(carQueue.withQueue, sentCommands(1).last())
    }

    @Test
    fun carConnectedBeforeTheNotificationController_hidesALaterQueueOverTheLimit() {
        queueOf(10)
        whenever(session.player).thenReturn(player)
        carQueue.attach(session)
        carQueue.setCarConnected(true)
        verify(session, never()).setAvailableCommands(any(), any(), any())

        whenever(session.mediaNotificationControllerInfo).thenReturn(notification)
        assertSame(carQueue.withQueue, carQueue.connectNotificationController(session))

        queueOf(CAR_QUEUE_LIMIT + 1)
        carQueue.onTimelineChanged(mock<Timeline>(), Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)

        assertSame(withoutQueue, sentCommands(1).last())
    }

    @Test
    fun notificationControllerConnectingOutOfTheCar_getsNoQueue() {
        queueOf(10)
        attached()

        assertSame(withoutQueue, carQueue.connectNotificationController(session))
    }

    @Test
    fun notificationControllerConnectingInTheCar_withAQueueOverTheLimit_getsNoQueue() {
        queueOf(CAR_QUEUE_LIMIT + 1)
        attached().setCarConnected(true)

        assertSame(withoutQueue, carQueue.connectNotificationController(session))
    }

    @Test
    fun notificationControllerReconnectingAfterTheCarLeft_getsNoQueue() {
        queueOf(10)
        attached().setCarConnected(true)
        whenever(session.mediaNotificationControllerInfo).thenReturn(null)
        carQueue.setCarConnected(false)

        assertSame(withoutQueue, carQueue.connectNotificationController(session))
    }

    @Test
    fun follow_movesTheListenerToTheNewPlayer() {
        val first = mock<Player>()
        val second = mock<Player>()

        carQueue.follow(first)
        carQueue.follow(second)
        carQueue.follow(second)

        verify(first).addListener(carQueue)
        verify(first).removeListener(carQueue)
        verify(second, times(1)).addListener(carQueue)
        verify(second, never()).removeListener(carQueue)
    }
}
