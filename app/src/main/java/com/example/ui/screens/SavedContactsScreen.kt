package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.model.findMatchingProfileByPhone
import com.example.data.util.UiState
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzEmptyState
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings

@Composable
fun SavedContactsScreen(
    currentUserId: String = "",
    allProfiles: List<PublicProfile> = emptyList(),
    contactsState: UiState<List<SavedContact>>,
    onBack: () -> Unit,
    onSaveContact: (name: String, phone: String, notes: String) -> Unit,
    onUpdateContact: (contactId: String, name: String, phone: String, notes: String) -> Unit,
    onDeleteContact: (String) -> Unit,
    onChatWithPeer: (PublicProfile) -> Unit = {},
    onStartCall: (peerId: String, peerName: String, peerAvatarColor: Long, callType: String) -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val context = LocalContext.current
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()

    var showDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<SavedContact?>(null) }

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
                    Text(strings.savedContacts, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingContact = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_saved_contact_fab"),
            ) {
                Icon(Icons.Filled.PersonAdd, strings.saveNumber)
            }
        },
    ) { padding ->
        if (contacts.isEmpty()) {
            KuzEmptyState(
                title = strings.noSavedContacts,
                subtitle = strings.noSavedContactsSub,
                iconContent = {
                    Icon(Icons.Filled.Contacts, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
                },
                actionContent = {
                    Button(
                        onClick = { editingContact = null; showDialog = true },
                        shape = RoundedCornerShape(24.dp),
                    ) {
                        Icon(Icons.Filled.PersonAdd, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.saveNumber)
                    }
                },
                modifier = Modifier.padding(padding),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(contacts, key = { it.id }) { contact ->
                    val matchedPeer = remember(allProfiles, contact.phoneNumber, currentUserId) {
                        findMatchingProfileByPhone(allProfiles, contact.phoneNumber, currentUserId)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (matchedPeer != null) {
                                    onChatWithPeer(matchedPeer)
                                } else {
                                    editingContact = contact
                                    showDialog = true
                                }
                            }
                            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
                            .testTag("saved_contact_row_${contact.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KuzAvatar(
                            name = contact.name,
                            colorLong = matchedPeer?.avatarColor ?: contact.avatarColor,
                            photoUrl = matchedPeer?.photoUrl.orEmpty(),
                            size = 48.dp,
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
                                contact.phoneNumber,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = when {
                                    matchedPeer != null -> "On Kuz Chat • Tap to start conversation"
                                    contact.notes.isNotBlank() -> contact.notes
                                    else -> "Not on Kuz Chat yet • Tap to edit"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (matchedPeer != null) FontWeight.Medium else FontWeight.Normal,
                                color = if (matchedPeer != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (matchedPeer != null) {
                            IconButton(
                                onClick = { onChatWithPeer(matchedPeer) },
                                modifier = Modifier.testTag("chat_saved_contact_${contact.id}"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, "Chat", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                onStartCall(matchedPeer.uid, matchedPeer.displayName.ifBlank { contact.name }, matchedPeer.avatarColor, "voice")
                            }) {
                                Icon(Icons.Filled.Call, strings.voiceCall, tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = {
                                onStartCall(matchedPeer.uid, matchedPeer.displayName.ifBlank { contact.name }, matchedPeer.avatarColor, "video")
                            }) {
                                Icon(Icons.Filled.Videocam, strings.videoCall, tint = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            IconButton(onClick = {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                                context.startActivity(intent)
                            }) {
                                Icon(Icons.Filled.Phone, strings.dial, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(onClick = {
                            editingContact = contact
                            showDialog = true
                        }) {
                            Icon(Icons.Filled.Edit, strings.edit, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(start = 76.dp), color = KuzTheme.colors.divider)
                }
            }
        }
    }

    if (showDialog) {
        var name by remember(editingContact) { mutableStateOf(editingContact?.name.orEmpty()) }
        var phone by remember(editingContact) { mutableStateOf(editingContact?.phoneNumber.orEmpty()) }
        var notes by remember(editingContact) { mutableStateOf(editingContact?.notes.orEmpty()) }
        val isEditing = editingContact != null

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (isEditing) strings.editContact else strings.saveNumber) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(strings.contactName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("contact_name_input"),
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 32) phone = it },
                        label = { Text(strings.phoneNumber) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("contact_phone_input"),
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 200) notes = it },
                        label = { Text(strings.contactNotes) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && phone.trim().length >= 3) {
                            val current = editingContact
                            if (current != null) onUpdateContact(current.id, name, phone, notes)
                            else onSaveContact(name, phone, notes)
                            showDialog = false
                        }
                    },
                    enabled = name.isNotBlank() && phone.trim().length >= 3,
                    modifier = Modifier.testTag("save_contact_confirm_button"),
                ) { Text(strings.save) }
            },
            dismissButton = {
                Row {
                    if (isEditing && editingContact != null) {
                        TextButton(onClick = {
                            onDeleteContact(editingContact!!.id)
                            showDialog = false
                        }) {
                            Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.delete, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = { showDialog = false }) { Text(strings.cancel) }
                }
            },
        )
    }
}
