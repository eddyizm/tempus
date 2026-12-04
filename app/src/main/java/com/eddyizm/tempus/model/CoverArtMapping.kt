package com.eddyizm.tempus.model

import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Keep
@Entity(
    tableName = "cover_art_mapping",
    primaryKeys = ["server_id", "entity_type", "entity_id"],
    indices = [
        Index("art_hash"),
        Index("server_id", "album_id"),
    ],
)
data class CoverArtMapping(
    @ColumnInfo(name = "server_id")
    val serverId: String,

    @ColumnInfo(name = "entity_type")
    val entityType: String,

    @ColumnInfo(name = "entity_id")
    val entityId: String,

    @ColumnInfo(name = "album_id")
    val albumId: String? = null,

    @ColumnInfo(name = "cover_art_id")
    val coverArtId: String? = null,

    @ColumnInfo(name = "art_hash")
    val artHash: String,

    @ColumnInfo(name = "source")
    val source: String,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val TYPE_TRACK = "track"
        const val TYPE_ALBUM = "album"
        const val TYPE_COVER_ID = "cover_id"
        const val TYPE_DOWNLOAD = "download"

        const val SOURCE_NETWORK = "network"
        const val SOURCE_EMBEDDED = "embedded"
        const val SOURCE_GLIDE_CACHE = "glide_cache"
    }
}
