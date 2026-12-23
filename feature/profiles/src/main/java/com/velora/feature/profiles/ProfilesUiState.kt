package com.velora.feature.profiles

import com.velora.core.domain.model.Profile

/** Which dialog (if any) is open on the profiles screen. */
sealed interface ProfilesDialog {
    data object None : ProfilesDialog
    data object AddProfile : ProfilesDialog
    data class RenameProfile(val profile: Profile) : ProfilesDialog
    data class SetPin(val profile: Profile) : ProfilesDialog
    data class DeleteProfile(val profile: Profile) : ProfilesDialog
    data class EnterPin(val profile: Profile, val attempts: Int = 0) : ProfilesDialog
}

/** Immutable UI state for the profile picker and manager. */
data class ProfilesUiState(
    val isLoading: Boolean = true,
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: String? = null,
    val error: String? = null,
    val backendNotConfigured: Boolean = false,
    val dialog: ProfilesDialog = ProfilesDialog.None,
    val isSubmitting: Boolean = false,
    val message: String? = null,
    val isKidsProfile: Boolean = false,
) {
    /** True when another profile can still be added. */
    val canAddProfile: Boolean
        get() = profiles.size < Profile.MAX_PROFILES

    /** The profile the app is currently using. */
    val activeProfile: Profile?
        get() = profiles.firstOrNull { it.id == activeProfileId }
}
