package com.eddyizm.tempus.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.app.PendingIntent.FLAG_UPDATE_CURRENT
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.*
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ShuffleOrder.DefaultShuffleOrder
import androidx.media3.session.*
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.extractor.metadata.icy.IcyInfo
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.eddyizm.tempus.App
import com.eddyizm.tempus.R
import com.eddyizm.tempus.equalizer.BuiltinBackend
import com.eddyizm.tempus.car.CarConnectionWatcher
import com.eddyizm.tempus.car.CarQueue
import com.eddyizm.tempus.equalizer.EqualizerBackend
import com.eddyizm.tempus.equalizer.EqualizerManager
import com.eddyizm.tempus.equalizer.ExternalBackend
import com.eddyizm.tempus.equalizer.DefaultBackend
import com.eddyizm.tempus.equalizer.ParametricBackend
import com.eddyizm.tempus.equalizer.ParametricEqAudioProcessor
import androidx.mediarouter.media.MediaRouter
import com.eddyizm.tempus.model.Queue
import com.eddyizm.tempus.repository.QueueRepository
import com.eddyizm.tempus.subsonic.base.ApiResponse
import com.eddyizm.tempus.subsonic.models.NowPlayingEntry
import com.eddyizm.tempus.subsonic.utils.CacheUtil
import com.eddyizm.tempus.upnp.UpnpControlPoint
import com.eddyizm.tempus.upnp.UpnpDevice
import com.eddyizm.tempus.upnp.UpnpPlayer
import com.eddyizm.tempus.upnp.UpnpRouteProvider
import com.eddyizm.tempus.upnp.UpnpRoutesGate
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.util.*
import com.eddyizm.tempus.util.SleepTimerManager
import com.eddyizm.tempus.widget.WidgetPartialUpdater
import com.eddyizm.tempus.widget.WidgetRefresh
import com.eddyizm.tempus.widget.WidgetState
import com.eddyizm.tempus.widget.WidgetUpdateManager
import com.google.common.util.concurrent.FutureCallback
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import kotlin.random.Random
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

private const val TAG = "BaseMediaService"

@UnstableApi
open class BaseMediaService : MediaLibraryService(), MediaManager.QueueTarget {
    companion object {
        const val ACTION_BIND_EQUALIZER = "com.eddyizm.tempus.service.BIND_EQUALIZER"
        const val ACTION_EQUALIZER_UPDATED = "com.eddyizm.tempus.service.EQUALIZER_UPDATED"
        const val ACTION_RELOAD_EQUALIZER = "com.eddyizm.tempus.service.ACTION_RELOAD_EQUALIZER"
        private const val PREWARM_WINDOW_SIZE = 5
        var activeBrowserCount = 0
    }

    protected lateinit var exoplayer: ExoPlayer
    protected lateinit var mediaLibrarySession: MediaLibrarySession
    protected var sessionCallback: MediaLibrarySession.Callback? = null
    private var carQueue: CarQueue? = null
    private var carConnectionWatcher: CarConnectionWatcher? = null
    private var upnpRouteProvider: UpnpRouteProvider? = null
    private var upnpPlayer: UpnpPlayer? = null
    private lateinit var bitmapLoader: SyncBitmapLoader
    private lateinit var networkCallback: CustomNetworkCallback
    private lateinit var equalizerManager: EqualizerManager
    private val parametricEqProcessor = ParametricEqAudioProcessor()
    private val widgetUpdateHandler = Handler(Looper.getMainLooper())
    private var widgetUpdateScheduled = false
    private var lastWidgetFullUpdateAt = 0L
    private val powerManager by lazy { getSystemService(PowerManager::class.java) }
    @Volatile private var serviceDestroyed = false
    private var lastResumeSaveAt = 0L
    private var finishedMediaId: String? = null
    private val widgetUpdateRunnable = object : Runnable {
        override fun run() {
            val player = mediaLibrarySession.player
            if (!player.isPlaying) {
                widgetUpdateScheduled = false
                return
            }
            // Keep the resume point (and server bookmark) live during playback so it
            // never sits stale if a track is let to play without pausing or switching.
            val now = SystemClock.elapsedRealtime()
            if (now - lastResumeSaveAt >= RESUME_SAVE_INTERVAL_MS) {
                lastResumeSaveAt = now
                MediaManager.setResumePoint(player.currentMediaItem, player.currentPosition)
            }
            tickWidget(player, now)
            widgetUpdateHandler.postDelayed(this, WIDGET_UPDATE_INTERVAL_MS)
        }
    }

    private val radioHeaderCheckExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor()
    private var radioHeaderCheckScheduled = false
    private var radioHeaderCheckFuture: ScheduledFuture<*>? = null
    private val radioHeaderCheckRunnable = Runnable {
        checkRadioHttpHeaders()
    }

    private val queueSyncHandler = Handler(Looper.getMainLooper())
    private var hasPlayedSinceRestore = false
    private val queueSyncRunnable = object : Runnable {
        override fun run() {
            if (serviceDestroyed) return
            saveQueueNow()
            if (mediaLibrarySession.player.isPlaying) {
                queueSyncHandler.postDelayed(this, Constants.QUEUE_SYNC_INTERVAL_MS)
            }
        }
    }
    private val binder = LocalBinder()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RELOAD_EQUALIZER -> reloadEqualizer()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    open fun playerInitHook() {
        initializeExoPlayer()
        initializeMediaLibrarySession(exoplayer)
        initializePlayerListener(exoplayer)
        initializeSleepTimer()
        setPlayer(null, exoplayer)
    }

    open fun getMediaLibrarySessionCallback(): MediaLibrarySession.Callback {
        return BaseSessionCallback(baseContext, this)
    }

    fun updateMediaItems(player: Player) {
        Log.d(TAG, "update items")
        // Re-resolve per-network stream URLs (maxBitRate/format) for the queue WITHOUT
        // interrupting the currently-playing track. The previous implementation called
        // clearMediaItems() + setMediaItems() over the live player, which discards the
        // active item's forward buffer and forces a re-prepare on every WiFi<->cellular
        // switch — an audible ~0.5s gap (and, on some devices, the failed re-prepare that
        // #682 recovers from). Instead, replace only items after the current one, from the
        // first to the last whose resolved URI changed, so the active item is never touched while
        // upcoming tracks still pick up the new network's transcoding settings.

        // Threading: the heavy computation (MappingUtil + isDownloaded) runs on a background
        // thread to avoid blocking the main thread. Only items from current+1 onward are
        // processed — already-played items are skipped. replaceMediaItems() is dispatched back
        // to the main thread via widgetUpdateHandler. The guard i < player.mediaItemCount protects
        // against queue changes during the background computation.

        val current = player.currentMediaItemIndex
        if (current == C.INDEX_UNSET) return

        // read all items
        val itemsToProcess = (current + 1 until player.mediaItemCount).map { i ->
            Pair(i, player.getMediaItemAt(i))
        }
        if (itemsToProcess.isEmpty()) return

        val delegate = Executors.newSingleThreadExecutor()
        val executor = MoreExecutors.listeningDecorator(delegate)
        val future: ListenableFuture<List<Pair<Int, MediaItem>>> = executor.submit(Callable {
            itemsToProcess.mapNotNull { (i, old) ->
                val mapped = MappingUtil.mapMediaItem(old)
                if (mapped.requestMetadata.mediaUri != old.requestMetadata.mediaUri) {
                    Pair(i, mapped)
                } else null
            }
        })
        delegate.shutdown()

        Futures.addCallback(future, object : FutureCallback<List<Pair<Int, MediaItem>>> {
            override fun onSuccess(updates: List<Pair<Int, MediaItem>>) {
                widgetUpdateHandler.post {
                    if (serviceDestroyed) return@post
                    val valid = updates.filter { (i, mapped) ->
                        i > player.currentMediaItemIndex
                            && i < player.mediaItemCount
                            && player.getMediaItemAt(i).mediaId == mapped.mediaId
                    }
                    if (valid.isEmpty()) return@post
                    val byIndex = valid.toMap()
                    val from = valid.first().first
                    val to = valid.last().first + 1
                    val items = (from until to).map { byIndex[it] ?: player.getMediaItemAt(it) }
                    if (items.all { it.localConfiguration != null }) {
                        player.replaceMediaItems(from, to, items)
                    } else {
                        valid.forEach { (i, mapped) -> player.replaceMediaItem(i, mapped) }
                    }
                }
            }
            override fun onFailure(t: Throwable) {
                Log.e(TAG, "updateMediaItems failed", t)
            }
        }, MoreExecutors.directExecutor())
    }

