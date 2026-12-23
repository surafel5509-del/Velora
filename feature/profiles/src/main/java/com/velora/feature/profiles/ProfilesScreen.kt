package com.velora.feature.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.velora.core.designsystem.components.VeloraBackendNotConfigured
import com.velora.core.designsystem.components.VeloraButton
import com.velora.core.designsystem.components.VeloraGlassCard
import com.velora.core.designsystem.components.VeloraGlassIconButton
import com.velora.core.designsystem.components.VeloraPinField
import com.velora.core.designsystem.components.VeloraSecondaryButton
import com.velora.core.designsystem.components.VeloraStateView
import com.velora.core.designsystem.components.VeloraTextButton
import com.velora.core.designsystem.components.VeloraTextField
import com.velora.core.designsystem.theme.VeloraAccent
import com.velora.core.designsystem.theme.VeloraBackground
import com.velora.core.designsystem.theme.VeloraPrimary
import com.velora.core.designsystem.theme.VeloraRadius
import com.velora.core.designsystem.theme.VeloraSpacing
import com.velora.core.domain.model.Profile

/**
 * "Who's watching?" — the profile picker, which doubles as the profile manager
 * (add, rename, kids profile, parental PIN, remove).
 *
 * Choosing a profile with a parental PIN asks for the PIN first; that is what
 * keeps a child inside the kids profile.
 */
@Composable
fun ProfilesScreen(
    setupGuidePath: String,
    onProfileChosen: () -> Unit,
    onOpenSetup: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: ProfilesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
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
                .padding(VeloraSpacing.XLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onBack != null) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    VeloraGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = onBack,
                        contentDescription = "Back",
                    )
                }
            }

            Spacer(Modifier.height(VeloraSpacing.Large))
            Text(
                text = "Who's watching?",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(VeloraSpacing.Small))
            Text(
                text = "Everyone gets their own list, history and recommendations.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(VeloraSpacing.XLarge))

            when {
                state.backendNotConfigured -> VeloraBackendNotConfigured(
                    setupGuidePath = setupGuidePath,
                    onOpenSetup = onOpenSetup,
                )

                state.isLoading -> VeloraStateView(
                    title = "Loading profiles",
                    message = "One moment…",
                )

                state.error != null -> VeloraStateView(
                    title = "Couldn't load profiles",
                    message = state.error.orEmpty(),
                    actionText = "Try again",
                    onAction = viewModel::refresh,
                )

                else -> ProfileGrid(
                    state = state,
                    onSelect = { profile -> viewModel.onProfileSelected(profile, onProfileChosen) },
                    onAdd = viewModel::openAddProfile,
                    onLongPress = { profile -> viewModel.openRename(profile) },
                )
            }
        }
    }

    when (val dialog = state.dialog) {
        ProfilesDialog.None -> Unit

        ProfilesDialog.AddProfile -> AddProfileDialog(
            isSubmitting = state.isSubmitting,
            onConfirm = viewModel::createProfile,
            onDismiss = viewModel::dismissDialog,
        )

        is ProfilesDialog.RenameProfile -> RenameProfileDialog(
            profile = dialog.profile,
            isSubmitting = state.isSubmitting,
            onConfirm = { name -> viewModel.renameProfile(dialog.profile.id, name) },
            onDelete = { viewModel.openDelete(dialog.profile) },
            onSetPin = { viewModel.openSetPin(dialog.profile) },
            onDismiss = viewModel::dismissDialog,
        )

        is ProfilesDialog.SetPin -> SetPinDialog(
            profile = dialog.profile,
            isSubmitting = state.isSubmitting,
            onConfirm = { pin -> viewModel.setParentalPin(dialog.profile.id, pin) },
            onRemove = { viewModel.setParentalPin(dialog.profile.id, null) },
            onDismiss = viewModel::dismissDialog,
        )

        is ProfilesDialog.DeleteProfile -> DeleteProfileDialog(
            profile = dialog.profile,
            isSubmitting = state.isSubmitting,
            onConfirm = { viewModel.deleteProfile(dialog.profile.id) },
            onDismiss = viewModel::dismissDialog,
        )

        is ProfilesDialog.EnterPin -> EnterPinDialog(
            profile = dialog.profile,
            attempts = dialog.attempts,
            error = state.message,
            onConfirm = { pin -> viewModel.onPinEntered(pin, onProfileChosen) },
            onDismiss = viewModel::dismissDialog,
        )
    }
}

@Composable
private fun ProfileGrid(
    state: ProfilesUiState,
    onSelect: (Profile) -> Unit,
    onAdd: () -> Unit,
    onLongPress: (Profile) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 128.dp),
        horizontalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Large),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(state.profiles, key = { it.id }) { profile ->
            ProfileTile(
                profile = profile,
                isActive = profile.id == state.activeProfileId,
                onClick = { onSelect(profile) },
                onLongClick = { onLongPress(profile) },
            )
        }
        if (state.canAddProfile) {
            item(key = "add-profile") {
                AddProfileTile(onClick = onAdd)
            }
        }
    }
}

