package com.velora.core.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * Shown by every screen when this build has no Supabase project configured.
 *
 * Velora ships no demo catalog and no demo accounts, so instead of inventing
 * content the app says plainly what is missing and offers the setup guide.
 *
 * @param setupGuidePath repository-relative path of the guide, printed so the
 *   reader can find it in the checkout.
 * @param onOpenSetup opens the in-app setup guide screen.
 * @param title screen-specific headline, e.g. "Search needs your backend".
 */
@Composable
fun VeloraBackendNotConfigured(
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Connect your backend",
    icon: ImageVector = Icons.Filled.RocketLaunch,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(VeloraSpacing.XXLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp),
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
            text = "VELORA has no content of its own. Sign in, the catalog, My List, " +
                "downloads and notifications all come from your Supabase project, and this " +
                "build does not have one configured yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(VeloraSpacing.Medium))
        Text(
            text = "Add SUPABASE_URL and SUPABASE_ANON_KEY to local.properties and rebuild.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(VeloraSpacing.XLarge))
        VeloraButton(onClick = onOpenSetup) { Text("Open the setup guide") }
        if (setupGuidePath.isNotBlank()) {
            Spacer(Modifier.height(VeloraSpacing.Medium))
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.height(VeloraSpacing.XSmall))
            Text(
                text = setupGuidePath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Slim inline variant, for when a single section of a screen cannot reach the
 * backend but the rest of the screen is still useful.
 */
@Composable
fun VeloraBackendNotice(
    message: String,
    modifier: Modifier = Modifier,
    onOpenSetup: (() -> Unit)? = null,
) {
    VeloraGlassCard(modifier = modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Filled.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
        if (onOpenSetup != null) {
            Spacer(Modifier.height(VeloraSpacing.Small))
            VeloraTextButton(onClick = onOpenSetup) { Text("Open the setup guide") }
        }
    }
}
