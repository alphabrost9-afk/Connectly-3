package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppNotification
import com.example.data.ConnectlyRepository
import com.example.data.PrivateAccount
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val repository: ConnectlyRepository,
    private val currentUserId: String,
    private val userEmail: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val privateAccount: StateFlow<PrivateAccount?> =
        repository.observePrivateAccount(currentUserId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val isAdmin: StateFlow<Boolean> =
        repository.observeAdminStatus(currentUserId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = false
            )

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<AppNotification>, UiState<List<AppNotification>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load notifications"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _usernameAvailable = MutableStateFlow<Boolean?>(null)
    val usernameAvailable: StateFlow<Boolean?> = _usernameAvailable.asStateFlow()

    private var usernameCheckJob: Job? = null

    init {
        viewModelScope.launch {
            repository.tryAutoBootstrapAdmin()
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun checkUsernameAvailability(input: String) {
        usernameCheckJob?.cancel()
        if (input.length < 3) {
            _usernameAvailable.value = null
            return
        }
        usernameCheckJob = viewModelScope.launch {
            delay(350)
            val result = repository.isUsernameAvailable(input, currentUserId)
            _usernameAvailable.value = result.getOrNull()
        }
    }

    fun completeOnboarding(
        fullName: String,
        username: String,
        bio: String,
        avatarData: String,
        avatarUrl: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.completeOnboarding(fullName, username, bio, avatarData, avatarUrl, userEmail)
            _isSaving.value = false
            result.onFailure { _statusMessage.value = it.message ?: "Could not create profile." }
        }
    }

    fun updateProfile(
        current: UserProfile,
        fullName: String,
        username: String,
        bio: String,
        avatarData: String,
        avatarUrl: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateProfile(current, fullName, username, bio, avatarData, avatarUrl)
            _isSaving.value = false
            _statusMessage.value = result.fold(
                onSuccess = { "Profile updated." },
                onFailure = { it.message ?: "Failed to update profile." }
            )
        }
    }

    fun setOnline(online: Boolean) {
        viewModelScope.launch {
            repository.updatePresence(online)
        }
    }

    suspend fun setOfflineBeforeSignOut() {
        repository.updatePresence(false)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationPref(enabled)
        }
    }

    fun verifyAdminAccess(onGranted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.verifyAndBootstrapAdmin()
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    _statusMessage.value = "Admin Portal unlocked."
                    onGranted()
                },
                onFailure = {
                    _statusMessage.value = it.message ?: "Not authorized as admin."
                }
            )
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead(list: List<AppNotification>) {
        viewModelScope.launch { repository.markAllNotificationsRead(list) }
    }
}
