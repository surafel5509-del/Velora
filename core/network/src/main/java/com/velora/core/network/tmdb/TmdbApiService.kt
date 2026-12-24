package com.velora.core.network.tmdb

import com.velora.core.network.tmdb.dto.TmdbDetailsDto
import com.velora.core.network.tmdb.dto.TmdbGenresResponse
import com.velora.core.network.tmdb.dto.TmdbListResponse
import com.velora.core.network.tmdb.dto.TmdbSeasonDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * TMDB catalog API, proxied through the Supabase `tmdb-proxy` Edge Function
 * so the TMDB API key never ships in the app. Each call passes the real
 * TMDB path as the `path` query parameter.
 *
 * The function only forwards an allow-list of read-only paths, so a leaked
 * anon key cannot be used to spend the TMDB quota on arbitrary requests.
 */
interface TmdbApiService {

    @GET("velora-tmdb-proxy")
    suspend fun trending(
        @Query("path") path: String = "/trending/all/week",
        @Query("page") page: Int = 1,
    ): TmdbListResponse

    @GET("velora-tmdb-proxy")
    suspend fun popularMovies(
        @Query("path") path: String = "/movie/popular",
        @Query("page") page: Int = 1,
    ): TmdbListResponse

    @GET("velora-tmdb-proxy")
    suspend fun popularSeries(
        @Query("path") path: String = "/tv/popular",
        @Query("page") page: Int = 1,
    ): TmdbListResponse

    @GET("velora-tmdb-proxy")
    suspend fun discover(
        @Query("path") path: String,
        @Query("page") page: Int = 1,
        @Query("with_genres") genres: String? = null,
    ): TmdbListResponse

    @GET("velora-tmdb-proxy")
    suspend fun search(
        @Query("path") path: String,
        @Query("query") query: String,
        @Query("page") page: Int = 1,
    ): TmdbListResponse

    @GET("velora-tmdb-proxy")
    suspend fun movieDetails(@Query("path") path: String): TmdbDetailsDto

    @GET("velora-tmdb-proxy")
    suspend fun tvDetails(@Query("path") path: String): TmdbDetailsDto

    @GET("velora-tmdb-proxy")
    suspend fun season(@Query("path") path: String): TmdbSeasonDto

    @GET("velora-tmdb-proxy")
    suspend fun genres(@Query("path") path: String): TmdbGenresResponse
}
