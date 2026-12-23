package com.velora.core.domain.model

/**
 * What the app knows about who is using it.
 *
 * The root composable renders on this: a splash while [Loading], the welcome
 * and sign-in flow when [SignedOut], the profile picker or the app itself when
 * [SignedIn]. [BackendNotConfigured] is the honest state for a build that has
 * no Supabase project yet — Velora never fakes a signed-in user.
 */
sealed interface AuthState {

    /** Restoring a persisted session. */
    data object Loading : AuthState

    /** No Supabase URL/anon key in `local.properties`. */
    data object BackendNotConfigured : AuthState

    /** Backend configured, nobody signed in. */
    data object SignedOut : AuthState

    /** A user is signed in. */
    data class SignedIn(val user: AuthUser) : AuthState
}
