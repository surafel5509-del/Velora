package com.velora.app.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraLogo
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraSpacing

/**
 * In-app setup guide shown whenever a screen needs the Supabase backend and
 * this build has none.
 *
 * It repeats the exact four steps from `docs/SUPABASE-SETUP.md`, so someone
 * building Velora for the first time is never stuck staring at an empty app.
 */
@Composable
fun SetupGuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VeloraBackground,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(VeloraSpacing.XLarge),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        ) {
            VeloraGlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                onClick = onBack,
                contentDescription = "Back",
            )
            VeloraLogo()
            Text(
                text = "Connect Velora to Supabase",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Velora has no demo content — everything you see comes from your own " +
                    "Supabase project. Four steps and you're running.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SetupStep(
                number = 1,
                title = "Create a Supabase project",
                body = "supabase.com → New project. Any region close to your viewers. " +
                    "The free tier is enough to start.",
            )
            SetupStep(
                number = 2,
                title = "Run the database migration",
                body = "SQL Editor → New query → paste supabase/migrations/001_initial_schema.sql " +
                    "from this repository → Run. That creates the tables, the Row Level Security " +
                    "policies and the storage buckets.",
            )
            SetupStep(
                number = 3,
                title = "Deploy the Edge Functions",
                body = "Deploy tmdb-proxy, framextv-proxy, stream-url, notifications and " +
                    "delete-account from supabase/functions/. Add your TMDB key as the " +
                    "TMDB_API_KEY secret in the function settings — never in the app.",
            )
            SetupStep(
                number = 4,
                title = "Add the project to the app",
                body = "Copy local.properties.example to local.properties and set:\n\n" +
                    "SUPABASE_URL=https://your-project.supabase.co\n" +
                    "SUPABASE_ANON_KEY=your-anon-key\n\n" +
                    "Sync Gradle, run the app, and sign up. The anon key is publishable by " +
                    "design; Row Level Security protects the data.",
            )

            Spacer(Modifier.height(VeloraSpacing.Large))
            Text(
                text = "Full walkthrough: docs/SUPABASE-SETUP.md",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SetupStep(number: Int, title: String, body: String) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "$number. $title",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
