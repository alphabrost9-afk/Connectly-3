package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.theme.AmberAdmin
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.SessionViewModel
import com.example.viewmodel.SocialViewModel

enum class HomeTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    CHATS("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chats"),
    PEOPLE("People", Icons.Filled.Group, Icons.Outlined.Group, "nav_people"),
    ALERTS("Alerts", Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_alerts"),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile"),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
}

@Composable
fun HomeScaffold(
    myProfile: UserProfile,
    isAdmin: Boolean,
    sessionViewModel: SessionViewModel,
    chatViewModel: ChatViewModel,
    socialViewModel: SocialViewModel,
    adminViewModel: AdminViewModel?,
    onSignOut: () -> Unit
) {
    var activeTab by remember { mutableStateOf(HomeTab.CHATS) }
    val activeChatId by chatViewModel.activeChatId.collectAsStateWithLifecycle()
    val activeChat by chatViewModel.activeChat.collectAsStateWithLifecycle()
    val chatsState by chatViewModel.chatsState.collectAsStateWithLifecycle()
    val messagesState by chatViewModel.messagesState.collectAsStateWithLifecycle()
    val chatSending by chatViewModel.sending.collectAsStateWithLifecycle()
    val chatError by chatViewModel.error.collectAsStateWithLifecycle()

    val directoryState by socialViewModel.directoryState.collectAsStateWithLifecycle()
    val requestsState by socialViewModel.requestsState.collectAsStateWithLifecycle()
    val peopleSearch by socialViewModel.searchQuery.collectAsStateWithLifecycle()
    val socialFeedback by socialViewModel.feedback.collectAsStateWithLifecycle()

    val notificationsState by sessionViewModel.notificationsState.collectAsStateWithLifecycle()

    val onlineByUid = remember(directoryState) {
        (directoryState as? UiState.Success)?.data
            ?.associate { it.effectiveUid to it.online }
            .orEmpty()
    }

    val pendingReqCount = remember(requestsState, myProfile.effectiveUid) {
        (requestsState as? UiState.Success)?.data
            ?.count { it.toUid == myProfile.effectiveUid && it.status == "pending" } ?: 0
    }
    val unreadNotifCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
    }

    // If a private chat is open, show full-screen ChatRoomScreen
    if (activeChatId != null) {
        val peerOnline = activeChat?.let { onlineByUid[it.peerUid(myProfile.effectiveUid)] }
        ChatRoomScreen(
            myProfile = myProfile,
            chat = activeChat,
            messagesState = messagesState,
            peerOnline = peerOnline,
            sending = chatSending,
            error = chatError,
            onBack = { chatViewModel.selectChat(null) },
            onSendText = { chat, text -> chatViewModel.sendText(chat, myProfile, text) },
            onSendImage = { chat, b64 -> chatViewModel.sendImage(chat, myProfile, b64) },
            onSendVoice = { chat, b64, dur -> chatViewModel.sendVoice(chat, myProfile, b64, dur) },
            onTypingChanged = { chat, typing -> chatViewModel.onTypingChanged(chat, typing) },
            onMarkSeen = { chat, msgs -> chatViewModel.markSeen(chat, msgs) },
            onClearError = { chatViewModel.clearError() }
        )
        return
    }

    if (activeTab != HomeTab.CHATS) {
        BackHandler { activeTab = HomeTab.CHATS }
    }

    val tabs = remember(isAdmin) {
        if (isAdmin) listOf(HomeTab.CHATS, HomeTab.PEOPLE, HomeTab.ALERTS, HomeTab.PROFILE, HomeTab.ADMIN)
        else listOf(HomeTab.CHATS, HomeTab.PEOPLE, HomeTab.ALERTS, HomeTab.PROFILE)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.navigationBars,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEach { tab ->
                            val selected = activeTab == tab
                            val badgeCount = when (tab) {
                                HomeTab.PEOPLE -> pendingReqCount
                                HomeTab.ALERTS -> unreadNotifCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.coerceAtMost(99).toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (tab == HomeTab.ADMIN) AmberAdmin else MintSecondary,
                                    selectedTextColor = if (tab == HomeTab.ADMIN) AmberAdmin else TextPrimary,
                                    indicatorColor = if (tab == HomeTab.ADMIN) AmberAdmin.copy(alpha = 0.2f) else IndigoPrimary.copy(alpha = 0.28f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        tabs.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = if (tab == HomeTab.ADMIN) AmberAdmin else MintSecondary,
                                    selectedTextColor = if (tab == HomeTab.ADMIN) AmberAdmin else TextPrimary,
                                    indicatorColor = if (tab == HomeTab.ADMIN) AmberAdmin.copy(alpha = 0.2f) else IndigoPrimary.copy(alpha = 0.28f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        HomeTab.CHATS -> ChatsListScreen(
                            myProfile = myProfile,
                            chatsState = chatsState,
                            onlineByUid = onlineByUid,
                            onChatClick = { chatViewModel.selectChat(it) },
                            onDiscoverClick = { activeTab = HomeTab.PEOPLE }
                        )
                        HomeTab.PEOPLE -> DiscoverAndRequestsScreen(
                            myProfile = myProfile,
                            directoryState = directoryState,
                            requestsState = requestsState,
                            searchQuery = peopleSearch,
                            feedback = socialFeedback,
                            onSearchChange = { socialViewModel.setSearchQuery(it) },
                            onSendRequest = { target -> socialViewModel.sendRequest(myProfile, target) },
                            onRespondRequest = { req, accept ->
                                socialViewModel.respondToRequest(req, accept, myProfile) { chatId ->
                                    chatViewModel.selectChat(chatId)
                                }
                            },
                            onOpenChatWith = { target ->
                                socialViewModel.startChatWith(myProfile, target) { chatId ->
                                    chatViewModel.selectChat(chatId)
                                }
                            },
                            onClearFeedback = { socialViewModel.clearFeedback() }
                        )
                        HomeTab.ALERTS -> NotificationsScreen(
                            notificationsState = notificationsState,
                            onMarkRead = { sessionViewModel.markNotificationRead(it) },
                            onMarkAllRead = { sessionViewModel.markAllNotificationsRead(it) },
                            onOpenChat = { chatViewModel.selectChat(it) }
                        )
                        HomeTab.PROFILE -> ProfileScreen(
                            myProfile = myProfile,
                            isAdmin = isAdmin,
                            viewModel = sessionViewModel,
                            onOpenAdminTab = { activeTab = HomeTab.ADMIN },
                            onSignOut = onSignOut
                        )
                        HomeTab.ADMIN -> {
                            if (isAdmin && adminViewModel != null) {
                                val usersState by adminViewModel.allUsersState.collectAsStateWithLifecycle()
                                val reqsState by adminViewModel.allRequestsState.collectAsStateWithLifecycle()
                                val adminSearch by adminViewModel.searchQuery.collectAsStateWithLifecycle()
                                val adminFeedback by adminViewModel.adminFeedback.collectAsStateWithLifecycle()
                                AdminDashboardScreen(
                                    adminProfile = myProfile,
                                    usersState = usersState,
                                    requestsState = reqsState,
                                    searchQuery = adminSearch,
                                    feedback = adminFeedback,
                                    onSearchChange = { adminViewModel.setSearchQuery(it) },
                                    onToggleBlock = { adminViewModel.toggleBlockUser(it) },
                                    onInitiateChat = { target ->
                                        adminViewModel.initiateAdminChat(myProfile, target) { chatId ->
                                            chatViewModel.selectChat(chatId)
                                        }
                                    },
                                    onRespondRequest = { req, accept ->
                                        adminViewModel.respondToRequest(req, accept, myProfile) { chatId ->
                                            chatViewModel.selectChat(chatId)
                                        }
                                    },
                                    onClearFeedback = { adminViewModel.clearFeedback() }
                                )
                            } else {
                                activeTab = HomeTab.CHATS
                            }
                        }
                    }
                }
            }
        }
    }
}
