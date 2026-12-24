package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatIds
import com.example.data.MediaHelper
import com.example.data.TimeFormatters
import com.example.data.UserProfile
import com.example.ui.components.AdminBadge
import com.example.ui.components.AvatarView
import com.example.ui.components.OnlinePill
import com.example.ui.theme.AmberAdmin
import com.example.ui.theme.AmberSoft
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
import com.example.viewmodel.SessionViewModel
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    myProfile: UserProfile,
    isAdmin: Boolean,
    viewModel: SessionViewModel,
    onOpenAdminTab: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val privateAccount by viewModel.privateAccount.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val usernameAvailable by viewModel.usernameAvailable.collectAsStateWithLifecycle()

    var fullName by remember(myProfile.fullName) { mutableStateOf(myProfile.fullName) }
    var username by remember(myProfile.username) { mutableStateOf(myProfile.username) }
    var bio by remember(myProfile.bio) { mutableStateOf(myProfile.bio) }
    var avatarData by remember(myProfile.avatarData) { mutableStateOf(myProfile.avatarData) }
    var avatarUrl by remember(myProfile.avatarUrl) { mutableStateOf(myProfile.avatarUrl) }
    var localError by remember { mutableStateOf<String?>(null) }

    val usernameChanged = username != myProfile.username
    LaunchedEffect(username) {
        if (usernameChanged) {
            viewModel.checkUsernameAvailability(username)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = MediaHelper.compressUriToBase64(context, uri, maxDimension = 320, maxBase64Chars = 170_000)
                res.fold(
                    onSuccess = {
                        avatarData = it
                        avatarUrl = ""
                        localError = null
                    },
                    onFailure = { localError = it.message ?: "Failed to load image." }
                )
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Profile", style = MaterialTheme.typography.headlineLarge, color = TextPrimary)

        // Hero Profile Card
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianBorder.copy(alpha = 0.6f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(IndigoPrimary.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    AvatarView(
                        name = fullName.ifBlank { myProfile.fullName },
                        avatarData = avatarData,
                        avatarUrl = avatarUrl,
                        size = 104.dp,
                        online = myProfile.online,
                        isAdmin = isAdmin || myProfile.isAdminRole,
                        modifier = Modifier.clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(IndigoPrimary)
                            .border(2.dp, ObsidianSurface, CircleShape)
                            .clickable {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Change DP", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                if (avatarData.isNotBlank() || avatarUrl.isNotBlank()) {
                    TextButton(
                        onClick = { avatarData = ""; avatarUrl = "" },
                        modifier = Modifier.testTag("profile_remove_dp_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove profile picture", color = TextSecondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(myProfile.fullName, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text("@${myProfile.username}", style = MaterialTheme.typography.labelMedium, color = MintSecondary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OnlinePill(online = myProfile.online)
                    if (isAdmin || myProfile.isAdminRole) {
                        AdminBadge(label = "Official Admin")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Joined ${TimeFormatters.formatDate(myProfile.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }

        // Editable Details
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Edit Profile", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                val colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg,
                    focusedBorderColor = IndigoPrimary,
                    unfocusedBorderColor = ObsidianBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it.take(60) },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = colors,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = ChatIds.sanitizeUsername(it) },
                    label = { Text("Username") },
                    leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                    trailingIcon = {
                        if (usernameChanged && ChatIds.isValidUsername(username)) {
                            when (usernameAvailable) {
                                true -> Icon(Icons.Filled.CheckCircle, contentDescription = "Available", tint = OnlineGreen)
                                false -> Icon(Icons.Filled.ErrorOutline, contentDescription = "Taken", tint = CoralError)
                                null -> Unit
                            }
                        }
                    },
                    supportingText = {
                        Text(
                            text = when {
                                !ChatIds.isValidUsername(username) -> "Use 3–24 lowercase letters, numbers, _ or ."
                                usernameChanged && usernameAvailable == true -> "@$username is available!"
                                usernameChanged && usernameAvailable == false -> "@$username is already taken."
                                else -> "Your unique handle on Connectly"
                            },
                            color = when {
                                !ChatIds.isValidUsername(username) -> CoralError
                                usernameChanged && usernameAvailable == true -> OnlineGreen
                                usernameChanged && usernameAvailable == false -> CoralError
                                else -> TextMuted
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = colors,
                    modifier = Modifier.fillMaxWidth().testTag("profile_username_input")
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(180) },
                    label = { Text("Bio") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = colors,
                    modifier = Modifier.fillMaxWidth().testTag("profile_bio_input")
                )
                val msg = localError ?: statusMessage
                if (msg != null) {
                    Text(
                        text = msg,
                        color = if (msg.contains("updated", ignoreCase = true) || msg.contains("unlocked", ignoreCase = true)) MintSecondary else CoralError,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                val canSave = !isSaving &&
                    fullName.isNotBlank() &&
                    ChatIds.isValidUsername(username) &&
                    (!usernameChanged || usernameAvailable != false)
                Button(
                    onClick = {
                        localError = null
                        viewModel.clearStatusMessage()
                        viewModel.updateProfile(myProfile, fullName, username, bio, avatarData, avatarUrl)
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("profile_save_button")
                ) {
                    if (isSaving) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Save Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Settings & Admin Portal Access
        Surface(
            color = ObsidianSurface,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianBorder.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Message Notifications", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(privateAccount?.email?.ifBlank { "Private account" } ?: "Private account", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Switch(
                        checked = privateAccount?.notificationsEnabled ?: true,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                }

                // Secure RBAC Admin Portal — zero hardcoded credentials in client
                Surface(
                    color = AmberSoft.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, AmberAdmin.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = AmberAdmin)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Dashboard", style = MaterialTheme.typography.titleSmall, color = AmberAdmin)
                            Text(
                                if (isAdmin) "Authorized owner access active" else "Protected by role-based security rules",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Button(
                            onClick = {
                                if (isAdmin) onOpenAdminTab()
                                else viewModel.verifyAdminAccess(onGranted = onOpenAdminTab)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberAdmin, contentColor = ObsidianBg),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("open_admin_portal_button")
                        ) {
                            Text(if (isAdmin) "Open" else "Verify", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CoralError)
            Spacer(Modifier.width(8.dp))
            Text("Sign Out", color = CoralError, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = "Developed by Ansh\u2764",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Light,
            color = TextSecondary.copy(alpha = 0.72f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 12.dp)
                .testTag("profile_developer_credit_text")
        )
    }
}
