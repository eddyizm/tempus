package com.eddyizm.tempus.util

import android.util.Log
import androidx.annotation.Keep
import androidx.core.content.edit
import androidx.media3.common.Player
import com.eddyizm.tempus.App
import com.eddyizm.tempus.model.HomeSector
import com.eddyizm.tempus.subsonic.models.OpenSubsonicExtension
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken


object Preferences {
    const val THEME = "theme"
    const val UPNP_ENABLED = "upnp_enabled"
    const val UPNP_OUTPUT_SWITCHER_ENABLED = "upnp_output_switcher_enabled"
    const val LAN_REMOTE_ENABLED = "lan_remote_enabled"
    const val DARK_THEME_BLACK = "dark_theme_black"
    const val COLOR_ACCENT = "color_accent"
    const val DYNAMIC_COLOR_ACCENT = "dynamic_color_accent"
    private const val SERVER = "server"
    private const val USER = "user"
    private const val PASSWORD = "password"
    private const val TOKEN = "token"
    private const val SALT = "salt"
    private const val LOW_SECURITY = "low_security"
    private const val CLIENT_CERT = "client_cert"
    private const val CUSTOM_HEADERS = "custom_headers"
    private const val BASIC_AUTH = "basic_auth"
    private const val PROXY_USERNAME = "proxy_username"
    private const val PROXY_PASSWORD = "proxy_password"
    private const val BATTERY_OPTIMIZATION = "battery_optimization"
    private const val SERVER_ID = "server_id"
    private const val OPEN_SUBSONIC = "open_subsonic"
    private const val OPEN_SUBSONIC_EXTENSIONS = "open_subsonic_extensions"
    private const val LOCAL_ADDRESS = "local_address"
    const val IN_USE_SERVER_ADDRESS = "in_use_server_address"
    private const val NEXT_SERVER_SWITCH = "next_server_switch"
    private const val PLAYBACK_SPEED = "playback_speed"
    private const val PLAYBACK_SPEED_PITCH = "playback_speed_pitch"
    private const val PLAYBACK_SPEED_MANUAL_PITCH = "playback_speed_manual_pitch"
    private const val PLAYBACK_SPEED_MANUAL_PITCH_VALUE = "playback_speed_manual_pitch_value"
    private const val BITRATE_VISIBLE = "bitrate_visible"
    private const val QUICK_ACTION_VISIBLE = "quick_action_visible"
    private const val TRACK_NUMBER_VISIBLE = "track_number_visible"
    private const val ALBUM_YEAR_VISIBLE = "album_year_visible"
    private const val SKIP_SILENCE = "skip_silence"
    private const val SHUFFLE_MODE = "shuffle_mode"
    private const val REPEAT_MODE = "repeat_mode"
    private const val IMAGE_CACHE_SIZE = "image_cache_size"
    private const val STREAMING_CACHE_SIZE = "streaming_cache_size"
    private const val LANDSCAPE_ITEMS_PER_ROW = "landscape_items_per_row"
    private const val ENABLE_DRAWER_ON_PORTRAIT = "enable_drawer_on_portrait"
    private const val HIDE_BOTTOM_NAVBAR_ON_PORTRAIT = "hide_bottom_navbar_on_portrait"
    private const val IMAGE_SIZE = "image_size"
    private const val MAX_BITRATE_WIFI = "max_bitrate_wifi"
    private const val MAX_BITRATE_MOBILE = "max_bitrate_mobile"
    private const val AUDIO_TRANSCODE_FORMAT_WIFI = "audio_transcode_format_wifi"
    private const val AUDIO_TRANSCODE_FORMAT_MOBILE = "audio_transcode_format_mobile"
    private const val WIFI_ONLY = "wifi_only"
    private const val DOWNLOAD_WIFI_ONLY = "download_wifi_only"
    private const val DOWNLOAD_DATABASE_REPAIRED = "download_database_repaired_version"
    private const val DOWNLOAD_REPAIR_ATTEMPTS = "download_repair_attempts"
    private const val ALBUM_ARTIST_BACKFILLED = "album_artist_backfilled_version"
    private const val ALBUM_ARTIST_ATTEMPTS = "album_artist_backfill_attempts"
    private const val ALBUM_ARTIST_ATTEMPTS_VERSION = "album_artist_backfill_attempts_version"
    private const val DATA_SAVING_MODE = "data_saving_mode"
    private const val EXPERIMENTAL_COVER_ART_CACHE = "experimental_cover_art_cache"
    private const val SERVER_UNREACHABLE = "server_unreachable"
    private const val SYNC_STARRED_ARTISTS_FOR_OFFLINE_USE = "sync_starred_artists_for_offline_use"
    private const val SYNC_STARRED_ALBUMS_FOR_OFFLINE_USE = "sync_starred_albums_for_offline_use"
    private const val SYNC_STARRED_TRACKS_FOR_OFFLINE_USE = "sync_starred_tracks_for_offline_use"
    private const val AUTO_DOWNLOAD_PLAYED_TRACKS = "auto_download_played_tracks"
    private const val QUEUE_SYNCING = "queue_syncing"
    private const val ROUNDED_CORNER = "rounded_corner"
    private const val ROUNDED_CORNER_SIZE = "rounded_corner_size"
    private const val PODCAST_SECTION_VISIBILITY = "podcast_section_visibility"
    private const val RADIO_SECTION_VISIBILITY = "radio_section_visibility"
    private const val AUTO_DOWNLOAD_LYRICS = "auto_download_lyrics"
    private const val MUSIC_DIRECTORY_SECTION_VISIBILITY = "music_directory_section_visibility"
    private const val REPLAY_GAIN_MODE = "replay_gain_mode"
    private const val REPLAY_GAIN_PREVENT_CLIPPING = "replay_gain_prevent_clipping"
    private const val LOUDNESS_PREAMP = "loudness_preamp"
    private const val AUDIO_TRANSCODE_PRIORITY = "audio_transcode_priority"
    private const val STREAMING_CACHE_STORAGE = "streaming_cache_storage"
    private const val DOWNLOAD_STORAGE = "download_storage"
    private const val DOWNLOAD_DIRECTORY_URI = "download_directory_uri"
    private const val DEFAULT_DOWNLOAD_VIEW_TYPE = "default_download_view_type"
    private const val AUDIO_TRANSCODE_DOWNLOAD = "audio_transcode_download"
    private const val AUDIO_TRANSCODE_DOWNLOAD_PRIORITY = "audio_transcode_download_priority"
    private const val MAX_BITRATE_DOWNLOAD = "max_bitrate_download"
    private const val AUDIO_TRANSCODE_FORMAT_DOWNLOAD = "audio_transcode_format_download"
    private const val SHARE = "share"
    private const val SCROBBLING = "scrobbling"
    private const val SONG_PRELOAD_BUFFER = "song_preload_buffer"
    private const val PRECACHE_TRACKS_COUNT = "precache_tracks_count"
    private const val PRECACHE_WIFI_ONLY = "precache_wifi_only"
    private const val SKIP_MIN_STAR_RATING = "skip_min_star_rating"
    private const val MIN_STAR_RATING = "min_star_rating"
    private const val ALWAYS_ON_DISPLAY = "always_on_display"
    private const val AUDIO_QUALITY_PER_ITEM = "audio_quality_per_item"
    private const val HOME_SECTOR_LIST = "home_sector_list"
    private const val SONG_RATING_PER_ITEM = "song_rating_per_item"
    private const val RATING_PER_ITEM = "rating_per_item"
    private const val NEXT_UPDATE_CHECK = "next_update_check"
    private const val GITHUB_UPDATE_CHECK = "github_update_check"
    private const val CONTINUOUS_PLAY = "continuous_play"
    private const val NUMBER_TRACKS_KEEP_IN_QUEUE = "number_tracks_keep_in_queue"
    private const val FALLBACK_TO_RANDOM_TRACKS = "fallback_to_random_tracks"
    private const val LAST_INSTANT_MIX = "last_instant_mix"
    private const val ALLOW_PLAYLIST_DUPLICATES = "allow_playlist_duplicates"
    private const val HOME_SORT_PLAYLISTS = "home_sort_playlists"
    private const val DEFAULT_HOME_SORT_PLAYLISTS_SORT_ORDER = Constants.PLAYLIST_ORDER_BY_NAME
    private const val SELECTED_EQUALIZER = "selected_equalizer"
    private const val EQUALIZER_ENABLED = "equalizer_enabled"
    private const val EQUALIZER_BAND_LEVELS = "equalizer_band_levels"
    private const val PARAMETRIC_EQ_PROFILE = "parametric_eq_profile"
    private const val PARAMETRIC_EQ_NAME = "parametric_eq_name"
    private const val MINI_SHUFFLE_BUTTON_VISIBILITY = "mini_shuffle_button_visibility"
    private const val CUSTOM_COMMAND_FIRST_BUTTON = "custom_command_first_button"
    private const val CUSTOM_COMMAND_SECOND_BUTTON = "custom_command_second_button"
    private const val ALBUM_DETAIL = "album_detail"
    private const val ALBUM_SORT_ORDER = "album_sort_order"
    private const val DEFAULT_ALBUM_SORT_ORDER = Constants.ALBUM_ORDER_BY_NAME
    private const val ARTIST_SORT_BY_ALBUM_COUNT= "artist_sort_by_album_count"
    private const val SORT_SEARCH_CHRONOLOGICALLY= "sort_search_chronologically"
    private const val ARTIST_DISPLAY_BIOGRAPHY= "artist_display_biography"
    private const val NETWORK_PING_TIMEOUT = "network_ping_timeout_base"
    
