package com.velora.core.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraPrimaryGradient
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing

private val ButtonShape = RoundedCornerShape(VeloraRadius.Card)
private val ButtonContentPadding = PaddingValues(
    horizontal = VeloraSpacing.XLarge,
    vertical = VeloraSpacing.Small,
)

/**
 * Primary Velora button: violet gradient fill, white label, 52dp minimum
 * height and a subtle press-scale animation (200–300ms motion budget).
 */
@Composable
fun VeloraButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        label = "veloraButtonPress",
    )
    val brush = if (enabled) {
        VeloraPrimaryGradient
    } else {
        Brush.linearGradient(listOf(Color.Gray, Color.Gray))
    }
    Button(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 52.dp)
            .background(brush, ButtonShape),
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Color.White.copy(alpha = 0.6f),
        ),
        contentPadding = ButtonContentPadding,
    ) {
        ButtonLeadingContent(loading = loading, leadingIcon = leadingIcon)
        content()
    }
}

/**
 * Secondary button: translucent glass surface with a soft border.
 */
@Composable
fun VeloraSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        label = "veloraSecondaryButtonPress",
    )
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 52.dp),
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = ButtonShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
        contentPadding = ButtonContentPadding,
    ) {
        ButtonLeadingContent(loading = loading, leadingIcon = leadingIcon)
        content()
    }
}

/** Quiet text button for tertiary actions. */
@Composable
fun VeloraTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        contentPadding = PaddingValues(horizontal = VeloraSpacing.Large),
        content = content,
    )
}

/**
 * Circular glass icon button (48dp touch target) used for hero and player
 * actions such as "add to My List" and "more info".
 */
@Composable
fun VeloraGlassIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ButtonLeadingContent(loading: Boolean, leadingIcon: ImageVector?) {
    when {
        loading -> {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color.White,
            )
            Spacer(Modifier.width(VeloraSpacing.Small))
        }
        leadingIcon != null -> {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(VeloraSpacing.Small))
        }
    }
}
