package com.velora.feature.splash

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.onboardingDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velora_onboarding",
)

/**
 * Remembers whether the first-run introduction has been seen.
 *
 * Stored on the device only — it is not account data, so it never leaves the
 * phone and is not synced.
 */
@Singleton
class OnboardingStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    private val seenKey = booleanPreferencesKey("onboarding_seen")

    /** Emits true once the introduction has been completed or skipped. */
    val seen: Flow<Boolean> = context.onboardingDataStore.data.map { it[seenKey] ?: false }

    /** The current value, for the first composition. */
    suspend fun hasSeen(): Boolean = seen.first()

    /** Marks the introduction as done, so it is never shown again. */
    suspend fun markSeen() {
        context.onboardingDataStore.edit { it[seenKey] = true }
    }
}
