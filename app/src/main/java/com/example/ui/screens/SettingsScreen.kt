package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.media.CloudMediaManager
import com.example.data.model.PublicProfile
import com.example.data.model.UserSettings
import com.example.ui.components.KuzAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ChatThemePresets
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    myProfile: PublicProfile?,
    settings: UserSettings?,
    currentThemeMode: String,
    currentWallpaper: String,
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onOpenSavedContacts: () -> Unit,
    onOpenBackupRestore: () -> Unit = {},
    onOpenGetVerified: () -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onUpdateProfile: (displayName: String, about: String, photoUrl: String?) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetWallpaper: (String) -> Unit,
    onToggleReadReceipts: (Boolean) -> Unit,
    onToggleLastSeen: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showEditProfile by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var isUploadingPhoto by remember { mutableStateOf(false) }

    val profilePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isUploadingPhoto = true
                CloudMediaManager.uploadPhoto(context, uri)
                    .onSuccess { uploaded ->
                        onUpdateProfile(
                            myProfile?.displayName ?: "Kuz User",
                            myProfile?.about ?: "Hey there! I am using Kuz Chat.",
                            uploaded.kuzUri,
                        )
                        Toast.makeText(context, "Profile picture updated!", Toast.LENGTH_SHORT).show()
                    }
                    .onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Failed to upload profile picture",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                isUploadingPhoto = false
            }
        }
    }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Text(strings.settings, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            // Profile card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showEditProfile = true }
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .testTag("edit_profile_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clickable(enabled = !isUploadingPhoto) {
                            profilePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("change_profile_photo_button"),
                ) {
                    KuzAvatar(
                        name = myProfile?.displayName ?: "Kuz",
                        colorLong = myProfile?.avatarColor ?: 0xFF008069L,
                        photoUrl = myProfile?.photoUrl.orEmpty(),
                        size = 64.dp,
                    )
                    if (isUploadingPhoto) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(2.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Change profile picture",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = myProfile?.displayName ?: "Kuz User",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (myProfile?.verified == true) {
                            Spacer(Modifier.width(6.dp))
                            VerifiedBadge(size = 20.dp)
                        }
                    }
                    Text(
                        text = myProfile?.about ?: "Hey there! I am using Kuz Chat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!settings?.email.isNullOrBlank()) {
                        Text(
                            text = settings?.email.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        )
                    }
                }
                Icon(Icons.Filled.Edit, contentDescription = strings.edit, tint = MaterialTheme.colorScheme.primary)
            }

            HorizontalDivider(color = KuzTheme.colors.divider)

            // Saved Contacts shortcut
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSavedContacts)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("settings_saved_contacts_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Contacts, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.savedContacts, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Manage saved phone numbers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = KuzTheme.colors.divider)

            // Backup & Restore shortcut
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenBackupRestore)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("settings_backup_restore_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.CloudUpload, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Backup & Restore", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Back up chats and saved phone numbers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = KuzTheme.colors.divider)

            // Get Verified row (visible to all users)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenGetVerified)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("settings_get_verified_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = strings.getVerified,
                    tint = Color(0xFF1D9BF0),
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (myProfile?.verified == true) strings.verifiedActive else strings.getVerified,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1D9BF0),
                    )
                    Text(
                        text = if (myProfile?.verified == true) "Blue badge is active on your profile"
                        else "TSh 2,000/mo (~$0.80) · TSh 10,000/yr (~$4.00)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            HorizontalDivider(color = KuzTheme.colors.divider)

            if (isAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAdminPanel)
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                        .testTag("settings_admin_panel_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = strings.adminPanel,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.adminPanel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = strings.adminPanelSub,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = KuzTheme.colors.divider)
            }

            // Theme Mode
            SectionHeader(strings.theme)
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Outlined.Palette, null, tint = MaterialTheme.colorScheme.primary)
                FilterChip(
                    selected = currentThemeMode == "system",
                    onClick = { onSetThemeMode("system") },
                    label = { Text(strings.themeSystem) },
                )
                FilterChip(
                    selected = currentThemeMode == "light",
                    onClick = { onSetThemeMode("light") },
                    label = { Text(strings.themeLight) },
                )
                FilterChip(
                    selected = currentThemeMode == "dark",
                    onClick = { onSetThemeMode("dark") },
                    label = { Text(strings.themeDark) },
                )
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = KuzTheme.colors.divider)

            // Chat Theme & Wallpaper
            SectionHeader("Chat Theme & Wallpaper")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(ChatThemePresets, key = { it.id }) { preset ->
                    val selected = currentWallpaper == preset.id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clickable { onSetWallpaper(preset.id) }
                            .testTag("settings_chat_theme_${preset.id}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(preset.swatchColor)
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier.border(1.dp, KuzTheme.colors.divider, CircleShape)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = KuzTheme.colors.divider)

            // Privacy & Notifications
            SectionHeader(strings.privacy)
            SettingsSwitchRow(strings.readReceipts, settings?.readReceipts ?: true, onToggleReadReceipts)
            SettingsSwitchRow(strings.lastSeen, settings?.lastSeenVisible ?: true, onToggleLastSeen)
            SettingsSwitchRow(strings.notifications, settings?.notificationsEnabled ?: true, onToggleNotifications)

            HorizontalDivider(color = KuzTheme.colors.divider)
            Spacer(Modifier.height(8.dp))

            // Sign Out
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSignOutConfirm = true }
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .testTag("sign_out_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(14.dp))
                Text(
                    text = strings.signOut,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = "Kuz Chat v1.0",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 24.dp),
            )
        }
    }

    if (showEditProfile) {
        var name by remember { mutableStateOf(myProfile?.displayName.orEmpty()) }
        var about by remember { mutableStateOf(myProfile?.about.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text(strings.profile) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedButton(
                        onClick = {
                            profilePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isUploadingPhoto,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("dialog_change_photo_button"),
                    ) {
                        Icon(Icons.Filled.CameraAlt, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isUploadingPhoto) "Uploading photo..." else "Change Profile Picture")
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(strings.displayName) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = about,
                        onValueChange = { if (it.length <= 200) about = it },
                        label = { Text(strings.about) },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onUpdateProfile(name.trim(), about.trim(), null)
                        showEditProfile = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text(strings.cancel) }
            },
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(strings.signOut) },
            text = { Text(strings.signOutConfirm) },
            confirmButton = {
                Button(onClick = {
                    showSignOutConfirm = false
                    onSignOut()
                }) { Text(strings.signOut) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text(strings.cancel) }
            },
        )
    }
}

@Composable
private fun SettingsSwitchRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChanged(!checked) }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChanged)
    }
}
