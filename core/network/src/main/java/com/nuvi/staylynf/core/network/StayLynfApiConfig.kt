package com.nuvi.staylynf.core.network

/**
 * Retrofit + OkHttp + Kotlinx Serialization API client targeting Cloudflare Workers REST API.
 * Will include Firebase JWT AuthInterceptor and idempotency header injection in Phase 2.
 */
object StayLynfApiConfig {
    const val IDEMPOTENCY_HEADER = "X-Client-Mutation-Id"
}
