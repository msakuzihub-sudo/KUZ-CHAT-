package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CallLog
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.util.UiState
import com.example.data.util.formatDuration
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzEmptyState
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsTabScreen(
    currentUserId: String,
    callsState: UiState<List<CallLog>>,
    profilesState: UiState<List<PublicProfile>>,
    contactsState: UiState<List<SavedContact>>,
    onOpenSavedContacts: () -> Unit,
    onStartCall: (peerId: String, peerName: String, peerAvatarColor: Long, callType: String) -> Unit,
    onStartGroupCall: (title: String, participantUids: List<String>, callType: String) -> Unit = { _, _, _ -> },
    onDeleteCall: (String) -> Unit,
) {
    val strings = LocalStrings.current
    var showContactPicker by remember { mutableStateOf(false) }
    var showGroupCallPicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item(key = "create_call") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showContactPicker = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("start_call_link_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = strings.createCallLink,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.createCallLink, style = MaterialTheme.typography.titleMedium)
                    Text(
                        strings.createCallLinkSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "create_group_call") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGroupCallPicker = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("start_group_call_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = "New group call",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("New group call (2+ people)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Pick multiple contacts for a voice or video call",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item(key = "saved_numbers_shortcut") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSavedContacts)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("calls_saved_contacts_row"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Contacts,
                            contentDescription = strings.savedContacts,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.savedContacts, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Save numbers to dial, voice call, or video call",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        when (callsState) {
            is UiState.Loading -> {
                item {
                    Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        callsState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            is UiState.Success -> {
                if (callsState.data.isEmpty()) {
                    item(key = "empty_calls") {
                        KuzEmptyState(
                            title = strings.noCallsTitle,
                            subtitle = strings.noCallsSubtitle,
                            iconContent = {
                                Icon(
                                    imageVector = Icons.Outlined.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(64.dp),
                                )
                            },
                        )
                    }
                } else {
                    item(key = "recent_hdr") {
                        SectionHeader(strings.recentCalls)
                    }
                    items(callsState.data, key = { it.id }) { call ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onStartCall(call.peerId, call.peerName, call.peerAvatarColor, call.callType)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KuzAvatar(name = call.peerName, colorLong = call.peerAvatarColor, size = 48.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = call.peerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (call.status == "missed") MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurface,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val dirIcon = when {
                                        call.status == "missed" -> Icons.Filled.CallMissed
                                        call.direction == "incoming" -> Icons.AutoMirrored.Filled.CallReceived
                                        else -> Icons.AutoMirrored.Filled.CallMade
                                    }
                                    Icon(
                                        imageVector = dirIcon,
                                        contentDescription = null,
                                        tint = if (call.status == "missed") MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = buildString {
                                            append(friendlyTimestamp(call.createdAt, strings.today, strings.yesterday))
                                            if (call.durationSeconds > 0) {
                                                append(" • ")
                                                append(formatDuration(call.durationSeconds))
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    onStartCall(call.peerId, call.peerName, call.peerAvatarColor, "voice")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Call,
                                    contentDescription = strings.voiceCall,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(
                                onClick = {
                                    onStartCall(call.peerId, call.peerName, call.peerAvatarColor, "video")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = strings.videoCall,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                            IconButton(onClick = { onDeleteCall(call.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Delete call",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showContactPicker) {
        val sheetState = rememberModalBottomSheetState()
        val contacts = (profilesState as? UiState.Success)?.data
            ?.filter { it.uid != currentUserId }
            .orEmpty()
        val saved = (contactsState as? UiState.Success)?.data.orEmpty()
        ModalBottomSheet(onDismissRequest = { showContactPicker = false }, sheetState = sheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text(
                    strings.createCallLink,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
                if (saved.isNotEmpty()) {
                    SectionHeader(strings.savedContacts)
                    saved.forEach { sc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KuzAvatar(name = sc.name, colorLong = sc.avatarColor, size = 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sc.name, style = MaterialTheme.typography.titleMedium)
                                Text(sc.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = {
                                showContactPicker = false
                                onStartCall(sc.id, sc.name, sc.avatarColor, "voice")
                            }) {
                                Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                showContactPicker = false
                                onStartCall(sc.id, sc.name, sc.avatarColor, "video")
                            }) {
                                Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                SectionHeader(strings.peopleOnKuz)
                val myProfile = (profilesState as? UiState.Success)?.data?.firstOrNull { it.uid == currentUserId }
                val allTargets = if (contacts.isEmpty() && myProfile != null) listOf(myProfile) else contacts
                allTargets.forEach { person ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KuzAvatar(name = person.displayName, colorLong = person.avatarColor, photoUrl = person.photoUrl, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (person.uid == currentUserId) "${person.displayName} (You)" else person.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            showContactPicker = false
                            onStartCall(person.uid, person.displayName, person.avatarColor, "voice")
                        }) {
                            Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            showContactPicker = false
                            onStartCall(person.uid, person.displayName, person.avatarColor, "video")
                        }) {
                            Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }

    if (showGroupCallPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val peers = (profilesState as? UiState.Success)?.data
            ?.filter { it.uid != currentUserId }
            .orEmpty()
        val selectedUids = remember { mutableStateListOf<String>() }
        var groupCallTitle by remember { mutableStateOf("") }

        ModalBottomSheet(onDismissRequest = { showGroupCallPicker = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "New group call",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Select 1 to 7 contacts to call together (max 8 participants including you).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = groupCallTitle,
                    onValueChange = { if (it.length <= 60) groupCallTitle = it },
                    label = { Text("Call name (optional)") },
                    placeholder = { Text("e.g. Family Catchup") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("group_call_title_input"),
                )
                if (peers.isEmpty()) {
                    Text(
                        text = strings.noContactsFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        items(peers, key = { "gc_${it.uid}" }) { person ->
                            val isChecked = selectedUids.contains(person.uid)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isChecked) {
                                            selectedUids.remove(person.uid)
                                        } else if (selectedUids.size < 7) {
                                            selectedUids.add(person.uid)
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                KuzAvatar(
                                    name = person.displayName,
                                    colorLong = person.avatarColor,
                                    photoUrl = person.photoUrl,
                                    size = 44.dp,
                                    showOnlineDot = person.online,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(person.displayName, style = MaterialTheme.typography.titleSmall)
                                    if (person.phoneNumber.isNotBlank()) {
                                        Text(
                                            person.phoneNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        if (checked && selectedUids.size < 7) {
                                            if (!selectedUids.contains(person.uid)) selectedUids.add(person.uid)
                                        } else {
                                            selectedUids.remove(person.uid)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (selectedUids.isNotEmpty()) {
                                val fallbackName = if (selectedUids.size == 1) {
                                    peers.firstOrNull { it.uid == selectedUids[0] }?.displayName ?: "Voice Call"
                                } else "Group Audio Call (${selectedUids.size + 1})"
                                showGroupCallPicker = false
                                onStartGroupCall(
                                    groupCallTitle.trim().ifBlank { fallbackName },
                                    selectedUids.toList(),
                                    "voice",
                                )
                            }
                        },
                        enabled = selectedUids.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("start_group_audio_call_btn"),
                    ) {
                        Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Audio (${selectedUids.size + 1})")
                    }
                    Button(
                        onClick = {
                            if (selectedUids.isNotEmpty()) {
                                val fallbackName = if (selectedUids.size == 1) {
                                    peers.firstOrNull { it.uid == selectedUids[0] }?.displayName ?: "Video Call"
                                } else "Group Video Call (${selectedUids.size + 1})"
                                showGroupCallPicker = false
                                onStartGroupCall(
                                    groupCallTitle.trim().ifBlank { fallbackName },
                                    selectedUids.toList(),
                                    "video",
                                )
                            }
                        },
                        enabled = selectedUids.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("start_group_video_call_btn"),
                    ) {
                        Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Video (${selectedUids.size + 1})")
                    }
                }
            }
        }
    }
}
