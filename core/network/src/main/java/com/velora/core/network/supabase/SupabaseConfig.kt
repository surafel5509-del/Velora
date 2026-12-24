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
            hasHttpScheme

    private val hasHttpScheme: Boolean
        get() = url.startsWith("https://") || url.startsWith("http://")

    /**
     * A base URL that is always safe to hand to Retrofit.
     *
     * Retrofit parses its base URL eagerly and throws
     * `IllegalArgumentException: Expected URL scheme 'http' or 'https'` for
     * anything else -- including the empty string, which is what a build with
     * no Supabase project has. Because Hilt constructs every `@Singleton` while
     * it assembles the graph, that throw used to kill the app on launch, before
     * the "connect your backend" screen could ever be shown. `isConfigured` was
     * already false and every repository already refused to make a call, but
     * the graph never finished building, so none of that was reachable.
     *
     * So when there is no usable project, the clients are built against a
     * syntactically valid host that is never contacted: every call site checks
     * [isConfigured] first and returns `backend_not_configured`.
     */
    private val safeBase: String
        get() = if (isConfigured || (url.isNotBlank() && hasHttpScheme)) {
            url.trimEnd('/')
        } else {
            UNCONFIGURED_BASE
        }

    /** `{url}/auth/v1/` */
    val authBaseUrl: String get() = safeBase + "/auth/v1/"

    /** `{url}/rest/v1/` */
    val restBaseUrl: String get() = safeBase + "/rest/v1/"

    /** `{url}/functions/v1/` */
    val functionsBaseUrl: String get() = safeBase + "/functions/v1/"

    /** `{url}/auth/v1/authorize?provider=…&redirect_to=…` for OAuth sign-in. */
    fun authorizeUrl(provider: String): String =
        safeBase +
            "/auth/v1/authorize?provider=$provider&redirect_to=" +
            java.net.URLEncoder.encode(redirectUrl, "UTF-8")

    companion object {
        /** Deep link Supabase redirects back to after Google sign-in. */
        const val DEFAULT_REDIRECT_URL = "velora://login-callback"

        /**
         * Reserved-by-RFC-2606 style host used only so the HTTP clients can be
         * constructed when no project is configured. `.invalid` can never
         * resolve, and nothing is ever sent to it.
         */
        const val UNCONFIGURED_BASE = "https://unconfigured.velora.invalid"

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
