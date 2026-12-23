package com.eddyizm.tempus.provider

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.eddyizm.tempus.util.Preferences
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumArtContentProviderColorSpaceTest {
    private lateinit var targetContext: Context
    private lateinit var testContext: Context
    private lateinit var server: ServerSocket
    private lateinit var serverThread: Thread
    private val routes = ConcurrentHashMap<String, ByteArray>()
    private var previousDataSavingMode = false

    @Before
    fun setUp() {
        Assume.assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        targetContext = instrumentation.targetContext.applicationContext
        testContext = instrumentation.context
        previousDataSavingMode = Preferences.isDataSavingMode()
        Preferences.setDataSavingMode(false)
        server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        serverThread = thread(isDaemon = true, name = "artwork-color-space-test-server") {
            serveRequests()
        }
    }

    @After
    fun tearDown() {
        if (::server.isInitialized) {
            server.close()
        }
        if (::serverThread.isInitialized) {
            serverThread.join(5_000)
        }
        if (::targetContext.isInitialized) {
            Preferences.setDataSavingMode(previousDataSavingMode)
        }
    }

    @Test
    fun nullColorSpace_artworkCanBeDecodedAndScaled() {
        val uri = artworkUri("/unknown.jpg", readAsset(UNKNOWN_COLOR_SPACE_ARTWORK))

        val bitmap = ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(targetContext.contentResolver, uri),
        )
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            maxOf(1, bitmap.width / 2),
            maxOf(1, bitmap.height / 2),
            true,
        )

        assertEquals(srgb(), bitmap.colorSpace)
        assertEquals(srgb(), scaled.colorSpace)
    }

    @Test
    fun nullColorSpace_iconCanBeLoadedAndScaled() {
        val uri = artworkUri("/unknown.jpg", readAsset(UNKNOWN_COLOR_SPACE_ARTWORK))

        val drawable = Icon.createWithContentUri(uri).loadDrawable(targetContext)
        val bitmap = (drawable as? BitmapDrawable)?.bitmap
            ?: throw AssertionError("Not a BitmapDrawable: ${drawable?.javaClass?.name}")
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            maxOf(1, bitmap.width / 2),
            maxOf(1, bitmap.height / 2),
            true,
        )

        assertEquals(srgb(), bitmap.colorSpace)
        assertEquals(srgb(), scaled.colorSpace)
    }

    @Test
    fun nullColorSpace_pixelsArePreserved() {
        val original = readAsset(UNKNOWN_COLOR_SPACE_ARTWORK)
        val uri = artworkUri("/unknown.jpg", original)
        val expected = BitmapFactory.decodeByteArray(original, 0, original.size)
        val returned = readBytes(uri)
        val actual = BitmapFactory.decodeByteArray(returned, 0, returned.size)

        val expectedPixels = IntArray(expected.width * expected.height)
        val actualPixels = IntArray(actual.width * actual.height)
        expected.getPixels(
            expectedPixels, 0, expected.width, 0, 0, expected.width, expected.height,
        )
        actual.getPixels(
            actualPixels, 0, actual.width, 0, 0, actual.width, actual.height,
        )
        assertArrayEquals(
            "Decoded pixels changed during sRGB conversion",
            expectedPixels,
            actualPixels,
        )
    }

    @Test
    fun validColorSpace_originalBytesAreReturnedUnchanged() {
        val bytes = createSrgbPng()
        val uri = artworkUri("/valid.png", bytes)

        val returned = readBytes(uri)

        assertArrayEquals(bytes, returned)
    }

    @Test
    fun nullColorSpace_temporaryCopyIsDeletedWhenDescriptorCloses() {
        val uri = artworkUri("/unknown.jpg", readAsset(UNKNOWN_COLOR_SPACE_ARTWORK))
        val before = temporaryFiles()
        val descriptor = targetContext.contentResolver.openFileDescriptor(uri, "r")
            ?: throw AssertionError("Provider returned no file descriptor")
        var created = emptyList<File>()
        try {
            created = temporaryFiles().filterNot(before::contains)
            assertEquals(1, created.size)
            FileInputStream(descriptor.fileDescriptor).readBytes()
        } finally {
            descriptor.close()
        }

        val deadline = SystemClock.uptimeMillis() + 5_000
        while (created.any(File::exists) && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(50)
        }
        assertTrue("Temporary artwork was not deleted: $created", created.none(File::exists))
    }

    private fun temporaryFiles(): Set<File> {
        return targetContext.cacheDir.listFiles()
            ?.filter { it.name.startsWith(AlbumArtContentProvider.SRGB_TEMP_PREFIX) }
            ?.toSet()
            ?: emptySet()
    }

    private fun readBytes(uri: Uri): ByteArray {
        val descriptor = targetContext.contentResolver.openFileDescriptor(uri, "r")
            ?: throw AssertionError("Provider returned no file descriptor")
        try {
            return FileInputStream(descriptor.fileDescriptor).readBytes()
        } finally {
            descriptor.close()
        }
    }

    private fun createSrgbPng(): ByteArray {
        val size = 64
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
        val bitmap = Bitmap.createBitmap(
            size,
            size,
            Bitmap.Config.ARGB_8888,
            false,
            srgb(),
        )
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)
        val stream = ByteArrayOutputStream()
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        bitmap.recycle()
        return stream.toByteArray()
    }

    private fun artworkUri(path: String, bytes: ByteArray): Uri {
        routes[path] = bytes
        val url = "http://127.0.0.1:${server.localPort}$path"
        val encoded = Base64.encodeToString(
            url.toByteArray(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
        )
        return AlbumArtContentProvider.contentUri("ir_$encoded")
    }

    private fun serveRequests() {
        while (!server.isClosed) {
            try {
                server.accept().use { socket -> serve(socket) }
            } catch (_: SocketException) {
                if (server.isClosed) break
            }
        }
    }

    private fun serve(socket: Socket) {
        val reader = socket.getInputStream().bufferedReader()
        val requestLine = reader.readLine() ?: return
        val path = requestLine.split(" ").getOrNull(1) ?: return
        while (true) {
            val header = reader.readLine() ?: break
            if (header.isEmpty()) break
        }
        val body = routes[path]
        val status = if (body == null) "404 Not Found" else "200 OK"
        val contentType = if (path.endsWith(".png")) "image/png" else "image/jpeg"
        val header = "HTTP/1.1 $status\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${body?.size ?: 0}\r\n" +
            "Connection: close\r\n\r\n"
        socket.getOutputStream().apply {
            write(header.toByteArray())
            if (body != null) write(body)
            flush()
        }
    }

    private fun readAsset(name: String): ByteArray {
        return testContext.assets.open(name).use { it.readBytes() }
    }

    private fun srgb(): ColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)

    companion object {
        private const val UNKNOWN_COLOR_SPACE_ARTWORK = "artwork/null-color-space.jpg"
    }
}