    private const val TILE_SIZE = "tile_size"
    private const val AA_ALBUM_VIEW = "androidauto_album_view"
	private const val AA_HOME_VIEW = "androidauto_home_view"
    private const val AA_PLAYLIST_VIEW = "androidauto_playlist_view"
    private const val AA_PODCAST_VIEW = "androidauto_podcast_view"
    private const val AA_RADIO_VIEW = "androidauto_radio_view"
	private const val AA_FIRST_TAB = "androidauto_first_tab"
	private const val AA_SECOND_TAB = "androidauto_second_tab"
	private const val AA_THIRD_TAB = "androidauto_third_tab"
	private const val AA_FOURTH_TAB = "androidauto_fourth_tab"
    private const val AA_SHUFFLE_GENRE_SONGS = "androidauto_shuffle_genre_songs"
    private const val AA_STARRED_FOR_MADE_FOR_YOU ="androidauto_starred_for_made_for_you"
    private const val DARK_THEME_STYLE = "dark_theme_style"
    private const val AA_SHUFFLE_STARRED_TRACKS = "androidauto_shuffle_starred_tracks"
    private const val AA_SHUFFLE_PLAYLISTS = "androidauto_shuffle_playlists"
    private const val AA_SHUFFLE_DOWNLOADED_TRACKS = "androidauto_shuffle_downloaded_tracks"
    private const val ACTIVE_MUSIC_FOLDER_ID = "active_music_folder_id"
    const val SHORTCUTS_RECENT_PLAYLISTS = "shortcuts_recent_playlists"
    private const val SHORTCUTS_PLAY_MODE = "shortcuts_play_mode"
    const val SHORTCUTS_PLAY_MODE_OPEN = "open"
    const val SHORTCUTS_PLAY_MODE_PLAY = "play"
    const val SHORTCUTS_PLAY_MODE_SHUFFLE = "shuffle"
    const val SHORTCUTS_PLAY_MODE_ASK = "ask"
    private const val SHORTCUTS_PINNED = "shortcuts_pinned"
    private const val SHORTCUTS_RECENT = "shortcuts_recent"

    const val MUSIC_FOLDER_ALL = "default"

    /*
     * Durable per-song resume points, kept outside the queue table because the queue is
     * rebuilt/emptied on every track switch (single-item timeline), which would otherwise wipe
     * saved positions. Each entry also carries enough metadata to render a "Continue listening"
     * overview without server lookups.
     */
    private const val RESUME_POINTS = "resume_points"

    // Hard cap on stored resume points. Ours is a single prefs string that every read re-parses
    // and every write re-serializes, so without a cap it grew to thousands of entries / multiple
    // MB of JSON churn per operation (see capResumePoints).
    private const val MAX_RESUME_POINTS = 200

    data class ResumePoint(
        val id: String,
        val position: Long,
        val title: String?,
        val album: String?,
        val artist: String?,
        val albumId: String?,
        val coverArtId: String?,
        // Media type (podcast/audiobook/...) so a card-resumed item is re-queued with the
        // same resumability it had when the point was saved (see isResumable in MediaManager).
        val type: String?,
        val timestamp: Long,
    )

    @JvmStatic
    fun saveResumePoint(id: String, position: Long, title: String?, album: String?, artist: String?, albumId: String?, coverArtId: String?, type: String?) {
        if (id.isNullOrBlank() || position <= 0L) return
        val pts = getResumePoints()
        pts[id] = ResumePoint(id, position, title, album, artist, albumId, coverArtId, type, System.currentTimeMillis())
        writeResumePoints(pts)
    }

    /** Bulk merge of server bookmarks into the local store - one read + one write, not N. */
    @JvmStatic
    fun saveResumePoints(points: Map<String, ResumePoint>) {
        if (points.isEmpty()) return
        val pts = getResumePoints()
        for ((id, incoming) in points) {
            val existing = pts[id]
            // Don't let a stale value (e.g. an old server bookmark synced in) clobber a
            // locally-written resume point that is newer. Fresher server entries still win.
            if (existing == null || incoming.timestamp >= existing.timestamp) {
                pts[id] = incoming
            }
        }
        writeResumePoints(pts)
    }

    /** Resume position (ms) for a song; 0 if none. */
    @JvmStatic
    fun getResumePoint(id: String): Long {
        return getResumePoints()[id]?.position ?: 0L
    }

