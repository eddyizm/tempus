package com.eddyizm.tempus.repository

import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import java.io.EOFException

class LoginFailureException(val reason: Reason, message: String?) : Exception(message) {

    enum class Reason { HTTP_UNAUTHORIZED, UNREADABLE_REPLY }

    companion object {
        @JvmStatic
        fun isUnreadableReply(failure: Throwable): Boolean =
            failure is JsonParseException || failure is MalformedJsonException || failure is EOFException
    }
}
