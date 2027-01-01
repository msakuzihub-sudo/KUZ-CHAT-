package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import android.widget.Toast
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.CloudMediaManager
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.PublicProfile
import com.example.data.util.UiState
import com.example.data.util.friendlyTimestamp
import com.example.ui.components.KuzAvatar
import com.example.ui.components.KuzCloudImage
import com.example.ui.components.KuzCloudVideoPlayer
import com.example.ui.components.KuzEmptyState
import com.example.ui.theme.KuzTheme
import com.example.ui.theme.LocalStrings
import com.example.ui.viewmodel.ChannelDetailViewModel
import kotlinx.coroutines.launch

private val ChannelReactions = listOf("👍", "❤️", "🔥", "😂", "👏")

@Composable
fun ChannelDetailScreen(
    channel: Channel,
    viewModel: ChannelDetailViewModel,
    myProfile: PublicProfile?,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val strings = LocalStrings.current
    val postsUi by viewModel.postsState.collectAsStateWithLifecycle()
    val errorBanner by viewModel.errorBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isAdmin = channel.adminUids.contains(viewModel.currentUserId)
    val isFollowing = channel.followerUids.contains(viewModel.currentUserId)
    var postText by remember { mutableStateOf("") }
    var uploadLabel by remember { mutableStateOf<String?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val caption = postText
            postText = ""
            scope.launch {
                uploadLabel = "Uploading photo..."
                uploadProgress = 0.2f
                CloudMediaManager.uploadPhoto(context, uri) { uploadProgress = it }
                    .onSuccess { uploaded ->
                        viewModel.postUpdate(
                            channel = channel,
                            authorName = myProfile?.displayName ?: "Admin",
                            text = caption,
                            postType = "image",
                            attachmentUri = uploaded.kuzUri,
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

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val caption = postText
            postText = ""
            scope.launch {
                uploadLabel = "Uploading video..."
                uploadProgress = 0.05f
                CloudMediaManager.uploadVideo(context, uri) { uploadProgress = it }
                    .onSuccess { uploaded ->
                        viewModel.postUpdate(
                            channel = channel,
                            authorName = myProfile?.displayName ?: "Admin",
                            text = caption,
                            postType = "video",
                            attachmentUri = uploaded.kuzUri,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KuzTheme.colors.chatCanvas)
            .imePadding(),
    ) {
        // Channel Header
        Surface(
            color = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
            shadowElevation = 2.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        "Back",
                        tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                    )
                }
                KuzAvatar(
                    name = channel.name,
                    colorLong = channel.avatarColor,
                    size = 40.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (isAdmin) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White.copy(alpha = 0.22f),
                            ) {
                                Text(
                                    strings.adminBadge,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = "${channel.followerUids.size} ${strings.followers}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurfaceVariant
                        else Color.White.copy(alpha = 0.85f),
                    )
                }
                if (isAdmin) {
                    IconButton(onClick = { viewModel.deleteChannel(onBack) }) {
                        Icon(
                            Icons.Filled.Delete,
                            strings.deleteChannel,
                            tint = if (KuzTheme.colors.isDark) MaterialTheme.colorScheme.onSurface else Color.White,
                        )
                    }
                } else {
                    Button(
                        onClick = { viewModel.toggleFollow(channel) },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing) Color.White.copy(alpha = 0.2f) else Color.White,
                            contentColor = if (isFollowing) Color.White else MaterialTheme.colorScheme.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Text(if (isFollowing) strings.following else strings.follow, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (errorBanner != null) {
            Surface(
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth().clickable { viewModel.clearError() },
            ) {
                Text(errorBanner ?: "", color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        // Posts Feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (postsUi) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text((postsUi as UiState.Error).message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val posts = (postsUi as UiState.Success<List<ChannelPost>>).data
                    if (posts.isEmpty()) {
                        KuzEmptyState(
                            title = channel.name,
                            subtitle = if (isAdmin) "Post your first announcement, photo, or video to your followers."
                            else "No posts yet. Only channel admins can broadcast updates here.",
                            iconContent = {
                                Icon(Icons.Filled.Campaign, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
                            },
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(posts, key = { it.id }) { post ->
                                ChannelPostCard(
                                    post = post,
                                    isAdmin = isAdmin,
                                    onReact = { emoji -> viewModel.toggleReaction(post, emoji) },
                                    onDelete = { viewModel.deletePost(post.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uploadLabel != null) {
            Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = uploadLabel ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { uploadProgress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Bottom Bar: Admin Composer OR Read-Only Notice for followers
        if (isAdmin) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1f),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) {
                            Icon(Icons.Filled.Image, "Post photo", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }) {
                            Icon(Icons.Filled.Videocam, "Post video", tint = MaterialTheme.colorScheme.primary)
                        }
                        TextField(
                            value = postText,
                            onValueChange = { if (it.length <= 2000) postText = it },
                            placeholder = { Text(strings.postUpdatePlaceholder) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            maxLines = 4,
                            modifier = Modifier.weight(1f).testTag("channel_post_input"),
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    onClick = {
                        if (postText.isNotBlank()) {
                            viewModel.postUpdate(
                                channel = channel,
                                authorName = myProfile?.displayName ?: "Admin",
                                text = postText,
                                postType = "text",
                            )
                            postText = ""
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(50.dp).testTag("channel_post_send_button"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, strings.send, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = strings.adminOnlyPostNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelPostCard(
    post: ChannelPost,
    isAdmin: Boolean,
    onReact: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val strings = LocalStrings.current
    val grouped = remember(post.reactions) {
        post.reactions.map { it.substringBefore("|") }.groupingBy { it }.eachCount()
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = post.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = friendlyTimestamp(post.createdAt, strings.today, strings.yesterday),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isAdmin) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, "Delete post", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (post.postType == "image" && post.attachmentUri.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                KuzCloudImage(
                    uriString = post.attachmentUri,
                    contentDescription = "Channel photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else if (post.postType == "video" && post.attachmentUri.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                KuzCloudVideoPlayer(
                    uriString = post.attachmentUri,
                    inlinePreviewOnly = true,
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
            }

            if (post.text.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(text = post.text, style = MaterialTheme.typography.bodyLarge)
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                ChannelReactions.forEach { emoji ->
                    val count = grouped[emoji] ?: 0
                    Surface(
                        onClick = { onReact(emoji) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (count > 0) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = if (count > 0) "$emoji $count" else emoji,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
