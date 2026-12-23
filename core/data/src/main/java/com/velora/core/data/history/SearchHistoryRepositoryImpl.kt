package com.velora.core.data.history

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.velora.core.domain.repository.SearchHistoryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "search_history"
)

private const val MAX_HISTORY = 10
private const val SEPARATOR = "\n"

/** Recent search queries persisted in DataStore, newest first. */
class SearchHistoryRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SearchHistoryRepository {

    private val key = stringPreferencesKey("recent_queries")

    override fun observeHistory(): Flow<List<String>> =
        context.searchHistoryDataStore.data.map { prefs ->
            val raw = prefs[key] ?: return@map emptyList()
            if (raw.isBlank()) emptyList() else raw.split(SEPARATOR)
        }

    override suspend fun addQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val current = observeHistory().first()
            .filterNot { it.equals(trimmed, ignoreCase = true) }
        val updated = (listOf(trimmed) + current).take(MAX_HISTORY)
        context.searchHistoryDataStore.edit { prefs ->
            prefs[key] = updated.joinToString(SEPARATOR)
        }
    }

    override suspend fun clear() {
        context.searchHistoryDataStore.edit { prefs ->
            prefs.remove(key)
        }
    }
}
