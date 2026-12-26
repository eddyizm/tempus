package com.eddyizm.tempus.util

import com.eddyizm.tempus.R
import com.eddyizm.tempus.repository.LoginFailureException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoginFailureMessagesTest {

    private val httpsAddress = "https://music.example.com"
    private val httpAddress = "http://192.168.1.5:4533"
    private val unauthorized = LoginFailureException(LoginFailureException.Reason.HTTP_UNAUTHORIZED, "401")
    private val unreadableReply =
        LoginFailureException(LoginFailureException.Reason.UNREADABLE_REPLY, "Expected BEGIN_OBJECT but was STRING")

    @Test
    fun http401WithBasicAuthOffPointsToTheBasicAuthSwitch() {
        assertEquals(
            R.string.la_server_toast_unauthorized_basic_auth_off,
            LoginFailureMessages.forFailure(unauthorized, isBasicAuth = false, pingedAddress = httpsAddress)
        )
    }

    @Test
    fun http401WithBasicAuthOnOverHttpsPointsToTheProxyLogin() {
        assertEquals(
            R.string.la_server_toast_unauthorized_basic_auth_on,
            LoginFailureMessages.forFailure(unauthorized, isBasicAuth = true, pingedAddress = httpsAddress)
        )
    }

    @Test
    fun http401WithBasicAuthOnOverHttpSaysBasicAuthWasNotSent() {
        assertEquals(
            R.string.la_server_toast_unauthorized_basic_auth_not_sent,
            LoginFailureMessages.forFailure(unauthorized, isBasicAuth = true, pingedAddress = httpAddress)
        )
    }

    @Test
    fun anUnreadableReplyHasItsOwnMessage() {
        assertEquals(
            R.string.la_server_toast_unreadable_reply,
            LoginFailureMessages.forFailure(unreadableReply, isBasicAuth = true, pingedAddress = httpsAddress)
        )
    }

    @Test
    fun aSubsonicErrorHasNoMessage() {
        val failure = Exception("40 - Wrong username or password")
        assertNull(LoginFailureMessages.forFailure(failure, isBasicAuth = true, pingedAddress = httpsAddress))
    }
}
