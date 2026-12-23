package com.velora.core.data.repository

import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.data.datasource.CatalogDataSource
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.Genre
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.SearchFilters
import com.velora.core.network.supabase.BackendNotConfiguredException
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.withContext

/**
 * [MediaRepository] backed by a [CatalogDataSource]. All calls run on the IO
 * dispatcher and failures are mapped to [VeloraResult.Error] with a stable
 * code, so screens can tell "no backend configured" and "you are offline"
 * apart from a genuine failure.
 */
class MediaRepositoryImpl @Inject constructor(
    private val dataSource: CatalogDataSource,
    private val dispatchers: DispatcherProvider,
) : MediaRepository {

    override suspend fun getTrending(): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.trending() } }

    override suspend fun getTop10(): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.top10() } }

    override suspend fun getContinueWatching(): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.continueWatching() } }

    override suspend fun getByGenre(genreId: Int): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.byGenre(genreId) } }

    override suspend fun getRecommendations(mediaId: String): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.recommendations(mediaId) } }

    override suspend fun search(
        query: String,
        filters: SearchFilters,
    ): VeloraResult<List<MediaItem>> =
        safeCall { withContext(dispatchers.io) { dataSource.search(query, filters) } }

    override suspend fun getDetails(mediaId: String): VeloraResult<MediaDetails> =
        safeCall {
            withContext(dispatchers.io) {
                dataSource.details(mediaId)
                    ?: throw IllegalArgumentException("This title is no longer available.")
            }
        }

    override suspend fun getGenres(): VeloraResult<List<Genre>> =
        safeCall { withContext(dispatchers.io) { dataSource.genres() } }

    override suspend fun getEpisodes(
        mediaId: String,
        seasonNumber: Int,
    ): VeloraResult<List<Episode>> =
        safeCall { withContext(dispatchers.io) { dataSource.episodes(mediaId, seasonNumber) } }

    private suspend fun <T> safeCall(block: suspend () -> T): VeloraResult<T> =
        try {
            VeloraResult.Success(block())
        } catch (e: BackendNotConfiguredException) {
            VeloraResult.Error(
                message = "Velora is not connected to a backend yet.",
                cause = e,
                code = VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
            )
        } catch (e: IOException) {
            VeloraResult.Error(
                message = "No connection. Check your internet and try again.",
                cause = e,
                code = VeloraErrorCodes.NETWORK,
            )
        } catch (e: Exception) {
            VeloraResult.Error(
                message = e.message ?: "Something went wrong",
                cause = e,
                code = VeloraErrorCodes.UNKNOWN,
            )
        }
}
