package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.model.findMatchingProfileByPhone
import com.example.data.model.phoneMatchesQuery
import com.example.data.util.UiState
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzSearchBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.LocalStrings

@Composable
fun NewChatScreen(
    currentUserId: String,
    profilesState: UiState<List<PublicProfile>>,
    contactsState: UiState<List<SavedContact>>,
    startInGroupMode: Boolean = false,
    isAdmin: Boolean = false,
    onBack: () -> Unit,
    onSelectSelfChat: () -> Unit,
    onOpenSavedContacts: () -> Unit,
    onSelectPeer: (PublicProfile) -> Unit,
    onStartCall: (peerId: String, peerName: String, peerAvatarColor: Long, callType: String) -> Unit,
    onCreateGroup: (title: String, description: String, memberUids: List<String>) -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var isGroupMode by remember { mutableStateOf(startInGroupMode && isAdmin) }
    var groupName by remember { mutableStateOf("") }
    var groupDesc by remember { mutableStateOf("") }
    val selectedUids = remember { mutableStateListOf<String>() }

    val allOtherProfiles = (profilesState as? UiState.Success)?.data
        ?.filter { it.uid != currentUserId }
        .orEmpty()

    val peers = allOtherProfiles.filter {
        query.isBlank() ||
            it.displayName.contains(query, ignoreCase = true) ||
            phoneMatchesQuery(it.phoneNumber, it.phoneDigits, query)
    }

    val savedContacts = (contactsState as? UiState.Success)?.data
        ?.filter {
            query.isBlank() ||
                it.name.contains(query, ignoreCase = true) ||
                it.phoneNumber.contains(query, ignoreCase = true) ||
                phoneMatchesQuery(it.phoneNumber, "", query)
        }
        .orEmpty()

    Scaffold(
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = {
                        if (isGroupMode && !startInGroupMode) isGroupMode = false else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Text(
                        text = if (isGroupMode) strings.newGroup else strings.newChat,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
            }
        },
        bottomBar = {
            if (isGroupMode) {
                Surface(shadowElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
                    Button(
                        onClick = {
                            if (groupName.isNotBlank()) {
                                onCreateGroup(groupName.trim(), groupDesc.trim(), selectedUids.toList())
                            }
                        },
                        enabled = groupName.isNotBlank(),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(50.dp)
                            .testTag("confirm_create_group_button"),
                    ) {
                        Icon(Icons.Filled.Check, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.createGroup)
                    }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (isGroupMode) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { if (it.length <= 100) groupName = it },
                        label = { Text(strings.groupName) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("group_name_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = groupDesc,
                        onValueChange = { if (it.length <= 300) groupDesc = it },
                        label = { Text(strings.groupDescription) },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SectionHeader(strings.selectMembers)
            } else {
                KuzSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = strings.searchPlaceholder,
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (!isGroupMode) {
                    if (isAdmin) {
                        item(key = "new_group_action") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { isGroupMode = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(46.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.GroupAdd, null, tint = Color.White)
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Text(strings.newGroup, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }

                    item(key = "saved_contacts_action") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenSavedContacts)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("open_saved_contacts_option"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Filled.Contacts,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    "${strings.saveNumber} / ${strings.savedContacts}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    "Save phone numbers for quick dial & video calls",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    item(key = "self_chat_action") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onSelectSelfChat)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("self_chat_option"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Bookmark, null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(strings.messageYourself, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    strings.messageYourselfSub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (savedContacts.isNotEmpty()) {
                        item(key = "saved_hdr") {
                            SectionHeader(strings.savedContacts)
                        }
                        items(savedContacts, key = { "saved_${it.id}" }) { contact ->
                            val matchedPeer = remember(allOtherProfiles, contact.phoneNumber) {
                                findMatchingProfileByPhone(allOtherProfiles, contact.phoneNumber, currentUserId)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (matchedPeer != null) {
                                            onSelectPeer(matchedPeer)
                                        } else {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                                            context.startActivity(intent)
                                        }
                                    }
                                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("new_chat_saved_${contact.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                KuzAvatar(
                                    name = contact.name,
                                    colorLong = matchedPeer?.avatarColor ?: contact.avatarColor,
                                    photoUrl = matchedPeer?.photoUrl.orEmpty(),
                                    size = 44.dp,
                                    showOnlineDot = matchedPeer?.online == true,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(contact.name, style = MaterialTheme.typography.titleMedium)
                                        if (matchedPeer?.verified == true) {
                                            Spacer(Modifier.width(4.dp))
                                            VerifiedBadge(size = 15.dp)
                                        }
                                    }
                                    Text(
                                        text = if (matchedPeer != null) "${contact.phoneNumber} • On Kuz Chat" else contact.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (matchedPeer != null) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (matchedPeer != null) {
                                    IconButton(onClick = { onSelectPeer(matchedPeer) }) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, "Chat", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = {
                                            onStartCall(matchedPeer.uid, matchedPeer.displayName.ifBlank { contact.name }, matchedPeer.avatarColor, "voice")
                                        },
                                    ) {
                                        Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(
                                        onClick = {
                                            onStartCall(matchedPeer.uid, matchedPeer.displayName.ifBlank { contact.name }, matchedPeer.avatarColor, "video")
                                        },
                                    ) {
                                        Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                                            context.startActivity(intent)
                                        },
                                    ) {
                                        Icon(Icons.Filled.Phone, strings.dial, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    item(key = "people_hdr") {
                        SectionHeader(strings.peopleOnKuz)
                    }
                }

                if (peers.isEmpty()) {
                    item(key = "empty_peers") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(strings.noContactsFound, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                strings.inviteHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(peers, key = { it.uid }) { person ->
                        val checked = selectedUids.contains(person.uid)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isGroupMode) {
                                        if (checked) selectedUids.remove(person.uid) else selectedUids.add(person.uid)
                                    } else {
                                        onSelectPeer(person)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            KuzAvatar(
                                name = person.displayName,
                                colorLong = person.avatarColor,
                                photoUrl = person.photoUrl,
                                size = 46.dp,
                                showOnlineDot = person.online,
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(person.displayName, style = MaterialTheme.typography.titleMedium)
                                    if (person.verified) {
                                        Spacer(Modifier.width(5.dp))
                                        VerifiedBadge(size = 16.dp)
                                    }
                                }
                                if (person.phoneNumber.isNotBlank()) {
                                    Text(
                                        person.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                                Text(
                                    person.about,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (isGroupMode) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        if (it) selectedUids.add(person.uid) else selectedUids.remove(person.uid)
                                    },
                                )
                            } else {
                                IconButton(
                                    onClick = { onSelectPeer(person) },
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, "Chat", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        onStartCall(person.uid, person.displayName, person.avatarColor, "voice")
                                    },
                                ) {
                                    Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = {
                                        onStartCall(person.uid, person.displayName, person.avatarColor, "video")
                                    },
                                ) {
                                    Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
