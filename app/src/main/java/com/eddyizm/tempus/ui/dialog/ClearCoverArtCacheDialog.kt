package com.eddyizm.tempus.ui.dialog

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import com.bumptech.glide.Glide
import com.eddyizm.tempus.R
import com.eddyizm.tempus.repository.CoverArtCacheManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.Executors

/**
 * Multi-choice dialog allowing users to granularly clear unpinned experimental cover art,
 * pinned offline download cover art, and/or the legacy Glide disk and memory caches.
 */
class ClearCoverArtCacheDialog : DialogFragment() {

    private var checkedItems = booleanArrayOf(true, false, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.getBooleanArray(STATE_CHECKED_ITEMS)?.let { restored ->
            if (restored.size == DEFAULT_CHECKED_ITEMS.size) {
                checkedItems = restored
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBooleanArray(STATE_CHECKED_ITEMS, checkedItems)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val options = arrayOf(
            getString(R.string.clear_cover_art_cache_option_unpinned),
            getString(R.string.clear_cover_art_cache_option_pinned),
            getString(R.string.clear_cover_art_cache_option_glide),
        )

        return MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.clear_cover_art_cache_dialog_title)
            .setMultiChoiceItems(options, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
                updatePositiveButtonState()
            }
            .setPositiveButton(R.string.clear_cover_art_cache_dialog_positive_button, null)
            .setNegativeButton(R.string.clear_cover_art_cache_dialog_negative_button, null)
            .create()
    }

    override fun onResume() {
        super.onResume()
        val alertDialog = dialog as? AlertDialog ?: return
        updatePositiveButtonState()
        alertDialog.getButton(Dialog.BUTTON_POSITIVE).setOnClickListener {
            val clearUnpinned = checkedItems[INDEX_UNPINNED]
            val clearPinned = checkedItems[INDEX_PINNED]
            val clearGlide = checkedItems[INDEX_GLIDE]

            if (clearUnpinned || clearPinned || clearGlide) {
                val appContext = requireContext().applicationContext
                val fragmentManager = parentFragmentManager
                clearSelectedCaches(appContext, clearUnpinned, clearPinned, clearGlide) {
                    if (!fragmentManager.isStateSaved) {
                        fragmentManager.setFragmentResult(REQUEST_KEY, Bundle())
                    }
                }
            }
            alertDialog.dismiss()
        }
        alertDialog.getButton(Dialog.BUTTON_NEGATIVE).setOnClickListener {
            alertDialog.dismiss()
        }
    }

    private fun updatePositiveButtonState() {
        val alertDialog = dialog as? AlertDialog ?: return
        alertDialog.getButton(Dialog.BUTTON_POSITIVE)?.isEnabled = checkedItems.any { it }
    }

    companion object {
        const val REQUEST_KEY = "clear_cover_art_cache_result"
        private const val STATE_CHECKED_ITEMS = "checked_items"
        private const val INDEX_UNPINNED = 0
        private const val INDEX_PINNED = 1
        private const val INDEX_GLIDE = 2
        private val DEFAULT_CHECKED_ITEMS = booleanArrayOf(true, false, false)

        private val CLEAR_EXECUTOR = Executors.newSingleThreadExecutor()
        private val MAIN_HANDLER = Handler(Looper.getMainLooper())

        internal fun clearSelectedCaches(
            appContext: Context,
            clearUnpinned: Boolean,
            clearPinned: Boolean,
            clearGlide: Boolean,
            onComplete: () -> Unit,
        ) {
            if (clearGlide) {
                // Glide requires clearMemory() on the main thread and clearDiskCache() off it.
                Glide.get(appContext).clearMemory()
            }
            CLEAR_EXECUTOR.execute {
                val cacheManager = CoverArtCacheManager.getInstance(appContext)
                if (clearUnpinned) {
                    cacheManager.clearUnpinned()
                }
                if (clearPinned) {
                    cacheManager.clearPinned()
                }
                if (clearGlide) {
                    Glide.get(appContext).clearDiskCache()
                }
                MAIN_HANDLER.post(onComplete)
            }
        }
    }
}
