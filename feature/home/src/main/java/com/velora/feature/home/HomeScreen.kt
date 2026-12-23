package com.velora.feature.home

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.common.formatMinutes
import com.velora.core.common.formatRating
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraHeroBanner
import com.velora.core.designsystem.components.VeloraHeroSkeleton
import com.velora.core.designsystem.components.VeloraPosterCard
import com.velora.core.designsystem.components.VeloraRowSkeleton
import com.velora.core.designsystem.components.VeloraSectionHeader
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.MediaItem
import kotlinx.coroutines.delay

/**
 * Home screen: auto-advancing hero carousel, Continue Watching, Trending,
 * Top 10, genre rows and recommendations. All rows use the design-system
 * poster cards and section headers.
 */
@Composable
fun HomeScreen(
    onMediaClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    onNotificationsClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** Shared-element transition source for the poster that was tapped. */
    posterModifier: (MediaItem) -> Modifier = { Modifier },
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()

    when {
        state.backendNotConfigured -> VeloraBackendNotConfigured(
            setupGuidePath = setupGuidePath,
            onOpenSetup = onOpenSetup,
            modifier = modifier.fillMaxSize(),
        )
        state.isLoading -> HomeSkeleton(modifier)
        state.error != null -> HomeError(
            message = state.error!!,
            onRetry = viewModel::load,
            modifier = modifier,
        )
        state.isEmpty -> HomeEmpty(modifier)
        else -> HomeContent(
            state = state,
            onMediaClick = onMediaClick,
            onPlayClick = onPlayClick,
            onNotificationsClick = onNotificationsClick,
            posterModifier = posterModifier,
            modifier = modifier,
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onMediaClick: (String) -> Unit,
    onPlayClick: (String) -> Unit,
    onNotificationsClick: () -> Unit = {},
    posterModifier: (MediaItem) -> Modifier = { Modifier },
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        contentPadding = PaddingValues(bottom = VeloraSpacing.XXLarge),
    ) {
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                HeroCarousel(
                    items = state.heroItems,
                    onPlayClick = onPlayClick,
                    onInfoClick = onMediaClick,
                )
                NotificationsBell(
                    unreadCount = state.unreadNotifications,
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(VeloraSpacing.Large),
                )
            }
        }

        if (state.continueWatching.isNotEmpty()) {
            item {
                MediaRow(
                    title = "Continue Watching",
                    items = state.continueWatching,
                    onMediaClick = onMediaClick,
                    posterModifier = posterModifier,
                )
            }
        }

        if (state.trending.isNotEmpty()) {
            item {
                MediaRow(
                    title = "Trending Now",
                    items = state.trending,
                    onMediaClick = onMediaClick,
                    posterModifier = posterModifier,
                )
            }
        }

        if (state.top10.isNotEmpty()) {
            item {
                VeloraSectionHeader(title = "Top 10 in Your Country")
                Spacer(Modifier.height(VeloraSpacing.Small))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                    contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
                ) {
                    itemsIndexed(state.top10, key = { _, item -> item.id }) { index, item ->
                        Top10Card(
                            item = item,
                            rank = index + 1,
                            onClick = { onMediaClick(item.id) },
                            posterModifier = posterModifier(item),
                        )
                    }
                }
            }
        }

        items(state.genreRows, key = { it.genre.id }) { row ->
            MediaRow(
                title = row.genre.name,
                items = row.items,
                onMediaClick = onMediaClick,
                posterModifier = posterModifier,
            )
        }

        if (state.recommendations.isNotEmpty()) {
            item {
                MediaRow(
                    title = "Recommended For You",
                    items = state.recommendations,
                    onMediaClick = onMediaClick,
                    posterModifier = posterModifier,
                )
            }
        }
    }
}

/** Bell in the top corner of Home, with the real unread count. */
@Composable
private fun NotificationsBell(
    unreadCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        BadgedBox(
            badge = {
                if (unreadCount > 0) {
                    Badge(containerColor = VeloraAccent) {
                        Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                    }
                }
            },
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = if (unreadCount > 0) {
                    "Notifications, $unreadCount unread"
                } else {
                    "Notifications"
                },
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun HeroCarousel(
    items: List<MediaItem>,
    onPlayClick: (String) -> Unit,
    onInfoClick: (String) -> Unit,
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })

    // Auto-advance every 5 seconds.
    LaunchedEffect(pagerState, items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(5000)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth()) { page ->
            val item = items[page]
            VeloraHeroBanner(
                title = item.title,
                backdropUrl = item.backdropPath,
                year = item.releaseDate?.take(4) ?: "",
                duration = item.durationMinutes?.formatMinutes() ?: "",
                rating = item.rating.formatRating(),
                description = item.overview,
                modifier = Modifier.fillMaxWidth(),
                onPlayClick = { onPlayClick(item.id) },
                onInfoClick = { onInfoClick(item.id) },
            )
        }
        // Page indicators.
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(VeloraSpacing.Large),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEachIndexed { index, _ ->
                val selected = index == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (selected) 20.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) VeloraAccent else Color.White.copy(alpha = 0.4f)
                        ),
                )
            }
        }
    }
}

@Composable
private fun MediaRow(
    title: String,
    items: List<MediaItem>,
    onMediaClick: (String) -> Unit,
    posterModifier: (MediaItem) -> Modifier = { Modifier },
) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
        VeloraSectionHeader(title = title)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
        ) {
            items(items, key = { it.id }) { item ->
                VeloraPosterCard(
                    title = item.title,
                    posterUrl = item.posterPath,
                    rating = item.rating.formatRating(),
                    progress = item.progress,
                    modifier = Modifier
                        .width(128.dp)
                        .then(posterModifier(item)),
                    onClick = { onMediaClick(item.id) },
                )
            }
        }
    }
}

@Composable
private fun Top10Card(
    item: MediaItem,
    rank: Int,
    onClick: () -> Unit,
    posterModifier: Modifier = Modifier,
) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.displayLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                brush = Brush.linearGradient(listOf(VeloraPrimary, VeloraAccent)),
            ),
            modifier = Modifier.offset(x = 10.dp),
        )
        VeloraPosterCard(
            title = item.title,
            posterUrl = item.posterPath,
            rating = item.rating.formatRating(),
            modifier = Modifier
                .offset(x = (-14).dp)
                .width(104.dp)
                .then(posterModifier),
            onClick = onClick,
        )
    }
}

@Composable
private fun HomeSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
    ) {
        VeloraHeroSkeleton(modifier = Modifier.fillMaxWidth())
        VeloraRowSkeleton(modifier = Modifier.fillMaxWidth())
        VeloraRowSkeleton(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun HomeError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VeloraSpacing.XXLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Something went wrong",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(VeloraSpacing.Large))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

@Composable
private fun HomeEmpty(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(VeloraSpacing.XXLarge),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Nothing here yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        Text(
            text = "New stories are on their way.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
