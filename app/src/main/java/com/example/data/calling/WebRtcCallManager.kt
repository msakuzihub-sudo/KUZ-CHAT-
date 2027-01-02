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
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.UUID

data class WebRtcCallState(
    val statusText: String = "Connecting...",
    val isConnected: Boolean = false,
    val isEnded: Boolean = false,
    val hasRemoteVideo: Boolean = false,
    val hasLocalVideo: Boolean = false,
    val error: String? = null,
)

class WebRtcCallManager(
    context: Context,
    private val callId: String,
    private val currentUserId: String,
    private val callerId: String,
    private val calleeId: String,
    private val isOutgoing: Boolean,
    private val isVideoCall: Boolean,
    private val hasCameraPermission: Boolean,
    private val hasMicPermission: Boolean,
) {
    private val appContext = context.applicationContext
    private val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    val eglBase: EglBase = EglBase.create()

    private val _state = MutableStateFlow(
        WebRtcCallState(statusText = if (isOutgoing) "Ringing..." else "Connecting...")
    )
    val state: StateFlow<WebRtcCallState> = _state.asStateFlow()

    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var localAudioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var localVideoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private var remoteRenderer: SurfaceViewRenderer? = null

    private var sessionListener: ListenerRegistration? = null
    private var remoteCandidateListener: ListenerRegistration? = null
    private var remoteDescSet = false
    private val pendingIceCandidates = mutableListOf<IceCandidate>()
    private var started = false
    private var released = false
    private var answerSent = false
    private var offerHandled = false

    private val iceServers = listOf(
        PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
        PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
    )

    fun attachRenderers(local: SurfaceViewRenderer?, remote: SurfaceViewRenderer?) {
        if (released) return
        if (localRenderer !== local) {
            localRenderer?.let { try { localVideoTrack?.removeSink(it) } catch (_: Exception) {} }
            localRenderer = local
            local?.let { try { localVideoTrack?.addSink(it) } catch (_: Exception) {} }
        }
        if (remoteRenderer !== remote) {
            remoteRenderer?.let { try { remoteVideoTrack?.removeSink(it) } catch (_: Exception) {} }
            remoteRenderer = remote
            remote?.let { try { remoteVideoTrack?.addSink(it) } catch (_: Exception) {} }
        }
    }

    fun start() {
        if (started || released) return
        started = true
        try {
            configureAudio(speakerOn = isVideoCall)
            initFactoryAndPeerConnection()
            setupLocalMedia()
            listenToSignaling()
            if (isOutgoing) {
                createAndSendOffer()
            }
        } catch (e: Exception) {
            Log.e("WebRtcCall", "Failed to start call: ${e.message}", e)
            _state.value = _state.value.copy(
                statusText = "Call setup failed",
                error = e.localizedMessage ?: "Unable to start call",
            )
        }
    }

    private fun configureAudio(speakerOn: Boolean) {
        try {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        } catch (e: Exception) {
            Log.w("WebRtcCall", "Audio routing warning: ${e.message}")
        }
    }

    private fun initFactoryAndPeerConnection() {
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

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        peerConnection = factory?.createPeerConnection(rtcConfig, object : PeerConnection.Observer {
            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate == null || released) return
                val targetSub = if (isOutgoing) "callerCandidates" else "calleeCandidates"
                val candDoc = mapOf(
                    "callerId" to callerId,
                    "calleeId" to calleeId,
                    "senderId" to currentUserId,
                    "sdpMid" to (candidate.sdpMid ?: "0").take(64),
                    "sdpMLineIndex" to candidate.sdpMLineIndex.coerceIn(0, 32),
                    "sdp" to candidate.sdp.take(2000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                db.collection("callSessions").document(callId)
                    .collection(targetSub).document("c_${UUID.randomUUID().toString().take(10)}")
                    .set(candDoc)
                    .addOnFailureListener { Log.w("WebRtcCall", "ICE write failed: ${it.message}") }
            }

            override fun onTrack(transceiver: org.webrtc.RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack && !released) {
                    remoteVideoTrack = track
                    track.setEnabled(true)
                    remoteRenderer?.let { track.addSink(it) }
                    _state.value = _state.value.copy(hasRemoteVideo = true)
                }
            }

            override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                if (released) return
                when (newState) {
                    PeerConnection.IceConnectionState.CONNECTED,
                    PeerConnection.IceConnectionState.COMPLETED -> {
                        _state.value = _state.value.copy(isConnected = true, statusText = "Connected")
                    }
                    PeerConnection.IceConnectionState.DISCONNECTED -> {
                        _state.value = _state.value.copy(statusText = "Reconnecting...")
                    }
                    PeerConnection.IceConnectionState.FAILED -> {
                        _state.value = _state.value.copy(
                            statusText = "Connection failed",
                            error = "Network blocked direct peer connection.",
                        )
                    }
                    PeerConnection.IceConnectionState.CLOSED -> {
                        _state.value = _state.value.copy(isEnded = true, statusText = "Call ended")
                    }
                    else -> Unit
                }
            }

            override fun onSignalingChange(p0: PeerConnection.SignalingState?) = Unit
            override fun onIceConnectionReceivingChange(p0: Boolean) = Unit
            override fun onIceGatheringChange(p0: PeerConnection.IceGatheringState?) = Unit
            override fun onIceCandidatesRemoved(p0: Array<out IceCandidate>?) = Unit
            override fun onAddStream(stream: MediaStream?) {
                val vTrack = stream?.videoTracks?.firstOrNull()
                if (vTrack != null && !released) {
                    remoteVideoTrack = vTrack
                    remoteRenderer?.let { vTrack.addSink(it) }
                    _state.value = _state.value.copy(hasRemoteVideo = true)
                }
            }
            override fun onRemoveStream(p0: MediaStream?) = Unit
            override fun onDataChannel(p0: DataChannel?) = Unit
            override fun onRenegotiationNeeded() = Unit
            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack && !released) {
                    remoteVideoTrack = track
                    remoteRenderer?.let { track.addSink(it) }
                    _state.value = _state.value.copy(hasRemoteVideo = true)
                }
            }
        })
    }

    private fun setupLocalMedia() {
        val pcf = factory ?: return
        val pc = peerConnection ?: return
        val streamIds = listOf("kuz_stream")

        if (hasMicPermission) {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            localAudioSource = pcf.createAudioSource(audioConstraints)
            localAudioTrack = pcf.createAudioTrack("kuz_audio_0", localAudioSource).apply {
                setEnabled(true)
            }
            pc.addTrack(localAudioTrack, streamIds)
        }

        if (isVideoCall && hasCameraPermission) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                videoCapturer = capturer
                surfaceTextureHelper = SurfaceTextureHelper.create("KuzCaptureThread", eglBase.eglBaseContext)
                localVideoSource = pcf.createVideoSource(capturer.isScreencast)
                capturer.initialize(surfaceTextureHelper, appContext, localVideoSource?.capturerObserver)
                try {
                    capturer.startCapture(640, 480, 24)
                    localVideoTrack = pcf.createVideoTrack("kuz_video_0", localVideoSource).apply {
                        setEnabled(true)
                    }
                    localRenderer?.let { localVideoTrack?.addSink(it) }
                    pc.addTrack(localVideoTrack, streamIds)
                    _state.value = _state.value.copy(hasLocalVideo = true)
                } catch (e: Exception) {
                    Log.w("WebRtcCall", "Camera capture failed: ${e.message}")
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
        val deviceNames = enumerator.deviceNames
        // Prefer front camera first
        for (name in deviceNames) {
            if (enumerator.isFrontFacing(name)) {
                return enumerator.createCapturer(name, null)
            }
        }
        for (name in deviceNames) {
            if (!enumerator.isFrontFacing(name)) {
                return enumerator.createCapturer(name, null)
            }
        }
        return null
    }

    private fun listenToSignaling() {
        val callDocRef = db.collection("callSessions").document(callId)

        sessionListener = callDocRef.addSnapshotListener { snap, error ->
            if (released || error != null || snap == null || !snap.exists()) return@addSnapshotListener
            val status = snap.getString("status") ?: return@addSnapshotListener

            if (status == "ended" || status == "declined" || status == "missed") {
                _state.value = _state.value.copy(
                    isEnded = true,
                    statusText = when (status) {
                        "declined" -> "Call declined"
                        "missed" -> "No answer"
                        else -> "Call ended"
                    },
                )
                return@addSnapshotListener
            }

            if (isOutgoing) {
                val answerSdp = snap.getString("answerSdp")
                val answerType = snap.getString("answerType")
                if (!answerSdp.isNullOrBlank() && !answerType.isNullOrBlank() && !remoteDescSet) {
                    val desc = SessionDescription(SessionDescription.Type.fromCanonicalForm(answerType), answerSdp)
                    peerConnection?.setRemoteDescription(SimpleSdpObserver("setRemoteAnswer") {
                        remoteDescSet = true
                        flushIceCandidates()
                    }, desc)
                    _state.value = _state.value.copy(statusText = "Connecting...")
                }
            } else {
                val offerSdp = snap.getString("offerSdp")
                val offerType = snap.getString("offerType")
                if (!offerSdp.isNullOrBlank() && !offerType.isNullOrBlank() && !offerHandled) {
                    offerHandled = true
                    val desc = SessionDescription(SessionDescription.Type.fromCanonicalForm(offerType), offerSdp)
                    peerConnection?.setRemoteDescription(SimpleSdpObserver("setRemoteOffer") {
                        remoteDescSet = true
                        flushIceCandidates()
                        createAndSendAnswer()
                    }, desc)
                }
            }
        }

        val remoteCandSub = if (isOutgoing) "calleeCandidates" else "callerCandidates"
        val authFilterField = if (isOutgoing) "callerId" else "calleeId"
        remoteCandidateListener = callDocRef.collection(remoteCandSub)
            .whereEqualTo(authFilterField, currentUserId)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.w("WebRtcCall", "Remote ICE listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (released || snap == null) return@addSnapshotListener
                for (change in snap.documentChanges) {
                    if (change.type == DocumentChange.Type.ADDED) {
                        val doc = change.document
                        val sdp = doc.getString("sdp") ?: continue
                        val mid = doc.getString("sdpMid") ?: "0"
                        val lineIdx = (doc.getLong("sdpMLineIndex") ?: 0L).toInt()
                        val cand = IceCandidate(mid, lineIdx, sdp)
                        if (remoteDescSet) {
                            peerConnection?.addIceCandidate(cand)
                        } else {
                            pendingIceCandidates.add(cand)
                        }
                    }
                }
            }
    }

    private fun flushIceCandidates() {
        val pc = peerConnection ?: return
        pendingIceCandidates.forEach { pc.addIceCandidate(it) }
        pendingIceCandidates.clear()
    }

    private fun createAndSendOffer() {
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        pc.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null || released) return
                pc.setLocalDescription(SimpleSdpObserver("setLocalOffer"), sdp)
                db.collection("callSessions").document(callId).update(
                    mapOf(
                        "offerSdp" to sdp.description.take(30000),
                        "offerType" to sdp.type.canonicalForm(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) {
                Log.e("WebRtcCall", "Create offer failed: $err")
            }
            override fun onSetFailure(err: String?) = Unit
        }, constraints)
    }

    private fun createAndSendAnswer() {
        if (answerSent || released) return
        answerSent = true
        val pc = peerConnection ?: return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideoCall) "true" else "false"))
        }
        pc.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription?) {
                if (sdp == null || released) return
                pc.setLocalDescription(SimpleSdpObserver("setLocalAnswer"), sdp)
                db.collection("callSessions").document(callId).update(
                    mapOf(
                        "status" to "accepted",
                        "answerSdp" to sdp.description.take(30000),
                        "answerType" to sdp.type.canonicalForm(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            override fun onSetSuccess() = Unit
            override fun onCreateFailure(err: String?) {
                Log.e("WebRtcCall", "Create answer failed: $err")
            }
            override fun onSetFailure(err: String?) = Unit
        }, constraints)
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

    fun hangUp(status: String = "ended") {
        db.collection("callSessions").document(callId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        release()
    }

    fun release() {
        if (released) return
        released = true
        sessionListener?.remove()
        remoteCandidateListener?.remove()
        sessionListener = null
        remoteCandidateListener = null

        try { localRenderer?.let { localVideoTrack?.removeSink(it) } } catch (_: Exception) {}
        try { remoteRenderer?.let { remoteVideoTrack?.removeSink(it) } } catch (_: Exception) {}

        try { videoCapturer?.stopCapture() } catch (_: Exception) {}
        try { videoCapturer?.dispose() } catch (_: Exception) {}
        videoCapturer = null

        try { localVideoTrack?.dispose() } catch (_: Exception) {}
        try { localAudioTrack?.dispose() } catch (_: Exception) {}
        try { localVideoSource?.dispose() } catch (_: Exception) {}
        try { localAudioSource?.dispose() } catch (_: Exception) {}
        try { surfaceTextureHelper?.dispose() } catch (_: Exception) {}
        try { peerConnection?.close() } catch (_: Exception) {}
        try { peerConnection?.dispose() } catch (_: Exception) {}
        try { factory?.dispose() } catch (_: Exception) {}
        try { eglBase.release() } catch (_: Exception) {}
        try { audioManager.mode = AudioManager.MODE_NORMAL } catch (_: Exception) {}
    }
}

private class SimpleSdpObserver(
    private val tag: String,
    private val onSetDone: (() -> Unit)? = null,
) : SdpObserver {
    override fun onCreateSuccess(p0: SessionDescription?) = Unit
    override fun onSetSuccess() { onSetDone?.invoke() }
    override fun onCreateFailure(err: String?) { Log.w("WebRtcCall", "$tag create fail: $err") }
    override fun onSetFailure(err: String?) { Log.w("WebRtcCall", "$tag set fail: $err") }
}
