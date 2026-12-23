package com.velora.core.network.supabase

import com.velora.core.network.BuildConfig

/**
 * Where the Supabase project details come from, and whether they are present.
 *
 * The values are injected at build time from `local.properties` (which is
 * git-ignored):
 *
 * ```
 * SUPABASE_URL=https://xxxxxxxx.supabase.co
 * SUPABASE_ANON_KEY=eyJhbGciOi...
 * ```
 *
 * The anon key is a *publishable* key — it is safe to ship in the app because
 * every table is protected by Row Level Security. The service-role key and the
 * TMDB key never leave the Supabase Edge Functions.
 */
data class SupabaseConfig(
    val url: String,
    val anonKey: String,
    val redirectUrl: String,
) {

    /** True when a real project URL and anon key are configured. */
    val isConfigured: Boolean
        get() = url.isNotBlank() &&
            anonKey.isNotBlank() &&
            !url.contains("placeholder", ignoreCase = true) &&
            url.startsWith("https://")

    /** `{url}/auth/v1/` */
    val authBaseUrl: String get() = url.trimEnd('/') + "/auth/v1/"

    /** `{url}/rest/v1/` */
    val restBaseUrl: String get() = url.trimEnd('/') + "/rest/v1/"

    /** `{url}/functions/v1/` */
    val functionsBaseUrl: String get() = url.trimEnd('/') + "/functions/v1/"

    /** `{url}/auth/v1/authorize?provider=…&redirect_to=…` for OAuth sign-in. */
    fun authorizeUrl(provider: String): String =
        url.trimEnd('/') +
            "/auth/v1/authorize?provider=$provider&redirect_to=" +
            java.net.URLEncoder.encode(redirectUrl, "UTF-8")

    companion object {
        /** Deep link Supabase redirects back to after Google sign-in. */
        const val DEFAULT_REDIRECT_URL = "velora://login-callback"

        /** Reads the build-time configuration. */
        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            url = BuildConfig.SUPABASE_URL,
            anonKey = BuildConfig.SUPABASE_ANON_KEY,
            redirectUrl = DEFAULT_REDIRECT_URL,
        )
    }
}

/**
 * Holds the signed-in user's access token for the HTTP layer.
 *
 * The interceptor attaches it to PostgREST and Edge Function calls so RLS sees
 * the real user. Tokens themselves are persisted by the data layer; this is
 * only the in-memory copy the network layer needs, which keeps the module
 * graph acyclic.
 */
interface AccessTokenProvider {
    /** Current access token, or null when signed out. */
    fun accessToken(): String?
}

/** Simple in-memory implementation, written to by the auth repository. */
class InMemoryAccessTokenProvider : AccessTokenProvider {

    @Volatile
    private var token: String? = null

    override fun accessToken(): String? = token

    fun update(accessToken: String?) {
        token = accessToken
    }
}

/**
 * Thrown by remote data sources when the app has no Supabase project yet.
 * Repositories translate it into a `backend_not_configured` error.
 */
class BackendNotConfiguredException :
    IllegalStateException("Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties.")
