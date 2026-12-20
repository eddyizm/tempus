package com.eddyizm.tempus.service

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.media3.common.HeartRating
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Rating
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.MediaSession.ControllerInfo
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.model.Queue
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.FavoriteRegistry
import com.eddyizm.tempus.util.Preferences
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executor
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify
import org.mockito.kotlin.times
import org.mockito.kotlin.never
import org.mockito.kotlin.same
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic

class BaseSessionCallbackTest {

    @After
    fun dropTheRegistryListener() {
        FavoriteRegistry.onChange = null
        FavoriteRegistry.clear()
    }

    private class RestoreFixture(
        ids: List<String> = listOf("first", "second"),
        lastId: String = "second"
    ) {
        val player = mock<Player>()
        val items = ids.map { MediaItem.Builder().setMediaId(it).build() }
        val tasks = ArrayDeque<Runnable>()
        var resumeFailures = 0
        val restore = QueueRestore(
            main = Executor { it.run() },
            updateWidget = {},
            onPlaybackResumeFailed = { resumeFailures++ },
            background = Executor { tasks.addLast(it) },
            load = { resumeItems(items, Queue(lastId, playingChanged = 12345L)) }
        )

        fun request(forPlayback: Boolean): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val context = mock<Context>()
            val service = mock<BaseMediaService>()
            val session = mock<MediaSession>()
            whenever(context.getString(anyInt())).thenReturn("mock_string")
            whenever(session.player).thenReturn(player)
            whenever(service.queueRestore).thenReturn(restore)
            return mockConstruction(SessionCommand::class.java).use {
                BaseSessionCallback(context, service).onPlaybackResumption(session, mock(), forPlayback)
            }
        }

