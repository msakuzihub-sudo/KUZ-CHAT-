package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.calling.WebRtcCallManager
import com.example.data.model.ActiveCallSession
import com.example.data.util.formatDuration
import com.example.ui.components.KuzAvatar
import com.example.ui.theme.LocalStrings
import kotlinx.coroutines.delay
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun ActiveCallScreen(
    session: ActiveCallSession,
    currentUserId: String,
    onEndCall: (durationSeconds: Long) -> Unit,
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val isVideo = session.callType == "video"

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
        if (needed.isNotEmpty()) {
            permLauncher.launch(needed.toTypedArray())
        } else {
            permissionsAsked = true
        }
    }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOff by remember { mutableStateOf(!isVideo) }
    var finishedSent by remember { mutableStateOf(false) }

    val manager = remember(session.callId, permissionsAsked) {
        if (!permissionsAsked) null
        else WebRtcCallManager(
            context = context,
            callId = session.callId,
            currentUserId = currentUserId,
            callerId = session.callerId,
            calleeId = session.calleeId,
            isOutgoing = session.outgoing,
            isVideoCall = isVideo,
            hasCameraPermission = hasCamera,
            hasMicPermission = hasMic,
        )
    }

    val callState = manager?.state?.collectAsStateWithLifecycle()?.value

    var localRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    var remoteRenderer by remember { mutableStateOf<SurfaceViewRenderer?>(null) }

    DisposableEffect(manager) {
        manager?.attachRenderers(localRenderer, remoteRenderer)
        manager?.start()
        onDispose {
            manager?.release()
        }
    }

    LaunchedEffect(manager, localRenderer, remoteRenderer) {
        manager?.attachRenderers(localRenderer, remoteRenderer)
    }

    // Count real connected call duration
    LaunchedEffect(callState?.isConnected) {
        if (callState?.isConnected == true) {
            while (true) {
                delay(1000L)
                elapsedSeconds += 1L
            }
        }
    }

    // Auto-close when peer declines/hangs up
    LaunchedEffect(callState?.isEnded) {
        if (callState?.isEnded == true && !finishedSent) {
            finishedSent = true
            delay(600L)
            onEndCall(elapsedSeconds)
        }
    }

    val hangUpAction: () -> Unit = {
        if (!finishedSent) {
            finishedSent = true
            manager?.hangUp("ended")
            onEndCall(elapsedSeconds)
        }
    }

    BackHandler { hangUpAction() }

    val infiniteTransition = rememberInfiniteTransition(label = "call_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B2E2B), Color(0xFF0B141A), Color(0xFF071014))
                )
            ),
    ) {
        val activeManager = manager
        val showRemoteVideo = isVideo && activeManager != null && callState?.hasRemoteVideo == true
        val showLocalVideo = isVideo && !cameraOff && activeManager != null && callState?.hasLocalVideo == true

        // 1. Full-screen Remote Video Surface (only mounted once remote track exists so it never punches a black hole over the avatar)
        if (showRemoteVideo && activeManager != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(activeManager.eglBase.eglBaseContext, null)
                        setZOrderMediaOverlay(false)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        remoteRenderer = this
                    }
                },
                update = { view ->
                    remoteRenderer = view
                    activeManager.attachRenderers(localRenderer, view)
                },
                onRelease = { view ->
                    if (remoteRenderer === view) remoteRenderer = null
                    try { view.release() } catch (_: Exception) {}
                },
            )
        }

        // 2. Local Camera preview:
        //    - Full-screen behind translucent header while ringing/connecting (WhatsApp style)
        //    - Clean rounded PiP at bottom-right ABOVE controls dock once remote video connects (never overlaps caller name!)
        if (showLocalVideo && activeManager != null) {
            val localModifier = if (showRemoteVideo) {
                Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 16.dp, bottom = 128.dp)
                    .size(width = 104.dp, height = 148.dp)
                    .clip(RoundedCornerShape(18.dp))
            } else {
                Modifier.fillMaxSize()
            }

            Surface(
                modifier = localModifier,
                shape = if (showRemoteVideo) RoundedCornerShape(18.dp) else RoundedCornerShape(0.dp),
                color = Color.Transparent,
                border = if (showRemoteVideo) androidx.compose.foundation.BorderStroke(
                    1.5.dp,
                    Color.White.copy(alpha = 0.7f),
                ) else null,
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(activeManager.eglBase.eglBaseContext, null)
                            setMirror(true)
                            setZOrderMediaOverlay(showRemoteVideo)
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            setEnableHardwareScaler(true)
                            localRenderer = this
                        }
                    },
                    update = { view ->
                        view.setZOrderMediaOverlay(showRemoteVideo)
                        localRenderer = view
                        activeManager.attachRenderers(view, remoteRenderer)
                    },
                    onRelease = { view ->
                        if (localRenderer === view) localRenderer = null
                        try { view.release() } catch (_: Exception) {}
                    },
                )
            }
        }

        // 3. Top & Bottom gradient scrims so caller name, status & buttons are always crisp over live video
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.32f),
                            Color.Transparent,
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.65f),
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Info (always completely clear — no PiP overlap!)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.38f),
                ) {
                    Text(
                        text = if (isVideo) strings.videoCall else strings.voiceCall,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = session.peerName,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = when {
                        !permissionsAsked -> "Requesting mic/camera..."
                        callState?.isConnected == true -> formatDuration(elapsedSeconds)
                        callState?.error != null -> callState.error
                        else -> callState?.statusText ?: if (session.outgoing) "Ringing..." else "Connecting..."
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.88f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }

            // Center pulsing avatar (shown for voice calls or video calls when camera is off)
            if (!showRemoteVideo && !showLocalVideo) {
                Box(contentAlignment = Alignment.Center) {
                    if (callState?.isConnected != true) {
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .scale(pulse)
                                .background(Color(0xFF25D366).copy(alpha = 0.16f), CircleShape),
                        )
                    }
                    KuzAvatar(
                        name = session.peerName,
                        colorLong = session.peerAvatarColor,
                        size = 114.dp,
                    )
                }
            } else {
                Spacer(Modifier.height(1.dp))
            }

            // Bottom Controls Dock
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFF1F2C34).copy(alpha = 0.92f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CallControlCircle(
                        icon = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = strings.mute,
                        active = muted,
                        onClick = {
                            muted = !muted
                            manager?.setMuted(muted)
                        },
                    )
                    if (isVideo) {
                        CallControlCircle(
                            icon = if (cameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                            label = "Camera",
                            active = cameraOff,
                            onClick = {
                                cameraOff = !cameraOff
                                manager?.setCameraEnabled(!cameraOff)
                            },
                        )
                        CallControlCircle(
                            icon = Icons.Filled.Cameraswitch,
                            label = "Flip",
                            active = false,
                            onClick = { manager?.switchCamera() },
                        )
                    } else {
                        CallControlCircle(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = strings.speaker,
                            active = speakerOn,
                            onClick = {
                                speakerOn = !speakerOn
                                manager?.setSpeakerOn(speakerOn)
                            },
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            onClick = hangUpAction,
                            shape = CircleShape,
                            color = Color(0xFFDC2626),
                            modifier = Modifier.size(56.dp).testTag("end_call_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.CallEnd,
                                    contentDescription = strings.endCall,
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = strings.endCall,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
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
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF0B141A) else Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.8f),
        )
    }
}
