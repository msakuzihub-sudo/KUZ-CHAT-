package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ActiveCallSession
import com.example.data.util.formatDuration
import com.example.ui.components.KuzAvatar
import com.example.ui.theme.LocalStrings
import kotlinx.coroutines.delay

@Composable
fun ActiveCallScreen(
    session: ActiveCallSession,
    onEndCall: (durationSeconds: Long) -> Unit,
) {
    BackHandler { onEndCall(0L) }
    val strings = LocalStrings.current
    val isVideo = session.callType == "video"
    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    var muted by remember { mutableStateOf(false) }
    var speakerOn by remember { mutableStateOf(isVideo) }
    var cameraOn by remember { mutableStateOf(isVideo) }
    var frontCamera by remember { mutableStateOf(true) }

    LaunchedEffect(session) {
        while (true) {
            delay(1000L)
            elapsedSeconds += 1L
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (isVideo) {
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF0A4F45), Color(0xFF0B141A), Color(0xFF050A0D))
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF075E54), Color(0xFF0B141A))
                    )
                }
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .navigationBarsPadding(),
    ) {
        // Floating PiP Self-Preview Card for Video Calls
        if (isVideo) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (cameraOn) {
                    if (frontCamera) Color(0xFF1A3A36) else Color(0xFF23303D)
                } else {
                    Color(0xFF11191E)
                },
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 16.dp)
                    .width(108.dp)
                    .height(148.dp)
                    .border(1.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .testTag("video_pip_preview"),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                        contentDescription = if (cameraOn) "Self camera active" else "Self camera off",
                        tint = Color.White.copy(alpha = if (cameraOn) 0.9f else 0.5f),
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            !cameraOn -> "Camera Off"
                            frontCamera -> "You • Front"
                            else -> "You • Back"
                        },
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(if (isVideo) 20.dp else 28.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (isVideo) Modifier.fillMaxWidth() else Modifier,
            ) {
                Column(
                    horizontalAlignment = if (isVideo) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = if (isVideo) "HD ${strings.videoCall} Call" else "${strings.voiceCall} Call",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = session.peerName,
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = if (isVideo) TextAlign.Start else TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (elapsedSeconds < 2L) strings.calling else formatDuration(elapsedSeconds),
                        color = Color.White.copy(alpha = 0.85f),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            // Remote feed stage / avatar
            Box(contentAlignment = Alignment.Center) {
                if (isVideo) {
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    )
                }
                KuzAvatar(
                    name = session.peerName,
                    colorLong = session.peerAvatarColor,
                    size = 132.dp,
                )
            }

            Spacer(Modifier.height(20.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.12f),
            ) {
                Text(
                    text = strings.localCallNote,
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.weight(1f))

            // Controls dock
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = Color(0xFF1F2C34).copy(alpha = 0.94f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { muted = !muted },
                        shape = CircleShape,
                        color = if (muted) Color.White else Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(52.dp).testTag("call_mute_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "Mute",
                                tint = if (muted) Color.Black else Color.White,
                            )
                        }
                    }

                    if (isVideo) {
                        Surface(
                            onClick = { cameraOn = !cameraOn },
                            shape = CircleShape,
                            color = if (!cameraOn) Color.White else Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(52.dp).testTag("call_camera_toggle"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (cameraOn) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                    contentDescription = "Camera",
                                    tint = if (!cameraOn) Color.Black else Color.White,
                                )
                            }
                        }

                        Surface(
                            onClick = { frontCamera = !frontCamera },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier.size(52.dp).testTag("call_flip_camera_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Cameraswitch,
                                    contentDescription = strings.flipCamera,
                                    tint = Color.White,
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { speakerOn = !speakerOn },
                        shape = CircleShape,
                        color = if (speakerOn) Color.White else Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.size(52.dp).testTag("call_speaker_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.VolumeUp,
                                contentDescription = "Speaker",
                                tint = if (speakerOn) Color.Black else Color.White,
                            )
                        }
                    }

                    Surface(
                        onClick = { onEndCall(elapsedSeconds) },
                        shape = CircleShape,
                        color = Color(0xFFE53935),
                        modifier = Modifier.size(56.dp).testTag("end_call_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = strings.callEnded,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
