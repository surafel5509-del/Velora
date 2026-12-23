package com.velora.feature.search

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.common.formatRating
import com.velora.core.domain.model.MediaItem
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraChip
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraPosterCard
import com.velora.core.designsystem.components.VeloraPosterSkeleton
import com.velora.core.designsystem.components.VeloraSearchBar
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * Search screen: instant (debounced) results, filters for genre / year /
 * language / rating, voice search via the system recognizer, and recent
 * search history.
 */
@Composable
fun SearchScreen(
    onMediaClick: (String) -> Unit,
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shared-element transition source for the poster that was tapped. */
    posterModifier: (MediaItem) -> Modifier = { Modifier },
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showFilters by remember { mutableStateOf(false) }
    var voiceDenied by remember { mutableStateOf(false) }

    // -- Voice search -------------------------------------------------------
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )
            matches?.firstOrNull()?.let { viewModel.onVoiceResult(it) }
        }
    }
    fun launchVoiceSearch() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        }
        voiceLauncher.launch(intent)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchVoiceSearch() else voiceDenied = true
    }
    fun onMicClick() {
        voiceDenied = false
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) launchVoiceSearch() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    if (state.backendNotConfigured) {
        VeloraBackendNotConfigured(
            setupGuidePath = setupGuidePath,
            onOpenSetup = onOpenSetup,
            modifier = modifier.fillMaxSize(),
            title = "Search needs your backend",
        )
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = VeloraSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Spacer(Modifier.height(VeloraSpacing.Small))

        Row(verticalAlignment = Alignment.CenterVertically) {
            VeloraSearchBar(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                onSearch = { viewModel.onSearchSubmit() },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.size(VeloraSpacing.Small))
            VeloraGlassIconButton(
                icon = Icons.Filled.Mic,
                onClick = ::onMicClick,
                contentDescription = "Voice search",
            )
        }
        if (voiceDenied) {
            Text(
                text = "Microphone permission is needed for voice search.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            VeloraChip(
                label = "Filters",
                selected = showFilters,
                onClick = { showFilters = !showFilters },
                leadingIcon = Icons.Filled.Tune,
            )
            if (state.hasFilters) {
                VeloraTextButton(onClick = viewModel::clearFilters) {
                    Text("Clear all")
                }
            }
        }

        if (showFilters) {
            FilterPanel(state = state, viewModel = viewModel)
        }

        if (state.isActiveSearch) {
            SearchResults(
                state = state,
                onMediaClick = onMediaClick,
                posterModifier = posterModifier,
                modifier = Modifier.weight(1f),
            )
        } else {
            SearchIdle(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FilterPanel(state: SearchUiState, viewModel: SearchViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
        FilterGroup(label = "Genre") {
            state.genres.forEach { genre ->
                VeloraChip(
                    label = genre.name,
                    selected = genre.id in state.selectedGenreIds,
                    onClick = { viewModel.toggleGenre(genre.id) },
                )
            }
        }
        FilterGroup(label = "Rating") {
            listOf(null to "Any", 7.0 to "7+", 8.0 to "8+", 9.0 to "9+").forEach { (value, label) ->
                VeloraChip(
                    label = label,
                    selected = state.minRating == value,
                    onClick = { viewModel.setMinRating(value) },
                )
            }
        }
        FilterGroup(label = "Year") {
            listOf<Triple<Int?, Int?, String>>(
                Triple(null, null, "Any"),
                Triple(2020, null, "2020s"),
                Triple(2010, 2019, "2010s"),
                Triple(2000, 2009, "2000s"),
            ).forEach { (min, max, label) ->
                VeloraChip(
                    label = label,
                    selected = state.minYear == min && state.maxYear == max,
                    onClick = { viewModel.setYearRange(min, max) },
                )
            }
        }
        FilterGroup(label = "Language") {
            listOf(null to "Any", "en" to "English", "am" to "Amharic").forEach { (value, label) ->
                VeloraChip(
                    label = label,
                    selected = state.language == value,
                    onClick = { viewModel.setLanguage(value) },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(VeloraSpacing.XSmall)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        ) {
            content()
        }
    }
}

@Composable
private fun SearchIdle(
    state: SearchUiState,
    viewModel: SearchViewModel,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
    ) {
        if (state.history.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent searches",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                VeloraTextButton(onClick = viewModel::clearHistory) { Text("Clear") }
            }
            state.history.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.onHistoryClick(entry) }
                        .padding(vertical = VeloraSpacing.Small),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        } else {
            Spacer(Modifier.height(VeloraSpacing.Large))
            Text(
                text = "Search for movies and series",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Try a title, or browse by genre below.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.genres.isNotEmpty()) {
            Text(
                text = "Browse genres",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
                items(state.genres) { genre ->
                    VeloraChip(
                        label = genre.name,
                        selected = genre.id in state.selectedGenreIds,
                        onClick = { viewModel.toggleGenre(genre.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState,
    onMediaClick: (String) -> Unit,
    posterModifier: (MediaItem) -> Modifier = { Modifier },
    modifier: Modifier = Modifier,
) {
    when {
        state.isSearching -> LazyVerticalGrid(
            columns = GridCells.Adaptive(120.dp),
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            modifier = modifier.fillMaxSize(),
        ) {
            items(12) { VeloraPosterSkeleton() }
        }

        state.error != null -> Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Search failed",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = state.error!!,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        state.results.isEmpty() -> Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "No results",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Try a different title or clear the filters.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        ) {
            Text(
                text = "${state.results.size} result${if (state.results.size == 1) "" else "s"}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(120.dp),
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                modifier = Modifier.weight(1f),
            ) {
                items(state.results, key = { it.id }) { item ->
                    VeloraPosterCard(
                        title = item.title,
                        posterUrl = item.posterPath,
                        rating = item.rating.formatRating(),
                        modifier = Modifier.then(posterModifier(item)),
                        onClick = { onMediaClick(item.id) },
                    )
                }
            }
        }
    }
}
