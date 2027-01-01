package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveCallSession
import com.example.data.model.Announcement
import com.example.data.model.CallLog
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.ChatPref
import com.example.data.model.ChatRowItem
import com.example.data.model.PublicProfile
import com.example.data.model.SavedContact
import com.example.data.model.StarredMessage
import com.example.data.model.StatusUpdate
import com.example.data.model.UserSettings
import com.example.data.model.VerificationRequest
import com.example.data.preferences.UserPreferences
import com.example.data.repository.KuzChatRepository
import com.example.data.util.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val repository: KuzChatRepository,
    private val preferences: UserPreferences,
    val currentUserId: String,
    val currentUserEmail: String? = Firebase.auth.currentUser?.email,
) : ViewModel() {

    companion object {
        const val ADMIN_EMAIL = "msakuzihub@gmail.com"
    }

    val isAdmin: Boolean
        get() = currentUserEmail.equals(ADMIN_EMAIL, ignoreCase = true)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _activeCall = MutableStateFlow<ActiveCallSession?>(null)
    val activeCall: StateFlow<ActiveCallSession?> = _activeCall.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserInitialized()
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    val profilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observePublicProfiles(currentUserId)
            .map<List<PublicProfile>, UiState<List<PublicProfile>>> { UiState.Success(it) }
            .catch { emit(unwrapError("profiles", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val settingsState: StateFlow<UiState<UserSettings?>> =
        repository.observeMySettings(currentUserId)
            .map<UserSettings?, UiState<UserSettings?>> { UiState.Success(it) }
            .catch { emit(unwrapError("settings", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contactsState: StateFlow<UiState<List<SavedContact>>> =
        repository.observeSavedContacts(currentUserId)
            .map<List<SavedContact>, UiState<List<SavedContact>>> { UiState.Success(it) }
            .catch { emit(unwrapError("contacts", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val channelsState: StateFlow<UiState<List<Channel>>> =
        repository.observeChannels(currentUserId)
            .map<List<Channel>, UiState<List<Channel>>> { UiState.Success(it) }
            .catch { emit(unwrapError("channels", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val rawChatsFlow = repository.observeMyChats(currentUserId)
        .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
        .catch { emit(unwrapError("chats", it)) }

    private val rawPrefsFlow = repository.observeChatPrefs(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(emptyList())
        }

    val chatRowsState: StateFlow<UiState<List<ChatRowItem>>> =
        combine(rawChatsFlow, rawPrefsFlow, profilesState) { chatsUi, prefs, profilesUi ->
            when (chatsUi) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(chatsUi.message)
                is UiState.Success -> {
                    val prefMap = prefs.associateBy { it.chatId }
                    val profileMap = (profilesUi as? UiState.Success)?.data?.associateBy { it.uid }.orEmpty()
                    val rows = chatsUi.data.map { chat ->
                        val pref = prefMap[chat.id]
                        val peerUid = if (chat.chatType == "direct") {
                            chat.memberUids.firstOrNull { it != currentUserId }
                        } else null
                        val peer = peerUid?.let { profileMap[it] }
                        val me = profileMap[currentUserId]
                        val title = when (chat.chatType) {
                            "self" -> "${me?.displayName ?: "You"} (You)"
                            "direct" -> peer?.displayName ?: chat.title.ifBlank { "Kuz User" }
                            else -> chat.title.ifBlank { "Group" }
                        }
                        val avatarColor = when (chat.chatType) {
                            "self" -> me?.avatarColor ?: chat.avatarColor
                            "direct" -> peer?.avatarColor ?: chat.avatarColor
                            else -> chat.avatarColor
                        }
                        val photoUrl = when (chat.chatType) {
                            "self" -> me?.photoUrl.orEmpty()
                            "direct" -> peer?.photoUrl.orEmpty()
                            else -> ""
                        }
                        val lastMsgTime = chat.lastMessageAt?.toDate()?.time ?: 0L
                        val lastReadTime = pref?.lastReadAt?.toDate()?.time ?: 0L
                        val unread = chat.lastMessageText.isNotBlank() &&
                            chat.lastMessageSenderId != currentUserId &&
                            lastMsgTime > lastReadTime

                        ChatRowItem(
                            chat = chat,
                            pref = pref,
                            displayTitle = title,
                            displayAvatarColor = avatarColor,
                            displayPhotoUrl = photoUrl,
                            peerOnline = peer?.online ?: false,
                            peerUid = peerUid,
                            peerVerified = peer?.verified ?: false,
                            unreadIndicator = unread,
                        )
                    }.sortedWith(
                        compareByDescending<ChatRowItem> { it.pref?.pinned == true }
                            .thenByDescending { it.chat.lastMessageAt?.toDate()?.time ?: it.chat.updatedAt?.toDate()?.time ?: 0L }
                    )
                    UiState.Success(rows)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeStatuses(currentUserId)
            .map<List<StatusUpdate>, UiState<List<StatusUpdate>>> { UiState.Success(it) }
            .catch { emit(unwrapError("statuses", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val callsState: StateFlow<UiState<List<CallLog>>> =
        repository.observeCalls(currentUserId)
            .map<List<CallLog>, UiState<List<CallLog>>> { UiState.Success(it) }
            .catch { emit(unwrapError("calls", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val starredState: StateFlow<UiState<List<StarredMessage>>> =
        repository.observeStarredMessages(currentUserId)
            .map<List<StarredMessage>, UiState<List<StarredMessage>>> { UiState.Success(it) }
            .catch { emit(unwrapError("starred", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        repository.observeAnnouncements(currentUserId)
            .map<List<Announcement>, UiState<List<Announcement>>> { UiState.Success(it) }
            .catch { emit(unwrapError("announcements", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myVerificationRequestsState: StateFlow<UiState<List<VerificationRequest>>> =
        repository.observeMyVerificationRequests(currentUserId)
            .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
            .catch { emit(unwrapError("myVerificationRequests", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allVerificationRequestsState: StateFlow<UiState<List<VerificationRequest>>> =
        (if (isAdmin) {
            repository.observeAllVerificationRequests(currentUserId)
                .map<List<VerificationRequest>, UiState<List<VerificationRequest>>> { UiState.Success(it) }
                .catch { emit(unwrapError("allVerificationRequests", it)) }
        } else {
            flowOf<UiState<List<VerificationRequest>>>(UiState.Success(emptyList()))
        }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private fun unwrapError(tag: String, error: Throwable): UiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w("MainVM", "Error observing $tag", root)
        return UiState.Error(root.message ?: "Failed to load $tag")
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun myProfile(): PublicProfile? =
        (profilesState.value as? UiState.Success)?.data?.firstOrNull { it.uid == currentUserId }

    // --- SAVED CONTACTS ---
    fun saveContact(name: String, phone: String, notes: String) {
        viewModelScope.launch {
            repository.saveContact(name, phone, notes)
                .onSuccess { _toastMessage.value = "Contact saved" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun updateContact(contactId: String, name: String, phone: String, notes: String) {
        viewModelScope.launch {
            repository.updateContact(contactId, name, phone, notes)
                .onSuccess { _toastMessage.value = "Contact updated" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            repository.deleteContact(contactId)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    // --- CHANNELS ---
    fun createChannel(name: String, description: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repository.createChannel(name, description)
                .onSuccess(onCreated)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun toggleFollowChannel(channel: Channel) {
        viewModelScope.launch {
            repository.toggleFollowChannel(channel)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deleteChannel(channelId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChannel(channelId)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    // --- GLOBAL ANNOUNCEMENTS (ADMIN ONLY) ---
    fun postAnnouncement(title: String, body: String, priority: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val authorName = myProfile()?.displayName ?: "Admin"
            repository.postAnnouncement(authorName, title, body, priority)
                .onSuccess {
                    _toastMessage.value = "Announcement posted to all users"
                    onSuccess()
                }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(announcementId)
                .onSuccess { _toastMessage.value = "Announcement deleted" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    // --- VERIFIED BADGE PAYMENTS & ADMIN APPROVAL ---
    fun submitVerificationRequest(plan: String, paymentRef: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val name = myProfile()?.displayName ?: "Kuz User"
            repository.submitVerificationRequest(name, currentUserEmail, plan, paymentRef)
                .onSuccess {
                    _toastMessage.value = "Payment submitted — waiting for MSAKUZI HUB confirmation"
                    onSuccess()
                }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun cancelVerificationRequest(requestId: String) {
        viewModelScope.launch {
            repository.cancelVerificationRequest(requestId)
                .onSuccess { _toastMessage.value = "Request cancelled" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun approveVerificationRequest(request: VerificationRequest) {
        viewModelScope.launch {
            repository.approveVerificationRequest(request)
                .onSuccess { _toastMessage.value = "${request.userName} is now Verified!" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun rejectVerificationRequest(requestId: String) {
        viewModelScope.launch {
            repository.rejectVerificationRequest(requestId)
                .onSuccess { _toastMessage.value = "Verification request rejected" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun setUserVerifiedByAdmin(userId: String, verified: Boolean, plan: String = "monthly") {
        viewModelScope.launch {
            repository.setUserVerifiedByAdmin(userId, verified, plan)
                .onSuccess {
                    _toastMessage.value = if (verified) "User verified" else "Verification removed"
                }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    // --- CHATS ---
    fun openSelfChat(onOpened: (String) -> Unit) {
        viewModelScope.launch {
            val name = myProfile()?.displayName ?: "Message Yourself"
            repository.openOrCreateSelfChat(name)
                .onSuccess(onOpened)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun openDirectChat(peer: PublicProfile, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            repository.openOrCreateDirectChat(peer)
                .onSuccess(onOpened)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun createGroup(title: String, description: String, memberUids: List<String>, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            repository.createGroupChat(title, description, memberUids)
                .onSuccess(onCreated)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun togglePin(chatId: String, pref: ChatPref?) {
        viewModelScope.launch {
            repository.updateChatPref(chatId, pref, pinned = !(pref?.pinned ?: false))
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun toggleArchive(chatId: String, pref: ChatPref?) {
        viewModelScope.launch {
            repository.updateChatPref(chatId, pref, archived = !(pref?.archived ?: false))
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun toggleMute(chatId: String, pref: ChatPref?) {
        viewModelScope.launch {
            repository.updateChatPref(chatId, pref, muted = !(pref?.muted ?: false))
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun deleteChat(chatId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun leaveGroup(chat: Chat, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.leaveGroup(chat.id, chat.memberUids)
                .onSuccess { onDone() }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun updateGroupInfo(chatId: String, title: String, description: String) {
        viewModelScope.launch {
            repository.updateGroupInfo(chatId, title, description)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun postStatus(text: String, bgColorHex: String, statusType: String = "text", attachmentUri: String? = null) {
        viewModelScope.launch {
            val me = myProfile()
            repository.postStatus(
                authorName = me?.displayName ?: "Kuz User",
                avatarColor = me?.avatarColor ?: 0xFF008069L,
                text = text,
                bgColorHex = bgColorHex,
                statusType = statusType,
                attachmentUri = attachmentUri,
            ).onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch {
            repository.markStatusViewed(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun startCall(peerId: String, peerName: String, peerAvatarColor: Long, callType: String) {
        _activeCall.value = ActiveCallSession(
            peerId = peerId,
            peerName = peerName,
            peerAvatarColor = peerAvatarColor,
            callType = callType,
        )
    }

    fun endCall(durationSeconds: Long) {
        val session = _activeCall.value ?: return
        _activeCall.value = null
        viewModelScope.launch {
            repository.logCall(
                peerId = session.peerId,
                peerName = session.peerName,
                peerAvatarColor = session.peerAvatarColor,
                callType = session.callType,
                direction = "outgoing",
                durationSeconds = durationSeconds,
                status = if (durationSeconds > 0) "completed" else "missed",
            )
        }
    }

    fun deleteCall(callId: String) {
        viewModelScope.launch {
            repository.deleteCallLog(callId)
        }
    }

    fun updateProfile(displayName: String, about: String, photoUrl: String? = null) {
        viewModelScope.launch {
            repository.updateProfile(displayName, about, photoUrl)
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
            repository.updateSettings(themeMode = mode)
        }
    }

    fun setWallpaperStyle(style: String) {
        viewModelScope.launch {
            preferences.setWallpaperStyle(style)
            repository.updateSettings(chatWallpaperStyle = style)
        }
    }

    fun updatePrivacyToggle(readReceipts: Boolean? = null, lastSeenVisible: Boolean? = null, notifications: Boolean? = null) {
        viewModelScope.launch {
            repository.updateSettings(
                readReceipts = readReceipts,
                lastSeenVisible = lastSeenVisible,
                notificationsEnabled = notifications,
            )
        }
    }

    fun setOfflineBeforeSignOut() {
        viewModelScope.launch {
            repository.setOnlinePresence(false)
        }
    }
}
