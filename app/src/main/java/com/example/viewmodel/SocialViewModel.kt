package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectlyRepository
import com.example.data.FriendRequest
import com.example.data.UiState
import com.example.data.UserProfile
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

class SocialViewModel(
    private val repository: ConnectlyRepository,
    private val currentUserId: String
) : ViewModel() {

    val directoryState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeDirectoryUsers(currentUserId)
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load people"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val requestsState: StateFlow<UiState<List<FriendRequest>>> =
        repository.observeMyRequests(currentUserId)
            .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load requests"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearFeedback() { _feedback.value = null }

    fun sendRequest(me: UserProfile, target: UserProfile) {
        viewModelScope.launch {
            val res = repository.sendFriendRequest(me, target)
            _feedback.value = res.fold(
                onSuccess = { "Request sent to @${target.username}." },
                onFailure = { it.message ?: "Failed to send request." }
            )
        }
    }

    fun respondToRequest(request: FriendRequest, accept: Boolean, me: UserProfile, onOpenChat: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.respondToRequest(request, accept, me)
            res.fold(
                onSuccess = { chatId ->
                    if (accept && chatId != null) {
                        onOpenChat(chatId)
                    } else {
                        _feedback.value = if (accept) "Request accepted." else "Request rejected."
                    }
                },
                onFailure = { _feedback.value = it.message ?: "Could not update request." }
            )
        }
    }

    fun startChatWith(me: UserProfile, target: UserProfile, onOpenChat: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.ensureChatExists(me, target)
            res.fold(
                onSuccess = onOpenChat,
                onFailure = { _feedback.value = it.message ?: "Could not open chat." }
            )
        }
    }
}
