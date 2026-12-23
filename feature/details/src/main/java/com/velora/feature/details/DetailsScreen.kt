package com.velora.feature.details

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.common.formatMinutes
import com.velora.core.common.formatRating
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraBadge
import com.velora.core.designsystem.components.VeloraBackdropImage
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraCastCard
import com.velora.core.designsystem.components.VeloraChip
import com.velora.core.designsystem.components.VeloraFactRow
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraPosterCard
import com.velora.core.designsystem.components.VeloraRowSkeleton
import com.velora.core.designsystem.components.VeloraSecondaryButton
import com.velora.core.designsystem.components.VeloraSectionHeader
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraThumbnail
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.CastMember
import com.velora.core.domain.model.DownloadStatus
import com.velora.core.domain.model.Episode
import com.velora.core.domain.model.MediaDetails
import com.velora.core.domain.model.MediaItem

/**
 * Details screen: artwork header, metadata, Play / My List / Share actions,
 * synopsis, cast, seasons and episodes for series, similar titles and the
 * "About this title" facts panel.
 *
 * @param posterModifier applied to the artwork so the app shell can attach a
 *   shared-element transition from the poster card that opened this screen.
 */
@Composable
fun DetailsScreen(
    onBack: () -> Unit,
    onMediaClick: (String) -> Unit,
    /** Starts playback: mediaId, plus season/episode when one was picked. */
    onPlayClick: (String, Int?, Int?) -> Unit,
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    posterModifier: Modifier = Modifier,
    viewModel: DetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // One-shot confirmations ("Added to My List").
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.backendNotConfigured -> VeloraBackendNotConfigured(
                setupGuidePath = setupGuidePath,
                onOpenSetup = onOpenSetup,
                title = "This title needs your backend",
            )

            state.isLoading -> DetailsLoading(onBack = onBack, posterModifier = posterModifier)

            state.error != null -> DetailsError(
                message = state.error.orEmpty(),
                onBack = onBack,
                onRetry = viewModel::load,
            )

            state.details == null -> DetailsError(
                message = "This title is not available.",
                onBack = onBack,
                onRetry = viewModel::load,
            )

            else -> DetailsContent(
                state = state,
                onBack = onBack,
                onPlayClick = onPlayClick,
                onMediaClick = onMediaClick,
                onToggleMyList = viewModel::toggleMyList,
                onDownloadClick = viewModel::download,
                onRemoveDownload = viewModel::removeDownload,
                onPauseDownload = viewModel::pauseDownload,
                onSeasonSelected = viewModel::selectSeason,
                onShare = { media ->
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Watch ${media.title} on VELORA — stories that light you up.",
                        )
                    }
                    context.startActivity(Intent.createChooser(send, "Share ${media.title}"))
                },
                posterModifier = posterModifier,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(VeloraSpacing.Large),
        )
    }
}

@Composable
private fun DetailsContent(
    state: DetailsUiState,
    onBack: () -> Unit,
    onPlayClick: (String, Int?, Int?) -> Unit,
    onMediaClick: (String) -> Unit,
    onToggleMyList: () -> Unit,
    onDownloadClick: () -> Unit,
    onRemoveDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onSeasonSelected: (Int) -> Unit,
    onShare: (MediaItem) -> Unit,
    posterModifier: Modifier = Modifier,
) {
    val details = state.details ?: return
    val media = details.item

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = VeloraSpacing.XXLarge),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
    ) {
        item {
            DetailsHeader(
                media = media,
                isInMyList = state.isInMyList,
                downloadStatus = state.downloadStatus,
                onBack = onBack,
                onPlayClick = { onPlayClick(media.id, null, null) },
                onToggleMyList = onToggleMyList,
                onDownloadClick = onDownloadClick,
                onRemoveDownload = onRemoveDownload,
                onPauseDownload = onPauseDownload,
                onShare = { onShare(media) },
                posterModifier = posterModifier,
            )
        }

        item { SynopsisBlock(media = media) }

        if (details.cast.isNotEmpty()) {
            item { CastRow(cast = details.cast) }
        }

        if (details.seasons.isNotEmpty()) {
            item {
                SeasonsAndEpisodes(
                    details = details,
                    selectedSeasonNumber = state.selectedSeasonNumber,
                    episodes = state.episodes,
                    isLoadingEpisodes = state.isLoadingEpisodes,
                    onSeasonSelected = onSeasonSelected,
                    onEpisodeClick = { episode ->
                        onPlayClick(media.id, state.selectedSeasonNumber, episode.episodeNumber)
                    },
                )
            }
        }

        if (details.similar.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                    VeloraSectionHeader(title = "More Like This")
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                        contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
                    ) {
                        items(details.similar, key = { it.id }) { similar ->
                            VeloraPosterCard(
                                title = similar.title,
                                posterUrl = similar.posterPath,
                                rating = similar.rating.formatRating(),
                                modifier = Modifier.width(128.dp),
                                onClick = { onMediaClick(similar.id) },
                            )
                        }
                    }
                }
            }
        }

        item {
            AboutPanel(media = media)
        }
    }
}