    // MediaManager.QueueTarget: null once the service is destroyed, so a queue edit that
    // arrives after that is dropped instead of reaching a released player.
    override fun livePlayer(): Player? = if (serviceDestroyed) null else mediaLibrarySession.player

    // "Play next" under shuffle: items are inserted at current+1 on the timeline, and the
    // service splices them into shuffle position current+1. Inserts land asynchronously,
    // so requests are queued and applied from onTimelineChanged once each target count is visible.
    private data class PlayNextRequest(val insertPos: Int, val count: Int, val target: Int)
    private val playNextQueue = ArrayDeque<PlayNextRequest>()

    override fun requestPlayNextFixup(insertPos: Int, count: Int, target: Int) {
        if (insertPos < 0 || count <= 0 || target < 0) return
        playNextQueue.addLast(PlayNextRequest(insertPos, count, target))
        tryApplyPlayNextFixup()
    }

    private fun tryApplyPlayNextFixup() {
        val player = exoplayer
        while (playNextQueue.isNotEmpty()) {
            val req = playNextQueue.first()
            if (player.mediaItemCount < req.target) return  // insert not visible yet — wait for onTimelineChanged
            if (player.mediaItemCount != req.target) {       // count drifted — drop the stale request
                playNextQueue.removeFirst()
                continue
            }
            if (!player.shuffleModeEnabled) {                // timeline == play order; nothing to fix
                playNextQueue.removeFirst()
                continue
            }
            val current = player.currentMediaItemIndex
            if (current == C.INDEX_UNSET || req.insertPos + req.count > req.target) {
                playNextQueue.removeFirst()
                continue
            }

            // Build the current shuffle order minus the new items, then splice them in after current.
            val timeline = player.currentTimeline
            val base = ArrayList<Int>(req.target)
            var w = timeline.getFirstWindowIndex(true)
            while (w != C.INDEX_UNSET) {
                if (w < req.insertPos || w >= req.insertPos + req.count) base.add(w)
                w = timeline.getNextWindowIndex(w, Player.REPEAT_MODE_OFF, true)
            }
            val curPos = base.indexOf(current)
            if (curPos < 0) {
                playNextQueue.removeFirst()
                continue
            }

            val newOrder = ArrayList<Int>(req.target)
            newOrder.addAll(base)
            for (j in 0 until req.count) {
                newOrder.add(curPos + 1 + j, req.insertPos + j)
            }
            player.shuffleOrder = DefaultShuffleOrder(newOrder.toIntArray(), Random.nextLong())
            Log.d(TAG, "playNextFixup: ${req.count} item(s) moved to shuffle position ${curPos + 1}")
            playNextQueue.removeFirst()
        }
    }

    internal val queueRestore = QueueRestore(
        main = Executor { widgetUpdateHandler.post(it) },
        updateWidget = ::updateWidget,
        onPlaybackResumeFailed = { abandonResumeStart() }
    )

