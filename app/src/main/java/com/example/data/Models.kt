package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val fullName: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val nameLower: String = "",
    val bio: String = "",
    val avatarData: String = "",
    val avatarUrl: String = "",
    val online: Boolean = false,
    val blocked: Boolean = false,
    val role: String = "user",
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isAdminRole: Boolean get() = role == "admin"
    val effectiveUid: String get() = uid.ifBlank { id }
}

@Keep
@IgnoreExtraProperties
data class PrivateAccount(
    @DocumentId val id: String = "",
    val email: String = "",
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromName: String = "",
    val fromUsername: String = "",
    val fromAvatarData: String = "",
    val fromAvatarUrl: String = "",
    val toName: String = "",
    val toUsername: String = "",
    val toAvatarData: String = "",
    val toAvatarUrl: String = "",
    val participants: List<String> = emptyList(),
    val status: String = "pending",
    val adminOrigin: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatConversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val userAUid: String = "",
    val userAName: String = "",
    val userAUsername: String = "",
    val userAAvatarData: String = "",
    val userAAvatarUrl: String = "",
    val userARole: String = "user",
    val userATyping: Boolean = false,
    val userBUid: String = "",
    val userBName: String = "",
    val userBUsername: String = "",
    val userBAvatarData: String = "",
    val userBAvatarUrl: String = "",
    val userBRole: String = "user",
    val userBTyping: Boolean = false,
    val adminChat: Boolean = false,
    val lastMessageText: String = "",
    val lastMessageType: String = "none",
    val lastMessageSenderId: String = "",
    val lastMessageStatus: String = "none",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerUid(myUid: String): String = if (userAUid == myUid) userBUid else userAUid
    fun peerName(myUid: String): String = if (userAUid == myUid) userBName else userAName
    fun peerUsername(myUid: String): String = if (userAUid == myUid) userBUsername else userAUsername
    fun peerAvatarData(myUid: String): String = if (userAUid == myUid) userBAvatarData else userAAvatarData
    fun peerAvatarUrl(myUid: String): String = if (userAUid == myUid) userBAvatarUrl else userAAvatarUrl
    fun peerRole(myUid: String): String = if (userAUid == myUid) userBRole else userARole
    fun isPeerTyping(myUid: String): Boolean = if (userAUid == myUid) userBTyping else userATyping
    fun isUserA(myUid: String): Boolean = userAUid == myUid
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "user",
    val receiverId: String = "",
    val participantIds: List<String> = emptyList(),
    val type: String = "text",
    val text: String = "",
    val mediaData: String = "",
    val mediaDurationSec: Int = 0,
    val status: String = "sent",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val deliveredAt: Timestamp? = null,
    @ServerTimestamp val seenAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "user",
    val type: String = "message",
    val title: String = "",
    val body: String = "",
    val targetId: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

object TimeFormatters {
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    private val dateOnlyFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    fun formatTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "Just now"
        return timeFormat.format(date)
    }

    fun formatDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "—"
        return dateTimeFormat.format(date)
    }

    fun formatDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "—"
        return dateOnlyFormat.format(date)
    }

    fun formatRelativeShort(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "now"
        val diffMs = (Date().time - date.time).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        return when {
            mins < 1L -> "now"
            mins < 60L -> "${mins}m"
            mins < 1440L -> timeFormat.format(date)
            else -> dateOnlyFormat.format(date)
        }
    }

    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
}

object ChatIds {
    fun pairChatId(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun requestId(fromUid: String, toUid: String): String = "${fromUid}_${toUid}"

    fun sanitizeUsername(input: String): String =
        input.trim().removePrefix("@").lowercase(Locale.US)
            .replace(Regex("[^a-z0-9_.]"), "")
            .take(24)

    fun isValidUsername(username: String): Boolean =
        Regex("^[a-z0-9_.]{3,24}$").matches(username)
}
