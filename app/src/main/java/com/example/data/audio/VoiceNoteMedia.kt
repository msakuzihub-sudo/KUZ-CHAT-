package com.example.data.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File

data class RecordedVoiceNote(
    val filePath: String,
    val fileName: String,
    val durationSeconds: Long,
)

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var currentFile: File? = null
    private var startedAtMs: Long = 0L

    fun startRecording(): Boolean {
        stopAndDiscard()
        return try {
            val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
            val file = File(dir, "vn_${System.currentTimeMillis()}.m4a")
            currentFile = file
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioEncodingBitRate(24000)
                setAudioSamplingRate(16000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = r
            startedAtMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Failed to start recording: ${e.message}", e)
            stopAndDiscard()
            false
        }
    }

    fun stopAndSave(): RecordedVoiceNote? {
        val r = recorder ?: return null
        val file = currentFile ?: return null
        val durationSec = ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(1L)
        return try {
            r.stop()
            r.release()
            recorder = null
            currentFile = null
            if (file.exists() && file.length() > 0L) {
                RecordedVoiceNote(
                    filePath = file.absolutePath,
                    fileName = file.name,
                    durationSeconds = durationSec,
                )
            } else null
        } catch (e: Exception) {
            Log.w("VoiceRecorder", "Failed to stop recording: ${e.message}", e)
            try { r.release() } catch (_: Exception) {}
            recorder = null
            currentFile = null
            if (file.exists()) file.delete()
            null
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.stop()
        } catch (_: Exception) {}
        try {
            recorder?.release()
        } catch (_: Exception) {}
        recorder = null
        currentFile?.let { if (it.exists()) it.delete() }
        currentFile = null
    }
}

class VoiceNotePlayer {
    private var mediaPlayer: MediaPlayer? = null
    private var currentPath: String? = null

    fun playOrToggle(path: String, onFinished: () -> Unit, onError: ((String) -> Unit)? = null): Boolean {
        if (currentPath == path && mediaPlayer?.isPlaying == true) {
            stop()
            return false
        }
        stop()
        val file = File(path)
        if (!file.exists()) {
            onError?.invoke("Audio file not found")
            return false
        }
        return try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stop()
                    onFinished()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onFinished()
                    onError?.invoke("Could not play voice note")
                    true
                }
                start()
            }
            mediaPlayer = mp
            currentPath = path
            true
        } catch (e: Exception) {
            Log.w("VoicePlayer", "Failed to play audio: ${e.message}", e)
            stop()
            onError?.invoke(e.localizedMessage ?: "Playback failed")
            false
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        currentPath = null
    }
}
