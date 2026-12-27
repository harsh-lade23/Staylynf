package com.nuvi.staylynf.core.auth

/**
 * Firebase Auth + session & role manager module.
 * Provides Firebase ID tokens to :core:network for Cloudflare Worker JWKS verification.
 */
interface AuthTokenProvider {
    suspend fun getIdToken(forceRefresh: Boolean = false): String?
}
