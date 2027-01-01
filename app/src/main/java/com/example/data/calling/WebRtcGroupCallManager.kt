package com.example.data.calling

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.example.R
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.UUID

data class GroupCallPeerState(
    val uid: String,
    val connected: Boolean = false,
    val hasVideo: Boolean = false,
)

data class GroupCallUiState(
    val joinedUids: List<String> = emptyList(),
    val peers: Map<String, GroupCallPeerState> = emptyMap(),
    val hasLocalVideo: Boolean = false,
    val isEnded: Boolean = false,
    val error: String? = null,
)

/**
 * Full-mesh multi-participant WebRTC call manager (up to 6-8 peers).
 * Shares a single EglBase, PeerConnectionFactory, local AudioTrack, and local VideoTrack
 * across all peer connections so camera and mic are captured only once.
 *
 * Deterministic offerer rule to avoid SDP glare:
 * for any pair (A, B) both in joinedUids, the lexicographically larger UID creates the offer.
 */
class WebRtcGroupCallManager(
    context: Context,
    private val callId: String,
    private val currentUserId: String,
    private val hostId: String,
    private val initialParticipants: List<String>,
    private val isVideoCall: Boolean,
    private val hasCameraPermission: Boolean,
    private val hasMicPermission: Boolean,
) {
    private val appContext = context.applicationContext
    private val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase = EglBase.create()

    private val _state = MutableStateFlow(GroupCallUiState())
    val state: StateFlow<GroupCallUiState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private var localRenderer: SurfaceViewRenderer? = null
    private val remoteRenderers = mutableMapOf<String, SurfaceViewRenderer>()
    private val remoteVideoTracks = mutableMapOf<String, VideoTrack>()

    private val peerConnections = mutableMapOf<String, PeerConnection>()
    private val remoteDescSet = mutableSetOf<String>()
    private val offerSentTo = mutableSetOf<String>()
    private val answerSentTo = mutableSetOf<String>()
    private val pendingIce = mutableMapOf<String, MutableList<IceCandidate>>()

    private var participantUids: List<String> = initialParticipants
    private var sessionListener: ListenerRegistration? = null
    private var signalListener: ListenerRegistration? = null
    private var started = false
    private var released = false

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
    )

    fun attachLocalRenderer(renderer: SurfaceViewRenderer?) {
        if (released) return
        val prev = localRenderer
        if (prev != null && prev !== renderer) {
            try { localVideoTrack?.removeSink(prev) } catch (_: Exception) {}
        }
        localRenderer = renderer
        if (renderer != null) {
            try { localVideoTrack?.addSink(renderer) } catch (_: Exception) {}
        }
    }

    fun attachRemoteRenderer(peerUid: String, renderer: SurfaceViewRenderer?) {
        if (released) return
        val prev = remoteRenderers[peerUid]
        val track = remoteVideoTracks[peerUid]
        if (prev != null && prev !== renderer && track != null) {
            try { track.removeSink(prev) } catch (_: Exception) {}
        }
        if (renderer == null) {
            remoteRenderers.remove(peerUid)
        } else {
            remoteRenderers[peerUid] = renderer
            if (track != null) {
                try { track.addSink(renderer) } catch (_: Exception) {}
            }
        }
    }

    fun start() {
        if (started || released) return
        started = true
        try {
            configureAudio(speakerOn = isVideoCall)
            initFactory()
            setupLocalMedia()
            joinInFirestore()
            listenToSession()
            listenToSignals()
        } catch (e: Exception) {
            Log.e("GroupWebRtc", "Failed to start group call", e)
            _state.value = _state.value.copy(error = e.localizedMessage ?: "Failed to start group call")
        }
    }

    private fun configureAudio(speakerOn: Boolean) {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        } catch (_: Exception) {}
    }

    private fun initFactory() {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(appContext)
                .setEnableInternalTracer(false)
                .createInitializationOptions()
        )
        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)
        factory = PeerConnectionFactory.builder()
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()
    }

    private fun setupLocalMedia() {
        val pcf = factory ?: return
        if (hasMicPermission) {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            localAudioSource = pcf.createAudioSource(audioConstraints)
            localAudioTrack = pcf.createAudioTrack("kuz_grp_audio", localAudioSource).apply {
                setEnabled(true)
            }
        }

        if (isVideoCall && hasCameraPermission) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                surfaceTextureHelper = SurfaceTextureHelper.create("KuzGroupCapture", eglBase.eglBaseContext)
                localVideoSource = pcf.createVideoSource(capturer.isScreencast)
                capturer.initialize(surfaceTextureHelper, appContext, localVideoSource?.capturerObserver)
                try {
                    capturer.startCapture(480, 360, 20)
                    localVideoTrack = pcf.createVideoTrack("kuz_grp_video", localVideoSource).apply {
                        setEnabled(true)
                    }
                    localRenderer?.let { localVideoTrack?.addSink(it) }
                    _state.value = _state.value.copy(hasLocalVideo = true)
                } catch (e: Exception) {
                    Log.w("GroupWebRtc", "Camera capture error: ${e.message}")
                }
            }
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(true)
        }
        val names = enumerator.deviceNames
        for (name in names) {
            if (enumerator.isFrontFacing(name)) return enumerator.createCapturer(name, null)
        }
        for (name in names) {
            if (!enumerator.isFrontFacing(name)) return enumerator.createCapturer(name, null)
        }
        return null
    }

    private fun joinInFirestore() {
        db.collection("groupCalls").document(callId).update(
            mapOf(
                "joinedUids" to FieldValue.arrayUnion(currentUserId),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
    }

    private fun listenToSession() {
        sessionListener = db.collection("groupCalls").document(callId)
            .addSnapshotListener { snap, error ->
                if (released || error != null || snap == null || !snap.exists()) return@addSnapshotListener
                val status = snap.getString("status") ?: "active"
                if (status == "ended") {
                    _state.value = _state.value.copy(isEnded = true)
                    return@addSnapshotListener
                }
                @Suppress("UNCHECKED_CAST")
                val participants = (snap.get("participantUids") as? List<String>).orEmpty()
                if (participants.isNotEmpty()) participantUids = participants

                @Suppress("UNCHECKED_CAST")
                val joined = (snap.get("joinedUids") as? List<String>).orEmpty()
                _state.value = _state.value.copy(joinedUids = joined)

                val remoteJoined = joined.filter { it != currentUserId }.toSet()

                // Close connections for peers who left
                val toRemove = peerConnections.keys.filterNot { it in remoteJoined }
                toRemove.forEach { cleanupPeer(it) }

                // Create connections for newly joined peers
                for (peerUid in remoteJoined) {
                    if (peerUid !in peerConnections) {
                        val pc = getOrCreatePeerConnection(peerUid)
                        if (pc != null && currentUserId > peerUid && offerSentTo.add(peerUid)) {
                            createAndSendOffer(peerUid, pc)
                        }
                    }
                }
            }
    }

    private fun listenToSignals() {
        signalListener = db.collection("groupCalls").document(callId)
            .collection("signals")
            .whereArrayContains("participantUids", currentUserId)
            .addSnapshotListener { snap, error ->
                if (released || error != null || snap == null) return@addSnapshotListener
                for (change in snap.documentChanges) {
                    if (change.type != DocumentChange.Type.ADDED) continue
                    val doc = change.document
                    val toUid = doc.getString("toUid") ?: continue
                    val fromUid = doc.getString("fromUid") ?: continue
                    if (toUid != currentUserId || fromUid == currentUserId) continue
                    val type = doc.getString("signalType") ?: continue
                    val sdp = doc.getString("sdp") ?: continue

                    val pc = getOrCreatePeerConnection(fromUid) ?: continue
                    when (type) {
                        "offer" -> {
                            val desc = SessionDescription(SessionDescription.Type.OFFER, sdp)
                            pc.setRemoteDescription(GroupSdpObserver("remoteOffer_$fromUid") {
                                remoteDescSet.add(fromUid)
                                flushIce(fromUid, pc)
                                if (answerSentTo.add(fromUid)) {
                                    createAndSendAnswer(fromUid, pc)
                                }
                            }, desc)
                        }
                        "answer" -> {
                            if (fromUid !in remoteDescSet) {
                                val desc = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                                pc.setRemoteDescription(GroupSdpObserver("remoteAnswer_$fromUid") {
                                    remoteDescSet.add(fromUid)
                                    flushIce(fromUid, pc)
                                }, desc)
                            }
                        }
                        "candidate" -> {
                            val mid = doc.getString("sdpMid") ?: "0"
                            val idx = (doc.getLong("sdpMLineIndex") ?: 0L).toInt()
                            val cand = IceCandidate(mid, idx, sdp)
                            if (fromUid in remoteDescSet) {
                                pc.addIceCandidate(cand)
                            } else {
                                pendingIce.getOrPut(fromUid) { mutableListOf() }.add(cand)
                            }
                        }
                    }
                }
            }
    }

    private fun getOrCreatePeerConnection(peerUid: String): PeerConnection? {
        peerConnections[peerUid]?.let { return it }
        val pcf = factory ?: return null
        val config = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = pcf.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceCandidate(cand: IceCandidate?) {
                if (cand == null || released) return
                sendSignal(
                    toUid = peerUid,
                    type = "candidate",
                    sdp = cand.sdp,
                    sdpMid = cand.sdpMid ?: "0",
                    sdpMLineIndex = cand.sdpMLineIndex,
                )
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack && !released) {
                    handleRemoteVideo(peerUid, track)
                }
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack && !released) {
                    handleRemoteVideo(peerUid, track)
                }
            }

            override fun onAddStream(stream: MediaStream?) {
                val vTrack = stream?.videoTracks?.firstOrNull()
                if (vTrack != null && !released) {
                    handleRemoteVideo(peerUid, vTrack)
                }
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                if (released) return
                val isConn = newState == PeerConnection.IceConnectionState.CONNECTED ||
                    newState == PeerConnection.IceConnectionState.COMPLETED
                updatePeerState(peerUid) { it.copy(connected = isConn) }
            }

            override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
            override fun onRemoveStream(p0: MediaStream?) = Unit
            override fun onDataChannel(p0: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
        }) ?: return null

        val streamIds = listOf("kuz_grp_stream_$currentUserId")
        localAudioTrack?.let { pc.addTrack(it, streamIds) }
        localVideoTrack?.let { pc.addTrack(it, streamIds) }

        peerConnections[peerUid] = pc
        updatePeerState(peerUid) { it }
        return pc
    }

    private fun handleRemoteVideo(peerUid: String, track: VideoTrack) {
        remoteVideoTracks[peerUid] = track
        track.setEnabled(true)
        remoteRenderers[peerUid]?.let {
            try { track.addSink(it) } catch (_: Exception) {}
        }
        updatePeerState(peerUid) { it.copy(hasVideo = true) }
    }

    private fun updatePeerState(uid: String, transform: (GroupCallPeerState) -> GroupCallPeerState) {
        val currentMap = _state.value.peers.toMutableMap()
        val prev = currentMap[uid] ?: GroupCallPeerState(uid = uid)
        currentMap[uid] = transform(prev)
        _state.value = _state.value.copy(peers = currentMap)
    }

    private fun flushIce(peerUid: String, pc: PeerConnection) {
        pendingIce.remove(peerUid)?.forEach { pc.addIceCandidate(it) }
    }

    private fun createAndSendOffer(peerUid: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null || released) return
                pc.setLocalDescription(GroupSdpObserver("localOffer_$peerUid"), sdp)
                sendSignal(peerUid, "offer", sdp.description)
            }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) { Log.w("GroupWebRtc", "Offer fail: $err") }
            override fun onSetFailure(err: String?) = Unit
        }, constraints)
    }

    private fun createAndSendAnswer(peerUid: String, pc: PeerConnection) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        pc.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null || released) return
                pc.setLocalDescription(GroupSdpObserver("localAnswer_$peerUid"), sdp)
                sendSignal(peerUid, "answer", sdp.description)
            }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) { Log.w("GroupWebRtc", "Answer fail: $err") }
            override fun onSetFailure(err: String?) = Unit
        }, constraints)
    }

    private fun sendSignal(
        toUid: String,
        type: String,
        sdp: String,
        sdpMid: String? = null,
        sdpMLineIndex: Int? = null,
    ) {
        val payload = buildMap<String, Any> {
            put("participantUids", participantUids)
            put("fromUid", currentUserId)
            put("toUid", toUid)
            put("signalType", type)
            put("sdp", sdp.take(30000))
            if (sdpMid != null) put("sdpMid", sdpMid.take(64))
            if (sdpMLineIndex != null) put("sdpMLineIndex", sdpMLineIndex.coerceIn(0, 32))
            put("createdAt", FieldValue.serverTimestamp())
        }
        db.collection("groupCalls").document(callId)
            .collection("signals").document("s_${UUID.randomUUID().toString().take(12)}")
            .set(payload)
            .addOnFailureListener { Log.w("GroupWebRtc", "Signal send fail: ${it.message}") }
    }

    private fun cleanupPeer(peerUid: String) {
        val track = remoteVideoTracks.remove(peerUid)
        val renderer = remoteRenderers[peerUid]
        if (track != null && renderer != null) {
            try { track.removeSink(renderer) } catch (_: Exception) {}
        }
        try {
            peerConnections.remove(peerUid)?.apply {
                close()
                dispose()
            }
        } catch (_: Exception) {}
        remoteDescSet.remove(peerUid)
        offerSentTo.remove(peerUid)
        answerSentTo.remove(peerUid)
        pendingIce.remove(peerUid)
        val map = _state.value.peers.toMutableMap()
        map.remove(peerUid)
        _state.value = _state.value.copy(peers = map)
    }

    fun setMuted(muted: Boolean) {
        localAudioTrack?.setEnabled(!muted)
    }

    fun setCameraEnabled(enabled: Boolean) {
        localVideoTrack?.setEnabled(enabled)
    }

    fun setSpeakerOn(speakerOn: Boolean) {
        try {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        } catch (_: Exception) {}
    }

    fun switchCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun leaveCall() {
        val docRef = db.collection("groupCalls").document(callId)
        val remaining = _state.value.joinedUids.filterNot { it == currentUserId }
        if (currentUserId == hostId || remaining.isEmpty()) {
            docRef.update(
                mapOf(
                    "joinedUids" to remaining,
                    "status" to "ended",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        } else {
            docRef.update(
                mapOf(
                    "joinedUids" to FieldValue.arrayRemove(currentUserId),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        release()
    }

    fun release() {
        if (released) return
        released = true
        sessionListener?.remove()
        signalListener?.remove()
        sessionListener = null
        signalListener = null

        try {
            val lr = localRenderer
            if (lr != null) localVideoTrack?.removeSink(lr)
        } catch (_: Exception) {}

        peerConnections.keys.toList().forEach { cleanupPeer(it) }

        try { videoCapturer?.stopCapture() } catch (_: Exception) {}
        try { videoCapturer?.dispose() } catch (_: Exception) {}
        videoCapturer = null

        try { localVideoTrack?.dispose() } catch (_: Exception) {}
        try { localAudioTrack?.dispose() } catch (_: Exception) {}
        try { localVideoSource?.dispose() } catch (_: Exception) {}
        try { localAudioSource?.dispose() } catch (_: Exception) {}
        try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
        try { factory?.dispose() } catch (_: Exception) {}
        try { eglBase.release() } catch (_: Exception) {}
        try { audioManager.mode = AudioManager.MODE_NORMAL } catch (_: Exception) {}
    }
}

private class GroupSdpObserver(
    private val tag: String,
    private val onSetDone: (() -> Unit)? = null,
) : SdpObserver {
    override fun onCreateSuccess(p0: SessionDescription?) = Unit
    override fun onSetSuccess() { onSetDone?.invoke() }
    override fun onCreateFailure(err: String?) { Log.w("GroupWebRtc", "$tag create fail: $err") }
    override fun onSetFailure(err: String?) { Log.w("GroupWebRtc", "$tag set fail: $err") }
}
