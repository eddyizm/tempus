package com.eddyizm.tempus.glide

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IPv6StringLoaderTest {

    private fun buildResponse(cacheControlHeader: String?): Response {
        val builder = Response.Builder()
            .request(Request.Builder().url("https://example.com/rest/getCoverArt?id=1").build())
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(ByteArray(0).toResponseBody())
        if (cacheControlHeader != null) {
            builder.header("Cache-Control", cacheControlHeader)
        }
        return builder.build()
    }

    @Test
    fun shouldStoreResponse_returnsFalseForNoStoreHeader() {
        assertFalse(IPv6StringLoader.shouldStoreResponse(buildResponse("no-store")))
        assertFalse(IPv6StringLoader.shouldStoreResponse(buildResponse("no-cache, no-store, must-revalidate")))
    }

    @Test
    fun shouldStoreResponse_returnsTrueWhenNoStoreAbsent() {
        assertTrue(IPv6StringLoader.shouldStoreResponse(buildResponse(null)))
        assertTrue(IPv6StringLoader.shouldStoreResponse(buildResponse("public, max-age=3600")))
        assertTrue(IPv6StringLoader.shouldStoreResponse(buildResponse("no-cache")))
    }
}
