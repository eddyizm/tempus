package com.eddyizm.tempus.ui.fragment

import android.content.ComponentName
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.BundleCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import androidx.navigation.Navigation
import androidx.recyclerview.widget.LinearLayoutManager
import com.eddyizm.tempus.R
import com.eddyizm.tempus.databinding.FragmentDownloadBinding
import com.eddyizm.tempus.interfaces.ClickCallback
import com.eddyizm.tempus.model.DownloadStack
import com.eddyizm.tempus.navigation.NavigationController
import com.eddyizm.tempus.service.MediaManager
import com.eddyizm.tempus.service.MediaService
import com.eddyizm.tempus.subsonic.models.Child
import com.eddyizm.tempus.ui.activity.MainActivity
import com.eddyizm.tempus.ui.adapter.DownloadHorizontalAdapter
import com.eddyizm.tempus.util.Constants
import com.eddyizm.tempus.util.ExternalAudioReader
import com.eddyizm.tempus.util.Preferences
import com.eddyizm.tempus.viewmodel.DownloadViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.common.util.concurrent.ListenableFuture
import android.content.Intent

@UnstableApi
class DownloadFragment : Fragment(), ClickCallback {

    private var bind: FragmentDownloadBinding? = null
    private lateinit var mainActivity: MainActivity
    private lateinit var navigationController: NavigationController
    private lateinit var downloadViewModel: DownloadViewModel
    private lateinit var downloadHorizontalAdapter: DownloadHorizontalAdapter

    private var mediaBrowserListenableFuture: ListenableFuture<MediaBrowser>? = null
    private var materialToolbar: MaterialToolbar? = null

    private var currentSongs: List<Child> = emptyList()
    private var currentStack: List<DownloadStack> = emptyList()
    private var lastRenderedStack: List<DownloadStack> = emptyList()
    private var hasRenderedOnce = false

