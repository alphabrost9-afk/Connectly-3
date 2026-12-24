package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.ConnectlyRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: ConnectlyRepository,
    private val currentUserId: String
) : ViewModel() {

    val chatsState: StateFlow<UiState<List<ChatConversation>>> =
        repository.observeMyChats(currentUserId)
            .map<List<ChatConversation>, UiState<List<ChatConversation>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load chats"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    val activeChat: StateFlow<ChatConversation?> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(null)
            else repository.observeChat(chatId, currentUserId)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _error.value = (fsError ?: error).message ?: "Could not load conversation."
                    emit(null)
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null
        )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            else repository.observeMessages(chatId, currentUserId)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load messages"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private var typingJob: Job? = null

    fun clearError() { _error.value = null }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
    }

    fun sendText(chat: ChatConversation, me: UserProfile, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _sending.value = true
            val res = repository.sendMessage(chat, me, "text", text.trim())
            _sending.value = false
            res.onFailure { _error.value = it.message ?: "Message could not be sent." }
        }
    }

    fun sendImage(chat: ChatConversation, me: UserProfile, base64: String, caption: String = "") {
        viewModelScope.launch {
            _sending.value = true
            val res = repository.sendMessage(chat, me, "image", caption.trim(), mediaData = base64)
            _sending.value = false
            res.onFailure { _error.value = it.message ?: "Image could not be sent." }
        }
    }

    fun sendVoice(chat: ChatConversation, me: UserProfile, base64: String, durationSec: Int) {
        viewModelScope.launch {
            _sending.value = true
            val res = repository.sendMessage(chat, me, "voice", "", mediaData = base64, mediaDurationSec = durationSec)
            _sending.value = false
            res.onFailure { _error.value = it.message ?: "Voice note could not be sent." }
        }
    }

    fun onTypingChanged(chat: ChatConversation, isTypingNow: Boolean) {
        typingJob?.cancel()
        viewModelScope.launch {
            repository.setTyping(chat, currentUserId, isTypingNow)
        }
        if (isTypingNow) {
            typingJob = viewModelScope.launch {
                delay(2800)
                repository.setTyping(chat, currentUserId, false)
            }
        }
    }

    fun markSeen(chat: ChatConversation, messages: List<ChatMessage>) {
        viewModelScope.launch {
            repository.markMessagesSeen(chat, currentUserId, messages)
        }
    }
}
