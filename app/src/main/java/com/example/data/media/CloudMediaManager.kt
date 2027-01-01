package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class UploadedCloudMedia(
    val kuzUri: String,
    val mediaId: String,
    val totalBytes: Int,
    val sizeLabel: String,
)

/**
 * Real cross-device cloud media storage backed by chunked Firestore documents
 * (`/media/{mediaId}` + `/media/{mediaId}/chunks/{index}`), because Firebase Storage
 * is not provisioned in this environment.
 *
 * Limits:
 *  - Raw chunk size: 480 KB (~640 KB Base64, comfortably below Firestore's 1 MiB doc limit)
 *  - Max video / media upload: 8 MB (~17 chunks)
 *  - Photos are automatically compressed to <= 1080px JPEG @ 75% quality (~120–350 KB)
 *  - Downloads are cached persistently on disk under cacheDir/kuz_media/
 */
object CloudMediaManager {
    const val SCHEME = "kuzmedia://"
    private const val CHUNK_BYTES = 480 * 1024
    const val MAX_UPLOAD_BYTES = 8 * 1024 * 1024
    private const val MAX_IMAGE_DIMENSION = 1080

    fun isCloudUri(uri: String?): Boolean = !uri.isNullOrBlank() && uri.startsWith(SCHEME)

    fun extractMediaId(uri: String): String = uri.removePrefix(SCHEME).substringBefore("?").trim()