    // A cold media button press starts this service in the foreground and Media3 only promotes it once
    // playback starts. When the saved queue cannot be restored nothing plays, so post a placeholder to
    // meet the foreground start contract and stop, instead of letting the system crash the service.
    private fun abandonResumeStart() {
        if (serviceDestroyed || isPlaybackOngoing) return
        try {
            val channelId = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
            if (Build.VERSION.SDK_INT >= 26) {
                getSystemService(NotificationManager::class.java).createNotificationChannel(
                    NotificationChannel(
                        channelId,
                        getString(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID),
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
            val notification = NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_queue)
                .setSilent(true)
                .build()
            ServiceCompat.startForeground(
                this,
                RESUME_PLACEHOLDER_NOTIFICATION_ID,
                notification,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not post the resumption placeholder", e)
        }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private var lastRadioArtist: String? = null
    private var lastRadioTitle: String? = null

    // Throttle for onPlayerError re-prepare recovery (see #682).
    private var lastPlayerErrorRecoveryMs = 0L
    private val playerErrorRecoveryThrottleMs = 5_000L

    internal var stoppedSinceError = false
    private var restartableUntilMs = 0L
    private val restartAfterErrorWindowMs = 60_000L

    // The track the server is tracking a playback session for, opened by starting and closed by stopped.
    // Shared across players, so moving playback to Cast or UPnP continues the same session.
    private var playbackSessionMediaId: String? = null

    fun initializePlayerListener(player: Player) {
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                // A network switch (WiFi <-> mobile) surfaces here as a source/network
                // error. Without recovery the player goes idle and stays silent until the
                // app is restarted (issue #682). Re-prepare to resume from the current
                // position, but only for recoverable IO errors and throttled so a permanent
                // failure (bad URL, auth) can't spin in an endless prepare loop.
                Log.w(TAG, "onPlayerError: ${error.errorCodeName}", error)

                val recoverable = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                    PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> true
                    else -> false
                }
                val now = android.os.SystemClock.elapsedRealtime()
                restartableUntilMs = now + restartAfterErrorWindowMs
                if (!recoverable) return
                networkCallback.recheckAfterPlayerError()

                if (!stoppedSinceError && now - lastPlayerErrorRecoveryMs >= playerErrorRecoveryThrottleMs) {
                    lastPlayerErrorRecoveryMs = now
                    player.prepare()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                Log.d(TAG, "onMediaItemTransition" + player.currentMediaItemIndex)
                if (mediaItem == null) return
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                    scheduleQueueSync()
                }
                ReplayGainUtil.applyGain(player, mediaItem)
                try {
                    ReplayGainUtil.prefetchQueueGains(player)
                } catch (t: Throwable) {
                    Log.w(TAG, "prefetchQueueGains failed: $t")
                }

                // --- Add for AA : Constants.AA_START_INDEX if présent ---
                val extras = mediaItem.mediaMetadata.extras
                val startIndex = extras?.getInt(Constants.AA_START_INDEX, -1) ?: -1
                if (startIndex >= 0 ) {
                    val cleanExtras = Bundle(extras).apply {
                        remove(Constants.AA_START_INDEX)
                    }
                    val newMetadata = mediaItem.mediaMetadata.buildUpon()
                        .setExtras(cleanExtras)
                        .build()
                    val currentIdx = player.currentMediaItemIndex
                    if (player is ExoPlayer && currentIdx != C.INDEX_UNSET) {
                        player.replaceMediaItem(
                            currentIdx,
                            mediaItem.buildUpon().setMediaMetadata(newMetadata).build()
                        )
                    }
                    if (startIndex in 0 until player.mediaItemCount && startIndex != currentIdx) {
                        player.seekTo(startIndex, 0L)
                    }
                }
                // --- End add for AA ---
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK || reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    MediaManager.setLastPlayedTimestamp(mediaItem)
                }

                // Safety net: if a track transition fires while end-of-track is armed
                // (e.g. stream with unknown duration that ended before the poller could
                // trigger the fade), abort any in-progress fade and pause immediately.
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    SleepTimerManager.getInstance().isEndOfTrack) {
                    SleepTimerManager.getInstance().stopEndOfTrackPoller()
                    SleepTimerManager.getInstance().cancelTimer()
                    player.volume = 1f
                    player.pause()
                }

                // Restart header checks for radio streams when media item changes
                val mediaType = mediaItem.mediaMetadata.extras?.getString("type")
                if (mediaType == Constants.MEDIA_TYPE_RADIO && player.isPlaying) {
                    stopRadioHeaderChecks()
                    scheduleRadioHeaderChecks()
                } else if (mediaType != Constants.MEDIA_TYPE_RADIO) {
                    stopRadioHeaderChecks()
                }

                updateWidget(player)
                QueuePreloader.preload(this@BaseMediaService, player)
                reportPlaybackState(player)
                prewarmUpcomingArtwork(player)
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                Log.d(TAG, "onTimelineChanged reason=$reason")
                tryApplyPlayNextFixup()
                try {
                    ReplayGainUtil.prefetchQueueGains(player)
                } catch (t: Throwable) {
                    Log.w(TAG, "prefetchQueueGains failed: $t")
                }
                QueuePreloader.preload(this@BaseMediaService, player)
                prewarmUpcomingArtwork(player)
            }

            override fun onTracksChanged(tracks: Tracks) {
                Log.d(TAG, "onTracksChanged: " + player.currentMediaItemIndex)
                ReplayGainUtil.setReplayGain(player, tracks)
                val currentMediaItem = player.currentMediaItem
                if (currentMediaItem != null) {
                    val item = MappingUtil.mapMediaItem(currentMediaItem)
                    if (item.mediaMetadata.extras != null)
                        MediaManager.scrobble(item, false)

                    val handled = MediaServiceExtensionRegistry.handler
                        ?.handle(player, currentMediaItem, this@BaseMediaService)
                        ?: false

                    if (player.nextMediaItemIndex == C.INDEX_UNSET) {
                        if (!handled && Preferences.isContinuousPlayEnabled()) {
                            MediaManager.continuousPlay(currentMediaItem, this@BaseMediaService)
                        }
                    }
                }

                if (player is ExoPlayer) {
                    // https://stackoverflow.com/questions/56937283/exoplayer-shuffle-doesnt-reproduce-all-the-songs
                    if (MediaManager.justStarted.get()) {
                        Log.d(TAG, "update shuffle order")
                        MediaManager.justStarted.set(false)
                        val shuffledList = IntArray(player.mediaItemCount) { i -> i }
                        shuffledList.shuffle()
                        val index = shuffledList.indexOf(player.currentMediaItemIndex)
                        // swap current media index to the first index
                        if (index > -1 && shuffledList.isNotEmpty()) {
                            val tmp = shuffledList[0]
                            shuffledList[0] = shuffledList[index]
                            shuffledList[index] = tmp
                        }
                        player.shuffleOrder =
                            DefaultShuffleOrder(shuffledList, Random.nextLong())
                    }
                }
            }

            override fun onMetadata(metadata: Metadata) {
                // Handle streaming metadata (ICY, ID3) for radio / streaming content
                val currentItem = player.currentMediaItem ?: return
                val extras = currentItem.mediaMetadata.extras
                if (extras?.getString("type") != Constants.MEDIA_TYPE_RADIO) return

                var artist: String? = null
                var title: String? = null

                // Extract metadata from ICY/ID3/Vorbis
                for (i in 0 until metadata.length()) {
                    when (val entry = metadata[i]) {
                        is IcyInfo -> {
                            entry.title?.let { icyTitle ->
                                val parts = icyTitle.split(" - ", limit = 2)
                                if (parts.size == 2) {
                                    artist = parts[0].trim().ifEmpty { null }
                                    title = parts[1].trim().ifEmpty { null }
                                } else {
                                    title = icyTitle.trim().ifEmpty { null }
                                }
                            }
                        }
                        is TextInformationFrame -> {
                            @Suppress("DEPRECATION")
                            val value = entry.value
                            when (entry.id) {
                                "TPE1" -> if (!value.isNullOrBlank()) artist = value
                                "TIT2" -> if (!value.isNullOrBlank()) title = value
                            }
                        }
                        is VorbisComment -> {
                            @Suppress("DEPRECATION")
                            val value = entry.value
                            when (entry.key) {
                                "ARTIST" -> if (!value.isNullOrBlank()) artist = value
                                "TITLE" -> if (!value.isNullOrBlank()) title = value
                            }
                        }
                    }
                }

                if (artist.isNullOrBlank() && title.isNullOrBlank()) return
                if (artist == lastRadioArtist && title == lastRadioTitle) return // Deduplicate
                
                lastRadioArtist = artist
                lastRadioTitle = title

                // Stop HTTP header checks since we have embedded metadata
                stopRadioHeaderChecks()

                val currentIndex = player.currentMediaItemIndex
                if (currentIndex == C.INDEX_UNSET) return

                val metadataBuilder = currentItem.mediaMetadata.buildUpon()
                val newExtras = Bundle(extras ?: Bundle())

                // Store individual values in extras for UI
                artist?.let { newExtras.putString("radioArtist", it) }
                title?.let { newExtras.putString("radioTitle", it) }

                // Get station name (preserve if already set)
                val stationName = extras?.getString("stationName")
                    ?: currentItem.mediaMetadata.title?.toString()
                    ?: ""
                if (stationName.isNotBlank()) {
                    newExtras.putString("stationName", stationName)
                }

                // Format for notification/player: Title = "Artist - Song", Artist = "Station Name"
                val formattedTitle = when {
                    !artist.isNullOrBlank() && !title.isNullOrBlank() -> "$artist - $title"
                    !title.isNullOrBlank() -> title
                    !artist.isNullOrBlank() -> artist
                    else -> stationName
                }

                metadataBuilder.setTitle(formattedTitle)
                if (stationName.isNotBlank()) {
                    metadataBuilder.setArtist(stationName)
                }

                (player as? ExoPlayer)?.let { exo ->
                    exo.replaceMediaItem(currentIndex, currentItem.buildUpon()
                        .setMediaMetadata(metadataBuilder.setExtras(newExtras).build())
                        .build())
                    updateWidget(exo)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                Log.d(TAG, "onIsPlayingChanged " + player.currentMediaItemIndex + " isPlaying=" + isPlaying)
                if (isPlaying) {
                    hasPlayedSinceRestore = true
                    finishedMediaId = null
                }
                if (!isPlaying) {
                    MediaManager.setResumePoint(
                        player.currentMediaItem,
                        if (player.playbackState == Player.STATE_ENDED) 0L else player.currentPosition
                    )
                    // Auto-push the queue + position to the server so resume works
                    // without a manual button press.
                    player.currentMediaItem?.mediaId?.let { id ->
                        QueueRepository().savePlayQueueToServer(id, player.currentPosition)
                    }
                } else {
                    MediaManager.scrobble(player.currentMediaItem, false)
                }
                if (isPlaying) {
                    scheduleWidgetUpdates()
                    scheduleRadioHeaderChecks()
                    scheduleQueueSync()
                } else {
                    stopWidgetUpdates()
                    stopRadioHeaderChecks()
                    queueSyncHandler.removeCallbacks(queueSyncRunnable)
                }
                updateWidget(player)
                reportPlaybackState(player)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                Log.d(TAG, "onPlaybackStateChanged")
                super.onPlaybackStateChanged(playbackState)
                if (playbackState != Player.STATE_IDLE) stoppedSinceError = false
                if (!player.hasNextMediaItem() && playbackState == Player.STATE_ENDED) {
                    if (player.mediaMetadata.extras?.getString("type") == Constants.MEDIA_TYPE_MUSIC) {
                        MediaManager.scrobble(player.currentMediaItem, true)
                        MediaManager.saveChronology(player.currentMediaItem)
                        promotePlayedTrack(player.currentMediaItem, "queue_ended")
                    }
                    // Last track played to completion - drop it from Continue listening.
                    MediaManager.deleteResumePoint(player.currentMediaItem)
                    finishedMediaId = player.currentMediaItem?.mediaId
                }
                updateWidget(player)
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                Log.d(TAG, "onPositionDiscontinuity reason=$reason old=${oldPosition.mediaItemIndex} new=${newPosition.mediaItemIndex}")
                super.onPositionDiscontinuity(oldPosition, newPosition, reason)
                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    scheduleQueueSync()
                    updateWidgetTiming(player)
                }
                // Close the old track's session whenever playback leaves it, including repeat-one
                // restarts and a cleared queue; a seek within the track moves the server's position.
                val oldItem = oldPosition.mediaItem
                if (oldItem != null && (oldItem != newPosition.mediaItem || reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION)) {
                    endPlaybackSession(oldItem, oldPosition.positionMs, player.playbackParameters.speed)
                } else if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    reportPlaybackState(player)
                }
                // Save the resume point of the track we're leaving whenever we move to a
                // different track, so coming back to it later resumes where it was. (Pause
                // is handled separately in onIsPlayingChanged; this covers switching tracks
                // while still playing, where no pause fires.) Skip natural auto-transition,
                // where the track already ended, so a finished track doesn't grab a near-end
                // resume point.
                if (oldPosition.mediaItemIndex != newPosition.mediaItemIndex &&
                    reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                    oldPosition.mediaItem?.let {
                        if (it.mediaId != finishedMediaId) {
                            MediaManager.setResumePoint(it, oldPosition.positionMs)
                        }
                    }
                }
                finishedMediaId = null

                // Re-apply gain whenever we stay on the same track for any reason
                // except an automatic transition to the next track.
                if (reason != Player.DISCONTINUITY_REASON_AUTO_TRANSITION &&
                    oldPosition.mediaItemIndex == newPosition.mediaItemIndex) {
                    // Clear pending gain immediately (main thread) before reapplying.
                    // This pre-empts the same-format gapless promotion in onFlush: if
                    // the decoder ran ahead (endOfStreamPending=true) before the seek,
                    // hasPendingFlushGain being false when onFlush fires ensures we
                    // restore to the correct current-track baseline instead of applying
                    // the next track's gain mid-track.
                    ReplayGainUtil.getAudioProcessor().clearPendingGain()
                    ReplayGainUtil.reapplyCurrentTrackGain(player)
                }

                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                    if (oldPosition.mediaItem?.mediaMetadata?.extras?.getString("type") == Constants.MEDIA_TYPE_MUSIC) {
                        MediaManager.scrobble(oldPosition.mediaItem, true)
                        MediaManager.saveChronology(oldPosition.mediaItem)
                        promotePlayedTrack(oldPosition.mediaItem, "auto_transition")
                    }
                    // The old track played to completion - drop it from Continue listening.
                    MediaManager.deleteResumePoint(oldPosition.mediaItem)

                    if (newPosition.mediaItem?.mediaMetadata?.extras?.getString("type") == Constants.MEDIA_TYPE_MUSIC) {
                        MediaManager.setLastPlayedTimestamp(newPosition.mediaItem)
                    }
                } else if (reason == Player.DISCONTINUITY_REASON_SEEK && oldPosition.mediaItemIndex != newPosition.mediaItemIndex) {
                    // SEEK only: scrobble a genuine user skip, not other index changes such as removing the currently playing track (REMOVE).
                    if (oldPosition.mediaItem?.mediaMetadata?.extras?.getString("type") == Constants.MEDIA_TYPE_MUSIC) {
                        val durationMs = ((oldPosition.mediaItem?.mediaMetadata?.extras?.getInt("duration") ?: 0).toLong()) * 1000L
                        if (MediaManager.meetsScrobbleThreshold(oldPosition.positionMs, durationMs)) {
                            MediaManager.scrobble(oldPosition.mediaItem, true)
                            MediaManager.saveChronology(oldPosition.mediaItem)
                            promotePlayedTrack(oldPosition.mediaItem, "cross_track_seek_after_scrobble_threshold")
                        }
                    }
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                Preferences.setShuffleModeEnabled(shuffleModeEnabled)
                updateWidgetSecondaryControls(player)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                Preferences.setRepeatMode(repeatMode)
                updateWidgetSecondaryControls(player)
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                reportPlaybackState(player)
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                Log.d(TAG, "onAudioSessionIdChanged")
                equalizerManager.attach(audioSessionId)
                sendBroadcast(Intent(ACTION_EQUALIZER_UPDATED))
            }
        })
        if (player.isPlaying) {
            scheduleWidgetUpdates()
        }
    }

    private fun prewarmUpcomingArtwork(player: Player) {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return
        val window = Timeline.Window()
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex == C.INDEX_UNSET) {
            val end = PREWARM_WINDOW_SIZE.coerceAtMost(timeline.windowCount)
            for (i in 0 until end) {
                timeline.getWindow(i, window)
                window.mediaItem.mediaMetadata.artworkUri?.let { bitmapLoader.prewarm(it) }
            }
        } else {
            var idx: Int = currentIndex
            var count = 0
            while (idx != C.INDEX_UNSET && count < PREWARM_WINDOW_SIZE) {
                timeline.getWindow(idx, window)
                window.mediaItem.mediaMetadata.artworkUri?.let { bitmapLoader.prewarm(it) }
                idx = timeline.getNextWindowIndex(idx, player.repeatMode, player.shuffleModeEnabled)
                count++
            }
        }
    }

    // Buffering and idle are not reported, so a stall or a hand-off between players
    // does not show as a pause; the next playing or paused change follows anyway.
    private fun reportPlaybackState(player: Player) {
        val item = player.currentMediaItem ?: return
        if (player.playbackState == Player.STATE_IDLE) return
        val rate = player.playbackParameters.speed
        if (playbackSessionMediaId != item.mediaId) {
            // Opened once the track is set to play, so one skipped past while paused is never reported.
            if (!player.playWhenReady || player.playbackState == Player.STATE_ENDED) return
            MediaManager.reportPlayback(item, NowPlayingEntry.STATE_STARTING, player.currentPosition, rate)
            playbackSessionMediaId = item.mediaId
        }
        val state = when {
            player.isPlaying -> NowPlayingEntry.STATE_PLAYING
            player.playbackState == Player.STATE_ENDED -> NowPlayingEntry.STATE_STOPPED
            !player.playWhenReady ||
                player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE -> NowPlayingEntry.STATE_PAUSED
            else -> return
        }
        MediaManager.reportPlayback(item, state, player.currentPosition, rate)
        if (state == NowPlayingEntry.STATE_STOPPED) playbackSessionMediaId = null
    }

    // The server counts the play from this, so a track that never opened a session sends nothing.
    private fun endPlaybackSession(item: MediaItem?, positionMs: Long, rate: Float) {
        if (playbackSessionMediaId == null) return
        playbackSessionMediaId = null
        MediaManager.reportPlayback(item, NowPlayingEntry.STATE_STOPPED, positionMs, rate)
    }

    private fun promotePlayedTrack(item: MediaItem?, trigger: String) {
        if (item == null) return
        val child = MappingUtil.mapToChild(item)
        val uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
        AutoDownloadPromoter.promoteIfEligible(this, child, uri, trigger)
    }

    // -------------------------------------------------------------------------
    // Sleep timer
    // -------------------------------------------------------------------------

    /**
     * Registers a [SleepTimerManager.ServiceActionListener] on the singleton so
     * that fade-out and pause happen in the service regardless of whether the
     * Fragment is attached. Call once after the player is ready.
     */
    private fun initializeSleepTimer() {
        SleepTimerManager.getInstance().setServiceActionListener(object : SleepTimerManager.ServiceActionListener {
            override fun onTick(expired: Boolean) {
                if (expired) SleepTimerManager.getInstance().startFadeOutThenPause(mediaLibrarySession.player)
            }
            override fun onEndOfTrackArmed() {
                SleepTimerManager.getInstance().armEndOfTrackFadePoller(mediaLibrarySession.player)
            }
        })
        // If end-of-track was already armed when the service restarted (state
        // restored from SharedPreferences), re-arm the poller against the live player.
        if (SleepTimerManager.getInstance().isActive &&
                SleepTimerManager.getInstance().isEndOfTrack) {
            SleepTimerManager.getInstance().armEndOfTrackFadePoller(mediaLibrarySession.player)
        }
    }

    open fun onInstantMix(session: MediaSession, onComplete: Runnable? = null) {
        val player = session.player
        val currentMediaItem = player.currentMediaItem
        val currentIndex = player.currentMediaItemIndex
        val lastIndex = player.mediaItemCount - 1

        if (currentIndex in 0 until lastIndex) {
            Log.d(TAG, "onInstantMix: remove range from $currentIndex to $lastIndex")
            MediaManager.removeRange(this, currentIndex + 1, lastIndex + 1)
        }

        Log.d(TAG, "onInstantMix: start Continuous Play with $currentMediaItem")
        MediaManager.continuousPlay(currentMediaItem, this) {
            Handler(Looper.getMainLooper()).post { onComplete?.run() }
        }
    }

    fun setPlayer(oldPlayer: Player?, newPlayer: Player) {
        if (oldPlayer === newPlayer) return
        if (oldPlayer != null) {
            val currentQueue = getQueueFromPlayer(oldPlayer)
            val currentIndex = oldPlayer.currentMediaItemIndex
            val currentPosition = oldPlayer.currentPosition
            val isPlaying = oldPlayer.playWhenReady
            oldPlayer.stop()
            val repeatFrom = if (oldPlayer.isCommandAvailable(Player.COMMAND_SET_REPEAT_MODE)) oldPlayer else exoplayer
            if (oldPlayer is UpnpPlayer || newPlayer is UpnpPlayer) newPlayer.repeatMode = repeatFrom.repeatMode
            newPlayer.setMediaItems(currentQueue, currentIndex, currentPosition)
            newPlayer.playWhenReady = isPlaying
            newPlayer.prepare()
        }
        carQueue?.follow(newPlayer)
        mediaLibrarySession.player = newPlayer
        (sessionCallback as? BaseSessionCallback)?.handlePlayerChanged(oldPlayer, newPlayer)
    }

    /** Offers renderers as routes and moves playback onto one through [setPlayer], as Cast does. */
    private fun initializeUpnpRoutes() {
        val controlPoint = upnpControlPoint
        val provider = UpnpRouteProvider(this, controlPoint)
        provider.selectionListener = object : UpnpRouteProvider.SelectionListener {
            override fun onRendererSelected(device: UpnpDevice) {
                val previous = upnpPlayer
                val player = UpnpPlayer(controlPoint, device, mainLooper, context = this@BaseMediaService)
                upnpPlayer = player
                initializePlayerListener(player)
                setPlayer(mediaLibrarySession.player, player)
                // The unselect that follows names the old renderer, so it is released here.
                previous?.release()
            }

            override fun onRendererUnselected(device: UpnpDevice) {
                val player = upnpPlayer ?: return
                if (player.device != device) return
                upnpPlayer = null
                setPlayer(player, exoplayer)
                // Paused, as when Bluetooth headphones drop, so ending the cast does not start the phone's speaker.
                exoplayer.playWhenReady = false
                player.release()
            }
        }
        MediaRouter.getInstance(this).addProvider(provider)
        upnpRouteProvider = provider
    }

    // One per service, so turning the UPnP switch off and on again does not leave an HTTP client behind each time.
    private val upnpControlPoint by lazy { UpnpControlPoint() }

    // The UPnP switch is read at start and on every change, so turning it off takes effect without a restart.
    private val upnpSwitchListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            Preferences.UPNP_ENABLED -> applyUpnpSwitch()
            Preferences.IN_USE_SERVER_ADDRESS -> widgetUpdateHandler.post {
                if (Preferences.isInUseServerAddressLocal()) upnpPlayer?.refreshStreamUrls()
            }
        }
    }

    private fun applyUpnpSwitch() {
        when (UpnpRoutesGate.change(Preferences.isUpnpEnabled(), upnpRouteProvider != null)) {
            UpnpRoutesGate.Change.REGISTER -> initializeUpnpRoutes()
            UpnpRoutesGate.Change.RELEASE -> {
                // Bring playback home first, or the renderer keeps playing with nothing left to control it.
                // Paused there, since a settings switch should not start the phone's speaker by itself.
                upnpPlayer?.let {
                    setPlayer(it, exoplayer)
                    exoplayer.playWhenReady = false
                }
                releaseUpnpRoutes()
            }
            UpnpRoutesGate.Change.NONE -> Unit
        }
    }

    private fun releaseUpnpRoutes() {
        upnpRouteProvider?.let { provider ->
            provider.selectionListener = null
            MediaRouter.getInstance(this).removeProvider(provider)
            provider.release()
        }
        upnpRouteProvider = null
        // Left playing on the renderer otherwise, with nothing left to control it.
        upnpPlayer?.release()
        upnpPlayer = null
    }

    open fun releasePlayers() {
        exoplayer.release()
    }

    fun getQueueFromPlayer(player: Player): List<MediaItem> {
        return (0..player.mediaItemCount - 1).map(player::getMediaItemAt)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession.player

        if (!player.playWhenReady || player.mediaItemCount == 0) {
            // App swiped away while paused - write the final position so the resume
            // point (and server bookmark) reflect exactly where the user stopped.
            if (player.currentMediaItem != null && player.currentPosition > 0 &&
                player.playbackState != Player.STATE_ENDED) {
                MediaManager.setResumePoint(player.currentMediaItem, player.currentPosition)
            }
            stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        WidgetPartialUpdater.rememberConfiguration(resources.configuration)

        playerInitHook()
        carConnectionWatcher = CarConnectionWatcher(this) { connected ->
            carQueue?.setCarConnected(connected)
        }.also { it.start() }
        initializeEqualizer()
        initializeNetworkListener()
        applyUpnpSwitch()
        App.getInstance().preferences.registerOnSharedPreferenceChangeListener(upnpSwitchListener)
        queueRestore.startup(mediaLibrarySession.player)
    }

    override fun onGetSession(controllerInfo: ControllerInfo): MediaLibrarySession {
        return mediaLibrarySession
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        when (WidgetPartialUpdater.refreshAfterConfigurationChange(this, newConfig)) {
            WidgetRefresh.FULL -> updateWidget(mediaLibrarySession.player)
            WidgetRefresh.SECONDARY_CONTROLS -> updateWidgetSecondaryControls(mediaLibrarySession.player)
            WidgetRefresh.NONE -> Unit
        }
    }

    override fun onDestroy() {
        // Before the players are released, while the current item and position are still readable.
        val player = mediaLibrarySession.player
        endPlaybackSession(player.currentMediaItem, player.currentPosition, player.playbackParameters.speed)
        QueuePreloader.cancel()
        serviceDestroyed = true
        queueRestore.cancel()
        // Process scoped, so it outlives the service unless it is cleared here.
        MediaServiceExtensionRegistry.handler = null
        FavoriteRegistry.onChange = null
        carConnectionWatcher?.release()
        releaseNetworkCallback()
        equalizerManager.release(exoplayer.audioSessionId)
        ReplayGainUtil.release()
        stopWidgetUpdates()
        queueSyncHandler.removeCallbacks(queueSyncRunnable)
        stopRadioHeaderChecks()
        SleepTimerManager.getInstance().stopEndOfTrackPoller()
        SleepTimerManager.getInstance().setServiceActionListener(null)
        radioHeaderCheckExecutor.shutdown()
        if (::bitmapLoader.isInitialized) bitmapLoader.shutdown()
        App.getInstance().preferences.unregisterOnSharedPreferenceChangeListener(upnpSwitchListener)
        releaseUpnpRoutes()
        releasePlayers()
        mediaLibrarySession.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        // Check if the intent is for our custom equalizer binder
        if (intent?.action == ACTION_BIND_EQUALIZER) {
            return binder
        }
        // Otherwise, handle it as a normal MediaLibraryService connection
        return super.onBind(intent)
    }

    private fun initializeExoPlayer() {
        exoplayer = ExoPlayer.Builder(this)
            .setRenderersFactory(getRenderersFactory())
            .setMediaSourceFactory(getMediaSourceFactory())
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(initializeLoadControl())
            .build()

        exoplayer.shuffleModeEnabled = Preferences.isShuffleModeEnabled()
        exoplayer.repeatMode = Preferences.getRepeatMode()
        exoplayer.playbackParameters = getPlaybackParameters(Preferences.getPlaybackSpeed())
    }

    private fun getPlaybackParameters(speed: Float): PlaybackParameters {
        val pitch = if (Preferences.isPlaybackSpeedPitchEnabled()) getAdjustedPitch(speed) else 1.0f
        return PlaybackParameters(speed, pitch)
    }

    private fun getAdjustedPitch(speed: Float): Float {
        return if (Preferences.isPlaybackSpeedManualPitchEnabled()) {
            Preferences.getPlaybackSpeedManualPitch()
        } else {
            speed
        }
    }

    private fun buildBackend(): EqualizerBackend =
        when (Preferences.getSelectedEqualizer()) {
            1 -> BuiltinBackend()
            2 -> ExternalBackend()
            3 -> ParametricBackend(parametricEqProcessor)
            else -> DefaultBackend()
        }

    private fun initializeEqualizer() {
        equalizerManager = EqualizerManager(buildBackend(), baseContext)
        equalizerManager.attach(exoplayer.audioSessionId)
        sendBroadcast(Intent(ACTION_EQUALIZER_UPDATED))
    }

    fun reloadEqualizer() {
        equalizerManager.release(exoplayer.audioSessionId)
        equalizerManager = EqualizerManager(buildBackend(), baseContext)
        equalizerManager.attach(exoplayer.audioSessionId)
        sendBroadcast(Intent(ACTION_RELOAD_EQUALIZER))
    }

    private fun initializeMediaLibrarySession(player: Player) {
        Log.d(TAG, "initializeMediaLibrarySession")
        val sessionIntent = Intent(this, MainActivity::class.java).apply {
            action = Constants.ACTION_OPEN_NOW_PLAYING
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                sessionIntent,
                FLAG_IMMUTABLE or FLAG_UPDATE_CURRENT
            )

        bitmapLoader = SyncBitmapLoader(applicationContext)

        val callback = getMediaLibrarySessionCallback()
        carQueue = (callback as? BaseSessionCallback)?.carQueue?.also { it.follow(player) }
        mediaLibrarySession =
            MediaLibrarySession.Builder(this, player, callback)
                .setSessionActivity(sessionActivityPendingIntent)
                .setPeriodicPositionUpdateEnabled(false)
                .setBitmapLoader(bitmapLoader)
                .build()
        carQueue?.attach(mediaLibrarySession)
    }

    private fun initializeNetworkListener() {
        networkCallback = CustomNetworkCallback()
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(
            networkCallback
        )
        updateMediaItems(mediaLibrarySession.player)
    }

    private fun initializeLoadControl(): DefaultLoadControl {
        val preloadSec = Preferences.getSongPreloadBuffer().toLong()
        val preloadMs = TimeUnit.SECONDS.toMillis(preloadSec).toInt()
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                preloadMs,
                preloadMs,
                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_MS,
                DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .build()
    }

    private fun releaseNetworkCallback() {
        getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(networkCallback)
    }

    private fun tickWidget(player: Player, now: Long) {
        if (!powerManager.isInteractive) return
        val coverId = player.currentMediaItem?.mediaMetadata?.extras?.getString("coverArtId")
        if (now - lastWidgetFullUpdateAt >= WIDGET_COVER_RETRY_MS &&
            WidgetState.needsCover(coverId) && WidgetPartialUpdater.hasWidgets(this)
        ) {
            updateWidget(player)
        } else {
            updateWidgetTiming(player)
        }
    }

    private fun updateWidget(player: Player) {
        lastWidgetFullUpdateAt = SystemClock.elapsedRealtime()
        val mi = player.currentMediaItem
        val title = mi?.mediaMetadata?.title?.toString()
            ?: mi?.mediaMetadata?.extras?.getString("title")
        val artist = mi?.mediaMetadata?.artist?.toString()
            ?: mi?.mediaMetadata?.extras?.getString("artist")
        val album = mi?.mediaMetadata?.albumTitle?.toString()
            ?: mi?.mediaMetadata?.extras?.getString("album")
        val extras = mi?.mediaMetadata?.extras
        val coverId = extras?.getString("coverArtId")
        val songLink = extras?.getString("assetLinkSong")
            ?: AssetLinkUtil.buildLink(AssetLinkUtil.TYPE_SONG, extras?.getString("id"))
        val albumLink = extras?.getString("assetLinkAlbum")
            ?: AssetLinkUtil.buildLink(AssetLinkUtil.TYPE_ALBUM, extras?.getString("albumId"))
        val artistLink = extras?.getString("assetLinkArtist")
            ?: AssetLinkUtil.buildLink(AssetLinkUtil.TYPE_ARTIST, extras?.getString("artistId"))
        val position = player.currentPosition.takeIf { it != C.TIME_UNSET } ?: 0L
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        WidgetUpdateManager.updateFromState(
            this,
            title ?: "",
            artist ?: "",
            album ?: "",
            coverId,
            player.isPlaying,
            player.shuffleModeEnabled,
            player.repeatMode,
            position,
            duration,
            songLink,
            albumLink,
            artistLink,
            WidgetState.version(),
            WidgetState.version()
        )
    }

    private fun updateWidgetTiming(player: Player) {
        val position = player.currentPosition.takeIf { it != C.TIME_UNSET } ?: 0L
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: 0L
        WidgetState.setTiming(position, duration)
        WidgetPartialUpdater.updateTiming(this, position, duration)
    }

    private fun updateWidgetSecondaryControls(player: Player) {
        WidgetState.setSecondaryControls(player.shuffleModeEnabled, player.repeatMode)
        WidgetPartialUpdater.updateSecondaryControls(this, player.shuffleModeEnabled, player.repeatMode)
    }

    private fun scheduleQueueSync() {
        queueSyncHandler.removeCallbacks(queueSyncRunnable)
        val blocked = !Preferences.isSyncronizationEnabled()
        if (blocked) return
        if (!hasPlayedSinceRestore) return
        queueSyncHandler.postDelayed(queueSyncRunnable, QUEUE_SYNC_DEBOUNCE_MS)
    }

    private fun saveQueueNow() {
        val player = mediaLibrarySession.player
        player.currentMediaItem?.mediaId?.let { id ->
            QueueRepository().savePlayQueueToServer(id, player.currentPosition)
        }
    }

    private fun scheduleWidgetUpdates() {
        if (widgetUpdateScheduled) return
        widgetUpdateHandler.postDelayed(widgetUpdateRunnable, WIDGET_UPDATE_INTERVAL_MS)
        widgetUpdateScheduled = true
    }

    private fun stopWidgetUpdates() {
        if (!widgetUpdateScheduled) return
        widgetUpdateHandler.removeCallbacks(widgetUpdateRunnable)
        widgetUpdateScheduled = false
    }

    private fun scheduleRadioHeaderChecks() {
        val player = mediaLibrarySession.player
        val currentItem = player.currentMediaItem ?: return
        val mediaType = currentItem.mediaMetadata.extras?.getString("type")
        if (mediaType != Constants.MEDIA_TYPE_RADIO) return
        
        if (radioHeaderCheckScheduled) return
        
        // Check immediately, then periodically
        checkRadioHttpHeaders()
        radioHeaderCheckFuture = radioHeaderCheckExecutor.scheduleWithFixedDelay(
            radioHeaderCheckRunnable,
            RADIO_HEADER_CHECK_INTERVAL_SECONDS,
            RADIO_HEADER_CHECK_INTERVAL_SECONDS,
            TimeUnit.SECONDS
        )
        radioHeaderCheckScheduled = true
    }

    private fun stopRadioHeaderChecks() {
        if (!radioHeaderCheckScheduled) return
        radioHeaderCheckFuture?.cancel(false)
        radioHeaderCheckFuture = null
        radioHeaderCheckScheduled = false
    }

    private fun checkRadioHttpHeaders() {
        val player = mediaLibrarySession.player
        val currentItem = player.currentMediaItem ?: return
        val extras = currentItem.mediaMetadata.extras
        val mediaType = extras?.getString("type")
        if (mediaType != Constants.MEDIA_TYPE_RADIO) return
        
        // Skip if we already have embedded metadata (ICY/ID3) - HTTP headers are only fallback
        val hasEmbeddedMetadata = !currentItem.mediaMetadata.artist.isNullOrBlank() ||
                !currentItem.mediaMetadata.title.isNullOrBlank() ||
                (!extras.getString("radioArtist").isNullOrBlank()) ||
                (!extras.getString("radioTitle").isNullOrBlank())
        if (hasEmbeddedMetadata) return
        
        val streamUrl = extras?.getString("uri") ?: currentItem.requestMetadata.mediaUri?.toString()
        if (streamUrl.isNullOrBlank()) return

        try {
            val url = URL(streamUrl)
            val connection = url.openConnection() as? HttpURLConnection ?: return
            
            // Only try HEAD request (lightweight) - skip GET fallback as it's unreliable
            connection.requestMethod = "HEAD"
            connection.setRequestProperty("Icy-MetaData", "1")
            connection.setRequestProperty("User-Agent", "Tempus/1.0")
            connection.connectTimeout = 3000 // Reduced timeout
            connection.readTimeout = 3000
            
            connection.connect()
            
            if (connection.responseCode >= 400) {
                connection.disconnect()
                return
            }
            
            // Check for metadata in HTTP headers
            val streamTitle = connection.getHeaderField("icy-name")
                ?: connection.getHeaderField("StreamTitle")
                ?: connection.getHeaderField("stream-title")
            
            connection.disconnect()
            
            if (!streamTitle.isNullOrBlank()) {
                processStreamTitle(streamTitle, player)
            }
        } catch (e: Exception) {
            // Silently fail - this is a fallback mechanism, ICY metadata is primary
        }
    }
    
    private fun processStreamTitle(streamTitle: String, player: Player) {
        // Parse "Artist - Title" format
        val parts = streamTitle.split(" - ", limit = 2)
        val artist = if (parts.size == 2) parts[0].trim().ifEmpty { null } else null
        val title = if (parts.size == 2) parts[1].trim().ifEmpty { null } else streamTitle.trim().ifEmpty { null }
        
        if (artist.isNullOrBlank() && title.isNullOrBlank()) return
        if (artist == lastRadioArtist && title == lastRadioTitle) return // Deduplicate
        
        lastRadioArtist = artist
        lastRadioTitle = title
        
        // Update on main thread
        widgetUpdateHandler.post {
            val currentItemNow = player.currentMediaItem ?: return@post
            val currentIndex = player.currentMediaItemIndex
            if (currentIndex == C.INDEX_UNSET) return@post
            
            val currentExtras = currentItemNow.mediaMetadata.extras
            if (currentExtras?.getString("type") != Constants.MEDIA_TYPE_RADIO) return@post
            
            // Double-check we still don't have embedded metadata (might have arrived since check)
            val hasEmbeddedMetadata = !currentItemNow.mediaMetadata.artist.isNullOrBlank() ||
                    !currentItemNow.mediaMetadata.title.isNullOrBlank() ||
                    (!currentExtras.getString("radioArtist").isNullOrBlank()) ||
                    (!currentExtras.getString("radioTitle").isNullOrBlank())
            if (hasEmbeddedMetadata) return@post
            
            val metadataBuilder = currentItemNow.mediaMetadata.buildUpon()
            val newExtras = Bundle(currentExtras ?: Bundle())
            
            // Store individual values in extras for UI
            artist?.let { newExtras.putString("radioArtist", it) }
            title?.let { newExtras.putString("radioTitle", it) }
            
            // Get station name (preserve if already set)
            val stationName = currentExtras?.getString("stationName")
                ?: currentItemNow.mediaMetadata.title?.toString()
                ?: ""
            if (stationName.isNotBlank()) {
                newExtras.putString("stationName", stationName)
            }
            
            // Format for notification/player: Title = "Artist - Song", Artist = "Station Name"
            val formattedTitle = when {
                !artist.isNullOrBlank() && !title.isNullOrBlank() -> "$artist - $title"
                !title.isNullOrBlank() -> title
                !artist.isNullOrBlank() -> artist
                else -> stationName
            }
            
            metadataBuilder.setTitle(formattedTitle)
            if (stationName.isNotBlank()) {
                metadataBuilder.setArtist(stationName)
            }
            metadataBuilder.setExtras(newExtras)
            
            (player as? ExoPlayer)?.let { exo ->
                exo.replaceMediaItem(currentIndex, currentItemNow.buildUpon()
                    .setMediaMetadata(metadataBuilder.build())
                    .build())
                updateWidget(exo)
            }
        }
    }

    private fun getRenderersFactory(): DefaultRenderersFactory {
        val extensionRendererMode = if (DownloadUtil.useExtensionRenderers())
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        else
            DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF

        return object : DefaultRenderersFactory(this) {
            init {
                setExtensionRendererMode(extensionRendererMode)
            }

            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf<AudioProcessor>(ReplayGainUtil.getAudioProcessor(), parametricEqProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                    .build()
            }
        }
    }

    private fun getMediaSourceFactory(): MediaSource.Factory = DynamicMediaSourceFactory(this)

    private inner class CustomNetworkCallback : ConnectivityManager.NetworkCallback() {
        @Volatile
        private var lastTransport = MusicUtil.getActiveTransport()

        @Volatile
        private var lastNetwork: Network? = null

        private fun recheckAddress(network: Network, transport: Int, networkChanged: Boolean) {
            val server = Preferences.getServer()
            val local = Preferences.getLocalAddress()
            if (server.isNullOrEmpty() || local.isNullOrEmpty() || server == local || ConnectionUtil.isPingDeferred()) return

            val onLocal = Preferences.isInUseServerAddressLocal()
            App.getSubsonicClientInstance(local).systemClient.ping().enqueue(object : Callback<ApiResponse> {
                override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                    onPinged(response.isSuccessful && response.body() != null)
                }

                override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                    onPinged(false)
                }

                private fun onPinged(answered: Boolean) {
                    val needsSwitch = answered != onLocal
                    if (needsSwitch || networkChanged) switchAddress(network, transport, onLocal, server, local, needsSwitch)
                }
            })
        }

        fun recheckAfterPlayerError() {
            val network = lastNetwork ?: return
            recheckAddress(network, lastTransport, false)
        }

        private fun switchAddress(network: Network, transport: Int, fromLocal: Boolean, server: String, local: String, needsSwitch: Boolean) {
            widgetUpdateHandler.post {
                if (serviceDestroyed || network != lastNetwork || transport != lastTransport ||
                    !CacheUtil.isConnected() || ConnectionUtil.isPingDeferred() ||
                    Preferences.getServer() != server || Preferences.getLocalAddress() != local) return@post

                if (needsSwitch && Preferences.isInUseServerAddressLocal() == fromLocal) {
                    if (fromLocal) {
                        Log.d(TAG, "Local server address unreachable, switching")
                        Preferences.setServerSwitchableTimer()
                        ConnectionUtil.useServerAddress(server)
                    } else {
                        Log.d(TAG, "Local server address answered, switching")
                        ConnectionUtil.useServerAddress(local)
                    }
                }
                restartIfFailed()
            }
        }

        private fun restartIfFailed() {
            lastPlayerErrorRecoveryMs = 0L

            val player = mediaLibrarySession.player
            if (player === exoplayer && player.playbackState == Player.STATE_IDLE && player.playerError != null && !stoppedSinceError) {
                if (SystemClock.elapsedRealtime() < restartableUntilMs) player.prepare()
                else Log.d(TAG, "Player error is too old to restart")
            }
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            val transport = MusicUtil.transportOf(networkCapabilities)
            val transportChanged = transport != lastTransport
            if (network == lastNetwork && !transportChanged) return
            lastNetwork = network
            lastTransport = transport

            recheckAddress(network, transport, true)
            if (!transportChanged) return

            val resolvable = transport == NetworkCapabilities.TRANSPORT_WIFI ||
                    transport == NetworkCapabilities.TRANSPORT_CELLULAR
            if (resolvable) MusicUtil.primeActiveTransport(transport)

            widgetUpdateHandler.post {
                if (serviceDestroyed) return@post
                if (resolvable) updateMediaItems(mediaLibrarySession.player)
                QueuePreloader.preload(this@BaseMediaService, mediaLibrarySession.player)
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getEqualizerManager(): EqualizerManager {
            return equalizerManager
        }

        fun getPlayer(): ExoPlayer {
            return exoplayer
        }

        fun reloadEqualizer() {
            this@BaseMediaService.reloadEqualizer()
        }
    }
}
private const val QUEUE_SYNC_DEBOUNCE_MS = 2000L
// Delay after the last skip/seek/play before saving; each new trigger restarts it,
// so skipping several songs in quick succession causes only one save.
private const val WIDGET_UPDATE_INTERVAL_MS = 1000L
private const val WIDGET_COVER_RETRY_MS = 10_000L
// How often to re-persist the resume point (and server bookmark) during playback, so a
// force-close or stop mid-playback still lands within a few seconds of where you were.
private const val RESUME_SAVE_INTERVAL_MS = 15000L
private const val RADIO_HEADER_CHECK_INTERVAL_SECONDS = 30L // Reduced frequency - only fallback when ICY fails
private const val RESUME_PLACEHOLDER_NOTIFICATION_ID = 1002

