package com.velora.core.data.datasource

import com.velora.core.data.auth.SessionManager
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.model.MediaType
import com.velora.core.domain.model.Season
import com.velora.core.domain.repository.PlaybackProgressRepository
import com.velora.core.domain.repository.SearchFilters
import com.velora.core.network.framextv.FrameXtvApiService
import com.velora.core.network.framextv.dto.FrameXtvHomeDto
import com.velora.core.network.framextv.dto.FrameXtvTitleDto
import com.velora.core.network.mapper.toMediaDetails
import com.velora.core.network.mapper.toMediaItem
import com.velora.core.network.mapper.toSeason
import com.velora.core.network.supabase.BackendNotConfiguredException
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.tmdb.TmdbApiService
import com.velora.core.network.tmdb.dto.TmdbTitleDto
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/**
 * The real catalog: TMDB metadata fetched through the Supabase `tmdb-proxy`
 * Edge Function (the TMDB key never ships in the app), with the frameXTV
 * catalog API as a fallback for lists.
 *
 * Velora ships no bundled catalog. Without `SUPABASE_URL` / `SUPABASE_ANON_KEY`
 * in `local.properties` every call throws [BackendNotConfiguredException],
 * which the repository turns into a `backend_not_configured` error and the
 * screens render as "connect your backend".
 */
