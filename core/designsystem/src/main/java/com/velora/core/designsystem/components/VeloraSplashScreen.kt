package com.velora.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraSpacing
import kotlinx.coroutines.delay

/**
 * Animated Velora splash: the beam-of-light logo with the tagline fading in.
 * Calls [onFinished] after the intro (~1.6s) so the app can continue.
 */
@Composable
fun VeloraSplashScreen(
    modifier: Modifier = Modifier,
    onFinished: () -> Unit,
) {
    var showTagline by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(400)
        showTagline = true
        delay(1200)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1B1B2E), VeloraBackground),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        ) {
            VeloraLogo(modifier = Modifier.size(120.dp), animated = true)
            AnimatedVisibility(
                visible = showTagline,
                enter = fadeIn(tween(600)) + slideInVertically(tween(600)) { it / 2 },
                exit = fadeOut(),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "VELORA",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Stories that light you up",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
