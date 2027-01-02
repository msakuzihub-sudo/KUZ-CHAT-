package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.BannedNumber
import com.example.data.model.CallLog
import com.example.data.model.CallSession
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
import com.example.data.model.Chat
import com.example.data.model.ChatMessage
import com.example.data.model.ChatPref
import com.example.data.model.GroupCallSession
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.model.StarredMessage
import com.example.data.model.StatusUpdate
import com.example.data.model.UserSettings
import com.example.data.model.VerificationRequest
import com.example.data.model.buildE164
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.ui.theme.AvatarPalette
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val chatsCount: Int,
    val messagesCount: Int,
    val contactsCount: Int,
    val restoredContacts: Int = 0,
    val skippedContacts: Int = 0,
)

class KuzChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun pickAvatarColor(seed: String): Long =
        AvatarPalette[abs(seed.hashCode()) % AvatarPalette.size]

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val ex = fsError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- BOOTSTRAP PROFILE ON SIGN-IN ---
    suspend fun ensureUserInitialized(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        return try {
            val publicRef = db.collection("users_public").document(uid)
            val publicSnap = publicRef.get().await()
            val safeName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Kuz User").take(80)
            val safePhoto = user.photoUrl?.toString()?.take(600)

            if (!publicSnap.exists()) {
                val payload = buildMap<String, Any> {
                    put("uid", uid)
                    put("displayName", safeName)
                    put("about", "Hey there! I am using Kuz Chat.")
                    if (!safePhoto.isNullOrBlank()) put("photoUrl", safePhoto)
                    put("avatarColor", pickAvatarColor(uid))
                    put("online", true)
                    put("lastSeenAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                publicRef.set(payload).await()
            } else {
                publicRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val safeEmail = user.email?.take(160)
                val settingsPayload = buildMap<String, Any> {
                    put("uid", uid)
                    if (!safeEmail.isNullOrBlank()) put("email", safeEmail)
                    put("language", "en")
                    put("themeMode", "system")
                    put("readReceipts", true)
                    put("lastSeenVisible", true)
                    put("notificationsEnabled", true)
                    put("chatWallpaperStyle", "classic")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                privateRef.set(settingsPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users_public/$uid")
            Result.failure(e)
        }
    }

    // --- REALTIME STREAMS ---
    fun observePublicProfiles(currentUserId: String): Flow<List<PublicProfile>> = flow {
        val path = "users_public"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { it.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeMySettings(currentUserId: String): Flow<UserSettings?> = flow {
        val path = "users/$currentUserId"
        emitAll(
            db.collection("users").document(currentUserId)
                .snapshots()
                .map { it.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(currentUserId, OperationType.GET, path)
        )
    }

    fun observeSavedContacts(currentUserId: String): Flow<List<SavedContact>> = flow {
        val path = "users/$currentUserId/contacts"
        emitAll(
            db.collection("users").document(currentUserId).collection("contacts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeMyChats(currentUserId: String): Flow<List<Chat>> = flow {
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeChatPrefs(currentUserId: String): Flow<List<ChatPref>> = flow {
        val path = "users/$currentUserId/chatPrefs"
        emitAll(
            db.collection("users").document(currentUserId).collection("chatPrefs")
                .snapshots()
                .map { it.toObjects(ChatPref::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeMessages(currentUserId: String, chatId: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeChatById(currentUserId: String, chatId: String): Flow<Chat?> = flow {
        val path = "chats/$chatId"
        emitAll(
            db.collection("chats").document(chatId)
                .snapshots()
                .map { it.toObject(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(currentUserId, OperationType.GET, path)
        )
    }

    fun observeChannels(currentUserId: String): Flow<List<Channel>> = flow {
        val path = "channels"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Channel::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastPostAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeChannelPosts(currentUserId: String, channelId: String): Flow<List<ChannelPost>> = flow {
        val path = "channels/$channelId/posts"
        emitAll(
            db.collection("channels").document(channelId).collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChannelPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeStatuses(currentUserId: String): Flow<List<StatusUpdate>> = flow {
        val path = "statuses"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeCalls(currentUserId: String): Flow<List<CallLog>> = flow {
        val path = "users/$currentUserId/calls"
        emitAll(
            db.collection("users").document(currentUserId).collection("calls")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeStarredMessages(currentUserId: String): Flow<List<StarredMessage>> = flow {
        val path = "users/$currentUserId/starred"
        emitAll(
            db.collection("users").document(currentUserId).collection("starred")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StarredMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeAnnouncements(currentUserId: String): Flow<List<Announcement>> = flow {
        val path = "announcements"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    // --- GLOBAL ANNOUNCEMENTS (ADMIN & VERIFIED USERS FREE PERK) ---
    suspend fun postAnnouncement(
        authorName: String,
        title: String,
        body: String,
        priority: String,
        authorVerified: Boolean = false,
    ): Result<Unit> {
        var path = "announcements"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(100)
            val safeBody = body.trim().take(1000)
            val safePriority = if (priority in listOf("info", "update", "important")) priority else "info"
            require(safeTitle.isNotEmpty()) { "Title is required" }
            require(safeBody.isNotEmpty()) { "Message is required" }
            val ref = db.collection("announcements").document()
            path = ref.path
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.ifBlank { "Kuz User" }.take(80),
                "authorVerified" to authorVerified,
                "title" to safeTitle,
                "body" to safeBody,
                "priority" to safePriority,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> {
        val path = "announcements/$announcementId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- VERIFIED BADGE PAYMENT REQUESTS (MSAKUZI HUB) ---
    fun observeMyVerificationRequests(currentUserId: String): Flow<List<VerificationRequest>> = flow {
        val path = "verificationRequests"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    fun observeAllVerificationRequests(currentUserId: String): Flow<List<VerificationRequest>> = flow {
        val path = "verificationRequests"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<VerificationRequest> {
                                when (it.status) {
                                    "pending" -> 0
                                    "approved" -> 1
                                    else -> 2
                                }
                            }.thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun submitVerificationRequest(
        userName: String,
        userEmail: String?,
        plan: String,
        paymentRef: String,
    ): Result<Unit> {
        var path = "verificationRequests"
        return try {
            val uid = requireUserId()
            val safeRef = paymentRef.trim().take(120)
            require(safeRef.isNotEmpty()) { "Please enter your payment reference or sender name" }
            val safePlan = if (plan == "yearly") "yearly" else "monthly"
            val amountTsh = if (safePlan == "yearly") 10000L else 2000L
            val amountUsdLabel = if (safePlan == "yearly") "~$4.00" else "~$0.80"

            val ref = db.collection("verificationRequests").document()
            path = ref.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("userName", userName.ifBlank { "Kuz User" }.take(80))
                if (!userEmail.isNullOrBlank()) put("userEmail", userEmail.take(160))
                put("plan", safePlan)
                put("amountTsh", amountTsh)
                put("amountUsdLabel", amountUsdLabel)
                put("paymentRef", safeRef)
                put("recipientName", "MSAKUZI HUB")
                put("status", "pending")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelVerificationRequest(requestId: String): Result<Unit> {
        val path = "verificationRequests/$requestId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun approveVerificationRequest(request: VerificationRequest): Result<Unit> {
        var path = "verificationRequests/${request.id}"
        return try {
            val adminUid = requireUserId()
            val cal = Calendar.getInstance()
            if (request.plan == "yearly") {
                cal.add(Calendar.DAY_OF_YEAR, 365)
            } else {
                cal.add(Calendar.DAY_OF_YEAR, 30)
            }
            val expiry = Timestamp(cal.time)

            val batch = db.batch()
            val reqRef = db.collection("verificationRequests").document(request.id)
            batch.update(
                reqRef,
                mapOf(
                    "status" to "approved",
                    "reviewedBy" to adminUid,
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val userRef = db.collection("users_public").document(request.userId)
            batch.update(
                userRef,
                mapOf(
                    "verified" to true,
                    "verifiedPlan" to request.plan,
                    "verifiedUntil" to expiry,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            path = userRef.path
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectVerificationRequest(requestId: String): Result<Unit> {
        val path = "verificationRequests/$requestId"
        return try {
            val adminUid = requireUserId()
            db.document(path).update(
                mapOf(
                    "status" to "rejected",
                    "reviewedBy" to adminUid,
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setUserVerifiedByAdmin(userId: String, verified: Boolean, plan: String = "monthly"): Result<Unit> {
        val path = "users_public/$userId"
        return try {
            requireUserId()
            val updates = if (verified) {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, if (plan == "yearly") 365 else 30)
                mapOf<String, Any>(
                    "verified" to true,
                    "verifiedPlan" to plan,
                    "verifiedUntil" to Timestamp(cal.time),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf<String, Any>(
                    "verified" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SAVED CONTACTS / PHONE NUMBERS ---
    suspend fun saveContact(name: String, phoneNumber: String, notes: String): Result<Unit> {
        var path = "users/contacts"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(80)
            val safePhone = phoneNumber.trim().take(32)
            require(safeName.isNotEmpty()) { "Name is required" }
            require(safePhone.length >= 3) { "Valid phone number is required" }
            val ref = db.collection("users").document(uid).collection("contacts").document()
            path = ref.path
            val payload = buildMap<String, Any> {
                put("name", safeName)
                put("phoneNumber", safePhone)
                if (notes.isNotBlank()) put("notes", notes.trim().take(200))
                put("avatarColor", pickAvatarColor(safeName + safePhone))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContact(contactId: String, name: String, phoneNumber: String, notes: String): Result<Unit> {
        var path = "users/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(80)
            val safePhone = phoneNumber.trim().take(32)
            require(safeName.isNotEmpty())
            require(safePhone.length >= 3)
            val ref = db.collection("users").document(uid).collection("contacts").document(contactId)
            path = ref.path
            val updates = buildMap<String, Any> {
                put("name", safeName)
                put("phoneNumber", safePhone)
                if (notes.isNotBlank()) put("notes", notes.trim().take(200))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        var path = "users/contacts/$contactId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("contacts").document(contactId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN-ONLY CHANNELS ---
    suspend fun createChannel(name: String, description: String): Result<String> {
        var path = "channels"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(80)
            require(safeName.isNotEmpty()) { "Channel name is required" }
            val ref = db.collection("channels").document()
            path = ref.path
            val payload = mapOf(
                "name" to safeName,
                "description" to description.trim().take(300),
                "avatarColor" to pickAvatarColor(safeName),
                "createdBy" to uid,
                "adminUids" to listOf(uid),
                "followerUids" to listOf(uid),
                "lastPostText" to "",
                "lastPostAt" to FieldValue.serverTimestamp(),
                "verified" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollowChannel(channel: Channel): Result<Unit> {
        val path = "channels/${channel.id}"
        return try {
            val uid = requireUserId()
            val updated = if (channel.followerUids.contains(uid)) {
                channel.followerUids.filterNot { it == uid }
            } else {
                (channel.followerUids + uid).distinct().take(100)
            }
            db.document(path).update(
                mapOf(
                    "followerUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun postToChannel(
        channel: Channel,
        authorName: String,
        text: String,
        postType: String = "text",
        attachmentUri: String? = null,
    ): Result<Unit> {
        var path = "channels/${channel.id}/posts"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(2000)
            require(safeText.isNotEmpty() || !attachmentUri.isNullOrBlank()) { "Post cannot be empty" }
            val postRef = db.collection("channels").document(channel.id).collection("posts").document()
            path = postRef.path
            val payload = buildMap<String, Any> {
                put("channelId", channel.id)
                put("authorId", uid)
                put("authorName", authorName.ifBlank { "Admin" }.take(80))
                put("text", safeText)
                put("postType", postType)
                if (!attachmentUri.isNullOrBlank()) put("attachmentUri", attachmentUri.take(600))
                put("reactions", emptyList<String>())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            postRef.set(payload).await()

            val preview = when (postType) {
                "image" -> safeText.ifBlank { "Photo update" }
                "video" -> safeText.ifBlank { "Video update" }
                else -> safeText
            }.take(500)

            db.collection("channels").document(channel.id).update(
                mapOf(
                    "lastPostText" to preview,
                    "lastPostAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChannelPostReaction(channelId: String, post: ChannelPost, emoji: String): Result<Unit> {
        val path = "channels/$channelId/posts/${post.id}"
        return try {
            val uid = requireUserId()
            val key = "$emoji|$uid"
            val updated = if (post.reactions.contains(key)) {
                post.reactions.filterNot { it == key }
            } else {
                (post.reactions.filterNot { it.endsWith("|$uid") } + key).take(100)
            }
            db.document(path).update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChannelPost(channelId: String, postId: String): Result<Unit> {
        val path = "channels/$channelId/posts/$postId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChannel(channelId: String): Result<Unit> {
        val path = "channels/$channelId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CHAT CREATION & MANAGEMENT ---
    suspend fun openOrCreateSelfChat(displayName: String): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val chatId = "self_$uid".take(128)
            path = "chats/$chatId"
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "chatType" to "self",
                    "title" to displayName.ifBlank { "Message Yourself" }.take(100),
                    "description" to "Personal notes and saved items",
                    "avatarColor" to pickAvatarColor(uid),
                    "memberUids" to listOf(uid),
                    "adminUids" to listOf(uid),
                    "createdBy" to uid,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to "text",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun openOrCreateDirectChat(peer: PublicProfile): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val sorted = listOf(uid, peer.uid).sorted()
            val chatId = "direct_${sorted[0]}_${sorted[1]}".take(128)
            path = "chats/$chatId"
            val docRef = db.collection("chats").document(chatId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "chatType" to "direct",
                    "title" to peer.displayName.ifBlank { "Kuz User" }.take(100),
                    "avatarColor" to peer.avatarColor,
                    "memberUids" to sorted,
                    "adminUids" to listOf(uid),
                    "createdBy" to uid,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to "text",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        description: String,
        memberUids: List<String>,
    ): Result<String> {
        var path = "chats"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Group name cannot be empty" }
            val uniqueMembers = (listOf(uid) + memberUids).distinct().take(50)
            val docRef = db.collection("chats").document()
            path = docRef.path
            val payload = buildMap<String, Any> {
                put("chatType", "group")
                put("title", safeTitle)
                if (description.isNotBlank()) put("description", description.trim().take(300))
                put("avatarColor", pickAvatarColor(safeTitle))
                put("memberUids", uniqueMembers)
                put("adminUids", listOf(uid))
                put("createdBy", uid)
                put("lastMessageText", "")
                put("lastMessageSenderId", uid)
                put("lastMessageType", "text")
                put("lastMessageAt", FieldValue.serverTimestamp())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(chatId: String, title: String, description: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val payload = buildMap<String, Any> {
                put("title", title.trim().take(100))
                if (description.isNotBlank()) put("description", description.trim().take(300))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(chatId: String, currentMembers: List<String>): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            val uid = requireUserId()
            val updated = currentMembers.filterNot { it == uid }
            db.document(path).update(
                mapOf(
                    "memberUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MESSAGES ---
    suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        text: String,
        messageType: String = "text",
        replyTo: ChatMessage? = null,
        attachmentUri: String? = null,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
    ): Result<String> {
        var path = "chats/${chat.id}/messages"
        return try {
            val uid = requireUserId()
            val safeText = text.trim().take(4000)
            require(safeText.isNotEmpty() || !attachmentUri.isNullOrBlank() || messageType != "text") {
                "Message cannot be empty"
            }
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            path = msgRef.path
            val members = if (chat.memberUids.contains(uid)) chat.memberUids else (chat.memberUids + uid).distinct()
            val safeSender = senderName.ifBlank { "Kuz User" }.take(80)

            val payload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderId", uid)
                put("senderName", safeSender)
                put("memberUids", members.take(50))
                put("text", safeText)
                put("messageType", messageType)
                if (replyTo != null) {
                    put("replyToId", replyTo.id.take(128))
                    put("replyToText", replyTo.text.ifBlank { replyTo.attachmentName }.take(300))
                    put("replyToSender", replyTo.senderName.ifBlank { "Kuz User" }.take(80))
                }
                if (!attachmentUri.isNullOrBlank()) put("attachmentUri", attachmentUri.take(600))
                if (!attachmentName.isNullOrBlank()) put("attachmentName", attachmentName.take(140))
                if (!attachmentMeta.isNullOrBlank()) put("attachmentMeta", attachmentMeta.take(140))
                put("reactions", emptyList<String>())
                put("readBy", listOf(uid))
                put("deletedForEveryone", false)
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(payload).await()

            val previewText = when (messageType) {
                "image" -> safeText.ifBlank { "Photo" }
                "video" -> safeText.ifBlank { "Video" }
                "voice" -> "Voice message ${attachmentMeta.orEmpty()}".trim()
                "location" -> attachmentName ?: "Location"
                "document" -> attachmentName ?: "Document"
                "sticker" -> "Sticker: ${attachmentName ?: safeText}"
                else -> safeText
            }.take(500)

            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to previewText,
                    "lastMessageSenderId" to uid,
                    "lastMessageType" to messageType,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            markChatRead(chat.id)
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            val safe = newText.trim().take(4000)
            require(safe.isNotEmpty())
            db.document(path).update(
                mapOf(
                    "text" to safe,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(chatId: String, messageId: String): Result<Unit> {
        val path = "chats/$chatId/messages/$messageId"
        return try {
            requireUserId()
            db.document(path).update(
                mapOf(
                    "text" to "",
                    "deletedForEveryone" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            val key = "$emoji|$uid"
            val updated = if (message.reactions.contains(key)) {
                message.reactions.filterNot { it == key }
            } else {
                (message.reactions.filterNot { it.endsWith("|$uid") } + key).take(50)
            }
            db.document(path).update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(chatId: String, message: ChatMessage): Result<Unit> {
        val path = "chats/$chatId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            if (message.readBy.contains(uid)) return Result.success(Unit)
            val updated = (message.readBy + uid).distinct().take(50)
            db.document(path).update(
                mapOf(
                    "readBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHAT PREFS ---
    suspend fun updateChatPref(
        chatId: String,
        existingPref: ChatPref?,
        pinned: Boolean? = null,
        archived: Boolean? = null,
        muted: Boolean? = null,
        markRead: Boolean = false,
    ): Result<Unit> {
        var path = "users/chatPrefs/$chatId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("chatPrefs").document(chatId)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = buildMap<String, Any> {
                    put("chatId", chatId)
                    put("pinned", pinned ?: existingPref?.pinned ?: false)
                    put("archived", archived ?: existingPref?.archived ?: false)
                    put("muted", muted ?: existingPref?.muted ?: false)
                    if (markRead) put("lastReadAt", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
            } else {
                val updates = buildMap<String, Any> {
                    if (pinned != null) put("pinned", pinned)
                    if (archived != null) put("archived", archived)
                    if (muted != null) put("muted", muted)
                    if (markRead) put("lastReadAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun markChatRead(chatId: String): Result<Unit> =
        updateChatPref(chatId = chatId, existingPref = null, markRead = true)

    // --- STARRED MESSAGES ---
    suspend fun toggleStarredMessage(
        chatTitle: String,
        message: ChatMessage,
        isCurrentlyStarred: Boolean,
    ): Result<Unit> {
        var path = "users/starred"
        return try {
            val uid = requireUserId()
            val docId = "${message.chatId}_${message.id}".take(128)
            val ref = db.collection("users").document(uid).collection("starred").document(docId)
            path = ref.path
            if (isCurrentlyStarred) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "chatId" to message.chatId,
                    "messageId" to message.id,
                    "chatTitle" to chatTitle.take(100),
                    "senderName" to message.senderName.ifBlank { "Kuz User" }.take(80),
                    "text" to message.text.ifBlank { message.attachmentName }.take(1000),
                    "messageType" to message.messageType,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- STATUS UPDATES (TEXT, PHOTO, VIDEO) ---
    suspend fun postStatus(
        authorName: String,
        avatarColor: Long,
        text: String,
        bgColorHex: String,
        statusType: String = "text",
        attachmentUri: String? = null,
    ): Result<Unit> {
        var path = "statuses"
        return try {
            val uid = requireUserId()
            val ref = db.collection("statuses").document()
            path = ref.path
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", authorName.ifBlank { "Kuz User" }.take(80))
                put("authorAvatarColor", avatarColor)
                put("text", text.trim().take(700))
                put("bgColorHex", bgColorHex.take(16))
                put("statusType", statusType)
                if (!attachmentUri.isNullOrBlank()) put("attachmentUri", attachmentUri.take(600))
                put("viewerUids", emptyList<String>())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        val path = "statuses/${status.id}"
        return try {
            val uid = requireUserId()
            if (status.viewerUids.contains(uid) || status.authorId == uid) return Result.success(Unit)
            val updated = (status.viewerUids + uid).distinct().take(100)
            db.document(path).update(
                mapOf(
                    "viewerUids" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CALL LOGS ---
    suspend fun logCall(
        peerId: String,
        peerName: String,
        peerAvatarColor: Long,
        callType: String,
        direction: String,
        durationSeconds: Long,
        status: String = "completed",
    ): Result<Unit> {
        var path = "users/calls"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("calls").document()
            path = ref.path
            val payload = mapOf(
                "peerId" to peerId.ifBlank { uid }.take(128),
                "peerName" to peerName.ifBlank { "Kuz User" }.take(80),
                "peerAvatarColor" to peerAvatarColor,
                "callType" to callType,
                "direction" to direction,
                "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCallLog(callId: String): Result<Unit> {
        var path = "users/calls/$callId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("calls").document(callId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PROFILE & SETTINGS ---
    suspend fun updateProfile(displayName: String, about: String, photoUrl: String? = null): Result<Unit> {
        var path = "users_public"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users_public").document(uid)
            path = ref.path
            val updates = buildMap<String, Any> {
                put("displayName", displayName.trim().ifBlank { "Kuz User" }.take(80))
                put("about", about.trim().take(200))
                if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl.take(600))
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        language: String? = null,
        themeMode: String? = null,
        readReceipts: Boolean? = null,
        lastSeenVisible: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        chatWallpaperStyle: String? = null,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            path = ref.path
            val updates = buildMap<String, Any> {
                if (language != null) put("language", language)
                if (themeMode != null) put("themeMode", themeMode)
                if (readReceipts != null) put("readReceipts", readReceipts)
                if (lastSeenVisible != null) put("lastSeenVisible", lastSeenVisible)
                if (notificationsEnabled != null) put("notificationsEnabled", notificationsEnabled)
                if (chatWallpaperStyle != null) put("chatWallpaperStyle", chatWallpaperStyle)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setOnlinePresence(online: Boolean): Result<Unit> {
        var path = "users_public"
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val ref = db.collection("users_public").document(uid)
            path = ref.path
            ref.update(
                mapOf(
                    "online" to online,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PHONE NUMBER REGISTRATION (REQUIRED AFTER GOOGLE SIGN-IN) ---
    suspend fun registerPhoneNumber(
        countryCode: String,
        localNumber: String,
        oldDigits: String = "",
    ): Result<String> {
        var path = "phoneIndex"
        return try {
            val uid = requireUserId()
            val cleanCc = if (countryCode.trim().startsWith("+")) countryCode.trim().take(8) else "+${countryCode.filter { it.isDigit() }}".take(8)
            val (e164, digits) = buildE164(cleanCc, localNumber)
            require(digits.length in 7..18) { "Please enter a valid phone number (7–18 digits)." }

            // 1. Check if number is banned as scam/fraud
            path = "bannedNumbers/$digits"
            val bannedSnap = db.collection("bannedNumbers").document(digits).get().await()
            if (bannedSnap.exists()) {
                return Result.failure(IllegalStateException("This phone number has been banned by Admin."))
            }

            // 2. Check uniqueness in phoneIndex
            path = "phoneIndex/$digits"
            val indexRef = db.collection("phoneIndex").document(digits)
            val indexSnap = indexRef.get().await()
            val existingOwner = indexSnap.getString("userId")
            if (indexSnap.exists() && existingOwner != uid) {
                return Result.failure(IllegalStateException("This phone number is already registered by another user."))
            }

            // 3. Claim phoneIndex/{digits} if not already owned by this user
            if (!indexSnap.exists()) {
                indexRef.set(
                    mapOf(
                        "userId" to uid,
                        "phoneNumber" to e164,
                        "countryCode" to cleanCc,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // 4. Update public profile so others can search by phone number
            path = "users_public/$uid"
            db.collection("users_public").document(uid).update(
                mapOf(
                    "phoneNumber" to e164,
                    "phoneDigits" to digits,
                    "countryCode" to cleanCc,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // 5. Release old index entry if changing numbers
            if (oldDigits.isNotBlank() && oldDigits != digits && oldDigits.length in 7..18) {
                runCatching {
                    db.collection("phoneIndex").document(oldDigits).delete().await()
                }
            }
            Result.success(e164)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME WEBRTC CALL SIGNALING ---
    fun observeIncomingCalls(currentUserId: String): Flow<List<CallSession>> = flow {
        val path = "callSessions"
        emitAll(
            db.collection(path)
                .whereEqualTo("calleeId", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "ringing" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun createCallSession(
        callerName: String,
        callerAvatarColor: Long,
        calleeId: String,
        calleeName: String,
        callType: String,
    ): Result<String> {
        var path = "callSessions"
        return try {
            val uid = requireUserId()
            require(calleeId.isNotBlank() && calleeId != uid) { "Cannot call yourself." }
            val safeType = if (callType == "video") "video" else "voice"
            val ref = db.collection("callSessions").document()
            path = ref.path
            ref.set(
                mapOf(
                    "callerId" to uid,
                    "callerName" to callerName.ifBlank { "Kuz User" }.take(80),
                    "callerAvatarColor" to callerAvatarColor,
                    "calleeId" to calleeId.take(128),
                    "calleeName" to calleeName.ifBlank { "Kuz User" }.take(80),
                    "callType" to safeType,
                    "status" to "ringing",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallSessionStatus(callId: String, status: String): Result<Unit> {
        val path = "callSessions/$callId"
        return try {
            requireUserId()
            val safeStatus = if (status in listOf("ringing", "accepted", "declined", "ended", "missed")) status else "ended"
            db.document(path).update(
                mapOf(
                    "status" to safeStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- MULTI-PARTICIPANT GROUP CALL SIGNALING (WEBRTC MESH) ---
    fun observeActiveGroupCalls(currentUserId: String): Flow<List<GroupCallSession>> = flow {
        val path = "groupCalls"
        emitAll(
            db.collection(path)
                .whereArrayContains("participantUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "active" }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun createGroupCall(
        hostName: String,
        hostAvatarColor: Long,
        title: String,
        inviteeUids: List<String>,
        callType: String,
    ): Result<String> {
        var path = "groupCalls"
        return try {
            val uid = requireUserId()
            val participantUids = (listOf(uid) + inviteeUids).distinct().take(8)
            require(participantUids.size >= 2) { "Select at least 1 other person to start a group call." }
            val safeType = if (callType == "video") "video" else "voice"
            val safeTitle = title.trim().ifBlank { "Group ${if (safeType == "video") "Video" else "Audio"} Call" }.take(80)
            val ref = db.collection("groupCalls").document()
            path = ref.path
            ref.set(
                mapOf(
                    "hostId" to uid,
                    "hostName" to hostName.ifBlank { "Kuz User" }.take(80),
                    "hostAvatarColor" to hostAvatarColor,
                    "title" to safeTitle,
                    "callType" to safeType,
                    "participantUids" to participantUids,
                    "joinedUids" to listOf(uid),
                    "status" to "active",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinGroupCall(callId: String): Result<Unit> {
        val path = "groupCalls/$callId"
        return try {
            val uid = requireUserId()
            db.document(path).update(
                mapOf(
                    "joinedUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveOrEndGroupCall(callId: String, hostId: String, currentJoined: List<String>): Result<Unit> {
        val path = "groupCalls/$callId"
        return try {
            val uid = requireUserId()
            val remaining = currentJoined.filterNot { it == uid }
            val nextStatus = if (uid == hostId || remaining.isEmpty()) "ended" else "active"
            db.document(path).update(
                mapOf(
                    "joinedUids" to remaining,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN GROUP MODERATION ---
    fun observeAllGroupsForAdmin(currentUserId: String): Flow<List<Chat>> = flow {
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereEqualTo("chatType", "group")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Chat> { it.suspended }
                                .thenByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        )
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun setGroupSuspended(chatId: String, suspended: Boolean, reason: String): Result<Unit> {
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val safeReason = if (suspended) reason.trim().ifBlank { "Suspended for violating community rules" }.take(200) else ""
            db.document(path).update(
                mapOf(
                    "suspended" to suspended,
                    "suspendedReason" to safeReason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN SCAM PHONE NUMBER MANAGEMENT ---
    fun observeBannedNumbers(currentUserId: String): Flow<List<BannedNumber>> = flow {
        val path = "bannedNumbers"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BannedNumber::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUserId, OperationType.LIST, path)
        )
    }

    suspend fun banScamPhoneNumber(
        phoneInput: String,
        reason: String,
        originalUserId: String? = null,
    ): Result<Unit> {
        var path = "bannedNumbers"
        return try {
            val adminUid = requireUserId()
            val digits = phoneInput.filter { it.isDigit() }
            require(digits.length in 7..18) { "Enter a valid phone number including country code (7–18 digits)." }
            val e164 = "+$digits"
            val safeReason = reason.trim().ifBlank { "Scam / fraud report" }.take(200)

            path = "bannedNumbers/$digits"
            val payload = buildMap<String, Any> {
                put("digits", digits)
                put("phoneNumber", e164)
                put("reason", safeReason)
                put("bannedBy", adminUid)
                if (!originalUserId.isNullOrBlank()) put("originalUserId", originalUserId.take(128))
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("bannedNumbers").document(digits).set(payload).await()

            // Remove from phoneIndex if present
            runCatching {
                db.collection("phoneIndex").document(digits).delete().await()
            }

            // Clear phone from the offending user's public profile and mark phoneBanned = true
            if (!originalUserId.isNullOrBlank()) {
                path = "users_public/$originalUserId"
                db.collection("users_public").document(originalUserId).update(
                    mapOf(
                        "phoneNumber" to "",
                        "phoneDigits" to "",
                        "countryCode" to "",
                        "phoneBanned" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unbanPhoneNumber(digits: String): Result<Unit> {
        val clean = digits.filter { it.isDigit() }
        val path = "bannedNumbers/$clean"
        return try {
            requireUserId()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- BACKUP & RESTORE (CONVERSATIONS + SAVED CONTACTS) ---
    suspend fun exportBackupJson(currentUserId: String): Result<Pair<String, BackupSummary>> {
        var path = "users/$currentUserId/contacts"
        return try {
            val uid = requireUserId()
            require(uid == currentUserId) { "Account mismatch. Please sign in again." }

            val contactsSnap = db.collection("users").document(uid).collection("contacts").get().await()
            val contacts = contactsSnap.toObjects(SavedContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val contactsArray = JSONArray()
            contacts.forEach { contact ->
                contactsArray.put(
                    JSONObject().apply {
                        put("id", contact.id)
                        put("name", contact.name)
                        put("phoneNumber", contact.phoneNumber)
                        put("notes", contact.notes)
                    }
                )
            }

            path = "chats"
            val chatsSnap = db.collection("chats")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()
            val chats = chatsSnap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val chatsArray = JSONArray()
            var totalMessages = 0

            for (chat in chats) {
                val messagesArray = JSONArray()
                val msgsSnap = runCatching {
                    db.collection("chats").document(chat.id).collection("messages")
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                }.getOrNull()

                if (msgsSnap != null) {
                    val messages = msgsSnap
                        .toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    messages.forEach { msg ->
                        messagesArray.put(
                            JSONObject().apply {
                                put("id", msg.id)
                                put("senderId", msg.senderId)
                                put("senderName", msg.senderName)
                                put("text", msg.text)
                                put("messageType", msg.messageType)
                                put("attachmentName", msg.attachmentName)
                                put("attachmentMeta", msg.attachmentMeta)
                                put("deletedForEveryone", msg.deletedForEveryone)
                                put("edited", msg.edited)
                                put("createdAt", msg.createdAt?.toDate()?.time ?: 0L)
                            }
                        )
                    }
                    totalMessages += messages.size
                }

                val membersArray = JSONArray()
                chat.memberUids.forEach { membersArray.put(it) }

                chatsArray.put(
                    JSONObject().apply {
                        put("id", chat.id)
                        put("chatType", chat.chatType)
                        put("title", chat.title)
                        put("description", chat.description)
                        put("memberUids", membersArray)
                        put("lastMessageText", chat.lastMessageText)
                        put("lastMessageAt", chat.lastMessageAt?.toDate()?.time ?: 0L)
                        put("messages", messagesArray)
                    }
                )
            }

            val root = JSONObject().apply {
                put("app", "Kuz Chat")
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())
                put("userId", uid)
                put("contacts", contactsArray)
                put("chats", chatsArray)
            }

            val summary = BackupSummary(
                chatsCount = chats.size,
                messagesCount = totalMessages,
                contactsCount = contacts.size,
            )
            Result.success(root.toString(2) to summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun restoreBackupJson(currentUserId: String, jsonText: String): Result<BackupSummary> {
        var path = "users/$currentUserId/contacts"
        return try {
            val uid = requireUserId()
            require(uid == currentUserId) { "Account mismatch. Please sign in again." }
            require(jsonText.isNotBlank()) { "Selected backup file is empty." }

            val root = JSONObject(jsonText)
            require(root.has("contacts") || root.has("chats")) {
                "Invalid backup file format. Please select a Kuz Chat JSON backup."
            }

            val existingSnap = db.collection("users").document(uid).collection("contacts").get().await()
            val existingContacts = existingSnap.toObjects(SavedContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val existingKeys = mutableSetOf<String>()
            existingContacts.forEach { contact ->
                val digits = contact.phoneNumber.filter { it.isDigit() }
                if (digits.length >= 3) {
                    existingKeys.add(digits)
                    val trimmed = digits.trimStart('0')
                    if (trimmed.length >= 9) existingKeys.add(trimmed.takeLast(9))
                }
            }

            val contactsArray = root.optJSONArray("contacts") ?: JSONArray()
            var restored = 0
            var skipped = 0

            for (i in 0 until contactsArray.length()) {
                val obj = contactsArray.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                val phone = obj.optString("phoneNumber", "").trim()
                val notes = obj.optString("notes", "").trim()
                val digits = phone.filter { it.isDigit() }
                if (name.isEmpty() || digits.length < 3) {
                    skipped++
                    continue
                }
                val trimmed = digits.trimStart('0')
                val tail = if (trimmed.length >= 9) trimmed.takeLast(9) else ""
                if (digits in existingKeys || (tail.isNotEmpty() && tail in existingKeys)) {
                    skipped++
                    continue
                }
                val saveResult = saveContact(name, phone, notes)
                if (saveResult.isSuccess) {
                    existingKeys.add(digits)
                    if (tail.isNotEmpty()) existingKeys.add(tail)
                    restored++
                } else {
                    skipped++
                }
            }

            val chatsArray = root.optJSONArray("chats") ?: JSONArray()
            var backupMessagesCount = 0
            for (i in 0 until chatsArray.length()) {
                val chatObj = chatsArray.optJSONObject(i) ?: continue
                backupMessagesCount += (chatObj.optJSONArray("messages")?.length() ?: 0)
            }

            Result.success(
                BackupSummary(
                    chatsCount = chatsArray.length(),
                    messagesCount = backupMessagesCount,
                    contactsCount = contactsArray.length(),
                    restoredContacts = restored,
                    skippedContacts = skipped,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
