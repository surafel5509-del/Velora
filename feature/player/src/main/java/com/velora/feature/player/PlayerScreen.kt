package com.velora.feature.player

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraSecondaryButton
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.player.PlaybackSource
import com.velora.core.player.framextv.FrameXtvEvent
import com.velora.core.player.framextv.FrameXtvProvider
import com.velora.core.player.media.VeloraExoPlayerView
import com.velora.core.player.media.rememberExoPlayerController
import com.velora.core.player.web.VeloraFrameXtvWebView
import com.velora.core.player.web.rememberPlayerWebViewController
import kotlinx.coroutines.delay

/**
 * Full-screen player.
 *
 * Renders either the hardened frameXTV WebView (default) or the Media3
 * ExoPlayer surface for direct streams, with Velora's own controls on top:
 * double-tap seek, brightness and volume swipes, speed / provider / subtitle /
 * quality / audio pickers, skip intro, next episode, resume, and a shield that
 * reports every malicious redirect the player refused.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }

    val webViewController = rememberPlayerWebViewController()
    val exoController = rememberExoPlayerController()
    var openPanel by remember { mutableStateOf(PlayerPanel.NONE) }
    var brightness by remember { mutableStateOf(currentBrightness(activity)) }

    // Keep the screen awake and go immersive while the player is open.
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            viewModel.saveProgress()
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // frameXTV commands travel through the WebView bridge.
    LaunchedEffect(Unit) {
        viewModel.commands.collect { command -> webViewController.send(command) }
    }

    // Direct streams: mirror ExoPlayer state into the UI state once a second.
    LaunchedEffect(state.kind, state.directStreamUrl) {
        if (state.kind != PlayerKind.DIRECT_STREAM) return@LaunchedEffect
        while (true) {
            delay(1000)
            viewModel.onDirectProgress(
                positionSeconds = exoController.positionSeconds,
                durationSeconds = exoController.durationSeconds,
                isPlaying = exoController.isPlaying,
            )
        }
    }

    // Direct streams: keep the engine in sync with play/pause, seek and speed.
    LaunchedEffect(state.kind, state.isPlaying) {
        if (state.kind != PlayerKind.DIRECT_STREAM) return@LaunchedEffect
        if (state.isPlaying) exoController.play() else exoController.pause()
    }
    LaunchedEffect(state.kind, state.speed) {
        if (state.kind == PlayerKind.DIRECT_STREAM) exoController.setSpeed(state.speed)
    }
    LaunchedEffect(state.kind, state.selectedQualityId) {
        if (state.kind == PlayerKind.DIRECT_STREAM) {
            exoController.selectTrack(
                androidx.media3.common.C.TRACK_TYPE_VIDEO,
                state.selectedQualityId,
            )
        }
    }
    LaunchedEffect(state.kind, state.selectedAudioId) {
        if (state.kind == PlayerKind.DIRECT_STREAM) {
            exoController.selectTrack(
                androidx.media3.common.C.TRACK_TYPE_AUDIO,
                state.selectedAudioId,
            )
        }
    }

    // Surface blocked redirects as a quiet, non-blocking notice.
    LaunchedEffect(state.lastBlocked) {
        val blocked = state.lastBlocked ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            "Blocked: ${blocked.reason.label().lowercase()}"
        )
        viewModel.dismissMessage()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when {
            state.isLoading -> LoadingState(title = state.title)

            state.error != null -> ErrorState(
                message = state.error.orEmpty(),
                onRetry = viewModel::retry,
                onNextProvider = viewModel::tryNextProvider,
                onNextMirror = viewModel::tryNextMirror,
                onBack = onBack,
            )

            state.kind == PlayerKind.FRAME_XTV && state.embedUrl != null ->
                VeloraFrameXtvWebView(
                    embedUrl = state.embedUrl.orEmpty(),
                    blocker = viewModel.redirectBlocker,
                    controller = webViewController,
                    onEvent = { event: FrameXtvEvent -> viewModel.onFrameXtvEvent(event) },
                    onBlocked = viewModel::onBlocked,
                    onHostPageReady = viewModel::onHostPageReady,
                    onError = viewModel::onPlaybackError,
                    modifier = Modifier.fillMaxSize(),
                )

            else -> {
                // currentSource() is typed as the sealed PlaybackSource, so it has
                // to be narrowed to DirectStream before ExoPlayer can use it.
                val directSource = viewModel.currentSource() as? PlaybackSource.DirectStream
                if (state.kind == PlayerKind.DIRECT_STREAM && directSource != null) {
                    VeloraExoPlayerView(
                        controller = exoController,
                        source = directSource,
                        onReady = viewModel::onDirectReady,
                        onEnded = viewModel::onDirectEnded,
                        onError = viewModel::onPlaybackError,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LoadingState(title = state.title)
                }
            }
        }

        // Gesture layer: tap, double-tap seek, brightness and volume swipes.
        // It is removed while the user has handed touches to the embed.
        if (state.hasVideo && !state.embedInteractionEnabled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        playerGestureModifier(
                            onTap = viewModel::toggleControls,
                            onDoubleTapSeek = { delta ->
                                viewModel.seekBy(delta)
                                if (state.kind == PlayerKind.DIRECT_STREAM) {
                                    exoController.seekBy(delta)
                                }
                                viewModel.showControls()
                            },
                            onBrightnessDelta = { delta ->
                                val updated = (brightness + delta).coerceIn(0.01f, 1f)
                                brightness = updated
                                applyBrightness(activity, updated)
                            },
                            onVolumeDelta = { delta -> adjustVolume(context, delta) },
                        )
                    )
            )
        }

        if (state.hasVideo && !state.embedInteractionEnabled) {
            PlayerControlsOverlay(
                state = state,
                visible = state.controlsVisible,
                onBack = onBack,
                onPlayPause = {
                    viewModel.togglePlayPause()
                    viewModel.showControls()
                },
                onSeekBy = { delta ->
                    viewModel.seekBy(delta)
                    if (state.kind == PlayerKind.DIRECT_STREAM) exoController.seekBy(delta)
                },
                onSeekTo = { seconds ->
                    viewModel.seekTo(seconds)
                    if (state.kind == PlayerKind.DIRECT_STREAM) exoController.seekTo(seconds)
                },
                onOpenPanel = { panel -> openPanel = panel },
                onSkipIntro = {
                    viewModel.skipIntro()
                    if (state.kind == PlayerKind.DIRECT_STREAM) {
                        exoController.seekTo(PlayerViewModel.SKIP_INTRO_SECONDS)
                    }
                },
                onNextEpisode = viewModel::playNextEpisode,
                onToggleEmbedInteraction = viewModel::toggleEmbedInteraction,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // While the embed owns the touches, offer the way back.
        if (state.hasVideo && state.embedInteractionEnabled) {
            PlayerChip(
                label = "Use Velora controls",
                onClick = viewModel::toggleEmbedInteraction,
                highlighted = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(VeloraSpacing.Large),
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(VeloraSpacing.Large),
        )
    }

    // -- pickers -------------------------------------------------------------

    when (openPanel) {
        PlayerPanel.SPEED -> PlayerOptionDialog(
            title = "Playback speed",
            options = PLAYBACK_SPEEDS.map { speed ->
                PlayerOption(
                    id = speed.toString(),
                    label = speedLabel(speed),
                    selected = state.speed == speed,
                )
            },
            onSelect = { id ->
                id.toFloatOrNull()?.let { viewModel.setSpeed(it) }
                openPanel = PlayerPanel.NONE
            },
            onDismiss = { openPanel = PlayerPanel.NONE },
        )

        PlayerPanel.PROVIDER -> PlayerOptionDialog(
            title = "Streaming provider",
            options = FrameXtvProvider.entries.map { provider ->
                PlayerOption(
                    id = provider.wire,
                    label = provider.label,
                    selected = state.provider == provider,
                )
            },
            onSelect = { id ->
                FrameXtvProvider.entries
                    .firstOrNull { it.wire == id }
                    ?.let { viewModel.setProvider(it) }
                openPanel = PlayerPanel.NONE
            },
            onDismiss = { openPanel = PlayerPanel.NONE },
        )

        PlayerPanel.SUBTITLES -> PlayerOptionDialog(
            title = "Subtitles",
            options = buildList {
                add(
                    PlayerOption(
                        id = OFF_ID,
                        label = "Off",
                        selected = state.subtitleLanguage == null,
                    )
                )
                state.availableSubtitleLanguages.forEach { language ->
                    add(
                        PlayerOption(
                            id = language,
                            label = languageLabel(language),
                            selected = state.subtitleLanguage == language,
                        )
                    )
                }
                state.availableTracks.subtitleTracks.forEach { track ->
                    add(
                        PlayerOption(
                            id = track.id,
                            label = track.label,
                            selected = state.subtitleLanguage == track.language,
                        )
                    )
                }
            },
            onSelect = { id ->
                if (id == OFF_ID) {
                    viewModel.setSubtitle(null)
                    if (state.kind == PlayerKind.DIRECT_STREAM) exoController.disableSubtitles()
                } else {
                    viewModel.setSubtitle(id)
                }
                openPanel = PlayerPanel.NONE
            },
            onDismiss = { openPanel = PlayerPanel.NONE },
        )

        PlayerPanel.QUALITY -> PlayerOptionDialog(
            title = "Video quality",
            options = buildList {
                add(
                    PlayerOption(
                        id = AUTO_ID,
                        label = "Auto (adaptive)",
                        selected = state.selectedQualityId == null,
                    )
                )
                state.availableTracks.videoQualities.forEach { track ->
                    add(
                        PlayerOption(
                            id = track.id,
                            label = track.label,
                            selected = state.selectedQualityId == track.id,
                        )
                    )
                }
            },
            onSelect = { id ->
                viewModel.setQuality(id.takeIf { it != AUTO_ID })
                openPanel = PlayerPanel.NONE
            },
            onDismiss = { openPanel = PlayerPanel.NONE },
            emptyMessage = "This stream only offers adaptive quality.",
        )

        PlayerPanel.AUDIO -> PlayerOptionDialog(
            title = "Audio track",
            options = state.availableTracks.audioTracks.map { track ->
                PlayerOption(
                    id = track.id,
                    label = track.label,
                    selected = state.selectedAudioId == track.id,
                )
            },
            onSelect = { id ->
                viewModel.setAudio(id)
                openPanel = PlayerPanel.NONE
            },
            onDismiss = { openPanel = PlayerPanel.NONE },
            emptyMessage = "This stream has a single audio track.",
        )

        PlayerPanel.SHIELD -> ShieldPanelDialog(
            state = state,
            onDismiss = { openPanel = PlayerPanel.NONE },
        )

        PlayerPanel.NONE -> Unit
    }
}

private const val OFF_ID = "off"
private const val AUTO_ID = "auto"

@Composable
private fun LoadingState(title: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            if (title.isNotBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
            Text(
                text = "Securing the stream…",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.7f),
            )
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    onNextProvider: () -> Unit,
    onNextMirror: () -> Unit,
    onBack: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(VeloraSpacing.XXLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = "Playback stopped",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
            )
            VeloraButton(onClick = onRetry) { Text("Try again") }
            VeloraSecondaryButton(onClick = onNextProvider) { Text("Try another provider") }
            VeloraSecondaryButton(onClick = onNextMirror) { Text("Try another mirror") }
            VeloraSecondaryButton(onClick = onBack) { Text("Go back") }
        }
    }
}

/** Language tag shown in the subtitle picker. */
private fun languageLabel(tag: String): String = when (tag.lowercase()) {
    "en" -> "English"
    "am" -> "አማርኛ (Amharic)"
    else -> tag.uppercase()
}

/** Current window brightness, defaulting to a comfortable mid level. */
private fun currentBrightness(activity: Activity?): Float {
    val value = activity?.window?.attributes?.screenBrightness ?: -1f
    return if (value < 0f) 0.5f else value
}

/** Applies the swipe brightness level to the player window only. */
private fun applyBrightness(activity: Activity?, value: Float) {
    val window = activity?.window ?: return
    val attributes = window.attributes
    attributes.screenBrightness = value.coerceIn(0.01f, 1f)
    window.attributes = attributes
}

/** Raises or lowers the media volume by a fraction of the stream maximum. */
private fun adjustVolume(context: Context, delta: Float) {
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val step = (delta * max * 1.5f).toInt()
    if (step == 0) return
    val next = (current + step).coerceIn(0, max)
    audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
}

/** Keeps the player window from dimming mid-film. */
@Suppress("unused")
private fun keepScreenOn(activity: Activity?, enabled: Boolean) {
    if (enabled) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
        activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