    private val pickDirectoryLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                Preferences.setDownloadDirectoryUri(uri.toString())
                ExternalAudioReader.refreshCache()
                Toast.makeText(requireContext(), "Download directory set", Toast.LENGTH_SHORT).show()
            }
        }

    private val backPressedCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            if (currentStack.size > 1) {
                downloadViewModel.popViewStack()
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        mainActivity = requireActivity() as MainActivity
        navigationController = mainActivity.navigationController

        val binding = FragmentDownloadBinding.inflate(inflater, container, false)
        bind = binding
        downloadViewModel = ViewModelProvider(requireActivity())[DownloadViewModel::class.java]

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, backPressedCallback)
        initAppBar()
        initDownloadedView()
    }

    override fun onStart() {
        super.onStart()

        initializeMediaBrowser()
        mainActivity.toggleBottomNavigationBarVisibilityOnOrientationChange()
        mainActivity.setBottomSheetVisibility(true)
    }

    override fun onStop() {
        releaseMediaBrowser()
        super.onStop()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        hasRenderedOnce = false
        lastRenderedStack = emptyList()
        bind = null
    }

    private fun initAppBar() {
        val binding = bind ?: return
        materialToolbar = binding.root.findViewById<MaterialToolbar>(R.id.toolbar)?.also { toolbar ->
            mainActivity.setSupportActionBar(toolbar)
            navigationController.setHamburgerMenuForLandscape(mainActivity, toolbar)
            toolbar.overflowIcon?.setTint(
                ContextCompat.getColor(requireContext(), R.color.titleTextColor),
            )
        }
    }

    private fun initDownloadedView() {
        val binding = bind ?: return

        binding.downloadedRecyclerView.setHasFixedSize(true)
        binding.downloadedRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        downloadHorizontalAdapter = DownloadHorizontalAdapter(this)
        binding.downloadedRecyclerView.adapter = downloadHorizontalAdapter
        binding.downloadFastScrollbar.setViewsToUse(
            R.layout.layout_fast_scrollbar,
            R.id.fastscroller_bubble,
            R.id.fastscroller_handle,
        )
        binding.downloadFastScrollbar.setRecyclerView(binding.downloadedRecyclerView)

        downloadViewModel.downloadedTracks.observe(viewLifecycleOwner) { songs ->
            val currentBinding = bind ?: return@observe
            if (songs == null) return@observe

            currentSongs = songs
            if (songs.isEmpty()) {
                currentBinding.emptyDownloadLayout.visibility = View.VISIBLE
                currentBinding.downloadDownloadedSector.visibility = View.GONE
                currentBinding.downloadedGroupByImageView.visibility = View.GONE
                currentBinding.downloadFastScrollbar.visibility = View.GONE
                backPressedCallback.isEnabled = false
                hasRenderedOnce = false
                lastRenderedStack = emptyList()
                downloadViewModel.resetToRoot()
            } else {
                currentBinding.emptyDownloadLayout.visibility = View.GONE
                currentBinding.downloadDownloadedSector.visibility = View.VISIBLE
                currentBinding.downloadedGroupByImageView.visibility = View.VISIBLE
                renderDownloadList()
            }

            currentBinding.loadingProgressBar.visibility = View.GONE
        }

        downloadViewModel.viewStack.observe(viewLifecycleOwner) { stack ->
            currentStack = stack.orEmpty()
            renderDownloadList()
        }

        downloadViewModel.refreshResult.observe(viewLifecycleOwner) { count ->
            if (count == null || bind == null) return@observe

            when {
                count == -1 -> Toast.makeText(
                    requireContext(),
                    R.string.download_refresh_no_directory,
                    Toast.LENGTH_SHORT,
                ).show()
                count == 0 -> Toast.makeText(
                    requireContext(),
                    R.string.download_refresh_no_changes,
                    Toast.LENGTH_SHORT,
                ).show()
                else -> Toast.makeText(
                    requireContext(),
                    resources.getQuantityString(R.plurals.download_refresh_removed, count, count),
                    Toast.LENGTH_SHORT,
                ).show()
            }
            downloadViewModel.clearRefreshResult()
        }

        binding.downloadedGroupByImageView.setOnClickListener { view ->
            showPopupMenu(view, R.menu.download_popup_menu)
        }
        binding.downloadedGoBackImageView.setOnClickListener {
            downloadViewModel.popViewStack()
        }
        binding.downloadedRefreshImageView.setOnClickListener {
            downloadViewModel.refreshExternalDownloads()
        }
        binding.shuffleDownloadedTextViewClickable.setOnClickListener {
            val songs = downloadHorizontalAdapter.getShuffling()
            if (songs.isNotEmpty()) {
                songs.shuffle()
                MediaManager.startQueue(mediaBrowserListenableFuture, songs, 0)
                mainActivity.setBottomSheetInPeek(true)
            }
        }
    }

    private fun renderDownloadList() {
        val binding = bind ?: return
        if (currentSongs.isEmpty() || currentStack.isEmpty()) return

        val stackChanged = hasRenderedOnce && currentStack != lastRenderedStack
        lastRenderedStack = currentStack
        hasRenderedOnce = true

        val lastLevel = currentStack.last()
        val childViewType = if (lastLevel.id == Constants.DOWNLOAD_TYPE_ARTIST) {
            Constants.DOWNLOAD_TYPE_ALBUM
        } else {
            Constants.DOWNLOAD_TYPE_TRACK
        }

        downloadHorizontalAdapter.setItems(childViewType, lastLevel.id, lastLevel.view, currentSongs)

        if (downloadHorizontalAdapter.itemCount == 0 && currentStack.size > 1) {
            downloadViewModel.popViewStack()
            return
        }

        if (stackChanged) {
            binding.downloadedRecyclerView.scrollToPosition(0)
        }

        binding.downloadFastScrollbar.visibility =
            if (downloadHorizontalAdapter.itemCount > 1) View.VISIBLE else View.GONE
        binding.downloadedGoBackImageView.visibility =
            if (currentStack.size > 1) View.VISIBLE else View.GONE

        backPressedCallback.isEnabled = currentStack.size > 1
    }

    private fun showPopupMenu(view: View, menuResource: Int) {
        val popup = PopupMenu(requireContext(), view)
        popup.menuInflater.inflate(menuResource, popup.menu)

        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.menu_download_group_by_track -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_TRACK)
                R.id.menu_download_group_by_album -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_ALBUM)
                R.id.menu_download_group_by_artist -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_ARTIST)
                R.id.menu_download_group_by_genre -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_GENRE)
                R.id.menu_download_group_by_year -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_YEAR)
                R.id.menu_download_group_by_playlist -> setDownloadViewModel(Constants.DOWNLOAD_TYPE_PLAYLIST)
                R.id.menu_download_set_directory -> {
                    pickDirectoryLauncher.launch(null)
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun setDownloadViewModel(downloadType: String): Boolean {
        downloadViewModel.initViewStack(DownloadStack(downloadType, null))
        Preferences.setDefaultDownloadViewType(downloadType)
        return true
    }

    private fun initializeMediaBrowser() {
        mediaBrowserListenableFuture = MediaBrowser.Builder(
            requireContext(),
            SessionToken(requireContext(), ComponentName(requireContext(), MediaService::class.java)),
        ).buildAsync()
    }

    private fun releaseMediaBrowser() {
        mediaBrowserListenableFuture?.let { MediaBrowser.releaseFuture(it) }
        mediaBrowserListenableFuture = null
    }

    override fun onYearClick(bundle: Bundle) {
        downloadViewModel.pushViewStack(
            DownloadStack(Constants.DOWNLOAD_TYPE_YEAR, bundle.getString(Constants.DOWNLOAD_TYPE_YEAR)),
        )
    }

    override fun onGenreClick(bundle: Bundle) {
        downloadViewModel.pushViewStack(
            DownloadStack(Constants.DOWNLOAD_TYPE_GENRE, bundle.getString(Constants.DOWNLOAD_TYPE_GENRE)),
        )
    }

    override fun onArtistClick(bundle: Bundle) {
        downloadViewModel.pushViewStack(
            DownloadStack(Constants.DOWNLOAD_TYPE_ARTIST, bundle.getString(Constants.DOWNLOAD_TYPE_ARTIST)),
        )
    }

    override fun onAlbumClick(bundle: Bundle) {
        downloadViewModel.pushViewStack(
            DownloadStack(Constants.DOWNLOAD_TYPE_ALBUM, bundle.getString(Constants.DOWNLOAD_TYPE_ALBUM)),
        )
    }

    override fun onPlaylistClick(bundle: Bundle) {
        downloadViewModel.pushViewStack(
            DownloadStack(Constants.DOWNLOAD_TYPE_PLAYLIST, bundle.getString(Constants.DOWNLOAD_TYPE_PLAYLIST)),
        )
    }

    override fun onMediaClick(bundle: Bundle) {
        MediaManager.startQueue(
            mediaBrowserListenableFuture,
            BundleCompat.getParcelableArrayList(bundle, Constants.TRACKS_OBJECT, Child::class.java),
            bundle.getInt(Constants.ITEM_POSITION),
        )
        mainActivity.setBottomSheetInPeek(true)
    }

    override fun onMediaLongClick(bundle: Bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.songBottomSheetDialog, bundle)
    }

    override fun onDownloadGroupLongClick(bundle: Bundle) {
        Navigation.findNavController(requireView()).navigate(R.id.downloadBottomSheetDialog, bundle)
    }
}
