package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Channel
import com.example.data.model.ChannelPost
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

class ChannelDetailViewModel(
    private val repository: KuzChatRepository,
    val currentUserId: String,
    val channelId: String,
) : ViewModel() {

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    val postsState: StateFlow<UiState<List<ChannelPost>>> =
        repository.observeChannelPosts(currentUserId, channelId)
            .map<List<ChannelPost>, UiState<List<ChannelPost>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w("ChannelVM", "Error observing posts", root)
                emit(UiState.Error(root.message ?: "Failed to load channel posts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun clearError() {
        _errorBanner.value = null
    }

    fun postUpdate(
        channel: Channel,
        authorName: String,
        text: String,
        postType: String = "text",
        attachmentUri: String? = null,
    ) {
        viewModelScope.launch {
            repository.postToChannel(channel, authorName, text, postType, attachmentUri)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun toggleFollow(channel: Channel) {
        viewModelScope.launch {
            repository.toggleFollowChannel(channel)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun toggleReaction(post: ChannelPost, emoji: String) {
        viewModelScope.launch {
            repository.toggleChannelPostReaction(channelId, post, emoji)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deleteChannelPost(channelId, postId)
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun deleteChannel(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteChannel(channelId)
                .onSuccess { onDeleted() }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }
}
