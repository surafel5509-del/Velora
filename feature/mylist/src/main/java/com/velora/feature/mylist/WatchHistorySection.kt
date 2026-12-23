package com.velora.feature.mylist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraStateView
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraThumbnail
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.WatchHistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The History half of My List: everything that has been watched, newest first,
 * with how far into each title the viewer got.
 *
 * The list is written locally as playback advances and mirrored to the
 * Supabase `watch_history` table, so it follows the account between devices.
 */
@Composable
fun WatchHistorySection(
    entries: List<WatchHistoryEntry>,
    onMediaClick: (String) -> Unit,
    onRemoveEntry: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) {
        VeloraStateView(
            title = "No watch history yet",
            message = "Titles you play show up here, and this list syncs to your account so " +
                "you can pick up on another device.",
            icon = Icons.Filled.History,
            modifier = modifier
                .fillMaxWidth()
                .padding(top = VeloraSpacing.XXLarge),
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = VeloraSpacing.Large,
            end = VeloraSpacing.Large,
            top = VeloraSpacing.Large,
            bottom = VeloraSpacing.XXLarge,
        ),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Recently watched",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${entries.size} " + if (entries.size == 1) "title" else "titles",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                VeloraTextButton(onClick = onClearAll) { Text("Clear history") }
            }
        }

        items(entries, key = { it.key }) { entry ->
            HistoryRow(
                entry = entry,
                onClick = { onMediaClick(entry.mediaId) },
                onRemove = { onRemoveEntry(entry.key) },
            )
        }
    }
}

/** One watched title: thumbnail, title, episode, when it was watched. */
@Composable
private fun HistoryRow(
    entry: WatchHistoryEntry,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            VeloraThumbnail(
                imageUrl = entry.posterUrl,
                contentDescription = entry.title,
                modifier = Modifier
                    .width(64.dp)
                    .height(88.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                entry.episodeLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = if (entry.completed) {
                        "Watched · ${formatWatchedAt(entry.watchedAtMillis)}"
                    } else {
                        "Started · ${formatWatchedAt(entry.watchedAtMillis)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!entry.completed) {
                    Spacer(Modifier.height(VeloraSpacing.XSmall))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            VeloraTextButton(onClick = onRemove) { Text("Remove") }
        }
    }
}

/** `12 Mar` style label for when something was last watched. */
internal fun formatWatchedAt(millis: Long): String {
    if (millis <= 0L) return "recently"
    return runCatching {
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
    }.getOrDefault("recently")
}