    @JvmStatic
    fun clearResumePoint(id: String) {
        val pts = getResumePoints()
        if (pts.remove(id) != null) {
            writeResumePoints(pts)
        }
    }

    /** In-progress items for a "Continue listening" overview, most recent first. */
    @JvmStatic
    fun getContinueListening(): List<ResumePoint> {
        return getResumePoints().values.sortedByDescending { it.timestamp }
    }

    private fun getResumePoints(): MutableMap<String, ResumePoint> {
        val raw = App.getInstance().preferences.getString(RESUME_POINTS, null)
        return try {
            when {
                raw.isNullOrBlank() -> mutableMapOf()
                else -> Gson().fromJson(raw, object : TypeToken<MutableMap<String, ResumePoint>>() {}.type)
                    ?: mutableMapOf()
            }
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    /** Prune + persist. Every writer routes through here, so the cap holds in one place. */
    private fun writeResumePoints(pts: MutableMap<String, ResumePoint>) {
        App.getInstance().preferences.edit()
            .putString(RESUME_POINTS, Gson().toJson(capResumePoints(pts, MAX_RESUME_POINTS)))
            .apply()
    }

	@JvmStatic
    fun getServer(): String? {
        return App.getInstance().preferences.getString(SERVER, null)
    }

    @JvmStatic
    fun setServer(server: String?) {
        App.getInstance().preferences.edit().putString(SERVER, server).apply()
    }

    /**
     * A folder id means nothing on a server that did not issue it, so each server keeps its own.
     *
     * [ACTIVE_MUSIC_FOLDER_ID] stays the ListPreference's key and holds only what that widget is
     * displaying. It is a separate store, and the two agree only because the settings screen
     * copies this value into the widget on every resume.
     */
    private fun activeMusicFolderKey(): String? {
        val serverId = getServerId() ?: return null
        return ACTIVE_MUSIC_FOLDER_ID + "_" + serverId
    }

    /**
     * Null means every library, the default and the behaviour before this setting existed. The
     * ListPreference stores the sentinel "default" for it, same as the language preference.
     */
    @JvmStatic
    fun getActiveMusicFolderId(): String? {
        val key = activeMusicFolderKey() ?: return null
        val stored = App.getInstance().preferences.getString(key, MUSIC_FOLDER_ALL)
        return if (stored == null || stored == MUSIC_FOLDER_ALL) null else stored
    }

    @JvmStatic
    fun setActiveMusicFolderId(musicFolderId: String?) {
        val key = activeMusicFolderKey() ?: return
        App.getInstance().preferences.edit()
            .putString(key, musicFolderId ?: MUSIC_FOLDER_ALL).apply()
    }

    @JvmStatic
    fun getNetworkPingTimeout(): Int {
        val timeoutString = App.getInstance().preferences.getString(NETWORK_PING_TIMEOUT, "2") ?: "2"
        return (timeoutString.toIntOrNull() ?: 2).coerceAtLeast(1)
    }

    @JvmStatic
    fun setNetworkPingTimeout(pingTimeout: String?) {
        App.getInstance().preferences.edit().putString(NETWORK_PING_TIMEOUT, pingTimeout).apply()
    }

    

    @JvmStatic
    fun getUser(): String? {
        return App.getInstance().preferences.getString(USER, null)
    }

    @JvmStatic
    fun setUser(user: String?) {
        App.getInstance().preferences.edit().putString(USER, user).apply()
    }

    @JvmStatic
    fun getPassword(): String? {
        return App.getInstance().preferences.getString(PASSWORD, null)
    }

    @JvmStatic
    fun setPassword(password: String?) {
        App.getInstance().preferences.edit().putString(PASSWORD, password).apply()
    }

    @JvmStatic
    fun getToken(): String? {
        return App.getInstance().preferences.getString(TOKEN, null)
    }

    @JvmStatic
    fun setToken(token: String?) {
        App.getInstance().preferences.edit().putString(TOKEN, token).apply()
    }

    @JvmStatic
    fun getSalt(): String? {
        return App.getInstance().preferences.getString(SALT, null)
    }

    @JvmStatic
    fun setSalt(salt: String?) {
        App.getInstance().preferences.edit().putString(SALT, salt).apply()
    }

    @JvmStatic
    fun isLowScurity(): Boolean {
        return App.getInstance().preferences.getBoolean(LOW_SECURITY, false)
    }

    @JvmStatic
    fun setLowSecurity(isLowSecurity: Boolean) {
        App.getInstance().preferences.edit().putBoolean(LOW_SECURITY, isLowSecurity).apply()
    }

    @JvmStatic
    fun getClientCert(): String? {
        return App.getInstance().preferences.getString(CLIENT_CERT, null)
    }

    @JvmStatic
    fun setClientCert(clientCert: String?) {
        App.getInstance().preferences.edit().putString(CLIENT_CERT, clientCert).apply()
    }

    @JvmStatic
    fun getCustomHeaders(): String? {
        return App.getInstance().preferences.getString(CUSTOM_HEADERS, null)
    }

    @JvmStatic
    fun setCustomHeaders(customHeaders: String?) {
        App.getInstance().preferences.edit().putString(CUSTOM_HEADERS, customHeaders).apply()
    }

    @JvmStatic
    fun isBasicAuth(): Boolean {
        return App.getInstance().preferences.getBoolean(BASIC_AUTH, false)
    }

    @JvmStatic
    fun setBasicAuth(isBasicAuth: Boolean) {
        App.getInstance().preferences.edit().putBoolean(BASIC_AUTH, isBasicAuth).apply()
    }

    @JvmStatic
    fun getProxyUsername(): String? {
        return App.getInstance().preferences.getString(PROXY_USERNAME, null)
    }

    @JvmStatic
    fun setProxyUsername(proxyUsername: String?) {
        App.getInstance().preferences.edit().putString(PROXY_USERNAME, proxyUsername).apply()
    }

    @JvmStatic
    fun getProxyPassword(): String? {
        return App.getInstance().preferences.getString(PROXY_PASSWORD, null)
    }

    @JvmStatic
    fun setProxyPassword(proxyPassword: String?) {
        App.getInstance().preferences.edit().putString(PROXY_PASSWORD, proxyPassword).apply()
    }

    @JvmStatic
    fun getServerId(): String? {
        return App.getInstance().preferences.getString(SERVER_ID, null)
    }

    @JvmStatic
    fun setServerId(serverId: String?) {
        App.getInstance().preferences.edit().putString(SERVER_ID, serverId).apply()
    }

    @JvmStatic
    fun isOpenSubsonic(): Boolean {
        return App.getInstance().preferences.getBoolean(OPEN_SUBSONIC, false)
    }

    @JvmStatic
    fun setOpenSubsonic(isOpenSubsonic: Boolean) {
        App.getInstance().preferences.edit().putBoolean(OPEN_SUBSONIC, isOpenSubsonic).apply()
    }

    @JvmStatic
    fun getOpenSubsonicExtensions(): String? {
        return App.getInstance().preferences.getString(OPEN_SUBSONIC_EXTENSIONS, null)
    }

    @JvmStatic
    fun setOpenSubsonicExtensions(extension: List<OpenSubsonicExtension>) {
        App.getInstance().preferences.edit().putString(OPEN_SUBSONIC_EXTENSIONS, Gson().toJson(extension)).apply()
    }

    @JvmStatic
    fun isAutoDownloadLyricsEnabled(): Boolean {
        val preferences = App.getInstance().preferences

        if (preferences.contains(AUTO_DOWNLOAD_LYRICS)) {
            return preferences.getBoolean(AUTO_DOWNLOAD_LYRICS, false)
        }

        return false
    }

    @JvmStatic
    fun setAutoDownloadLyricsEnabled(isEnabled: Boolean) {
        App.getInstance().preferences.edit()
            .putBoolean(AUTO_DOWNLOAD_LYRICS, isEnabled)
            .apply()
    }

    @JvmStatic
    fun getLocalAddress(): String? {
        return App.getInstance().preferences.getString(LOCAL_ADDRESS, null)
    }

    @JvmStatic
    fun setLocalAddress(address: String?) {
        App.getInstance().preferences.edit().putString(LOCAL_ADDRESS, address).apply()
    }

    @JvmStatic
    fun getInUseServerAddress(): String? {
        return App.getInstance().preferences.getString(IN_USE_SERVER_ADDRESS, null)
            ?.takeIf { it.isNotBlank() }
            ?: getServer()
    }

    @JvmStatic
    fun setInUseServerAddress(address: String?) {
        App.getInstance().preferences.edit().putString(IN_USE_SERVER_ADDRESS, address).apply()
    }

    @JvmStatic
    fun isInUseServerAddressLocal(): Boolean {
        return getInUseServerAddress() == getLocalAddress()
    }

    @JvmStatic
    fun switchInUseServerAddress() {
        val inUseAddress = if (getInUseServerAddress() == getServer()) getLocalAddress() else getServer()
        App.getInstance().preferences.edit().putString(IN_USE_SERVER_ADDRESS, inUseAddress).apply()
    }

    @JvmStatic
    fun isServerSwitchable(): Boolean {
        return App.getInstance().preferences.getLong(
                NEXT_SERVER_SWITCH, 0
        ) + 15000 < System.currentTimeMillis() && !getServer().isNullOrEmpty() && !getLocalAddress().isNullOrEmpty()
    }

    @JvmStatic
    fun setServerSwitchableTimer() {
        App.getInstance().preferences.edit().putLong(NEXT_SERVER_SWITCH, System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun askForOptimization(): Boolean {
        return App.getInstance().preferences.getBoolean(BATTERY_OPTIMIZATION, true)
    }

    @JvmStatic
    fun dontAskForOptimization() {
        App.getInstance().preferences.edit().putBoolean(BATTERY_OPTIMIZATION, false).apply()
    }

    @JvmStatic
    fun getPlaybackSpeed(): Float {
        return App.getInstance().preferences.getFloat(PLAYBACK_SPEED, 1f)
    }

    @JvmStatic
    fun setPlaybackSpeed(playbackSpeed: Float) {
        App.getInstance().preferences.edit().putFloat(PLAYBACK_SPEED, playbackSpeed).apply()
    }

    @JvmStatic
    fun isPlaybackSpeedPitchEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(PLAYBACK_SPEED_PITCH, false)
    }

    @JvmStatic
    fun setPlaybackSpeedPitchEnabled(isEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(PLAYBACK_SPEED_PITCH, isEnabled).apply()
    }

    @JvmStatic
    fun isPlaybackSpeedManualPitchEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(PLAYBACK_SPEED_MANUAL_PITCH, false)
    }

    @JvmStatic
    fun setPlaybackSpeedManualPitchEnabled(isEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(PLAYBACK_SPEED_MANUAL_PITCH, isEnabled).apply()
    }

    @JvmStatic
    fun getPlaybackSpeedManualPitch(): Float {
        return App.getInstance().preferences.getFloat(PLAYBACK_SPEED_MANUAL_PITCH_VALUE, 1f)
    }

    @JvmStatic
    fun setPlaybackSpeedManualPitch(pitch: Float) {
        App.getInstance().preferences.edit().putFloat(PLAYBACK_SPEED_MANUAL_PITCH_VALUE, pitch).apply()
    }

    @JvmStatic
    fun getBitrateVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(BITRATE_VISIBLE, true)
    }

    @JvmStatic
    fun setBitrateVisible(bitrateVisible: Boolean) {
        App.getInstance().preferences.edit().putBoolean(BITRATE_VISIBLE, bitrateVisible).apply()
    }

    @JvmStatic
    fun getQuickActionVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(QUICK_ACTION_VISIBLE, true)
    }

