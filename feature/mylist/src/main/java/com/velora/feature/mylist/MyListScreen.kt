package com.velora.feature.mylist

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.common.formatRating
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraChip
import com.velora.core.designsystem.components.VeloraConfirmDialog
import com.velora.core.designsystem.components.VeloraPosterCard
import com.velora.core.designsystem.components.VeloraPosterSkeleton
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.MediaItem

/**
 * My List screen: saved titles in a poster grid with All / Movies / Series
 * filters, long-press to remove (with undo) and a branded empty state.
 */
@Composable
fun MyListScreen(
    onMediaClick: (String) -> Unit,
    onBrowseClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shared-element transition source for the poster that was tapped. */
    posterModifier: (MediaItem) -> Modifier = { Modifier },
    viewModel: MyListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRemoval by remember { mutableStateOf<MediaItem?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    // Removal / restore confirmations, with an Undo action when available.
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        val removed = state.lastRemoved
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (removed != null) "Undo" else null,
        )
        if (result == SnackbarResult.ActionPerformed && removed != null) {
            viewModel.undoRemove()
        } else {
            viewModel.consumeUndo()
        }
        viewModel.consumeMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            MyListTabs(selected = state.tab, onTabSelected = viewModel::setTab)
            Box(modifier = Modifier.fillMaxSize()) {
                when (state.tab) {
                    MyListTab.HISTORY -> WatchHistorySection(
                        entries = state.history,
                        onMediaClick = onMediaClick,
                        onRemoveEntry = viewModel::removeHistoryEntry,
                        onClearAll = { confirmClearHistory = true },
                    )

                    MyListTab.SAVED -> when {
                        state.isLoading -> MyListLoading(modifier)

                        state.error != null -> MyListMessage(
                            title = "Something went wrong",
                            body = state.error.orEmpty(),
                            actionLabel = "Browse",
                            onActionClick = onBrowseClick,
                            modifier = modifier,
                        )

                        state.isEmpty -> MyListMessage(
                            title = "Your list is empty",
                            body = "Save movies and series to watch them later. " +
                                "Tap the My List button on any title.",
                            actionLabel = "Find something to watch",
                            onActionClick = onBrowseClick,
                            modifier = modifier,
                        )

                        else -> MyListContent(
                            state = state,
                            onMediaClick = onMediaClick,
                            onFilterSelected = viewModel::setFilter,
                            onRequestRemoval = { pendingRemoval = it },
                            onRequestClearAll = { confirmClearAll = true },
                            posterModifier = posterModifier,
                        )
                    }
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

    pendingRemoval?.let { item ->
        VeloraConfirmDialog(
            title = "Remove from My List?",
            message = "${item.title} will be removed from your list.",
            confirmText = "Remove",
            dismissText = "Cancel",
            destructive = true,
            onConfirm = {
                viewModel.remove(item)
                pendingRemoval = null
            },
            onDismiss = { pendingRemoval = null },
        )
    }

    if (confirmClearAll) {
        VeloraConfirmDialog(
            title = "Clear My List?",
            message = "All saved titles will be removed from this device.",
            confirmText = "Clear all",
            dismissText = "Cancel",
            destructive = true,
            onConfirm = {
                viewModel.clearAll()
                confirmClearAll = false
            },
            onDismiss = { confirmClearAll = false },
        )
    }

    if (confirmClearHistory) {
        VeloraConfirmDialog(
            title = "Clear watch history?",
            message = "Your watch history will be removed from this device and from your account.",
            confirmText = "Clear history",
            dismissText = "Cancel",
            destructive = true,
            onConfirm = {
                viewModel.clearHistory()
                confirmClearHistory = false
            },
            onDismiss = { confirmClearHistory = false },
        )
    }
}

/** Saved / History switch at the top of the My List tab. */
@Composable
private fun MyListTabs(
    selected: MyListTab,
    onTabSelected: (MyListTab) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = VeloraSpacing.Large,
                end = VeloraSpacing.Large,
                top = VeloraSpacing.Medium,
            ),
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
    ) {
        items(MyListTab.entries.toList(), key = { it.name }) { tab ->
            VeloraChip(
                label = tab.label,
                selected = selected == tab,
                onClick = { onTabSelected(tab) },
            )
        }
    }
}

@Composable
private fun MyListContent(
    state: MyListUiState,
    onMediaClick: (String) -> Unit,
    onFilterSelected: (MyListFilter) -> Unit,
    onRequestRemoval: (MediaItem) -> Unit,
    onRequestClearAll: () -> Unit,
    posterModifier: (MediaItem) -> Modifier = { Modifier },
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = VeloraSpacing.Large,
            end = VeloraSpacing.Large,
            bottom = VeloraSpacing.XXLarge,
        ),
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                Spacer(Modifier.height(VeloraSpacing.Small))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "My List",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${state.items.size} saved " +
                                (if (state.items.size == 1) "title" else "titles"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    VeloraTextButton(onClick = onRequestClearAll) { Text("Clear all") }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                    items(MyListFilter.entries.toList(), key = { it.name }) { filter ->
                        VeloraChip(
                            label = filter.label,
                            selected = state.filter == filter,
                            onClick = { onFilterSelected(filter) },
                        )
                    }
                }
                if (state.isFilterEmpty) {
                    Text(
                        text = "No ${state.filter.label.lowercase()} saved yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = VeloraSpacing.Small),
                    )
                }
            }
        }

        items(state.visibleItems, key = { it.id }) { item ->
            VeloraPosterCard(
                title = item.title,
                posterUrl = item.posterPath,
                rating = item.rating.formatRating(),
                progress = item.progress,
                modifier = Modifier.then(posterModifier(item)),
                onClick = { onMediaClick(item.id) },
                onLongClick = { onRequestRemoval(item) },
            )
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "Tip: press and hold a poster to remove it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = VeloraSpacing.Large),
            )
        }
    }
}

@Composable
private fun MyListLoading(modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(VeloraSpacing.Large),
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        items(9) { VeloraPosterSkeleton() }
    }
}

@Composable
private fun MyListMessage(
    title: String,
    body: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VeloraSpacing.XXLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Bookmark,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(VeloraSpacing.Large))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(VeloraSpacing.XLarge))
        VeloraButton(onClick = onActionClick) { Text(actionLabel) }
    }
}
