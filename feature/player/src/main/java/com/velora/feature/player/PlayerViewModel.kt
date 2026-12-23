package com.velora.feature.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.velora.core.common.VeloraResult
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.PlaybackProgress
import com.velora.core.domain.repository.MediaRepository
import com.velora.core.domain.repository.PlaybackProgressRepository
import com.velora.core.player.PlaybackSource
import com.velora.core.player.framextv.FrameXtvCommand
import com.velora.core.player.framextv.FrameXtvEmbedRequest
import com.velora.core.player.framextv.FrameXtvEvent
import com.velora.core.player.framextv.FrameXtvMirrors
import com.velora.core.player.framextv.FrameXtvProvider
import com.velora.core.player.framextv.FrameXtvUrlBuilder
import com.velora.core.player.security.BlockedEvent
import com.velora.core.player.security.MaliciousRedirectBlocker
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val mediaRepository: MediaRepository,
    private val progressRepository: PlaybackProgressRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val mediaId: String = savedStateHandle.get<String>(ARG_MEDIA_ID).orEmpty()
    private val initialSeason: Int? = savedStateHandle.get<Int>(ARG_SEASON)?.takeIf { it > 0 }
    private val initialEpisode: Int? = savedStateHandle.get<Int>(ARG_EPISODE)?.takeIf { it > 0 }

    private val _uiState = MutableStateFlow(PlayerUiState(mediaId = mediaId))
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    /** Commands destined for the frameXTV WebView bridge. */
    private val _commands = MutableSharedFlow<FrameXtvCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<FrameXtvCommand> = _commands.asSharedFlow()

    /**
     * One blocker instance for the whole player session, so counts and events
     * survive provider and mirror switches.
     */
    val redirectBlocker: MaliciousRedirectBlocker = MaliciousRedirectBlocker()

    private var details: MediaDetails? = null
    private var hideControlsJob: Job? = null
    private var lastSavedAtSeconds: Long = -1L

    init {
        load()
    }

    // -- loading -------------------------------------------------------------

    fun load() {
        if (mediaId.isBlank()) {
            _uiState.update {
                it.copy(isLoading = false, error = "This title could not be opened.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }

            val result = mediaRepository.getDetails(mediaId)
            val loaded = when (result) {
                is VeloraResult.Success -> result.data
                is VeloraResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                    return@launch
                }
                VeloraResult.Loading -> return@launch
            }
            details = loaded

            val season = initialSeason ?: loaded.seasons.firstOrNull()?.seasonNumber
            val episode = initialEpisode
                ?: if (season != null) {
                    loaded.seasons.firstOrNull { it.seasonNumber == season }
                        ?.episodes?.firstOrNull()?.episodeNumber
                } else {
                    null
                }

            val saved = progressRepository.get(mediaId, season, episode)
            val resumeSeconds = saved?.positionSeconds ?: 0L

            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = null,
                    title = loaded.item.title,
                    subtitleLine = episodeLabel(loaded, season, episode),
                    seasonNumber = season,
                    episodeNumber = episode,
                    startPositionSeconds = resumeSeconds,
                    positionSeconds = resumeSeconds,
                    durationSeconds = saved?.durationSeconds ?: 0L,
                    nextEpisodeLabel = nextEpisodeLabel(loaded, season, episode),
                    availableSubtitleLanguages = subtitleLanguages(loaded),
                )
            }
            buildSource(resumeSeconds)
        }
    }

    /** Rebuilds the playback source after a provider, mirror or episode change. */
    private fun buildSource(resumeSeconds: Long) {
        val current = _uiState.value
        val item = details?.item ?: return
        val streamUrl = item.streamUrl

        if (!streamUrl.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    kind = PlayerKind.DIRECT_STREAM,
                    directStreamUrl = streamUrl,
                    embedUrl = null,
                    startPositionSeconds = resumeSeconds,
                    isBuffering = true,
                    error = null,
                )
            }
            return
        }

        val request = FrameXtvEmbedRequest(
            tmdbId = item.tmdbId,
            season = current.seasonNumber,
            episode = current.episodeNumber,
            autoplay = true,
            muted = false,
            startSeconds = resumeSeconds.takeIf { it > 0L }?.toInt(),
            speed = current.speed.toDouble().takeIf { it != 1.0 },
            controls = true,
            provider = current.provider,
            title = item.title,
            posterUrl = item.posterPath,
            backdropUrl = item.backdropPath,
            resumeFraction = current.progressFraction.toDouble().takeIf { it > 0.0 },
            skipIntro = false,
            autoSkipIntro = true,
            origin = current.mirrorOrigin,
        )
        _uiState.update {
            it.copy(
                kind = PlayerKind.FRAME_XTV,
                embedUrl = FrameXtvUrlBuilder.build(request),
                directStreamUrl = null,
                startPositionSeconds = resumeSeconds,
                isBuffering = true,
                error = null,
            )
        }
    }

    /** The source the player UI should render right now. */
    fun currentSource(): PlaybackSource? {
        val state = _uiState.value
        return when (state.kind) {
            PlayerKind.DIRECT_STREAM -> state.directStreamUrl?.let { url ->
                PlaybackSource.DirectStream(
                    url = url,
                    title = state.title,
                    startPositionSeconds = state.startPositionSeconds,
                )
            }
            PlayerKind.FRAME_XTV -> null // rendered by VeloraFrameXtvWebView
        }
    }

    // -- playback controls ---------------------------------------------------

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isPlaying) pause() else play()
    }

    fun play() {
        _uiState.update { it.copy(isPlaying = true) }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) emit(FrameXtvCommand.Play)
        scheduleControlsHide()
    }

    fun pause() {
        _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) emit(FrameXtvCommand.Pause)
        saveProgress()
    }

    fun seekTo(seconds: Long) {
        val clamped = seconds.coerceIn(0L, _uiState.value.durationSeconds.takeIf { it > 0 } ?: seconds)
        _uiState.update { it.copy(positionSeconds = clamped) }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) {
            emit(FrameXtvCommand.Seek(clamped.toDouble()))
        }
    }

    fun seekBy(deltaSeconds: Long) {
        val state = _uiState.value
        val target = (state.positionSeconds + deltaSeconds).coerceAtLeast(0L)
        seekTo(target)
        if (state.kind == PlayerKind.FRAME_XTV) {
            emit(FrameXtvCommand.SeekBy(deltaSeconds.toDouble()))
        }
    }

    fun setSpeed(speed: Float) {
        _uiState.update { it.copy(speed = speed) }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) {
            emit(FrameXtvCommand.SetSpeed(speed.toDouble()))
        }
    }

    fun setProvider(provider: FrameXtvProvider) {
        if (_uiState.value.provider == provider) return
        _uiState.update { it.copy(provider = provider, isBuffering = true, error = null) }
        val resume = _uiState.value.positionSeconds
        buildSource(resume)
    }

    fun setSubtitle(language: String?) {
        _uiState.update { it.copy(subtitleLanguage = language) }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) {
            emit(FrameXtvCommand.SetSubtitle(language))
        }
    }

    fun setQuality(trackId: String?) {
        _uiState.update { it.copy(selectedQualityId = trackId) }
    }

    fun setAudio(trackId: String?) {
        _uiState.update { it.copy(selectedAudioId = trackId) }
    }

    fun skipIntro() {
        val target = SKIP_INTRO_SECONDS
        _uiState.update { it.copy(showSkipIntro = false) }
        seekTo(target)
        emit(FrameXtvCommand.Seek(target.toDouble()))
    }

    /**
     * Hands touches to the embed (and back). Useful when a provider requires a
     * tap on its own play button. The redirect blocker is unaffected — it
     * works at the WebView level, not at the touch level.
     */
    fun toggleEmbedInteraction() {
        _uiState.update {
            it.copy(
                embedInteractionEnabled = !it.embedInteractionEnabled,
                controlsVisible = true,
            )
        }
    }

    fun toggleControls() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
        if (_uiState.value.controlsVisible) scheduleControlsHide()
    }

    fun showControls() {
        _uiState.update { it.copy(controlsVisible = true) }
        scheduleControlsHide()
    }

    private fun scheduleControlsHide() {
        hideControlsJob?.cancel()
        hideControlsJob = viewModelScope.launch {
            delay(CONTROLS_AUTO_HIDE_MILLIS)
            if (_uiState.value.isPlaying) {
                _uiState.update { it.copy(controlsVisible = false) }
            }
        }
    }

    // -- episodes ------------------------------------------------------------

    fun playNextEpisode() {
        val loaded = details ?: return
        val state = _uiState.value
        val season = state.seasonNumber ?: return
        val episode = state.episodeNumber ?: return
        val episodes = loaded.seasons.firstOrNull { it.seasonNumber == season }?.episodes.orEmpty()
        val next = episodes.firstOrNull { it.episodeNumber == episode + 1 }
        if (next != null) {
            switchEpisode(season, next.episodeNumber)
        } else {
            val nextSeason = loaded.seasons.firstOrNull { it.seasonNumber == season + 1 }
            val firstOfNextSeason = nextSeason?.episodes?.firstOrNull()
            if (nextSeason != null && firstOfNextSeason != null) {
                switchEpisode(nextSeason.seasonNumber, firstOfNextSeason.episodeNumber)
            } else {
                _uiState.update { it.copy(message = "You have reached the last episode.") }
            }
        }
    }

    /** Moves to another episode of the open series. */
    fun switchEpisode(season: Int, episode: Int) {
        val loaded = details ?: return
        saveProgress()
        viewModelScope.launch {
            val saved = progressRepository.get(mediaId, season, episode)
            val resume = saved?.positionSeconds ?: 0L
            _uiState.update {
                it.copy(
                    seasonNumber = season,
                    episodeNumber = episode,
                    subtitleLine = episodeLabel(loaded, season, episode),
                    nextEpisodeLabel = nextEpisodeLabel(loaded, season, episode),
                    positionSeconds = resume,
                    startPositionSeconds = resume,
                    durationSeconds = saved?.durationSeconds ?: 0L,
                    isBuffering = true,
                    error = null,
                    showSkipIntro = true,
                )
            }
            if (_uiState.value.kind == PlayerKind.FRAME_XTV && resume == 0L) {
                emit(FrameXtvCommand.SetEpisode(season, episode))
            }
            buildSource(resume)
        }
    }

    // -- events from the two engines ----------------------------------------

    fun onFrameXtvEvent(event: FrameXtvEvent) {
        when (event) {
            is FrameXtvEvent.Ready -> _uiState.update {
                it.copy(
                    isBuffering = false,
                    durationSeconds = event.durationSeconds?.toLong() ?: it.durationSeconds,
                    showSkipIntro = it.seasonNumber != null,
                )
            }

            is FrameXtvEvent.Progress -> {
                val position = event.positionSeconds.toLong()
                val duration = event.durationSeconds?.toLong() ?: _uiState.value.durationSeconds
                _uiState.update {
                    it.copy(
                        isBuffering = false,
                        positionSeconds = position,
                        durationSeconds = duration,
                        isPlaying = true,
                        showSkipIntro = it.seasonNumber != null && position < SKIP_INTRO_SECONDS,
                    )
                }
                maybeSaveProgress(position, duration)
            }

            is FrameXtvEvent.EpisodeChange -> {
                val season = event.season
                val episode = event.episode
                if (season != null && episode != null) {
                    _uiState.update { it.copy(seasonNumber = season, episodeNumber = episode) }
                }
            }

            FrameXtvEvent.Playing -> _uiState.update { it.copy(isPlaying = true) }
            FrameXtvEvent.Paused -> {
                _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
                saveProgress()
            }

            FrameXtvEvent.Ended -> {
                _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
                saveProgress(finished = true)
            }

            is FrameXtvEvent.State -> _uiState.update {
                it.copy(
                    positionSeconds = event.positionSeconds?.toLong() ?: it.positionSeconds,
                    durationSeconds = event.durationSeconds?.toLong() ?: it.durationSeconds,
                    isPlaying = event.isPlaying ?: it.isPlaying,
                )
            }

            FrameXtvEvent.TimedOut -> onPlaybackError(
                "The stream did not start. Try another provider or mirror."
            )

            is FrameXtvEvent.Unknown -> Unit
        }
    }

    /** Progress reported by ExoPlayer (direct streams). */
    fun onDirectProgress(positionSeconds: Long, durationSeconds: Long, isPlaying: Boolean) {
        _uiState.update {
            it.copy(
                positionSeconds = positionSeconds,
                durationSeconds = if (durationSeconds > 0) durationSeconds else it.durationSeconds,
                isPlaying = isPlaying,
                isBuffering = false,
                showSkipIntro = it.seasonNumber != null && positionSeconds < SKIP_INTRO_SECONDS,
            )
        }
        maybeSaveProgress(positionSeconds, durationSeconds)
    }

    fun onDirectReady() {
        _uiState.update { it.copy(isBuffering = false, isPlaying = true) }
    }

    fun onDirectEnded() {
        _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
        saveProgress(finished = true)
    }

    fun onPlaybackError(message: String) {
        _uiState.update {
            it.copy(isBuffering = false, isPlaying = false, error = message, controlsVisible = true)
        }
    }

    fun onHostPageReady() {
        // The shell loaded; the embed itself reports `frameXTV:ready`.
    }

    // -- malicious redirect reporting ---------------------------------------

    fun onBlocked(event: BlockedEvent) {
        _uiState.update { state ->
            state.copy(
                blockedCount = redirectBlocker.blockedCount(),
                blockedEvents = redirectBlocker.blockedEvents(),
                lastBlocked = event,
            )
        }
    }

    fun toggleShieldPanel() {
        _uiState.update { it.copy(showShieldPanel = !it.showShieldPanel) }
    }

    fun dismissMessage() {
        _uiState.update { it.copy(message = null, lastBlocked = null) }
    }

    // -- error recovery ------------------------------------------------------

    /** Moves to the next frameXTV mirror and reloads. */
    fun tryNextMirror() {
        val next = FrameXtvMirrors.next(_uiState.value.mirrorOrigin)
        _uiState.update {
            it.copy(
                mirrorOrigin = next,
                retryCount = it.retryCount + 1,
                isBuffering = true,
                error = null,
            )
        }
        buildSource(_uiState.value.positionSeconds)
    }

    /** Moves to the next streaming provider and reloads. */
    fun tryNextProvider() {
        val providers = FrameXtvProvider.entries
        val index = providers.indexOf(_uiState.value.provider)
        val next = providers[(index + 1) % providers.size]
        setProvider(next)
    }

    fun retry() {
        _uiState.update {
            it.copy(isBuffering = true, error = null, retryCount = it.retryCount + 1)
        }
        if (_uiState.value.kind == PlayerKind.FRAME_XTV) {
            _commands.tryEmit(FrameXtvCommand.Restart)
        }
        buildSource(_uiState.value.positionSeconds)
    }

    // -- progress persistence ------------------------------------------------

    private fun maybeSaveProgress(position: Long, duration: Long) {
        if (position <= 0L || duration <= 0L) return
        if (position - lastSavedAtSeconds < SAVE_EVERY_SECONDS) return
        lastSavedAtSeconds = position
        persist(position, duration)
    }

    /** Saves the current position immediately (pause, exit, episode switch). */
    fun saveProgress(finished: Boolean = false) {
        val state = _uiState.value
        val position = if (finished) state.durationSeconds else state.positionSeconds
        val duration = state.durationSeconds
        if (position <= 0L || duration <= 0L) return
        persist(position, duration)
    }

    private fun persist(position: Long, duration: Long) {
        val state = _uiState.value
        viewModelScope.launch {
            progressRepository.save(
                PlaybackProgress(
                    mediaId = mediaId,
                    positionSeconds = position,
                    durationSeconds = duration,
                    seasonNumber = state.seasonNumber,
                    episodeNumber = state.episodeNumber,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            )
        }
    }

    override fun onCleared() {
        saveProgress()
        super.onCleared()
    }

    private fun emit(command: FrameXtvCommand) {
        _commands.tryEmit(command)
    }

    // -- helpers -------------------------------------------------------------

    private fun episodeLabel(details: MediaDetails?, season: Int?, episode: Int?): String? {
        if (details == null || season == null || episode == null) return null
        val seasonModel = details.seasons.firstOrNull { it.seasonNumber == season } ?: return null
        val episodeModel = seasonModel.episodes.firstOrNull { it.episodeNumber == episode }
        val name = episodeModel?.title
        return if (name.isNullOrBlank()) {
            "Season $season · Episode $episode"
        } else {
            "S$season · E$episode · $name"
        }
    }

    private fun nextEpisodeLabel(details: MediaDetails?, season: Int?, episode: Int?): String? {
        if (details == null || season == null || episode == null) return null
        val episodes = details.seasons.firstOrNull { it.seasonNumber == season }?.episodes.orEmpty()
        val next = episodes.firstOrNull { it.episodeNumber == episode + 1 }
        if (next != null) {
            return "Next: E${next.episodeNumber}" + (next.title?.let { " · $it" } ?: "")
        }
        val nextSeason = details.seasons.firstOrNull { it.seasonNumber == season + 1 }
        val first = nextSeason?.episodes?.firstOrNull()
        return if (nextSeason != null && first != null) {
            "Next: S${nextSeason.seasonNumber} · E${first.episodeNumber}"
        } else {
            null
        }
    }

    private fun subtitleLanguages(details: MediaDetails?): List<String> {
        // Subtitle tracks come from the stream itself: frameXTV reports its
        // own list at runtime and direct streams expose theirs through
        // ExoPlayer. Until one is known, offer the title language plus the two
        // the app itself is localised in.
        val languages = mutableListOf<String>()
        details?.item?.language?.takeIf { it.isNotBlank() }?.let { languages += it }
        if (!languages.contains("am")) languages += "am"
        if (!languages.contains("en")) languages += "en"
        return languages
    }

    companion object {
        const val ARG_MEDIA_ID = "mediaId"
        const val ARG_SEASON = "season"
        const val ARG_EPISODE = "episode"

        /** Controls fade out after this long while playing. */
        const val CONTROLS_AUTO_HIDE_MILLIS = 3_500L

        /** Resume position is written at most this often. */
        const val SAVE_EVERY_SECONDS = 10L

        /** Length of the intro that "Skip intro" jumps over, in seconds. */
        const val SKIP_INTRO_SECONDS = 85L
    }
}