    @JvmStatic
    fun setQuickActionVisible(quickActionVisible: Boolean) {
        App.getInstance().preferences.edit().putBoolean(QUICK_ACTION_VISIBLE, quickActionVisible).apply()
    }

    @JvmStatic
    fun getTrackNumberVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(TRACK_NUMBER_VISIBLE, false)
    }

    @JvmStatic
    fun setTrackNumberVisible(trackNumberVisible: Boolean) {
        App.getInstance().preferences.edit().putBoolean(TRACK_NUMBER_VISIBLE, trackNumberVisible).apply()
    }

    @JvmStatic
    fun getAlbumYearVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(ALBUM_YEAR_VISIBLE, false)
    }

    fun setAlbumYearVisible(albumYearVisible: Boolean) {
        App.getInstance().preferences.edit().putBoolean(ALBUM_YEAR_VISIBLE, albumYearVisible).apply()
    }

    @JvmStatic
    fun isSkipSilenceMode(): Boolean {
        return App.getInstance().preferences.getBoolean(SKIP_SILENCE, false)
    }

    @JvmStatic
    fun setSkipSilenceMode(isSkipSilenceMode: Boolean) {
        App.getInstance().preferences.edit().putBoolean(SKIP_SILENCE, isSkipSilenceMode).apply()
    }

    @JvmStatic
    fun isShuffleModeEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SHUFFLE_MODE, false)
    }

    @JvmStatic
    fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(SHUFFLE_MODE, shuffleModeEnabled).apply()
    }

    @JvmStatic
    fun getRepeatMode(): Int {
        return App.getInstance().preferences.getInt(REPEAT_MODE, Player.REPEAT_MODE_OFF)
    }

    @JvmStatic
    fun setRepeatMode(repeatMode: Int) {
        App.getInstance().preferences.edit().putInt(REPEAT_MODE, repeatMode).apply()
    }

    @JvmStatic
    fun getImageCacheSize(): Int {
        return App.getInstance().preferences.getString(IMAGE_CACHE_SIZE, "500")!!.toInt()
    }

    @JvmStatic
    fun getLandscapeItemsPerRow(): Int {
        return App.getInstance().preferences.getString(LANDSCAPE_ITEMS_PER_ROW, "4")!!.toInt()
    }

    @JvmStatic
    fun getEnableDrawerOnPortrait(): Boolean {
        return App.getInstance().preferences.getBoolean(ENABLE_DRAWER_ON_PORTRAIT, false)
    }

    @JvmStatic
    fun getHideBottomNavbarOnPortrait(): Boolean {
        return App.getInstance().preferences.getBoolean(HIDE_BOTTOM_NAVBAR_ON_PORTRAIT, false)
    }

    @JvmStatic
    fun getImageSize(): Int {
        return App.getInstance().preferences.getString(IMAGE_SIZE, "-1")!!.toInt()
    }

    @JvmStatic
    fun getStreamingCacheSize(): Long {
        return App.getInstance().preferences.getString(STREAMING_CACHE_SIZE, "256")!!.toLong()
    }

    @JvmStatic
    fun getMaxBitrateWifi(): String {
        return App.getInstance().preferences.getString(MAX_BITRATE_WIFI, "0")!!
    }

    @JvmStatic
    fun getMaxBitrateMobile(): String {
        return App.getInstance().preferences.getString(MAX_BITRATE_MOBILE, "0")!!
    }

    @JvmStatic
    fun getAudioTranscodeFormatWifi(): String {
        return App.getInstance().preferences.getString(AUDIO_TRANSCODE_FORMAT_WIFI, "raw")!!
    }

    @JvmStatic
    fun getAudioTranscodeFormatMobile(): String {
        return App.getInstance().preferences.getString(AUDIO_TRANSCODE_FORMAT_MOBILE, "raw")!!
    }

    @JvmStatic
    fun isWifiOnly(): Boolean {
        return App.getInstance().preferences.getBoolean(WIFI_ONLY, false)
    }

    @JvmStatic
    fun isDownloadWifiOnly(): Boolean {
        return App.getInstance().preferences.getBoolean(DOWNLOAD_WIFI_ONLY, false)
    }

    @JvmStatic
    fun setDownloadWifiOnly(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(DOWNLOAD_WIFI_ONLY, enabled).apply()
    }

    @JvmStatic
    fun getRepairedDownloadDatabaseVersion(): Int {
        return App.getInstance().preferences.getInt(DOWNLOAD_DATABASE_REPAIRED, 0)
    }

    @JvmStatic
    fun setDownloadDatabaseRepaired(version: Int) {
        App.getInstance().preferences.edit().putInt(DOWNLOAD_DATABASE_REPAIRED, version).apply()
    }

    @JvmStatic
    fun getDownloadRepairAttempts(): Int {
        return App.getInstance().preferences.getInt(DOWNLOAD_REPAIR_ATTEMPTS, 0)
    }

    @JvmStatic
    fun setDownloadRepairAttempts(attempts: Int) {
        App.getInstance().preferences.edit().putInt(DOWNLOAD_REPAIR_ATTEMPTS, attempts).apply()
    }

    @JvmStatic
    fun getBackfilledAlbumArtistVersion(): Int {
        return App.getInstance().preferences.getInt(ALBUM_ARTIST_BACKFILLED, 0)
    }

    @JvmStatic
    fun setAlbumArtistBackfilled(version: Int) {
        App.getInstance().preferences.edit { putInt(ALBUM_ARTIST_BACKFILLED, version) }
    }

    @JvmStatic
    fun getAlbumArtistAttempts(): Int {
        return App.getInstance().preferences.getInt(ALBUM_ARTIST_ATTEMPTS, 0)
    }

    @JvmStatic
    fun setAlbumArtistAttempts(attempts: Int) {
        App.getInstance().preferences.edit { putInt(ALBUM_ARTIST_ATTEMPTS, attempts) }
    }

    @JvmStatic
    fun getAlbumArtistAttemptsVersion(): Int {
        return App.getInstance().preferences.getInt(ALBUM_ARTIST_ATTEMPTS_VERSION, 0)
    }

    @JvmStatic
    fun setAlbumArtistAttemptsVersion(version: Int) {
        App.getInstance().preferences.edit { putInt(ALBUM_ARTIST_ATTEMPTS_VERSION, version) }
    }

    @JvmStatic
    fun isDataSavingMode(): Boolean {
        return App.getInstance().preferences.getBoolean(DATA_SAVING_MODE, false)
    }

    @JvmStatic
    fun setDataSavingMode(isDataSavingModeEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(DATA_SAVING_MODE, isDataSavingModeEnabled)
                .apply()
    }

    @JvmStatic
    fun isExperimentalCoverArtCacheEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(EXPERIMENTAL_COVER_ART_CACHE, false)
    }

    @JvmStatic
    fun setExperimentalCoverArtCacheEnabled(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(EXPERIMENTAL_COVER_ART_CACHE, enabled).apply()
    }

    @JvmStatic
    fun isStarredArtistsSyncEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SYNC_STARRED_ARTISTS_FOR_OFFLINE_USE, false)
    }

    @JvmStatic
    fun setStarredArtistsSyncEnabled(isStarredSyncEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(
                SYNC_STARRED_ARTISTS_FOR_OFFLINE_USE, isStarredSyncEnabled
        ).apply()
    }

    @JvmStatic
    fun isStarredAlbumsSyncEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SYNC_STARRED_ALBUMS_FOR_OFFLINE_USE, false)
    }

    @JvmStatic
    fun setStarredAlbumsSyncEnabled(isStarredSyncEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(
                SYNC_STARRED_ALBUMS_FOR_OFFLINE_USE, isStarredSyncEnabled
        ).apply()
    }

    @JvmStatic
    fun isStarredSyncEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SYNC_STARRED_TRACKS_FOR_OFFLINE_USE, false)
    }

    @JvmStatic
    fun setStarredSyncEnabled(isStarredSyncEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(
                SYNC_STARRED_TRACKS_FOR_OFFLINE_USE, isStarredSyncEnabled
        ).apply()
    }

    @JvmStatic
    fun isAutoDownloadPlayedTracks(): Boolean {
        return App.getInstance().preferences.getBoolean(AUTO_DOWNLOAD_PLAYED_TRACKS, false)
    }

    @JvmStatic
    fun showShuffleInsteadOfHeart(): Boolean {
        return App.getInstance().preferences.getBoolean(MINI_SHUFFLE_BUTTON_VISIBILITY, false)
    }

    @JvmStatic
    fun setShuffleInsteadOfHeart(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(MINI_SHUFFLE_BUTTON_VISIBILITY, enabled).apply()
    }

    @JvmStatic
    fun getCustomCommandFirstButton(): String? {
        return App.getInstance().preferences.getString(CUSTOM_COMMAND_FIRST_BUTTON, "[heartID]")
    }

    @JvmStatic
    fun getCustomCommandSecondButton(): String? {
        return App.getInstance().preferences.getString(CUSTOM_COMMAND_SECOND_BUTTON, "[repeatID]")
    }

    @JvmStatic
    fun showServerUnreachableDialog(): Boolean {
        return App.getInstance().preferences.getLong(
                SERVER_UNREACHABLE, 0
        ) + 86400000 < System.currentTimeMillis()
    }

    @JvmStatic
    fun setServerUnreachableDatetime() {
        App.getInstance().preferences.edit().putLong(SERVER_UNREACHABLE, System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun isSyncronizationEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(QUEUE_SYNCING, false)
    }

    @JvmStatic
    fun isCornerRoundingEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(ROUNDED_CORNER, false)
    }

    @JvmStatic
    fun getRoundedCornerSize(): Int {
        return App.getInstance().preferences.getString(ROUNDED_CORNER_SIZE, "12")!!.toInt()
    }

    @JvmStatic
    fun isPodcastSectionVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(PODCAST_SECTION_VISIBILITY, true)
    }

    @JvmStatic
    fun setPodcastSectionHidden() {
        App.getInstance().preferences.edit().putBoolean(PODCAST_SECTION_VISIBILITY, false).apply()
    }

    @JvmStatic
    fun isRadioSectionVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(RADIO_SECTION_VISIBILITY, true)
    }

    @JvmStatic
    fun setRadioSectionHidden() {
        App.getInstance().preferences.edit().putBoolean(RADIO_SECTION_VISIBILITY, false).apply()
    }

    @JvmStatic
    fun isMusicDirectorySectionVisible(): Boolean {
        return App.getInstance().preferences.getBoolean(MUSIC_DIRECTORY_SECTION_VISIBILITY, true)
    }

    @JvmStatic
    fun getReplayGainMode(): String? {
        return App.getInstance().preferences.getString(REPLAY_GAIN_MODE, "disabled")
    }

    @JvmStatic
    fun isReplayGainPreventClipping(): Boolean {
        return App.getInstance().preferences.getBoolean(REPLAY_GAIN_PREVENT_CLIPPING, true)
    }

    @JvmStatic
    fun getLoudnessPreamp(): Float {
        return App.getInstance().preferences.getInt(LOUDNESS_PREAMP, 0).toFloat()
    }

    @JvmStatic
    fun setLoudnessPreamp(value: Float) {
        App.getInstance().preferences.edit().putInt(LOUDNESS_PREAMP, value.toInt()).apply()
    }

    @JvmStatic
    fun isServerPrioritized(): Boolean {
        return App.getInstance().preferences.getBoolean(AUDIO_TRANSCODE_PRIORITY, false)
    }

    @JvmStatic
    fun getStreamingCacheStoragePreference(): Int {
        return App.getInstance().preferences.getString(STREAMING_CACHE_STORAGE, "0")!!.toInt()
    }

    @JvmStatic
    fun setStreamingCacheStoragePreference(streamingCachePreference: Int) {
        return App.getInstance().preferences.edit().putString(
                STREAMING_CACHE_STORAGE,
                streamingCachePreference.toString()
        ).apply()
    }

    @JvmStatic
    fun getDownloadStoragePreference(): Int {
        return App.getInstance().preferences.getString(DOWNLOAD_STORAGE, "0")!!.toInt()
    }

    @JvmStatic
    fun setDownloadStoragePreference(storagePreference: Int) {
        return App.getInstance().preferences.edit().putString(
                DOWNLOAD_STORAGE,
                storagePreference.toString()
        ).apply()
    }

    @JvmStatic
    fun getDownloadDirectoryUri(): String? {
        return App.getInstance().preferences.getString(DOWNLOAD_DIRECTORY_URI, null)
    }

    @JvmStatic
    fun setDownloadDirectoryUri(uri: String?) {
        val current = App.getInstance().preferences.getString(DOWNLOAD_DIRECTORY_URI, null)
        if (current != uri) {
            ExternalDownloadMetadataStore.clear()
        }
        App.getInstance().preferences.edit().putString(DOWNLOAD_DIRECTORY_URI, uri).apply()
    }

    @JvmStatic
    fun getDefaultDownloadViewType(): String {
        return App.getInstance().preferences.getString(
                DEFAULT_DOWNLOAD_VIEW_TYPE,
                Constants.DOWNLOAD_TYPE_TRACK
        )!!
    }

    @JvmStatic
    fun setDefaultDownloadViewType(viewType: String) {
        return App.getInstance().preferences.edit().putString(
                DEFAULT_DOWNLOAD_VIEW_TYPE,
                viewType
        ).apply()
    }

    @JvmStatic
    fun preferTranscodedDownload(): Boolean {
        return App.getInstance().preferences.getBoolean(AUDIO_TRANSCODE_DOWNLOAD, false)
    }

    @JvmStatic
    fun isServerPrioritizedInTranscodedDownload(): Boolean {
        return App.getInstance().preferences.getBoolean(AUDIO_TRANSCODE_DOWNLOAD_PRIORITY, false)
    }

    @JvmStatic
    fun getBitrateTranscodedDownload(): String {
        return App.getInstance().preferences.getString(MAX_BITRATE_DOWNLOAD, "0")!!
    }

    @JvmStatic
    fun getAudioTranscodeFormatTranscodedDownload(): String {
        return App.getInstance().preferences.getString(AUDIO_TRANSCODE_FORMAT_DOWNLOAD, "raw")!!
    }

    @JvmStatic
    fun isSharingEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SHARE, false)
    }

    @JvmStatic
    fun isScrobblingEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SCROBBLING, true)
    }

    @JvmStatic
    fun getSongPreloadBuffer(): Int {
        return App.getInstance().preferences.getString(SONG_PRELOAD_BUFFER, "60")!!.toInt()
    }

    @JvmStatic
    fun getPrecacheTracksCount(): Int {
        return App.getInstance().preferences.getString(PRECACHE_TRACKS_COUNT, "0")!!.toInt()
    }

    @JvmStatic
    fun isPrecacheWifiOnly(): Boolean {
        return App.getInstance().preferences.getBoolean(PRECACHE_WIFI_ONLY, true)
    }

    @JvmStatic
    fun getMinStarRatingAccepted(): Int {
        return App.getInstance().preferences.getInt(MIN_STAR_RATING, 0)
    }

    @JvmStatic
    fun isDisplayAlwaysOn(): Boolean {
        return App.getInstance().preferences.getBoolean(ALWAYS_ON_DISPLAY, false)
    }

    @JvmStatic
    fun showAudioQuality(): Boolean {
        return App.getInstance().preferences.getBoolean(AUDIO_QUALITY_PER_ITEM, false)
    }

    @JvmStatic
    fun getHomeSectorList(): String? {
        return App.getInstance().preferences.getString(HOME_SECTOR_LIST, null)
    }

    @JvmStatic
    fun setHomeSectorList(extension: List<HomeSector>?) {
        App.getInstance().preferences.edit().putString(HOME_SECTOR_LIST, Gson().toJson(extension)).apply()
    }

    @JvmStatic
    fun showItemStarRating(): Boolean {
        return App.getInstance().preferences.getBoolean(SONG_RATING_PER_ITEM, false)
    }

    @JvmStatic
    fun showItemRating(): Boolean {
        return App.getInstance().preferences.getBoolean(RATING_PER_ITEM, false)
    }

    
    @JvmStatic
    fun isGithubUpdateEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(GITHUB_UPDATE_CHECK, true)
    }

    @JvmStatic
    fun showTempusUpdateDialog(): Boolean {
        return App.getInstance().preferences.getLong(
                NEXT_UPDATE_CHECK, 0
        ) + 86400000 < System.currentTimeMillis()
    }

    @JvmStatic
    fun setTempusUpdateReminder() {
        App.getInstance().preferences.edit().putLong(NEXT_UPDATE_CHECK, System.currentTimeMillis()).apply()
    }

    // Off until the user turns them on, so an update starts nothing on the local network by itself.
    @JvmStatic
    fun isUpnpEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(UPNP_ENABLED, false)
    }

    @JvmStatic
    fun isUpnpOutputSwitcherEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(UPNP_OUTPUT_SWITCHER_ENABLED, false)
    }

    @JvmStatic
    fun isLanRemoteEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(LAN_REMOTE_ENABLED, false)
    }

    @JvmStatic
    fun isContinuousPlayEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(CONTINUOUS_PLAY, true)
    }

    @JvmStatic
    fun getNumberOfTracksKeepInQueue(): Int {
        return App.getInstance().preferences.getInt(NUMBER_TRACKS_KEEP_IN_QUEUE, 30) - 1
    }

    @JvmStatic
    fun isFallbackToRandomTracksEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(FALLBACK_TO_RANDOM_TRACKS, false)
    }

    @JvmStatic
    fun setFallbackToRandomTracksEnabled(enabled: Boolean) {
        App.getInstance().preferences.edit()
            .putBoolean(FALLBACK_TO_RANDOM_TRACKS, enabled)
            .apply()
    }

    @JvmStatic
    fun setLastInstantMix() {
        App.getInstance().preferences.edit().putLong(LAST_INSTANT_MIX, System.currentTimeMillis()).apply()
    }

    @JvmStatic
    fun isInstantMixUsable(): Boolean {
        return App.getInstance().preferences.getLong(
                LAST_INSTANT_MIX, 0
        ) + 10000 < System.currentTimeMillis()
    }

    @JvmStatic
    fun setAllowPlaylistDuplicates(allowDuplicates: Boolean) {
        return App.getInstance().preferences.edit().putString(
            ALLOW_PLAYLIST_DUPLICATES,
            allowDuplicates.toString()
        ).apply()
    }

    @JvmStatic
    fun allowPlaylistDuplicates(): Boolean {
        return App.getInstance().preferences.getBoolean(ALLOW_PLAYLIST_DUPLICATES, false)
    }

    @JvmStatic
    fun getHomeSortPlaylists(): String {
        return App.getInstance().preferences.getString(HOME_SORT_PLAYLISTS, DEFAULT_HOME_SORT_PLAYLISTS_SORT_ORDER)
            ?: DEFAULT_HOME_SORT_PLAYLISTS_SORT_ORDER
    }

    @JvmStatic
    fun setHomeSortPlaylists(sortOrder: String) {
        App.getInstance().preferences.edit().putString(HOME_SORT_PLAYLISTS, sortOrder).apply()
    }

    @JvmStatic
    fun setEqualizerEnabled(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(EQUALIZER_ENABLED, enabled).apply()
    }

    @JvmStatic
    fun isEqualizerEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(EQUALIZER_ENABLED, false)
    }

    @JvmStatic
    fun getSelectedEqualizer(): Int {
        return App.getInstance().preferences.getString(SELECTED_EQUALIZER, "0")?.toIntOrNull() ?: 0
    }

    @JvmStatic
    fun setSelectedEqualizer(selectedEqualizer: String) {
        App.getInstance().preferences.edit().putString(SELECTED_EQUALIZER, selectedEqualizer)
            .apply()
    }

    @JvmStatic
    fun getParametricEqProfile(): String? {
        return App.getInstance().preferences.getString(PARAMETRIC_EQ_PROFILE, null)
    }

    @JvmStatic
    fun getParametricEqName(): String? {
        return App.getInstance().preferences.getString(PARAMETRIC_EQ_NAME, null)
    }

    @JvmStatic
    fun setParametricEqProfile(profile: String, name: String) {
        App.getInstance().preferences.edit()
            .putString(PARAMETRIC_EQ_PROFILE, profile)
            .putString(PARAMETRIC_EQ_NAME, name)
            .apply()
    }

    @JvmStatic
    fun setEqualizerBandLevels(bandLevels: ShortArray) {
        val asString = bandLevels.joinToString(",")
        App.getInstance().preferences.edit().putString(EQUALIZER_BAND_LEVELS, asString).apply()
    }

    @JvmStatic
    fun getEqualizerBandLevels(bandCount: Short): ShortArray {
        val str = App.getInstance().preferences.getString(EQUALIZER_BAND_LEVELS, null)
        if (str.isNullOrBlank()) {
            return ShortArray(bandCount.toInt())
        }
        val parts = str.split(",")
        if (parts.size < bandCount) return ShortArray(bandCount.toInt())
        return ShortArray(bandCount.toInt()) { i -> parts[i].toShortOrNull() ?: 0 }
    }

    @JvmStatic
    fun showAlbumDetail(): Boolean {
        return App.getInstance().preferences.getBoolean(ALBUM_DETAIL, false)
    }
    
    @JvmStatic
    fun getAlbumSortOrder(): String {
        return App.getInstance().preferences.getString(ALBUM_SORT_ORDER, DEFAULT_ALBUM_SORT_ORDER) ?: DEFAULT_ALBUM_SORT_ORDER
    }

    @JvmStatic
    fun setAlbumSortOrder(sortOrder: String) {
        App.getInstance().preferences.edit().putString(ALBUM_SORT_ORDER, sortOrder).apply()
    }

    @JvmStatic
    fun getArtistSortOrder(): String {
        val sort_by_album_count = App.getInstance().preferences.getBoolean(ARTIST_SORT_BY_ALBUM_COUNT, false)
        Log.d("Preferences", "getSortOrder")
        if (sort_by_album_count)
            return Constants.ARTIST_ORDER_BY_ALBUM_COUNT
        else
            return Constants.ARTIST_ORDER_BY_NAME
    }

    @JvmStatic
    fun isSearchSortingChronologicallyEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SORT_SEARCH_CHRONOLOGICALLY, false)
    }

    @JvmStatic
    fun getArtistDisplayBiography(): Boolean {
        return App.getInstance().preferences.getBoolean(ARTIST_DISPLAY_BIOGRAPHY, true)
    }

    @JvmStatic
    fun setArtistDisplayBiography(displayBiographyEnabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(ARTIST_DISPLAY_BIOGRAPHY, displayBiographyEnabled).apply()
    }

    @JvmStatic
    fun getTileSize(): Int {
        val parsed = App.getInstance().preferences.getString(TILE_SIZE, "2")?.toIntOrNull()
        return parsed?.takeIf { it in 2..6 } ?: 2
    }

    @JvmStatic
    fun isAndroidAutoAlbumViewEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_ALBUM_VIEW, true)
    }

    @JvmStatic
    fun isAndroidAutoHomeViewEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_HOME_VIEW, false)
    }

    @JvmStatic
    fun isAndroidAutoPlaylistViewEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_PLAYLIST_VIEW, false)
    }

    @JvmStatic
    fun isAndroidAutoPodcastViewEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_PODCAST_VIEW, false)
    }

    @JvmStatic
    fun isAndroidAutoRadioViewEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_RADIO_VIEW, false)
    }

    @JvmStatic
    fun getAndroidAutoFirstTab(): Int {
        return App.getInstance().preferences.getString(AA_FIRST_TAB, "0")!!.toInt()
    }

    @JvmStatic
    fun getAndroidAutoSecondTab(): Int {
        return App.getInstance().preferences.getString(AA_SECOND_TAB, "1")!!.toInt()
    }

    @JvmStatic
    fun getAndroidAutoThirdTab(): Int {
        return App.getInstance().preferences.getString(AA_THIRD_TAB, "2")!!.toInt()
    }
	
    @JvmStatic
    fun getAndroidAutoFourthTab(): Int {
        return App.getInstance().preferences.getString(AA_FOURTH_TAB, "3")!!.toInt()
    }

    @JvmStatic
    fun resetAndroidAutoFirstTab() {
        App.getInstance().preferences.edit().putString(AA_FIRST_TAB,"-1").apply()
    }

    @JvmStatic
    fun resetAndroidAutoSecondTab() {
        App.getInstance().preferences.edit().putString(AA_SECOND_TAB,"-1").apply()
    }

    @JvmStatic
    fun resetAndroidAutoThirdTab() {
        App.getInstance().preferences.edit().putString(AA_THIRD_TAB,"-1").apply()
    }

    @JvmStatic
    fun resetAndroidAutoFourthTab() {
        App.getInstance().preferences.edit().putString(AA_FOURTH_TAB,"-1").apply()
    }

    @JvmStatic
    fun isAndroidAutoShuffleGenreSongsEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_SHUFFLE_GENRE_SONGS, false)
    }

    @JvmStatic
    fun isAndroidAutoShuffleStarredTracksEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_SHUFFLE_STARRED_TRACKS, false)
    }

    @JvmStatic
    fun isAndroidAutoShufflePlaylistsEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_SHUFFLE_PLAYLISTS, false)
    }

    @JvmStatic
    fun isAndroidAutoShuffleDownloadedTracksEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(AA_SHUFFLE_DOWNLOADED_TRACKS, false)
    }

    @JvmStatic
    fun setAndroidAutoShuffleGenreSongsEnabled(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(AA_SHUFFLE_GENRE_SONGS, enabled).apply()
    }

    @JvmStatic
    fun getAndroidAutoStarredForMadeForYou(): Int {
        return App.getInstance().preferences.getString(AA_STARRED_FOR_MADE_FOR_YOU, "0")!!.toInt()
    }

    @JvmStatic
    fun getTheme(): String {
        return App.getInstance().preferences.getString(THEME, "default") ?: "default"
    }

    @JvmStatic
    fun setTheme(theme: String) {
        App.getInstance().preferences.edit().putString(THEME, theme).apply()
    }

    @JvmStatic
    fun isDynamicColorAccent(): Boolean {
        return App.getInstance().preferences.getBoolean(DYNAMIC_COLOR_ACCENT, true)
    }

    @JvmStatic
    fun setDynamicColorAccent(enabled: Boolean) {
        return App.getInstance().preferences.edit().putBoolean(DYNAMIC_COLOR_ACCENT, enabled).apply()
    }

    @JvmStatic
    fun isDarkThemeBlack(): Boolean {
        return App.getInstance().preferences.getBoolean(DARK_THEME_BLACK, false)
    }

    @JvmStatic
    fun setDarkThemeBlack(enabled: Boolean) {
        App.getInstance().preferences.edit().putBoolean(DARK_THEME_BLACK, enabled).apply()
    }

    @JvmStatic
    fun getColorAccent(): String {
        return App.getInstance().preferences.getString(COLOR_ACCENT, "DYNAMIC") ?: "DYNAMIC"
    }

    @JvmStatic
    fun setColorAccent(colorAccent: String) {
        App.getInstance().preferences.edit().putString(COLOR_ACCENT, colorAccent).apply()
    }

    /** A playlist or album offered as a launcher shortcut. */
    @Keep
    data class ShortcutItem(
        val type: String,
        val id: String,
        val name: String?,
        val coverArtId: String?
    )

    @JvmStatic
    fun isShortcutsRecentPlaylistsEnabled(): Boolean {
        return App.getInstance().preferences.getBoolean(SHORTCUTS_RECENT_PLAYLISTS, true)
    }

    @JvmStatic
    fun getShortcutsPlayMode(): String {
        return App.getInstance().preferences.getString(SHORTCUTS_PLAY_MODE, SHORTCUTS_PLAY_MODE_OPEN)
            ?: SHORTCUTS_PLAY_MODE_OPEN
    }

    @JvmStatic
    fun getPinnedShortcuts(): MutableList<ShortcutItem> = readShortcutItems(SHORTCUTS_PINNED)

    @JvmStatic
    fun setPinnedShortcuts(items: List<ShortcutItem>) = writeShortcutItems(SHORTCUTS_PINNED, items)

    @JvmStatic
    fun getRecentShortcuts(): MutableList<ShortcutItem> = readShortcutItems(SHORTCUTS_RECENT)

    @JvmStatic
    fun setRecentShortcuts(items: List<ShortcutItem>) = writeShortcutItems(SHORTCUTS_RECENT, items)

    private fun readShortcutItems(key: String): MutableList<ShortcutItem> {
        val raw = App.getInstance().preferences.getString(key, null)
        return try {
            if (raw.isNullOrBlank()) mutableListOf()
            else Gson().fromJson(raw, object : TypeToken<MutableList<ShortcutItem>>() {}.type)
                ?: mutableListOf()
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun writeShortcutItems(key: String, items: List<ShortcutItem>) {
        App.getInstance().preferences.edit().putString(key, Gson().toJson(items)).apply()
    }
}

/**
 * Keep only the [max] most recently touched resume points, in place. Pure, so it is unit-tested
 * without SharedPreferences. Shared by every writer through [Preferences.writeResumePoints].
 */
internal fun capResumePoints(
    points: MutableMap<String, Preferences.ResumePoint>,
    max: Int
): MutableMap<String, Preferences.ResumePoint> {
    if (points.size <= max) return points
    val keep = points.entries.sortedByDescending { it.value.timestamp }.take(max)
    points.clear()
    for (entry in keep) points[entry.key] = entry.value
    return points
}
