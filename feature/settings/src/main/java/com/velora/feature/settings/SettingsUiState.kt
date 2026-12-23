package com.velora.feature.settings

import com.velora.core.domain.model.AuthUser
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.model.Profile
import com.velora.core.domain.model.UserPreferences

/** Which destructive confirmation is open. */
sealed interface SettingsDialog {
    data object None : SettingsDialog
    data object SignOut : SettingsDialog
    data object SignOutEverywhere : SettingsDialog
    data object DeleteAccountStep1 : SettingsDialog
    data object DeleteAccountStep2 : SettingsDialog
}

/** Immutable UI state for Settings. */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val backendNotConfigured: Boolean = false,
    val user: AuthUser? = null,
    val profiles: List<Profile> = emptyList(),
    val activeProfile: Profile? = null,
    val preferences: UserPreferences = UserPreferences(),
    val dialog: SettingsDialog = SettingsDialog.None,
    /** What the user typed into the delete-account confirmation. */
    val deleteConfirmationText: String = "",
    val isSubmitting: Boolean = false,
    val message: String? = null,
    val accountDeleted: Boolean = false,
    val signedOut: Boolean = false,
) {
    /** True when the typed confirmation matches the required word. */
    val isDeleteConfirmed: Boolean
        get() = deleteConfirmationText.trim()
            .equals(DELETE_CONFIRMATION_WORD, ignoreCase = true)

    companion object {
        /** The exact word that confirms permanent account deletion. */
        const val DELETE_CONFIRMATION_WORD = "DELETE"
    }
}

/** Options offered in the quality picker. */
val qualityOptions: List<PlaybackQuality> = PlaybackQuality.entries

/** Languages the app ships with. */
data class LanguageOption(val tag: String, val label: String)

/** English and Amharic, as required by the brief. */
val languageOptions: List<LanguageOption> = listOf(
    LanguageOption(UserPreferences.LANGUAGE_ENGLISH, "English"),
    LanguageOption(UserPreferences.LANGUAGE_AMHARIC, "አማርኛ (Amharic)"),
)
