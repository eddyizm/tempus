package com.eddyizm.tempus.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import android.os.Build;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;

public final class ArtworkColorSpaceUtil {
    private ArtworkColorSpaceUtil() {
    }

    public static ParcelFileDescriptor openWithKnownColorSpace(Context context, File file) throws FileNotFoundException {
        if (Build.VERSION.SDK_INT >= 37) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            ColorSpace space = options.outColorSpace;
            if (options.outWidth > 0 && (space == null || space.getId() == ColorSpace.MIN_ID)) {
                options.inJustDecodeBounds = false;
                options.inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB);
                Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
                if (bitmap == null) throw new FileNotFoundException("Unable to decode artwork");
                File copy = null;
                try {
                    copy = File.createTempFile("artwork", ".png", context.getCacheDir());
                    try (FileOutputStream out = new FileOutputStream(copy)) {
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("PNG encode failed");
                    }
                    return ParcelFileDescriptor.open(copy, ParcelFileDescriptor.MODE_READ_ONLY);
                } catch (IOException e) {
                    throw new FileNotFoundException("Unable to convert artwork: " + e.getMessage());
                } finally {
                    if (copy != null) copy.delete();
                    bitmap.recycle();
                }
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    }
}
