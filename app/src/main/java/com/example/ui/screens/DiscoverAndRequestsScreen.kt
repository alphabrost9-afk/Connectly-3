package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FriendRequest
import com.example.data.TimeFormatters
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.AdminBadge
import com.example.ui.components.AvatarView
import com.example.ui.components.OnlinePill
import com.example.ui.theme.AmberAdmin
import com.example.ui.theme.CoralError
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DiscoverAndRequestsScreen(
    myProfile: UserProfile,
    directoryState: UiState<List<UserProfile>>,
    requestsState: UiState<List<FriendRequest>>,
    searchQuery: String,
    feedback: String?,
    onSearchChange: (String) -> Unit,
    onSendRequest: (UserProfile) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit,
    onOpenChatWith: (UserProfile) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val myUid = myProfile.effectiveUid

    val allRequests = (requestsState as? UiState.Success)?.data.orEmpty()
    val pendingIncoming = remember(allRequests, myUid) {
        allRequests.filter { it.toUid == myUid && it.status == "pending" }
    }
    val pendingOutgoing = remember(allRequests, myUid) {
        allRequests.filter { it.fromUid == myUid && it.status == "pending" }
    }
    val acceptedUids = remember(allRequests, myUid) {
        allRequests.filter { it.status == "accepted" }
            .map { if (it.fromUid == myUid) it.toUid else it.fromUid }
            .toSet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Text("People", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)
        Text("Find friends by name or @username", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(modifier = Modifier.height(12.dp))

        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianBg,
            contentColor = IndigoPrimary
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Discover") },
                modifier = Modifier.testTag("tab_discover")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = {
                    val count = pendingIncoming.size
                    Text(if (count > 0) "Requests ($count)" else "Requests")
                },
                modifier = Modifier.testTag("tab_requests")
            )
        }

        if (feedback != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = IndigoPrimary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(feedback, color = TextPrimary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onClearFeedback, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        Text("OK", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selectedTab == 0) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search @username or name…", color = TextSecondary) },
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
                    .testTag("people_search_input")
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (directoryState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = IndigoPrimary)
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(directoryState.message, color = CoralError)
                }
                is UiState.Success -> {
                    val q = searchQuery.trim().removePrefix("@").lowercase()
                    val filtered = directoryState.data.filter { user ->
                        user.effectiveUid != myUid && (
                            q.isEmpty() ||
                                user.usernameLower.contains(q) ||
                                user.nameLower.contains(q)
                            )
                    }
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No users match \"$searchQuery\".", color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(filtered, key = { it.effectiveUid }) { user ->
                                val incoming = pendingIncoming.firstOrNull { it.fromUid == user.effectiveUid }
                                val outgoing = pendingOutgoing.firstOrNull { it.toUid == user.effectiveUid }
                                val isFriend = acceptedUids.contains(user.effectiveUid)
                                UserDirectoryCard(
                                    user = user,
                                    isAdminViewer = myProfile.isAdminRole,
                                    isFriend = isFriend,
                                    hasIncoming = incoming != null,
                                    hasOutgoing = outgoing != null,
                                    onAddClick = { onSendRequest(user) },
                                    onAcceptClick = { incoming?.let { onRespondRequest(it, true) } },
                                    onMessageClick = { onOpenChatWith(user) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            when (requestsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = IndigoPrimary)
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(requestsState.message, color = CoralError)
                }
                is UiState.Success -> {
                    if (pendingIncoming.isEmpty() && pendingOutgoing.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No pending friend requests right now.", color = TextSecondary)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            if (pendingIncoming.isNotEmpty()) {
                                item {
                                    Text("Incoming", style = MaterialTheme.typography.titleSmall, color = MintSecondary)
                                }
                                items(pendingIncoming, key = { it.id }) { req ->
                                    IncomingRequestCard(
                                        req = req,
                                        onAccept = { onRespondRequest(req, true) },
                                        onReject = { onRespondRequest(req, false) }
                                    )
                                }
                            }
                            if (pendingOutgoing.isNotEmpty()) {
                                item {
                                    Spacer(Modifier.height(6.dp))
                                    Text("Sent", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                                }
                                items(pendingOutgoing, key = { it.id }) { req ->
                                    Surface(
                                        color = ObsidianSurface,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, ObsidianBorder.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AvatarView(req.toName, req.toAvatarData, req.toAvatarUrl, size = 46.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(req.toName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                Text("@${req.toUsername}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                Text("Sent ${TimeFormatters.formatDateTime(req.createdAt)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                            }
                                            Icon(Icons.Filled.HourglassTop, contentDescription = "Pending", tint = AmberAdmin, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserDirectoryCard(
    user: UserProfile,
    isAdminViewer: Boolean,
    isFriend: Boolean,
    hasIncoming: Boolean,
    hasOutgoing: Boolean,
    onAddClick: () -> Unit,
    onAcceptClick: () -> Unit,
    onMessageClick: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarView(
                    name = user.fullName,
                    avatarData = user.avatarData,
                    avatarUrl = user.avatarUrl,
                    size = 52.dp,
                    online = user.online,
                    isAdmin = user.isAdminRole
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (user.isAdminRole) {
                            Spacer(Modifier.width(6.dp))
                            AdminBadge(label = "Admin", compact = true)
                        }
                    }
                    Text("@${user.username}", style = MaterialTheme.typography.labelMedium, color = MintSecondary)
                    if (user.bio.isNotBlank()) {
                        Text(
                            text = user.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OnlinePill(online = user.online)
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                when {
                    isFriend || isAdminViewer || user.isAdminRole -> {
                        Button(
                            onClick = onMessageClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("message_user_${user.username}")
                        ) {
                            Icon(Icons.Filled.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (user.isAdminRole) "Message Admin" else "Chat")
                        }
                    }
                    hasIncoming -> {
                        Button(
                            onClick = onAcceptClick,
                            colors = ButtonDefaults.buttonColors(containerColor = OnlineGreen, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Accept Request", fontWeight = FontWeight.Bold)
                        }
                    }
                    hasOutgoing -> {
                        OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Filled.HourglassTop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pending")
                        }
                    }
                    else -> {
                        Button(
                            onClick = onAddClick,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("add_friend_${user.username}")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Request")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestCard(
    req: FriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (req.adminOrigin) AmberAdmin.copy(alpha = 0.5f) else ObsidianBorder.copy(alpha = 0.55f),
                RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarView(req.fromName, req.fromAvatarData, req.fromAvatarUrl, size = 50.dp, isAdmin = req.adminOrigin)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(req.fromName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (req.adminOrigin) {
                            Spacer(Modifier.width(6.dp))
                            AdminBadge(label = "Official Admin", compact = true)
                        }
                    }
                    Text("@${req.fromUsername}", style = MaterialTheme.typography.labelMedium, color = MintSecondary)
                    Text(
                        text = "Requested ${TimeFormatters.formatDateTime(req.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("reject_request_${req.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, tint = CoralError, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reject", color = CoralError)
                }
                Button(
                    onClick = onAccept,
                    colors = ButtonDefaults.buttonColors(containerColor = OnlineGreen, contentColor = ObsidianBg),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("accept_request_${req.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Accept", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
