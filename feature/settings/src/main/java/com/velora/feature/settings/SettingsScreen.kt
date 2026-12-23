package com.velora.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraConfirmDialog
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraTextField
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.PlaybackQuality
import com.velora.core.domain.model.Profile

/**
 * Settings: account and profiles, playback, downloads, language and
 * appearance, privacy, sign-out and account deletion.
 *
 * Deleting the account is a first-class, two-step flow that erases the Supabase
 * Auth user, every row in Postgres and the files in Storage — as required of
 * any app that lets people create an account.
 */
@Composable
fun SettingsScreen(
    setupGuidePath: String,
    onOpenSetup: () -> Unit,
    onManageProfiles: () -> Unit,
    onSignedOut: () -> Unit,
    onPrivacyPolicy: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }
    LaunchedEffect(state.signedOut, state.accountDeleted) {
        if (state.signedOut || state.accountDeleted) onSignedOut()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = VeloraBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(VeloraSpacing.Large),
            verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )

            if (state.backendNotConfigured) {
                VeloraBackendNotConfigured(
                    setupGuidePath = setupGuidePath,
                    onOpenSetup = onOpenSetup,
                    title = "Settings are local for now",
                )
            }

            AccountSection(
                state = state,
                onManageProfiles = onManageProfiles,
                onSelectProfile = viewModel::selectProfile,
            )

            PlaybackSection(
                state = state,
                onQualitySelected = viewModel::setQuality,
                onAutoplayChanged = viewModel::setAutoplayNextEpisode,
                onSubtitlesChanged = viewModel::setSubtitlesEnabled,
                onDataSaverChanged = viewModel::setDataSaver,
            )

            DownloadsSection(
                state = state,
                onWifiOnlyChanged = viewModel::setWifiOnlyDownloads,
            )

            AppearanceSection(
                state = state,
                onDarkThemeChanged = viewModel::setDarkTheme,
                onLanguageSelected = viewModel::setLanguage,
            )

            PrivacySection(
                onPrivacyPolicy = {
                    val custom = onPrivacyPolicy
                    if (custom != null) {
                        custom()
                    } else {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse("https://velora.app/privacy")),
                            )
                        }
                    }
                },
            )

            AccountActionsSection(
                onSignOut = viewModel::openSignOut,
                onSignOutEverywhere = viewModel::openSignOutEverywhere,
                onDeleteAccount = viewModel::openDeleteAccount,
            )

            Text(
                text = "Velora 1.0 · Free forever, no subscription, no ads.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }

    SettingsDialogs(state = state, viewModel = viewModel)
}

