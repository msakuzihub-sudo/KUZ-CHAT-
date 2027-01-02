package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActiveCallSession
import com.example.data.model.ActiveGroupCall
import com.example.data.model.Announcement
import com.example.data.model.BannedNumber
import com.example.data.model.CallLog
import com.example.data.model.CallSession
import com.example.data.model.Channel
import com.example.data.model.Chat
import com.example.data.model.ChatPref
import com.example.data.model.ChatRowItem
import com.example.data.model.GroupCallSession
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    private val _activeGroupCall = MutableStateFlow<ActiveGroupCall?>(null)
    val activeGroupCall: StateFlow<ActiveGroupCall?> = _activeGroupCall.asStateFlow()

    private val _dismissedGroupCallIds = MutableStateFlow<Set<String>>(emptySet())

    private val _phoneSetupBusy = MutableStateFlow(false)
    val phoneSetupBusy: StateFlow<Boolean> = _phoneSetupBusy.asStateFlow()

    private val _phoneSetupError = MutableStateFlow<String?>(null)
    val phoneSetupError: StateFlow<String?> = _phoneSetupError.asStateFlow()

    val lastBackupAt: StateFlow<String> = preferences.lastBackupAt
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    private val _backupBusy = MutableStateFlow(false)
    val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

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
                            peerPhoneNumber = peer?.phoneNumber.orEmpty(),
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

    val incomingCallsState: StateFlow<List<CallSession>> =
        repository.observeIncomingCalls(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeGroupCallsState: StateFlow<List<GroupCallSession>> =
        repository.observeActiveGroupCalls(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingGroupCallsState: StateFlow<List<GroupCallSession>> =
        combine(activeGroupCallsState, _dismissedGroupCallIds) { calls, dismissed ->
            calls.filter { call ->
                currentUserId !in call.joinedUids && call.id !in dismissed
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminGroupsState: StateFlow<UiState<List<Chat>>> =
        (if (isAdmin) {
            repository.observeAllGroupsForAdmin(currentUserId)
                .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
                .catch { emit(unwrapError("adminGroups", it)) }
        } else {
            flowOf<UiState<List<Chat>>>(UiState.Success(emptyList()))
        }).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val bannedNumbersState: StateFlow<UiState<List<BannedNumber>>> =
        (if (isAdmin) {
            repository.observeBannedNumbers(currentUserId)
                .map<List<BannedNumber>, UiState<List<BannedNumber>>> { UiState.Success(it) }
                .catch { emit(unwrapError("bannedNumbers", it)) }
        } else {
            flowOf<UiState<List<BannedNumber>>>(UiState.Success(emptyList()))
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

    // --- GLOBAL ANNOUNCEMENTS (ADMIN & VERIFIED USERS FREE PERK) ---
    fun postAnnouncement(title: String, body: String, priority: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val authorName = myProfile()?.displayName ?: if (isAdmin) "Admin" else "Kuz User"
            val authorVerified = isAdmin || (myProfile()?.verified == true)
            repository.postAnnouncement(authorName, title, body, priority, authorVerified = authorVerified)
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

    // --- PHONE REGISTRATION ---
    fun registerPhoneNumber(countryCode: String, localNumber: String) {
        viewModelScope.launch {
            _phoneSetupBusy.value = true
            _phoneSetupError.value = null
            val oldDigits = myProfile()?.phoneDigits.orEmpty()
            repository.registerPhoneNumber(countryCode, localNumber, oldDigits)
                .onSuccess { e164 ->
                    _toastMessage.value = "Phone linked: $e164"
                }
                .onFailure { err ->
                    _phoneSetupError.value = err.localizedMessage ?: "Failed to link phone number."
                }
            _phoneSetupBusy.value = false
        }
    }

    fun clearPhoneSetupError() {
        _phoneSetupError.value = null
    }

    // --- ADMIN MODERATION: GROUPS & SCAM NUMBERS ---
    fun setGroupSuspended(chatId: String, suspended: Boolean, reason: String) {
        viewModelScope.launch {
            repository.setGroupSuspended(chatId, suspended, reason)
                .onSuccess {
                    _toastMessage.value = if (suspended) "Group suspended" else "Group unlocked"
                }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun banScamPhoneNumber(phoneInput: String, reason: String, originalUserId: String? = null) {
        viewModelScope.launch {
            repository.banScamPhoneNumber(phoneInput, reason, originalUserId)
                .onSuccess { _toastMessage.value = "Number banned & removed" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    fun unbanPhoneNumber(digits: String) {
        viewModelScope.launch {
            repository.unbanPhoneNumber(digits)
                .onSuccess { _toastMessage.value = "Number unbanned" }
                .onFailure { _toastMessage.value = it.localizedMessage }
        }
    }

    // --- REAL WEBRTC CALLING ---
    fun startCall(peerId: String, peerName: String, peerAvatarColor: Long, callType: String) {
        if (peerId.isBlank() || peerId == currentUserId) {
            _toastMessage.value = "Cannot call this contact."
            return
        }
        val knownPeers = (profilesState.value as? UiState.Success)?.data.orEmpty()
        if (knownPeers.none { it.uid == peerId }) {
            _toastMessage.value = "This contact isn't on Kuz Chat yet — use the dial button."
            return
        }
        viewModelScope.launch {
            val me = myProfile()
            repository.createCallSession(
                callerName = me?.displayName ?: "Kuz User",
                callerAvatarColor = me?.avatarColor ?: 0xFF008069L,
                calleeId = peerId,
                calleeName = peerName,
                callType = callType,
            ).onSuccess { callId ->
                _activeCall.value = ActiveCallSession(
                    callId = callId,
                    callerId = currentUserId,
                    calleeId = peerId,
                    peerId = peerId,
                    peerName = peerName,
                    peerAvatarColor = peerAvatarColor,
                    callType = callType,
                    outgoing = true,
                )
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to start call"
            }
        }
    }

    fun acceptIncomingCall(call: CallSession) {
        _activeCall.value = ActiveCallSession(
            callId = call.id,
            callerId = call.callerId,
            calleeId = call.calleeId,
            peerId = call.callerId,
            peerName = call.callerName,
            peerAvatarColor = call.callerAvatarColor,
            callType = call.callType,
            outgoing = false,
        )
    }

    fun declineIncomingCall(call: CallSession) {
        viewModelScope.launch {
            repository.updateCallSessionStatus(call.id, "declined")
            repository.logCall(
                peerId = call.callerId,
                peerName = call.callerName,
                peerAvatarColor = call.callerAvatarColor,
                callType = call.callType,
                direction = "incoming",
                durationSeconds = 0L,
                status = "declined",
            )
        }
    }

    fun endCall(durationSeconds: Long) {
        val session = _activeCall.value ?: return
        _activeCall.value = null
        viewModelScope.launch {
            repository.updateCallSessionStatus(session.callId, "ended")
            repository.logCall(
                peerId = session.peerId,
                peerName = session.peerName,
                peerAvatarColor = session.peerAvatarColor,
                callType = session.callType,
                direction = if (session.outgoing) "outgoing" else "incoming",
                durationSeconds = durationSeconds,
                status = if (durationSeconds > 0) "completed" else "missed",
            )
        }
    }

    // --- MULTI-PARTICIPANT GROUP CALLS ---
    fun startGroupCall(title: String, inviteeUids: List<String>, callType: String) {
        val distinctInvitees = inviteeUids.filter { it.isNotBlank() && it != currentUserId }.distinct().take(7)
        if (distinctInvitees.isEmpty()) {
            _toastMessage.value = "Select at least 1 contact to start a group call."
            return
        }
        viewModelScope.launch {
            val me = myProfile()
            val safeType = if (callType == "video") "video" else "voice"
            val participantUids = (listOf(currentUserId) + distinctInvitees).distinct().take(8)
            val safeTitle = title.trim().ifBlank { "Group ${if (safeType == "video") "Video" else "Audio"} Call" }.take(80)
            repository.createGroupCall(
                hostName = me?.displayName ?: "Kuz User",
                hostAvatarColor = me?.avatarColor ?: 0xFF008069L,
                title = safeTitle,
                inviteeUids = distinctInvitees,
                callType = safeType,
            ).onSuccess { callId ->
                _activeGroupCall.value = ActiveGroupCall(
                    callId = callId,
                    hostId = currentUserId,
                    title = safeTitle,
                    callType = safeType,
                    participantUids = participantUids,
                )
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Unable to start group call"
            }
        }
    }

    fun joinGroupCall(call: GroupCallSession) {
        _dismissedGroupCallIds.value = _dismissedGroupCallIds.value + call.id
        viewModelScope.launch {
            repository.joinGroupCall(call.id)
                .onSuccess {
                    _activeGroupCall.value = ActiveGroupCall(
                        callId = call.id,
                        hostId = call.hostId,
                        title = call.title.ifBlank { "Group Call" },
                        callType = call.callType,
                        participantUids = call.participantUids,
                    )
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Unable to join group call"
                }
        }
    }

    fun declineGroupCall(call: GroupCallSession) {
        _dismissedGroupCallIds.value = _dismissedGroupCallIds.value + call.id
        viewModelScope.launch {
            repository.logCall(
                peerId = call.hostId.ifBlank { currentUserId },
                peerName = call.title.ifBlank { "Group Call" },
                peerAvatarColor = call.hostAvatarColor,
                callType = call.callType,
                direction = "incoming",
                durationSeconds = 0L,
                status = "declined",
            )
        }
    }

    fun leaveGroupCall(durationSeconds: Long) {
        val session = _activeGroupCall.value ?: return
        _activeGroupCall.value = null
        _dismissedGroupCallIds.value = _dismissedGroupCallIds.value + session.callId
        viewModelScope.launch {
            val currentJoined = activeGroupCallsState.value
                .firstOrNull { it.id == session.callId }
                ?.joinedUids
                ?.takeIf { it.isNotEmpty() }
                ?: listOf(currentUserId)
            repository.leaveOrEndGroupCall(
                callId = session.callId,
                hostId = session.hostId,
                currentJoined = currentJoined,
            )
            repository.logCall(
                peerId = session.hostId.ifBlank { currentUserId },
                peerName = session.title.ifBlank { "Group Call" },
                peerAvatarColor = 0xFF008069L,
                callType = session.callType,
                direction = if (session.hostId == currentUserId) "outgoing" else "incoming",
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

    // --- BACKUP & RESTORE ---
    fun prepareBackupJson(onReady: (String) -> Unit) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            _backupStatus.value = null
            repository.exportBackupJson(currentUserId)
                .onSuccess { (json, summary) ->
                    val stamp = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault()).format(Date())
                    preferences.setLastBackupAt(stamp)
                    val msg = "Backup ready: ${summary.chatsCount} chats, ${summary.messagesCount} messages, ${summary.contactsCount} saved numbers."
                    _backupStatus.value = msg
                    _toastMessage.value = "Choose where to save your backup"
                    onReady(json)
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to create backup."
                    _backupStatus.value = msg
                    _toastMessage.value = msg
                }
            _backupBusy.value = false
        }
    }

    fun restoreBackupJson(jsonText: String) {
        if (_backupBusy.value) return
        viewModelScope.launch {
            _backupBusy.value = true
            _backupStatus.value = null
            repository.restoreBackupJson(currentUserId, jsonText)
                .onSuccess { summary ->
                    val msg = buildString {
                        append("Restore complete: added ${summary.restoredContacts} new saved numbers")
                        if (summary.skippedContacts > 0) {
                            append(" (${summary.skippedContacts} already saved/skipped)")
                        }
                        append(". Backup contained ${summary.chatsCount} chats and ${summary.messagesCount} messages (cloud-synced).")
                    }
                    _backupStatus.value = msg
                    _toastMessage.value = "Restored ${summary.restoredContacts} saved numbers"
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to restore backup."
                    _backupStatus.value = msg
                    _toastMessage.value = msg
                }
            _backupBusy.value = false
        }
    }
}
