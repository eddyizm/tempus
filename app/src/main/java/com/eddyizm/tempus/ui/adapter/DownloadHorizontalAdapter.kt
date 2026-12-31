package com.eddyizm.tempus.ui.adapter

import android.app.Activity
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.util.UnstableApi
import androidx.recyclerview.widget.RecyclerView
import com.eddyizm.tempus.R
import com.eddyizm.tempus.database.AppDatabase
import com.eddyizm.tempus.databinding.ItemHorizontalDownloadBinding
import com.eddyizm.tempus.glide.CustomGlideRequest
import com.eddyizm.tempus.helper.recyclerview.FastScrollbar
import com.eddyizm.tempus.interfaces.ClickCallback
import com.eddyizm.tempus.model.Download
import com.eddyizm.tempus.subsonic.models.Child
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.MusicUtil
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@UnstableApi
class DownloadHorizontalAdapter(
    private val click: ClickCallback,
    private val onDataChanged: (() -> Unit)? = null,
) : RecyclerView.Adapter<DownloadHorizontalAdapter.ViewHolder>(),
    StandardViewTypeAdapter,
    FastScrollbar.BubbleTextGetter {

    private var view: String = Constants.DOWNLOAD_TYPE_TRACK
    private var filterKey: String = Constants.DOWNLOAD_TYPE_TRACK
    private var filterValue: String? = null

    private var songs: List<Child> = emptyList()
    private var shuffling: List<Child> = emptyList()
    private var grouped: List<Child> = emptyList()

    private val playlistCoverCache = ConcurrentHashMap<String, String>()
    private val coverLookupExecutor = Executors.newSingleThreadExecutor()

    override fun getItemViewType(position: Int): Int = 0

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemHorizontalDownloadBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        when (view) {
            Constants.DOWNLOAD_TYPE_TRACK -> initTrackLayout(holder, position)
            Constants.DOWNLOAD_TYPE_ALBUM -> initAlbumLayout(holder, position)
            Constants.DOWNLOAD_TYPE_ARTIST -> initArtistLayout(holder, position)
            Constants.DOWNLOAD_TYPE_GENRE -> initGenreLayout(holder, position)
            Constants.DOWNLOAD_TYPE_YEAR -> initYearLayout(holder, position)
            Constants.DOWNLOAD_TYPE_PLAYLIST -> initPlaylistLayout(holder, position)
        }
    }

    override fun getItemCount(): Int = grouped.size

    fun setItems(view: String, filterKey: String, filterValue: String?, songs: List<Child>) {
        this.view = if (filterValue != null) view else filterKey
        this.filterKey = filterKey
        this.filterValue = filterValue
        this.songs = songs

        val result = groupSong(songs).toMutableList()
        if (this.view != Constants.DOWNLOAD_TYPE_TRACK) {
            sortByDisplayLabel(result)
        }
        this.grouped = result
        this.shuffling = filterByGroup(filterKey, filterValue, songs)

        if (onDataChanged != null) {
            onDataChanged.invoke()
        } else {
            notifyDataSetChanged()
        }
    }

    private fun sortByDisplayLabel(items: MutableList<Child>) {
        val collator = Collator.getInstance().apply {
            strength = Collator.PRIMARY
        }
        var comparator = compareBy<Child, String?>(nullsLast(collator)) { getDisplayLabel(it) }
        if (view == Constants.DOWNLOAD_TYPE_ALBUM) {
            comparator = comparator.thenBy(nullsLast(collator)) { it.album }
        }
        items.sortWith(comparator)
    }

    private fun getDisplayLabel(item: Child?): String? {
        if (item == null) return null

        val label = when (view) {
            Constants.DOWNLOAD_TYPE_TRACK -> {
                val trackAlbumArtist = albumArtistOrNull(item)
                (trackAlbumArtist ?: item.album)?.takeIf { it.isNotBlank() } ?: item.title
            }
            Constants.DOWNLOAD_TYPE_ALBUM -> albumArtistOrNull(item) ?: item.album
            Constants.DOWNLOAD_TYPE_ARTIST -> item.artist
            Constants.DOWNLOAD_TYPE_GENRE -> item.genre
            Constants.DOWNLOAD_TYPE_YEAR -> item.year?.toString()
            Constants.DOWNLOAD_TYPE_PLAYLIST -> (item as? Download)?.playlistName
            else -> null
        }

        return label?.trim()?.takeIf { it.isNotEmpty() }
    }

    override fun getTextToShowInBubble(position: Int): String? {
        if (position !in grouped.indices) return null

        val label = getDisplayLabel(grouped[position]) ?: return null
        val codePoint = label.codePointAt(0)
        if (!Character.isLetterOrDigit(codePoint)) return "#"
        return String(Character.toChars(codePoint)).uppercase(Locale.getDefault())
    }

    fun getItem(position: Int): Child = grouped[position]

    /** Returns a fresh copy so callers cannot mutate adapter-held state. */
    fun getShuffling(): MutableList<Child> = shuffling.toMutableList()

    override fun getItemId(position: Int): Long = position.toLong()

    private fun groupSong(songs: List<Child>): List<Child> {
        val distinct = when (view) {
            Constants.DOWNLOAD_TYPE_TRACK ->
                songs.distinctBy { it.id }
            Constants.DOWNLOAD_TYPE_ALBUM ->
                songs.filter { it.albumId != null }.distinctBy { it.albumId }
            Constants.DOWNLOAD_TYPE_ARTIST ->
                songs.filter { it.artistId != null }
                    .distinctBy { it.artistId }
                    .sortedWith(compareBy(nullsLast()) { it.artist })
            Constants.DOWNLOAD_TYPE_GENRE ->
                songs.filter { it.genre != null }.distinctBy { it.genre }
            Constants.DOWNLOAD_TYPE_YEAR ->
                songs.filter { it.year != null }.distinctBy { it.year }
            Constants.DOWNLOAD_TYPE_PLAYLIST ->
                songs.filterIsInstance<Download>()
                    .filter { it.playlistId != null }
                    .distinctBy { it.playlistId }
            else -> return emptyList()
        }
        return filterByGroup(filterKey, filterValue, distinct)
    }

    private fun filterByGroup(key: String, value: String?, source: List<Child>): List<Child> {
        if (value == null) return source
        return when (key) {
            Constants.DOWNLOAD_TYPE_TRACK -> source.filter { it.id == value }
            Constants.DOWNLOAD_TYPE_ALBUM -> source.filter { it.albumId == value }
            Constants.DOWNLOAD_TYPE_GENRE -> source.filter { it.genre == value }
            Constants.DOWNLOAD_TYPE_YEAR -> {
                val year = value.toIntOrNull() ?: return emptyList()
                source.filter { it.year == year }
            }
            Constants.DOWNLOAD_TYPE_ARTIST -> source.filter { it.artistId == value }
            Constants.DOWNLOAD_TYPE_PLAYLIST ->
                source.filter { it is Download && it.playlistId == value }
            else -> source
        }
    }

    private fun countSong(key: String, value: String?): String {
        if (value == null) return "0"
        return filterByGroup(key, value, songs).size.toString()
    }

    private fun initTrackLayout(holder: ViewHolder, position: Int) {
        val song = grouped[position]
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = song.title
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.song_subtitle_formatter,
            song.artist,
            MusicUtil.getReadableDurationString(song.duration, false),
            MusicUtil.getReadableAudioQualityString(song),
        )
        holder.item.downloadedItemPreTextView.text = song.album

        CustomGlideRequest.Builder
            .from(context, song.coverArtId, CustomGlideRequest.ResourceType.Song)
            .build()
            .into(holder.item.itemCoverImageView)

        holder.item.itemCoverImageView.visibility = View.VISIBLE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        bindSectionDivider(holder, position) { prev, curr -> !sameAlbum(prev, curr) }
    }

    private fun initAlbumLayout(holder: ViewHolder, position: Int) {
        val song = grouped[position]
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = song.album
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.download_item_single_subtitle_formatter,
            countSong(Constants.DOWNLOAD_TYPE_ALBUM, song.albumId),
        )
        holder.item.downloadedItemPreTextView.text = albumArtistOrArtist(song)

        CustomGlideRequest.Builder
            .from(context, song.coverArtId, CustomGlideRequest.ResourceType.Song)
            .build()
            .into(holder.item.itemCoverImageView)

        holder.item.itemCoverImageView.visibility = View.VISIBLE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        bindSectionDivider(holder, position) { prev, curr -> !sameAlbumGroup(prev, curr) }
    }

    private inline fun bindSectionDivider(
        holder: ViewHolder,
        position: Int,
        shouldBreak: (previous: Child, current: Child) -> Boolean,
    ) {
        val divider = holder.item.divider
        if (position == 0) {
            divider.visibility = View.VISIBLE
            divider.setPadding(0, 0, 0, 0)
        } else if (shouldBreak(grouped[position - 1], grouped[position])) {
            divider.visibility = View.VISIBLE
            val topPadding = holder.itemView.context.resources
                .getDimension(R.dimen.downloaded_item_padding).toInt()
            divider.setPadding(0, topPadding, 0, 0)
        } else {
            divider.visibility = View.GONE
            divider.setPadding(0, 0, 0, 0)
        }
    }

    private fun initArtistLayout(holder: ViewHolder, position: Int) {
        val song = grouped[position]
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = song.artist
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.download_item_single_subtitle_formatter,
            countSong(Constants.DOWNLOAD_TYPE_ARTIST, song.artistId),
        )

        CustomGlideRequest.Builder
            .from(context, song.coverArtId, CustomGlideRequest.ResourceType.Song)
            .build()
            .into(holder.item.itemCoverImageView)

        holder.item.itemCoverImageView.visibility = View.VISIBLE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        holder.item.divider.visibility = View.GONE
    }

    private fun initGenreLayout(holder: ViewHolder, position: Int) {
        val song = grouped[position]
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = song.genre
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.download_item_single_subtitle_formatter,
            countSong(Constants.DOWNLOAD_TYPE_GENRE, song.genre),
        )

        holder.item.itemCoverImageView.visibility = View.GONE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        holder.item.divider.visibility = View.GONE
    }

    private fun initYearLayout(holder: ViewHolder, position: Int) {
        val song = grouped[position]
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = song.year.toString()
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.download_item_single_subtitle_formatter,
            countSong(Constants.DOWNLOAD_TYPE_YEAR, song.year?.toString()),
        )

        holder.item.itemCoverImageView.visibility = View.GONE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        holder.item.divider.visibility = View.GONE
    }

    private fun initPlaylistLayout(holder: ViewHolder, position: Int) {
        val download = grouped[position] as? Download ?: return
        val context = holder.itemView.context

        holder.item.downloadedItemTitleTextView.text = download.playlistName
        holder.item.downloadedItemSubtitleTextView.text = context.getString(
            R.string.download_item_single_subtitle_formatter,
            countSong(Constants.DOWNLOAD_TYPE_PLAYLIST, download.playlistId),
        )

        val playlistId = download.playlistId
        var coverArtId = playlistId?.let { playlistCoverCache[it] }

        if (coverArtId == null) {
            if (playlistId != null) {
                coverLookupExecutor.execute {
                    val cachedCover = AppDatabase.getInstance()
                        .playlistDao()
                        .getPlaylistCoverArtId(playlistId)
                    if (cachedCover != null) {
                        playlistCoverCache[playlistId] = cachedCover
                        (context as? Activity)?.runOnUiThread {
                            val currentPos = holder.bindingAdapterPosition
                            if (currentPos != RecyclerView.NO_POSITION) {
                                notifyItemChanged(currentPos)
                            }
                        }
                    }
                }
            }
            coverArtId = download.coverArtId
        }

        CustomGlideRequest.Builder
            .from(context, coverArtId, CustomGlideRequest.ResourceType.Song)
            .build()
            .into(holder.item.itemCoverImageView)

        holder.item.itemCoverImageView.visibility = View.VISIBLE
        holder.item.downloadedItemMoreButton.visibility = View.VISIBLE
        holder.item.divider.visibility = View.GONE
    }

    fun getTracksForPosition(position: Int): List<Child> {
        if (position !in grouped.indices) return emptyList()
        val item = grouped[position]
        return when (view) {
            Constants.DOWNLOAD_TYPE_TRACK -> listOf(item)
            Constants.DOWNLOAD_TYPE_ALBUM -> filterByGroup(Constants.DOWNLOAD_TYPE_ALBUM, item.albumId, songs)
            Constants.DOWNLOAD_TYPE_ARTIST -> filterByGroup(Constants.DOWNLOAD_TYPE_ARTIST, item.artistId, songs)
            Constants.DOWNLOAD_TYPE_GENRE -> filterByGroup(Constants.DOWNLOAD_TYPE_GENRE, item.genre, songs)
            Constants.DOWNLOAD_TYPE_YEAR -> filterByGroup(Constants.DOWNLOAD_TYPE_YEAR, item.year?.toString(), songs)
            Constants.DOWNLOAD_TYPE_PLAYLIST ->
                (item as? Download)?.playlistId?.let {
                    filterByGroup(Constants.DOWNLOAD_TYPE_PLAYLIST, it, songs)
                } ?: emptyList()
            else -> emptyList()
        }
    }

    inner class ViewHolder(val item: ItemHorizontalDownloadBinding) :
        RecyclerView.ViewHolder(item.root) {

        init {
            item.downloadedItemTitleTextView.isSelected = true
            item.downloadedItemSubtitleTextView.isSelected = true

            itemView.setOnClickListener { onClick() }
            itemView.setOnLongClickListener { onLongClick() }
            item.downloadedItemMoreButton.setOnClickListener { onLongClick() }
        }

        fun onClick() {
            val position = bindingAdapterPosition
            if (position == RecyclerView.NO_POSITION) return
            val selected = grouped[position]
            val bundle = Bundle()

            when (view) {
                Constants.DOWNLOAD_TYPE_TRACK -> {
                    bundle.putParcelableArrayList(Constants.TRACKS_OBJECT, ArrayList(grouped))
                    bundle.putInt(Constants.ITEM_POSITION, position)
                    click.onMediaClick(bundle)
                }
                Constants.DOWNLOAD_TYPE_ALBUM -> {
                    bundle.putString(Constants.DOWNLOAD_TYPE_ALBUM, selected.albumId)
                    click.onAlbumClick(bundle)
                }
                Constants.DOWNLOAD_TYPE_ARTIST -> {
                    bundle.putString(Constants.DOWNLOAD_TYPE_ARTIST, selected.artistId)
                    click.onArtistClick(bundle)
                }
                Constants.DOWNLOAD_TYPE_GENRE -> {
                    bundle.putString(Constants.DOWNLOAD_TYPE_GENRE, selected.genre)
                    click.onGenreClick(bundle)
                }
                Constants.DOWNLOAD_TYPE_YEAR -> {
                    bundle.putString(Constants.DOWNLOAD_TYPE_YEAR, selected.year?.toString())
                    click.onYearClick(bundle)
                }
                Constants.DOWNLOAD_TYPE_PLAYLIST -> {
                    (selected as? Download)?.let {
                        bundle.putString(Constants.DOWNLOAD_TYPE_PLAYLIST, it.playlistId)
                        click.onPlaylistClick(bundle)
                    }
                }
            }
        }

        private fun onLongClick(): Boolean {
            val position = bindingAdapterPosition
            if (position == RecyclerView.NO_POSITION) return false

            val filteredSongs = getTracksForPosition(position)
            if (filteredSongs.isEmpty()) return false

            val bundle = Bundle().apply {
                putParcelableArrayList(Constants.DOWNLOAD_GROUP, ArrayList(filteredSongs))
                putString(
                    Constants.DOWNLOAD_GROUP_TITLE,
                    item.downloadedItemTitleTextView.text.toString(),
                )
                putString(
                    Constants.DOWNLOAD_GROUP_SUBTITLE,
                    item.downloadedItemSubtitleTextView.text.toString(),
                )
            }
            click.onDownloadGroupLongClick(bundle)
            return true
        }
    }

    companion object {
        private fun albumArtistOrNull(song: Child?): String? =
            song?.albumArtist?.trim()?.takeIf { it.isNotEmpty() }

        private fun albumArtistOrArtist(song: Child): String? =
            albumArtistOrNull(song) ?: song.artist

        // Album ids are missing on some servers, and two nulls are not the same album.
        // Follows the sort in DownloadDao, which leads on the album artist and falls back to the album.
        private fun sameAlbumGroup(one: Child, other: Child): Boolean {
            val oneArtist = albumArtistOrNull(one)
            val otherArtist = albumArtistOrNull(other)

            if (oneArtist != null || otherArtist != null) {
                return oneArtist == otherArtist
            }

            return sameAlbum(one, other)
        }

        private fun sameAlbum(one: Child, other: Child): Boolean {
            if (one.albumId != null && other.albumId != null) {
                return one.albumId == other.albumId
            }
            return one.album == other.album
        }
    }
}
