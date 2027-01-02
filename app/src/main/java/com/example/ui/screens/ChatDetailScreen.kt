package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.audio.VoiceNotePlayer
import com.example.data.audio.VoiceNoteRecorder
import com.example.data.media.CloudMediaManager
import com.example.data.model.Chat
import com.example.data.model.ChatMessage
import com.example.data.model.KuzStickerPacks
import com.example.data.model.PublicProfile
import com.example.data.model.StarredMessage
import com.example.data.model.findStickerByCode
import com.example.data.util.UiState
import com.example.data.util.formatDateHeader
import com.example.data.util.formatDuration
import com.example.data.util.formatTimeOnly
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzCloudImage
import com.example.ui.components.KuzCloudVideoPlayer
import com.example.ui.components.ReadReceiptIcon
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.ChatThemePresets
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings
import com.example.ui.theme.chatThemeById
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QuickReactions = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")
private val QuickEmojis = listOf("😀", "😂", "😍", "🥳", "😎", "🔥", "❤️", "👍", "🙏", "🎉", "💯", "✨", "🤩", "👏", "🫶", "🚀")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    myProfile: PublicProfile?,
    allProfiles: List<PublicProfile>,
    starredMessages: List<StarredMessage>,
    wallpaperStyle: String,
    onSetWallpaper: (String) -> Unit = {},
    onBack: () -> Unit,
    onOpenInfo: (String) -> Unit,
    onStartCall: (peerId: String, peerName: String, peerAvatarColor: Long, callType: String) -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val context = LocalContext.current
    val chatTheme = remember(wallpaperStyle) { chatThemeById(wallpaperStyle) }
    val isDark = KuzTheme.colors.isDark
    val canvasColor = if (isDark) chatTheme.darkCanvas else chatTheme.lightCanvas
    val topBarColor = if (isDark) chatTheme.darkTopBar else chatTheme.lightTopBar
    val outgoingColor = if (isDark) chatTheme.darkOutgoing else chatTheme.lightOutgoing
    val incomingColor = if (isDark) chatTheme.darkIncoming else chatTheme.lightIncoming

    val chatUi by viewModel.chatState.collectAsStateWithLifecycle()
    val messagesUi by viewModel.messagesState.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    val chat = (chatUi as? UiState.Success)?.data
    val messages = (messagesUi as? UiState.Success)?.data.orEmpty()
    val starredIds = remember(starredMessages) { starredMessages.map { it.messageId }.toSet() }

    val profileMap = remember(allProfiles) { allProfiles.associateBy { it.uid } }
    val peerUid = remember(chat, viewModel.currentUserId) {
        if (chat?.chatType == "direct") chat.memberUids.firstOrNull { it != viewModel.currentUserId } else null
    }
    val peerProfile = peerUid?.let { profileMap[it] }
    val displayTitle = when (chat?.chatType) {
        "self" -> "${myProfile?.displayName ?: "You"} (You)"
        "direct" -> peerProfile?.displayName ?: chat.title
        else -> chat?.title ?: "Kuz Chat"
    }
    val displayColor = when (chat?.chatType) {
        "self" -> myProfile?.avatarColor ?: 0xFF008069L
        "direct" -> peerProfile?.avatarColor ?: (chat.avatarColor)
        else -> chat?.avatarColor ?: 0xFF008069L
    }
    val displayPhoto = when (chat?.chatType) {
        "self" -> myProfile?.photoUrl.orEmpty()
        "direct" -> peerProfile?.photoUrl.orEmpty()
        else -> ""
    }

    var inputText by remember { mutableStateOf("") }
    var replyToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var composerTrayTab by remember { mutableIntStateOf(0) } // 0 = Emoji, 1 = Stickers
    var selectedPackIndex by remember { mutableIntStateOf(0) }

    val scope = rememberCoroutineScope()
    // Voice note recorder & player
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    val player = remember { VoiceNotePlayer() }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }
    var loadingVoiceMessageId by remember { mutableStateOf<String?>(null) }
    var uploadLabel by remember { mutableStateOf<String?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            player.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0L
            while (isRecording) {
                delay(1000L)
                recordingSeconds += 1L
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            viewModel.markMessagesAsRead(messages)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    // Zero-permission Photo Picker -> Cloud upload so receivers actually see the photo!
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && chat != null) {
            val pendingReply = replyToMessage
            replyToMessage = null
            scope.launch {
                uploadLabel = "Uploading photo..."
                uploadProgress = 0.2f
                CloudMediaManager.uploadPhoto(context, uri) { p -> uploadProgress = p }
                    .onSuccess { uploaded ->
                        viewModel.sendMessage(
                            chat = chat,
                            senderName = myProfile?.displayName ?: "Kuz User",
                            text = "",
                            messageType = "image",
                            replyTo = pendingReply,
                            attachmentUri = uploaded.kuzUri,
                            attachmentName = strings.photoMessage,
                            attachmentMeta = uploaded.sizeLabel,
                        )
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Failed to upload photo", Toast.LENGTH_LONG).show()
                    }
                uploadLabel = null
                uploadProgress = 0f
            }
        }
    }

    // Zero-permission Video Picker -> Chunked Cloud upload (max 8 MB)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && chat != null) {
            val pendingReply = replyToMessage
            replyToMessage = null
            scope.launch {
                uploadLabel = "Uploading video..."
                uploadProgress = 0.05f
                CloudMediaManager.uploadVideo(context, uri) { p -> uploadProgress = p }
                    .onSuccess { uploaded ->
                        viewModel.sendMessage(
                            chat = chat,
                            senderName = myProfile?.displayName ?: "Kuz User",
                            text = "",
                            messageType = "video",
                            replyTo = pendingReply,
                            attachmentUri = uploaded.kuzUri,
                            attachmentName = "Video",
                            attachmentMeta = uploaded.sizeLabel,
                        )
                    }
                    .onFailure { err ->
                        Toast.makeText(context, err.localizedMessage ?: "Failed to upload video", Toast.LENGTH_LONG).show()
                    }
                uploadLabel = null
                uploadProgress = 0f
            }
        }
    }

    // Runtime permission for Voice Note recording
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRecording = recorder.startRecording()
        } else {
            Toast.makeText(context, strings.micPermissionNeeded, Toast.LENGTH_SHORT).show()
        }
    }

    val wallpaperPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_chat_wallpaper)
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .imePadding(),
    ) {
        // Top App Bar
        Surface(
            color = topBarColor,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                    )
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { if (chat != null) onOpenInfo(chat.id) }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KuzAvatar(
                        name = displayTitle,
                        colorLong = displayColor,
                        photoUrl = displayPhoto,
                        size = 40.dp,
                        isGroup = chat?.chatType == "group",
                        showOnlineDot = peerProfile?.online == true && chat?.chatType == "direct",
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            val showBadge = (chat?.chatType == "direct" && peerProfile?.verified == true) ||
                                (chat?.chatType == "self" && myProfile?.verified == true)
                            if (showBadge) {
                                Spacer(Modifier.width(5.dp))
                                VerifiedBadge(
                                    size = 16.dp,
                                    tint = if (KuzTheme.colors.isDark) Color(0xFF1D9BF0) else Color.White,
                                )
                            }
                        }
                        Text(
                            text = when (chat?.chatType) {
                                "group" -> "${chat.memberUids.size} ${strings.members}"
                                "self" -> strings.messageYourselfSub
                                else -> if (peerProfile?.online == true) strings.online else strings.tapForInfo
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurfaceVariant
                            else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(
                    onClick = { showThemeSheet = true },
                    modifier = Modifier.testTag("chat_theme_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = "Chat theme",
                        tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                    )
                }
                if (chat != null && chat.chatType != "self") {
                    IconButton(onClick = {
                        onStartCall(peerUid ?: chat.id, displayTitle, displayColor, "video")
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = strings.videoCall,
                            tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                        )
                    }
                    IconButton(onClick = {
                        onStartCall(peerUid ?: chat.id, displayTitle, displayColor, "voice")
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = strings.voiceCall,
                            tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                        )
                    }
                }
            }
        }

        // Messages area with custom doodle wallpaper
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (chatTheme.showDoodle) {
                AsyncImage(
                    model = R.drawable.img_chat_wallpaper,
                    contentDescription = null,
                    placeholder = wallpaperPreview,
                    error = wallpaperPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (isDark) 0.06f else if (chatTheme.id == "classic") 0.72f else 0.16f),
                )
            }

            if (errorBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .clickable { viewModel.clearError() }
                        .padding(12.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = errorBanner ?: "",
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            when (messagesUi) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text((messagesUi as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(messages.size, key = { messages[it].id }) { index ->
                            val msg = messages[index]
                            val prev = messages.getOrNull(index - 1)
                            val dateLabel = formatDateHeader(msg.createdAt, strings.today, strings.yesterday)
                            val prevDateLabel = prev?.let { formatDateHeader(it.createdAt, strings.today, strings.yesterday) }

                            if (prev == null || dateLabel != prevDateLabel) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                        tonalElevation = 1.dp,
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            MessageBubble(
                                message = msg,
                                isMine = msg.senderId == viewModel.currentUserId,
                                showSenderName = chat?.chatType == "group" && msg.senderId != viewModel.currentUserId,
                                isStarred = starredIds.contains(msg.id),
                                isPlayingVoice = playingMessageId == msg.id,
                                isLoadingVoice = loadingVoiceMessageId == msg.id,
                                outgoingBubbleColor = outgoingColor,
                                incomingBubbleColor = incomingColor,
                                onToggleVoice = {
                                    if (msg.attachmentUri.isBlank()) return@MessageBubble
                                    if (playingMessageId == msg.id) {
                                        player.stop()
                                        playingMessageId = null
                                        return@MessageBubble
                                    }
                                    scope.launch {
                                        loadingVoiceMessageId = msg.id
                                        CloudMediaManager.resolveToLocalFile(
                                            context = context,
                                            uriString = msg.attachmentUri,
                                            expectedMediaType = "voice",
                                        ).onSuccess { file ->
                                            loadingVoiceMessageId = null
                                            val started = player.playOrToggle(
                                                path = file.absolutePath,
                                                onFinished = { playingMessageId = null },
                                                onError = { errMsg ->
                                                    playingMessageId = null
                                                    Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                                                },
                                            )
                                            playingMessageId = if (started) msg.id else null
                                        }.onFailure { err ->
                                            loadingVoiceMessageId = null
                                            Toast.makeText(
                                                context,
                                                err.localizedMessage ?: "Voice note unavailable",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                },
                                onReply = { replyToMessage = msg; editingMessage = null },
                                onEdit = {
                                    editingMessage = msg
                                    replyToMessage = null
                                    inputText = msg.text
                                },
                                onCopy = {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Kuz Chat", msg.text))
                                    Toast.makeText(context, strings.copiedToast, Toast.LENGTH_SHORT).show()
                                },
                                onStar = {
                                    viewModel.toggleStarred(displayTitle, msg, starredIds.contains(msg.id))
                                },
                                onDelete = { viewModel.deleteForEveryone(msg.id) },
                                onReact = { emoji -> viewModel.toggleReaction(msg, emoji) },
                            )
                        }
                    }
                }
            }
        }

        // Reply / Edit banner
        AnimatedVisibility(visible = replyToMessage != null || editingMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                tonalElevation = 2.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingMessage != null) strings.edit else replyToMessage?.senderName.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = (editingMessage?.text ?: replyToMessage?.text ?: replyToMessage?.attachmentName).orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = {
                        replyToMessage = null
                        editingMessage = null
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                    }
                }
            }
        }

        // Emoji & Sticker Packs Drawer
        AnimatedVisibility(visible = showEmojiTray) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth(),
                tonalElevation = 3.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Drawer Tab Bar: Emoji | Stickers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(0 to strings.emojisTab, 1 to strings.stickersTab).forEach { (tabIdx, label) ->
                            val selected = composerTrayTab == tabIdx
                            Surface(
                                onClick = { composerTrayTab = tabIdx },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.testTag(if (tabIdx == 0) "tray_emoji_tab" else "tray_stickers_tab"),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { showEmojiTray = false }) {
                            Icon(Icons.Filled.Close, contentDescription = strings.cancel)
                        }
                    }

                    if (composerTrayTab == 0) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(QuickEmojis) { emoji ->
                                Surface(
                                    onClick = { inputText += emoji },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = emoji,
                                        fontSize = 22.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        // Sticker Pack Selector Tabs
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(KuzStickerPacks.size) { idx ->
                                val pack = KuzStickerPacks[idx]
                                val active = selectedPackIndex == idx
                                Surface(
                                    onClick = { selectedPackIndex = idx },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = "${pack.icon} ${pack.title}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                        val activePack = KuzStickerPacks.getOrElse(selectedPackIndex) { KuzStickerPacks.first() }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().height(190.dp),
                        ) {
                            gridItems(activePack.stickers, key = { it.id }) { sticker ->
                                Surface(
                                    onClick = {
                                        if (chat != null) {
                                            viewModel.sendMessage(
                                                chat = chat,
                                                senderName = myProfile?.displayName ?: "Kuz User",
                                                text = sticker.id,
                                                messageType = "sticker",
                                                replyTo = replyToMessage,
                                                attachmentName = sticker.label,
                                            )
                                            replyToMessage = null
                                            showEmojiTray = false
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = sticker.bgColor,
                                    modifier = Modifier.testTag("sticker_${sticker.id}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(text = sticker.emoji, fontSize = 28.sp)
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = sticker.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = sticker.textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upload progress banner
        AnimatedVisibility(visible = uploadLabel != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = uploadLabel ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Suspended Group Lock Banner OR Composer Row
        if (chat?.suspended == true) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "This group has been suspended by Admin",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold,
                        )
                        if (chat.suspendedReason.isNotBlank()) {
                            Text(
                                text = chat.suspendedReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }
            }
        } else {
            // Composer Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    if (isRecording) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${strings.recordingVoice} ${formatDuration(recordingSeconds)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = strings.cancel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.clickable {
                                    recorder.stopAndDiscard()
                                    isRecording = false
                                },
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showEmojiTray = !showEmojiTray }) {
                                Icon(
                                    imageVector = Icons.Filled.SentimentSatisfiedAlt,
                                    contentDescription = "Emoji",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextField(
                                value = inputText,
                                onValueChange = { if (it.length <= 4000) inputText = it },
                                placeholder = {
                                    Text(strings.typeMessage, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                ),
                                maxLines = 4,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_input")
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            event.key == Key.Enter &&
                                            !event.isShiftPressed &&
                                            chat != null &&
                                            inputText.isNotBlank()
                                        ) {
                                            if (editingMessage != null) {
                                                viewModel.editMessage(editingMessage!!.id, inputText)
                                                editingMessage = null
                                                inputText = ""
                                            } else {
                                                viewModel.sendMessage(
                                                    chat = chat,
                                                    senderName = myProfile?.displayName ?: "Kuz User",
                                                    text = inputText,
                                                    messageType = "text",
                                                    replyTo = replyToMessage,
                                                )
                                                inputText = ""
                                                replyToMessage = null
                                                showEmojiTray = false
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    },
                            )
                            IconButton(onClick = { showAttachSheet = true }, modifier = Modifier.testTag("attach_button")) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = "Attach",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                val hasText = inputText.isNotBlank()
                Surface(
                    onClick = {
                        if (chat == null) return@Surface
                        when {
                            isRecording -> {
                                val note = recorder.stopAndSave()
                                isRecording = false
                                if (note != null) {
                                    val pendingReply = replyToMessage
                                    replyToMessage = null
                                    scope.launch {
                                        uploadLabel = "Sending voice note..."
                                        uploadProgress = 0.5f
                                        CloudMediaManager.uploadVoiceNote(
                                            context = context,
                                            filePath = note.filePath,
                                            fileName = note.fileName,
                                            durationSeconds = note.durationSeconds,
                                        ).onSuccess { uploaded ->
                                            viewModel.sendMessage(
                                                chat = chat,
                                                senderName = myProfile?.displayName ?: "Kuz User",
                                                text = "",
                                                messageType = "voice",
                                                replyTo = pendingReply,
                                                attachmentUri = uploaded.kuzUri,
                                                attachmentName = strings.voiceMessage,
                                                attachmentMeta = formatDuration(note.durationSeconds),
                                            )
                                        }.onFailure { err ->
                                            Toast.makeText(
                                                context,
                                                err.localizedMessage ?: "Failed to send voice note",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        }
                                        uploadLabel = null
                                        uploadProgress = 0f
                                    }
                                }
                            }
                            editingMessage != null && hasText -> {
                                viewModel.editMessage(editingMessage!!.id, inputText)
                                editingMessage = null
                                inputText = ""
                            }
                            hasText -> {
                                viewModel.sendMessage(
                                    chat = chat,
                                    senderName = myProfile?.displayName ?: "Kuz User",
                                    text = inputText,
                                    messageType = "text",
                                    replyTo = replyToMessage,
                                )
                                inputText = ""
                                replyToMessage = null
                                showEmojiTray = false
                            }
                            else -> {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    isRecording = recorder.startRecording()
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(50.dp).testTag("send_or_mic_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isRecording -> Icons.Filled.Stop
                                hasText -> Icons.AutoMirrored.Filled.Send
                                else -> Icons.Filled.Mic
                            },
                            contentDescription = if (hasText) strings.send else strings.voiceMessage,
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }

    if (showAttachSheet && chat != null) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(onDismissRequest = { showAttachSheet = false }, sheetState = sheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).padding(bottom = 24.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    AttachOption(Icons.Outlined.Image, strings.attachPhoto, Color(0xFF7C3AED)) {
                        showAttachSheet = false
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    AttachOption(Icons.Filled.Videocam, "Video", Color(0xFFEA580C)) {
                        showAttachSheet = false
                        videoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    }
                    AttachOption(Icons.Filled.Description, strings.attachDocument, Color(0xFF2563EB)) {
                        showAttachSheet = false
                        viewModel.sendMessage(
                            chat = chat,
                            senderName = myProfile?.displayName ?: "Kuz User",
                            text = "",
                            messageType = "document",
                            attachmentName = "KuzChat_Note.pdf",
                            attachmentMeta = "PDF",
                        )
                    }
                    AttachOption(Icons.Filled.LocationOn, strings.attachLocation, Color(0xFF16A34A)) {
                        showAttachSheet = false
                        viewModel.sendMessage(
                            chat = chat,
                            senderName = myProfile?.displayName ?: "Kuz User",
                            text = "",
                            messageType = "location",
                            attachmentName = "Dar es Salaam, Tanzania",
                            attachmentMeta = "-6.7924, 39.2083",
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    AttachOption(Icons.Filled.SentimentSatisfiedAlt, strings.attachSticker, Color(0xFFD97706)) {
                        showAttachSheet = false
                        composerTrayTab = 1
                        showEmojiTray = true
                    }
                }
            }
        }
    }

    if (showThemeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = "Chat Theme",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pick your favorite bubble colors and wallpaper",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(ChatThemePresets, key = { it.id }) { preset ->
                        val selected = chatTheme.id == preset.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable {
                                    onSetWallpaper(preset.id)
                                    showThemeSheet = false
                                }
                                .testTag("chat_theme_sheet_${preset.id}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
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
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(8.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = color,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: ChatMessage,
    isMine: Boolean,
    showSenderName: Boolean,
    isStarred: Boolean,
    isPlayingVoice: Boolean,
    isLoadingVoice: Boolean = false,
    outgoingBubbleColor: Color = KuzTheme.colors.outgoingBubble,
    incomingBubbleColor: Color = KuzTheme.colors.incomingBubble,
    onToggleVoice: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onStar: () -> Unit,
    onDelete: () -> Unit,
    onReact: (String) -> Unit,
) {
    val strings = LocalStrings.current
    var showMenu by remember { mutableStateOf(false) }

    val bubbleColor = if (isMine) outgoingBubbleColor else incomingBubbleColor
    val textColor = if (isMine) KuzTheme.colors.onOutgoingBubble else MaterialTheme.colorScheme.onSurface

    val groupedReactions = remember(message.reactions) {
        message.reactions
            .map { it.substringBefore("|") }
            .groupingBy { it }
            .eachCount()
    }

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            if (message.messageType == "sticker" && !message.deletedForEveryone) {
                val sticker = remember(message.text) { findStickerByCode(message.text) }
                if (sticker != null) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = sticker.bgColor,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .combinedClickable(onClick = {}, onLongClick = { showMenu = true })
                            .padding(4.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(text = sticker.emoji, fontSize = 52.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = sticker.label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = sticker.textColor,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatTimeOnly(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = sticker.textColor.copy(alpha = 0.8f),
                            )
                        }
                    }
                } else {
                    Text(
                        text = message.text,
                        fontSize = 58.sp,
                        modifier = Modifier
                            .combinedClickable(onClick = {}, onLongClick = { showMenu = true })
                            .padding(4.dp),
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (isMine) 16.dp else 4.dp,
                        bottomEnd = if (isMine) 4.dp else 16.dp,
                    ),
                    color = bubbleColor,
                    shadowElevation = 0.5.dp,
                    modifier = Modifier.combinedClickable(
                        onClick = { if (message.messageType == "voice") onToggleVoice() },
                        onLongClick = { showMenu = true },
                    ),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                        if (showSenderName) {
                            Text(
                                text = message.senderName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(2.dp))
                        }

                        if (message.replyToId.isNotBlank() && !message.deletedForEveryone) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(28.dp)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = message.replyToSender,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = message.replyToText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = textColor.copy(alpha = 0.8f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        when {
                            message.deletedForEveryone -> {
                                Text(
                                    text = "🚫 ${strings.deletedMessage}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontStyle = FontStyle.Italic,
                                    color = textColor.copy(alpha = 0.6f),
                                )
                            }
                            message.messageType == "image" -> {
                                if (message.attachmentUri.isNotBlank()) {
                                    KuzCloudImage(
                                        uriString = message.attachmentUri,
                                        contentDescription = strings.photoMessage,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                if (message.text.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(message.text, color = textColor, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            message.messageType == "video" -> {
                                if (message.attachmentUri.isNotBlank()) {
                                    KuzCloudVideoPlayer(
                                        uriString = message.attachmentUri,
                                        inlinePreviewOnly = true,
                                        sizeLabel = message.attachmentMeta,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(190.dp),
                                    )
                                }
                                if (message.text.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(message.text, color = textColor, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            message.messageType == "voice" -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (isLoadingVoice) {
                                                CircularProgressIndicator(
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (isPlayingVoice) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                    contentDescription = "Play voice note",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(6.dp),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    // Clean waveform bars
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val bars = listOf(8, 16, 22, 12, 18, 24, 14, 10, 20, 16, 11, 18)
                                        bars.forEachIndexed { idx, h ->
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height(h.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(
                                                        if (isPlayingVoice && idx % 2 == 0) MaterialTheme.colorScheme.primary
                                                        else textColor.copy(alpha = 0.45f)
                                                    )
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = message.attachmentMeta.ifBlank { "0:03" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = textColor.copy(alpha = 0.75f),
                                    )
                                }
                            }
                            message.messageType == "location" -> {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                                    Icon(Icons.Filled.LocationOn, null, tint = Color(0xFF16A34A), modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(message.attachmentName.ifBlank { strings.locationMessage }, fontWeight = FontWeight.SemiBold, color = textColor)
                                        Text(message.attachmentMeta, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                                    }
                                }
                            }
                            message.messageType == "document" -> {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                                    Icon(Icons.Filled.Description, null, tint = Color(0xFF2563EB), modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(message.attachmentName.ifBlank { strings.documentMessage }, fontWeight = FontWeight.SemiBold, color = textColor)
                                        Text(message.attachmentMeta.ifBlank { "Document" }, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                                    }
                                }
                            }
                            else -> {
                                Text(
                                    text = message.text,
                                    color = textColor,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }

                        Spacer(Modifier.height(2.dp))
                        Row(
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            if (isStarred) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Starred",
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(Modifier.width(3.dp))
                            }
                            if (message.edited && !message.deletedForEveryone) {
                                Text(
                                    text = "${strings.editedLabel} • ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = textColor.copy(alpha = 0.6f),
                                )
                            }
                            Text(
                                text = formatTimeOnly(message.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = textColor.copy(alpha = 0.65f),
                            )
                            if (isMine) {
                                Spacer(Modifier.width(4.dp))
                                ReadReceiptIcon(
                                    isRead = message.readBy.size > 1,
                                    tintDefault = textColor,
                                    size = 15.dp,
                                )
                            }
                        }
                    }
                }
            }

            if (groupedReactions.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp),
                ) {
                    groupedReactions.forEach { (emoji, count) ->
                        Surface(
                            onClick = { onReact(emoji) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 1.dp,
                        ) {
                            Text(
                                text = if (count > 1) "$emoji $count" else emoji,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            // Emoji reaction strip inside menu
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                QuickReactions.forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showMenu = false; onReact(emoji) }
                            .padding(6.dp),
                    )
                }
            }
            if (!message.deletedForEveryone) {
                DropdownMenuItem(
                    text = { Text(strings.reply) },
                    leadingIcon = { Icon(Icons.Filled.Reply, null) },
                    onClick = { showMenu = false; onReply() },
                )
                if (message.text.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text(strings.copy) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                        onClick = { showMenu = false; onCopy() },
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (isStarred) strings.unstar else strings.star) },
                    leadingIcon = { Icon(if (isStarred) Icons.Filled.Star else Icons.Filled.StarBorder, null) },
                    onClick = { showMenu = false; onStar() },
                )
                if (isMine && message.messageType == "text") {
                    DropdownMenuItem(
                        text = { Text(strings.edit) },
                        leadingIcon = { Icon(Icons.Filled.Edit, null) },
                        onClick = { showMenu = false; onEdit() },
                    )
                }
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text(strings.deleteForEveryone, color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { showMenu = false; onDelete() },
                    )
                }
            }
        }
    }
}
