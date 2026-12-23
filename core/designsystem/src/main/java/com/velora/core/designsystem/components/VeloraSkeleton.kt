package com.velora.core.designsystem.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * Animated shimmer brush used by all skeleton loaders.
 */
@Composable
private fun rememberShimmerBrush(): Brush {
    val transition = rememberInfiniteTransition(label = "veloraShimmer")
    val translate by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "veloraShimmerTranslate",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    return Brush.linearGradient(
        colors = listOf(base, base.copy(alpha = 0.5f), base),
        start = Offset(translate, 0f),
        end = Offset(translate + 400f, 0f),
    )
}

/** Skeleton for a single 2:3 poster card. */
@Composable
fun VeloraPosterSkeleton(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(VeloraRadius.Card))
            .background(rememberShimmerBrush()),
    )
}

/** Skeleton for a hero banner. */
@Composable
fun VeloraHeroSkeleton(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 10f)
            .background(rememberShimmerBrush()),
    )
}

/** Skeleton for a titled poster row (header + horizontal poster cards). */
@Composable
fun VeloraRowSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 5,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = VeloraSpacing.Large)
                .width(140.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(VeloraRadius.Small))
                .background(rememberShimmerBrush()),
        )
        Row(
            modifier = Modifier
                .padding(horizontal = VeloraSpacing.Large)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            repeat(itemCount) {
                VeloraPosterSkeleton(modifier = Modifier.width(96.dp))
            }
        }
    }
}
