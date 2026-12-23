package com.velora.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.player.framextv.FrameXtvProvider

/** Playback speeds offered by the speed picker. */
val PLAYBACK_SPEEDS: List<Float> = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * Player chrome drawn over the video: top bar (back, title, security shield),
 * centre transport controls and the bottom bar with the seek bar, speed,
 * provider, subtitles and next episode.
 */
@Composable
fun PlayerControlsOverlay(
    state: PlayerUiState,
    visible: Boolean,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenPanel: (PlayerPanel) -> Unit,
    onSkipIntro: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleEmbedInteraction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(modifier = Modifier.background(Color.Black.copy(alpha = 0.25f))) {
            // Legibility scrims top and bottom.
            Column(modifier = Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
                            )
                        )
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                )
            }

            Column(modifier = Modifier.matchParentSize()) {
                PlayerTopBar(
                    state = state,
                    onBack = onBack,
                    onOpenShield = { onOpenPanel(PlayerPanel.SHIELD) },
                )
                Spacer(Modifier.weight(1f))
                CenterControls(
                    isPlaying = state.isPlaying,
                    onPlayPause = onPlayPause,
                    onSeekBy = onSeekBy,
                )
                Spacer(Modifier.weight(1f))
                PlayerBottomBar(
                    state = state,
                    onSeekTo = onSeekTo,
                    onOpenPanel = onOpenPanel,
                    onSkipIntro = onSkipIntro,
                    onNextEpisode = onNextEpisode,
                    onToggleEmbedInteraction = onToggleEmbedInteraction,
                )
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    state: PlayerUiState,
    onBack: () -> Unit,
    onOpenShield: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(VeloraSpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = Color.White,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            state.subtitleLine?.let { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        SecurityShieldBadge(blockedCount = state.blockedCount, onClick = onOpenShield)
    }
}

/**
 * Shield indicator. It is always visible in the player and shows how many
 * malicious redirects, pop-ups and forced downloads have been refused — tap it
 * for the full list.
 */
@Composable
private fun SecurityShieldBadge(blockedCount: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(VeloraRadius.Pill))
            .background(
                if (blockedCount > 0) {
                    VeloraPrimary.copy(alpha = 0.85f)
                } else {
                    Color.White.copy(alpha = 0.14f)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = VeloraSpacing.Medium, vertical = VeloraSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.XSmall),
    ) {
        Icon(
            imageVector = Icons.Filled.Security,
            contentDescription = "Blocked threats",
            tint = Color.White,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = if (blockedCount > 0) "$blockedCount blocked" else "Protected",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
        )
    }
}

@Composable
private fun CenterControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = { onSeekBy(-DOUBLE_TAP_SEEK_SECONDS) },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Replay10,
                contentDescription = "Rewind 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.width(VeloraSpacing.Large))
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(VeloraPrimary.copy(alpha = 0.9f))
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(40.dp),
            )
        }
        Spacer(Modifier.width(VeloraSpacing.Large))
        IconButton(
            onClick = { onSeekBy(DOUBLE_TAP_SEEK_SECONDS) },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Forward10,
                contentDescription = "Forward 10 seconds",
                tint = Color.White,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

@Composable
private fun PlayerBottomBar(
    state: PlayerUiState,
    onSeekTo: (Long) -> Unit,
    onOpenPanel: (PlayerPanel) -> Unit,
    onSkipIntro: () -> Unit,
    onNextEpisode: () -> Unit,
    onToggleEmbedInteraction: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(VeloraSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
    ) {
        if (state.showSkipIntro || state.nextEpisodeLabel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small, Alignment.End),
            ) {
                if (state.showSkipIntro) {
                    PlayerChip(label = "Skip intro", onClick = onSkipIntro, highlighted = true)
                }
                state.nextEpisodeLabel?.let { label ->
                    PlayerChip(label = label, onClick = onNextEpisode)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatClock(state.positionSeconds),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
            Slider(
                value = state.positionSeconds.toFloat(),
                onValueChange = { onSeekTo(it.toLong()) },
                valueRange = 0f..(state.durationSeconds.takeIf { it > 0 } ?: 1L).toFloat(),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = VeloraSpacing.Medium),
                colors = SliderDefaults.colors(
                    thumbColor = VeloraAccent,
                    activeTrackColor = VeloraAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                ),
            )
            Text(
                text = if (state.durationSeconds > 0) formatClock(state.durationSeconds) else "--:--",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerChip(
                label = speedLabel(state.speed),
                onClick = { onOpenPanel(PlayerPanel.SPEED) },
            )
            if (state.kind == PlayerKind.FRAME_XTV) {
                PlayerChip(
                    label = state.provider.label,
                    onClick = { onOpenPanel(PlayerPanel.PROVIDER) },
                )
            }
            PlayerChip(
                label = state.subtitleLanguage?.uppercase() ?: "Subtitles",
                onClick = { onOpenPanel(PlayerPanel.SUBTITLES) },
            )
            if (state.kind == PlayerKind.DIRECT_STREAM) {
                PlayerChip(label = "Quality", onClick = { onOpenPanel(PlayerPanel.QUALITY) })
                PlayerChip(label = "Audio", onClick = { onOpenPanel(PlayerPanel.AUDIO) })
            }
            if (state.kind == PlayerKind.FRAME_XTV) {
                PlayerChip(label = "Embed controls", onClick = onToggleEmbedInteraction)
            }
        }
    }
}

/** Small translucent pill used across the player chrome. */
@Composable
fun PlayerChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(VeloraRadius.Pill))
            .background(if (highlighted) VeloraAccent else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = VeloraSpacing.Medium, vertical = VeloraSpacing.Small),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (highlighted) Color.Black else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "1x", "1.5x", "0.5x". */
fun speedLabel(speed: Float): String {
    val text = if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()
    return "${text}x"
}

/** Seconds as `m:ss` or `h:mm:ss`. */
fun formatClock(totalSeconds: Long): String {
    if (totalSeconds <= 0L) return "0:00"
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/** Providers paired with their display labels, for the picker. */
fun providerLabels(): List<Pair<FrameXtvProvider, String>> =
    FrameXtvProvider.entries.map { it to it.label }
