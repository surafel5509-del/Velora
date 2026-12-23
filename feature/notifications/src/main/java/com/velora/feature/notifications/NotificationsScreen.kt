package com.velora.feature.notifications

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraChip
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraStateView
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.NotificationItem
import com.velora.core.domain.model.NotificationTarget

/**
 * Notifications screen.
 *
 * Every row is a real row from the Supabase `notifications` table (own rows
 * plus broadcasts). Tapping one marks it read and opens whatever it points at;
 * the list, the unread badge and "Mark all read" all work offline from the
 * device cache.
 */
@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenMedia: (String) -> Unit,
    onOpenHome: () -> Unit,
    onOpenMyList: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = VeloraSpacing.Large,
                    end = VeloraSpacing.Large,
                    top = VeloraSpacing.Large,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            VeloraGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Notifications",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = when (state.unreadCount) {
                        0 -> "You're all caught up"
                        1 -> "1 unread"
                        else -> "${state.unreadCount} unread"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.isRefreshing) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else if (state.unreadCount > 0) {
                VeloraTextButton(onClick = viewModel::markAllAsRead) { Text("Mark all read") }
            }
        }

        if (state.isEmpty) {
            VeloraStateView(
                title = "No notifications yet",
                message = "New releases, finished downloads and account notices will appear here.",
                icon = Icons.Filled.Notifications,
                actionText = "Refresh",
                onAction = viewModel::refresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = VeloraSpacing.XXLarge),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = VeloraSpacing.Large,
                    end = VeloraSpacing.Large,
                    top = VeloraSpacing.Large,
                    bottom = VeloraSpacing.XXLarge,
                ),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                        items(NotificationFilter.entries.toList(), key = { it.name }) { filter ->
                            VeloraChip(
                                label = filter.label,
                                selected = state.filter == filter,
                                onClick = { viewModel.setFilter(filter) },
                            )
                        }
                    }
                }

                if (state.isFilterEmpty) {
                    item {
                        Text(
                            text = "Nothing unread right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = VeloraSpacing.Large),
                        )
                    }
                }

                items(state.visibleNotifications, key = { it.id }) { item ->
                    NotificationRow(
                        item = item,
                        onClick = {
                            when (viewModel.onNotificationClick(item)) {
                                NotificationTarget.MOVIE, NotificationTarget.SERIES ->
                                    item.mediaId?.let(onOpenMedia)

                                NotificationTarget.HOME -> onOpenHome()
                                NotificationTarget.MY_LIST -> onOpenMyList()
                                NotificationTarget.DOWNLOADS -> onOpenDownloads()
                                NotificationTarget.NOTHING -> Unit
                            }
                        },
                        onDismiss = { viewModel.dismiss(item.id) },
                    )
                }
            }
        }
    }
}

/** One notification row: unread dot, title, body and relative time. */
@Composable
private fun NotificationRow(
    item: NotificationItem,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        if (item.isRead) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        } else {
                            VeloraAccent
                        },
                    ),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                item.body?.takeIf { it.isNotBlank() }?.let { body ->
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(VeloraSpacing.XSmall))
                Text(
                    text = item.timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            VeloraGlassIconButton(
                icon = Icons.Filled.Delete,
                contentDescription = "Dismiss ${item.title}",
                onClick = onDismiss,
            )
        }
    }
}
