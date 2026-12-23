package com.velora.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.player.security.BlockReason

/** One row in a picker dialog. */
data class PlayerOption(
    val id: String,
    val label: String,
    val selected: Boolean,
)

/**
 * Generic single-choice picker used for speed, provider, subtitles, quality
 * and audio track selection.
 */
@Composable
fun PlayerOptionDialog(
    title: String,
    options: List<PlayerOption>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    emptyMessage: String = "Nothing to choose from yet.",
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            if (options.isEmpty()) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(VeloraSpacing.XSmall),
                ) {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(VeloraRadius.Small))
                                .background(
                                    if (option.selected) {
                                        VeloraPrimary.copy(alpha = 0.18f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { onSelect(option.id) }
                                .padding(VeloraSpacing.Medium),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (option.selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = VeloraAccent,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        },
    )
}

/**
 * The security panel: shows every malicious redirect, pop-up, forced download
 * or blocked request the player has refused during this session.
 */
@Composable
fun ShieldPanelDialog(
    state: PlayerUiState,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = VeloraPrimary,
                )
                Text(
                    text = "Protected playback",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            ) {
                Text(
                    text = if (state.blockedCount == 0) {
                        "Velora is filtering this stream. Nothing suspicious has been " +
                            "blocked yet."
                    } else {
                        "Velora blocked ${state.blockedCount} " +
                            (if (state.blockedCount == 1) "attempt" else "attempts") +
                            " to redirect you away from the player."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.blockedEvents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                        state.blockedEvents.asReversed().forEach { event ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(VeloraRadius.Small))
                                    .background(VeloraPrimary.copy(alpha = 0.10f))
                                    .padding(VeloraSpacing.Medium),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = event.reason.label(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = event.url.ifBlank { "(no address given)" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(VeloraSpacing.Small))

                Text(
                    text = "Blocked by design: pop-ups and new windows, forced downloads, " +
                        "intent:// and market:// links, bare-IP hosts, redirect loops, " +
                        "ad networks, third-party cookies and insecure connections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Close")
            }
        },
    )
}

/** Plain-language description of a blocked attempt. */
fun BlockReason.label(): String = when (this) {
    BlockReason.DANGEROUS_SCHEME -> "Blocked a link that would open another app"
    BlockReason.BLOCKED_DOMAIN -> "Blocked an advertising or tracking domain"
    BlockReason.DOMAIN_NOT_ALLOWED -> "Blocked a redirect to an untrusted website"
    BlockReason.SUSPICIOUS_HOST -> "Blocked a suspicious address"
    BlockReason.REDIRECT_LOOP -> "Stopped a redirect loop"
    BlockReason.POPUP -> "Blocked a pop-up window"
    BlockReason.DOWNLOAD -> "Blocked a forced download"
    BlockReason.FILE_CHOOSER -> "Blocked a file picker request"
    BlockReason.SSL_ERROR -> "Blocked an insecure connection"
    BlockReason.PERMISSION -> "Blocked a device permission request"
}