@Composable
private fun DetailsHeader(
    media: MediaItem,
    isInMyList: Boolean,
    downloadStatus: DownloadStatus?,
    onBack: () -> Unit,
    onPlayClick: () -> Unit,
    onToggleMyList: () -> Unit,
    onDownloadClick: () -> Unit,
    onRemoveDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onShare: () -> Unit,
    posterModifier: Modifier = Modifier,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large)) {
        Box(modifier = Modifier.fillMaxWidth()) {
            VeloraBackdropImage(
                imageUrl = media.backdropPath,
                contentDescription = media.title,
                modifier = posterModifier.fillMaxWidth(),
            )
            VeloraGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(VeloraSpacing.Large),
            )
            VeloraGlassIconButton(
                icon = Icons.Filled.Share,
                onClick = onShare,
                contentDescription = "Share",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(VeloraSpacing.Large),
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = VeloraSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Text(
                text = media.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            MetaRow(media = media)
            if (media.genres.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                    media.genres.take(3).forEach { genre ->
                        VeloraBadge(
                            text = genre.name,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VeloraButton(
                    onClick = onPlayClick,
                    leadingIcon = Icons.Filled.PlayArrow,
                ) {
                    Text(if (media.progress != null) "Resume" else "Play")
                }
                VeloraSecondaryButton(
                    onClick = onToggleMyList,
                    leadingIcon = if (isInMyList) Icons.Filled.Check else Icons.Filled.Add,
                ) {
                    Text(if (isInMyList) "In My List" else "My List")
                }
            }
            Spacer(Modifier.height(VeloraSpacing.Small))
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VeloraSecondaryButton(
                    onClick = when (downloadStatus) {
                        DownloadStatus.COMPLETED -> onRemoveDownload
                        DownloadStatus.DOWNLOADING -> onPauseDownload
                        else -> onDownloadClick
                    },
                    leadingIcon = when (downloadStatus) {
                        DownloadStatus.COMPLETED -> Icons.Filled.DownloadDone
                        DownloadStatus.DOWNLOADING -> Icons.Filled.CheckCircle
                        else -> Icons.Filled.Download
                    },
                ) {
                    Text(
                        when (downloadStatus) {
                            DownloadStatus.COMPLETED -> "Downloaded · Remove"
                            DownloadStatus.DOWNLOADING -> "Downloading · Pause"
                            DownloadStatus.QUEUED -> "Queued"
                            DownloadStatus.PAUSED -> "Resume download"
                            DownloadStatus.FAILED -> "Retry download"
                            null -> "Download"
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MetaRow(media: MediaItem) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VeloraBadge(
            text = media.rating.formatRating(),
            icon = Icons.Filled.Star,
            contentColor = Color.White,
        )
        val year = media.releaseDate?.take(4).orEmpty()
        if (year.isNotBlank()) {
            MetaText(year)
        }
        val seasonCount = media.numberOfSeasons
        val runtime = media.durationMinutes
        val duration = when {
            seasonCount != null -> "$seasonCount season${if (seasonCount == 1) "" else "s"}"
            runtime != null -> runtime.formatMinutes()
            else -> ""
        }
        if (duration.isNotBlank()) {
            MetaText(duration)
        }
        VeloraBadge(text = "HD")
        val language = media.language?.uppercase().orEmpty()
        if (language.isNotBlank()) {
            MetaText(language)
        }
    }
}

@Composable
private fun MetaText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SynopsisBlock(media: MediaItem) {
    var expanded by rememberSaveable(media.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .padding(horizontal = VeloraSpacing.Large)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.XSmall),
    ) {
        Text(
            text = "Story",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = media.overview.ifBlank { "No synopsis available yet." },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis,
        )
        if (media.overview.length > 180) {
            VeloraTextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Show less" else "Read more")
            }
        }
    }
}

@Composable
private fun CastRow(cast: List<CastMember>) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
        VeloraSectionHeader(title = "Cast")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
        ) {
            items(cast, key = { it.name }) { member ->
                VeloraCastCard(
                    name = member.name,
                    character = member.character,
                    imageUrl = member.profilePath,
                )
            }
        }
    }
}

@Composable
private fun SeasonsAndEpisodes(
    details: MediaDetails,
    selectedSeasonNumber: Int?,
    episodes: List<Episode>,
    isLoadingEpisodes: Boolean,
    onSeasonSelected: (Int) -> Unit,
    onEpisodeClick: (Episode) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium)) {
        VeloraSectionHeader(title = "Episodes")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
            contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
        ) {
            items(details.seasons, key = { it.seasonNumber }) { season ->
                VeloraChip(
                    label = season.name ?: "Season ${season.seasonNumber}",
                    selected = season.seasonNumber == selectedSeasonNumber,
                    onClick = { onSeasonSelected(season.seasonNumber) },
                )
            }
        }
        when {
            isLoadingEpisodes -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VeloraSpacing.Large),
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            episodes.isEmpty() -> Text(
                text = "Episodes for this season are not available yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = VeloraSpacing.Large),
            )

            else -> Column(
                modifier = Modifier.padding(horizontal = VeloraSpacing.Large),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            ) {
                episodes.forEach { episode ->
                    EpisodeRow(episode = episode, onClick = { onEpisodeClick(episode) })
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(VeloraRadius.Card))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f))
            .clickable(onClick = onClick)
            .padding(VeloraSpacing.Medium),
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VeloraThumbnail(
            imageUrl = episode.stillPath,
            contentDescription = episode.title,
            modifier = Modifier
                .width(112.dp)
                .aspectRatio(16f / 9f),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${episode.episodeNumber}. ${episode.title ?: "Episode ${episode.episodeNumber}"}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Captured into a local: `overview` is a public property declared in
            // core:domain, and Kotlin will not smart-cast across a module boundary.
            val episodeOverview = episode.overview
            if (!episodeOverview.isNullOrBlank()) {
                Text(
                    text = episodeOverview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            episode.durationMinutes?.let { minutes ->
                Text(
                    text = minutes.formatMinutes(),
                    style = MaterialTheme.typography.labelMedium,
                    color = VeloraAccent,
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "Play episode",
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun AboutPanel(media: MediaItem) {
    Column(
        modifier = Modifier.padding(horizontal = VeloraSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
    ) {
        Text(
            text = "About this title",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
            VeloraFactRow(
                label = "Type",
                value = if (media.numberOfSeasons != null) "Series" else "Movie",
            )
            val year = media.releaseDate?.take(4)
            if (!year.isNullOrBlank()) {
                VeloraFactRow(label = "Released", value = year)
            }
            if (media.genres.isNotEmpty()) {
                VeloraFactRow(label = "Genres", value = media.genres.joinToString { it.name })
            }
            val runtime = media.durationMinutes
            if (runtime != null) {
                VeloraFactRow(label = "Runtime", value = runtime.formatMinutes())
            }
            val seasonCount = media.numberOfSeasons
            if (seasonCount != null) {
                VeloraFactRow(label = "Seasons", value = seasonCount.toString())
            }
            VeloraFactRow(label = "Language", value = media.language?.uppercase() ?: "—")
            VeloraFactRow(label = "Rating", value = "${media.rating.formatRating()} / 10")

        }
    }
}

@Composable
private fun DetailsLoading(onBack: () -> Unit, posterModifier: Modifier = Modifier) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
    ) {
        Box {
            Box(
                modifier = posterModifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            VeloraGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(VeloraSpacing.Large),
            )
        }
        repeat(2) {
            VeloraRowSkeleton(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DetailsError(
    message: String,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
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
        VeloraButton(onClick = onRetry) { Text("Try again") }
        VeloraTextButton(onClick = onBack) { Text("Go back") }
    }
}
