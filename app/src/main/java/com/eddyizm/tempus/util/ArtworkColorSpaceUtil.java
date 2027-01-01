package com.eddyizm.tempus.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import androidx.annotation.RequiresApi;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public final class ArtworkColorSpaceUtil {
    private ArtworkColorSpaceUtil() {
    }

    /**
     * Opens the original artwork, or a temporary sRGB copy on Android 17+ when its
     * color space is null or unknown. Inspection reads only the image bounds. The
     * copy is deleted immediately after opening; the read-only descriptor remains valid.
     *
     * @throws FileNotFoundException if decoding, conversion, or opening fails
     */
    public static ParcelFileDescriptor openWithKnownColorSpace(Context context, File file)
            throws FileNotFoundException {
        if (Build.VERSION.SDK_INT >= 37 && requiresSrgbCopy(file)) {
            return openSrgbCopy(context, file);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @RequiresApi(37)
    private static boolean requiresSrgbCopy(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        ColorSpace space = options.outColorSpace;
        return options.outWidth > 0 && (space == null || space.getId() == ColorSpace.MIN_ID);
    }

    @RequiresApi(37)
    private static ParcelFileDescriptor openSrgbCopy(Context context, File file) throws FileNotFoundException {
        Bitmap bitmap = decodeSrgbBitmap(file);
        File copy = null;
        try {
            copy = File.createTempFile("artwork", ".png", context.getCacheDir());
            writePng(copy, bitmap);
            return ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY);
        } catch (IOException e) {
            throw new FileNotFoundException("Unable to convert artwork: " + e.getMessage());
        } finally {
            if (copy != null) copy.delete();
            bitmap.recycle();
        }
    }

    @RequiresApi(26)
    private static Bitmap decodeSrgbBitmap(File file) throws FileNotFoundException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        if (bitmap == null) {
            throw new FileNotFoundException("Unable to decode artwork");
        }
        return bitmap;
    }

    private static void writePng(File copy, Bitmap bitmap) throws IOException {
        try (FileOutputStream out = new FileOutputStream(copy)) {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw new IOException("PNG encode failed");
            }
        }
    }
}
