package com.velora.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraResult
import com.velora.core.data.mylist.MyListRepositoryImpl
import com.velora.core.domain.model.AuthState
import com.velora.core.domain.model.Profile
import com.velora.core.domain.repository.AuthRepository
import com.velora.core.domain.repository.BackendStatusRepository
import com.velora.core.domain.repository.NotificationRepository
import com.velora.core.domain.repository.ProfileRepository
import com.velora.core.domain.repository.RealtimeSync
import com.velora.core.domain.repository.UserPreferencesRepository
import com.velora.core.domain.repository.WatchHistoryRepository
import com.velora.feature.splash.OnboardingStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** What the shell should render right now. */
sealed interface AppGate {

    /** Restoring the session. */
    data object Loading : AppGate

    /** No Supabase project configured in this build. */
    data object BackendNotConfigured : AppGate

    /** Nobody is signed in: show welcome / sign-in. */
    data object SignedOut : AppGate

    /** Signed in, but no profile chosen yet. */
    data object NeedsProfile : AppGate

    /** Signed in with a profile: show the app. */
    data class Ready(val profile: Profile?) : AppGate
}

/**
 * Shell-level state: who is signed in, which profile is active, and whether
 * the build has a backend at all. Also handles the OAuth redirect deep link
 * and kicks off the My List / preferences sync once a user is known.
 */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val profileRepository: ProfileRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val myListRepository: MyListRepositoryImpl,
    private val backendStatus: BackendStatusRepository,
    private val onboardingStore: OnboardingStore,
    private val notificationRepository: NotificationRepository,
    private val watchHistoryRepository: WatchHistoryRepository,
    private val realtimeSync: RealtimeSync,
) : ViewModel() {

    private val _gate = MutableStateFlow<AppGate>(AppGate.Loading)
    val gate: StateFlow<AppGate> = _gate.asStateFlow()

    private val _deepLinkError = MutableStateFlow<String?>(null)
    val deepLinkError: StateFlow<String?> = _deepLinkError.asStateFlow()

    /** Where the Supabase setup guide lives, shown by the not-configured UI. */
    val setupGuidePath: String = backendStatus.setupGuidePath()

    private val _showOnboarding = MutableStateFlow(false)

    /** True until the first-run introduction has been completed once. */
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private var lastUserId: String? = null

    init {
        viewModelScope.launch {
            _showOnboarding.value = !onboardingStore.hasSeen()
            combine(
                authRepository.observeAuthState(),
                profileRepository.observeActiveProfile(),
            ) { authState, activeProfile -> authState to activeProfile }
                .collect { (authState, activeProfile) ->
                    _gate.value = when (authState) {
                        AuthState.Loading -> AppGate.Loading

                        AuthState.BackendNotConfigured -> AppGate.BackendNotConfigured

                        AuthState.SignedOut -> AppGate.SignedOut

                        is AuthState.SignedIn -> {
                            onSignedIn(authState.user.id)
                            if (activeProfile == null) {
                                AppGate.NeedsProfile
                            } else {
                                AppGate.Ready(activeProfile)
                            }
                        }
                    }
                }
        }
    }

    /**
     * Pulls everything that follows the account once per signed-in user, then
     * opens the Realtime channel so resume positions and notifications stay in
     * step with the user's other devices.
     *
     * Every call is best-effort: with no backend configured, or offline, the
     * app keeps working from what is on the device.
     */
    private fun onSignedIn(userId: String) {
        if (userId == lastUserId) return
        lastUserId = userId
        viewModelScope.launch {
            profileRepository.refreshProfiles()
            preferencesRepository.syncFromBackend()
            myListRepository.sync()
            watchHistoryRepository.sync()
            notificationRepository.refresh()
            runCatching { realtimeSync.start() }
        }
    }

    /** Closes the Realtime channel when the app goes to the background. */
    fun onAppBackgrounded() {
        viewModelScope.launch { runCatching { realtimeSync.stop() } }
    }

    /** Reopens the Realtime channel when the app returns to the foreground. */
    fun onAppForegrounded() {
        if (lastUserId == null) return
        viewModelScope.launch {
            runCatching { realtimeSync.start() }
            runCatching { notificationRepository.refresh() }
        }
    }

    /**
     * Completes a Google sign-in from the `velora://login-callback` deep link.
     * Supabase returns the tokens in the URL fragment; the repository verifies
     * them against the backend before the session is trusted.
     */
    fun onAuthRedirect(url: String) {
        viewModelScope.launch {
            when (val result = authRepository.completeSignIn(url)) {
                is VeloraResult.Success -> _deepLinkError.value = null
                is VeloraResult.Error -> _deepLinkError.value = result.message
                VeloraResult.Loading -> Unit
            }
        }
    }

    fun clearDeepLinkError() {
        _deepLinkError.value = null
    }

    /** Called once the first-run introduction has been finished or skipped. */
    fun onOnboardingFinished() {
        _showOnboarding.value = false
    }
}
