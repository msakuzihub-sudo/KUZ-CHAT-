package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.media.CloudMediaManager
import java.io.File

/**
 * Displays images from `kuzmedia://`, `https://`, or local URIs.
 * Automatically downloads and caches cloud images from Firestore chunks.
 */
@Composable
fun KuzCloudImage(
    uriString: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalContext.current
    var resolvedModel by remember(uriString) {
        mutableStateOf<Any?>(
            if (CloudMediaManager.isCloudUri(uriString)) null else uriString
        )
    }
    var loadError by remember(uriString) { mutableStateOf<String?>(null) }

    LaunchedEffect(uriString) {
        if (CloudMediaManager.isCloudUri(uriString)) {
            loadError = null
            CloudMediaManager.resolveToLocalFile(context, uriString, expectedMediaType = "image")
                .onSuccess { file -> resolvedModel = file }
                .onFailure { err -> loadError = err.localizedMessage ?: "Photo unavailable" }
        } else {
            resolvedModel = uriString
        }
    }

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            loadError != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = loadError ?: "Photo unavailable",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            resolvedModel == null -> {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
            }
            else -> {
                AsyncImage(
                    model = resolvedModel,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale,
                )
            }
        }
    }
}

/**
 * Plays videos from `kuzmedia://` (downloaded + cached from Firestore chunks), `https://`, or local URIs.
 * When `inlinePreviewOnly = true`, shows a clean play button thumbnail that opens a fullscreen player dialog.
 */
@Composable
fun KuzCloudVideoPlayer(
    uriString: String,
    modifier: Modifier = Modifier,
    autoPlay: Boolean = false,
    looping: Boolean = false,
    showControls: Boolean = true,
    inlinePreviewOnly: Boolean = false,
    sizeLabel: String = "",
) {
    val context = LocalContext.current
    var localFile by remember(uriString) { mutableStateOf<File?>(null) }
    var directUri by remember(uriString) {
        mutableStateOf<Uri?>(
            if (CloudMediaManager.isCloudUri(uriString)) null else runCatching { Uri.parse(uriString) }.getOrNull()
        )
    }
    var isLoading by remember(uriString) { mutableStateOf(CloudMediaManager.isCloudUri(uriString)) }
    var loadError by remember(uriString) { mutableStateOf<String?>(null) }
    var openFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(uriString) {
        if (CloudMediaManager.isCloudUri(uriString)) {
            isLoading = true
            loadError = null
            CloudMediaManager.resolveToLocalFile(context, uriString, expectedMediaType = "video")
                .onSuccess { file ->
                    localFile = file
                    directUri = Uri.fromFile(file)
                    isLoading = false
                }
                .onFailure { err ->
                    loadError = err.localizedMessage ?: "Video unavailable"
                    isLoading = false
                }
        } else {
            isLoading = false
            directUri = runCatching { Uri.parse(uriString) }.getOrNull()
        }
    }

    if (inlinePreviewOnly) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF111B21))
                .clickable(enabled = directUri != null && !isLoading) { openFullscreen = true },
            contentAlignment = Alignment.Center,
        ) {
            when {
                isLoading -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(30.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Loading video...",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                }
                loadError != null -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = loadError ?: "Video unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                else -> {
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.55f),
                        modifier = Modifier.size(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    if (sizeLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.6f),
                            modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                        ) {
                            Text(
                                text = "Video · $sizeLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }

        if (openFullscreen && directUri != null) {
            Dialog(
                onDismissRequest = { openFullscreen = false },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidVideoView(
                        videoUri = localFile?.let { Uri.fromFile(it) } ?: directUri!!,
                        autoPlay = true,
                        looping = false,
                        showControls = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                    IconButton(
                        onClick = { openFullscreen = false },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(16.dp)
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close video", tint = Color.White)
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Downloading video...", color = Color.White.copy(alpha = 0.85f))
                }
            }
            loadError != null || directUri == null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp),
                ) {
                    Icon(Icons.Filled.VideocamOff, contentDescription = null, tint = Color.White.copy(alpha = 0.75f))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = loadError ?: "Video unavailable",
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            else -> {
                AndroidVideoView(
                    videoUri = localFile?.let { Uri.fromFile(it) } ?: directUri!!,
                    autoPlay = autoPlay,
                    looping = looping,
                    showControls = showControls,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun AndroidVideoView(
    videoUri: Uri,
    autoPlay: Boolean,
    looping: Boolean,
    showControls: Boolean,
    modifier: Modifier = Modifier,
) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            VideoView(ctx).apply {
                if (showControls) {
                    val controller = MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                }
                setOnPreparedListener { mp ->
                    mp.isLooping = looping
                    if (autoPlay) start()
                }
                setOnErrorListener { _, _, _ -> true }
                setVideoURI(videoUri)
                if (autoPlay) requestFocus()
            }
        },
        update = { view ->
            if (view.tag != videoUri.toString()) {
                view.tag = videoUri.toString()
                view.setVideoURI(videoUri)
                if (autoPlay) view.start()
            }
        },
    )
}
