package com.nuvi.staylynf.core.network.interceptor

import com.nuvi.staylynf.core.auth.AuthTokenProvider
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Attaches Firebase ID Token (`Authorization: Bearer <jwt>`) to every outbound API request.
 * In local dev mode (when `devUserId` is supplied), attaches `X-Dev-User-Id` & `X-Dev-Role` headers.
 */
class AuthInterceptor(
    private val tokenProvider: AuthTokenProvider,
    private val devUserIdProvider: () -> String? = { null },
    private val devRoleProvider: () -> String? = { null },
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val builder = original.newBuilder()
            .header("Accept", "application/json")

        val devUserId = devUserIdProvider()
        if (!devUserId.isNullOrBlank()) {
            builder.header("X-Dev-User-Id", devUserId)
            devRoleProvider()?.let { builder.header("X-Dev-Role", it) }
        } else {
            val token = runBlocking { tokenProvider.getIdToken(forceRefresh = false) }
            if (!token.isNullOrBlank()) {
                builder.header("Authorization", "Bearer $token")
            }
        }

        return chain.proceed(builder.build())
    }
}
