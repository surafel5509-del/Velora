package com.velora.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraChip
import com.velora.core.designsystem.components.VeloraConfirmDialog
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraStateView
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraThumbnail
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.DownloadItem
import com.velora.core.domain.model.DownloadStatus

/**
 * Downloads tab.
 *
 * A real download manager: what is downloading right now, what is finished, how
 * much space Velora is using, and the Wi-Fi-only rule. Downloads only exist for
 * content you own or are licensed to distribute — the app never ships with
 * anything to download.
 */
@Composable
fun DownloadsScreen(
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<DownloadItem?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = VeloraSpacing.Large,
                end = VeloraSpacing.Large,
                bottom = VeloraSpacing.XXLarge,
            ),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            item {
                Spacer(Modifier.height(VeloraSpacing.Small))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Downloads",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = if (state.downloads.isEmpty()) {
                                "Nothing saved offline yet"
                            } else {
                                "${state.completedCount} ready · ${state.downloads.size} total"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.downloads.isNotEmpty()) {
                        VeloraTextButton(onClick = { confirmDeleteAll = true }) {
                            Text("Delete all")
                        }
                    }
                }
            }

            item { StorageCard(state = state) }

            item {
                QualityCard(
                    qualityLabel = state.preferences.preferredQuality.label,
                    wifiOnly = state.preferences.wifiOnlyDownloads,
                    onWifiOnlyChange = viewModel::setWifiOnly,
                )
            }

            if (state.downloads.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                        items(DownloadFilter.entries.toList(), key = { it.name }) { filter ->
                            VeloraChip(
                                label = filter.label,
                                selected = state.filter == filter,
                                onClick = { viewModel.setFilter(filter) },
                            )
                        }
                    }
                }
            }

            if (state.isEmpty) {
                item {
                    VeloraStateView(
                        title = "Nothing downloaded yet",
                        message = "Open a title and tap Download to save it for offline viewing. " +
                            "Downloads are only available for content you own or are licensed " +
                            "to distribute.",
                        icon = Icons.Filled.Download,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            } else if (state.isFilterEmpty) {
                item {
                    Text(
                        text = "No downloads match this filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = VeloraSpacing.Large),
                    )
                }
            } else {
                items(state.visibleDownloads, key = { it.id }) { item ->
                    DownloadRow(
                        item = item,
                        onPause = { viewModel.pause(item.id) },
                        onResume = { viewModel.resume(item.id) },
                        onDelete = { pendingDelete = item },
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(VeloraSpacing.Large),
        )
    }

    pendingDelete?.let { item ->
        VeloraConfirmDialog(
            title = "Delete download?",
            message = "\"${item.title}\" will be removed from this device. " +
                "You can download it again later.",
            confirmText = "Delete",
            dismissText = "Cancel",
            destructive = true,
            onConfirm = {
                viewModel.delete(item.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (confirmDeleteAll) {
        VeloraConfirmDialog(
            title = "Delete all downloads?",
            message = "Every downloaded title will be removed from this device and the space freed.",
            confirmText = "Delete all",
            dismissText = "Cancel",
            destructive = true,
            onConfirm = {
                viewModel.deleteAll()
                confirmDeleteAll = false
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }
}

/** Storage used by Velora and what is still free on the device. */
@Composable
private fun StorageCard(state: DownloadsUiState) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Filled.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Storage",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${state.storage.usedLabel} used · ${state.storage.freeLabel} free",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val total = state.storage.usedBytes + state.storage.freeBytes
        if (total > 0L) {
            Spacer(Modifier.height(VeloraSpacing.Small))
            LinearProgressIndicator(
                progress = {
                    (state.storage.usedBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Download quality and the Wi-Fi-only switch. */
@Composable
private fun QualityCard(
    qualityLabel: String,
    wifiOnly: Boolean,
    onWifiOnlyChange: (Boolean) -> Unit,
) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Download quality",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = qualityLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(VeloraSpacing.Medium))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Filled.Wifi,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Wi-Fi only",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (wifiOnly) {
                        "Downloads wait for Wi-Fi"
                    } else {
                        "Downloads may use mobile data"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = wifiOnly, onCheckedChange = onWifiOnlyChange)
        }
        Text(
            text = "Quality can be changed in Settings → Playback and Downloads.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** One download: poster, title, status, progress and actions. */
@Composable
private fun DownloadRow(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            VeloraThumbnail(
                imageUrl = item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier
                    .width(64.dp)
                    .height(88.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.episodeLabel?.let { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = statusLine(item),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.status == DownloadStatus.FAILED) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                item.errorMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            when (item.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> VeloraGlassIconButton(
                    icon = Icons.Filled.Pause,
                    contentDescription = "Pause ${item.title}",
                    onClick = onPause,
                )

                DownloadStatus.PAUSED, DownloadStatus.FAILED -> VeloraGlassIconButton(
                    icon = Icons.Filled.PlayArrow,
                    contentDescription = "Resume ${item.title}",
                    onClick = onResume,
                )

                DownloadStatus.COMPLETED -> Unit
            }
            VeloraGlassIconButton(
                icon = Icons.Filled.Delete,
                contentDescription = "Delete ${item.title}",
                onClick = onDelete,
            )
        }

        val progress = item.progress
        if (item.status != DownloadStatus.COMPLETED && progress != null) {
            Spacer(Modifier.height(VeloraSpacing.Small))
            if (item.status == DownloadStatus.DOWNLOADING) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** One-line status text for a download row. */
private fun statusLine(item: DownloadItem): String = when (item.status) {
    DownloadStatus.QUEUED -> "Waiting in the queue · ${item.quality.label}"
    DownloadStatus.DOWNLOADING -> {
        val percent = ((item.progress ?: 0f) * 100).toInt()
        "Downloading $percent% · ${item.sizeLabel} · ${item.quality.label}"
    }

    DownloadStatus.PAUSED -> "Paused · ${item.sizeLabel}"
    DownloadStatus.COMPLETED -> "Downloaded · ${item.sizeLabel} · ${item.quality.label}"
    DownloadStatus.FAILED -> "Failed · ${item.sizeLabel}"
}
