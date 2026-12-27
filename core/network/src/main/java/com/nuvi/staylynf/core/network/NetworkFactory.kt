package com.nuvi.staylynf.core.network

import com.nuvi.staylynf.core.auth.AuthTokenProvider
import com.nuvi.staylynf.core.network.interceptor.AuthInterceptor
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkFactory {

    val defaultJson: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun createOkHttpClient(
        tokenProvider: AuthTokenProvider,
        isDebug: Boolean = false,
        devUserIdProvider: () -> String? = { null },
        devRoleProvider: () -> String? = { null },
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(
                AuthInterceptor(
                    tokenProvider = tokenProvider,
                    devUserIdProvider = devUserIdProvider,
                    devRoleProvider = devRoleProvider,
                ),
            )

        if (isDebug) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                },
            )
        }

        return builder.build()
    }

    fun createApiService(
        baseUrl: String,
        okHttpClient: OkHttpClient,
        json: Json = defaultJson,
    ): StayLynfApiService {
        val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalizedUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(StayLynfApiService::class.java)
    }
}
