package com.velora.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** One page of the first-run introduction. */
data class OnboardingPage(
    val title: String,
    val body: String,
)

/** Immutable UI state for the introduction. */
data class OnboardingUiState(
    val pages: List<OnboardingPage> = emptyList(),
    val currentPage: Int = 0,
    val finished: Boolean = false,
) {
    val isLastPage: Boolean
        get() = pages.isNotEmpty() && currentPage == pages.lastIndex
}

/**
 * First-run introduction: three short pages, shown once and then never again.
 *
 * The copy stays true to what Velora actually is — a free app for content you
 * are licensed to stream, with profiles and offline downloads.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val onboardingStore: OnboardingStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(pages = DEFAULT_PAGES),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    /** Moves to [page]. */
    fun onPageChanged(page: Int) {
        _uiState.value = _uiState.value.copy(currentPage = page)
    }

    /** Advances, or finishes when already on the last page. */
    fun next() {
        val state = _uiState.value
        if (state.isLastPage) finish() else onPageChanged(state.currentPage + 1)
    }

    /** Skips the rest of the introduction. */
    fun skip() = finish()

    private fun finish() {
        viewModelScope.launch {
            onboardingStore.markSeen()
            _uiState.value = _uiState.value.copy(finished = true)
        }
    }

    companion object {
        /** The three introduction pages. */
        val DEFAULT_PAGES: List<OnboardingPage> = listOf(
            OnboardingPage(
                title = "Stories that light you up",
                body = "Velora is a calm, cinematic home for the films and series you love — " +
                    "free, with no subscription and no ads in the way.",
            ),
            OnboardingPage(
                title = "Your own catalogue, your rules",
                body = "Velora streams the content you own or are licensed to show. " +
                    "Connect your Supabase backend and every title, poster and episode is yours.",
            ),
            OnboardingPage(
                title = "One account, everyone's own space",
                body = "Add a profile for each person, keep the kids profile behind a parental PIN, " +
                    "save titles to My List and pick up on any device.",
            ),
        )
    }
}
