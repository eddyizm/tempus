package com.eddyizm.tempus.glide

import com.eddyizm.tempus.util.Preferences

data class CoverArtRequest @JvmOverloads constructor(
    val serverId: String?,
    val trackId: String? = null,
    val albumId: String? = null,
    val coverArtId: String? = null,
    val size: Int = -1,
    val pinOnCache: Boolean = false,
    val url: String? = null,
) {
    fun hasAnyId(): Boolean = trackId != null || albumId != null || coverArtId != null

    companion object {
        @JvmStatic
        @JvmOverloads
        fun fromCoverId(
            coverArtId: String?,
            size: Int = Preferences.getImageSize(),
        ): CoverArtRequest = CoverArtRequest(
            serverId = Preferences.getServerId(),
            coverArtId = coverArtId,
            size = size,
            url = coverArtId?.let { CustomGlideRequest.tryCreateUrl(it, size) },
        )

        @JvmStatic
        @JvmOverloads
        fun fromTrack(
            trackId: String?,
            albumId: String?,
            coverArtId: String?,
            size: Int = Preferences.getImageSize(),
        ): CoverArtRequest = CoverArtRequest(
            serverId = Preferences.getServerId(),
            trackId = trackId,
            albumId = albumId,
            coverArtId = coverArtId,
            size = size,
            url = coverArtId?.let { CustomGlideRequest.tryCreateUrl(it, size) },
        )
    }
}
