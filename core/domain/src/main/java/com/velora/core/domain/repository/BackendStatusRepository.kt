package com.velora.core.domain.repository

/**
 * Whether this build of Velora has a Supabase project wired in.
 *
 * The catalog, sign-in, profiles and My List sync all need one. Until
 * `SUPABASE_URL` and `SUPABASE_ANON_KEY` are added to `local.properties`,
 * catalog screens show a "connect your backend" state that points at the setup
 * guide rather than pretending to have content — Velora ships no demo data.
 */
interface BackendStatusRepository {

    /** True when a project URL and anon key are present. */
    fun isConfigured(): Boolean

    /** The OAuth redirect URL configured for this build. */
    fun oauthRedirectUrl(): String

    /** Where the step-by-step setup guide lives in the repository. */
    fun setupGuidePath(): String = "docs/SUPABASE-SETUP.md"
}
