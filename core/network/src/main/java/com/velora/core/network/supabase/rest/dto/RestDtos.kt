package com.velora.core.network.supabase.rest.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Row shapes — they mirror supabase/migrations/001_initial_schema.sql
// ---------------------------------------------------------------------------

/** `profiles` table row (a viewing profile inside an account). */
@Serializable
data class ProfileRowDto(
    val id: String? = null,
    @SerialName("user_id") val userId: String? = null,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("is_kids") val isKids: Boolean = false,
    @SerialName("is_owner") val isOwner: Boolean = false,
    @SerialName("pin_hash") val pinHash: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/** `my_list` table row. */
@Serializable
data class MyListRowDto(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("tmdb_id") val tmdbId: Int,
    @SerialName("media_type") val mediaType: String,
    val title: String,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val rating: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val overview: String? = null,
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    val language: String? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("added_at") val addedAt: String? = null,
)

/**
 * `watch_progress` table row. Movies use season 0 / episode 0, which is why
 * those columns default rather than being nullable.
 */
@Serializable
data class WatchProgressRowDto(
    @SerialName("user_id") val userId: String? = null,
    @SerialName("tmdb_id") val tmdbId: Int,
    @SerialName("media_type") val mediaType: String,
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_number") val episodeNumber: Int = 0,
    @SerialName("position_seconds") val positionSeconds: Long = 0,
    @SerialName("duration_seconds") val durationSeconds: Long = 0,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/** `watch_history` table row. */
@Serializable
data class WatchHistoryRowDto(
    val id: String? = null,
    @SerialName("user_id") val userId: String? = null,
    @SerialName("tmdb_id") val tmdbId: Int,
    @SerialName("media_type") val mediaType: String,
    val title: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("season_number") val seasonNumber: Int = 0,
    @SerialName("episode_number") val episodeNumber: Int = 0,
    @SerialName("watched_at") val watchedAt: String? = null,
    @SerialName("duration_watched_seconds") val durationWatchedSeconds: Long = 0,
    val completed: Boolean = false,
)

/**
 * `notifications` table row. A null `user_id` means a broadcast, sent by the
 * admin panel or the `notifications` Edge Function.
 */
@Serializable
data class NotificationRowDto(
    val id: String? = null,
    @SerialName("user_id") val userId: String? = null,
    val title: String? = null,
    val body: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val data: Map<String, String?>? = null,
    @SerialName("is_read") val isRead: Boolean? = null,
    @SerialName("created_at") val createdAt: String? = null,
)

/** `user_preferences` table row. */
@Serializable
data class UserPreferencesRowDto(
    @SerialName("user_id") val userId: String? = null,
    val language: String? = null,
    @SerialName("dark_theme") val darkTheme: Boolean? = null,
    @SerialName("preferred_quality") val preferredQuality: String? = null,
    @SerialName("data_saver") val dataSaver: Boolean? = null,
    @SerialName("wifi_only_downloads") val wifiOnlyDownloads: Boolean? = null,
    @SerialName("autoplay_next_episode") val autoplayNextEpisode: Boolean? = null,
    @SerialName("subtitles_enabled") val subtitlesEnabled: Boolean? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/** Body sent to the `delete-account` Edge Function. */
@Serializable
data class DeleteAccountRequest(
    val confirmation: String,
)

/** Response from the `delete-account` Edge Function. */
@Serializable
data class DeleteAccountResponse(
    val success: Boolean = false,
    val message: String? = null,
)