@Composable
private fun ProfileTile(
    profile: Profile,
    isActive: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ringColor = if (isActive) VeloraAccent else Color.White.copy(alpha = 0.12f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        modifier = Modifier
            .clip(RoundedCornerShape(VeloraRadius.Card))
            .clickable(onClick = onClick)
            .padding(VeloraSpacing.Small),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (profile.isKids) {
                                listOf(VeloraAccent, VeloraPrimary)
                            } else {
                                listOf(VeloraPrimary, VeloraPrimary.copy(alpha = 0.6f))
                            },
                        ),
                    )
                    .border(width = 2.dp, color = ringColor, shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (profile.isKids) {
                    Icon(
                        imageVector = Icons.Filled.ChildCare,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                } else {
                    Text(
                        text = profile.initials,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                }
            }
            if (profile.hasPin) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "PIN protected",
                    tint = VeloraAccent,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp),
                )
            }
            if (isActive) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Current profile",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(20.dp),
                )
            }
        }
        Text(
            text = profile.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
        )
        if (profile.isKids) {
            Text(
                text = "Kids",
                style = MaterialTheme.typography.labelSmall,
                color = VeloraAccent,
            )
        }
        VeloraTextButton(onClick = onLongClick) { Text("Manage") }
    }
}

@Composable
private fun AddProfileTile(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VeloraSpacing.Small),
        modifier = Modifier
            .clip(RoundedCornerShape(VeloraRadius.Card))
            .clickable(onClick = onClick)
            .padding(VeloraSpacing.Small),
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(2.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp),
            )
        }
        Text(
            text = "Add profile",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddProfileDialog(
    isSubmitting: Boolean,
    onConfirm: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var isKids by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ProfileDialog(title = "Add profile", onDismiss = onDismiss) {
        VeloraTextField(
            value = name,
            onValueChange = { name = it; error = null },
            label = "Name",
            error = error,
            imeAction = ImeAction.Done,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.width(200.dp)) {
                Text("Kids profile", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Only family titles, PIN-protected settings",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = isKids, onCheckedChange = { isKids = it })
        }
        VeloraButton(
            onClick = {
                if (name.trim().length < 2) {
                    error = "Use at least 2 characters."
                } else {
                    onConfirm(name, isKids)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = isSubmitting,
        ) { Text("Create profile") }
    }
}

@Composable
private fun RenameProfileDialog(
    profile: Profile,
    isSubmitting: Boolean,
    onConfirm: (String) -> Unit,
    onDelete: () -> Unit,
    onSetPin: () -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(profile.name) }
    ProfileDialog(title = "Manage ${profile.name}", onDismiss = onDismiss) {
        VeloraTextField(
            value = name,
            onValueChange = { name = it },
            label = "Name",
            imeAction = ImeAction.Done,
        )
        VeloraButton(
            onClick = { onConfirm(name) },
            modifier = Modifier.fillMaxWidth(),
            loading = isSubmitting,
        ) { Text("Save name") }
        VeloraSecondaryButton(
            onClick = onSetPin,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Filled.Lock,
        ) {
            Text(if (profile.hasPin) "Change parental PIN" else "Set parental PIN")
        }
        if (!profile.isOwner) {
            VeloraTextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                Text("Remove this profile", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun SetPinDialog(
    profile: Profile,
    isSubmitting: Boolean,
    onConfirm: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    ProfileDialog(title = "Parental PIN for ${profile.name}", onDismiss = onDismiss) {
        Text(
            text = "The PIN is asked before leaving a kids profile and before opening Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        VeloraPinField(
            value = pin,
            onValueChange = { pin = it; error = null },
            isError = error != null,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(VeloraSpacing.Small))
        VeloraButton(
            onClick = {
                if (pin.length != Profile.PIN_LENGTH) {
                    error = "Enter ${Profile.PIN_LENGTH} digits."
                } else {
                    onConfirm(pin)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = isSubmitting,
        ) { Text("Save PIN") }
        if (profile.hasPin) {
            VeloraTextButton(onClick = onRemove, modifier = Modifier.fillMaxWidth()) {
                Text("Remove PIN")
            }
        }
    }
}

@Composable
private fun DeleteProfileDialog(
    profile: Profile,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ProfileDialog(title = "Remove ${profile.name}?", onDismiss = onDismiss) {
        Text(
            text = "Their list, history and progress go with them. Your account stays untouched.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(VeloraSpacing.Small))
        VeloraButton(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            loading = isSubmitting,
        ) { Text("Remove profile") }
        VeloraTextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("Keep it") }
    }
}

@Composable
private fun EnterPinDialog(
    profile: Profile,
    attempts: Int,
    error: String?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    ProfileDialog(title = "Enter PIN for ${profile.name}", onDismiss = onDismiss) {
        Icon(
            imageVector = Icons.Filled.Lock,
            contentDescription = null,
            tint = VeloraPrimary,
            modifier = Modifier.size(32.dp),
        )
        VeloraPinField(
            value = pin,
            onValueChange = { pin = it },
            isError = error != null,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (attempts >= 3) {
            Text(
                text = "Still locked. Ask whoever set the PIN, or reset it from the main profile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(VeloraSpacing.Small))
        VeloraButton(
            onClick = { onConfirm(pin) },
            modifier = Modifier.fillMaxWidth(),
            enabled = pin.length == Profile.PIN_LENGTH,
        ) { Text("Unlock") }
    }
}

@Composable
private fun ProfileDialog(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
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
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                content()
            }
        }
    }
}