@Composable
private fun AccountSection(
    state: SettingsUiState,
    onManageProfiles: () -> Unit,
    onSelectProfile: (String) -> Unit,
) {
    SettingsCard(title = "Account") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(VeloraPrimary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = null,
                    tint = VeloraPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.user?.label?.takeIf { it.isNotBlank() } ?: "Not signed in",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = state.user?.email
                        ?: state.user?.phone
                        ?: "Sign in to sync your account",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        Text(
            text = "Who's watching",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.profiles.forEach { profile ->
            ProfileRow(
                profile = profile,
                selected = profile.id == state.activeProfile?.id,
                onClick = { onSelectProfile(profile.id) },
            )
        }
        VeloraTextButton(onClick = onManageProfiles) { Text("Manage profiles") }
    }
}

@Composable
private fun ProfileRow(profile: Profile, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(VeloraRadius.Small))
            .clickable(onClick = onClick)
            .padding(vertical = VeloraSpacing.Small, horizontal = VeloraSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Icon(
            imageVector = if (profile.isKids) Icons.Filled.ChildCare else Icons.Filled.Person,
            contentDescription = null,
            tint = if (profile.isKids) VeloraAccent else VeloraPrimary,
        )
        Text(
            text = profile.name + if (profile.isKids) " · Kids" else "",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (profile.hasPin) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "PIN protected",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Current profile",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun PlaybackSection(
    state: SettingsUiState,
    onQualitySelected: (PlaybackQuality) -> Unit,
    onAutoplayChanged: (Boolean) -> Unit,
    onSubtitlesChanged: (Boolean) -> Unit,
    onDataSaverChanged: (Boolean) -> Unit,
) {
    var showQuality by remember { mutableStateOf(false) }
    val preferences = state.preferences

    SettingsCard(title = "Playback") {
        ValueRow(
            icon = Icons.Filled.HighQuality,
            title = "Streaming quality",
            value = preferences.preferredQuality.label,
            onClick = { showQuality = true },
        )
        ToggleRow(
            icon = Icons.Filled.HighQuality,
            title = "Data saver",
            subtitle = "Caps quality to protect your mobile data",
            checked = preferences.dataSaver,
            onCheckedChange = onDataSaverChanged,
        )
        ToggleRow(
            icon = Icons.Filled.HighQuality,
            title = "Autoplay next episode",
            checked = preferences.autoplayNextEpisode,
            onCheckedChange = onAutoplayChanged,
        )
        ToggleRow(
            icon = Icons.Filled.HighQuality,
            title = "Subtitles on by default",
            checked = preferences.subtitlesEnabled,
            onCheckedChange = onSubtitlesChanged,
        )
    }

    if (showQuality) {
        OptionPickerDialog(
            title = "Streaming quality",
            options = qualityOptions.map { it.id to it.label },
            selectedId = preferences.preferredQuality.id,
            onSelect = { id ->
                onQualitySelected(PlaybackQuality.fromId(id))
                showQuality = false
            },
            onDismiss = { showQuality = false },
        )
    }
}

@Composable
private fun DownloadsSection(
    state: SettingsUiState,
    onWifiOnlyChanged: (Boolean) -> Unit,
) {
    SettingsCard(title = "Downloads") {
        ToggleRow(
            icon = Icons.Filled.Wifi,
            title = "Download on Wi-Fi only",
            subtitle = "Never use mobile data for downloads",
            checked = state.preferences.wifiOnlyDownloads,
            onCheckedChange = onWifiOnlyChanged,
        )
        Text(
            text = "Downloads keep their own quality and storage settings in the Downloads tab.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppearanceSection(
    state: SettingsUiState,
    onDarkThemeChanged: (Boolean) -> Unit,
    onLanguageSelected: (String) -> Unit,
) {
    var showLanguage by remember { mutableStateOf(false) }
    val preferences = state.preferences
    val currentLanguage = languageOptions.firstOrNull { it.tag == preferences.language }?.label
        ?: preferences.language

    SettingsCard(title = "Appearance & language") {
        ToggleRow(
            icon = Icons.Filled.Info,
            title = "Dark theme",
            subtitle = "Velora is designed dark-first",
            checked = preferences.darkTheme,
            onCheckedChange = onDarkThemeChanged,
        )
        ValueRow(
            icon = Icons.Filled.Language,
            title = "Language",
            value = currentLanguage,
            onClick = { showLanguage = true },
        )
    }

    if (showLanguage) {
        OptionPickerDialog(
            title = "App language",
            options = languageOptions.map { it.tag to it.label },
            selectedId = preferences.language,
            onSelect = { tag ->
                onLanguageSelected(tag)
                showLanguage = false
            },
            onDismiss = { showLanguage = false },
        )
    }
}

@Composable
private fun PrivacySection(onPrivacyPolicy: () -> Unit) {
    SettingsCard(title = "Privacy") {
        ValueRow(
            icon = Icons.Filled.Lock,
            title = "Privacy policy",
            value = null,
            onClick = onPrivacyPolicy,
        )
        Text(
            text = "Velora stores only what your account needs: your profiles, your list, your " +
                "progress and your preferences. Nothing is sold or shared with advertisers.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccountActionsSection(
    onSignOut: () -> Unit,
    onSignOutEverywhere: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    SettingsCard(title = "Account actions") {
        ValueRow(
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            title = "Sign out",
            value = null,
            onClick = onSignOut,
        )
        ValueRow(
            icon = Icons.AutoMirrored.Filled.ExitToApp,
            title = "Sign out of all devices",
            value = null,
            onClick = onSignOutEverywhere,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(VeloraRadius.Small))
                .clickable(onClick = onDeleteAccount)
                .padding(vertical = VeloraSpacing.Small, horizontal = VeloraSpacing.Small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
        ) {
            Icon(
                imageVector = Icons.Filled.DeleteForever,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
            )
            Column {
                Text(
                    text = "Delete account",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = "Permanently removes your account and all data",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    VeloraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        content()
    }
}

@Composable
private fun ToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ValueRow(
    icon: ImageVector,
    title: String,
    value: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(VeloraRadius.Small))
            .clickable(onClick = onClick)
            .padding(vertical = VeloraSpacing.Small, horizontal = VeloraSpacing.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OptionPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(VeloraRadius.Large),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VeloraSpacing.XLarge),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(VeloraSpacing.Small))
                options.forEach { (id, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(VeloraRadius.Small))
                            .clickable { onSelect(id) }
                            .padding(horizontal = VeloraSpacing.Small),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        if (id == selectedId) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(VeloraSpacing.Small))
                VeloraTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun SettingsDialogs(state: SettingsUiState, viewModel: SettingsViewModel) {
    when (state.dialog) {
        SettingsDialog.None -> Unit

        SettingsDialog.SignOut -> VeloraConfirmDialog(
            title = "Sign out?",
            message = "Your list stays on your account and comes back when you sign in again.",
            confirmText = "Sign out",
            dismissText = "Cancel",
            onConfirm = { viewModel.signOut(everywhere = false) },
            onDismiss = viewModel::dismissDialog,
        )

        SettingsDialog.SignOutEverywhere -> VeloraConfirmDialog(
            title = "Sign out of all devices?",
            message = "Every phone, tablet and TV signed in to this account will need to sign in again.",
            confirmText = "Sign out everywhere",
            dismissText = "Cancel",
            onConfirm = { viewModel.signOut(everywhere = true) },
            onDismiss = viewModel::dismissDialog,
            destructive = true,
        )

        SettingsDialog.DeleteAccountStep1 -> DeleteAccountExplainDialog(
            onContinue = viewModel::continueDeleteAccount,
            onDismiss = viewModel::dismissDialog,
        )

        SettingsDialog.DeleteAccountStep2 -> DeleteAccountConfirmDialog(
            typed = state.deleteConfirmationText,
            isConfirmed = state.isDeleteConfirmed,
            isSubmitting = state.isSubmitting,
            onTypedChange = viewModel::onDeleteConfirmationChange,
            onConfirm = viewModel::deleteAccount,
            onDismiss = viewModel::dismissDialog,
        )
    }
}

@Composable
private fun DeleteAccountExplainDialog(onContinue: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(VeloraRadius.Large),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(VeloraSpacing.XLarge),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "Delete your account?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "This permanently deletes:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DeletedItem("Your sign-in (Supabase Auth user)")
                DeletedItem("Your profiles and parental PINs")
                DeletedItem("My List, watch history and watch progress")
                DeletedItem("Your settings and any files you uploaded")
                Text(
                    text = "This cannot be undone, and it happens immediately. Velora is free — " +
                        "there is no subscription to cancel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VeloraButton(onClick = onContinue, modifier = Modifier.fillMaxWidth()) {
                    Text("I understand, continue")
                }
                VeloraTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Keep my account")
                }
            }
        }
    }
}

@Composable
private fun DeletedItem(text: String) {
    Text(
        text = "•  $text",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun DeleteAccountConfirmDialog(
    typed: String,
    isConfirmed: Boolean,
    isSubmitting: Boolean,
    onTypedChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(VeloraRadius.Large),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(VeloraSpacing.XLarge),
                verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Medium),
            ) {
                Text(
                    text = "Type ${SettingsUiState.DELETE_CONFIRMATION_WORD} to confirm",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "We delete your data on the server straight away. You can also request " +
                        "deletion from any browser on the Velora account-deletion page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                VeloraTextField(
                    value = typed,
                    onValueChange = onTypedChange,
                    label = SettingsUiState.DELETE_CONFIRMATION_WORD,
                    enabled = !isSubmitting,
                    imeAction = ImeAction.Done,
                )
                VeloraButton(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = isConfirmed,
                    loading = isSubmitting,
                ) { Text("Delete my account", color = Color.White) }
                VeloraTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel")
                }
            }
        }
    }
}
