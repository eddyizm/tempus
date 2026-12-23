package com.eddyizm.tempus.provider;

import android.content.ContentProvider;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorSpace;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.Base64;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.eddyizm.tempus.BuildConfig;
import com.eddyizm.tempus.glide.CustomGlideRequest;
import com.eddyizm.tempus.repository.CoverArtCacheManager;
import com.eddyizm.tempus.subsonic.utils.CacheUtil;
import com.eddyizm.tempus.util.Preferences;
import com.eddyizm.tempus.util.RadioCoverArtDownloader;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public class AlbumArtContentProvider extends ContentProvider {
    public static final String AUTHORITY = BuildConfig.APPLICATION_ID + ".albumart.provider";
    public static final String ALBUM_ART = "albumArt";
    static final String SRGB_TEMP_PREFIX = "album-art-srgb-";

    private static final String TAG = "AlbumArtContentProvider";
    private static final UriMatcher uriMatcher = new UriMatcher(UriMatcher.NO_MATCH);

    static {
        uriMatcher.addURI(AUTHORITY, "albumArt/*", 1);
    }

    public static Uri contentUri(String artworkId) {
        return new Uri.Builder()
                .scheme(ContentResolver.SCHEME_CONTENT)
                .authority(AUTHORITY)
                .appendPath(ALBUM_ART)
                .appendPath(artworkId)
                .build();
    }

    @Nullable
    @Override
    public ParcelFileDescriptor openFile(@NonNull Uri uri, @NonNull String mode) throws FileNotFoundException {
        Context context = getContext();
        if (context == null) {
            throw new FileNotFoundException("Context is null");
        }
        String albumId = uri.getLastPathSegment();
        if (albumId == null) {
            throw new FileNotFoundException("No album ID in URI: " + uri);
        }

        File file = null;
        if (albumId.startsWith("rl_")) {
            File localFile = RadioCoverArtDownloader.getLocalCoverFile(albumId.substring("rl_".length()));
            if (localFile == null) {
                throw new FileNotFoundException("Bad cover id");
            }
            if (localFile.exists()) {
                file = localFile;
            }
        } else {
            if (!albumId.startsWith("ir_") && Preferences.isExperimentalCoverArtCacheEnabled()) {
                String serverId = Preferences.getServerId();
                if (serverId != null) {
                    file = CoverArtCacheManager.getInstance(context).resolveLocalFile(
                            serverId,
                            null,
                            null,
                            albumId,
                            Preferences.getImageSize(),
                            Preferences.isDataSavingMode() || !CacheUtil.isConnected());
                }
            }

            if (file == null) {
                Object artworkModel;
                if (albumId.startsWith("ir_")) {
                    String encodedUrl = albumId.substring("ir_".length());
                    String decodedUrl;
                    try {
                        decodedUrl = new String(Base64.decode(encodedUrl, Base64.URL_SAFE | Base64.NO_WRAP));
                    } catch (IllegalArgumentException e) {
                        throw new FileNotFoundException("Bad cover url");
                    }
                    Uri artworkUri = Uri.parse(decodedUrl);
                    String scheme = artworkUri.getScheme();
                    if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
                        throw new FileNotFoundException("Only web cover images allowed");
                    }
                    artworkModel = decodedUrl;
                } else {
                    artworkModel = CustomGlideRequest.createModel(albumId, Preferences.getImageSize());
                }

                try {
                    var fileRequest = Glide.with(context)
                            .asFile()
                            .load(artworkModel)
                            .diskCacheStrategy(DiskCacheStrategy.DATA);
                    if (Preferences.isDataSavingMode()) {
                        fileRequest = fileRequest.onlyRetrieveFromCache(true);
                    }
                    file = fileRequest.submit().get();
                } catch (Exception e) {
                    throw new FileNotFoundException("Failed to load image for " + uri + ": " + e.getMessage());
                }
            }
        }

        if (file == null || !file.exists()) {
            throw new FileNotFoundException("Artwork file not found for: " + uri);
        }

        // ImageDecoder can return a null ColorSpace for some ICC profiles. SystemUI
        // cannot scale that bitmap, so only this case needs an sRGB copy.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasNullColorSpace(context, file)) {
            File srgbFile = createSrgbCopy(context, file);
            try {
                return ParcelFileDescriptor.open(
                        srgbFile,
                        ParcelFileDescriptor.MODE_READ_ONLY,
                        new Handler(Looper.getMainLooper()),
                        error -> deleteTemporaryFile(srgbFile)
                );
            } catch (IOException e) {
                deleteTemporaryFile(srgbFile);
                FileNotFoundException failure = new FileNotFoundException(
                        "Failed to open normalized artwork for " + uri
                );
                failure.initCause(e);
                throw failure;
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private boolean hasNullColorSpace(Context context, File file) {
        Bitmap bitmap = null;
        try {
            bitmap = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(context.getContentResolver(), Uri.fromFile(file))
            );
            return bitmap.getColorSpace() == null;
        } catch (IllegalArgumentException e) {
            return true;
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Unable to inspect artwork color space for " + file, e);
            return false;
        } finally {
            if (bitmap != null && bitmap.getConfig() != Bitmap.Config.HARDWARE) {
                bitmap.recycle();
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private File createSrgbCopy(Context context, File file) throws FileNotFoundException {
        File copy = null;
        Bitmap source = null;
        Bitmap bitmap = null;
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            source = BitmapFactory.decodeFile(file.getAbsolutePath(), options);
            if (source == null) {
                throw new IOException("Unable to decode artwork");
            }
            bitmap = Bitmap.createBitmap(
                    source.getWidth(),
                    source.getHeight(),
                    Bitmap.Config.ARGB_8888,
                    source.hasAlpha(),
                    ColorSpace.get(ColorSpace.Named.SRGB)
            );
            bitmap.setDensity(source.getDensity());
            new Canvas(bitmap).drawBitmap(source, 0, 0, null);
            copy = File.createTempFile(SRGB_TEMP_PREFIX, ".png", context.getCacheDir());
            try (FileOutputStream stream = new FileOutputStream(copy)) {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                    throw new IOException("Unable to encode artwork as PNG");
                }
            }
            return copy;
        } catch (IOException | RuntimeException e) {
            if (copy != null) {
                deleteTemporaryFile(copy);
            }
            FileNotFoundException failure = new FileNotFoundException(
                    "Failed to normalize artwork color space for " + file
            );
            failure.initCause(e);
            throw failure;
        } finally {
            if (bitmap != null) {
                bitmap.recycle();
            }
            if (source != null) {
                source.recycle();
            }
        }
    }

    private void deleteTemporaryFile(File file) {
        if (!file.delete() && file.exists()) {
            Log.w(TAG, "Unable to delete temporary artwork " + file);
        }
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Nullable
    @Override
    public Cursor query(@NonNull Uri uri, @Nullable String[] strings, @Nullable String s, @Nullable String[] strings1, @Nullable String s1) {
        return null;
    }

    @Nullable
    @Override
    public String getType(@NonNull Uri uri) {
        return "";
    }

    @Nullable
    @Override
    public Uri insert(@NonNull Uri uri, @Nullable ContentValues contentValues) {
        return null;
    }

    @Override
    public int delete(@NonNull Uri uri, @Nullable String s, @Nullable String[] strings) {
        return 0;
    }

    @Override
    public int update(@NonNull Uri uri, @Nullable ContentValues contentValues, @Nullable String s, @Nullable String[] strings) {
        return 0;
    }
}
