package com.eddyizm.tempus.ui.dialog;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.widget.Button;
import android.net.Uri;

import androidx.documentfile.provider.DocumentFile;

import androidx.annotation.NonNull;
import androidx.annotation.OptIn;
import androidx.fragment.app.DialogFragment;
import androidx.media3.common.util.UnstableApi;

import com.eddyizm.tempus.R;
import com.eddyizm.tempus.databinding.DialogDeleteDownloadStorageBinding;
import com.eddyizm.tempus.model.Download;
import com.eddyizm.tempus.repository.DownloadRepository;
import com.eddyizm.tempus.service.DownloaderManager;
import com.eddyizm.tempus.util.DownloadUtil;
import com.eddyizm.tempus.util.ExternalAudioReader;
import com.eddyizm.tempus.util.ExternalDownloadMetadataStore;
import com.eddyizm.tempus.util.Preferences;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@OptIn(markerClass = UnstableApi.class)
public class DeleteDownloadStorageDialog extends DialogFragment {

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        DialogDeleteDownloadStorageBinding bind = DialogDeleteDownloadStorageBinding.inflate(getLayoutInflater());

        return new MaterialAlertDialogBuilder(requireContext())
                .setView(bind.getRoot())
                .setTitle(R.string.delete_download_storage_dialog_title)
                .setPositiveButton(R.string.delete_download_storage_dialog_positive_button, null)
                .setNegativeButton(R.string.delete_download_storage_dialog_negative_button, null)
                .create();
    }

    @Override
    public void onResume() {
        super.onResume();
        setButtonAction();
    }

    private void setButtonAction() {
        androidx.appcompat.app.AlertDialog dialog = (androidx.appcompat.app.AlertDialog) getDialog();

        if (dialog != null) {
            Button positiveButton = dialog.getButton(Dialog.BUTTON_POSITIVE);
            positiveButton.setOnClickListener(v -> {
                Context context = requireContext();
                new Thread(() -> {
                    if (Preferences.getDownloadDirectoryUri() == null) {
                        DownloadUtil.getDownloadTracker(context).removeAll();
                    }

                    String uriString = Preferences.getDownloadDirectoryUri();
                    if (uriString != null) {
                        DocumentFile directory = DocumentFile.fromTreeUri(context, Uri.parse(uriString));
                        if (directory != null && directory.canWrite()) {
                            List<Download> trackedDownloads = new DownloadRepository().getAllDownloads();
                            Map<String, Download> trackedFilesMap = new HashMap<>();
                            for (Download d : trackedDownloads) {
                                if (d.getDownloadUri() != null) {
                                    trackedFilesMap.put(d.getDownloadUri(), d);
                                }
                            }

                            java.util.ArrayList<Download> removedDownloads = new java.util.ArrayList<>();
                            for (DocumentFile file : directory.listFiles()) {
                                String fileUri = file.getUri().toString();
                                if (trackedFilesMap.containsKey(fileUri)) {
                                    Download removed = trackedFilesMap.get(fileUri);
                                    file.delete();
                                    new DownloadRepository().delete(removed.getId());
                                    removedDownloads.add(removed);
                                }
                            }
                            DownloaderManager.removeCoverArtPinsForDownloads(context, removedDownloads);
                        }
                        ExternalAudioReader.refreshCache();
                        ExternalDownloadMetadataStore.clear();
                    }
                }).start();
                dialog.dismiss();
            });

            Button negativeButton = dialog.getButton(Dialog.BUTTON_NEGATIVE);
            negativeButton.setOnClickListener(v -> {
                dialog.dismiss();
            });
        }
    }
}
