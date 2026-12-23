package com.velora.core.player.media

import android.content.Context
import androidx.annotation.OptIn as AndroidXOptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.PlayerView
import com.velora.core.player.PlaybackSource

/** One selectable track (video quality, audio language or subtitle). */
data class SelectableTrack(
    /** Stable id used when applying the selection. */
    val id: String,
    /** What the user sees, e.g. "1080p", "Amharic", "English (CC)". */
    val label: String,
    /** Language tag when the track has one. */
    val language: String?,
)

/** Everything the player UI needs to render its track pickers. */
data class AvailableTracks(
    val videoQualities: List<SelectableTrack> = emptyList(),
    val audioTracks: List<SelectableTrack> = emptyList(),
    val subtitleTracks: List<SelectableTrack> = emptyList(),
)

/**
 * Owns an [ExoPlayer] instance for [PlaybackSource.DirectStream] playback:
 * adaptive HLS out of the box, track selection for quality/audio/subtitles,
 * playback speed and resume position.
 */
@AndroidXOptIn(UnstableApi::class)
class VeloraExoPlayerController(context: Context) {

    /** Exposed so the view can attach its surface. */
    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setTrackSelector(DefaultTrackSelector(context))
        .build()

    /** Loads a stream and prepares it, resuming at the requested position. */
    fun prepare(source: PlaybackSource.DirectStream, playWhenReady: Boolean) {
        val item = ExoMediaItem.fromUri(source.url)
        player.setMediaItem(item)
        player.playWhenReady = playWhenReady
        if (source.startPositionSeconds > 0L) {
            player.seekTo(source.startPositionSeconds * 1000L)
        }
        player.prepare()
    }

    fun play() {
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun seekTo(seconds: Long) {
        player.seekTo(seconds.coerceAtLeast(0L) * 1000L)
    }

    fun seekBy(deltaSeconds: Long) {
        val target = (player.currentPosition + deltaSeconds * 1000L).coerceAtLeast(0L)
        player.seekTo(target)
    }

    /** Playback speed, e.g. 0.5f, 1f, 1.5f, 2f. */
    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed.coerceIn(0.25f, 3f))
    }

    fun setVolume(volume: Float) {
        player.volume = volume.coerceIn(0f, 1f)
    }

    val positionSeconds: Long get() = player.currentPosition / 1000L

    val durationSeconds: Long
        get() = player.duration.let { if (it == C.TIME_UNSET) 0L else it / 1000L }

    val isPlaying: Boolean get() = player.isPlaying

    /** Reads the tracks the current stream actually offers. */
    fun availableTracks(): AvailableTracks {
        val current: Tracks = player.currentTracks
        val qualities = mutableListOf<SelectableTrack>()
        val audio = mutableListOf<SelectableTrack>()
        val subtitles = mutableListOf<SelectableTrack>()

        current.groups.forEachIndexed { groupIndex, group ->
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    val label = when {
                        format.height > 0 -> "${format.height}p"
                        !format.label.isNullOrBlank() -> format.label.orEmpty()
                        else -> "Auto"
                    }
                    qualities += SelectableTrack("$groupIndex:$i", label, format.language)
                }

                C.TRACK_TYPE_AUDIO -> for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    audio += SelectableTrack(
                        id = "$groupIndex:$i",
                        label = format.label?.takeIf { it.isNotBlank() }
                            ?: format.language?.uppercase()
                            ?: "Audio ${i + 1}",
                        language = format.language,
                    )
                }

                C.TRACK_TYPE_TEXT -> for (i in 0 until group.length) {
                    if (!group.isTrackSupported(i)) continue
                    val format = group.getTrackFormat(i)
                    subtitles += SelectableTrack(
                        id = "$groupIndex:$i",
                        label = format.label?.takeIf { it.isNotBlank() }
                            ?: format.language?.uppercase()
                            ?: "Subtitle ${i + 1}",
                        language = format.language,
                    )
                }

                else -> Unit
            }
        }
        return AvailableTracks(
            videoQualities = qualities.distinctBy { it.label },
            audioTracks = audio,
            subtitleTracks = subtitles,
        )
    }

    /**
     * Applies a track picked from [availableTracks]. Passing null for
     * [trackId] returns that type to automatic (adaptive) selection; for text,
     * null turns subtitles off.
     */
    fun selectTrack(trackType: Int, trackId: String?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (trackId == null) {
            builder.clearOverridesOfType(trackType)
            builder.setTrackTypeDisabled(trackType, trackType == C.TRACK_TYPE_TEXT)
            player.trackSelectionParameters = builder.build()
            return
        }

        val groupIndex = trackId.substringBefore(':').toIntOrNull() ?: return
        val trackIndex = trackId.substringAfter(':').toIntOrNull() ?: return
        val group = player.currentTracks.groups.getOrNull(groupIndex) ?: return

        builder.setTrackTypeDisabled(trackType, false)
        builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
        player.trackSelectionParameters = builder.build()
    }

    /** Disables subtitles entirely. */
    fun disableSubtitles() = selectTrack(C.TRACK_TYPE_TEXT, null)

    fun addListener(listener: Player.Listener) {
        player.addListener(listener)
    }

    fun removeListener(listener: Player.Listener) {
        player.removeListener(listener)
    }

    fun release() {
        player.release()
    }
}

/** Remembers an ExoPlayer controller bound to the composition's lifecycle. */
@Composable
fun rememberExoPlayerController(): VeloraExoPlayerController {
    val context = LocalContext.current
    val controller = remember { VeloraExoPlayerController(context.applicationContext) }
    DisposableEffect(controller) {
        onDispose { controller.release() }
    }
    return controller
}

/**
 * Renders the ExoPlayer video surface. Velora draws its own controls on top,
 * so the built-in [PlayerView] controller is disabled.
 */
@AndroidXOptIn(UnstableApi::class)
@Composable
fun VeloraExoPlayerView(
    controller: VeloraExoPlayerController,
    source: PlaybackSource.DirectStream,
    onReady: () -> Unit,
    onEnded: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnReady = rememberUpdatedState(onReady)
    val currentOnEnded = rememberUpdatedState(onEnded)
    val currentOnError = rememberUpdatedState(onError)

    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                player = controller.player
                setBackgroundColor(android.graphics.Color.BLACK)
            }
        },
        update = { view -> view.player = controller.player },
    )

    LaunchedEffect(controller, source.url) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> currentOnReady.value.invoke()
                    Player.STATE_ENDED -> currentOnEnded.value.invoke()
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                currentOnError.value.invoke(
                    error.cause?.message ?: error.message ?: "This stream could not be played."
                )
            }
        }
        controller.addListener(listener)
        controller.prepare(source, playWhenReady = true)
    }
}
