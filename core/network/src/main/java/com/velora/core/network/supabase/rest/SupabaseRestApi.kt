package com.velora.core.network.supabase.rest

import com.velora.core.network.supabase.rest.dto.MyListRowDto
import com.velora.core.network.supabase.rest.dto.NotificationRowDto
import com.velora.core.network.supabase.rest.dto.ProfileRowDto
import com.velora.core.network.supabase.rest.dto.UserPreferencesRowDto
import com.velora.core.network.supabase.rest.dto.WatchHistoryRowDto
import com.velora.core.network.supabase.rest.dto.WatchProgressRowDto
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Query

/**
 * Supabase PostgREST API (`{url}/rest/v1/…`).
 *
 * Row Level Security is the authority here: the app sends the signed-in user's
 * JWT and Postgres only ever returns or accepts that user's rows. The
 * `user_id=eq.{uid}` filters below are a convenience, not the security
 * boundary.
 *
 * `Prefer: return=representation` makes inserts and updates echo the saved
 * row, and `resolution=merge-duplicates` turns an insert into an upsert, which
 * is what makes offline-first sync idempotent.
 */
interface SupabaseRestApi {

    // -- profiles ------------------------------------------------------------

    @GET("velora_profiles")
    suspend fun profiles(
        @Query("select") select: String = "*",
        @Query("user_id") userIdFilter: String,
        @Query("order") order: String = "created_at.asc",
    ): List<ProfileRowDto>

    @Headers("Prefer: return=representation")
    @POST("velora_profiles")
    suspend fun insertProfile(@Body body: ProfileRowDto): List<ProfileRowDto>

    @Headers("Prefer: return=representation,resolution=merge-duplicates")
    @POST("velora_profiles")
    suspend fun upsertProfile(
        @Query("on_conflict") onConflict: String = "id",
        @Body body: ProfileRowDto,
    ): List<ProfileRowDto>

    @DELETE("velora_profiles")
    suspend fun deleteProfile(@Query("id") idFilter: String)

    // -- my list -------------------------------------------------------------

    @GET("velora_my_list")
    suspend fun myList(
        @Query("select") select: String = "*",
        @Query("user_id") userIdFilter: String,
        @Query("order") order: String = "added_at.desc",
    ): List<MyListRowDto>

    @Headers("Prefer: return=minimal,resolution=merge-duplicates")
    @POST("velora_my_list")
    suspend fun upsertMyListItem(
        @Query("on_conflict") onConflict: String = "user_id,tmdb_id,media_type",
        @Body body: MyListRowDto,
    )

    @Headers("Prefer: return=minimal,resolution=merge-duplicates")
    @POST("velora_my_list")
    suspend fun upsertMyList(
        @Query("on_conflict") onConflict: String = "user_id,tmdb_id,media_type",
        @Body body: List<MyListRowDto>,
    )

    @DELETE("velora_my_list")
    suspend fun deleteMyListItem(
        @Query("user_id") userIdFilter: String,
        @Query("tmdb_id") tmdbIdFilter: String,
        @Query("media_type") mediaTypeFilter: String,
    )

    @DELETE("velora_my_list")
    suspend fun deleteMyList(@Query("user_id") userIdFilter: String)

    // -- watch progress ------------------------------------------------------

    @GET("velora_watch_progress")
    suspend fun watchProgress(
        @Query("select") select: String = "*",
        @Query("user_id") userIdFilter: String,
        @Query("order") order: String = "updated_at.desc",
        @Query("limit") limit: Int = 100,
    ): List<WatchProgressRowDto>

    @Headers("Prefer: return=minimal,resolution=merge-duplicates")
    @POST("velora_watch_progress")
    suspend fun upsertWatchProgress(
        @Query("on_conflict") onConflict: String = "user_id,tmdb_id,media_type,season_number,episode_number",
        @Body body: WatchProgressRowDto,
    )

    @DELETE("velora_watch_progress")
    suspend fun deleteWatchProgress(
        @Query("user_id") userIdFilter: String,
        @Query("tmdb_id") tmdbIdFilter: String,
        @Query("media_type") mediaTypeFilter: String,
    )

    // -- watch history -------------------------------------------------------

    @GET("velora_watch_history")
    suspend fun watchHistory(
        @Query("select") select: String = "*",
        @Query("user_id") userIdFilter: String,
        @Query("order") order: String = "watched_at.desc",
        @Query("limit") limit: Int = 100,
    ): List<WatchHistoryRowDto>

    @Headers("Prefer: return=minimal")
    @POST("velora_watch_history")
    suspend fun insertWatchHistory(@Body body: WatchHistoryRowDto)

    @DELETE("velora_watch_history")
    suspend fun deleteWatchHistory(
        @Query("user_id") userIdFilter: String,
        @Query("tmdb_id") tmdbIdFilter: String,
    )

    @DELETE("velora_watch_history")
    suspend fun deleteAllWatchHistory(@Query("user_id") userIdFilter: String)

    // -- notifications -------------------------------------------------------

    /**
     * Own notifications plus broadcasts. Postgres renders `or=(…)` filters in
     * the `or` query parameter.
     */
    @GET("velora_notifications")
    suspend fun notifications(
        @Query("select") select: String = "*",
        @Query("or") orFilter: String,
        @Query("order") order: String = "created_at.desc",
        @Query("limit") limit: Int = 50,
    ): List<NotificationRowDto>

    @Headers("Prefer: return=minimal")
    @PATCH("velora_notifications")
    suspend fun markNotificationRead(
        @Query("id") idFilter: String,
        @Query("user_id") userIdFilter: String,
        @Body body: NotificationRowDto,
    )

    @Headers("Prefer: return=minimal")
    @PATCH("velora_notifications")
    suspend fun markAllNotificationsRead(
        @Query("user_id") userIdFilter: String,
        @Query("is_read") isReadFilter: String = "eq.false",
        @Body body: NotificationRowDto,
    )

    @DELETE("velora_notifications")
    suspend fun deleteNotification(
        @Query("id") idFilter: String,
        @Query("user_id") userIdFilter: String,
    )

    // -- preferences ---------------------------------------------------------

    @GET("velora_user_preferences")
    suspend fun preferences(
        @Query("select") select: String = "*",
        @Query("user_id") userIdFilter: String,
    ): List<UserPreferencesRowDto>

    @Headers("Prefer: return=minimal,resolution=merge-duplicates")
    @POST("velora_user_preferences")
    suspend fun upsertPreferences(
        @Query("on_conflict") onConflict: String = "user_id",
        @Body body: UserPreferencesRowDto,
    )
}
