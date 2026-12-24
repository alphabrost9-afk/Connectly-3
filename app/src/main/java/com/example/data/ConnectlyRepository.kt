package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

class ConnectlyRepository(private val db: FirebaseFirestore) {

    private val auth get() = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun handleStreamError(error: Throwable, op: OperationType, path: String, ownerUid: String? = null) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val target = fsError ?: (error as? Exception)
        if (target != null && (ownerUid == null || auth.currentUser?.uid == ownerUid)) {
            handleFirestoreError(target, op, path)
        }
    }

    // ---------- Profiles & Auth Metadata ----------

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid).snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                handleStreamError(err, OperationType.GET, "users/$uid", uid)
                throw err
            }

    fun observePrivateAccount(uid: String): Flow<PrivateAccount?> =
        db.collection("users").document(uid).collection("private").document("account").snapshots()
            .map { snap -> snap.toObject(PrivateAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { err ->
                handleStreamError(err, OperationType.GET, "users/$uid/private/account", uid)
                throw err
            }

    fun observeDirectoryUsers(myUid: String): Flow<List<UserProfile>> =
        db.collection("users").limit(50).snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.nameLower }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "users", myUid)
                throw err
            }

    fun observeAllUsersForAdmin(myUid: String): Flow<List<UserProfile>> =
        db.collection("users").snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "users", myUid)
                throw err
            }

    fun observeAdminStatus(uid: String): Flow<Boolean> =
        db.collection("admins").document(uid).snapshots()
            .map { snap -> snap.exists() }
            .catch { err ->
                handleStreamError(err, OperationType.GET, "admins/$uid", uid)
                emit(false)
            }

    suspend fun isUsernameAvailable(rawUsername: String, currentUid: String): Result<Boolean> {
        val clean = ChatIds.sanitizeUsername(rawUsername)
        if (!ChatIds.isValidUsername(clean)) return Result.success(false)
        val path = "usernames/$clean"
        return try {
            val snap = db.collection("usernames").document(clean).get().await()
            val available = !snap.exists() || snap.getString("uid") == currentUid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        fullName: String,
        rawUsername: String,
        bio: String,
        avatarData: String,
        avatarUrl: String,
        email: String
    ): Result<Unit> {
        val trimmedName = fullName.trim().take(60)
        val username = ChatIds.sanitizeUsername(rawUsername)
        val trimmedBio = bio.trim().take(180)
        return try {
            val uid = requireUserId()
            require(trimmedName.isNotEmpty()) { "Please enter your full name." }
            require(ChatIds.isValidUsername(username)) { "Username must be 3–24 characters (letters, numbers, _ or .)." }
            require(avatarData.length <= 180_000) { "Profile picture is too large." }

            val usernameRef = db.collection("usernames").document(username)
            val existingUser = usernameRef.get().await()
            if (existingUser.exists() && existingUser.getString("uid") != uid) {
                return Result.failure(IllegalStateException("@$username is already taken. Try another handle."))
            }

            val isAlreadyAdmin = try {
                db.collection("admins").document(uid).get().await().exists()
            } catch (_: Exception) {
                false
            }

            val batch = db.batch()
            if (!existingUser.exists()) {
                batch.set(
                    usernameRef,
                    mapOf(
                        "uid" to uid,
                        "username" to username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val userRef = db.collection("users").document(uid)
            batch.set(
                userRef,
                mapOf(
                    "uid" to uid,
                    "fullName" to trimmedName,
                    "username" to username,
                    "usernameLower" to username.lowercase(Locale.US),
                    "nameLower" to trimmedName.lowercase(Locale.US),
                    "bio" to trimmedBio,
                    "avatarData" to avatarData,
                    "avatarUrl" to avatarUrl.take(500),
                    "online" to true,
                    "blocked" to false,
                    "role" to if (isAlreadyAdmin) "admin" else "user",
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val privateRef = userRef.collection("private").document("account")
            batch.set(
                privateRef,
                mapOf(
                    "email" to email.take(254),
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/onboarding")
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        current: UserProfile,
        fullName: String,
        rawUsername: String,
        bio: String,
        avatarData: String,
        avatarUrl: String
    ): Result<Unit> {
        val trimmedName = fullName.trim().take(60)
        val newUsername = ChatIds.sanitizeUsername(rawUsername)
        val trimmedBio = bio.trim().take(180)
        return try {
            val uid = requireUserId()
            check(current.effectiveUid == uid) { "Unauthorized profile update." }
            require(trimmedName.isNotEmpty()) { "Name cannot be empty." }
            require(ChatIds.isValidUsername(newUsername)) { "Username must be 3–24 characters." }
            require(avatarData.length <= 180_000) { "Profile picture is too large." }

            val batch = db.batch()
            if (newUsername != current.username) {
                val newRef = db.collection("usernames").document(newUsername)
                val snap = newRef.get().await()
                if (snap.exists() && snap.getString("uid") != uid) {
                    return Result.failure(IllegalStateException("@$newUsername is already taken."))
                }
                batch.set(
                    newRef,
                    mapOf(
                        "uid" to uid,
                        "username" to newUsername,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                if (current.username.isNotBlank()) {
                    batch.delete(db.collection("usernames").document(current.username))
                }
            }
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "fullName" to trimmedName,
                    "username" to newUsername,
                    "usernameLower" to newUsername.lowercase(Locale.US),
                    "nameLower" to trimmedName.lowercase(Locale.US),
                    "bio" to trimmedBio,
                    "avatarData" to avatarData,
                    "avatarUrl" to avatarUrl.take(500),
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${current.effectiveUid}")
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            userRef.update(
                mapOf(
                    "online" to online,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPref(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/private/account"
        return try {
            val ref = db.collection("users").document(uid).collection("private").document("account")
            ref.update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------- Admin RBAC Verification & Moderation ----------

    suspend fun verifyAndBootstrapAdmin(): Result<Boolean> {
        return try {
            val uid = requireUserId()
            val adminRef = db.collection("admins").document(uid)
            val existing = adminRef.get().await()
            if (!existing.exists()) {
                // Only succeeds if Firestore server-side rules verify the authorized owner account
                adminRef.set(
                    mapOf(
                        "uid" to uid,
                        "role" to "admin",
                        "label" to "Connectly Admin",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            syncAdminRoleOnProfile(uid)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admins/bootstrap")
            Result.failure(IllegalStateException("This account is not authorized to access the Admin Dashboard."))
        }
    }

    suspend fun tryAutoBootstrapAdmin(): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.success(false)
        return try {
            val adminRef = db.collection("admins").document(uid)
            val existing = adminRef.get().await()
            if (!existing.exists()) {
                adminRef.set(
                    mapOf(
                        "uid" to uid,
                        "role" to "admin",
                        "label" to "Connectly Admin",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            syncAdminRoleOnProfile(uid)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.success(false)
            } else {
                Result.failure(e)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncAdminRoleOnProfile(uid: String) {
        val userRef = db.collection("users").document(uid)
        val userSnap = userRef.get().await()
        if (userSnap.exists() && userSnap.getString("role") != "admin") {
            userRef.update(
                mapOf(
                    "role" to "admin",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun setUserBlocked(targetUid: String, blocked: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf(
                    "blocked" to blocked,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------- Friend & Chat Requests ----------

    fun observeMyRequests(uid: String): Flow<List<FriendRequest>> =
        db.collection("friend_requests")
            .whereArrayContains("participants", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "friend_requests", uid)
                throw err
            }

    fun observeAllRequestsForAdmin(adminUid: String): Flow<List<FriendRequest>> =
        db.collection("friend_requests")
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "friend_requests", adminUid)
                throw err
            }

    suspend fun sendFriendRequest(me: UserProfile, target: UserProfile): Result<Unit> {
        val fromUid = me.effectiveUid
        val toUid = target.effectiveUid
        val reqId = ChatIds.requestId(fromUid, toUid)
        val path = "friend_requests/$reqId"
        return try {
            requireUserId()
            require(fromUid != toUid) { "Cannot send a request to yourself." }
            val ref = db.collection("friend_requests").document(reqId)
            val batch = db.batch()
            batch.set(
                ref,
                mapOf(
                    "fromUid" to fromUid,
                    "toUid" to toUid,
                    "fromName" to me.fullName.take(60),
                    "fromUsername" to me.username,
                    "fromAvatarData" to me.avatarData,
                    "fromAvatarUrl" to me.avatarUrl.take(500),
                    "toName" to target.fullName.take(60),
                    "toUsername" to target.username,
                    "toAvatarData" to target.avatarData,
                    "toAvatarUrl" to target.avatarUrl.take(500),
                    "participants" to listOf(fromUid, toUid),
                    "status" to "pending",
                    "adminOrigin" to me.isAdminRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifRef = db.collection("notifications").document()
            batch.set(
                notifRef,
                mapOf(
                    "recipientId" to toUid,
                    "senderId" to fromUid,
                    "senderName" to me.fullName.take(60),
                    "senderRole" to if (me.isAdminRole) "admin" else "user",
                    "type" to "friend_request",
                    "title" to if (me.isAdminRole) "Admin Chat Request" else "New Friend Request",
                    "body" to "${me.fullName} (@${me.username}) wants to connect.",
                    "targetId" to reqId,
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToRequest(request: FriendRequest, accept: Boolean, me: UserProfile?): Result<String?> {
        val reqId = request.id.ifBlank { ChatIds.requestId(request.fromUid, request.toUid) }
        val path = "friend_requests/$reqId"
        return try {
            val myUid = requireUserId()
            val newStatus = if (accept) "accepted" else "rejected"
            db.collection("friend_requests").document(reqId).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            var chatId: String? = null
            if (accept && me != null) {
                val peerUid = if (request.fromUid == myUid) request.toUid else request.fromUid
                if (request.fromUid == myUid || request.toUid == myUid) {
                    val peerSnap = db.collection("users").document(peerUid).get().await()
                    val peer = peerSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    if (peer != null) {
                        chatId = ensureChatExists(me, peer).getOrNull()
                    }
                    sendNotification(
                        recipientId = peerUid,
                        me = me,
                        type = "request_accepted",
                        title = "Request Accepted",
                        body = "${me.fullName} (@${me.username}) accepted your request.",
                        targetId = chatId ?: reqId
                    )
                }
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---------- Private Chats & Real-Time Messages ----------

    fun observeMyChats(uid: String): Flow<List<ChatConversation>> =
        db.collection("chats")
            .whereArrayContains("participantIds", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "chats", uid)
                throw err
            }

    fun observeChat(chatId: String, uid: String): Flow<ChatConversation?> =
        db.collection("chats").document(chatId).snapshots()
            .map { snap ->
                snap.toObject(ChatConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { err ->
                handleStreamError(err, OperationType.GET, "chats/$chatId", uid)
                throw err
            }

    fun observeMessages(chatId: String, myUid: String): Flow<List<ChatMessage>> =
        db.collection("chats").document(chatId).collection("messages")
            .whereArrayContains("participantIds", myUid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 1000, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "chats/$chatId/messages", myUid)
                throw err
            }

    suspend fun ensureChatExists(me: UserProfile, peer: UserProfile): Result<String> {
        val myUid = me.effectiveUid
        val peerUid = peer.effectiveUid
        val chatId = ChatIds.pairChatId(myUid, peerUid)
        val path = "chats/$chatId"
        return try {
            requireUserId()
            val ref = db.collection("chats").document(chatId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val pair = listOf(me, peer).sortedBy { it.effectiveUid }
                val userA = pair[0]
                val userB = pair[1]
                val adminChat = userA.isAdminRole || userB.isAdminRole
                ref.set(
                    mapOf(
                        "participantIds" to listOf(userA.effectiveUid, userB.effectiveUid),
                        "userAUid" to userA.effectiveUid,
                        "userAName" to userA.fullName.ifBlank { "Connectly User" }.take(60),
                        "userAUsername" to userA.username,
                        "userAAvatarData" to userA.avatarData,
                        "userAAvatarUrl" to userA.avatarUrl.take(500),
                        "userARole" to if (userA.isAdminRole) "admin" else "user",
                        "userATyping" to false,
                        "userBUid" to userB.effectiveUid,
                        "userBName" to userB.fullName.ifBlank { "Connectly User" }.take(60),
                        "userBUsername" to userB.username,
                        "userBAvatarData" to userB.avatarData,
                        "userBAvatarUrl" to userB.avatarUrl.take(500),
                        "userBRole" to if (userB.isAdminRole) "admin" else "user",
                        "userBTyping" to false,
                        "adminChat" to adminChat,
                        "lastMessageText" to "",
                        "lastMessageType" to "none",
                        "lastMessageSenderId" to "",
                        "lastMessageStatus" to "none",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatConversation,
        me: UserProfile,
        type: String,
        text: String,
        mediaData: String = "",
        mediaDurationSec: Int = 0
    ): Result<Unit> {
        val chatId = chat.id
        val myUid = me.effectiveUid
        val peerUid = chat.peerUid(myUid)
        val preview = when (type) {
            "image" -> if (text.isNotBlank()) "📷 $text" else "📷 Photo"
            "voice" -> "🎤 Voice message (${TimeFormatters.formatDuration(mediaDurationSec)})"
            else -> text
        }.take(300)
        val path = "chats/$chatId/messages"
        return try {
            requireUserId()
            require(type in listOf("text", "image", "voice")) { "Invalid message type." }
            if (type == "text") require(text.isNotBlank()) { "Message cannot be empty." }
            val senderRole = if (me.isAdminRole) "admin" else "user"
            val msgRef = db.collection("chats").document(chatId).collection("messages").document()
            val chatRef = db.collection("chats").document(chatId)
            val batch = db.batch()
            batch.set(
                msgRef,
                mapOf(
                    "senderId" to myUid,
                    "senderName" to me.fullName.take(60),
                    "senderRole" to senderRole,
                    "receiverId" to peerUid,
                    "participantIds" to listOf(myUid, peerUid),
                    "type" to type,
                    "text" to text.trim().take(2000),
                    "mediaData" to mediaData,
                    "mediaDurationSec" to mediaDurationSec.coerceIn(0, 120),
                    "status" to "sent",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            val typingField = if (chat.isUserA(myUid)) "userATyping" else "userBTyping"
            batch.update(
                chatRef,
                mapOf(
                    typingField to false,
                    "lastMessageText" to preview,
                    "lastMessageType" to type,
                    "lastMessageSenderId" to myUid,
                    "lastMessageStatus" to "sent",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            sendNotification(
                recipientId = peerUid,
                me = me,
                type = if (me.isAdminRole) "admin_message" else "message",
                title = if (me.isAdminRole) "Official Admin • ${me.fullName}" else me.fullName,
                body = preview.take(220),
                targetId = chatId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTyping(chat: ChatConversation, myUid: String, typing: Boolean): Result<Unit> {
        val chatId = chat.id
        if (chatId.isBlank()) return Result.success(Unit)
        return try {
            val field = if (chat.isUserA(myUid)) "userATyping" else "userBTyping"
            db.collection("chats").document(chatId).update(
                mapOf(
                    field to typing,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markMessagesSeen(chat: ChatConversation, myUid: String, unseenMessages: List<ChatMessage>): Result<Unit> {
        val pending = unseenMessages.filter { it.receiverId == myUid && it.status != "seen" && it.id.isNotBlank() }
        if (pending.isEmpty()) return Result.success(Unit)
        val chatId = chat.id
        return try {
            val batch = db.batch()
            pending.take(20).forEach { msg ->
                val ref = db.collection("chats").document(chatId).collection("messages").document(msg.id)
                val updates = mutableMapOf<String, Any>(
                    "status" to "seen",
                    "seenAt" to FieldValue.serverTimestamp()
                )
                if (msg.deliveredAt == null) {
                    updates["deliveredAt"] = FieldValue.serverTimestamp()
                }
                batch.update(ref, updates)
            }
            if (chat.lastMessageSenderId != myUid && chat.lastMessageStatus != "seen") {
                batch.update(
                    db.collection("chats").document(chatId),
                    mapOf(
                        "lastMessageStatus" to "seen",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages")
            Result.failure(e)
        }
    }

    // ---------- Notifications ----------

    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("recipientId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { err ->
                handleStreamError(err, OperationType.LIST, "notifications", uid)
                throw err
            }

    private suspend fun sendNotification(
        recipientId: String,
        me: UserProfile,
        type: String,
        title: String,
        body: String,
        targetId: String
    ) {
        try {
            db.collection("notifications").document().set(
                mapOf(
                    "recipientId" to recipientId,
                    "senderId" to me.effectiveUid,
                    "senderName" to me.fullName.take(60),
                    "senderRole" to if (me.isAdminRole) "admin" else "user",
                    "type" to type,
                    "title" to title.take(100),
                    "body" to body.take(220),
                    "targetId" to targetId.take(128),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Non-fatal: notification feed failure should not block primary messaging
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("notifications").document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }

    suspend fun markAllNotificationsRead(notifications: List<AppNotification>): Result<Unit> {
        val unread = notifications.filter { !it.read && it.id.isNotBlank() }
        if (unread.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            unread.take(40).forEach {
                batch.update(db.collection("notifications").document(it.id), mapOf("read" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }
    }
}