    private fun getDb(context: Context): FirebaseFirestore =
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.cacheDir, "kuz_media").apply { mkdirs() }

    fun formatSize(bytes: Int): String = when {
        bytes >= 1024 * 1024 -> String.format("%.1f MB", bytes / (1024f * 1024f))
        bytes >= 1024 -> "${bytes / 1024} KB"
        else -> "$bytes B"
    }

    suspend fun uploadBytes(
        context: Context,
        bytes: ByteArray,
        mediaType: String,
        mimeType: String,
        fileName: String,
        durationMs: Int = 0,
        onProgress: ((Float) -> Unit)? = null,
    ): Result<UploadedCloudMedia> = withContext(Dispatchers.IO) {
        try {
            val uid = Firebase.auth.currentUser?.uid
                ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Selected file is empty."))
            }
            if (bytes.size > MAX_UPLOAD_BYTES) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "File is too large (${formatSize(bytes.size)}). Max allowed size is 8 MB."
                    )
                )
            }

            val db = getDb(context)
            val mediaId = "m_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val chunkCount = (bytes.size + CHUNK_BYTES - 1) / CHUNK_BYTES
            val safeName = fileName.take(140).ifBlank { "$mediaType.bin" }

            // Cache immediately for sender so playback is instant
            val ext = extensionFor(mediaType, mimeType)
            val cached = File(cacheDir(context), "$mediaId.$ext")
            FileOutputStream(cached).use { it.write(bytes) }

            val meta = buildMap<String, Any> {
                put("ownerId", uid)
                put("mediaType", mediaType)
                put("mimeType", mimeType.take(80))
                put("fileName", safeName)
                put("chunkCount", chunkCount)
                put("totalBytes", bytes.size)
                if (durationMs > 0) put("durationMs", durationMs.coerceAtMost(600_000))
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("media").document(mediaId).set(meta).await()

            for (i in 0 until chunkCount) {
                val start = i * CHUNK_BYTES
                val end = minOf(bytes.size, start + CHUNK_BYTES)
                val slice = bytes.copyOfRange(start, end)
                val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
                db.collection("media").document(mediaId)
                    .collection("chunks").document(i.toString())
                    .set(
                        mapOf(
                            "ownerId" to uid,
                            "index" to i,
                            "data" to b64,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                onProgress?.invoke((i + 1).toFloat() / chunkCount.toFloat())
            }

            Result.success(
                UploadedCloudMedia(
                    kuzUri = "$SCHEME$mediaId",
                    mediaId = mediaId,
                    totalBytes = bytes.size,
                    sizeLabel = formatSize(bytes.size),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CloudMedia", "Upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun uploadVoiceNote(
        context: Context,
        filePath: String,
        fileName: String,
        durationSeconds: Long,
    ): Result<UploadedCloudMedia> = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) {
            return@withContext Result.failure(IllegalArgumentException("Voice note file missing."))
        }
        val bytes = file.readBytes()
        uploadBytes(
            context = context,
            bytes = bytes,
            mediaType = "voice",
            mimeType = "audio/mp4",
            fileName = fileName,
            durationMs = (durationSeconds * 1000L).toInt(),
        )
    }

    suspend fun uploadPhoto(
        context: Context,
        uri: Uri,
        onProgress: ((Float) -> Unit)? = null,
    ): Result<UploadedCloudMedia> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected photo."))
            val compressed = compressImage(rawBytes)
            uploadBytes(
                context = context,
                bytes = compressed,
                mediaType = "image",
                mimeType = "image/jpeg",
                fileName = "photo_${System.currentTimeMillis()}.jpg",
                onProgress = onProgress,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CloudMedia", "Photo upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun uploadVideo(
        context: Context,
        uri: Uri,
        onProgress: ((Float) -> Unit)? = null,
    ): Result<UploadedCloudMedia> = withContext(Dispatchers.IO) {
        try {
            val mime = context.contentResolver.getType(uri) ?: "video/mp4"
            val output = ByteArrayOutputStream()
            var total = 0
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_UPLOAD_BYTES) {
                        return@withContext Result.failure(
                            IllegalArgumentException(
                                "Video is larger than 8 MB. Please trim or pick a smaller clip."
                            )
                        )
                    }
                    output.write(buf, 0, read)
                }
            } ?: return@withContext Result.failure(IllegalArgumentException("Could not open selected video."))

            uploadBytes(
                context = context,
                bytes = output.toByteArray(),
                mediaType = "video",
                mimeType = mime,
                fileName = "video_${System.currentTimeMillis()}.mp4",
                onProgress = onProgress,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CloudMedia", "Video upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Resolves a `kuzmedia://` URI to a cached local File (downloading chunks if needed).
     */
    suspend fun resolveToLocalFile(
        context: Context,
        uriString: String,
        expectedMediaType: String = "video",
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            if (!isCloudUri(uriString)) {
                val f = File(uriString)
                return@withContext if (f.exists()) Result.success(f)
                else Result.failure(IllegalStateException("Local media unavailable on this device."))
            }

            val mediaId = extractMediaId(uriString)
            val dir = cacheDir(context)
            // Fast path: check existing cached file with any known extension
            listOf("mp4", "m4a", "jpg", "bin").forEach { ext ->
                val existing = File(dir, "$mediaId.$ext")
                if (existing.exists() && existing.length() > 0L) {
                    return@withContext Result.success(existing)
                }
            }

            val db = getDb(context)
            val metaSnap = db.collection("media").document(mediaId).get().await()
            if (!metaSnap.exists()) {
                return@withContext Result.failure(IllegalStateException("Media not found or deleted."))
            }
            val mediaType = metaSnap.getString("mediaType") ?: expectedMediaType
            val mimeType = metaSnap.getString("mimeType") ?: ""
            val chunkCount = (metaSnap.getLong("chunkCount") ?: 0L).toInt()
            if (chunkCount <= 0) {
                return@withContext Result.failure(IllegalStateException("Media has no data."))
            }

            val ext = extensionFor(mediaType, mimeType)
            val target = File(dir, "$mediaId.$ext")
            val temp = File(dir, "$mediaId.$ext.tmp")

            val chunksSnap = db.collection("media").document(mediaId)
                .collection("chunks")
                .orderBy("index")
                .get()
                .await()

            val ordered = chunksSnap.documents.sortedBy { (it.getLong("index") ?: 0L).toInt() }
            if (ordered.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Media chunks missing."))
            }

            FileOutputStream(temp).use { fos ->
                for (doc in ordered) {
                    val b64 = doc.getString("data") ?: continue
                    val chunkBytes = Base64.decode(b64, Base64.NO_WRAP)
                    fos.write(chunkBytes)
                }
            }
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            Result.success(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("CloudMedia", "Download failed for $uriString: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun compressImage(raw: ByteArray): ByteArray {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (maxSide / sample > MAX_IMAGE_DIMENSION * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
            ?: return raw

        val scaled = if (max(decoded.width, decoded.height) > MAX_IMAGE_DIMENSION) {
            val scale = MAX_IMAGE_DIMENSION.toFloat() / max(decoded.width, decoded.height).toFloat()
            val nw = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val nh = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
        var bytes = out.toByteArray()
        if (bytes.size > 440 * 1024) {
            out.reset()
            scaled.compress(Bitmap.CompressFormat.JPEG, 55, out)
            bytes = out.toByteArray()
        }
        scaled.recycle()
        return bytes
    }

    private fun extensionFor(mediaType: String, mimeType: String): String = when {
        mediaType == "voice" || mimeType.startsWith("audio/") -> "m4a"
        mediaType == "image" || mimeType.startsWith("image/") -> "jpg"
        mediaType == "video" || mimeType.startsWith("video/") -> "mp4"
        else -> "bin"
    }
}
