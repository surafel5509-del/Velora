package com.velora.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraErrorCodes
import com.velora.core.common.VeloraResult
import com.velora.core.data.mylist.MyListRepositoryImpl
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.model.UserPreferences
import com.velora.core.domain.repository.AuthRepository
import com.velora.core.domain.repository.BackendStatusRepository
import com.velora.core.domain.repository.ProfileRepository
import com.velora.core.domain.repository.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Settings: account, profiles, playback quality, data saver, Wi-Fi-only
 * downloads, language, theme, privacy, sign-out and the mandatory account
 * deletion.
 *
 * Account deletion is deliberately a two-step flow: an explanation of exactly
 * what will be erased, then a typed `DELETE` confirmation. Only then does the
 * `delete-account` Edge Function run — with the service-role key, on the
 * server — removing Storage files, Postgres rows and the Auth user itself.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val myListRepository: MyListRepositoryImpl,
    private val backendStatus: BackendStatusRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        observe()
        load()
    }

    private fun observe() {
        viewModelScope.launch {
            combine(
                profileRepository.observeProfiles(),
                profileRepository.observeActiveProfile(),
                preferencesRepository.observe(),
            ) { profiles, active, preferences ->
                Triple(profiles, active, preferences)
            }.collect { (profiles, active, preferences) ->
                _uiState.value = _uiState.value.copy(
                    profiles = profiles,
                    activeProfile = active,
                    preferences = preferences,
                )
            }
        }
    }

    private fun load() {
        viewModelScope.launch {
            val configured = backendStatus.isConfigured()
            val user = authRepository.currentUser()
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                backendNotConfigured = !configured,
                user = user,
            )
            if (configured) preferencesRepository.syncFromBackend()
        }
    }

    // -- preferences ---------------------------------------------------------

    fun setDarkTheme(enabled: Boolean) = updatePreferences { it.copy(darkTheme = enabled) }

    fun setDataSaver(enabled: Boolean) = updatePreferences { it.copy(dataSaver = enabled) }

    fun setWifiOnlyDownloads(enabled: Boolean) =
        updatePreferences { it.copy(wifiOnlyDownloads = enabled) }

    fun setAutoplayNextEpisode(enabled: Boolean) =
        updatePreferences { it.copy(autoplayNextEpisode = enabled) }

    fun setSubtitlesEnabled(enabled: Boolean) =
        updatePreferences { it.copy(subtitlesEnabled = enabled) }

    fun setQuality(quality: PlaybackQuality) =
        updatePreferences { it.copy(preferredQuality = quality) }

    fun setLanguage(tag: String) = updatePreferences { it.copy(language = tag) }

    private fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            val result = preferencesRepository.update(transform)
            if (result is VeloraResult.Error) {
                _uiState.value = _uiState.value.copy(message = result.message)
            }
        }
    }

    // -- profile -------------------------------------------------------------

    fun selectProfile(profileId: String) {
        viewModelScope.launch {
            when (val result = profileRepository.selectProfile(profileId)) {
                is VeloraResult.Success -> Unit
                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(message = result.message)
                VeloraResult.Loading -> Unit
            }
        }
    }

    // -- dialogs -------------------------------------------------------------

    fun openSignOut() {
        _uiState.value = _uiState.value.copy(dialog = SettingsDialog.SignOut, message = null)
    }

    fun openSignOutEverywhere() {
        _uiState.value = _uiState.value.copy(dialog = SettingsDialog.SignOutEverywhere, message = null)
    }

    fun openDeleteAccount() {
        _uiState.value = _uiState.value.copy(
            dialog = SettingsDialog.DeleteAccountStep1,
            deleteConfirmationText = "",
            message = null,
        )
    }

    fun continueDeleteAccount() {
        _uiState.value = _uiState.value.copy(dialog = SettingsDialog.DeleteAccountStep2)
    }

    fun onDeleteConfirmationChange(value: String) {
        _uiState.value = _uiState.value.copy(deleteConfirmationText = value)
    }

    fun dismissDialog() {
        _uiState.value = _uiState.value.copy(
            dialog = SettingsDialog.None,
            deleteConfirmationText = "",
            message = null,
        )
    }

    fun clearMessage() {
        _uiState.value = _uiState.value.copy(message = null)
    }

    // -- destructive actions -------------------------------------------------

    fun signOut(everywhere: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            val result = authRepository.signOut(everywhere = everywhere)
            myListRepository.clearLocal()
            _uiState.value = when (result) {
                is VeloraResult.Success -> _uiState.value.copy(
                    isSubmitting = false,
                    dialog = SettingsDialog.None,
                    signedOut = true,
                )

                is VeloraResult.Error -> _uiState.value.copy(
                    isSubmitting = false,
                    dialog = SettingsDialog.None,
                    message = result.message,
                    // The local session is cleared either way, so leave the app.
                    signedOut = true,
                )

                VeloraResult.Loading -> _uiState.value
            }
        }
    }

    fun deleteAccount() {
        val state = _uiState.value
        if (!state.isDeleteConfirmed) {
            _uiState.value = state.copy(
                message = "Type ${SettingsUiState.DELETE_CONFIRMATION_WORD} to confirm.",
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSubmitting = true)
            val result = authRepository.deleteAccount(SettingsUiState.DELETE_CONFIRMATION_WORD)
            when (result) {
                is VeloraResult.Success -> {
                    // Everything local goes too — the account is gone.
                    preferencesRepository.clear()
                    myListRepository.clearLocal()
                    _uiState.value = _uiState.value.copy(
                        isSubmitting = false,
                        dialog = SettingsDialog.None,
                        accountDeleted = true,
                        user = null,
                        profiles = emptyList(),
                        message = "Your account and all of its data were deleted.",
                    )
                }

                is VeloraResult.Error -> _uiState.value = _uiState.value.copy(
                    isSubmitting = false,
                    message = result.message,
                    backendNotConfigured = result.code == VeloraErrorCodes.BACKEND_NOT_CONFIGURED,
                )

                VeloraResult.Loading -> Unit
            }
        }
    }
}
