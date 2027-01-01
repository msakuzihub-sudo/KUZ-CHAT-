package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.Announcement
import com.example.data.model.BannedNumber
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.model.VerificationRequest
import com.example.data.util.UiState
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.SectionHeader
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings

@Composable
fun AdminDashboardScreen(
    profilesState: UiState<List<PublicProfile>>,
    channelsState: UiState<List<Channel>>,
    statusesState: UiState<List<StatusUpdate>>,
    announcementsState: UiState<List<Announcement>>,
    verificationRequestsState: UiState<List<VerificationRequest>> = UiState.Success(emptyList()),
    groupsState: UiState<List<Chat>> = UiState.Success(emptyList()),
    bannedNumbersState: UiState<List<BannedNumber>> = UiState.Success(emptyList()),
    onBack: () -> Unit,
    onPostAnnouncement: (title: String, body: String, priority: String, onSuccess: () -> Unit) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onApproveVerification: (VerificationRequest) -> Unit = {},
    onRejectVerification: (String) -> Unit = {},
    onToggleUserVerified: (userId: String, currentlyVerified: Boolean) -> Unit = { _, _ -> },
    onToggleGroupSuspended: (chatId: String, suspended: Boolean, reason: String) -> Unit = { _, _, _ -> },
    onDeleteGroup: (chatId: String) -> Unit = {},
    onBanPhoneNumber: (phoneInput: String, reason: String, originalUserId: String?) -> Unit = { _, _, _ -> },
    onUnbanPhoneNumber: (digits: String) -> Unit = {},
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current

    val profiles = (profilesState as? UiState.Success)?.data.orEmpty()
    val channels = (channelsState as? UiState.Success)?.data.orEmpty()
    val statuses = (statusesState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()
    val verificationRequests = (verificationRequestsState as? UiState.Success)?.data.orEmpty()
    val groups = (groupsState as? UiState.Success)?.data.orEmpty()
    val bannedNumbers = (bannedNumbersState as? UiState.Success)?.data.orEmpty()
    val pendingCount = remember(verificationRequests) { verificationRequests.count { it.status == "pending" } }

    val onlineCount = remember(profiles) { profiles.count { it.online } }
    val sortedProfiles = remember(profiles) {
        profiles.sortedWith(
            compareByDescending<PublicProfile> { it.online }
                .thenByDescending { it.verified }
                .thenBy { it.displayName.lowercase() }
        )
    }

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("info") }
    var pendingDelete by remember { mutableStateOf<Announcement?>(null) }
    var pendingSuspendGroup by remember { mutableStateOf<Chat?>(null) }
    var suspendReason by remember { mutableStateOf("") }
    var pendingDeleteGroup by remember { mutableStateOf<Chat?>(null) }
    var pendingBanUser by remember { mutableStateOf<PublicProfile?>(null) }
    var banUserReason by remember { mutableStateOf("") }
    var manualBanPhone by remember { mutableStateOf("") }
    var manualBanReason by remember { mutableStateOf("") }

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
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("admin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.adminPanel,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .windowInsetsPadding(WindowInsets.navigationBars),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Stats grid (2x2)
            item(key = "stats_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AdminStatCard(
                            label = strings.totalUsers,
                            value = if (profilesState is UiState.Loading) "—" else profiles.size.toString(),
                            icon = Icons.Filled.People,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f).testTag("stat_total_users"),
                        )
                        AdminStatCard(
                            label = strings.onlineNow,
                            value = if (profilesState is UiState.Loading) "—" else onlineCount.toString(),
                            icon = Icons.Filled.Wifi,
                            accent = Color(0xFF16A34A),
                            modifier = Modifier.weight(1f).testTag("stat_online_users"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AdminStatCard(
                            label = strings.channelsTitle,
                            value = if (channelsState is UiState.Loading) "—" else channels.size.toString(),
                            icon = Icons.Filled.RssFeed,
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f).testTag("stat_total_channels"),
                        )
                        AdminStatCard(
                            label = strings.activeStatuses,
                            value = if (statusesState is UiState.Loading) "—" else statuses.size.toString(),
                            icon = Icons.Filled.RadioButtonChecked,
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f).testTag("stat_total_statuses"),
                        )
                    }
                }
            }

            // Verification Requests (MSAKUZI HUB)
            item(key = "verification_requests_header") {
                SectionHeader("${strings.verificationRequests} ($pendingCount pending)")
            }

            if (verificationRequests.isEmpty()) {
                item(key = "vr_empty") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VerifiedBadge(size = 18.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.noVerificationRequests,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(verificationRequests, key = { "vr_${it.id}" }) { req ->
                    VerificationRequestCard(
                        request = req,
                        onApprove = { onApproveVerification(req) },
                        onReject = { onRejectVerification(req.id) },
                    )
                }
            }

            // Broadcast announcement composer
            item(key = "composer") {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.broadcastAnnouncement,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Visible at the top of Chats for every user",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = title,
                            onValueChange = { if (it.length <= 100) title = it },
                            label = { Text(strings.announcementTitle) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_title_input"),
                        )

                        OutlinedTextField(
                            value = body,
                            onValueChange = { if (it.length <= 1000) body = it },
                            label = { Text(strings.announcementBody) },
                            minLines = 3,
                            maxLines = 5,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_body_input"),
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "info" to strings.priorityInfo,
                                "update" to strings.priorityUpdate,
                                "important" to strings.priorityImportant,
                            ).forEach { (key, label) ->
                                val selected = priority == key
                                FilterChip(
                                    selected = selected,
                                    onClick = { priority = key },
                                    label = { Text(label) },
                                    colors = if (key == "important") {
                                        FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    } else {
                                        FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    },
                                    modifier = Modifier.testTag("priority_chip_$key"),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                if (title.isNotBlank() && body.isNotBlank()) {
                                    onPostAnnouncement(title.trim(), body.trim(), priority) {
                                        title = ""
                                        body = ""
                                        priority = "info"
                                    }
                                }
                            },
                            enabled = title.isNotBlank() && body.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("admin_post_announcement_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.postToAllUsers, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            // Published announcements
            item(key = "announcements_header") {
                SectionHeader("${strings.publishedAnnouncements} (${announcements.size})")
            }

            when (announcementsState) {
                is UiState.Loading -> {
                    item(key = "ann_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "ann_error") {
                        Text(
                            text = announcementsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
                is UiState.Success -> {
                    if (announcements.isEmpty()) {
                        item(key = "ann_empty") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = strings.noAnnouncementsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(announcements, key = { "ann_${it.id}" }) { ann ->
                            AnnouncementAdminCard(
                                announcement = ann,
                                onDelete = { pendingDelete = ann },
                            )
                        }
                    }
                }
            }

            // Groups Moderation
            item(key = "groups_mod_header") {
                SectionHeader("Groups Moderation (${groups.size})")
            }

            if (groups.isEmpty() && groupsState is UiState.Success) {
                item(key = "groups_mod_empty") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "No groups created yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(groups, key = { "grp_${it.id}" }) { group ->
                    GroupModerationCard(
                        group = group,
                        onSuspendClick = {
                            suspendReason = ""
                            pendingSuspendGroup = group
                        },
                        onUnlockClick = {
                            onToggleGroupSuspended(group.id, false, "")
                        },
                        onDeleteClick = {
                            pendingDeleteGroup = group
                        },
                    )
                }
            }

            // Banned Scam Numbers
            item(key = "banned_numbers_header") {
                SectionHeader("Banned Scam Numbers (${bannedNumbers.size})")
            }

            item(key = "manual_ban_card") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.PhoneDisabled,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Ban a scam phone number",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        OutlinedTextField(
                            value = manualBanPhone,
                            onValueChange = { manualBanPhone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(20) },
                            label = { Text("Phone number with country code (+255...)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_ban_phone_input"),
                        )
                        OutlinedTextField(
                            value = manualBanReason,
                            onValueChange = { if (it.length <= 200) manualBanReason = it },
                            label = { Text("Reason (e.g. Scam / Fraud)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_ban_reason_input"),
                        )
                        Button(
                            onClick = {
                                if (manualBanPhone.filter { it.isDigit() }.length >= 7) {
                                    onBanPhoneNumber(manualBanPhone.trim(), manualBanReason.trim(), null)
                                    manualBanPhone = ""
                                    manualBanReason = ""
                                }
                            },
                            enabled = manualBanPhone.filter { it.isDigit() }.length >= 7,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("admin_ban_number_button"),
                        ) {
                            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ban & Block Number", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (bannedNumbers.isNotEmpty()) {
                items(bannedNumbers, key = { "ban_${it.digits.ifBlank { it.id }}" }) { item ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.phoneNumber.ifBlank { "+${item.digits}" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = item.reason.ifBlank { "Banned by Admin" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            TextButton(
                                onClick = { onUnbanPhoneNumber(item.digits.ifBlank { item.id }) },
                                modifier = Modifier.testTag("unban_number_${item.digits.ifBlank { item.id }}"),
                            ) {
                                Text("Unban", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }

            // Registered Users list
            item(key = "users_header") {
                SectionHeader("${strings.registeredUsers} (${profiles.size})")
            }

            if (sortedProfiles.isEmpty() && profilesState is UiState.Success) {
                item(key = "users_empty") {
                    Text(
                        text = strings.noContactsFound,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                    )
                }
            } else {
                items(sortedProfiles, key = { "user_${it.uid}" }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        KuzAvatar(
                            name = user.displayName,
                            colorLong = user.avatarColor,
                            photoUrl = user.photoUrl,
                            size = 46.dp,
                            showOnlineDot = user.online,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = user.displayName.ifBlank { "Kuz User" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (user.verified) {
                                    Spacer(Modifier.width(4.dp))
                                    VerifiedBadge(size = 15.dp)
                                }
                            }
                            if (user.phoneNumber.isNotBlank()) {
                                Text(
                                    text = user.phoneNumber,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (user.phoneBanned) {
                                Text(
                                    text = "Phone banned by Admin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                text = user.about.ifBlank { "Hey there! I am using Kuz Chat." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (user.phoneNumber.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    banUserReason = ""
                                    pendingBanUser = user
                                },
                                modifier = Modifier.testTag("ban_user_phone_${user.uid}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneDisabled,
                                    contentDescription = "Ban & remove phone number",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleUserVerified(user.uid, user.verified) },
                            modifier = Modifier.testTag("toggle_verify_user_${user.uid}"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = if (user.verified) "Remove verification" else "Verify user",
                                tint = if (user.verified) Color(0xFF1D9BF0)
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (user.online) Color(0xFF16A34A).copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = if (user.online) strings.online else "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.online) Color(0xFF15803D)
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 62.dp),
                        color = KuzTheme.colors.divider.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete announcement?") },
            text = { Text("Remove \"${target.title}\" for all users?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteAnnouncement(target.id)
                    pendingDelete = null
                }) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(strings.cancel) }
            },
        )
    }

    pendingSuspendGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { pendingSuspendGroup = null },
            title = { Text("Suspend \"${group.title}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Members won't be able to send messages until unlocked by Admin.")
                    OutlinedTextField(
                        value = suspendReason,
                        onValueChange = { if (it.length <= 200) suspendReason = it },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("Violating community rules") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("suspend_group_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleGroupSuspended(group.id, true, suspendReason)
                        pendingSuspendGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Suspend Group") }
            },
            dismissButton = {
                TextButton(onClick = { pendingSuspendGroup = null }) { Text(strings.cancel) }
            },
        )
    }

    pendingDeleteGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("Delete group?") },
            text = { Text("Permanently delete \"${group.title}\" for all ${group.memberUids.size} members?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGroup(group.id)
                        pendingDeleteGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(strings.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGroup = null }) { Text(strings.cancel) }
            },
        )
    }

    pendingBanUser?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingBanUser = null },
            title = { Text("Ban scam phone number?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remove & permanently ban ${target.phoneNumber} from ${target.displayName}?")
                    OutlinedTextField(
                        value = banUserReason,
                        onValueChange = { if (it.length <= 200) banUserReason = it },
                        label = { Text("Reason") },
                        placeholder = { Text("Scam / fraud report") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("ban_user_reason_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onBanPhoneNumber(target.phoneNumber, banUserReason, target.uid)
                        pendingBanUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Ban Number") }
            },
            dismissButton = {
                TextButton(onClick = { pendingBanUser = null }) { Text(strings.cancel) }
            },
        )
    }
}

@Composable
private fun AdminStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AnnouncementAdminCard(
    announcement: Announcement,
    onDelete: () -> Unit,
) {
    val strings = LocalStrings.current
    val (badgeBg, badgeFg, badgeLabel) = when (announcement.priority) {
        "important" -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            strings.priorityImportant,
        )
        "update" -> Triple(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            strings.priorityUpdate,
        )
        else -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            strings.priorityInfo,
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.fillMaxWidth().testTag("admin_announcement_card_${announcement.id}"),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = friendlyTimestamp(announcement.createdAt, strings.today, strings.yesterday),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = announcement.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = announcement.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_announcement_${announcement.id}"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun VerificationRequestCard(
    request: VerificationRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val strings = LocalStrings.current
    val (statusBg, statusFg, statusLabel) = when (request.status) {
        "approved" -> Triple(Color(0xFF16A34A).copy(alpha = 0.15f), Color(0xFF15803D), "Approved")
        "rejected" -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "Rejected")
        else -> Triple(Color(0xFF1D9BF0).copy(alpha = 0.14f), Color(0xFF0369A1), "Pending")
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().testTag("verification_request_card_${request.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = request.userName.ifBlank { "Kuz User" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Text(
                text = "${request.plan.replaceFirstChar { it.uppercase() }} • TSh ${request.amountTsh} (${request.amountUsdLabel}) → ${request.recipientName}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Ref: ${request.paymentRef}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (request.userEmail.isNotBlank()) {
                Text(
                    text = request.userEmail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (request.status == "pending") {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("reject_vr_${request.id}"),
                    ) {
                        Text(strings.rejectRequest, color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = onApprove,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D9BF0)),
                        modifier = Modifier.weight(1.4f).testTag("approve_vr_${request.id}"),
                    ) {
                        Icon(Icons.Filled.Verified, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.confirmAndVerify, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupModerationCard(
    group: Chat,
    onSuspendClick: () -> Unit,
    onUnlockClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (group.suspended) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.fillMaxWidth().testTag("admin_group_card_${group.id}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KuzAvatar(
                    name = group.title.ifBlank { "Group" },
                    colorLong = group.avatarColor,
                    size = 42.dp,
                    isGroup = true,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.title.ifBlank { "Group" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (group.suspended) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.error,
                            ) {
                                Text(
                                    text = "SUSPENDED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${group.memberUids.size} members",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (group.suspended && group.suspendedReason.isNotBlank()) {
                        Text(
                            text = "Reason: ${group.suspendedReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_group_${group.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete group",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                if (group.suspended) {
                    OutlinedButton(
                        onClick = onUnlockClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("unlock_group_${group.id}"),
                    ) {
                        Icon(Icons.Filled.LockOpen, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unlock Group")
                    }
                } else {
                    Button(
                        onClick = onSuspendClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("suspend_group_${group.id}"),
                    ) {
                        Icon(Icons.Filled.Lock, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Suspend Group")
                    }
                }
            }
        }
    }
}
