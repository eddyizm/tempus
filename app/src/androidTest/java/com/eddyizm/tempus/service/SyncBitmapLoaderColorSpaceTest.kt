package com.eddyizm.tempus.service

import android.app.Notification
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Parcel
import androidx.core.app.NotificationCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bumptech.glide.Glide
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncBitmapLoaderColorSpaceTest {
    private lateinit var targetContext: Context
    private lateinit var testContext: Context
    private lateinit var loader: SyncBitmapLoader

    @Before
    fun setUp() {
        Assume.assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        targetContext = instrumentation.targetContext.applicationContext
        testContext = instrumentation.context
        loader = SyncBitmapLoader(targetContext)
    }

    @After
    fun tearDown() {
        if (::loader.isInitialized) {
            loader.shutdown()
        }
    }

    @Test
    fun decodeBitmap_unknownColorSpace_returnsSrgbAndPreservesBitmap() {
        val bytes = readAsset(UNKNOWN_COLOR_SPACE_ARTWORK)
        val source = decode(bytes)
        assertUnknownColorSpace(source)

        val result = loader.decodeBitmap(bytes).get(5, TimeUnit.SECONDS)

        assertScalesAfterNotification(result)
        assertEquals(srgb(), result.colorSpace)
        assertBitmapEquals(source, result)
    }

    @Test
    fun loadBitmap_unknownColorSpace_returnsSrgbAndPreservesBitmap() {
        val bytes = readAsset(UNKNOWN_COLOR_SPACE_ARTWORK)
        val file = writeToCache(bytes, "unknown-color-space")
        // Glide 4.16 already color-converts this ICC profile while decoding. Use its
        // output as the reference so this test isolates the loader's normalization.
        val source = Glide.with(targetContext).asBitmap().load(file).submit(512, 512).get()
        assertUnknownColorSpace(source)

        try {
            val result = loader.loadBitmap(Uri.fromFile(file)).get(10, TimeUnit.SECONDS)

            assertScalesAfterNotification(result)
            assertEquals(srgb(), result.colorSpace)
            assertBitmapEquals(source, result)
        } finally {
            file.delete()
        }
    }

    @Test
    fun decodeBitmap_existingColorSpace_preservesBitmap() {
        val bytes = createSrgbPng()
        val source = decode(bytes)
        assertEquals(srgb(), source.colorSpace)

        val result = loader.decodeBitmap(bytes).get(5, TimeUnit.SECONDS)

        assertScalesAfterNotification(result)
        assertEquals(source.colorSpace, result.colorSpace)
        assertBitmapEquals(source, result)
    }

    @Test
    fun loadBitmap_existingColorSpace_preservesBitmap() {
        val bytes = createSrgbPng()
        val source = decode(bytes)
        assertEquals(srgb(), source.colorSpace)
        val file = writeToCache(bytes, "existing-color-space")

        try {
            val result = loader.loadBitmap(Uri.fromFile(file)).get(10, TimeUnit.SECONDS)

            assertScalesAfterNotification(result)
            assertEquals(source.colorSpace, result.colorSpace)
            assertBitmapEquals(source, result)
        } finally {
            file.delete()
        }
    }

    private fun assertUnknownColorSpace(bitmap: Bitmap) {
        val colorSpace = bitmap.colorSpace
        assertTrue(
            "The fixture must reproduce a null or unknown color space, but was $colorSpace",
            colorSpace == null || colorSpace.id == ColorSpace.MIN_ID,
        )
    }

    private fun assertScalesAfterNotification(bitmap: Bitmap) {
        val notification = NotificationCompat.Builder(targetContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setLargeIcon(bitmap)
            .build()
        val builtColorSpace = extractLargeIcon(notification).colorSpace
        val parcel = Parcel.obtain()
        try {
            notification.writeToParcel(parcel, 0)
            parcel.setDataPosition(0)
            val restoredNotification = Notification.CREATOR.createFromParcel(parcel)
            val restored = extractLargeIcon(restoredNotification)
            val scaled = try {
                Bitmap.createScaledBitmap(
                    restored,
                    maxOf(1, restored.width / 2),
                    maxOf(1, restored.height / 2),
                    true,
                )
            } catch (error: IllegalArgumentException) {
                val failure = AssertionError(
                    "Scaling after notification parcel failed with builtColorSpace=$builtColorSpace, " +
                        "restoredColorSpace=${restored.colorSpace} " +
                        "(${restored.colorSpace?.javaClass?.name})",
                )
                failure.initCause(error)
                throw failure
            }
            assertEquals(
                "builtColorSpace=$builtColorSpace, restoredColorSpace=${restored.colorSpace}",
                srgb(),
                scaled.colorSpace,
            )
        } finally {
            parcel.recycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun extractLargeIcon(notification: Notification): Bitmap {
        notification.largeIcon?.let { return it }
        val extra = notification.extras.getParcelable<android.os.Parcelable>(
            Notification.EXTRA_LARGE_ICON,
        )
        if (extra is Bitmap) {
            return extra
        }
        val icon = notification.getLargeIcon()
            ?: throw AssertionError("Notification has no large icon")
        val drawable = icon.loadDrawable(targetContext)
        if (drawable is BitmapDrawable) {
            return drawable.bitmap
        }
        throw AssertionError(
            "Large icon has no bitmap (type=${icon.type}, " +
                "drawable=${drawable?.javaClass?.name}, extra=${extra?.javaClass?.name})",
        )
    }

    private fun assertBitmapEquals(expected: Bitmap, actual: Bitmap) {
        assertEquals(expected.width, actual.width)
        assertEquals(expected.height, actual.height)
        assertEquals(expected.hasAlpha(), actual.hasAlpha())
        assertEquals(expected.density, actual.density)

        val expectedPixels = IntArray(expected.width * expected.height)
        val actualPixels = IntArray(actual.width * actual.height)
        expected.getPixels(
            expectedPixels,
            0,
            expected.width,
            0,
            0,
            expected.width,
            expected.height,
        )
        actual.getPixels(
            actualPixels,
            0,
            actual.width,
            0,
            0,
            actual.width,
            actual.height,
        )
        assertArrayEquals(expectedPixels, actualPixels)
    }

    private fun createSrgbPng(): ByteArray {
        val size = 512
        val pixels = IntArray(size * size) { index ->
            val x = index % size
            val y = index / size
            when {
                x < size / 2 && y < size / 2 -> Color.RED
                x >= size / 2 && y < size / 2 -> Color.GREEN
                x < size / 2 -> Color.BLUE
                else -> Color.WHITE
            }
        }
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888, false)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        val stream = ByteArrayOutputStream()
        assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        return stream.toByteArray()
    }

    private fun decode(bytes: ByteArray): Bitmap {
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw AssertionError("Unable to decode test artwork")
    }

    private fun readAsset(name: String): ByteArray {
        return testContext.assets.open(name).use { it.readBytes() }
    }

    private fun writeToCache(bytes: ByteArray, prefix: String): File {
        val file = File(targetContext.cacheDir, "$prefix-${System.nanoTime()}.img")
        file.writeBytes(bytes)
        return file
    }

    private fun srgb(): ColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)

    companion object {
        private const val UNKNOWN_COLOR_SPACE_ARTWORK = "artwork/null-color-space.jpg"
        private const val CHANNEL_ID = "bitmap-color-space-test"
    }
}
