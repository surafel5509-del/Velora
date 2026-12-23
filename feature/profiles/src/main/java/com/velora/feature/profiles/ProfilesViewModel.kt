package com.velora.feature.profiles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.Profile
import com.velora.core.domain.repository.BackendStatusRepository
import com.velora.core.domain.repository.ProfileRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Profile picker and profile manager: switch, add, rename, delete, kids mode
 * and the parental PIN that protects kids profiles and Settings.
 */
@HiltViewModel
class ProfilesViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val backendStatus: BackendStatusRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfilesUiState())
    val uiState: StateFlow<ProfilesUiState> = _uiState.asStateFlow()

    init {
        observe()
        refresh()
    }

    private fun observe() {
        viewModelScope.launch {
            combine(
                profileRepository.observeProfiles(),
                profileRepository.observeActiveProfile(),
            ) { profiles, active -> profiles to active }
                .collect { (profiles, active) ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        profiles = profiles,
                        activeProfileId = active?.id,
                        isKidsProfile = active?.isKids == true,
                    )
                }
        }
    }

    /** Reloads profiles from Supabase. */
    fun refresh() {
        viewModelScope.launch {
            if (!backendStatus.isConfigured()) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    backendNotConfigured = true,
                )
                return@launch
            }
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            when (val result = profileRepository.refreshProfiles()) {
                is VeloraResult.Success -> _uiState.value = _uiState.value.copy(isLoading = false)
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = result.message,
                    backendNotConfigured = result.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
                )
                VeloraResult.Loading -> Unit
            }
        }
    }

    /**
     * Selects a profile. A profile with a parental PIN asks for it first —
     * that is what stops a child switching out of the kids profile.
     */
    fun onProfileSelected(profile: Profile, onSelected: () -> Unit) {
        if (profile.hasPin && profile.id != _uiState.value.activeProfileId) {
            _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.EnterPin(profile))
            return
        }
        select(profile, onSelected)
    }

    /** Verifies the PIN typed into the enter-PIN dialog. */
    fun onPinEntered(pin: String, onSelected: () -> Unit) {
        val dialog = _uiState.value.dialog as? ProfilesDialog.EnterPin ?: return
        viewModelScope.launch {
            if (profileRepository.verifyParentalPin(dialog.profile.id, pin)) {
                _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.None)
                select(dialog.profile, onSelected)
            } else {
                _uiState.value = _uiState.value.copy(
                    dialog = dialog.copy(attempts = dialog.attempts + 1),
                    message = "That PIN isn't right.",
                )
            }
        }
    }

    private fun select(profile: Profile, onSelected: () -> Unit) {
        viewModelScope.launch {
            when (val result = profileRepository.selectProfile(profile.id)) {
                is VeloraResult.Success -> onSelected()
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(message = result.message)
                VeloraResult.Loading -> Unit
            }
        }
    }

    // -- dialogs -------------------------------------------------------------

    fun openAddProfile() {
        if (!_uiState.value.canAddProfile) {
            _uiState.value = _uiState.value.copy(
                message = "You can have up to ${Profile.MAX_PROFILES} profiles.",
            )
            return
        }
        _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.AddProfile, message = null)
    }

    fun openRename(profile: Profile) {
        _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.RenameProfile(profile), message = null)
    }

    fun openSetPin(profile: Profile) {
        _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.SetPin(profile), message = null)
    }

    fun openDelete(profile: Profile) {
        _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.DeleteProfile(profile), message = null)
    }

    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(dialog = ProfilesDialog.None, message = null)
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    // -- mutations -----------------------------------------------------------

    fun createProfile(name: String, isKids: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            when (val result = profileRepository.createProfile(name, isKids)) {
                is VeloraResult.Success -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    dialog = ProfilesDialog.None,
                    message = "Profile created.",
                )
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    message = result.message,
                )
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun renameProfile(profileId: String, name: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            when (val result = profileRepository.renameProfile(profileId, name)) {
                is VeloraResult.Success -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    dialog = ProfilesDialog.None,
                )
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    message = result.message,
                )
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun deleteProfile(profileId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            when (val result = profileRepository.deleteProfile(profileId)) {
                is VeloraResult.Success -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    dialog = ProfilesDialog.None,
                    message = "Profile removed.",
                )
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    message = result.message,
                )
                VeloraResult.Loading -> Unit
            }
        }
    }

    /** Sets (or, with a null PIN, removes) the parental PIN of a profile. */
    fun setParentalPin(profileId: String, pin: String?) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            when (val result = profileRepository.setParentalPin(profileId, pin)) {
                is VeloraResult.Success -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    dialog = ProfilesDialog.None,
                    message = if (pin == null) "Parental PIN removed." else "Parental PIN set.",
                )
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    message = result.message,
                )
                VeloraResult.Loading -> Unit
            }
        }
    }
}
