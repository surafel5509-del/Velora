package com.velora.core.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.common.DispatcherProvider
import com.velora.core.common.VeloraResult
import com.velora.core.data.auth.SessionManager
import com.velora.core.data.remote.SafeCall
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.model.UserPreferences
import com.velora.core.domain.repository.UserPreferencesRepository
import com.velora.core.network.supabase.SupabaseConfig
import com.velora.core.network.supabase.rest.SupabaseRestApi
import com.velora.core.network.supabase.rest.dto.UserPreferencesRowDto
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

private val Context.preferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_user_preferences",
)

/**
 * [UserPreferencesRepository] with DataStore as the local source of truth and
 * Supabase `user_preferences` as the cross-device mirror.
 *
 * Writes are local-first: the UI updates instantly and the network push is
 * best-effort, so a setting never hangs on a bad connection.
 */
@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val restApi: SupabaseRestApi,
    private val config: SupabaseConfig,
    private val sessionManager: SessionManager,
    private val dispatchers: DispatcherProvider,
    private val json: Json,
) : UserPreferencesRepository {

    private val languageKey = stringPreferencesKey("language")
    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val qualityKey = stringPreferencesKey("preferred_quality")
    private val dataSaverKey = booleanPreferencesKey("data_saver")
    private val wifiOnlyKey = booleanPreferencesKey("wifi_only_downloads")
    private val autoplayKey = booleanPreferencesKey("autoplay_next_episode")
    private val subtitlesKey = booleanPreferencesKey("subtitles_enabled")

    override fun observe(): Flow<UserPreferences> =
        context.preferencesDataStore.data.map { it.toUserPreferences() }

    override suspend fun current(): UserPreferences =
        context.preferencesDataStore.data.first().toUserPreferences()

    override suspend fun update(
        transform: (UserPreferences) -> UserPreferences,
    ): VeloraResult<UserPreferences> = withContext(dispatchers.io) {
        val updated = transform(current())
        write(updated)
        pushToBackend(updated)
        VeloraResult.Success(updated)
    }

    override suspend fun syncFromBackend(): VeloraResult<UserPreferences> =
        withContext(dispatchers.io) {
            if (!config.isConfigured) return@withContext VeloraResult.Success(current())
            val userId = sessionManager.currentUserId()
                ?: return@withContext VeloraResult.Success(current())
            SafeCall.run(json) {
                sessionManager.validAccessToken()
                val row = restApi.preferences(userIdFilter = "eq.$userId").firstOrNull()
                if (row == null) {
                    pushToBackend(current())
                    current()
                } else {
                    val merged = current().merge(row)
                    write(merged)
                    merged
                }
            }
        }

    override suspend fun clear() {
        context.preferencesDataStore.edit { it.clear() }
    }

    // -- helpers -------------------------------------------------------------

    private suspend fun write(preferences: UserPreferences) {
        context.preferencesDataStore.edit { prefs ->
            prefs[languageKey] = preferences.language
            prefs[darkThemeKey] = preferences.darkTheme
            prefs[qualityKey] = preferences.preferredQuality.id
            prefs[dataSaverKey] = preferences.dataSaver
            prefs[wifiOnlyKey] = preferences.wifiOnlyDownloads
            prefs[autoplayKey] = preferences.autoplayNextEpisode
            prefs[subtitlesKey] = preferences.subtitlesEnabled
        }
    }

    private suspend fun pushToBackend(preferences: UserPreferences) {
        if (!config.isConfigured) return
        val userId = sessionManager.currentUserId() ?: return
        runCatching {
            sessionManager.validAccessToken() ?: return@runCatching
            restApi.upsertPreferences(
                body = UserPreferencesRowDto(
                    userId = userId,
                    language = preferences.language,
                    darkTheme = preferences.darkTheme,
                    preferredQuality = preferences.preferredQuality.id,
                    dataSaver = preferences.dataSaver,
                    wifiOnlyDownloads = preferences.wifiOnlyDownloads,
                    autoplayNextEpisode = preferences.autoplayNextEpisode,
                    subtitlesEnabled = preferences.subtitlesEnabled,
                ),
            )
        }
    }

    private fun Preferences.toUserPreferences(): UserPreferences {
        val defaults = UserPreferences()
        return UserPreferences(
            language = this[languageKey] ?: defaults.language,
            darkTheme = this[darkThemeKey] ?: defaults.darkTheme,
            preferredQuality = PlaybackQuality.fromId(this[qualityKey]),
            dataSaver = this[dataSaverKey] ?: defaults.dataSaver,
            wifiOnlyDownloads = this[wifiOnlyKey] ?: defaults.wifiOnlyDownloads,
            autoplayNextEpisode = this[autoplayKey] ?: defaults.autoplayNextEpisode,
            subtitlesEnabled = this[subtitlesKey] ?: defaults.subtitlesEnabled,
        )
    }
}

/** Backend values win, but anything the row leaves null keeps the local value. */
private fun UserPreferences.merge(row: UserPreferencesRowDto): UserPreferences = copy(
    language = row.language ?: language,
    darkTheme = row.darkTheme ?: darkTheme,
    preferredQuality = row.preferredQuality?.let { PlaybackQuality.fromId(it) } ?: preferredQuality,
    dataSaver = row.dataSaver ?: dataSaver,
    wifiOnlyDownloads = row.wifiOnlyDownloads ?: wifiOnlyDownloads,
    autoplayNextEpisode = row.autoplayNextEpisode ?: autoplayNextEpisode,
    subtitlesEnabled = row.subtitlesEnabled ?: subtitlesEnabled,
)
