package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.Toast
import coil.compose.AsyncImage
import com.example.data.media.CloudMediaManager
import com.example.data.model.Channel
import com.example.data.model.PublicProfile
import com.example.data.model.StatusUpdate
import com.example.data.util.UiState
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzCloudImage
import com.example.ui.components.KuzCloudVideoPlayer
import com.example.ui.components.SectionHeader
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.StatusPaletteHex
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdatesTabScreen(
    currentUserId: String,
    myProfile: PublicProfile?,
    isAdmin: Boolean = false,
    statusesState: UiState<List<StatusUpdate>>,
    channelsState: UiState<List<Channel>>,
    onPostStatus: (text: String, bgColorHex: String, statusType: String, attachmentUri: String?) -> Unit,
    onMarkViewed: (StatusUpdate) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onCreateChannel: (name: String, description: String) -> Unit,
    onToggleFollowChannel: (Channel) -> Unit,
) {
    val strings = LocalStrings.current
    var showComposer by remember { mutableStateOf(false) }
    var composerStatusType by remember { mutableStateOf("text") }
    var composerMediaUri by remember { mutableStateOf<String?>(null) }
    var viewingStatus by remember { mutableStateOf<StatusUpdate?>(null) }
    var showCreateChannelDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            composerStatusType = "photo"
            composerMediaUri = uri.toString()
            showComposer = true
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            composerStatusType = "video"
            composerMediaUri = uri.toString()
            showComposer = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "header") {
                Text(
                    text = strings.statusTitle,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }

            when (statusesState) {
                is UiState.Loading -> {
                    item(key = "statuses_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "statuses_error") {
                        Text(
                            text = statusesState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                is UiState.Success -> {
                    val all = statusesState.data
                    val myStatuses = all.filter { it.authorId == currentUserId }
                    val others = all.filter { it.authorId != currentUserId }
                    val recent = others.filter { !it.viewerUids.contains(currentUserId) }
                    val viewed = others.filter { it.viewerUids.contains(currentUserId) }

                    // My Status Card
                    item(key = "my_status") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (myStatuses.isNotEmpty()) viewingStatus = myStatuses.first()
                                    else {
                                        composerStatusType = "text"
                                        composerMediaUri = null
                                        showComposer = true
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("my_status_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(56.dp)) {
                                KuzAvatar(
                                    name = myProfile?.displayName ?: "Kuz",
                                    colorLong = myProfile?.avatarColor ?: 0xFF008069L,
                                    photoUrl = myProfile?.photoUrl.orEmpty(),
                                    size = 56.dp,
                                    hasStatusRing = myStatuses.isNotEmpty(),
                                )
                                if (myStatuses.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = strings.tapToAddStatus,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.myStatus,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = if (myStatuses.isEmpty()) strings.tapToAddStatus
                                    else "${myStatuses.size} • ${friendlyTimestamp(myStatuses.first().createdAt, strings.today, strings.yesterday)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Quick Status Action Chips: Text, Photo, Video
                    item(key = "status_actions") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                AssistChip(
                                    onClick = {
                                        composerStatusType = "text"
                                        composerMediaUri = null
                                        showComposer = true
                                    },
                                    label = { Text(strings.newTextStatus) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Edit, null, modifier = Modifier.size(18.dp))
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        leadingIconContentColor = MaterialTheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.testTag("add_text_status_button"),
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    label = { Text(strings.newPhotoStatus) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Image, null, modifier = Modifier.size(18.dp))
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        leadingIconContentColor = Color(0xFF7C3AED),
                                    ),
                                    modifier = Modifier.testTag("add_photo_status_button"),
                                )
                            }
                            item {
                                AssistChip(
                                    onClick = {
                                        videoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    label = { Text(strings.newVideoStatus) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Videocam, null, modifier = Modifier.size(18.dp))
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        leadingIconContentColor = Color(0xFFEA580C),
                                    ),
                                    modifier = Modifier.testTag("add_video_status_button"),
                                )
                            }
                        }
                    }

                    if (myStatuses.isNotEmpty()) {
                        items(myStatuses, key = { "mine_${it.id}" }) { status ->
                            StatusRowItem(
                                status = status,
                                isMine = true,
                                viewedByMe = false,
                                onClick = { viewingStatus = status },
                                onDelete = { onDeleteStatus(status.id) },
                            )
                        }
                    }

                    if (recent.isNotEmpty()) {
                        item(key = "recent_hdr") {
                            SectionHeader(strings.recentUpdates)
                        }
                        items(recent, key = { it.id }) { status ->
                            StatusRowItem(
                                status = status,
                                isMine = false,
                                viewedByMe = false,
                                onClick = {
                                    onMarkViewed(status)
                                    viewingStatus = status
                                },
                                onDelete = null,
                            )
                        }
                    }

                    if (viewed.isNotEmpty()) {
                        item(key = "viewed_hdr") {
                            SectionHeader(strings.viewedUpdates)
                        }
                        items(viewed, key = { "v_${it.id}" }) { status ->
                            StatusRowItem(
                                status = status,
                                isMine = false,
                                viewedByMe = true,
                                onClick = { viewingStatus = status },
                                onDelete = null,
                            )
                        }
                    }
                }
            }

            item(key = "channels_divider") {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = KuzTheme.colors.divider)
            }

            // Channels Header
            item(key = "channels_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.channelsTitle,
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = strings.adminOnlyPostNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (isAdmin) {
                        Button(
                            onClick = { showCreateChannelDialog = true },
                            shape = RoundedCornerShape(20.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("create_channel_button"),
                        ) {
                            Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.createChannel)
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    Icons.Filled.Lock,
                                    contentDescription = "Admin only",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Admin only",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            when (channelsState) {
                is UiState.Loading -> {
                    item(key = "channels_loading") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }
                is UiState.Error -> {
                    item(key = "channels_error") {
                        Text(
                            text = channelsState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
                is UiState.Success -> {
                    val channels = channelsState.data
                    if (channels.isEmpty()) {
                        item(key = "channels_empty") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                Icons.Filled.Campaign,
                                                null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            strings.noChannelsTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            strings.noChannelsSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(channels, key = { "ch_${it.id}" }) { channel ->
                            val isAdmin = channel.adminUids.contains(currentUserId)
                            val isFollowing = channel.followerUids.contains(currentUserId)
                            ChannelRowItem(
                                channel = channel,
                                isAdmin = isAdmin,
                                isFollowing = isFollowing,
                                onOpen = { onOpenChannel(channel.id) },
                                onToggleFollow = { onToggleFollowChannel(channel) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var text by remember(composerStatusType, composerMediaUri) { mutableStateOf("") }
        var selectedHex by remember { mutableStateOf(StatusPaletteHex.first()) }
        var isUploading by remember { mutableStateOf(false) }
        var uploadProgress by remember { mutableFloatStateOf(0f) }
        val bgColor = parseHexColor(selectedHex)
        val hasMedia = composerStatusType != "text" && !composerMediaUri.isNullOrBlank()

        ModalBottomSheet(
            onDismissRequest = { if (!isUploading) showComposer = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = when (composerStatusType) {
                        "photo" -> strings.newPhotoStatus
                        "video" -> strings.newVideoStatus
                        else -> strings.newTextStatus
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (hasMedia) Color.Black else bgColor,
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                ) {
                    when {
                        composerStatusType == "photo" && !composerMediaUri.isNullOrBlank() -> {
                            AsyncImage(
                                model = composerMediaUri,
                                contentDescription = strings.newPhotoStatus,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        composerStatusType == "video" && !composerMediaUri.isNullOrBlank() -> {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        setVideoURI(Uri.parse(composerMediaUri))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        else -> {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(20.dp)) {
                                Text(
                                    text = text.ifBlank { strings.statusPlaceholder },
                                    color = Color.White.copy(alpha = if (text.isBlank()) 0.65f else 1f),
                                    style = MaterialTheme.typography.headlineMedium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                if (!hasMedia) {
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(StatusPaletteHex) { hex ->
                            val active = hex == selectedHex
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(hex))
                                    .clickable { selectedHex = hex },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 700) text = it },
                    placeholder = { Text(strings.statusPlaceholder) },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth().testTag("status_text_input"),
                    shape = RoundedCornerShape(16.dp),
                    maxLines = 4,
                )
                if (isUploading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (composerStatusType == "video") "Uploading video status..." else "Uploading photo status...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (!hasMedia && text.isBlank()) return@Button
                        val caption = text.trim().ifBlank {
                            if (composerStatusType == "video") "Video status" else "Photo status"
                        }
                        if (!hasMedia) {
                            onPostStatus(caption, selectedHex, "text", null)
                            showComposer = false
                        } else {
                            val localUri = runCatching { Uri.parse(composerMediaUri) }.getOrNull() ?: return@Button
                            scope.launch {
                                isUploading = true
                                uploadProgress = 0.1f
                                val res = if (composerStatusType == "video") {
                                    CloudMediaManager.uploadVideo(context, localUri) { uploadProgress = it }
                                } else {
                                    CloudMediaManager.uploadPhoto(context, localUri) { uploadProgress = it }
                                }
                                isUploading = false
                                res.onSuccess { uploaded ->
                                    onPostStatus(caption, selectedHex, composerStatusType, uploaded.kuzUri)
                                    showComposer = false
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.localizedMessage ?: "Failed to upload status media",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        }
                    },
                    enabled = !isUploading && (hasMedia || text.isNotBlank()),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("post_status_button"),
                ) {
                    Text(if (isUploading) "Uploading..." else strings.postStatus)
                }
            }
        }
    }

    if (showCreateChannelDialog && isAdmin) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateChannelDialog = false },
            title = { Text(strings.createChannel) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.adminOnlyPostNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(strings.channelName) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("channel_name_input"),
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { if (it.length <= 300) desc = it },
                        label = { Text(strings.channelDescription) },
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("channel_desc_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreateChannel(name.trim(), desc.trim())
                            showCreateChannelDialog = false
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("confirm_create_channel_button"),
                ) { Text(strings.createChannel) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateChannelDialog = false }) { Text(strings.cancel) }
            },
        )
    }

    viewingStatus?.let { status ->
        StatusViewerOverlay(
            status = status,
            isMine = status.authorId == currentUserId,
            onDismiss = { viewingStatus = null },
            onDelete = {
                onDeleteStatus(status.id)
                viewingStatus = null
            },
        )
    }
}

@Composable
private fun ChannelRowItem(
    channel: Channel,
    isAdmin: Boolean,
    isFollowing: Boolean,
    onOpen: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val strings = LocalStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("channel_item_${channel.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KuzAvatar(
            name = channel.name,
            colorLong = channel.avatarColor,
            size = 48.dp,
            isGroup = true,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isAdmin) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Icon(
                                Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp),
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = strings.adminBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            Text(
                text = channel.lastPostText.ifBlank {
                    "${channel.followerUids.size} ${strings.followers}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (!isAdmin) {
            Button(
                onClick = onToggleFollow,
                shape = RoundedCornerShape(18.dp),
                colors = if (isFollowing) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = if (isFollowing) strings.following else strings.follow,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun StatusRowItem(
    status: StatusUpdate,
    isMine: Boolean,
    viewedByMe: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val strings = LocalStrings.current
    val typePrefix = when (status.statusType) {
        "video" -> "🎥 "
        "photo" -> "📷 "
        else -> ""
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KuzAvatar(
            name = status.authorName,
            colorLong = status.authorAvatarColor,
            size = 48.dp,
            hasStatusRing = true,
            viewedStatusRing = viewedByMe,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isMine) "$typePrefix${status.text.take(36)}" else "$typePrefix${status.authorName}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
            Text(
                text = if (isMine) "${status.viewerUids.size} ${strings.viewers} • ${friendlyTimestamp(status.createdAt, strings.today, strings.yesterday)}"
                else friendlyTimestamp(status.createdAt, strings.today, strings.yesterday),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete status", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun StatusViewerOverlay(
    status: StatusUpdate,
    isMine: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
) {
    BackHandler { onDismiss() }
    val strings = LocalStrings.current
    val isMedia = status.statusType != "text" && status.attachmentUri.isNotBlank()
    val progress = remember(status.id) { Animatable(0f) }
    LaunchedEffect(status.id) {
        val durationMs = if (status.statusType == "video") 15000 else 6000
        progress.animateTo(1f, animationSpec = tween(durationMillis = durationMs, easing = LinearEasing))
        onDismiss()
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isMedia) Color.Black else parseHexColor(status.bgColorHex))
            .clickable { onDismiss() }
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Media layer (downloads & caches kuzmedia:// cloud media across devices!)
        if (status.statusType == "photo" && status.attachmentUri.isNotBlank()) {
            KuzCloudImage(
                uriString = status.attachmentUri,
                contentDescription = status.text,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (status.statusType == "video" && status.attachmentUri.isNotBlank()) {
            KuzCloudVideoPlayer(
                uriString = status.attachmentUri,
                autoPlay = true,
                looping = true,
                showControls = false,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                KuzAvatar(name = status.authorName, colorLong = status.authorAvatarColor, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(status.authorName, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text(
                        friendlyTimestamp(status.createdAt, strings.today, strings.yesterday),
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                if (isMine) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.White)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (!isMedia) {
                    Text(
                        text = status.text,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            }
            if (isMedia && status.text.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                ) {
                    Text(
                        text = status.text,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
            if (isMine) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Visibility, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${status.viewerUids.size} ${strings.viewers}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun parseHexColor(hex: String): Color =
    try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF008069)
    }
