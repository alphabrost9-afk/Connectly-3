package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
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
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AdminDashboardScreen(
    adminProfile: UserProfile,
    usersState: UiState<List<UserProfile>>,
    requestsState: UiState<List<FriendRequest>>,
    searchQuery: String,
    feedback: String?,
    onSearchChange: (String) -> Unit,
    onToggleBlock: (UserProfile) -> Unit,
    onInitiateChat: (UserProfile) -> Unit,
    onRespondRequest: (FriendRequest, Boolean) -> Unit,
    onClearFeedback: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val requests = (requestsState as? UiState.Success)?.data.orEmpty()
    val totalUsers = users.size
    val onlineUsers = users.count { it.online }
    val offlineUsers = (totalUsers - onlineUsers).coerceAtLeast(0)
    val blockedUsers = users.count { it.blocked }
    val pendingRequests = requests.count { it.status == "pending" }

    val filteredUsers = remember(users, searchQuery) {
        val q = searchQuery.trim().removePrefix("@").lowercase()
        if (q.isEmpty()) users
        else users.filter {
            it.nameLower.contains(q) || it.usernameLower.contains(q)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Admin Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, AmberAdmin.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_admin_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(ObsidianBg.copy(alpha = 0.9f), ObsidianBg.copy(alpha = 0.45f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    AdminBadge(label = "Authorized Admin Dashboard")
                    Spacer(Modifier.height(8.dp))
                    Text("Connectly Control Center", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("Real-time users, presence & request moderation", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }

        // KPI Metric Grid (real-time counts)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("Total Users", totalUsers.toString(), Icons.Filled.Group, IndigoPrimary, Modifier.weight(1f))
                KpiCard("Online", onlineUsers.toString(), Icons.Filled.Wifi, OnlineGreen, Modifier.weight(1f))
                KpiCard("Offline", offlineUsers.toString(), Icons.Filled.WifiOff, TextSecondary, Modifier.weight(1f))
            }
        }

        // Live Analytics Chart Card
        item {
            AdminStatsChartCard(
                total = totalUsers,
                online = onlineUsers,
                offline = offlineUsers,
                blocked = blockedUsers,
                pendingRequests = pendingRequests
            )
        }

        if (feedback != null) {
            item {
                Surface(
                    color = AmberAdmin.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(feedback, color = AmberAdmin, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = onClearFeedback, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                            Text("OK", style = MaterialTheme.typography.labelSmall, color = AmberAdmin)
                        }
                    }
                }
            }
        }

        // Section Tabs: Users Table / Requests
        item {
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = ObsidianBg,
                contentColor = AmberAdmin
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Users ($totalUsers)") },
                    modifier = Modifier.testTag("admin_tab_users")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Requests ($pendingRequests)") },
                    modifier = Modifier.testTag("admin_tab_requests")
                )
            }
        }

        if (selectedTab == 0) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Search users by name or @username…", color = TextSecondary) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = AmberAdmin,
                        unfocusedBorderColor = ObsidianBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_users_search_input")
                )
            }

            when (usersState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AmberAdmin)
                    }
                }
                is UiState.Error -> item {
                    Text(usersState.message, color = CoralError, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    // Horizontal Scrollable Structured Table Header (Responsive Tablet/Desktop + Mobile)
                    item {
                        Surface(
                            color = ObsidianSurfaceHigh,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .horizontalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                ) {
                                    Text("USER", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(210.dp))
                                    Text("STATUS", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(96.dp))
                                    Text("CREATED DATE", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(116.dp))
                                    Text("REGISTERED AT", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(156.dp))
                                    Text("LAST ACTIVE", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(156.dp))
                                    Text("ACTIONS", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.width(210.dp))
                                }
                                filteredUsers.forEach { user ->
                                    AdminUserTableRow(
                                        user = user,
                                        isSelf = user.effectiveUid == adminProfile.effectiveUid,
                                        onToggleBlock = { onToggleBlock(user) },
                                        onInitiateChat = { onInitiateChat(user) }
                                    )
                                }
                                if (filteredUsers.isEmpty()) {
                                    Text("No matching users found.", color = TextSecondary, modifier = Modifier.padding(vertical = 16.dp))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            when (requestsState) {
                is UiState.Loading -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AmberAdmin)
                    }
                }
                is UiState.Error -> item {
                    Text(requestsState.message, color = CoralError, modifier = Modifier.padding(16.dp))
                }
                is UiState.Success -> {
                    if (requests.isEmpty()) {
                        item {
                            Text("No friend or chat requests recorded yet.", color = TextSecondary, modifier = Modifier.padding(16.dp))
                        }
                    } else {
                        items(requests, key = { it.id }) { req ->
                            AdminRequestCard(
                                req = req,
                                onAccept = { onRespondRequest(req, true) },
                                onReject = { onRespondRequest(req, false) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, color = TextPrimary, fontWeight = FontWeight.ExtraBold)
            Text(title, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun AdminStatsChartCard(
    total: Int,
    online: Int,
    offline: Int,
    blocked: Int,
    pendingRequests: Int
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Donut Chart: Online vs Offline vs Blocked
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(110.dp)) {
                Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                    val strokeWidth = 14.dp.toPx()
                    val diameter = minOf(size.width, size.height)
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)
                    drawArc(
                        color = ObsidianSurfaceHigh,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    if (total > 0) {
                        val onlineSweep = (online.toFloat() / total) * 360f
                        val blockedSweep = (blocked.toFloat() / total) * 360f
                        val offlineSweep = (360f - onlineSweep - blockedSweep).coerceAtLeast(0f)
                        drawArc(
                            color = OnlineGreen,
                            startAngle = -90f,
                            sweepAngle = onlineSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        drawArc(
                            color = IndigoPrimary,
                            startAngle = -90f + onlineSweep,
                            sweepAngle = offlineSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        if (blockedSweep > 0f) {
                            drawArc(
                                color = CoralError,
                                startAngle = -90f + onlineSweep + offlineSweep,
                                sweepAngle = blockedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val pct = if (total > 0) ((online * 100) / total) else 0
                    Text("$pct%", style = MaterialTheme.typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                    Text("live", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Presence & Moderation", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                StatBar("Online", online, total.coerceAtLeast(1), OnlineGreen)
                StatBar("Offline", offline, total.coerceAtLeast(1), IndigoPrimary)
                StatBar("Blocked", blocked, total.coerceAtLeast(1), CoralError)
                StatBar("Pending Req.", pendingRequests, (pendingRequests + total).coerceAtLeast(1), AmberAdmin)
            }
        }
    }
}

@Composable
private fun StatBar(label: String, value: Int, maxVal: Int, color: Color) {
    val fraction = (value.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value.toString(), style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianSurfaceHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun AdminUserTableRow(
    user: UserProfile,
    isSelf: Boolean,
    onToggleBlock: () -> Unit,
    onInitiateChat: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(210.dp)) {
            AvatarView(user.fullName, user.avatarData, user.avatarUrl, size = 40.dp, online = user.online, isAdmin = user.isAdminRole)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(user.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("@${user.username}", style = MaterialTheme.typography.labelSmall, color = MintSecondary, maxLines = 1)
            }
        }
        Box(modifier = Modifier.width(96.dp)) {
            if (user.blocked) {
                Surface(color = CoralError.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                    Text("Blocked", color = CoralError, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            } else {
                OnlinePill(online = user.online)
            }
        }
        Text(TimeFormatters.formatDate(user.createdAt), style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(116.dp))
        Text(TimeFormatters.formatDateTime(user.createdAt), style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(156.dp))
        Text(TimeFormatters.formatDateTime(user.lastActiveAt), style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(156.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.width(210.dp)) {
            if (!isSelf) {
                Button(
                    onClick = onInitiateChat,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("admin_chat_${user.username}")
                ) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "Chat", modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Chat", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onToggleBlock,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("admin_block_${user.username}")
                ) {
                    Icon(
                        imageVector = if (user.blocked) Icons.Filled.CheckCircle else Icons.Filled.Block,
                        contentDescription = if (user.blocked) "Unblock" else "Block",
                        tint = if (user.blocked) OnlineGreen else CoralError,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (user.blocked) "Unblock" else "Block",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (user.blocked) OnlineGreen else CoralError
                    )
                }
            } else {
                AdminBadge(label = "You (Admin)", compact = true)
            }
        }
    }
}

@Composable
private fun AdminRequestCard(
    req: FriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        color = ObsidianSurface,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    AvatarView(req.fromName, req.fromAvatarData, req.fromAvatarUrl, size = 44.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("${req.fromName} → ${req.toName}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("@${req.fromUsername} to @${req.toUsername}", style = MaterialTheme.typography.labelSmall, color = MintSecondary)
                        Text("Requested: ${TimeFormatters.formatDateTime(req.createdAt)}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
                Surface(
                    color = when (req.status) {
                        "accepted" -> OnlineGreen.copy(alpha = 0.16f)
                        "rejected" -> CoralError.copy(alpha = 0.16f)
                        else -> AmberAdmin.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = req.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = when (req.status) {
                            "accepted" -> OnlineGreen
                            "rejected" -> CoralError
                            else -> AmberAdmin
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (req.status == "pending") {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = null, tint = CoralError, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reject", color = CoralError)
                    }
                    Button(
                        onClick = onAccept,
                        colors = ButtonDefaults.buttonColors(containerColor = OnlineGreen, contentColor = ObsidianBg),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Accept", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
