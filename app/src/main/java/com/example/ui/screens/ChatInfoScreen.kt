package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatRowItem
import com.example.data.model.PublicProfile
import com.example.ui.components.KuzAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings

@Composable
fun ChatInfoScreen(
    currentUserId: String,
    row: ChatRowItem,
    allProfiles: List<PublicProfile>,
    onBack: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onStartCall: (peerId: String, peerName: String, peerAvatarColor: Long, callType: String) -> Unit,
    onUpdateGroup: (title: String, description: String) -> Unit,
    onLeaveGroup: () -> Unit,
    onDeleteChat: () -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val isGroup = row.chat.chatType == "group"
    val isAdmin = row.chat.adminUids.contains(currentUserId)
    val profileMap = remember(allProfiles) { allProfiles.associateBy { it.uid } }

    var showEditGroup by remember { mutableStateOf(false) }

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
                    Text(
                        text = if (isGroup) strings.groupInfo else strings.contactInfo,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    if (isGroup && isAdmin) {
                        IconButton(onClick = { showEditGroup = true }) {
                            Icon(Icons.Filled.Edit, strings.edit, tint = Color.White)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(24.dp))
            KuzAvatar(
                name = row.displayTitle,
                colorLong = row.displayAvatarColor,
                photoUrl = row.displayPhotoUrl,
                size = 96.dp,
                isGroup = isGroup,
            )
            Spacer(Modifier.height(12.dp))
            Text(row.displayTitle, style = MaterialTheme.typography.headlineMedium)
            if (row.chat.description.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    row.chat.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (row.chat.chatType != "self") {
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Surface(
                        onClick = {
                            onStartCall(row.peerUid ?: row.chat.id, row.displayTitle, row.displayAvatarColor, "voice")
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(strings.voiceCall, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Surface(
                        onClick = {
                            onStartCall(row.peerUid ?: row.chat.id, row.displayTitle, row.displayAvatarColor, "video")
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            Text(strings.videoCall, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = KuzTheme.colors.divider)

            // Switches
            InfoToggleRow(strings.muteChat, row.pref?.muted == true) { onToggleMute() }
            InfoToggleRow(strings.pinChat, row.pref?.pinned == true) { onTogglePin() }
            InfoToggleRow(strings.archiveChat, row.pref?.archived == true) { onToggleArchive() }

            if (isGroup) {
                HorizontalDivider(color = KuzTheme.colors.divider)
                SectionHeader("${strings.members} (${row.chat.memberUids.size})")
                row.chat.memberUids.forEach { uid ->
                    val person = profileMap[uid]
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KuzAvatar(
                            name = person?.displayName ?: "Kuz",
                            colorLong = person?.avatarColor ?: 0xFF008069L,
                            photoUrl = person?.photoUrl.orEmpty(),
                            size = 42.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (uid == currentUserId) "${person?.displayName ?: "You"} (You)"
                            else person?.displayName ?: "Kuz User",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (row.chat.adminUids.contains(uid)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    strings.adminBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = KuzTheme.colors.divider)
            Spacer(Modifier.height(8.dp))

            if (isGroup && !isAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onLeaveGroup)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Text(strings.leaveGroup, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }

            if (isAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onDeleteChat)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Text(strings.deleteChat, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showEditGroup) {
        var title by remember { mutableStateOf(row.chat.title) }
        var desc by remember { mutableStateOf(row.chat.description) }
        AlertDialog(
            onDismissRequest = { showEditGroup = false },
            title = { Text(strings.edit) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { if (it.length <= 100) title = it }, label = { Text(strings.groupName) })
                    OutlinedTextField(value = desc, onValueChange = { if (it.length <= 300) desc = it }, label = { Text(strings.groupDescription) })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onUpdateGroup(title.trim(), desc.trim())
                        showEditGroup = false
                    }
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEditGroup = false }) { Text(strings.cancel) }
            },
        )
    }
}

@Composable
private fun InfoToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
