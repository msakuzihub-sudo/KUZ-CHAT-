package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.calling.WebRtcGroupCallManager
import com.example.data.model.ActiveGroupCall
import com.example.data.model.PublicProfile
import com.example.data.util.formatDuration
import com.example.ui.components.KuzAvatar
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun GroupCallScreen(
    session: ActiveGroupCall,
    currentUserId: String,
    allProfiles: List<PublicProfile>,
    onLeaveCall: (durationSeconds: Long) -> Unit,
) {
    val context = LocalContext.current
    val isVideo = session.callType == "video"
    val profileMap = remember(allProfiles) { allProfiles.associateBy { it.uid } }

    var hasMic by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCamera by remember {
        mutableStateOf(
            !isVideo || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionsAsked by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMic = results[Manifest.permission.RECORD_AUDIO] ?: hasMic
        hasCamera = !isVideo || (results[Manifest.permission.CAMERA] ?: hasCamera)
        permissionsAsked = true
    }

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
            if (isVideo && !hasCamera) add(Manifest.permission.CAMERA)
        }
        if (needed.isNotEmpty()) permLauncher.launch(needed.toTypedArray())
        else permissionsAsked = true
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOff by remember { mutableStateOf(!isVideo) }
    var finishedSent by remember { mutableStateOf(false) }

    val manager = remember(session.callId, permissionsAsked) {
        if (!permissionsAsked) null
        else WebRtcGroupCallManager(
            context = context,
            callId = session.callId,
            currentUserId = currentUserId,
            hostId = session.hostId,
            initialParticipants = session.participantUids,
            isVideoCall = isVideo,
            hasCameraPermission = hasCamera,
            hasMicPermission = hasMic,
        )
    }

    val callState = manager?.state?.collectAsStateWithLifecycle()?.value

    DisposableEffect(manager) {
        manager?.start()
        onDispose { manager?.release() }
    }

    LaunchedEffect(callState?.joinedUids?.size) {
        val count = callState?.joinedUids?.size ?: 0
        if (count >= 2) {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1L
            }
        }
    }

    LaunchedEffect(callState?.isEnded) {
        if (callState?.isEnded == true && !finishedSent) {
            finishedSent = true
            delay(500L)
            onLeaveCall(elapsedSeconds)
        }
    }

    val leaveAction: () -> Unit = {
        if (!finishedSent) {
            finishedSent = true
            manager?.leaveCall()
            onLeaveCall(elapsedSeconds)
        }
    }

    BackHandler { leaveAction() }

    val displayUids = remember(session.participantUids, callState?.joinedUids) {
        val ordered = mutableListOf(currentUserId)
        val joined = callState?.joinedUids.orEmpty()
        joined.filter { it != currentUserId }.forEach { ordered.add(it) }
        session.participantUids.filter { it != currentUserId && it !in ordered }.forEach { ordered.add(it) }
        ordered
    }
    val columns = if (displayUids.size <= 2) 1 else 2

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A2A27), Color(0xFF0B141A), Color(0xFF060E12))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Groups, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title.ifBlank { if (isVideo) "Group Video Call" else "Group Audio Call" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val joinedCount = callState?.joinedUids?.size?.coerceAtLeast(1) ?: 1
                    Text(
                        text = when {
                            !permissionsAsked -> "Requesting mic/camera..."
                            callState?.error != null -> callState.error
                            joinedCount >= 2 -> "$joinedCount/${session.participantUids.size} joined • ${formatDuration(elapsedSeconds)}"
                            else -> "Waiting for others to join ($joinedCount/${session.participantUids.size})..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                    )
                }
            }

            // Participant grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
                contentPadding = PaddingValues(4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(displayUids, key = { it }) { uid ->
                    val isMe = uid == currentUserId
                    val profile = profileMap[uid]
                    val name = if (isMe) "${profile?.displayName ?: "You"} (You)" else profile?.displayName ?: "Participant"
                    val colorLong = profile?.avatarColor ?: 0xFF008069L
                    val isJoined = isMe || (callState?.joinedUids?.contains(uid) == true)
                    val peerState = callState?.peers?.get(uid)
                    val showVideo = manager != null && isVideo && (
                        (isMe && !cameraOff && callState?.hasLocalVideo == true) ||
                            (!isMe && peerState?.hasVideo == true)
                        )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xFF152229),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(if (columns == 1) 1.15f else 0.85f)
                            .clip(RoundedCornerShape(18.dp)),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (showVideo) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        SurfaceViewRenderer(ctx).apply {
                                            init(manager.eglBase.eglBaseContext, null)
                                            setMirror(isMe)
                                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                            setEnableHardwareScaler(true)
                                            if (isMe) manager.attachLocalRenderer(this)
                                            else manager.attachRemoteRenderer(uid, this)
                                        }
                                    },
                                    update = { view ->
                                        if (isMe) manager.attachLocalRenderer(view)
                                        else manager.attachRemoteRenderer(uid, view)
                                    },
                                    onRelease = { view ->
                                        try {
                                            if (isMe) manager.attachLocalRenderer(null)
                                            else manager.attachRemoteRenderer(uid, null)
                                            view.release()
                                        } catch (_: Exception) {}
                                    },
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    KuzAvatar(
                                        name = profile?.displayName ?: "U",
                                        colorLong = colorLong,
                                        photoUrl = profile?.photoUrl.orEmpty(),
                                        size = if (columns == 1) 88.dp else 64.dp,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = when {
                                            isMe && isVideo && cameraOff -> "Camera off"
                                            !isJoined -> "Ringing..."
                                            peerState?.connected == true -> "Connected"
                                            isMe -> "In call"
                                            else -> "Connecting..."
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.72f),
                                    )
                                }
                            }

                            // Name pill overlay
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Controls Dock
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color(0xFF1F2C34).copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GroupCallControlButton(
                        icon = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = "Mute",
                        active = muted,
                        onClick = {
                            muted = !muted
                            manager?.setMuted(muted)
                        },
                    )
                    if (isVideo) {
                        GroupCallControlButton(
                            icon = if (cameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                            label = "Camera",
                            active = cameraOff,
                            onClick = {
                                cameraOff = !cameraOff
                                manager?.setCameraEnabled(!cameraOff)
                            },
                        )
                        GroupCallControlButton(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Flip",
                            active = false,
                            onClick = { manager?.switchCamera() },
                        )
                    } else {
                        GroupCallControlButton(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Speaker",
                            active = speakerOn,
                            onClick = {
                                speakerOn = !speakerOn
                                manager?.setSpeakerOn(speakerOn)
                            },
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = leaveAction,
                            shape = CircleShape,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.size(54.dp).testTag("leave_group_call_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.CallEnd, "Leave call", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Leave", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupCallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color.White else Color.White.copy(alpha = 0.14f),
            modifier = Modifier.size(50.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF0B141A) else Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
    }
}
