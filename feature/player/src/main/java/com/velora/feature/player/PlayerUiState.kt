package com.velora.feature.player

import com.velora.core.player.framextv.FrameXtvMirrors
import com.velora.core.player.framextv.FrameXtvProvider
import com.velora.core.player.media.AvailableTracks
import com.velora.core.player.security.BlockedEvent

/** Which engine is rendering the video. */
enum class PlayerKind {
    /** Hardened WebView hosting a frameXTV iframe embed. */
    FRAME_XTV,

    /** Media3 ExoPlayer playing a direct HLS/MP4 stream. */
    DIRECT_STREAM,
}

/** Immutable UI state for the full-screen player. */
data class PlayerUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val mediaId: String = "",
    val title: String = "",
    val subtitleLine: String? = null,
    val kind: PlayerKind = PlayerKind.FRAME_XTV,
    /** Fully built frameXTV embed URL (kind = FRAME_XTV). */
    val embedUrl: String? = null,
    /** Direct HLS/MP4 URL (kind = DIRECT_STREAM). */
    val directStreamUrl: String? = null,
    val startPositionSeconds: Long = 0L,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val positionSeconds: Long = 0L,
    val durationSeconds: Long = 0L,
    val controlsVisible: Boolean = true,
    val speed: Float = 1f,
    val provider: FrameXtvProvider = FrameXtvProvider.AUTO,
    val mirrorOrigin: String = FrameXtvMirrors.default,
    /** Selected subtitle language tag, or null when subtitles are off. */
    val subtitleLanguage: String? = null,
    /** Subtitle languages offered by the current stream. */
    val availableSubtitleLanguages: List<String> = emptyList(),
    /** Tracks offered by ExoPlayer (direct streams only). */
    val availableTracks: AvailableTracks = AvailableTracks(),
    val selectedQualityId: String? = null,
    val selectedAudioId: String? = null,
    /** Number of malicious redirects / pop-ups refused so far. */
    val blockedCount: Int = 0,
    /** Most recent refused attempt, shown as a subtle shield notice. */
    val lastBlocked: BlockedEvent? = null,
    /** Full list shown in the shield panel. */
    val blockedEvents: List<BlockedEvent> = emptyList(),
    val showShieldPanel: Boolean = false,
    val showSkipIntro: Boolean = false,
    /** Label of the next episode, when the series has one. */
    val nextEpisodeLabel: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val retryCount: Int = 0,
    val message: String? = null,
    /**
     * When true the gesture layer is removed and touches reach the embed
     * itself, for the rare provider that needs a tap on its own play button.
     * Velora's redirect blocking stays fully active in this mode.
     */
    val embedInteractionEnabled: Boolean = false,
) {
    val hasVideo: Boolean
        get() = !isLoading && error == null &&
            (embedUrl != null || directStreamUrl != null)

    val progressFraction: Float
        get() = if (durationSeconds <= 0L) {
            0f
        } else {
            (positionSeconds.toFloat() / durationSeconds.toFloat()).coerceIn(0f, 1f)
        }
}

/** Which picker dialog is currently open over the video. */
enum class PlayerPanel {
    NONE,
    SPEED,
    PROVIDER,
    SUBTITLES,
    QUALITY,
    AUDIO,
    SHIELD,
}
