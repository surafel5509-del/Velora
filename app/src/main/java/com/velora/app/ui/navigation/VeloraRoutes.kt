package com.velora.app.ui.navigation

/**
 * Navigation destinations for the Velora app shell.
 *
 * The shell starts at the auth gate; once a user is signed in and has chosen a
 * profile they land on the five bottom-bar tabs. Details and the player are
 * pushed on top of them.
 */
object VeloraRoutes {

    // -- auth + onboarding ---------------------------------------------------
    const val ONBOARDING = "onboarding"
    const val AUTH = "auth"
    const val PROFILES = "profiles"
    const val SETUP = "setup"

    // -- bottom-bar tabs -----------------------------------------------------
    const val HOME = "home"
    const val SEARCH = "search"
    const val DOWNLOADS = "downloads"
    const val MY_LIST = "my_list"
    const val SETTINGS = "settings"

    // -- pushed screens ------------------------------------------------------
    const val DETAILS = "details/{mediaId}"
    const val NOTIFICATIONS = "notifications"
    const val PLAYER = "player/{mediaId}?season={season}&episode={episode}"

    /** Builds a concrete Details route for [mediaId]. */
    fun details(mediaId: String): String = "details/$mediaId"

    /** Builds a player route, optionally targeting one episode of a series. */
    fun player(mediaId: String, season: Int? = null, episode: Int? = null): String {
        val base = "player/$mediaId"
        return if (season != null && episode != null) {
            "$base?season=$season&episode=$episode"
        } else {
            base
        }
    }

    /** Argument names used by the Details and player routes and ViewModels. */
    const val ARG_MEDIA_ID = "mediaId"
    const val ARG_SEASON = "season"
    const val ARG_EPISODE = "episode"

    /** Deep link Supabase redirects to after Google sign-in. */
    const val LOGIN_CALLBACK = "velora://login-callback"

    /** Opens My List directly on the History half. */
    const val MY_LIST_HISTORY = "my_list?tab=history"

    /** Routes that show the bottom navigation bar. */
    val topLevel: Set<String> = setOf(HOME, SEARCH, DOWNLOADS, MY_LIST, SETTINGS)
}
