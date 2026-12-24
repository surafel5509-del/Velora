package com.velora.core.network.supabase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression cover for the crash that made an unconfigured APK die on launch.
 *
 * The HTTP clients are built inside Hilt `@Provides @Singleton` methods, and
 * `Retrofit.Builder().baseUrl(...)` parses its argument immediately, throwing
 * `IllegalArgumentException: Expected URL scheme 'http' or 'https'` for anything
 * without a scheme. Hilt assembles the whole graph the moment the first
 * ViewModel is injected -- on the first frame of MainActivity -- so an empty
 * `SUPABASE_URL` killed the process before any UI appeared, and the "connect
 * your backend" state was unreachable.
 *
 * The rule these tests pin down: **every base URL this class produces must be
 * something Retrofit can parse, whatever the configuration contains.** Nothing
 * here needs Android, so it runs as a plain JVM test on every push.
 */
class SupabaseConfigTest {

    private fun config(url: String, anonKey: String = "") = SupabaseConfig(
        url = url,
        anonKey = anonKey,
        redirectUrl = SupabaseConfig.DEFAULT_REDIRECT_URL,
    )

    /** Every URL Retrofit will be handed, for a given configuration. */
    private fun SupabaseConfig.allBaseUrls() =
        listOf(authBaseUrl, restBaseUrl, functionsBaseUrl)

    private fun assertAllParseable(config: SupabaseConfig, label: String) {
        config.allBaseUrls().forEach { base ->
            assertTrue(
                "$label: '$base' must start with http:// or https://, " +
                    "otherwise Retrofit throws while Hilt is building the graph",
                base.startsWith("https://") || base.startsWith("http://"),
            )
            assertTrue("$label: '$base' must end with '/'", base.endsWith("/"))
        }
    }

    // -- the exact configuration that shipped in the CI APK --------------------

    @Test
    fun `empty url still yields parseable base urls`() {
        val c = config(url = "")
        assertFalse(c.isConfigured)
        assertAllParseable(c, "empty url")
    }

    @Test
    fun `empty url and empty key is not configured but still constructs`() {
        val c = config(url = "", anonKey = "")
        assertFalse(c.isConfigured)
        assertEquals(
            SupabaseConfig.UNCONFIGURED_BASE + "/auth/v1/",
            c.authBaseUrl,
        )
    }

    // -- every other way the value can be wrong -------------------------------

    @Test
    fun `blank url of spaces still yields parseable base urls`() {
        assertAllParseable(config(url = "   "), "blank url")
    }

    @Test
    fun `url without a scheme still yields parseable base urls`() {
        val c = config(url = "abcdefgh.supabase.co")
        assertFalse(c.isConfigured)
        assertAllParseable(c, "schemeless url")
    }

    @Test
    fun `placeholder url is not configured but still constructs`() {
        val c = config(url = "https://placeholder.supabase.co", anonKey = "")
        assertFalse(c.isConfigured)
        assertAllParseable(c, "placeholder url")
    }

    @Test
    fun `nonsense url still yields parseable base urls`() {
        assertAllParseable(config(url = "not a url at all"), "nonsense url")
        assertAllParseable(config(url = "://"), "bare separator")
    }

    @Test
    fun `empty url with a key still yields parseable base urls`() {
        val c = config(url = "", anonKey = "eyJhbGciOiJIUzI1NiJ9.fake")
        assertFalse(c.isConfigured)
        assertAllParseable(c, "url empty, key present")
    }

    // -- the working case must be unaffected ----------------------------------

    @Test
    fun `a real project url is used verbatim`() {
        val c = config(url = "https://abcdefgh.supabase.co", anonKey = "anon-key")
        assertTrue(c.isConfigured)
        assertEquals("https://abcdefgh.supabase.co/auth/v1/", c.authBaseUrl)
        assertEquals("https://abcdefgh.supabase.co/rest/v1/", c.restBaseUrl)
        assertEquals("https://abcdefgh.supabase.co/functions/v1/", c.functionsBaseUrl)
    }

    @Test
    fun `a trailing slash does not double up`() {
        val c = config(url = "https://abcdefgh.supabase.co/", anonKey = "anon-key")
        assertEquals("https://abcdefgh.supabase.co/auth/v1/", c.authBaseUrl)
    }

    @Test
    fun `authorize url is parseable even when unconfigured`() {
        val c = config(url = "")
        val authorize = c.authorizeUrl("google")
        assertTrue(authorize.startsWith("https://"))
        assertTrue(authorize.contains("provider=google"))
    }
}
