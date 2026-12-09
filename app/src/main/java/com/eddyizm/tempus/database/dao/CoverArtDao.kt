package com.eddyizm.tempus.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.eddyizm.tempus.model.CoverArtBlob
import com.eddyizm.tempus.model.CoverArtMapping

@Dao
interface CoverArtDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertBlob(blob: CoverArtBlob)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insertMapping(mapping: CoverArtMapping)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertMappingIfAbsent(mapping: CoverArtMapping)

    @Query("SELECT * FROM cover_art_blob WHERE hash = :hash LIMIT 1")
    fun getBlob(hash: String): CoverArtBlob?

    /** Resolves track → cover_id → album in priority order. Returns the first match. */
    @Query("""
        SELECT m.art_hash FROM cover_art_mapping m
        WHERE m.server_id = :serverId
          AND (
            (m.entity_type = 'track'    AND m.entity_id = :trackId)
            OR (m.entity_type = 'cover_id' AND m.entity_id = :coverArtId AND :coverArtId IS NOT NULL)
            OR (m.entity_type = 'album'    AND m.entity_id = :albumId   AND :albumId   IS NOT NULL)
          )
        ORDER BY
          CASE m.entity_type
            WHEN 'track'    THEN 1
            WHEN 'cover_id' THEN 2
            WHEN 'album'    THEN 3
          END
        LIMIT 1
    """)
    fun resolveHash(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): String?

    @Query("""
        SELECT DISTINCT m.art_hash FROM cover_art_mapping m
        WHERE m.server_id = :serverId
          AND (
            (m.entity_type = 'track' AND m.entity_id = :trackId AND :trackId IS NOT NULL)
            OR (m.entity_type = 'download' AND m.entity_id = :trackId AND :trackId IS NOT NULL)
            OR (m.entity_type = 'cover_id' AND m.entity_id = :coverArtId AND :coverArtId IS NOT NULL)
            OR (m.entity_type = 'album' AND m.entity_id = :albumId AND :albumId IS NOT NULL)
          )
    """)
    fun resolveHashes(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): List<String>

    /** Resolves track → cover_id → album in priority order. Returns all matching mappings. */
    @Query("""
        SELECT * FROM cover_art_mapping m
        WHERE m.server_id = :serverId
          AND (
            (m.entity_type = 'track'       AND m.entity_id = :trackId    AND :trackId    IS NOT NULL)
            OR (m.entity_type = 'cover_id' AND m.entity_id = :coverArtId AND :coverArtId IS NOT NULL)
            OR (m.entity_type = 'album'    AND m.entity_id = :albumId    AND :albumId    IS NOT NULL)
          )
        ORDER BY
          CASE m.entity_type
            WHEN 'track'    THEN 1
            WHEN 'cover_id' THEN 2
            WHEN 'album'    THEN 3
          END
    """)
    fun resolveMappings(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): List<CoverArtMapping>

    /** Resolves track → cover_id → album in priority order. Returns the first matching mapping. */
    @Query("""
        SELECT * FROM cover_art_mapping m
        WHERE m.server_id = :serverId
          AND (
            (m.entity_type = 'track'       AND m.entity_id = :trackId    AND :trackId    IS NOT NULL)
            OR (m.entity_type = 'cover_id' AND m.entity_id = :coverArtId AND :coverArtId IS NOT NULL)
            OR (m.entity_type = 'album'    AND m.entity_id = :albumId    AND :albumId    IS NOT NULL)
          )
        ORDER BY
          CASE m.entity_type
            WHEN 'track'    THEN 1
            WHEN 'cover_id' THEN 2
            WHEN 'album'    THEN 3
          END
        LIMIT 1
    """)
    fun resolveMapping(serverId: String, trackId: String?, coverArtId: String?, albumId: String?): CoverArtMapping?

    @Query("UPDATE cover_art_blob SET requested_size = :requestedSize WHERE hash = :hash")
    fun updateRequestedSize(hash: String, requestedSize: Int)

    @Query("UPDATE cover_art_blob SET last_accessed_at = :ts WHERE hash = :hash")
    fun touchBlob(hash: String, ts: Long)

    @Query("UPDATE cover_art_blob SET is_pinned = :pinned WHERE hash = :hash")
    fun setPinned(hash: String, pinned: Boolean)

    @Query("SELECT art_hash FROM cover_art_mapping WHERE art_hash = :hash LIMIT 1")
    fun hasMapping(hash: String): String?

    @Query("SELECT * FROM cover_art_mapping WHERE server_id = :serverId AND entity_type = :type AND entity_id = :entityId LIMIT 1")
    fun getMapping(serverId: String, type: String, entityId: String): CoverArtMapping?

    @Query("SELECT art_hash FROM cover_art_mapping WHERE art_hash = :hash AND entity_type = 'download' LIMIT 1")
    fun hasDownloadMapping(hash: String): String?

    @Query("DELETE FROM cover_art_mapping WHERE entity_type = 'download'")
    fun deleteDownloadMappings()

    @Query("DELETE FROM cover_art_mapping WHERE server_id = :serverId AND entity_type = :type AND entity_id = :entityId")
    fun deleteMapping(serverId: String, type: String, entityId: String)

    @Query("DELETE FROM cover_art_blob WHERE hash = :hash")
    fun deleteBlob(hash: String)

    @Query("SELECT hash FROM cover_art_blob WHERE is_pinned = 0 ORDER BY last_accessed_at ASC")
    fun getUnpinnedHashesByLru(): List<String>

    @Query("SELECT SUM(byte_size) FROM cover_art_blob WHERE is_pinned = 0")
    fun unpinnedTotalBytes(): Long?

    @Query("SELECT SUM(byte_size) FROM cover_art_blob WHERE is_pinned = 1")
    fun pinnedTotalBytes(): Long?

    @Query("SELECT hash FROM cover_art_blob WHERE is_pinned = 0")
    fun getAllUnpinnedHashes(): List<String>

    @Query("SELECT hash FROM cover_art_blob WHERE is_pinned = 1")
    fun getAllPinnedHashes(): List<String>

    @Query("SELECT hash FROM cover_art_blob")
    fun getAllBlobHashes(): List<String>

    @Query("DELETE FROM cover_art_mapping WHERE art_hash = :hash")
    fun deleteMappingsByHash(hash: String)
}
