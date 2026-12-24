package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ConnectlyRepository
import com.example.data.NotificationHelper
import com.example.data.UiState
import com.example.data.signOutUser
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeScaffold
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.ConnectlyTheme
import com.example.ui.theme.CoralError
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.ObsidianBg
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.SessionViewModel
import com.example.viewmodel.SocialViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(this)
        setContent {
            ConnectlyTheme {
                ConnectlyAppRoot()
            }
        }
    }
}

@Composable
private fun ConnectlyAppRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        // Key by uid so account switches cleanly tear down all listeners and ViewModels
        key(user.uid) {
            AuthenticatedConnectlyApp(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                userPhotoUrl = user.photoUrl?.toString().orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedConnectlyApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    userPhotoUrl: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SessionViewModel(ConnectlyRepository(db), currentUserId, userEmail)
            }
        }
    )
    val chatViewModel: ChatViewModel = viewModel(
        key = "chat_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ChatViewModel(ConnectlyRepository(db), currentUserId)
            }
        }
    )
    val socialViewModel: SocialViewModel = viewModel(
        key = "social_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SocialViewModel(ConnectlyRepository(db), currentUserId)
            }
        }
    )

    val profileState by sessionViewModel.profileState.collectAsStateWithLifecycle()
    val isAdmin by sessionViewModel.isAdmin.collectAsStateWithLifecycle()
    val privateAccount by sessionViewModel.privateAccount.collectAsStateWithLifecycle()
    val notificationsState by sessionViewModel.notificationsState.collectAsStateWithLifecycle()

    val currentProfile = (profileState as? UiState.Success)?.data
    val effectiveIsAdmin = isAdmin || currentProfile?.isAdminRole == true

    val adminViewModel: AdminViewModel? = if (effectiveIsAdmin) {
        viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    AdminViewModel(ConnectlyRepository(db), currentUserId)
                }
            }
        )
    } else null

    // Live online/offline presence tied to app foreground lifecycle
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> sessionViewModel.setOnline(true)
                Lifecycle.Event.ON_STOP -> sessionViewModel.setOnline(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Trigger local Android notification for newly arriving unread alerts
    var seenNotifIds by remember(currentUserId) { mutableStateOf<Set<String>>(emptySet()) }
    var initializedNotifs by remember(currentUserId) { mutableStateOf(false) }
    LaunchedEffect(notificationsState, privateAccount?.notificationsEnabled) {
        val data = (notificationsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val ids = data.map { it.id }.toSet()
        if (!initializedNotifs) {
            seenNotifIds = ids
            initializedNotifs = true
        } else if (privateAccount?.notificationsEnabled != false) {
            data.filter { !it.read && !seenNotifIds.contains(it.id) }.take(3).forEach { notif ->
                NotificationHelper.showLocalNotification(
                    context = context,
                    id = notif.id.hashCode(),
                    title = notif.title,
                    body = notif.body
                )
            }
            seenNotifIds = seenNotifIds + ids
        }
    }

    val handleSignOut: () -> Unit = {
        signOutUser(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { sessionViewModel.setOfflineBeforeSignOut() }
        )
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = IndigoPrimary)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier.fillMaxSize().background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                Text(text = state.message, color = CoralError)
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null) {
                OnboardingScreen(
                    defaultName = userDisplayName,
                    defaultPhotoUrl = userPhotoUrl,
                    viewModel = sessionViewModel,
                    onSignOut = handleSignOut
                )
            } else {
                HomeScaffold(
                    myProfile = profile,
                    isAdmin = isAdmin || profile.isAdminRole,
                    sessionViewModel = sessionViewModel,
                    chatViewModel = chatViewModel,
                    socialViewModel = socialViewModel,
                    adminViewModel = adminViewModel,
                    onSignOut = handleSignOut
                )
            }
        }
    }
}
