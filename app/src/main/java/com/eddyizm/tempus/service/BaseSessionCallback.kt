package com.eddyizm.tempus.service

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.HeartRating
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.Rating
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.subsonic.base.ApiResponse
import com.eddyizm.tempus.subsonic.models.ResponseStatus
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.Preferences
import com.eddyizm.tempus.util.FavoriteRegistry
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

private const val TAG = "BaseSessionCallback"

@UnstableApi
open class BaseSessionCallback(
    protected val context: Context,
    protected val service: BaseMediaService) :
    MediaLibraryService.MediaLibrarySession.Callback {

    // ─────────────────────────────────────────────────────────────
    // CommandButtons
    // ─────────────────────────────────────────────────────────────

    @SuppressLint("PrivateResource")
    private val customCommandToggleShuffleModeOn =
        CommandButton.Builder(CommandButton.ICON_SHUFFLE_OFF)
            .setDisplayName(context.getString(R.string.exo_controls_shuffle_on_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_SHUFFLE_MODE_ON, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @SuppressLint("PrivateResource")
    private val customCommandToggleShuffleModeOff =
        CommandButton.Builder(CommandButton.ICON_SHUFFLE_ON)
            .setDisplayName(context.getString(R.string.exo_controls_shuffle_off_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_SHUFFLE_MODE_OFF, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @SuppressLint("PrivateResource")
    private val customCommandToggleRepeatModeOff =
        CommandButton.Builder(CommandButton.ICON_REPEAT_OFF)
            .setDisplayName(context.getString(R.string.exo_controls_repeat_off_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_OFF, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @SuppressLint("PrivateResource")
    private val customCommandToggleRepeatModeOne =
        CommandButton.Builder(CommandButton.ICON_REPEAT_ONE)
            .setDisplayName(context.getString(R.string.exo_controls_repeat_one_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_ONE, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @SuppressLint("PrivateResource")
    private val customCommandToggleRepeatModeAll =
        CommandButton.Builder(CommandButton.ICON_REPEAT_ALL)
            .setDisplayName(context.getString(R.string.exo_controls_repeat_all_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_ALL, Bundle.EMPTY))
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @Suppress("DEPRECATION")
    private val customCommandToggleHeartOn =
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(context.getString(R.string.exo_controls_heart_on_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_HEART_ON, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_favorite)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @Suppress("DEPRECATION")
    private val customCommandToggleHeartOff =
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(context.getString(R.string.exo_controls_heart_off_description))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_HEART_OFF, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_favorites_outlined)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @Suppress("DEPRECATION")
    private val customCommandToggleHeartLoading =
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(context.getString(R.string.cast_expanded_controller_loading))
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_TOGGLE_HEART_LOADING, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_bookmark_sync)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @Suppress("DEPRECATION")
    private val customCommandInstantMixOn =
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName("instantmix on")
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_INSTANT_MIX_ON, Bundle.EMPTY))
            .setIconResId(R.drawable.ic_instantmix_on)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    @Suppress("DEPRECATION")
    private val customCommandInstantMixOff =
        CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName("instantmix off")
            .setSessionCommand(SessionCommand(Constants.CUSTOM_COMMAND_INSTANT_MIX_OFF, Bundle.EMPTY))
            .setIconResId(R.drawable.media3_icon_minus_circle_unfilled)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()

    // Standard transport controls. Kept pinned in setMediaButtonPreferences so the custom
    // overflow buttons can't take their place on the last track (see #663).
    private val previousButton =
        CommandButton.Builder(CommandButton.ICON_PREVIOUS)
            .setPlayerCommand(Player.COMMAND_SEEK_TO_PREVIOUS)
            .setDisplayName("Previous")
            .build()

    private val playPauseButton =
        CommandButton.Builder(CommandButton.ICON_PLAY)
            .setPlayerCommand(Player.COMMAND_PLAY_PAUSE)
            .setDisplayName("Play/Pause")
            .build()

    private val nextButton =
        CommandButton.Builder(CommandButton.ICON_NEXT)
            .setPlayerCommand(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
            .setDisplayName("Next")
            .build()

    private val customLayoutCommandButtons = listOf(
        customCommandToggleShuffleModeOn,
        customCommandToggleShuffleModeOff,
        customCommandToggleRepeatModeOff,
        customCommandToggleRepeatModeOne,
        customCommandToggleRepeatModeAll,
        customCommandToggleHeartOn,
        customCommandToggleHeartOff,
        customCommandToggleHeartLoading,
        customCommandInstantMixOn,
        customCommandInstantMixOff
    )

    private val playerListener = object : Player.Listener {
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            currentSession?.let { updateMediaNotificationCustomLayout(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            currentSession?.let { updateMediaNotificationCustomLayout(it) }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            currentSession?.let { updateMediaNotificationCustomLayout(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            currentSession?.let { updateMediaNotificationCustomLayout(it) }
        }
    }

    private var currentSession: MediaSession? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    private val layoutUpdate =
        Runnable { currentSession?.let { updateMediaNotificationCustomLayout(it) } }

    /**
     * Updates the player listener when the player changes (e.g., when switching to Cast).
     */
    fun handlePlayerChanged(oldPlayer: Player?, newPlayer: Player) {
        oldPlayer?.removeListener(playerListener)
        if (currentSession != null) {
            newPlayer.addListener(playerListener)
        }
    }

    @OptIn(UnstableApi::class)
    val mediaNotificationSessionCommands =
        MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            .also { builder ->
                customLayoutCommandButtons.forEach { commandButton ->
                    commandButton.sessionCommand?.let { builder.add(it) }
                }
            }.build()

    // Omit COMMAND_GET_TIMELINE for legacy controllers and the media notification controller
    // so MediaSessionLegacyStub does not serialize the entire playlist into
    // MediaSessionCompat.QueueItem instances (causes system-wide OOM on large queues).
    @OptIn(UnstableApi::class)
    val legacyPlayerCommands: Player.Commands =
        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
            .remove(Player.COMMAND_GET_TIMELINE)
            .build()

    // ─────────────────────────────────────────────────────────────
    // onConnect
    // ─────────────────────────────────────────────────────────────

    @OptIn(UnstableApi::class)
    override fun onPlayerInteractionFinished(
        session: MediaSession,
        controllerInfo: MediaSession.ControllerInfo,
        playerCommands: Player.Commands
    ) {
        if (playerCommands.contains(Player.COMMAND_STOP) && session.player.playbackState == Player.STATE_IDLE) {
            service.stoppedSinceError = true
        }
    }

    @OptIn(UnstableApi::class)
    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo
    ): MediaSession.ConnectionResult {
        val playerCommands =
            if (controller.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION
                || session.isMediaNotificationController(controller)
            ) {
                legacyPlayerCommands
            } else {
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
            }

        // Reset listener on every AA connection to avoid stale state after reconnection.
        // AA may call onConnect multiple times (double gearhead event observed in logs).
        if (currentSession == null
            || session.isAutomotiveController(controller)
            || session.isAutoCompanionController(controller)) {
            Log.d(TAG, "onConnect: remove and add listener")
            currentSession?.let { session.player.removeListener(playerListener) }
            currentSession = session
            session.player.addListener(playerListener)
            FavoriteRegistry.onChange = Runnable {
                mainHandler.removeCallbacks(layoutUpdate)
                mainHandler.post(layoutUpdate)
            }
        }

        if (session.isMediaNotificationController(controller) ||
            session.isAutomotiveController(controller) ||
            session.isAutoCompanionController(controller)
        ) {
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(mediaNotificationSessionCommands)
                .setAvailablePlayerCommands(playerCommands)
                .setMediaButtonPreferences(buildMediaButtonPreferences(session.player))
                .build()
        }

        val sessionCommands =
            MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(Constants.CUSTOM_COMMAND_PLAY_NEXT, Bundle.EMPTY))
                .build()

        return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(sessionCommands)
            .setAvailablePlayerCommands(playerCommands)
            .build()
    }

    // ─────────────────────────────────────────────────────────────
    // Custom layout
    // ─────────────────────────────────────────────────────────────

    @OptIn(UnstableApi::class)
    protected fun updateMediaNotificationCustomLayout(
        session: MediaSession,
        isRatingPending: Boolean = false
    ) {
        val controller = session.mediaNotificationControllerInfo ?: return
        session.setMediaButtonPreferences(
            controller,
            buildMediaButtonPreferences(session.player, isRatingPending)
        )
    }

    // Pinned transport controls + the custom buttons (each in SLOT_OVERFLOW), built as one
    // media-button-preferences list so the custom buttons actually render in the notification on
    // Android 13 (#787); the deprecated setCustomLayout stopped applying them there once
    // setMediaButtonPreferences was introduced for #663.
    private fun buildMediaButtonPreferences(
        player: Player,
        isRatingPending: Boolean = false
    ): ImmutableList<CommandButton> {
        val buttons = mutableListOf(previousButton, playPauseButton, nextButton)
        buttons.addAll(buildCustomLayout(player, isRatingPending))
        return ImmutableList.copyOf(buttons)
    }

    protected fun buildCustomLayout(
        player: Player,
        isRatingPending: Boolean = false
    ): ImmutableList<CommandButton> {
        val customLayout = mutableListOf<CommandButton>()

        val allButtons = listOf(
            "[heartID]",
            "[repeatID]",
            "[shuffleID]",
            "[instantMixID]")
        val tabButton = listOfNotNull(
            Preferences.getCustomCommandFirstButton(),
            Preferences.getCustomCommandSecondButton()
        ).distinct()

        val remainingButtons = allButtons.filter { it !in tabButton }

        tabButton.forEach { id ->
            getCommandButton(id, player, isRatingPending)?.let { customLayout.add(it) }
        }

        remainingButtons.forEach { id ->
            getCommandButton(id, player, isRatingPending)?.let { customLayout.add(it) }
        }

        return ImmutableList.copyOf(customLayout)
    }

    private fun getCommandButton(id: String, player: Player, isRatingPending: Boolean): CommandButton? {
        return when (id) {
            "[heartID]" -> when {
                player.currentMediaItem == null || isRatingPending -> null
                isCurrentItemStarred(player) -> customCommandToggleHeartOn
                else -> customCommandToggleHeartOff
            }

            "[shuffleID]" -> if (player.shuffleModeEnabled) customCommandToggleShuffleModeOff
            else customCommandToggleShuffleModeOn

            "[repeatID]" -> when (player.repeatMode) {
                Player.REPEAT_MODE_ONE -> customCommandToggleRepeatModeOne
                Player.REPEAT_MODE_ALL -> customCommandToggleRepeatModeAll
                else -> customCommandToggleRepeatModeOff
            }

            "[instantMixID]" -> if (!MediaManager.continuousPlayIsRunning.get()) customCommandInstantMixOn
            else customCommandInstantMixOff
            else -> null
        }
    }

    // A star made in the app writes the registry and never the session, so the playing item keeps
    // whatever rating it was loaded with. Read the registry first and keep the item's own rating
    // as the fallback.
    private fun isCurrentItemStarred(player: Player): Boolean {
        val item = player.currentMediaItem ?: return false
        val itemRating = (player.mediaMetadata.userRating as? HeartRating)?.isHeart == true
        if (item.mediaMetadata.extras?.getString("type") != Constants.MEDIA_TYPE_MUSIC) return itemRating
        return FavoriteRegistry.resolve(FavoriteRegistry.Kind.SONG, item.mediaId, itemRating)
    }

    // ─────────────────────────────────────────────────────────────
    // Rating (heart)
    // ─────────────────────────────────────────────────────────────

    override fun onSetRating(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        rating: Rating
    ): ListenableFuture<SessionResult> {
        return onSetRating(
            session,
            controller,
            session.player.currentMediaItem!!.mediaId,
            rating
        )
    }

    override fun onSetRating(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaId: String,
        rating: Rating
    ): ListenableFuture<SessionResult> {
        val isStarring = (rating as HeartRating).isHeart
        val record = (0 until session.player.mediaItemCount)
            .map { session.player.getMediaItemAt(it) }
            .firstOrNull { it.mediaId == mediaId }
            ?.takeIf { it.mediaMetadata.extras?.getString("type") == Constants.MEDIA_TYPE_MUSIC }
            ?.let { FavoriteRegistry.set(FavoriteRegistry.Kind.SONG, mediaId, isStarring) }

        val networkCall = if (isStarring)
            App.getSubsonicClientInstance(false)
                .mediaAnnotationClient
                .star(mediaId, null, null)
        else
            App.getSubsonicClientInstance(false)
                .mediaAnnotationClient
                .unstar(mediaId, null, null)

        val future = SettableFuture.create<SessionResult>()

        networkCall.enqueue(object : Callback<ApiResponse?> {
            @OptIn(UnstableApi::class)
            override fun onResponse(call: Call<ApiResponse?>, response: Response<ApiResponse?>) {
                val refused = response.body()?.subsonicResponse?.status == ResponseStatus.FAILED

                if (response.isSuccessful && !refused) {
                    FavoriteRegistry.accept(record)

                    for (i in 0 until session.player.mediaItemCount) {
                        val mediaItem = session.player.getMediaItemAt(i)
                        if (mediaItem.mediaId == mediaId) {
                            val newMetadata = mediaItem.mediaMetadata.buildUpon()
                                .setUserRating(HeartRating(isStarring)).build()
                            session.player.replaceMediaItem(
                                i,
                                mediaItem.buildUpon().setMediaMetadata(newMetadata).build()
                            )
                        }
                    }
                    updateMediaNotificationCustomLayout(session)
                    future.set(SessionResult(SessionResult.RESULT_SUCCESS))
                } else {
                    if (refused) FavoriteRegistry.strike(record) else FavoriteRegistry.withdraw(record)
                    updateMediaNotificationCustomLayout(session)
                    future.set(SessionResult(if (refused) SessionError(SessionError.ERROR_UNKNOWN, "The server refused the change") else SessionError(response.code(), response.message())))
                }
            }

            @OptIn(UnstableApi::class)
            override fun onFailure(call: Call<ApiResponse?>, t: Throwable) {
                FavoriteRegistry.withdraw(record)
                updateMediaNotificationCustomLayout(session)
                future.set(SessionResult(SessionError(SessionError.ERROR_UNKNOWN, "An error has occurred")))
            }
        })

        return future
    }

    // ─────────────────────────────────────────────────────────────
    // Custom commands dispatcher
    // ─────────────────────────────────────────────────────────────

    @OptIn(UnstableApi::class)
    override fun onCustomCommand(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
        customCommand: SessionCommand,
        args: Bundle
    ): ListenableFuture<SessionResult> {
        Log.d(TAG, "onCustomCommand: ${customCommand.customAction}")

        return when (customCommand.customAction) {
            Constants.CUSTOM_COMMAND_INSTANT_MIX_ON -> {
                if (!MediaManager.continuousPlayIsRunning.get() && Preferences.isInstantMixUsable()) {
                    Log.d(TAG, "onCustomCommand: start onInstantMix")
                    service.onInstantMix(session) { updateMediaNotificationCustomLayout(session) }
                }
                else
                    Log.d(TAG, "onCustomCommand: onInstantMix not usable")

                updateMediaNotificationCustomLayout(session)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            Constants.CUSTOM_COMMAND_PLAY_NEXT -> {
                service.requestPlayNextFixup(
                    args.getInt(Constants.PLAY_NEXT_INSERT_POS, -1),
                    args.getInt(Constants.PLAY_NEXT_COUNT, 0),
                    args.getInt(Constants.PLAY_NEXT_TARGET_COUNT, -1)
                )
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            Constants.CUSTOM_COMMAND_TOGGLE_SHUFFLE_MODE_ON -> {
                session.player.shuffleModeEnabled = true
                updateMediaNotificationCustomLayout(session)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            Constants.CUSTOM_COMMAND_TOGGLE_SHUFFLE_MODE_OFF -> {
                session.player.shuffleModeEnabled = false
                updateMediaNotificationCustomLayout(session)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_OFF,
            Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_ONE,
            Constants.CUSTOM_COMMAND_TOGGLE_REPEAT_MODE_ALL -> {
                val nextMode = when (session.player.repeatMode) {
                    Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
                session.player.repeatMode = nextMode
                updateMediaNotificationCustomLayout(session)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            Constants.CUSTOM_COMMAND_TOGGLE_HEART_ON,
            Constants.CUSTOM_COMMAND_TOGGLE_HEART_OFF -> {
                val isCurrentlyLiked = isCurrentItemStarred(session.player)
                updateMediaNotificationCustomLayout(session, isRatingPending = true)
                onSetRating(session, controller, HeartRating(!isCurrentlyLiked))
            }
            else -> Futures.immediateFuture(
                SessionResult(SessionError(SessionError.ERROR_NOT_SUPPORTED, customCommand.customAction))
            )
        }
    }

    // ─────────────────────────────────────────────────────────────
    // Playback resumption: a Play from a headset, the car or the system's media controls
    // while the queue is empty, mostly after Android stopped the app (MediaButtonReceiver).
    // ─────────────────────────────────────────────────────────────

    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        isForPlayback: Boolean
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
        // Off the main thread, since loading the saved queue waits for the server and looks up every song.
        Thread {
            try {
                val stored = service.loadStoredQueue()
                if (stored == null) {
                    future.setException(IllegalStateException("No saved queue to resume"))
                } else {
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            stored.items, stored.startIndex, stored.startPositionMs
                        )
                    )
                }
            } catch (e: Exception) {
                future.setException(e)
            }
        }.start()
        return future
    }

    // ─────────────────────────────────────────────────────────────
    // onAddMediaItems — basic version (without AA)
    // should be override in MediaLibrarySessionCallback for full Tempus release
    // ─────────────────────────────────────────────────────────────

    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: List<MediaItem>
    ): ListenableFuture<List<MediaItem>> {
        Log.d(TAG, "onAddMediaItems")
        val updatedMediaItems = mediaItems.map { mediaItem ->
            val mediaMetadata = mediaItem.mediaMetadata
            val newMetadata = mediaMetadata.buildUpon()
                .setArtist(
                    mediaMetadata.artist
                        ?: mediaMetadata.extras?.getString("uri")
                        ?: ""
                )
                .build()
            mediaItem.buildUpon()
                .setUri(mediaItem.requestMetadata.mediaUri)
                .setMediaMetadata(newMetadata)
                .setMimeType(MimeTypes.BASE_TYPE_AUDIO)
                .build()
        }
        return Futures.immediateFuture(updatedMediaItems)
    }
}