        fun finishLoad() {
            mockStatic(Preferences::class.java).use {
                tasks.removeFirst().run()
            }
        }
    }

    @Test
    fun playbackResumption_takesOverStartupAndReturnsSavedTrack() {
        val fixture = RestoreFixture()
        fixture.restore.startup(fixture.player)
        val future = fixture.request(true)
        assertEquals(1, fixture.tasks.size)
        fixture.finishLoad()

        val result = future.get()
        assertEquals(listOf("first", "second"), result.mediaItems.map { it.mediaId })
        assertEquals(1, result.startIndex)
        assertEquals(12345L, result.startPositionMs)
        verify(fixture.player, never()).setMediaItems(fixture.items, 1, 12345L)
        verify(fixture.player, never()).prepare()
        verify(fixture.player, never()).play()
    }

    @Test
    fun playbackResumption_missingTrackFallsBackToStart() {
        val fixture = RestoreFixture(lastId = "removed")
        val future = fixture.request(true)
        fixture.finishLoad()
        assertEquals(0, future.get().startIndex)
        assertEquals(0L, future.get().startPositionMs)
    }

    @Test
    fun playbackResumption_emptyQueueFailsWithoutPlaying() {
        val fixture = RestoreFixture(ids = emptyList())
        val future = fixture.request(true)
        fixture.finishLoad()
        assertThrows(ExecutionException::class.java) { future.get() }
        verify(fixture.player, never()).prepare()
        verify(fixture.player, never()).play()
        assertEquals(1, fixture.resumeFailures)
    }

    @Test
    fun playbackResumption_metadataQueryFailureDoesNotStopService() {
        val fixture = RestoreFixture(ids = emptyList())
        val future = fixture.request(false)
        fixture.finishLoad()
        assertThrows(ExecutionException::class.java) { future.get() }
        assertEquals(0, fixture.resumeFailures)
    }

    @Test
    fun playbackResumption_metadataQueryKeepsStartupPaused() {
        val fixture = RestoreFixture()
        fixture.restore.startup(fixture.player)
        val future = fixture.request(false)
        fixture.finishLoad()
        assertEquals("second", future.get().mediaItems[1].mediaId)
        verify(fixture.player).setMediaItems(fixture.items, 1, 12345L)
        verify(fixture.player).prepare()
        verify(fixture.player, never()).play()
        verify(fixture.player, never()).playWhenReady = true
    }

    @Test
    fun playbackResumption_rejectsSavedQueueWhenPlayerPopulatedDuringLoad() {
        val fixture = RestoreFixture()
        fixture.restore.startup(fixture.player)
        val future = fixture.request(true)
        whenever(fixture.player.mediaItemCount).thenReturn(1)
        fixture.finishLoad()
        assertThrows(ExecutionException::class.java) { future.get() }
        verify(fixture.player, never()).setMediaItems(fixture.items, 1, 12345L)
        assertEquals(0, fixture.resumeFailures)
    }

    @Test
    fun playbackResumption_metadataQueryReturnsSavedQueueWhenPlayerPopulated() {
        val fixture = RestoreFixture()
        val future = fixture.request(false)
        whenever(fixture.player.mediaItemCount).thenReturn(1)
        fixture.finishLoad()
        assertEquals(1, future.get().startIndex)
        verify(fixture.player, never()).setMediaItems(fixture.items, 1, 12345L)
    }

    @Test
    fun startup_remapsAfterServerChangeAndPreparesOnceWithoutPlaying() {
        val fixture = RestoreFixture()
        fixture.restore.startup(fixture.player)
        mockStatic(Preferences::class.java).use { preferences ->
            preferences.`when`<String> { Preferences.getInUseServerAddress() }
                .thenReturn("local", "remote")
            fixture.tasks.removeFirst().run()
            verify(fixture.player, never()).prepare()
            fixture.tasks.removeFirst().run()
        }
        verify(fixture.player).setMediaItems(fixture.items, 1, 12345L)
        verify(fixture.player).prepare()
        verify(fixture.player, never()).play()
        verify(fixture.player, never()).playWhenReady = true
    }

    @Test
    fun playbackResumption_destroyCancelsPendingLoad() {
        val fixture = RestoreFixture()
        fixture.restore.startup(fixture.player)
        val future = fixture.request(true)
        fixture.restore.cancel()
        fixture.finishLoad()
        assertTrue(future.isCancelled)
        verify(fixture.player, never()).prepare()
    }

    @Test
    fun updateMediaNotificationCustomLayout_doesNotCrashWhenControllerInfoIsNull() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val player = mock<Player>()
        val mediaMetadata = mock<MediaMetadata>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        whenever(player.mediaMetadata).thenReturn(mediaMetadata)
        whenever(session.mediaNotificationControllerInfo).thenReturn(null)

        mockConstruction(SessionCommand::class.java).use {
            val callback = object : BaseSessionCallback(context, service) {
                fun triggerUpdate() {
                    updateMediaNotificationCustomLayout(session)
                }
            }
            callback.triggerUpdate()
        }
    }

    @Test
    fun onConnect_registersListenerOnlyOnce() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        // Assume NOT a notification controller for simplicity in this test
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, service)
            
            callback.onConnect(session, controller)
            callback.onConnect(session, controller)
            
            // Should be called only once because of currentSession check
            verify(player, times(1)).addListener(any())
        }
    }

    @Test
    fun onConnect_legacyControllersDoNotReceiveTimelineCommand() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(player.mediaItemCount).thenReturn(10)
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)
        whenever(controller.controllerVersion)
            .thenReturn(ControllerInfo.LEGACY_CONTROLLER_VERSION)

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, service)
            callback.carQueue.attach(session)
            callback.carQueue.setCarConnected(true)
            val result = callback.onConnect(session, controller)
            assertSame(callback.legacyPlayerCommands, result.availablePlayerCommands)
        }
    }

    @Test
    fun onConnect_modernControllersKeepTimelineCommand() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)
        whenever(controller.controllerVersion).thenReturn(Int.MAX_VALUE)

        mockConstruction(SessionCommand::class.java).use {
            val result = BaseSessionCallback(context, service).onConnect(session, controller)
            assertSame(
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
                result.availablePlayerCommands
            )
        }
    }

    @Test
    fun onConnect_mediaNotificationControllerDoesNotReceiveTimelineCommand() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()
        val app = mock<App>()
        val preferences = mock<SharedPreferences>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(any())).thenReturn(true)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)
        // Not a legacy controller – the new condition should still strip the timeline
        whenever(controller.controllerVersion).thenReturn(Int.MAX_VALUE)
        whenever(app.preferences).thenReturn(preferences)
        whenever(preferences.getString(any(), any())).thenReturn(null)

        mockStatic(App::class.java).use { appStatic ->
            appStatic.`when`<App> { App.getInstance() }.thenReturn(app)

            mockConstruction(SessionCommand::class.java).use {
                val callback = BaseSessionCallback(context, service)
                val result = callback.onConnect(session, controller)
                assertSame(callback.legacyPlayerCommands, result.availablePlayerCommands)
            }
        }
    }

    @Test
    fun onConnect_notificationControllerInTheCar_getsTheQueue() {
        val context = mock<Context>()
        val session = mock<MediaSession>()
        val player = mock<Player>()
        val notification = mock<ControllerInfo>()
        val app = mock<App>()
        val preferences = mock<SharedPreferences>()
        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(player.mediaItemCount).thenReturn(10)
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(notification)).thenReturn(true)
        whenever(notification.controllerVersion).thenReturn(Int.MAX_VALUE)
        whenever(app.preferences).thenReturn(preferences)

        mockStatic(App::class.java).use { appStatic ->
            appStatic.`when`<App> { App.getInstance() }.thenReturn(app)

            mockConstruction(SessionCommand::class.java).use {
                val callback = BaseSessionCallback(context, mock())
                callback.carQueue.attach(session)
                callback.carQueue.setCarConnected(true)
                val result = callback.onConnect(session, notification)

                assertSame(callback.carQueue.withQueue, result.availablePlayerCommands)
            }
        }
    }

    @Test
    fun carQueueInTheCar_sendsTheNotificationSessionCommands() {
        val context = mock<Context>()
        val session = mock<MediaSession>()
        val player = mock<Player>()
        val notification = mock<ControllerInfo>()
        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(player.mediaItemCount).thenReturn(10)
        whenever(session.player).thenReturn(player)
        whenever(session.mediaNotificationControllerInfo).thenReturn(notification)

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, mock())
            callback.carQueue.attach(session)
            callback.carQueue.setCarConnected(true)

            verify(session).setAvailableCommands(
                same(notification),
                same(callback.mediaNotificationSessionCommands),
                any()
            )
        }
    }

    @Test
    fun handlePlayerChanged_beforeOnConnect_doesNotRegisterListener() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, service)
            
            // 1. Player changes before any controller connects (currentSession is null)
            callback.handlePlayerChanged(null, player)
            
            // 2. Controller connects
            callback.onConnect(session, controller)
            
            // Should be registered ONLY ONCE (by onConnect)
            verify(player, times(1)).addListener(any())
        }
    }

    @Test
    fun handlePlayerChanged_afterOnConnect_movesListener() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val oldPlayer = mock<Player>()
        val newPlayer = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(oldPlayer)
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, service)
            
            // 1. Initial connection
            callback.onConnect(session, controller)
            verify(oldPlayer, times(1)).addListener(any())
            
            // 2. Player changes (e.g. switch to Cast)
            callback.handlePlayerChanged(oldPlayer, newPlayer)
            
            // Should move the listener
            verify(oldPlayer).removeListener(any())
            verify(newPlayer).addListener(any())
        }
    }

    @Test
    fun onConnect_armsTheRegistryListener() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(session.player).thenReturn(player)
        whenever(session.isMediaNotificationController(any())).thenReturn(false)
        whenever(session.isAutomotiveController(any())).thenReturn(false)
        whenever(session.isAutoCompanionController(any())).thenReturn(false)

        FavoriteRegistry.onChange = null

        mockConstruction(SessionCommand::class.java).use {
            val callback = BaseSessionCallback(context, service)
            callback.onConnect(session, controller)

            assertNotNull(FavoriteRegistry.onChange)
        }
    }

    @Test
    fun heartButton_readsTheRegistryWhenTheItemRatingIsStale() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val player = mock<Player>()
        val app = mock<App>()
        val preferences = mock<SharedPreferences>()
        val extras = mock<Bundle>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(extras.getString("type")).thenReturn(Constants.MEDIA_TYPE_MUSIC)
        whenever(preferences.getString(any(), any())).thenReturn("[heartID]")
        whenever(app.preferences).thenReturn(preferences)

        // The item was loaded before the star, so its own rating is the stale half of the bug.
        val metadata = MediaMetadata.Builder()
            .setExtras(extras)
            .setUserRating(HeartRating(false))
            .build()
        val item = MediaItem.Builder().setMediaId("song1").setMediaMetadata(metadata).build()
        whenever(player.currentMediaItem).thenReturn(item)
        whenever(player.mediaMetadata).thenReturn(metadata)

        FavoriteRegistry.set(FavoriteRegistry.Kind.SONG, "song1", true)

        mockStatic(App::class.java).use { appStatic ->
            appStatic.`when`<App> { App.getInstance() }.thenReturn(app)

            mockConstruction(SessionCommand::class.java).use {
                val callback = object : BaseSessionCallback(context, service) {
                    fun firstButton() = buildCustomLayout(player).first()
                }

                assertEquals(R.drawable.ic_favorite, callback.firstButton().iconResId)
            }
        }
    }
    @Test
    fun heartTap_sendsUnstarWhenTheRegistrySaysStarredAndTheItemRatingIsStale() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val session = mock<MediaSession>()
        val controller = mock<ControllerInfo>()
        val player = mock<Player>()
        val extras = mock<Bundle>()

        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(extras.getString("type")).thenReturn(Constants.MEDIA_TYPE_MUSIC)
        whenever(session.player).thenReturn(player)

        // The item was loaded before the star, so its own rating is the stale half of the bug.
        val metadata = MediaMetadata.Builder()
            .setExtras(extras)
            .setUserRating(HeartRating(false))
            .build()
        val item = MediaItem.Builder().setMediaId("song1").setMediaMetadata(metadata).build()
        whenever(player.currentMediaItem).thenReturn(item)
        whenever(player.mediaMetadata).thenReturn(metadata)

        FavoriteRegistry.set(FavoriteRegistry.Kind.SONG, "song1", true)

        val sent = mutableListOf<HeartRating>()
        val command = SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_HEART_ON, mock<Bundle>())

        mockConstruction(SessionCommand::class.java).use {
            val callback = object : BaseSessionCallback(context, service) {
                override fun onSetRating(
                    session: MediaSession,
                    controller: ControllerInfo,
                    rating: Rating
                ): ListenableFuture<SessionResult> {
                    sent.add(rating as HeartRating)
                    return Futures.immediateFuture(mock<SessionResult>())
                }
            }

            callback.onCustomCommand(session, controller, command, mock<Bundle>())
        }

        assertEquals(1, sent.size)
        assertFalse(sent[0].isHeart)
    }

    @Test
    fun stopInteraction_marksThePlayerStopped() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val commands = mock<Player.Commands>()
        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(commands.contains(Player.COMMAND_STOP)).thenReturn(true)
        val session = sessionWithPlayerIn(Player.STATE_IDLE)

        mockConstruction(SessionCommand::class.java).use {
            BaseSessionCallback(context, service).onPlayerInteractionFinished(session, mock(), commands)
        }

        verify(service).stoppedSinceError = true
    }

    @Test
    fun stopBatchedWithPlay_leavesThePlayerUnmarked() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val commands = mock<Player.Commands>()
        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(commands.contains(Player.COMMAND_STOP)).thenReturn(true)
        val session = sessionWithPlayerIn(Player.STATE_BUFFERING)

        mockConstruction(SessionCommand::class.java).use {
            BaseSessionCallback(context, service).onPlayerInteractionFinished(session, mock(), commands)
        }

        verify(service, never()).stoppedSinceError = true
    }

    private fun sessionWithPlayerIn(state: Int): MediaSession {
        val session = mock<MediaSession>()
        val player = mock<Player>()
        whenever(player.playbackState).thenReturn(state)
        whenever(session.player).thenReturn(player)
        return session
    }

    @Test
    fun interactionWithoutStop_leavesThePlayerUnmarked() {
        val context = mock<Context>()
        val service = mock<BaseMediaService>()
        val commands = mock<Player.Commands>()
        whenever(context.getString(anyInt())).thenReturn("mock_string")
        whenever(commands.contains(Player.COMMAND_PLAY_PAUSE)).thenReturn(true)

        mockConstruction(SessionCommand::class.java).use {
            BaseSessionCallback(context, service).onPlayerInteractionFinished(mock(), mock(), commands)
        }

        verify(service, never()).stoppedSinceError = true
        verify(service, never()).stoppedSinceError = false
    }
}
