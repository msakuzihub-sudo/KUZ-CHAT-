package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val about: String = "Hey there! I am using Kuz Chat.",
    val photoUrl: String = "",
    val avatarColor: Long = 0xFF008069L,
    val online: Boolean = true,
    val phoneNumber: String = "",
    val phoneDigits: String = "",
    val countryCode: String = "",
    val phoneBanned: Boolean = false,
    val verified: Boolean = false,
    val verifiedPlan: String = "",
    val verifiedUntil: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val language: String = "en",
    val themeMode: String = "system",
    val readReceipts: Boolean = true,
    val lastSeenVisible: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val chatWallpaperStyle: String = "classic",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedContact(
    @DocumentId val id: String = "",
    val name: String = "",
    val phoneNumber: String = "",
    val notes: String = "",
    val avatarColor: Long = 0xFF008069L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Chat(
    @DocumentId val id: String = "",
    val chatType: String = "direct", // direct | group | self
    val title: String = "",
    val description: String = "",
    val avatarColor: Long = 0xFF008069L,
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val createdBy: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageType: String = "text",
    val suspended: Boolean = false,
    val suspendedReason: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val messageType: String = "text", // text | image | video | voice | location | document | sticker
    val replyToId: String = "",
    val replyToText: String = "",
    val replyToSender: String = "",
    val attachmentUri: String = "",
    val attachmentName: String = "",
    val attachmentMeta: String = "",
    val reactions: List<String> = emptyList(),
    val readBy: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    val edited: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Channel(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val avatarColor: Long = 0xFF008069L,
    val createdBy: String = "",
    val adminUids: List<String> = emptyList(),
    val followerUids: List<String> = emptyList(),
    val lastPostText: String = "",
    @ServerTimestamp val lastPostAt: Timestamp? = null,
    val verified: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChannelPost(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    val postType: String = "text", // text | image | video | sticker
    val attachmentUri: String = "",
    val reactions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatPref(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val muted: Boolean = false,
    @ServerTimestamp val lastReadAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarColor: Long = 0xFF008069L,
    val text: String = "",
    val bgColorHex: String = "#008069",
    val statusType: String = "text", // text | photo | video
    val attachmentUri: String = "",
    val viewerUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val peerId: String = "",
    val peerName: String = "",
    val peerAvatarColor: Long = 0xFF008069L,
    val callType: String = "voice", // voice | video
    val direction: String = "outgoing", // outgoing | incoming | missed
    val durationSeconds: Long = 0L,
    val status: String = "completed", // completed | missed | declined
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StarredMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val messageId: String = "",
    val chatTitle: String = "",
    val senderName: String = "",
    val text: String = "",
    val messageType: String = "text",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorVerified: Boolean = false,
    val title: String = "",
    val body: String = "",
    val priority: String = "info", // info | update | important
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VerificationRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val plan: String = "monthly", // monthly | yearly
    val amountTsh: Long = 2000L,
    val amountUsdLabel: String = "~$0.80",
    val paymentRef: String = "",
    val recipientName: String = "MSAKUZI HUB",
    val status: String = "pending", // pending | approved | rejected
    val reviewedBy: String = "",
    @ServerTimestamp val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PhoneIndexEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val phoneNumber: String = "",
    val countryCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BannedNumber(
    @DocumentId val id: String = "",
    val digits: String = "",
    val phoneNumber: String = "",
    val reason: String = "",
    val bannedBy: String = "",
    val originalUserId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerAvatarColor: Long = 0xFF008069L,
    val calleeId: String = "",
    val calleeName: String = "",
    val callType: String = "voice", // voice | video
    val status: String = "ringing", // ringing | accepted | declined | ended | missed
    val offerSdp: String = "",
    val offerType: String = "",
    val answerSdp: String = "",
    val answerType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val calleeId: String = "",
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val sdp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class ChatRowItem(
    val chat: Chat,
    val pref: ChatPref?,
    val displayTitle: String,
    val displayAvatarColor: Long,
    val displayPhotoUrl: String,
    val peerOnline: Boolean,
    val peerUid: String?,
    val peerVerified: Boolean = false,
    val peerPhoneNumber: String = "",
    val unreadIndicator: Boolean,
)

data class ActiveCallSession(
    val callId: String,
    val callerId: String,
    val calleeId: String,
    val peerId: String,
    val peerName: String,
    val peerAvatarColor: Long,
    val callType: String, // voice | video
    val outgoing: Boolean,
)

@Keep
@IgnoreExtraProperties
data class GroupCallSession(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val hostAvatarColor: Long = 0xFF008069L,
    val title: String = "",
    val callType: String = "video", // voice | video
    val participantUids: List<String> = emptyList(),
    val joinedUids: List<String> = emptyList(),
    val status: String = "active", // active | ended
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ActiveGroupCall(
    val callId: String,
    val hostId: String,
    val title: String,
    val callType: String, // voice | video
    val participantUids: List<String>,
)
