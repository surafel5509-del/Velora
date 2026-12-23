package com.velora.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraSpacing
import coil3.compose.AsyncImage

/**
 * Full-width hero banner for the Home carousel: backdrop artwork, gradient
 * scrims, title, meta row (rating · year · duration · quality), synopsis and
 * Play / My List / Info actions.
 *
 * When [backdropUrl] is blank a branded gradient backdrop is shown instead.
 */
@Composable
fun VeloraHeroBanner(
    title: String,
    backdropUrl: String?,
    year: String,
    duration: String,
    rating: String,
    quality: String = "HD",
    description: String,
    modifier: Modifier = Modifier,
    isInMyList: Boolean = false,
    onPlayClick: () -> Unit = {},
    onInfoClick: () -> Unit = {},
    onMyListClick: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 10f)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        // Branded fallback backdrop (loading / error / offline).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            VeloraPrimary.copy(alpha = 0.4f),
                            VeloraAccent.copy(alpha = 0.2f),
                            VeloraBackground,
                        )
                    )
                ),
        )
        if (!backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }

        // Scrims keep the text legible over any artwork.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.85f),
                        )
                    )
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent)
                    )
                ),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(VeloraSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        ) {
            Text(
                text = "VELORA ORIGINAL",
                style = MaterialTheme.typography.labelLarge,
                color = VeloraAccent,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VeloraBadge(text = rating, icon = Icons.Filled.Star)
                Text(
                    text = year,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Text(
                    text = duration,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
                VeloraBadge(text = quality)
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VeloraButton(onClick = onPlayClick, leadingIcon = Icons.Filled.PlayArrow) {
                    Text("Play")
                }
                VeloraGlassIconButton(
                    icon = if (isInMyList) Icons.Filled.Check else Icons.Filled.Add,
                    onClick = onMyListClick,
                    contentDescription = if (isInMyList) {
                        "Remove from My List"
                    } else {
                        "Add to My List"
                    },
                )
                VeloraGlassIconButton(
                    icon = Icons.Filled.Info,
                    onClick = onInfoClick,
                    contentDescription = "More info",
                )
            }
        }
    }
}