@UnstableApi
internal class QueueRestore(
    private val main: Executor,
    private val updateWidget: (Player) -> Unit,
    private val onPlaybackResumeFailed: () -> Unit = {},
    private val background: Executor = Executor { Thread(it).start() },
    private val load: () -> MediaItemsWithStartPosition = ::loadSavedQueue
) {
    private var pending: ListenableFuture<MediaItemsWithStartPosition>? = null
    private var media3WillApply = false
    @Volatile private var destroyed = false

    fun startup(player: Player) {
        if (destroyed || player.mediaItemCount > 0) return
        val future = request(player)
        Futures.addCallback(future, object : FutureCallback<MediaItemsWithStartPosition> {
            override fun onSuccess(result: MediaItemsWithStartPosition) {
                if (destroyed || media3WillApply || player.mediaItemCount > 0) return
                player.setMediaItems(result.mediaItems, result.startIndex, result.startPositionMs)
                player.prepare()
                updateWidget(player)
            }

            override fun onFailure(t: Throwable) {
                if (!destroyed) Log.d(TAG, "Queue unavailable for startup", t)
            }
        }, MoreExecutors.directExecutor())
    }

    fun resume(player: Player, isForPlayback: Boolean): ListenableFuture<MediaItemsWithStartPosition> {
        val future = request(player)
        val shared = Futures.nonCancellationPropagating(future)
        if (!isForPlayback) return shared
        media3WillApply = true
        // Media3 applies a playback result to the player, so refuse it if something else
        // filled the queue while it loaded. Metadata-only requests never touch the player.
        val playback = Futures.transform(shared, { result ->
            check(player.mediaItemCount == 0) { "Queue restore superseded" }
            result
        }, main)
        Futures.addCallback(playback, object : FutureCallback<MediaItemsWithStartPosition> {
            override fun onSuccess(result: MediaItemsWithStartPosition) = Unit

            override fun onFailure(t: Throwable) {
                // A superseded restore means something else filled the player and will play it.
                if (!destroyed && player.mediaItemCount == 0) onPlaybackResumeFailed()
            }
        }, main)
        return playback
    }

    fun cancel() {
        destroyed = true
        pending?.cancel(true)
    }

    private fun request(player: Player): ListenableFuture<MediaItemsWithStartPosition> {
        if (destroyed) return Futures.immediateCancelledFuture()
        pending?.takeUnless { it.isDone }?.let { return it }
        media3WillApply = false
        val future = mapQueue(player)
        pending = future
        future.addListener({ if (pending === future) pending = null }, main)
        return future
    }

    private fun mapQueue(player: Player): ListenableFuture<MediaItemsWithStartPosition> {
        val mapped = Futures.submit(Callable {
            while (!destroyed && ConnectionUtil.pingsOutstanding()) Thread.sleep(25)
            check(!destroyed)
            Preferences.getInUseServerAddress() to load()
        }, background)
        return Futures.transformAsync(mapped, { (address, result) ->
            check(!destroyed) { "Queue restore superseded" }
            if (address != Preferences.getInUseServerAddress()) mapQueue(player)
            else Futures.immediateFuture(result)
        }, main)
    }
}

@UnstableApi
private fun loadSavedQueue(): MediaItemsWithStartPosition {
    val repository = QueueRepository()
    val stored = repository.media
    check(!stored.isNullOrEmpty()) { "No saved queue" }
    val items = MappingUtil.mapMediaItems(stored)
    val lastPlayed = try {
        repository.lastPlayedMedia
    } catch (_: Exception) {
        null
    }
    return resumeItems(items, lastPlayed)
}

@UnstableApi
internal fun resumeItems(items: List<MediaItem>, lastPlayed: Queue?): MediaItemsWithStartPosition {
    check(items.isNotEmpty()) { "No playable items in saved queue" }
    if (lastPlayed != null) {
        val index = MappingUtil.indexOfMediaId(items, lastPlayed.id)
        if (index >= 0) return MediaItemsWithStartPosition(items, index, MediaManager.resumePosition(lastPlayed))
    }
    return MediaItemsWithStartPosition(items, 0, 0L)
}
