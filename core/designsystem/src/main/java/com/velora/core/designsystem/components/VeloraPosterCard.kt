package com.velora.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraPosterScrim
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import coil3.compose.AsyncImage

/**
 * 2:3 poster card with a 16dp corner radius, gradient scrim, title, rating
 * badge and an optional Continue Watching progress bar.
 *
 * When [posterUrl] is blank (or while the image loads / on error) a branded
 * gradient fallback with the title is shown, so the card never looks broken.
 *
 * The caller controls the width (e.g. `Modifier.width(128.dp)` in a row);
 * the height follows the 2:3 aspect ratio.
 */
@Composable
fun VeloraPosterCard(
    title: String,
    posterUrl: String?,
    rating: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    progress: Float? = null,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "veloraPosterPress",
    )

    Box(
        modifier = modifier
            .scale(scale)
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(VeloraRadius.Card))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        // Branded fallback artwork (loading / error / offline).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            VeloraPrimary.copy(alpha = 0.35f),
                            VeloraAccent.copy(alpha = 0.25f),
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.padding(VeloraSpacing.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!posterUrl.isNullOrBlank()) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }

        // Bottom scrim with title + rating.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(VeloraPosterScrim)
                .padding(VeloraSpacing.Small),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = VeloraAccent,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = rating,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }

        if (badge != null) {
            VeloraBadge(
                text = badge,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(VeloraSpacing.Small),
            )
        }

        if (progress != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(VeloraAccent),
                )
            }
        }
    }
}

/**
 * Section header for content rows ("Trending Now", "Top 10", ...),
 * with an optional "See all" action.
 */
@Composable
fun VeloraSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    onSeeAllClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = VeloraSpacing.Large),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (onSeeAllClick != null) {
            TextButton(
                onClick = onSeeAllClick,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("See all")
            }
        }
    }
}
