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

class AdminViewModel(
    private val repository: ConnectlyRepository,
    private val adminUid: String
) : ViewModel() {

    val allUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllUsersForAdmin(adminUid)
            .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Admin access denied."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val allRequestsState: StateFlow<UiState<List<FriendRequest>>> =
        repository.observeAllRequestsForAdmin(adminUid)
            .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load requests."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _adminFeedback = MutableStateFlow<String?>(null)
    val adminFeedback: StateFlow<String?> = _adminFeedback.asStateFlow()

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun clearFeedback() { _adminFeedback.value = null }

    fun toggleBlockUser(user: UserProfile) {
        viewModelScope.launch {
            val nextBlocked = !user.blocked
            val res = repository.setUserBlocked(user.effectiveUid, nextBlocked)
            _adminFeedback.value = res.fold(
                onSuccess = {
                    if (nextBlocked) "Blocked @${user.username}." else "Unblocked @${user.username}."
                },
                onFailure = { it.message ?: "Failed to update user status." }
            )
        }
    }

    fun respondToRequest(request: FriendRequest, accept: Boolean, adminProfile: UserProfile, onOpenChat: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.respondToRequest(request, accept, adminProfile)
            res.fold(
                onSuccess = { chatId ->
                    if (accept && chatId != null) {
                        onOpenChat(chatId)
                    } else {
                        _adminFeedback.value = if (accept) "Request accepted." else "Request rejected."
                    }
                },
                onFailure = { _adminFeedback.value = it.message ?: "Failed to update request." }
            )
        }
    }

    fun initiateAdminChat(adminProfile: UserProfile, target: UserProfile, onOpenChat: (String) -> Unit) {
        viewModelScope.launch {
            val res = repository.ensureChatExists(adminProfile, target)
            res.fold(
                onSuccess = onOpenChat,
                onFailure = { _adminFeedback.value = it.message ?: "Could not initiate chat." }
            )
        }
    }
}
