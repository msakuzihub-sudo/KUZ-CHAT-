package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Chat
import com.example.data.model.ChatMessage
import com.example.data.repository.KuzChatRepository
import com.example.data.util.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatDetailViewModel(
    private val repository: KuzChatRepository,
    val currentUserId: String,
    val chatId: String,
) : ViewModel() {

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    val chatState: StateFlow<UiState<Chat?>> =
        repository.observeChatById(currentUserId, chatId)
            .map<Chat?, UiState<Chat?>> { UiState.Success(it) }
            .catch { emit(unwrapError("chat", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(currentUserId, chatId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { emit(unwrapError("messages", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.markChatRead(chatId)
        }
    }

    private fun unwrapError(tag: String, error: Throwable): UiState.Error {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val root = fsError ?: error
        Log.w("ChatDetailVM", "Error observing $tag", root)
        return UiState.Error(root.message ?: "Failed to load $tag")
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun markMessagesAsRead(messages: List<ChatMessage>) {
        viewModelScope.launch {
            messages.filter { !it.readBy.contains(currentUserId) && it.senderId != currentUserId }
                .takeLast(20)
                .forEach { repository.markMessageRead(chatId, it) }
            repository.markChatRead(chatId)
        }
    }

    fun sendMessage(
        chat: Chat,
        senderName: String,
        text: String,
        messageType: String = "text",
        replyTo: ChatMessage? = null,
        attachmentUri: String? = null,
        attachmentName: String? = null,
        attachmentMeta: String? = null,
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                messageType = messageType,
                replyTo = replyTo,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                attachmentMeta = attachmentMeta,
            ).onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun editMessage(messageId: String, newText: String) {
        viewModelScope.launch {
            repository.editMessage(chatId, messageId, newText)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deleteForEveryone(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForEveryone(chatId, messageId)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(chatId, message, emoji)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun toggleStarred(chatTitle: String, message: ChatMessage, isStarred: Boolean) {
        viewModelScope.launch {
            repository.toggleStarredMessage(chatTitle, message, isStarred)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }
}