@Singleton
class SupabaseCatalogDataSource @Inject constructor(
    private val tmdbApi: TmdbApiService,
    private val frameXtvApi: FrameXtvApiService,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val playbackProgress: PlaybackProgressRepository,
) : CatalogDataSource {

    override suspend fun trending(): List<MediaItem> = guarded {
        val genres = genreList()
        val results = runCatching {
            tmdbApi.trending().results
        }.getOrElse {
            frameXtvHome { it.trending }
        }
        results.map { it.toMediaItem(MediaType.UNKNOWN, genres) }
    }

    override suspend fun top10(): List<MediaItem> = guarded {
        val genres = genreList()
        val movies = runCatching { tmdbApi.popularMovies().results }.getOrDefault(emptyList())
        val series = runCatching { tmdbApi.popularSeries().results }.getOrDefault(emptyList())
        (movies.map { it.toMediaItem(MediaType.MOVIE, genres) } +
            series.map { it.toMediaItem(MediaType.SERIES, genres) })
            .sortedByDescending { it.rating }
            .take(TOP_TEN_LIMIT)
    }

    /**
     * Continue Watching is local: it comes from the resume positions the
     * player stores, and the titles are re-fetched so posters are current.
     */
    override suspend fun continueWatching(): List<MediaItem> = guarded {
        val progress = playbackProgress.observeAll().first()
        if (progress.isEmpty()) return@guarded emptyList()
        progress
            .distinctBy { it.mediaId }
            .take(CONTINUE_WATCHING_LIMIT)
            .mapNotNull { saved -> details(saved.mediaId)?.item?.copy(progress = saved.fraction) }
    }

    override suspend fun byGenre(genreId: Int): List<MediaItem> = guarded {
        val genres = genreList()
        val movies = runCatching {
            tmdbApi.discover(path = "/discover/movie", genres = genreId.toString()).results
        }.getOrDefault(emptyList())
        val series = runCatching {
            tmdbApi.discover(path = "/discover/tv", genres = genreId.toString()).results
        }.getOrDefault(emptyList())
        movies.map { it.toMediaItem(MediaType.MOVIE, genres) } +
            series.map { it.toMediaItem(MediaType.SERIES, genres) }
    }

    override suspend fun recommendations(mediaId: String): List<MediaItem> = guarded {
        val genres = genreList()
        val parts = parseMediaId(mediaId) ?: return@guarded emptyList()
        val typePath = if (parts.first == MediaType.SERIES) "tv" else "movie"
        val response = runCatching {
            tmdbApi.discover(path = "/$typePath/${parts.second}/recommendations").results
        }.getOrDefault(emptyList())
        if (response.isNotEmpty()) {
            response.map { it.toMediaItem(parts.first, genres) }
        } else {
            // Fall back to "same genre" so the row is never empty.
            val genreId = details(mediaId)?.item?.genres?.firstOrNull()?.id
                ?: return@guarded emptyList()
            byGenre(genreId).filterNot { it.id == mediaId }.take(RECOMMENDATIONS_LIMIT)
        }
    }

    override suspend fun search(query: String, filters: SearchFilters): List<MediaItem> = guarded {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@guarded emptyList()
        val genres = genreList()
        val response: List<TmdbTitleDto> = runCatching {
            tmdbApi.search(path = "/search/multi", query = trimmed).results
        }.getOrElse {
            // frameXTV's catalog API is a fallback; its rows are adapted into
            // the same shape the TMDB mapper understands.
            runCatching {
                frameXtvApi.search(path = "/api/search", query = trimmed)
                    .results
                    .mapNotNull { it.toTmdbLike() }
            }.getOrDefault(emptyList())
        }
        response
            .map { it.toMediaItem(MediaType.UNKNOWN, genres) }
            .filter { it.mediaType != MediaType.UNKNOWN }
            .filter { item -> filters.genreIds.isEmpty() || item.genres.any { it.id in filters.genreIds } }
            .filter { item -> matchesYear(item, filters) }
            .filter { item -> filters.language == null || item.language == filters.language }
            .filter { item ->
                // Captured into a local: `minRating` is a public property of
                // another module, so Kotlin will not smart-cast it here.
                val minimum = filters.minRating
                minimum == null || item.rating >= minimum
            }
    }

    override suspend fun details(mediaId: String): MediaDetails? = guarded {
        val parts = parseMediaId(mediaId) ?: return@guarded null
        val type = parts.first
        val tmdbId = parts.second
        val path = if (type == MediaType.SERIES) "/tv/$tmdbId" else "/movie/$tmdbId"
        val response = runCatching {
            if (type == MediaType.SERIES) tmdbApi.tvDetails(path) else tmdbApi.movieDetails(path)
        }.getOrNull() ?: return@guarded null
        response.toMediaDetails(type)
    }

    override suspend fun genres(): List<Genre> = guarded { genreList() }

    override suspend fun episodes(mediaId: String, seasonNumber: Int): List<Episode> = guarded {
        val parts = parseMediaId(mediaId) ?: return@guarded emptyList()
        if (parts.first != MediaType.SERIES) return@guarded emptyList()
        runCatching {
            tmdbApi.season(path = "/tv/${parts.second}/season/$seasonNumber").toSeason().episodes
        }.getOrDefault(emptyList())
    }

    /** Season list for the Details screen, with episode counts. */
    suspend fun seasons(mediaId: String): List<Season> = details(mediaId)?.seasons.orEmpty()

    // -- helpers -------------------------------------------------------------

    private suspend fun genreList(): List<Genre> = runCatching {
        tmdbApi.genres(path = "/genre/movie/list").genres.map { Genre(it.id, it.name) }
    }.getOrDefault(emptyList())

    private fun matchesYear(item: MediaItem, filters: SearchFilters): Boolean {
        val year = item.releaseDate?.take(4)?.toIntOrNull()
        // Locals rather than direct reads: these are public properties of
        // another module, so they cannot be smart-cast in place.
        val minYear = filters.minYear
        val maxYear = filters.maxYear
        val minOk = minYear == null || (year != null && year >= minYear)
        val maxOk = maxYear == null || (year != null && year <= maxYear)
        return minOk && maxOk
    }

    private suspend fun frameXtvHome(
        pick: (FrameXtvHomeDto) -> List<FrameXtvTitleDto>,
    ): List<TmdbTitleDto> = runCatching {
        pick(frameXtvApi.home()).mapNotNull { it.toTmdbLike() }
    }.getOrDefault(emptyList())

    /**
     * The frameXTV catalog API is unofficial and shaped differently, so its
     * rows are adapted into the shape the mappers already understand.
     */
    private fun FrameXtvTitleDto.toTmdbLike(): TmdbTitleDto? {
        val tmdb = tmdbId ?: id?.toIntOrNull() ?: return null
        val isSeries = type.equals("tv", true) || type.equals("series", true)
        return TmdbTitleDto(
            id = tmdb,
            title = if (isSeries) null else (title ?: name),
            name = if (isSeries) (name ?: title) else null,
            posterPath = poster,
            backdropPath = backdrop,
            releaseDate = year,
            firstAirDate = if (isSeries) year else null,
            voteAverage = rating ?: 0.0,
            mediaType = if (isSeries) "tv" else "movie",
        )
    }

    /** `movie-457332` → (MOVIE, 457332). */
    private fun parseMediaId(mediaId: String): Pair<MediaType, Int>? {
        val separator = mediaId.indexOf('-')
        if (separator <= 0) return null
        val type = when (mediaId.substring(0, separator)) {
            "movie" -> MediaType.MOVIE
            "series" -> MediaType.SERIES
            else -> return null
        }
        val tmdbId = mediaId.substring(separator + 1).toIntOrNull() ?: return null
        return type to tmdbId
    }

    /**
     * Every catalog call goes through here: refuse early when no backend is
     * configured, and attach a fresh session token when a user is signed in.
     */
    private suspend fun <T> guarded(block: suspend () -> T): T {
        if (!config.isConfigured) throw BackendNotConfiguredException()
        sessionManager.validAccessToken()
        return block()
    }

    private companion object {
        const val TOP_TEN_LIMIT = 10
        const val CONTINUE_WATCHING_LIMIT = 12
        const val RECOMMENDATIONS_LIMIT = 12
    }
}
