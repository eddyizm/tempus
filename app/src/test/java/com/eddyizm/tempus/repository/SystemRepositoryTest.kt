package com.eddyizm.tempus.repository

import com.eddyizm.tempus.interfaces.SystemCallback
import com.eddyizm.tempus.subsonic.Subsonic
import com.eddyizm.tempus.subsonic.api.system.SystemClient
import com.eddyizm.tempus.subsonic.api.system.SystemService
import com.google.gson.GsonBuilder
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.SocketTimeoutException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SystemRepositoryTest {

    private class RecordingCallback : SystemCallback {
        val answered = CountDownLatch(1)
        var error: Exception? = null
        var networkFailure: Exception? = null

        override fun onSuccess(password: String?, token: String?, salt: String?) {
            answered.countDown()
        }

        override fun onError(exception: Exception) {
            error = exception
            answered.countDown()
        }

        override fun onNetworkFailure(exception: Exception) {
            networkFailure = exception
            answered.countDown()
        }
    }

    private fun reply(code: Int, body: String, mediaType: String) = Interceptor { chain ->
        Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("reply")
            .body(body.toResponseBody(mediaType.toMediaType()))
            .build()
    }

    private fun checkUserCredential(server: Interceptor): RecordingCallback {
        val systemService = Retrofit.Builder()
            .baseUrl("https://music.example.com/rest/")
            .client(OkHttpClient.Builder().addInterceptor(server).build())
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().setLenient().create()))
            .build()
            .create(SystemService::class.java)
        val systemClient = mock<SystemClient>()
        whenever(systemClient.ping()).thenReturn(systemService.ping(emptyMap()))
        val subsonic = mock<Subsonic>()
        whenever(subsonic.systemClient).thenReturn(systemClient)

        val callback = RecordingCallback()
        SystemRepository().checkUserCredential(subsonic, callback)
        assertTrue(callback.answered.await(10, TimeUnit.SECONDS))
        return callback
    }

    private fun reasonOf(failure: Exception?): LoginFailureException.Reason? =
        (failure as? LoginFailureException)?.reason

    @Test
    fun http401WithNoBodyIsUnauthorized() {
        val callback = checkUserCredential(reply(401, "", "text/plain"))

        assertEquals(LoginFailureException.Reason.HTTP_UNAUTHORIZED, reasonOf(callback.error))
    }

    @Test
    fun otherHttpCodesKeepAPlainExceptionWithTheCode() {
        val callback = checkUserCredential(reply(403, "", "text/plain"))

        assertEquals(Exception::class.java, callback.error?.javaClass)
        assertEquals("403", callback.error?.message)
    }

    @Test
    fun htmlReplyIsUnreadable() {
        val callback = checkUserCredential(
            reply(200, "<!DOCTYPE html>\n<html><head><title>Sign in</title></head><body></body></html>", "text/html")
        )

        assertEquals(LoginFailureException.Reason.UNREADABLE_REPLY, reasonOf(callback.error))
    }

    @Test
    fun socketTimeoutIsNetworkFailure() {
        val callback = checkUserCredential { throw SocketTimeoutException("timeout") }

        assertEquals("timeout", callback.networkFailure?.message)
        assertNull(callback.error)
    }
}
