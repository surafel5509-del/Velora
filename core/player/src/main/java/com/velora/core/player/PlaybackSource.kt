package com.velora.core.player

import com.velora.core.player.framextv.FrameXtvEmbedRequest

/**
 * Where the video comes from.
 *
 * Velora plays from exactly two places, both legal by design:
 *
 *  * [FrameXtv] — the frameXTV iframe embed, rendered by the hardened WebView
 *    in this module. Only point it at content you own or are licensed to
 *    stream — Velora ships no catalog of its own.
 *  * [DirectStream] — a plain HLS/MP4 URL played by Media3 ExoPlayer. These
 *    URLs come from the `stream-url` Edge Function, which signs and expires
 *    them, so no long-lived link ever ships in the app.
 */
sealed interface PlaybackSource {

    /** Title shown in the player chrome and in the PiP/notification later. */
    val title: String

    /** frameXTV iframe embed. */
    data class FrameXtv(
        val request: FrameXtvEmbedRequest,
        override val title: String,
    ) : PlaybackSource

    /** Direct HLS or MP4 stream played by ExoPlayer. */
    data class DirectStream(
        val url: String,
        override val title: String,
        /** Position to resume from, in seconds. */
        val startPositionSeconds: Long = 0L,
        /** Subtitle tracks to offer, language tag to label. */
        val subtitles: List<SubtitleTrack> = emptyList(),
    ) : PlaybackSource
}

/** A side-loaded subtitle track for [PlaybackSource.DirectStream]. */
data class SubtitleTrack(
    val language: String,
    val label: String,
    val url: String,
)
