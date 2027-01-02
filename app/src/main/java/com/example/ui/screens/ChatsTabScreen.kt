package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.Announcement
import com.example.data.model.ChatRowItem
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.model.findMatchingProfileByPhone
import com.example.data.model.phoneMatchesQuery
import com.example.data.util.UiState
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzEmptyState
import com.example.ui.components.KuzSearchBar
import com.example.ui.components.ReadReceiptIcon
import com.example.ui.components.SectionHeader
import com.example.ui.components.UnreadBadge
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsTabScreen(
    currentUserId: String,
    chatsState: UiState<List<ChatRowItem>>,
    allProfiles: List<PublicProfile> = emptyList(),
    savedContacts: List<SavedContact> = emptyList(),
    announcementsState: UiState<List<Announcement>> = UiState.Success(emptyList()),
    canPostAnnouncements: Boolean = false,
    isAdmin: Boolean = false,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onSelectPeer: (PublicProfile) -> Unit = {},
    onStartCall: (peerId: String, peerName: String, color: Long, callType: String) -> Unit = { _, _, _, _ -> },
    onNewChatClick: () -> Unit,
    onNewGroupClick: () -> Unit,
    onOpenSelfChat: () -> Unit,
    onOpenPostAnnouncement: () -> Unit = {},
    onDeleteAnnouncement: (String) -> Unit = {},
    onTogglePin: (ChatRowItem) -> Unit,
    onToggleArchive: (ChatRowItem) -> Unit,
    onToggleMute: (ChatRowItem) -> Unit,
    onDeleteChat: (ChatRowItem) -> Unit,
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf("all") } // all | unread | groups
    var showArchived by remember { mutableStateOf(false) }
    var dismissedAnnouncementId by remember { mutableStateOf<String?>(null) }
    var showAllAnnouncementsDialog by remember { mutableStateOf(false) }

    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val latestAnnouncement = announcements.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        KuzSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = strings.searchPlaceholder,
        )

        // WhatsApp-style filter pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val pills = listOf(
                "all" to strings.filterAll,
                "unread" to strings.filterUnread,
                "groups" to strings.filterGroups,
            )
            items(pills) { (key, label) ->
                val selected = activeFilter == key && !showArchived
                FilterChip(
                    selected = selected,
                    onClick = {
                        showArchived = false
                        activeFilter = key
                    },
                    label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    border = null,
                    modifier = Modifier.testTag("filter_chip_$key"),
                )
            }
        }

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                KuzEmptyState(
                    title = "Error",
                    subtitle = chatsState.message,
                    iconContent = {
                        Icon(
                            imageVector = Icons.Outlined.Archive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp),
                        )
                    },
                )
            }
            is UiState.Success -> {
                val allRows = chatsState.data
                val archivedRows = allRows.filter { it.pref?.archived == true }
                val baseRows = if (showArchived) archivedRows else allRows.filter { it.pref?.archived != true }

                val filtered = baseRows.filter { row ->
                    val matchSearch = searchQuery.isBlank() ||
                        row.displayTitle.contains(searchQuery, ignoreCase = true) ||
                        row.chat.lastMessageText.contains(searchQuery, ignoreCase = true) ||
                        phoneMatchesQuery(row.peerPhoneNumber, "", searchQuery)
                    val matchFilter = when (activeFilter) {
                        "unread" -> row.unreadIndicator
                        "groups" -> row.chat.chatType == "group"
                        else -> true
                    }
                    matchSearch && (showArchived || matchFilter)
                }

                val matchedProfiles = if (searchQuery.isBlank() || showArchived) {
                    emptyList()
                } else {
                    allProfiles.filter { profile ->
                        profile.uid != currentUserId && (
                            profile.displayName.contains(searchQuery, ignoreCase = true) ||
                                phoneMatchesQuery(profile.phoneNumber, profile.phoneDigits, searchQuery)
                            )
                    }.sortedBy { it.displayName.lowercase() }
                }

                val matchedProfileUids = matchedProfiles.map { it.uid }.toSet()
                val matchedSaved = if (searchQuery.isBlank() || showArchived) {
                    emptyList()
                } else {
                    savedContacts.mapNotNull { contact ->
                        val matchesText = contact.name.contains(searchQuery, ignoreCase = true) ||
                            phoneMatchesQuery(contact.phoneNumber, "", searchQuery)
                        if (!matchesText) {
                            null
                        } else {
                            val peer = findMatchingProfileByPhone(allProfiles, contact.phoneNumber, currentUserId)
                            if (peer != null && peer.uid in matchedProfileUids) null
                            else contact to peer
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                ) {
                    if (latestAnnouncement != null &&
                        latestAnnouncement.id != dismissedAnnouncementId &&
                        searchQuery.isBlank() &&
                        !showArchived
                    ) {
                        item(key = "announcement_banner_${latestAnnouncement.id}") {
                            val isImportant = latestAnnouncement.priority == "important"
                            val bannerContainer = if (isImportant) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                            val bannerContent = if (isImportant) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                            Card(
                                onClick = { showAllAnnouncementsDialog = true },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = bannerContainer),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("chats_announcement_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Campaign,
                                        contentDescription = strings.allAnnouncements,
                                        tint = bannerContent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = latestAnnouncement.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = bannerContent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = latestAnnouncement.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = bannerContent.copy(alpha = 0.88f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(
                                        onClick = { dismissedAnnouncementId = latestAnnouncement.id },
                                        modifier = Modifier.testTag("dismiss_announcement_banner"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = strings.dismiss,
                                            tint = bannerContent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (archivedRows.isNotEmpty() && searchQuery.isBlank()) {
                        item(key = "archived_banner") {
                            Surface(
                                onClick = { showArchived = !showArchived },
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth().testTag("archived_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (showArchived) Icons.Filled.Unarchive else Icons.Outlined.Archive,
                                        contentDescription = strings.archived,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(18.dp))
                                    Text(
                                        text = if (showArchived) "← ${strings.archived}" else strings.archived,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = archivedRows.size.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp),
                                color = KuzTheme.colors.divider,
                            )
                        }
                    }

                    if (filtered.isEmpty() && allRows.isEmpty() && searchQuery.isBlank()) {
                        item(key = "empty_state") {
                            val previewPainter = if (LocalInspectionMode.current) {
                                painterResource(R.drawable.img_empty_chats)
                            } else null
                            KuzEmptyState(
                                title = strings.emptyChatsTitle,
                                subtitle = strings.emptyChatsSubtitle,
                                iconContent = {
                                    AsyncImage(
                                        model = R.drawable.img_empty_chats,
                                        contentDescription = strings.emptyChatsTitle,
                                        placeholder = previewPainter,
                                        error = previewPainter,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(160.dp)
                                            .clip(RoundedCornerShape(28.dp)),
                                    )
                                },
                                actionContent = {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Button(
                                            onClick = onOpenSelfChat,
                                            shape = RoundedCornerShape(24.dp),
                                            modifier = Modifier.testTag("empty_message_yourself_button"),
                                        ) {
                                            Icon(Icons.Outlined.BookmarkBorder, null, Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(strings.messageYourself)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedButton(
                                                onClick = onNewChatClick,
                                                shape = RoundedCornerShape(24.dp),
                                            ) {
                                                Text(strings.newChat)
                                            }
                                            if (isAdmin) {
                                                OutlinedButton(
                                                    onClick = onNewGroupClick,
                                                    shape = RoundedCornerShape(24.dp),
                                                ) {
                                                    Icon(Icons.Outlined.GroupAdd, null, Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(strings.newGroup)
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    } else if (filtered.isEmpty() && matchedProfiles.isEmpty() && matchedSaved.isEmpty()) {
                        item(key = "empty_filter") {
                            KuzEmptyState(
                                title = "No chats or people found",
                                subtitle = "Try a different name or phone number",
                                iconContent = {},
                            )
                        }
                    } else {
                        if (filtered.isNotEmpty()) {
                            items(filtered, key = { it.chat.id }) { row ->
                                ChatListRow(
                                    row = row,
                                    currentUserId = currentUserId,
                                    onClick = { onOpenChat(row.chat.id) },
                                    onTogglePin = { onTogglePin(row) },
                                    onToggleArchive = { onToggleArchive(row) },
                                    onToggleMute = { onToggleMute(row) },
                                    onDelete = { onDeleteChat(row) },
                                )
                            }
                        }

                        if (matchedProfiles.isNotEmpty()) {
                            item(key = "search_people_header") {
                                SectionHeader("People on Kuz Chat")
                            }
                            items(matchedProfiles, key = { "peer_${it.uid}" }) { peer ->
                                SearchPeerRow(
                                    profile = peer,
                                    onChat = { onSelectPeer(peer) },
                                    onVoiceCall = {
                                        onStartCall(peer.uid, peer.displayName, peer.avatarColor, "voice")
                                    },
                                    onVideoCall = {
                                        onStartCall(peer.uid, peer.displayName, peer.avatarColor, "video")
                                    },
                                )
                            }
                        }

                        if (matchedSaved.isNotEmpty()) {
                            item(key = "search_saved_header") {
                                SectionHeader("Saved Contacts")
                            }
                            items(matchedSaved, key = { "saved_${it.first.id}" }) { (contact, matchedPeer) ->
                                SearchSavedContactRow(
                                    contact = contact,
                                    matchedPeer = matchedPeer,
                                    onChat = {
                                        if (matchedPeer != null) {
                                            onSelectPeer(matchedPeer)
                                        } else {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                                            runCatching { context.startActivity(intent) }
                                        }
                                    },
                                    onVoiceCall = {
                                        if (matchedPeer != null) {
                                            onStartCall(matchedPeer.uid, contact.name, matchedPeer.avatarColor, "voice")
                                        } else {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phoneNumber}"))
                                            runCatching { context.startActivity(intent) }
                                        }
                                    },
                                    onVideoCall = {
                                        if (matchedPeer != null) {
                                            onStartCall(matchedPeer.uid, contact.name, matchedPeer.avatarColor, "video")
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAllAnnouncementsDialog && announcements.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showAllAnnouncementsDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(strings.allAnnouncements)
                }
            },
            text = {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(announcements, key = { "dlg_${it.id}" }) { ann ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (ann.priority == "important") {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = ann.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = friendlyTimestamp(ann.createdAt, strings.today, strings.yesterday),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ann.authorName.ifBlank { "Kuz Member" },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        if (ann.authorVerified) {
                                            Spacer(Modifier.width(4.dp))
                                            VerifiedBadge(size = 13.dp)
                                        }
                                        if (isAdmin || ann.authorId == currentUserId) {
                                            Spacer(Modifier.weight(1f))
                                            IconButton(
                                                onClick = { onDeleteAnnouncement(ann.id) },
                                                modifier = Modifier.testTag("delete_ann_dlg_${ann.id}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "Delete announcement",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = ann.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showAllAnnouncementsDialog = false
                            onOpenPostAnnouncement()
                        },
                        modifier = Modifier.testTag("dlg_post_announcement_btn"),
                    ) {
                        Text(if (canPostAnnouncements) "Post Free" else "Post (Verified)")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAllAnnouncementsDialog = false }) {
                        Text(strings.dismiss)
                    }
                },
            )
        }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatListRow(
    row: ChatRowItem,
    currentUserId: String,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalStrings.current
    var menuExpanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("chat_row_${row.chat.id}"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KuzAvatar(
                name = row.displayTitle,
                colorLong = row.displayAvatarColor,
                photoUrl = row.displayPhotoUrl,
                size = 52.dp,
                isGroup = row.chat.chatType == "group",
                showOnlineDot = row.peerOnline && row.chat.chatType == "direct",
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (row.peerVerified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge(size = 16.dp)
                    }
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = friendlyTimestamp(
                            row.chat.lastMessageAt ?: row.chat.createdAt,
                            strings.today,
                            strings.yesterday,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.unreadIndicator) KuzTheme.colors.unreadBadge
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (row.chat.lastMessageSenderId == currentUserId && row.chat.lastMessageText.isNotBlank()) {
                        ReadReceiptIcon(isRead = true, size = 16.dp)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = row.chat.lastMessageText.ifBlank {
                            if (row.chat.chatType == "self") strings.messageYourselfSub
                            else strings.tapForInfo
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (row.unreadIndicator) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (row.unreadIndicator) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (row.pref?.muted == true) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = strings.muted,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (row.pref?.pinned == true) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = strings.pinned,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    if (row.unreadIndicator) {
                        Spacer(Modifier.width(6.dp))
                        UnreadBadge()
                    }
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(if (row.pref?.pinned == true) strings.unpinChat else strings.pinChat) },
                leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                onClick = { menuExpanded = false; onTogglePin() },
            )
            DropdownMenuItem(
                text = { Text(if (row.pref?.muted == true) strings.unmuteChat else strings.muteChat) },
                leadingIcon = {
                    Icon(
                        if (row.pref?.muted == true) Icons.Outlined.NotificationsActive
                        else Icons.Outlined.NotificationsOff,
                        null,
                    )
                },
                onClick = { menuExpanded = false; onToggleMute() },
            )
            DropdownMenuItem(
                text = { Text(if (row.pref?.archived == true) strings.unarchiveChat else strings.archiveChat) },
                leadingIcon = { Icon(Icons.Filled.Archive, null) },
                onClick = { menuExpanded = false; onToggleArchive() },
            )
            if (row.chat.adminUids.contains(currentUserId)) {
                DropdownMenuItem(
                    text = { Text(strings.deleteChat, color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                    onClick = { menuExpanded = false; onDelete() },
                )
            }
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 82.dp),
        color = KuzTheme.colors.divider.copy(alpha = 0.7f),
    )
}

@Composable
private fun SearchPeerRow(
    profile: PublicProfile,
    onChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
) {
    Surface(
        onClick = onChat,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_peer_row_${profile.uid}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KuzAvatar(
                name = profile.displayName,
                colorLong = profile.avatarColor,
                photoUrl = profile.photoUrl,
                size = 48.dp,
                showOnlineDot = profile.online,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (profile.verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge(size = 15.dp)
                    }
                }
                Text(
                    text = profile.phoneNumber.ifBlank { profile.about.ifBlank { "Tap to start conversation" } },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onChat,
                modifier = Modifier.testTag("search_peer_chat_${profile.uid}"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = "Start conversation",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = onVoiceCall,
                modifier = Modifier.testTag("search_peer_voice_${profile.uid}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Voice call",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = onVideoCall,
                modifier = Modifier.testTag("search_peer_video_${profile.uid}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = "Video call",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 76.dp),
        color = KuzTheme.colors.divider.copy(alpha = 0.7f),
    )
}

@Composable
private fun SearchSavedContactRow(
    contact: SavedContact,
    matchedPeer: PublicProfile?,
    onChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
) {
    Surface(
        onClick = onChat,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("search_saved_row_${contact.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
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
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (matchedPeer?.verified == true) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge(size = 15.dp)
                    }
                }
                Text(
                    text = if (matchedPeer != null) "${contact.phoneNumber} • On Kuz Chat"
                    else "${contact.phoneNumber} • Not on Kuz Chat yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (matchedPeer != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (matchedPeer != null) {
                IconButton(
                    onClick = onChat,
                    modifier = Modifier.testTag("search_saved_chat_${contact.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = "Start conversation",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onVoiceCall,
                    modifier = Modifier.testTag("search_saved_voice_${contact.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Voice call",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(
                    onClick = onVideoCall,
                    modifier = Modifier.testTag("search_saved_video_${contact.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = "Video call",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                IconButton(
                    onClick = onVoiceCall,
                    modifier = Modifier.testTag("search_saved_dial_${contact.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Dial phone number",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
    HorizontalDivider(
        modifier = Modifier.padding(start = 76.dp),
        color = KuzTheme.colors.divider.copy(alpha = 0.7f),
    )
}
