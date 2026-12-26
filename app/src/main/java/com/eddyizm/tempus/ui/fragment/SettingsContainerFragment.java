package com.eddyizm.tempus.ui.fragment;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.res.Resources;
import android.media.audiofx.AudioEffect;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.Formatter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.OptIn;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.documentfile.provider.DocumentFile;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProvider;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.offline.DownloadService;
import androidx.media3.exoplayer.scheduler.Requirements;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.preference.EditTextPreference;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SeekBarPreference;
import androidx.preference.SwitchPreference;

import com.eddyizm.tempus.BuildConfig;
import com.eddyizm.tempus.R;
import com.eddyizm.tempus.interfaces.DialogClickCallback;
import com.eddyizm.tempus.interfaces.ScanCallback;
import com.eddyizm.tempus.equalizer.EqualizerManager;
import com.eddyizm.tempus.equalizer.ParametricProfile;
import com.eddyizm.tempus.repository.CoverArtCacheManager;
import com.eddyizm.tempus.service.DownloaderService;
import com.eddyizm.tempus.service.MediaService;
import com.eddyizm.tempus.ui.activity.MainActivity;
import com.eddyizm.tempus.ui.dialog.AppShortcutDialogs;
import com.eddyizm.tempus.ui.dialog.ClearCoverArtCacheDialog;
import com.eddyizm.tempus.ui.dialog.DeleteDownloadStorageDialog;
import com.eddyizm.tempus.ui.dialog.DownloadStorageDialog;
import com.eddyizm.tempus.ui.dialog.StarredAlbumSyncDialog;
import com.eddyizm.tempus.ui.dialog.StarredArtistSyncDialog;
import com.eddyizm.tempus.ui.dialog.StarredSyncDialog;
import com.eddyizm.tempus.ui.dialog.StreamingCacheStorageDialog;
import com.eddyizm.tempus.ui.login.LoginActivity;
import com.eddyizm.tempus.util.AppShortcuts;
import com.eddyizm.tempus.util.ClickablePreferenceCategory;
import com.eddyizm.tempus.util.DownloadUtil;
import com.eddyizm.tempus.subsonic.models.MusicFolder;
import com.eddyizm.tempus.util.ExternalAudioReader;
import com.eddyizm.tempus.util.Preferences;
import com.eddyizm.tempus.util.UIUtil;
import com.eddyizm.tempus.viewmodel.MainViewModel;
import com.eddyizm.tempus.viewmodel.SettingViewModel;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@OptIn(markerClass = UnstableApi.class)
public class SettingsContainerFragment extends PreferenceFragmentCompat {

    private static final String TAG = "SettingsFragment";
    private MainActivity activity;

    private SettingViewModel settingViewModel;
    private MainViewModel mainViewModel;

    private ActivityResultLauncher<Intent> directoryPickerLauncher;

    private MediaService.LocalBinder mediaServiceBinder;
    private boolean isServiceBound = false;
    private boolean pendingEqualizerReload = false;
    private ActivityResultLauncher<Intent> equalizerResultLauncher;
    private ActivityResultLauncher<String[]> parametricEqPickerLauncher;

    private static final int PARAMETRIC_EQ_MAX_BYTES = 16 * 1024;
    private static final String STATE_PENDING_EQUALIZER_RELOAD = "pending_equalizer_reload";

    private static final long SCAN_STATUS_POLL_INTERVAL_MS = 2000;
    private static final ExecutorService COVER_ART_STATS_EXECUTOR = Executors.newSingleThreadExecutor();
    private final Handler scanStatusHandler = new Handler(Looper.getMainLooper());
    private final Handler coverArtStatsHandler = new Handler(Looper.getMainLooper());

    private static final String STATE_EXPANDED_CATEGORIES = "expanded_categories";

    private final Set<String> expandedCategories = new HashSet<>();

    private boolean musicFoldersObserved = false;

    // Null until the server answers with its folder list.
    private Integer musicFolderCount = null;

    private String searchQuery = "";

    public void setSearchQuery(String query) {
        this.searchQuery = UIUtil.normalizeForSearch(query).trim();
        applyAccordionState();
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            ArrayList<String> expanded = savedInstanceState.getStringArrayList(STATE_EXPANDED_CATEGORIES);
            if (expanded != null) expandedCategories.addAll(expanded);
        }

        super.onCreate(savedInstanceState);

        getChildFragmentManager().setFragmentResultListener(
                ClearCoverArtCacheDialog.REQUEST_KEY,
                this,
                (requestKey, result) -> updateCoverArtCacheSummary()
        );

        equalizerResultLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {}
        );

        parametricEqPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    if (uri != null) importParametricEq(uri);
                });

        directoryPickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK) {
                        Intent data = result.getData();
                        if (data != null) {
                            Uri uri = data.getData();
                            if (uri != null) {
                                requireContext().getContentResolver().takePersistableUriPermission(
                                        uri,
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                );

                                Preferences.setDownloadDirectoryUri(uri.toString());
                                ExternalAudioReader.refreshCache();
                                Toast.makeText(requireContext(), R.string.settings_download_folder_set, Toast.LENGTH_SHORT).show();
                                checkDownloadDirectory();
                            }
                        }
                    }
                });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        activity = (MainActivity) getActivity();

        View view = super.onCreateView(inflater, container, savedInstanceState);
        settingViewModel = new ViewModelProvider(requireActivity()).get(SettingViewModel.class);
        mainViewModel = new ViewModelProvider(requireActivity()).get(MainViewModel.class);

        if (view != null) {
            getListView().setPadding(0, 0, 0, (int) getResources().getDimension(R.dimen.global_padding_bottom));
        }

        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        activity.setBottomNavigationBarVisibility(false);
        activity.setBottomSheetVisibility(false);
    }

    @Override
    public void onResume() {
        super.onResume();

        setStreamingCacheSize();
        setAppLanguage();
        setMusicLibrary();
        setVersion();
        setNetorkPingTimeoutBase();

        actionPermission();
        actionBackup();
        actionTheme();
        actionServerInformation();
        actionRunIntroduction();
        actionLogout();
        actionScan();
        actionSyncStarredAlbums();
        actionSyncStarredTracks();
        actionSyncStarredArtists();
        actionChangeStreamingCacheStorage();
        actionChangeDownloadStorage();
        actionSetSongPreloadBuffer();
        actionSetDownloadDirectory();
        actionDeleteDownloadStorage();
        actionClearCoverArtCache();
        updateCoverArtCacheSummary();
        actionKeepScreenOn();
        actionAutoDownloadLyrics();
        actionMiniPlayerHeart();
        actionLanRemote();
        actionShortcutsRecentPlaylists();
        actionShortcutsManage();

        bindMediaService();
        actionBuiltinEqualizer();
        actionEqualizerSelector();
        actionParametricEqImport();
        actionReplayGainPreamp();

        applyAccordionState();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putStringArrayList(STATE_EXPANDED_CATEGORIES, new ArrayList<>(expandedCategories));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();

        scanStatusHandler.removeCallbacksAndMessages(null);
        coverArtStatsHandler.removeCallbacksAndMessages(null);

        // The flag means "this view already has the observer", and a child fragment can outlive
        // its parent's view, so it has to be cleared with the view rather than the instance.
        musicFoldersObserved = false;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.global_preferences, rootKey);

        if (!BuildConfig.FLAVOR.equals("tempus")) {
            PreferenceCategory githubUpdateCategory = findPreference("settings_github_update_category_key");
            if (githubUpdateCategory != null) {
                getPreferenceScreen().removePreference(githubUpdateCategory);
            }
        }

        if (BuildConfig.FLAVOR.equals("degoogled")) {
            ClickablePreferenceCategory androidAutoCategory = findPreference("settings_androidauto_category_key");
            if (androidAutoCategory != null) {
                getPreferenceScreen().removePreference(androidAutoCategory);
            }
        }

        PreferenceScreen screen = getPreferenceScreen();
        if (screen != null) {
            for (int i = 0; i < screen.getPreferenceCount(); i++) {
                Preference pref = screen.getPreference(i);
                if (pref instanceof ClickablePreferenceCategory) {
                    ClickablePreferenceCategory category = (ClickablePreferenceCategory) pref;
                    if (category.getKey() == null) {
                        category.setKey("category_key_" + i);
                    }
                    category.setOnClickListener(cat -> {
                        String key = cat.getKey();
                        if ("lan_playback".equals(key)) {
                            startActivity(new Intent(requireContext(), com.eddyizm.tempus.lan.LanPlaybackActivity.class));
                            return;
                        }
                        if (expandedCategories.contains(key)) {
                            expandedCategories.remove(key);
                        } else {
                            expandedCategories.add(key);
                        }
                        applyAccordionState();
                    });
                }
            }

            checkLanPlayback();
            collapseCategories(screen);
        }

        SwitchPreference downloadWifiOnlyPreference = findPreference("download_wifi_only");
        if (downloadWifiOnlyPreference != null) {
            downloadWifiOnlyPreference.setOnPreferenceChangeListener((preference, newValue) -> {
                if (newValue instanceof Boolean) {
                    boolean enabled = (Boolean) newValue;
                    Preferences.setDownloadWifiOnly(enabled);
                    Requirements requirements = enabled
                            ? new Requirements(Requirements.NETWORK_UNMETERED)
                            : new Requirements(0);
                    DownloadService.sendSetRequirements(requireContext(), DownloaderService.class, requirements, false);
                }
                return true;
            });
        }
    }

    private void applyAccordionState() {
        PreferenceScreen screen = getPreferenceScreen();
        if (screen == null) return;

        resetVisibility(screen);

        checkSystemEqualizer();
        checkCacheStorage();
        checkStorage();
        checkDownloadDirectory();
        checkEqualizerBands();
        checkMusicLibrary();
        checkLanPlayback();
        checkUpnpOutputSwitcher();

        if (!searchQuery.isEmpty()) {
            filterPreferences(screen);
        } else {
            collapseCategories(screen);
        }

        if (getListView() != null && getListView().getAdapter() != null) {
            getListView().getAdapter().notifyDataSetChanged();
        }
    }

    private void collapseCategories(PreferenceScreen screen) {
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference pref = screen.getPreference(i);
            if (pref instanceof PreferenceCategory) {
                PreferenceCategory category = (PreferenceCategory) pref;
                boolean expanded = expandedCategories.contains(category.getKey());
                category.setIcon(expanded ? R.drawable.ic_arrow_down : R.drawable.ic_navigate_next);
                if (!expanded) {
                    for (int j = 0; j < category.getPreferenceCount(); j++) {
                        category.getPreference(j).setVisible(false);
                    }
                }
            }
        }
    }

    private void resetVisibility(PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference pref = group.getPreference(i);
            pref.setVisible(true);
            if (pref instanceof PreferenceCategory) {
                pref.setIcon(null);
            }
            if (pref instanceof PreferenceGroup) {
                resetVisibility((PreferenceGroup) pref);
            }
        }
    }

    private boolean filterPreferences(PreferenceGroup group) {
        return filterPreferences(group, false);
    }

    private boolean filterPreferences(PreferenceGroup group, boolean forceVisible) {
        boolean hasVisibleChild = false;
        boolean isRoot = group == getPreferenceScreen();
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference pref = group.getPreference(i);
            boolean matches = forceVisible;

            if (!matches) {
                String title = pref.getTitle() != null ? UIUtil.normalizeForSearch(pref.getTitle().toString()) : "";
                String summary = pref.getSummary() != null ? UIUtil.normalizeForSearch(pref.getSummary().toString()) : "";
                if (title.contains(searchQuery) || summary.contains(searchQuery)) {
                    matches = true;
                }
            }

            if (pref instanceof PreferenceGroup) {
                boolean wasVisible = pref.isVisible();
                boolean childMatches = filterPreferences((PreferenceGroup) pref, matches && wasVisible);
                boolean groupVisible = (matches || childMatches) && wasVisible;
                pref.setVisible(groupVisible);
                if (pref instanceof PreferenceCategory && isRoot) {
                    pref.setIcon(R.drawable.ic_arrow_down);
                }
                if (groupVisible) {
                    hasVisibleChild = true;
                }
            } else {
                boolean wasVisible = pref.isVisible();
                boolean shouldBeVisible = matches && wasVisible;
                pref.setVisible(shouldBeVisible);
                if (shouldBeVisible) {
                    hasVisibleChild = true;
                }
            }
        }
        return hasVisibleChild;
    }

    private void checkSystemEqualizer() {
        Preference equalizer = findPreference("system_equalizer");
        Preference builtinEqualizer = findPreference("builtin_equalizer");

        int selectedEqValue = Preferences.getSelectedEqualizer();

        if (builtinEqualizer != null) {
            builtinEqualizer.setVisible(selectedEqValue == 1);
        }

        Preference parametricEqImport = findPreference("parametric_eq_import");
        if (parametricEqImport != null) {
            parametricEqImport.setVisible(selectedEqValue == 3);
        }

        if (equalizer != null) {
            Intent intent = new Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL);

            if ((intent.resolveActivity(requireActivity().getPackageManager()) != null)) {
                equalizer.setOnPreferenceClickListener(preference -> {
                    equalizerResultLauncher.launch(intent);
                    return true;
                });
                equalizer.setVisible(selectedEqValue == 2);
            } else {
                equalizer.setVisible(false);
            }
        }
    }

    private void checkCacheStorage() {
        Preference storage = findPreference("streaming_cache_storage");

        if (storage == null) return;

        try {
            if (requireContext().getExternalFilesDirs(null)[1] == null) {
                storage.setVisible(false);
            } else {
                storage.setSummary(Preferences.getStreamingCacheStoragePreference() == 0 ? R.string.download_storage_internal_dialog_negative_button : R.string.download_storage_external_dialog_positive_button);
            }
        } catch (Exception exception) {
            storage.setVisible(false);
        }
    }

    private void checkStorage() {
        Preference storage = findPreference("download_storage");

        if (storage == null) return;

        try {
            if (requireContext().getExternalFilesDirs(null)[1] == null) {
                storage.setVisible(false);
            } else {
                int pref = Preferences.getDownloadStoragePreference();
                if (pref == 0) {
                    storage.setSummary(R.string.download_storage_internal_dialog_negative_button);
                } else if (pref == 1) {
                    storage.setSummary(R.string.download_storage_external_dialog_positive_button);
                } else {
                    storage.setSummary(R.string.download_storage_directory_dialog_neutral_button);
                }
            }
        } catch (Exception exception) {
            storage.setVisible(false);
        }
    }

    private void checkDownloadDirectory() {
        Preference storage = findPreference("download_storage");
        Preference directory = findPreference("set_download_directory");

        if (directory == null) return;

        String current = Preferences.getDownloadDirectoryUri();
        if (current != null) {
            if (storage != null) storage.setVisible(false);
            directory.setVisible(true);
            directory.setIcon(R.drawable.ic_close);
            directory.setTitle(R.string.settings_clear_download_folder);
            directory.setSummary(current);
        } else {
            if (storage != null) storage.setVisible(true);
            if (Preferences.getDownloadStoragePreference() == 2) {
                directory.setVisible(true);
                directory.setIcon(R.drawable.ic_folder);
                directory.setTitle(R.string.settings_set_download_folder);
                directory.setSummary(R.string.settings_choose_download_folder);
            } else {
                directory.setVisible(false);
            }
        }
    }

    private void setNetorkPingTimeoutBase() {
        EditTextPreference networkPingTimeoutBase = findPreference("network_ping_timeout_base");

        if (networkPingTimeoutBase != null) {
            networkPingTimeoutBase.setSummaryProvider(EditTextPreference.SimpleSummaryProvider.getInstance());
            networkPingTimeoutBase.setOnBindEditTextListener(editText -> {
                editText.setInputType(InputType.TYPE_CLASS_NUMBER);
                editText.setFilters(new InputFilter[]{ (source, start, end, dest, dstart, dend) -> {
                    for (int i = start; i < end; i++) {
                        if (!Character.isDigit(source.charAt(i))) {
                            return "";
                        }
                    }
                    return null;
                }});
            });

            networkPingTimeoutBase.setOnPreferenceChangeListener((preference, newValue) -> {
                String input = (String) newValue;
                return input != null && !input.isEmpty();
            });
        }
    }

    private void setStreamingCacheSize() {
        ListPreference streamingCachePreference = findPreference("streaming_cache_size");

        if (streamingCachePreference != null) {
            streamingCachePreference.setSummaryProvider(new Preference.SummaryProvider<ListPreference>() {
                @Nullable
                @Override
                public CharSequence provideSummary(@NonNull ListPreference preference) {
                    CharSequence entry = preference.getEntry();

                    if (entry == null) return null;

                    long currentSizeMb = DownloadUtil.getStreamingCacheSize(requireActivity()) / (1024 * 1024);

                    return getString(R.string.settings_summary_streaming_cache_size, entry, String.valueOf(currentSizeMb));
                }
            });
        }
    }

    private void setAppLanguage() {
        ListPreference localePref = (ListPreference) findPreference("language");

        Map<String, String> locales = UIUtil.getLangPreferenceDropdownEntries(requireContext());

        CharSequence[] entries = locales.keySet().toArray(new CharSequence[locales.size()]);
        CharSequence[] entryValues = locales.values().toArray(new CharSequence[locales.size()]);

        localePref.setEntries(entries);
        localePref.setEntryValues(entryValues);

        String value = localePref.getValue();
        if ("default".equals(value)) {
            localePref.setSummary(requireContext().getString(R.string.settings_system_language));
        } else {
            localePref.setSummary(Locale.forLanguageTag(value).getDisplayName());
        }

        localePref.setOnPreferenceChangeListener((preference, newValue) -> {
            if ("default".equals(newValue)) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList());
                preference.setSummary(requireContext().getString(R.string.settings_system_language));
            } else {
                LocaleListCompat appLocale = LocaleListCompat.forLanguageTags((String) newValue);
                AppCompatDelegate.setApplicationLocales(appLocale);
                preference.setSummary(Locale.forLanguageTag((String) newValue).getDisplayName());
            }
            return true;
        });
    }

    private void setMusicLibrary() {
        ListPreference libraryPref = (ListPreference) findPreference("active_music_folder_id");
        if (libraryPref == null) return;

        // Opening a ListPreference whose entries are still null throws, and the server folders are
        // asynchronous and may never arrive, so seed the one entry that needs no server.
        if (libraryPref.getEntries() == null) {
            libraryPref.setEntries(new CharSequence[]{getString(R.string.settings_music_library_all)});
            libraryPref.setEntryValues(new CharSequence[]{Preferences.MUSIC_FOLDER_ALL});
        }

        // The widget's own key is shared by every server, so left alone it would show whichever
        // library was picked last, anywhere. Load this server's choice in so the screen cannot
        // claim a filter that is not being applied.
        String activeMusicFolderId = Preferences.getActiveMusicFolderId();
        libraryPref.setValue(activeMusicFolderId != null ? activeMusicFolderId : Preferences.MUSIC_FOLDER_ALL);

        setMusicLibrarySummary(libraryPref);

        libraryPref.setOnPreferenceChangeListener((preference, newValue) -> {
            libraryPref.setValue((String) newValue);
            mainViewModel.setActiveMusicFolderId((String) newValue);
            setMusicLibrarySummary(libraryPref);
            return true;
        });

        // onResume runs this on every return, and the call below is what fires the request, so ask
        // once per view. A failed load is then not retried until the screen is left and reopened,
        // which beats enqueueing another request and observer on every resume while a server is down.
        if (musicFoldersObserved) return;
        musicFoldersObserved = true;

        settingViewModel.getMusicFolders(getViewLifecycleOwner()).observe(getViewLifecycleOwner(), musicFolderObserver);
    }

    private final Observer<List<MusicFolder>> musicFolderObserver = new Observer<List<MusicFolder>>() {
        @Override
        public void onChanged(List<MusicFolder> folders) {
            ListPreference libraryPref = (ListPreference) findPreference("active_music_folder_id");
            if (libraryPref == null || folders == null) return;

            List<CharSequence> entries = new ArrayList<>();
            List<CharSequence> entryValues = new ArrayList<>();

            entries.add(getString(R.string.settings_music_library_all));
            entryValues.add(Preferences.MUSIC_FOLDER_ALL);

            List<String> ids = new ArrayList<>();
            for (MusicFolder folder : folders) {
                if (folder.getId() == null) continue;
                ids.add(folder.getId());
                entries.add(folder.getName() != null ? folder.getName() : folder.getId());
                entryValues.add(folder.getId());
            }

            libraryPref.setEntries(entries.toArray(new CharSequence[0]));
            libraryPref.setEntryValues(entryValues.toArray(new CharSequence[0]));

            // A library removed, or one this account can no longer see, leaves a stale id that
            // would filter everything away. Discarding the choice is permanent though, so it takes
            // positive evidence: other libraries came back and this one was not among them. An
            // empty response is not that, and a server offering none shows nothing either way.
            String storedMusicFolderId = Preferences.getActiveMusicFolderId();
            if (storedMusicFolderId != null && !ids.isEmpty() && !ids.contains(storedMusicFolderId)) {
                libraryPref.setValue(Preferences.MUSIC_FOLDER_ALL);
                mainViewModel.setActiveMusicFolderId(null);
            }

            musicFolderCount = ids.size();
            applyAccordionState();

            setMusicLibrarySummary(libraryPref);
        }
    };

    private void checkLanPlayback() {
        Preference lanPref = findPreference("lan_playback");
        if (lanPref != null) lanPref.setVisible(Preferences.isLanRemoteEnabled());
    }

    // Apps can only offer routes to the system from Android 11.
    private void checkUpnpOutputSwitcher() {
        Preference switcherPref = findPreference(Preferences.UPNP_OUTPUT_SWITCHER_ENABLED);
        if (switcherPref != null) switcherPref.setVisible(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R);
    }

    private void actionLanRemote() {
        SwitchPreference preference = findPreference(Preferences.LAN_REMOTE_ENABLED);
        if (preference == null) return;

        preference.setOnPreferenceChangeListener((pref, newValue) -> {
            if (!Boolean.TRUE.equals(newValue)) {
                // Turning it off ends whatever is running: a controlled device, an open pairing, the listener.
                com.eddyizm.tempus.lan.LanRemoteSession.disconnect();
                com.eddyizm.tempus.lan.LanReceiverService.Companion.closePairing();
                requireContext().stopService(new Intent(requireContext(), com.eddyizm.tempus.lan.LanReceiverService.class));
            }
            // Posted so the new value is saved before checkLanPlayback reads it, and run through
            // applyAccordionState so an active search filter still applies to the row it reveals.
            getListView().post(() -> {
                if (getView() != null) applyAccordionState();
            });
            return true;
        });
    }

    /**
     * Below two libraries there is nothing to choose between, so the setting is noise.
     *
     * Call applyAccordionState rather than this, including from the folder response. That method
     * resets every category child to visible, runs these checks, and only then re-hides the
     * children of collapsed categories. Calling this alone performs only the middle step, so a row
     * it reveals would stay showing under a category the user has collapsed.
     */
    private void checkMusicLibrary() {
        Preference libraryPref = findPreference("active_music_folder_id");
        if (libraryPref == null) return;

        // Visible while a filter is in force, since hiding it would remove the only way to clear
        // one. Also visible on a null count, which means the server has not answered yet or at all:
        // showing a control with nothing to choose between beats hiding one that was needed.
        libraryPref.setVisible(musicFolderCount == null
                || musicFolderCount > 1
                || Preferences.getActiveMusicFolderId() != null);
    }

    private void setMusicLibrarySummary(ListPreference libraryPref) {
        CharSequence entry = libraryPref.getEntry();
        if (entry != null) {
            libraryPref.setSummary(entry);
            return;
        }

        // getEntry() is null while the value is not among the entries: the folder list has not
        // arrived, or it arrived without enough evidence to clear a stale id. Saying "all
        // libraries" would contradict what is still being sent, so name the id, poorly as it reads.
        String activeMusicFolderId = Preferences.getActiveMusicFolderId();
        libraryPref.setSummary(activeMusicFolderId != null
                ? activeMusicFolderId
                : getString(R.string.settings_music_library_all));
    }

    private void setVersion() {
        findPreference("version").setSummary(BuildConfig.VERSION_NAME);
    }

    private void actionPermission() {
        findPreference("permissions").setOnPreferenceClickListener( preference -> {
            Intent tempus = new Intent(requireActivity(), LoginActivity.class);
            tempus.putExtra("HIDE_TAB_LAYOUT", true);
            tempus.putExtra("HIDE_TOPAPPBAR_LAYOUT", false);
            tempus.putExtra("SELECT_FRAGMENT", LoginActivity.PERMISSIONS_FRAGMENT);
            startActivity(tempus);
            return true;
        });
    }

    private void actionBackup() {
        findPreference("backups").setOnPreferenceClickListener( preference -> {
            Intent tempus = new Intent(requireActivity(), LoginActivity.class);
            tempus.putExtra("HIDE_TAB_LAYOUT", true);
            tempus.putExtra("HIDE_TOPAPPBAR_LAYOUT", false);
            tempus.putExtra("SELECT_FRAGMENT", LoginActivity.BACKUPS_FRAGMENT);
            startActivity(tempus);
            return true;
        });
    }

    private void actionTheme() {
        findPreference("theme").setOnPreferenceClickListener( preference -> {
            Intent tempus = new Intent(requireActivity(), LoginActivity.class);
            tempus.putExtra("HIDE_TAB_LAYOUT", true);
            tempus.putExtra("HIDE_TOPAPPBAR_LAYOUT", false);
            tempus.putExtra("SELECT_FRAGMENT", LoginActivity.THEMES_FRAGMENT);
            startActivity(tempus);
            return true;
        });
    }
    private void actionServerInformation() {
        findPreference("server_information").setOnPreferenceClickListener(preference -> {
            Intent intent = new Intent(requireActivity(), LoginActivity.class);
            intent.putExtra("HIDE_TAB_LAYOUT", true);
            intent.putExtra("HIDE_TOPAPPBAR_LAYOUT", false);
            intent.putExtra("SELECT_FRAGMENT", LoginActivity.SERVERS_FRAGMENT);
            intent.putExtra("READ_ONLY", true);
            startActivity(intent);
            return true;
        });
    }

    private void actionRunIntroduction() {
        findPreference("run_introduction").setOnPreferenceClickListener(preference -> {
            Preferences.setFirstSetup(true);
            Intent intent = new Intent(requireActivity(), LoginActivity.class);
            intent.putExtra("HIDE_TAB_LAYOUT", false);
            intent.putExtra("HIDE_TOPAPPBAR_LAYOUT", true);
            intent.putExtra("SELECT_FRAGMENT", LoginActivity.GREETER_FRAGMENT);
            intent.putExtra("READ_ONLY", false);
            startActivity(intent);
            return true;
        });
    }

    private void actionLogout() {
        findPreference("logout").setOnPreferenceClickListener(preference -> {
            activity.quit();
            return true;
        });
    }

    private void actionScan() {
        findPreference("scan_library").setOnPreferenceClickListener(preference -> {
            settingViewModel.launchScan(new ScanCallback() {
                @Override
                public void onError(Exception exception) {
                    if (getView() == null) return;
                    findPreference("scan_library").setSummary(exception.getMessage());
                }

                @Override
                public void onSuccess(boolean isScanning, long count) {
                    if (getView() == null) return;
                    findPreference("scan_library").setSummary(getString(R.string.settings_scan_result, count));
                    if (isScanning) scheduleScanStatusPoll();
                }
            });

            return true;
        });
    }

    private void actionSyncStarredTracks() {
        findPreference("sync_starred_tracks_for_offline_use").setOnPreferenceChangeListener((preference, newValue) -> {
            if (newValue instanceof Boolean) {
                if ((Boolean) newValue) {
                    StarredSyncDialog dialog = new StarredSyncDialog(() -> {
                        ((SwitchPreference)preference).setChecked(false);
                    });
                    dialog.show(activity.getSupportFragmentManager(), null);
                }
            }
            return true;
        });
    }

    private void actionSyncStarredAlbums() {
        findPreference("sync_starred_albums_for_offline_use").setOnPreferenceChangeListener((preference, newValue) -> {
            if (newValue instanceof Boolean) {
                if ((Boolean) newValue) {
                    StarredAlbumSyncDialog dialog = new StarredAlbumSyncDialog(() -> {
                        ((SwitchPreference)preference).setChecked(false);
                    });
                    dialog.show(activity.getSupportFragmentManager(), null);
                }
            }
            return true;
        });
    }

    private void actionSyncStarredArtists() {
        findPreference("sync_starred_artists_for_offline_use").setOnPreferenceChangeListener((preference, newValue) -> {
            if (newValue instanceof Boolean) {
                if ((Boolean) newValue) {
                    StarredArtistSyncDialog dialog = new StarredArtistSyncDialog(() -> {
                        ((SwitchPreference)preference).setChecked(false);
                    });
                    dialog.show(activity.getSupportFragmentManager(), null);
                }
            }
            return true;
        });
    }

    private void actionChangeStreamingCacheStorage() {
        findPreference("streaming_cache_storage").setOnPreferenceClickListener(preference -> {
            StreamingCacheStorageDialog dialog = new StreamingCacheStorageDialog(new DialogClickCallback() {
                @Override
                public void onPositiveClick() {
                    findPreference("streaming_cache_storage").setSummary(R.string.streaming_cache_storage_external_dialog_positive_button);
                }

                @Override
                public void onNegativeClick() {
                    findPreference("streaming_cache_storage").setSummary(R.string.streaming_cache_storage_internal_dialog_negative_button);
                }
            });
            dialog.show(activity.getSupportFragmentManager(), null);
            return true;
        });
    }

    private void actionChangeDownloadStorage() {
        findPreference("download_storage").setOnPreferenceClickListener(preference -> {
            DownloadStorageDialog dialog = new DownloadStorageDialog(new DialogClickCallback() {
                @Override
                public void onPositiveClick() {
                    findPreference("download_storage").setSummary(R.string.download_storage_external_dialog_positive_button);
                    checkDownloadDirectory();
                }

                @Override
                public void onNegativeClick() {
                    findPreference("download_storage").setSummary(R.string.download_storage_internal_dialog_negative_button);
                    checkDownloadDirectory();
                }

                @Override
                public void onNeutralClick() {
                    findPreference("download_storage").setSummary(R.string.download_storage_directory_dialog_neutral_button);
                    checkDownloadDirectory();
                }
            });
            dialog.show(activity.getSupportFragmentManager(), null);
            return true;
        });
    }

    private void actionSetSongPreloadBuffer() {
        ListPreference pref = findPreference("song_preload_buffer");

        Context ctx = getContext();
        Resources res = getResources();

        String[] titles = res.getStringArray(R.array.song_preload_buffer_titles);
        String[] values = res.getStringArray(R.array.song_preload_buffer_values);

        final int DEFAULT_IDX = 2; // 60 seconds
        final String DEFAULT_VAL = values[DEFAULT_IDX];

        String selectedValue = PreferenceManager
                .getDefaultSharedPreferences(ctx)
                .getString("song_preload_buffer", DEFAULT_VAL);

        int valueIdx = Arrays.asList(values).indexOf(selectedValue);
        int titleIdx = (valueIdx == -1) ? DEFAULT_IDX : valueIdx;

        pref.setSummary(
                ctx.getString(R.string.settings_song_preload_buffer_summary,
                        titles[titleIdx])
        );
    }

    private void actionSetDownloadDirectory() {
        Preference pref = findPreference("set_download_directory");
        if (pref != null) {
            pref.setOnPreferenceClickListener(preference -> {
                String current = Preferences.getDownloadDirectoryUri();

                if (current != null) {
                    Preferences.setDownloadDirectoryUri(null);
                    Preferences.setDownloadStoragePreference(0);
                    ExternalAudioReader.refreshCache();
                    Toast.makeText(requireContext(), R.string.settings_download_folder_cleared, Toast.LENGTH_SHORT).show();
                    checkStorage();
                    checkDownloadDirectory();
                } else {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                    intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                            | Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    directoryPickerLauncher.launch(intent);
                }
                return true;
            });
        }
    }

    private void actionDeleteDownloadStorage() {
        findPreference("delete_download_storage").setOnPreferenceClickListener(preference -> {
            DeleteDownloadStorageDialog dialog = new DeleteDownloadStorageDialog();
            dialog.show(activity.getSupportFragmentManager(), null);
            return true;
        });
    }

    private void actionClearCoverArtCache() {
        Preference pref = findPreference("clear_cover_art_cache");
        if (pref == null) {
            return;
        }
        pref.setOnPreferenceClickListener(preference -> {
            new ClearCoverArtCacheDialog().show(getChildFragmentManager(), null);
            return true;
        });
    }

    private void updateCoverArtCacheSummary() {
        Preference pref = findPreference("clear_cover_art_cache");
        if (pref == null || getContext() == null) {
            return;
        }
        Context appContext = requireContext().getApplicationContext();
        COVER_ART_STATS_EXECUTOR.execute(() -> {
            CoverArtCacheManager.CacheStats stats = CoverArtCacheManager.getInstance(appContext).getStats();
            long glideBytes = calculateDirectorySize(new File(appContext.getCacheDir(), "cache"));
            String unpinnedText = Formatter.formatShortFileSize(appContext, stats.getUnpinnedBytes());
            String pinnedText = Formatter.formatShortFileSize(appContext, stats.getPinnedBytes());
            String glideText = Formatter.formatShortFileSize(appContext, glideBytes);
            coverArtStatsHandler.post(() -> {
                if (!isAdded()) {
                    return;
                }
                Preference currentPref = findPreference("clear_cover_art_cache");
                if (currentPref != null) {
                    currentPref.setSummary(getString(
                            R.string.settings_clear_cover_art_cache_summary_stats,
                            unpinnedText,
                            pinnedText,
                            glideText));
                }
            });
        });
    }

    private static long calculateDirectorySize(File dir) {
        if (dir == null || !dir.exists()) {
            return 0L;
        }
        if (dir.isFile()) {
            return dir.length();
        }
        File[] children = dir.listFiles();
        if (children == null) {
            return 0L;
        }
        long total = 0L;
        for (File child : children) {
            total += calculateDirectorySize(child);
        }
        return total;
    }

    private void actionMiniPlayerHeart() {
        SwitchPreference preference = findPreference("mini_shuffle_button_visibility");
        if (preference == null) {
            return;
        }

        preference.setChecked(Preferences.showShuffleInsteadOfHeart());
        preference.setOnPreferenceChangeListener((pref, newValue) -> {
            if (newValue instanceof Boolean) {
                Preferences.setShuffleInsteadOfHeart((Boolean) newValue);
            }
            return true;
        });
    }

    private void actionAutoDownloadLyrics() {
        SwitchPreference preference = findPreference("auto_download_lyrics");
        if (preference == null) {
            return;
        }

        preference.setChecked(Preferences.isAutoDownloadLyricsEnabled());
        preference.setOnPreferenceChangeListener((pref, newValue) -> {
            if (newValue instanceof Boolean) {
                Preferences.setAutoDownloadLyricsEnabled((Boolean) newValue);
            }
            return true;
        });
    }

    private void scheduleScanStatusPoll() {
        scanStatusHandler.removeCallbacksAndMessages(null);
        coverArtStatsHandler.removeCallbacksAndMessages(null);
        scanStatusHandler.postDelayed(this::getScanStatus, SCAN_STATUS_POLL_INTERVAL_MS);
    }

    private void getScanStatus() {
        settingViewModel.getScanStatus(new ScanCallback() {
            @Override
            public void onError(Exception exception) {
                if (getView() == null) return;
                findPreference("scan_library").setSummary(exception.getMessage());
            }

            @Override
            public void onSuccess(boolean isScanning, long count) {
                if (getView() == null) return;
                findPreference("scan_library").setSummary(getString(R.string.settings_scan_result, count));
                if (isScanning) scheduleScanStatusPoll();
            }
        });
    }

    private void actionShortcutsRecentPlaylists() {
        Preference preference = findPreference(Preferences.SHORTCUTS_RECENT_PLAYLISTS);
        if (preference == null) return;
        preference.setOnPreferenceChangeListener((pref, newValue) -> {
            if (newValue instanceof Boolean) AppShortcuts.publish(requireContext(), (Boolean) newValue);
            return true;
        });
    }

    private void actionShortcutsManage() {
        Preference preference = findPreference("shortcuts_manage");
        if (preference == null) return;
        Runnable showPinned = () -> {
            List<String> names = new ArrayList<>();
            for (Preferences.ShortcutItem item : Preferences.getPinnedShortcuts()) names.add(item.getName());
            preference.setSummary(names.isEmpty()
                    ? getString(R.string.settings_shortcuts_manage_empty) : TextUtils.join(", ", names));
        };
        showPinned.run();
        preference.setOnPreferenceClickListener(pref -> {
            AppShortcutDialogs.manage(requireActivity(), showPinned);
            return true;
        });
    }

    private void actionKeepScreenOn() {
        findPreference("always_on_display").setOnPreferenceChangeListener((preference, newValue) -> {
            if (newValue instanceof Boolean) {
                if ((Boolean) newValue) {
                    activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            }
            return true;
        });
    }

    private final ServiceConnection serviceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            mediaServiceBinder = (MediaService.LocalBinder) service;
            isServiceBound = true;
            if (pendingEqualizerReload) {
                mediaServiceBinder.reloadEqualizer();
                pendingEqualizerReload = false;
            }
            checkEqualizerBands();
            applyAccordionState();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mediaServiceBinder = null;
            isServiceBound = false;
        }
    };

    private void bindMediaService() {
        Intent intent = new Intent(requireActivity(), MediaService.class);
        intent.setAction(MediaService.ACTION_BIND_EQUALIZER);
        requireActivity().bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
        isServiceBound = true;
    }

    private void checkEqualizerBands() {
        if (mediaServiceBinder != null) {
            EqualizerManager eqManager = mediaServiceBinder.getEqualizerManager();
            short numBands = eqManager.getNumberOfBands();
            Preference appEqualizer = findPreference("app_equalizer");
            if (appEqualizer != null) {
                appEqualizer.setVisible(numBands > 0);
            }
        }
    }

    private void actionReplayGainPreamp() {
        SeekBarPreference preampPref = findPreference("replay_gain_preamp");
        if (preampPref == null) return;

        // Seed the widget with the currently persisted value so it shows the
        // correct position when the settings screen opens.
        preampPref.setValue((int) Preferences.getLoudnessPreamp());

        preampPref.setOnPreferenceChangeListener((preference, newValue) -> {
            if (!(newValue instanceof Integer)) return true;

            int dB = (Integer) newValue;
            Preferences.setLoudnessPreamp((float) dB);

            // Immediately re-apply gain to whatever is playing so the user can
            // hear the effect without restarting playback.
            if (isServiceBound && mediaServiceBinder != null) {
                com.eddyizm.tempus.util.ReplayGainUtil.reapplyCurrentTrackGain(
                        mediaServiceBinder.getPlayer());
            }

            return true;
        });
    }

    private void actionEqualizerSelector() {
        final ListPreference selectedEqualizer = findPreference("selected_equalizer");
        if (selectedEqualizer != null) {
            selectedEqualizer.setSummary(selectedEqualizer.getEntry());
            selectedEqualizer.setOnPreferenceChangeListener(
                    (preference, newValue) -> {
                        String newValStr = (String) newValue;
                        int idx = selectedEqualizer.findIndexOfValue(newValStr);
                        CharSequence newEntry = "";
                        if (idx >= 0 && selectedEqualizer.getEntries() != null) {
                            newEntry = selectedEqualizer.getEntries()[idx];
                        }
                        selectedEqualizer.setSummary(newEntry);
                        Preferences.setSelectedEqualizer(newValStr);

                        checkSystemEqualizer();

                        if (mediaServiceBinder != null) {
                            mediaServiceBinder.reloadEqualizer();
                        } else {
                            pendingEqualizerReload = true;
                        }
                        return true;
                    });
        }
    }

    private void actionParametricEqImport() {
        Preference importPref = findPreference("parametric_eq_import");
        if (importPref == null) return;

        String text = Preferences.getParametricEqProfile();
        ParametricProfile profile = text != null ? ParametricProfile.parse(text) : null;
        if (profile != null) {
            double preampDb = profile.getPreampDb();
            importPref.setSummary(getString(preampDb > 0
                            ? R.string.settings_parametric_eq_summary_louder
                            : R.string.settings_parametric_eq_summary,
                    Preferences.getParametricEqName(),
                    String.format(Locale.getDefault(), "%.1f", Math.abs(preampDb))));
        }

        importPref.setOnPreferenceClickListener(preference -> {
            parametricEqPickerLauncher.launch(new String[]{"text/*", "application/octet-stream"});
            return true;
        });
    }

    private void importParametricEq(Uri uri) {
        String text = readParametricEqFile(uri);
        ParametricProfile profile = text != null ? ParametricProfile.parse(text) : null;
        if (profile == null) {
            int message = text != null && ParametricProfile.isPerEarExport(text)
                    ? R.string.settings_parametric_eq_per_ear
                    : R.string.settings_parametric_eq_invalid;
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            return;
        }

        String name = displayName(uri);
        Preferences.setParametricEqProfile(profile.toText(), name);
        if (mediaServiceBinder != null) {
            mediaServiceBinder.reloadEqualizer();
        } else {
            pendingEqualizerReload = true;
        }
        actionParametricEqImport();
        Toast.makeText(requireContext(), getString(R.string.settings_parametric_eq_imported, name), Toast.LENGTH_SHORT).show();
    }

    private String readParametricEqFile(Uri uri) {
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) return null;
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1 && bytes.size() <= PARAMETRIC_EQ_MAX_BYTES) {
                bytes.write(buffer, 0, read);
            }
            return bytes.size() <= PARAMETRIC_EQ_MAX_BYTES
                    ? new String(bytes.toByteArray(), StandardCharsets.UTF_8)
                    : null;
        } catch (IOException | SecurityException e) {
            return null;
        }
    }

    private String displayName(Uri uri) {
        String name = DocumentFile.fromSingleUri(requireContext(), uri).getName();
        if (name == null) name = uri.getLastPathSegment();
        if (name == null) name = "AutoEq";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private void actionBuiltinEqualizer() {
        Preference appEqualizer = findPreference("builtin_equalizer");
        if (appEqualizer != null) {
            appEqualizer.setOnPreferenceClickListener(preference -> {
                NavController navController = NavHostFragment.findNavController(this);
                NavOptions navOptions = new NavOptions.Builder()
                        .setLaunchSingleTop(true)
                        .setPopUpTo(R.id.equalizerFragment, true)
                        .build();
                activity.setBottomNavigationBarVisibility(true);
                activity.setBottomSheetVisibility(true);
                navController.navigate(R.id.equalizerFragment, null, navOptions);
                return true;
            });
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        if (isServiceBound) {
            requireActivity().unbindService(serviceConnection);
            isServiceBound = false;
            mediaServiceBinder = null;
        }
    }
}
