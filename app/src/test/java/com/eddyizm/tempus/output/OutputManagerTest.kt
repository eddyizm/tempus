package com.eddyizm.tempus.output

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class OutputManagerTest {

    private class FakeSession(override var player: Player) : OutputManager.Session {
        val changes = mutableListOf<Pair<Player, Player>>()

        override fun onPlayerChanged(oldPlayer: Player, newPlayer: Player) {
            changes += oldPlayer to newPlayer
        }
    }

    private class FakeOutput(
        override val pausesPhoneOnDrop: Boolean,
        private val events: MutableList<String> = mutableListOf(),
        override val carriesRepeatMode: Boolean = false,
    ) : PlaybackOutput {
        lateinit var listener: PlaybackOutput.Listener
        val loads = mutableListOf<Pair<Player, Boolean>>()
        val stoodDown = mutableListOf<Player>()
        var releases = 0

        override fun start(listener: PlaybackOutput.Listener) {
            this.listener = listener
        }

        override fun beforeLoad(player: Player, playWhenReady: Boolean) {
            events += "beforeLoad"
            loads += player to playWhenReady
        }

        override fun standDown(player: Player) {
            stoodDown += player
            player.release()
        }

        override fun release() {
            releases++
        }

        fun connect(player: Player) = listener.onConnected(this, player)

        fun drop(player: Player, switching: Boolean = false) = listener.onDropped(this, player, switching)

        fun fail() = listener.onConnectFailed(this)

        fun resumePhone() = listener.onResumePhone(this)
    }

    private val first = mock<MediaItem>()
    private val second = mock<MediaItem>()

    private fun queuedPlayer(playing: Boolean, player: Player = mock()): Player {
        var stopped = false
        whenever(player.mediaItemCount).thenAnswer { if (stopped) 0 else 2 }
        whenever(player.getMediaItemAt(0)).thenReturn(first)
        whenever(player.getMediaItemAt(1)).thenReturn(second)
        whenever(player.currentMediaItemIndex).thenAnswer { if (stopped) 0 else 1 }
        whenever(player.currentPosition).thenAnswer { if (stopped) 0L else 5_000L }
        whenever(player.playWhenReady).thenAnswer { !stopped && playing }
        doAnswer { stopped = true }.whenever(player).stop()
        return player
    }

    private fun offersRepeat(player: Player, repeatMode: Int) {
        whenever(player.isCommandAvailable(Player.COMMAND_SET_REPEAT_MODE)).thenReturn(true)
        whenever(player.repeatMode).thenReturn(repeatMode)
    }

    @Test
    fun connectFromThePhoneMovesQueuePositionAndPlayState() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val renderer = mock<Player>()

        upnp.connect(renderer)

        inOrder(phone, renderer) {
            verify(phone).stop()
            verify(renderer).setMediaItems(listOf(first, second), 1, 5_000L)
            verify(renderer).playWhenReady = true
            verify(renderer).prepare()
        }
        assertSame(renderer, session.player)
        assertEquals(listOf(phone to renderer), session.changes)
    }

    @Test
    fun resumePhonePlaysOnlyWhileThePhoneHoldsTheSession() {
        val phone = mock<Player>()
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val renderer = queuedPlayer(playing = true)

        upnp.connect(renderer)
        upnp.resumePhone()
        verify(phone, never()).play()

        upnp.drop(renderer)
        upnp.resumePhone()
        verify(phone).play()
    }

    @Test
    fun beforeLoadRunsBeforeTheQueueIsLoaded() {
        val events = mutableListOf<String>()
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val cast = FakeOutput(pausesPhoneOnDrop = false, events).also(manager::register)
        val receiver = mock<Player>()
        doAnswer { events += "setMediaItems" }.whenever(receiver)
            .setMediaItems(any<List<MediaItem>>(), any<Int>(), any<Long>())

        cast.connect(receiver)

        assertEquals(listOf("beforeLoad", "setMediaItems"), events)
        assertEquals(listOf(receiver to true), cast.loads)
    }

    @Test
    fun dropOfAPausingOutputBringsPlaybackHomePaused() {
        val phone = mock<Player>()
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        upnp.connect(renderer)

        upnp.drop(renderer)

        verify(phone).setMediaItems(listOf(first, second), 1, 5_000L)
        verify(phone).playWhenReady = false
        verify(phone, never()).playWhenReady = true
        assertSame(phone, session.player)
        assertEquals(renderer to phone, session.changes.last())
        upnp.connect(mock())
        assertEquals(emptyList<Player>(), upnp.stoodDown)
    }

    @Test
    fun dropOfACarryingOutputKeepsThePlayState() {
        val phone = queuedPlayer(playing = false)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val receiver = queuedPlayer(playing = true)
        cast.connect(receiver)

        cast.drop(receiver)

        verify(phone).setMediaItems(listOf(first, second), 1, 5_000L)
        verify(phone).playWhenReady = true
        verify(receiver, never()).release()
        assertSame(phone, session.player)
    }

    @Test
    fun dropOfAPausedCarryingOutputLeavesThePhonePaused() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val receiver = queuedPlayer(playing = false)
        cast.connect(receiver)

        cast.drop(receiver)

        verify(phone).setMediaItems(listOf(first, second), 1, 5_000L)
        verify(phone).playWhenReady = false
        verify(phone, never()).playWhenReady = true
        assertSame(phone, session.player)
    }

    @Test
    fun castDropAfterUpnpTookOverIsIgnored() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val receiver = queuedPlayer(playing = true)
        val renderer = mock<Player>()
        cast.connect(receiver)
        upnp.connect(renderer)

        cast.drop(receiver)

        assertSame(renderer, session.player)
        assertEquals(listOf(phone to receiver, receiver to renderer), session.changes)
        assertEquals(listOf(receiver), cast.stoodDown)
        assertEquals(emptyList<Player>(), upnp.stoodDown)
        verify(phone, never()).setMediaItems(any<List<MediaItem>>(), any<Int>(), any<Long>())
    }

    @Test
    fun switchingRenderersKeepsTheSessionOnTheNewOne() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val rendererA = queuedPlayer(playing = true)
        val rendererB = mock<Player>()
        upnp.connect(rendererA)
        upnp.connect(rendererB)

        upnp.drop(rendererA)

        assertSame(rendererB, session.player)
        assertEquals(listOf(rendererA), upnp.stoodDown)
        inOrder(rendererA) {
            verify(rendererA).stop()
            verify(rendererA).release()
        }
        verify(phone, never()).setMediaItems(any<List<MediaItem>>(), any<Int>(), any<Long>())
    }

    @Test
    fun connectOfThePlayerHoldingTheSessionDoesNothing() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val receiver = mock<Player>()
        cast.connect(receiver)

        cast.connect(receiver)

        verify(receiver, times(1)).setMediaItems(any<List<MediaItem>>(), any<Int>(), any<Long>())
        verify(receiver, never()).stop()
        assertEquals(1, session.changes.size)
        assertEquals(1, cast.loads.size)
    }

    @Test
    fun switchAwayFromAPlayingOutputStartsTheNextOnePlaying() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer, switching = true)

        cast.connect(receiver)

        verify(phone, never()).playWhenReady = true
        verify(receiver).playWhenReady = true
        assertEquals(listOf(receiver to true), cast.loads)
        assertSame(receiver, session.player)
    }

    @Test
    fun switchAwayFromAPausedOutputStartsTheNextOnePaused() {
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = false)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer, switching = true)

        cast.connect(receiver)

        verify(receiver).playWhenReady = false
        verify(receiver, never()).playWhenReady = true
        assertEquals(listOf(receiver to false), cast.loads)
    }

    @Test
    fun dropThatIsNotASwitchLeavesTheNextOutputPaused() {
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer)

        cast.connect(receiver)

        verify(receiver).playWhenReady = false
        verify(receiver, never()).playWhenReady = true
    }

    @Test
    fun playOnThePhoneAfterASwitchForgetsTheSwitch() {
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val phoneListener = argumentCaptor<Player.Listener>()
        verify(phone).addListener(phoneListener.capture())
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer, switching = true)

        phoneListener.firstValue.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        phoneListener.firstValue.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        cast.connect(receiver)

        verify(receiver).playWhenReady = false
        verify(receiver, never()).playWhenReady = true
    }

    @Test
    fun failedConnectAfterASwitchForgetsTheSwitch() {
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer, switching = true)

        cast.fail()
        cast.connect(receiver)

        verify(receiver).playWhenReady = false
        verify(receiver, never()).playWhenReady = true
    }

    @Test
    fun failedConnectWithNoSwitchChangesNothingElse() {
        val phone = queuedPlayer(playing = false)
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = false)
        val receiver = mock<Player>()
        upnp.connect(renderer)
        clearInvocations(phone, renderer)

        cast.fail()
        verifyNoInteractions(phone, renderer)
        assertEquals(0, cast.releases)
        cast.connect(receiver)

        verify(phone, never()).playWhenReady = true
        verify(renderer, never()).playWhenReady = true
        verify(receiver).playWhenReady = false
        verify(receiver, never()).playWhenReady = true
        assertEquals(listOf(renderer), upnp.stoodDown)
    }

    @Test
    fun switchCarriesToOneConnectOnly() {
        val phone = queuedPlayer(playing = true)
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        val receiver = queuedPlayer(playing = false)
        val nextRenderer = mock<Player>()
        upnp.connect(renderer)
        upnp.drop(renderer, switching = true)
        cast.connect(receiver)

        upnp.connect(nextRenderer)

        verify(nextRenderer).playWhenReady = false
        verify(nextRenderer, never()).playWhenReady = true
    }

    @Test
    fun nothingMovesAfterRelease() {
        val phone = queuedPlayer(playing = true)
        val session = FakeSession(phone)
        val manager = OutputManager(phone, session)
        val upnp = FakeOutput(pausesPhoneOnDrop = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        upnp.connect(renderer)

        manager.release()
        upnp.drop(renderer)
        cast.connect(mock())

        assertSame(renderer, session.player)
        assertEquals(1, session.changes.size)
        assertEquals(1, upnp.releases)
        assertEquals(1, cast.releases)
    }

    @Test
    fun connectToARendererCarriesThePhonesRepeatBeforeTheQueueIsLoaded() {
        val phone = queuedPlayer(playing = true).also { offersRepeat(it, Player.REPEAT_MODE_ONE) }
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true, carriesRepeatMode = true).also(manager::register)
        val renderer = mock<Player>()

        upnp.connect(renderer)

        inOrder(renderer) {
            verify(renderer).repeatMode = Player.REPEAT_MODE_ONE
            verify(renderer).setMediaItems(listOf(first, second), 1, 5_000L)
        }
    }

    @Test
    fun dropOfARendererCarriesItsRepeatHome() {
        val phone = mock<Player>().also { offersRepeat(it, Player.REPEAT_MODE_OFF) }
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true, carriesRepeatMode = true).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        offersRepeat(renderer, Player.REPEAT_MODE_ALL)
        upnp.connect(renderer)

        upnp.drop(renderer)

        verify(phone).repeatMode = Player.REPEAT_MODE_ALL
    }

    @Test
    fun dropOfARendererWithNoRepeatLeavesThePhonesRepeat() {
        val phone = mock<Player>().also { offersRepeat(it, Player.REPEAT_MODE_ONE) }
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true, carriesRepeatMode = true).also(manager::register)
        val renderer = queuedPlayer(playing = true)
        upnp.connect(renderer)

        upnp.drop(renderer)

        verify(phone, never()).repeatMode = Player.REPEAT_MODE_OFF
    }

    @Test
    fun castConnectFromARendererCarriesItsRepeat() {
        val phone = mock<Player>()
        val manager = OutputManager(phone, FakeSession(phone))
        val upnp = FakeOutput(pausesPhoneOnDrop = true, carriesRepeatMode = true).also(manager::register)
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val renderer = queuedPlayer(playing = true).also { offersRepeat(it, Player.REPEAT_MODE_ALL) }
        val receiver = mock<Player>()
        upnp.connect(renderer)

        cast.connect(receiver)

        verify(receiver).repeatMode = Player.REPEAT_MODE_ALL
    }

    @Test
    fun castConnectLeavesRepeatAlone() {
        val phone = queuedPlayer(playing = true).also { offersRepeat(it, Player.REPEAT_MODE_ONE) }
        val manager = OutputManager(phone, FakeSession(phone))
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val receiver = mock<Player>()

        cast.connect(receiver)

        verify(receiver, never()).repeatMode = any()
    }

    @Test
    fun castDropLeavesThePhonesRepeatAlone() {
        val phone = queuedPlayer(playing = true).also { offersRepeat(it, Player.REPEAT_MODE_ONE) }
        val manager = OutputManager(phone, FakeSession(phone))
        val cast = FakeOutput(pausesPhoneOnDrop = false).also(manager::register)
        val receiver = queuedPlayer(playing = true).also { offersRepeat(it, Player.REPEAT_MODE_ALL) }
        cast.connect(receiver)

        cast.drop(receiver)

        verify(phone, never()).repeatMode = any()
    }
}
