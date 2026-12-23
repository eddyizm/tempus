# Artwork test fixtures

`null-color-space.jpg` is a synthetic 512 × 512 color pattern, not album artwork. Its size prevents Glide's `submit(512, 512)` call from scaling it during the loader test.

The file embeds the 5,556-byte ICC profile from the artwork reported in Tempus issue #1412. The ICC profile SHA-256 is `54d5afca3dda9645fdcce8ded7736ee36d43fd2853dc6b424bb774db2fb9d194`. The original user artwork is not included in this repository.

On Android 17, this fixture reproduces both relevant behaviors:

- `BitmapFactory` and Glide return `ColorSpace.Unknown (id=-1, model=RGB)`.
- `ImageDecoder` through `AlbumArtContentProvider` returns a bitmap with a null color space; `Bitmap.createScaledBitmap()` then throws `IllegalArgumentException: can't create bitmap without a color space` before the fix.

`AlbumArtContentProviderColorSpaceTest` serves the fixture from an in-test HTTP server and covers the public provider boundary, including `ImageDecoder`, `Icon.loadDrawable()`, pixel preservation, unchanged valid PNG bytes, and temporary-file cleanup. `SyncBitmapLoaderColorSpaceTest` covers the complete notification boundary: loader result → `NotificationCompat.setLargeIcon()` → notification `Parcel` → large-icon bitmap → `Bitmap.createScaledBitmap()`.

If a future Android version changes these behaviors, update the fixture or the reproduction assertion rather than weakening the regression test.
