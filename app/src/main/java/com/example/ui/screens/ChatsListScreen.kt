package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ChatConversation
import com.example.data.TimeFormatters
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AdminBadge
import com.example.ui.components.AvatarView
import com.example.ui.components.StatusTicks
import com.example.ui.theme.CoralError
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ChatsListScreen(
    myProfile: UserProfile,
    chatsState: UiState<List<ChatConversation>>,
    onlineByUid: Map<String, Boolean>,
    onChatClick: (String) -> Unit,
    onDiscoverClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    val myUid = myProfile.effectiveUid

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Connectly", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
                Text("@${myProfile.username}", style = MaterialTheme.typography.labelMedium, color = MintSecondary)
            }
            if (myProfile.isAdminRole) {
                AdminBadge(label = "Admin Mode")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search conversations…", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianSurface,
                unfocusedContainerColor = ObsidianSurface,
                focusedBorderColor = IndigoPrimary,
                unfocusedBorderColor = ObsidianBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chats_search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        when (chatsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = IndigoPrimary)
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(chatsState.message, color = CoralError, textAlign = TextAlign.Center)
                }
            }
            is UiState.Success -> {
                val filtered = remember(chatsState.data, search, myUid) {
                    val q = search.trim().lowercase()
                    if (q.isEmpty()) chatsState.data
                    else chatsState.data.filter {
                        it.peerName(myUid).lowercase().contains(q) ||
                            it.peerUsername(myUid).lowercase().contains(q) ||
                            it.lastMessageText.lowercase().contains(q)
                    }
                }
                if (filtered.isEmpty()) {
                    EmptyChatsView(onDiscoverClick = onDiscoverClick)
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { chat ->
                            ChatListItem(
                                chat = chat,
                                myUid = myUid,
                                isPeerOnline = onlineByUid[chat.peerUid(myUid)],
                                onClick = { onChatClick(chat.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatListItem(
    chat: ChatConversation,
    myUid: String,
    isPeerOnline: Boolean?,
    onClick: () -> Unit
) {
    val peerName = chat.peerName(myUid)
    val peerUsername = chat.peerUsername(myUid)
    val isPeerAdmin = chat.peerRole(myUid) == "admin"
    val isTyping = chat.isPeerTyping(myUid)
    val sentByMe = chat.lastMessageSenderId == myUid

    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_item_${chat.id}")
            .clip(RoundedCornerShape(20.dp))
            .border(
                1.dp,
                if (isPeerAdmin) Color(0xFFF59E0B).copy(alpha = 0.35f) else ObsidianBorder.copy(alpha = 0.55f),
                RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarView(
                name = peerName,
                avatarData = chat.peerAvatarData(myUid),
                avatarUrl = chat.peerAvatarUrl(myUid),
                size = 54.dp,
                online = isPeerOnline,
                isAdmin = isPeerAdmin
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isPeerAdmin) {
                            Spacer(modifier = Modifier.width(6.dp))
                            AdminBadge(label = "Admin", compact = true)
                        }
                    }
                    Text(
                        text = TimeFormatters.formatRelativeShort(chat.lastMessageAt ?: chat.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isTyping) {
                        Text(
                            text = "typing…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        if (sentByMe && chat.lastMessageType != "none") {
                            StatusTicks(status = chat.lastMessageStatus)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = chat.lastMessageText.ifBlank { "@$peerUsername • Start chatting" },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatsView(onDiscoverClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_chats),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(32.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "No conversations yet",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Search users by @username or name and send a friend request to start chatting.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onDiscoverClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("empty_find_people_button")
        ) {
            Icon(Icons.Filled.AddComment, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Find People")
        }
    }
}
