package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.ChatConversation
import com.example.data.ChatMessage
import com.example.data.MediaHelper
import com.example.data.TimeFormatters
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.VoiceNotePlayer
import com.example.data.VoiceNoteRecorder
import com.example.ui.components.AdminBadge
import com.example.ui.components.AvatarView
import com.example.ui.components.EmojiPickerBar
import com.example.ui.components.StatusTicks
import com.example.ui.components.VoiceNoteBubble
import com.example.ui.theme.AdminBubbleBg
import com.example.ui.theme.AmberAdmin
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CoralError
import com.example.ui.theme.IncomingBubble
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.OutgoingBubbleEnd
import com.example.ui.theme.OutgoingBubbleStart
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ChatRoomScreen(
    myProfile: UserProfile,
    chat: ChatConversation?,
    messagesState: UiState<List<ChatMessage>>,
    peerOnline: Boolean?,
    sending: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSendText: (ChatConversation, String) -> Unit,
    onSendImage: (ChatConversation, String) -> Unit,
    onSendVoice: (ChatConversation, String, Int) -> Unit,
    onTypingChanged: (ChatConversation, Boolean) -> Unit,
    onMarkSeen: (ChatConversation, List<ChatMessage>) -> Unit,
    onClearError: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myUid = myProfile.effectiveUid

    var draft by remember { mutableStateOf("") }
    var showEmojis by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var mediaError by remember { mutableStateOf<String?>(null) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }

    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoiceNotePlayer(context) }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            voicePlayer.stop()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val active = chat ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = MediaHelper.compressUriToBase64(context, uri, maxDimension = 900, maxBase64Chars = 340_000)
                res.fold(
                    onSuccess = { b64 ->
                        mediaError = null
                        onSendImage(active, b64)
                    },
                    onFailure = { mediaError = it.message ?: "Image could not be sent." }
                )
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceRecorder.start().fold(
                onSuccess = { isRecording = true; mediaError = null },
                onFailure = { mediaError = "Unable to start microphone recording." }
            )
        } else {
            mediaError = "Microphone permission is needed for voice messages."
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, chat?.id) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
            chat?.let { onMarkSeen(it, messages) }
        }
    }

    val isPeerAdmin = chat?.peerRole(myUid) == "admin"
    val showAdminBanner = chat?.adminChat == true && !myProfile.isAdminRole

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Header
        Surface(color = ObsidianSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                if (chat != null) {
                    AvatarView(
                        name = chat.peerName(myUid),
                        avatarData = chat.peerAvatarData(myUid),
                        avatarUrl = chat.peerAvatarUrl(myUid),
                        size = 44.dp,
                        online = peerOnline,
                        isAdmin = isPeerAdmin
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = chat.peerName(myUid),
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isPeerAdmin) {
                                Spacer(Modifier.width(6.dp))
                                AdminBadge(label = "Admin", compact = true)
                            }
                        }
                        Text(
                            text = when {
                                chat.isPeerTyping(myUid) -> "typing…"
                                peerOnline == true -> "Online • @${chat.peerUsername(myUid)}"
                                else -> "Offline • @${chat.peerUsername(myUid)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                chat.isPeerTyping(myUid) -> MintSecondary
                                peerOnline == true -> OnlineGreen
                                else -> TextSecondary
                            }
                        )
                    }
                }
            }
        }

        // Transparent Admin Messaging Banner
        if (showAdminBanner) {
            Surface(
                color = AmberSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = AmberAdmin.copy(alpha = 0.4f))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = AmberAdmin, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "You are chatting with an official Connectly Admin.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberAdmin,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Messages List
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> CircularProgressIndicator(color = IndigoPrimary, modifier = Modifier.align(Alignment.Center))
                is UiState.Error -> Text(
                    messagesState.message,
                    color = CoralError,
                    modifier = Modifier.align(Alignment.Center).padding(20.dp)
                )
                is UiState.Success -> {
                    if (messages.isEmpty()) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Say hello 👋", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Private messages here are only visible to you and this person.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                MessageBubble(
                                    message = msg,
                                    isOutgoing = msg.senderId == myUid,
                                    isPlayingVoice = playingMsgId == msg.id,
                                    onToggleVoice = {
                                        voicePlayer.playOrStop(msg.id, msg.mediaData) { playingMsgId = it }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        val bannerErr = mediaError ?: error
        if (bannerErr != null) {
            Surface(color = CoralError.copy(alpha = 0.16f), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(bannerErr, color = CoralError, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { mediaError = null; onClearError() }) {
                        Text("✕", color = CoralError)
                    }
                }
            }
        }

        AnimatedVisibility(visible = showEmojis) {
            EmojiPickerBar(onEmojiSelected = { emoji ->
                draft += emoji
                chat?.let { onTypingChanged(it, draft.isNotBlank()) }
            })
        }

        // Composer Bar
        Surface(color = ObsidianSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                IconButton(
                    onClick = { showEmojis = !showEmojis },
                    modifier = Modifier.testTag("toggle_emoji_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEmotions,
                        contentDescription = "Emojis",
                        tint = if (showEmojis) MintSecondary else TextSecondary
                    )
                }
                IconButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.testTag("attach_image_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = "Send image", tint = TextSecondary)
                }
                OutlinedTextField(
                    value = draft,
                    onValueChange = {
                        draft = it.take(2000)
                        chat?.let { c -> onTypingChanged(c, draft.isNotBlank()) }
                    },
                    placeholder = {
                        Text(if (isRecording) "Recording voice note…" else "Message…", color = if (isRecording) CoralError else TextSecondary)
                    },
                    enabled = !isRecording && !myProfile.blocked,
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianBg,
                        unfocusedContainerColor = ObsidianBg,
                        focusedBorderColor = IndigoPrimary,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input")
                )
                Spacer(Modifier.width(6.dp))

                val activeChat = chat
                if (draft.isNotBlank() && !isRecording) {
                    IconButton(
                        enabled = !sending && activeChat != null && !myProfile.blocked,
                        onClick = {
                            if (activeChat != null) {
                                val textToSend = draft
                                draft = ""
                                showEmojis = false
                                onSendText(activeChat, textToSend)
                            }
                        },
                        modifier = Modifier
                            .testTag("send_message_button")
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(IndigoPrimary, MintSecondary)))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = Color.White)
                    }
                } else {
                    IconButton(
                        enabled = !sending && activeChat != null && !myProfile.blocked,
                        onClick = {
                            if (isRecording) {
                                isRecording = false
                                scope.launch {
                                    val res = voiceRecorder.stopAndEncodeBase64()
                                    res.fold(
                                        onSuccess = { (b64, dur) ->
                                            if (activeChat != null) onSendVoice(activeChat, b64, dur)
                                        },
                                        onFailure = { mediaError = it.message ?: "Voice note failed." }
                                    )
                                }
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    voiceRecorder.start().fold(
                                        onSuccess = { isRecording = true; mediaError = null },
                                        onFailure = { mediaError = "Unable to start microphone recording." }
                                    )
                                } else {
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        modifier = Modifier
                            .testTag("voice_record_button")
                            .clip(CircleShape)
                            .background(if (isRecording) CoralError else IndigoPrimary)
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isRecording) "Stop and send voice note" else "Record voice note",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isOutgoing: Boolean,
    isPlayingVoice: Boolean,
    onToggleVoice: () -> Unit
) {
    val isFromAdmin = message.senderRole == "admin" && !isOutgoing
    val alignment = if (isOutgoing) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isOutgoing) 18.dp else 4.dp,
        bottomEnd = if (isOutgoing) 4.dp else 18.dp
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
        Box(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(bubbleShape)
                .then(
                    when {
                        isOutgoing -> Modifier.background(Brush.linearGradient(listOf(OutgoingBubbleStart, OutgoingBubbleEnd)))
                        isFromAdmin -> Modifier
                            .background(AdminBubbleBg)
                            .border(1.dp, AmberAdmin.copy(alpha = 0.5f), bubbleShape)
                        else -> Modifier.background(IncomingBubble)
                    }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column {
                if (isFromAdmin) {
                    AdminBadge(label = "Official Admin", compact = true)
                    Spacer(Modifier.height(4.dp))
                }
                when (message.type) {
                    "image" -> {
                        val bmp = remember(message.mediaData) { MediaHelper.decodeBase64Bitmap(message.mediaData) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                        if (message.text.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                    "voice" -> {
                        VoiceNoteBubble(
                            durationSec = message.mediaDurationSec,
                            isPlaying = isPlayingVoice,
                            isOutgoing = isOutgoing,
                            onTogglePlay = onToggleVoice
                        )
                    }
                    else -> {
                        Text(message.text, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                    }
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = TimeFormatters.formatTime(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOutgoing) Color.White.copy(alpha = 0.78f) else TextMuted
                    )
                    if (isOutgoing) {
                        Spacer(Modifier.width(4.dp))
                        StatusTicks(status = message.status)
                    }
                }
            }
        }
    }
}
