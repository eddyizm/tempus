package com.eddyizm.tempus.util

import com.eddyizm.tempus.model.ServerContext
import okhttp3.Credentials

object BasicAuthHeaderSource : HeaderSource {
    override fun getHeaders(server: ServerContext): Map<String, String>? {
        if (!server.basicAuth) return null
        val useProxyLogin = !server.proxyUsername.isNullOrBlank()
        val username = if (useProxyLogin) server.proxyUsername else server.username
        val password = if (useProxyLogin) server.proxyPassword else server.password
        if (username.isNullOrBlank()) return null
        return mapOf("Authorization" to Credentials.basic(username, password.orEmpty(), Charsets.UTF_8))
    }
}
