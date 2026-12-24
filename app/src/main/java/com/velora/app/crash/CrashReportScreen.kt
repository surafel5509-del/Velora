package com.velora.app.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraSecondaryButton
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * Shown instead of the app when the previous run ended in a crash.
 *
 * The point is that a crash becomes readable and copyable rather than a window
 * that closes. "Continue anyway" clears the report and starts the app normally,
 * so a one-off failure never locks anyone out of their own device.
 */
@Composable
fun CrashReportScreen(
    report: String,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(VeloraSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Text(
            text = "Velora closed unexpectedly",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "This is the report from the last run. Copy it and send it on — " +
                "it says exactly what failed and on which device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(VeloraSpacing.Small)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = report,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Small)) {
            VeloraSecondaryButton(
                onClick = {
                    copyToClipboard(context, report)
                    copied = true
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (copied) "Copied" else "Copy report")
            }
            VeloraButton(
                onClick = onContinue,
                modifier = Modifier.weight(1f),
            ) {
                Text("Continue anyway")
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("Velora crash report", text))
}
