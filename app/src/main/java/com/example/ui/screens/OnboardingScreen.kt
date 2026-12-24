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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ChatIds
import com.example.data.MediaHelper
import com.example.ui.components.AvatarView
import com.example.ui.theme.CoralError
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletAccent
import com.example.viewmodel.SessionViewModel
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    defaultName: String,
    defaultPhotoUrl: String,
    viewModel: SessionViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val usernameAvailable by viewModel.usernameAvailable.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var fullName by remember { mutableStateOf(defaultName) }
    var username by remember {
        mutableStateOf(
            ChatIds.sanitizeUsername(defaultName.ifBlank { "user" }).take(14)
        )
    }
    var bio by remember { mutableStateOf("Hey there! I'm on Connectly.") }
    var avatarData by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf(defaultPhotoUrl) }
    var mediaError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(username) {
        viewModel.checkUsernameAvailability(username)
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
                        mediaError = null
                    },
                    onFailure = { mediaError = it.message ?: "Could not load photo." }
                )
            }
        }
    }

    val canSubmit = fullName.trim().isNotEmpty() &&
        ChatIds.isValidUsername(username) &&
        usernameAvailable != false &&
        !isSaving

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Create your profile",
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick your unique @username so friends can find and message you.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(28.dp))

            Box(contentAlignment = Alignment.BottomEnd) {
                AvatarView(
                    name = fullName.ifBlank { "C" },
                    avatarData = avatarData,
                    avatarUrl = avatarUrl,
                    size = 112.dp,
                    online = true,
                    modifier = Modifier.clickable {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(IndigoPrimary)
                        .border(2.dp, ObsidianBg, CircleShape)
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                ) {
                    Icon(
                        imageVector = Icons.Filled.CameraAlt,
                        contentDescription = "Upload profile picture",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (avatarData.isNotBlank() || avatarUrl.isNotBlank()) {
                TextButton(
                    onClick = {
                        avatarData = ""
                        avatarUrl = ""
                    },
                    modifier = Modifier.testTag("onboarding_remove_dp_button")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Remove photo", color = TextSecondary)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = ObsidianSurface,
                unfocusedContainerColor = ObsidianSurface,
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
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_name_input")
            )

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = username,
                onValueChange = { username = ChatIds.sanitizeUsername(it) },
                label = { Text("Unique Username") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                trailingIcon = {
                    when {
                        !ChatIds.isValidUsername(username) -> Unit
                        usernameAvailable == true -> Icon(Icons.Filled.CheckCircle, contentDescription = "Available", tint = OnlineGreen)
                        usernameAvailable == false -> Icon(Icons.Filled.ErrorOutline, contentDescription = "Taken", tint = CoralError)
                    }
                },
                supportingText = {
                    Text(
                        text = when {
                            username.isNotEmpty() && !ChatIds.isValidUsername(username) -> "Use 3–24 lowercase letters, numbers, _ or ."
                            usernameAvailable == true -> "@$username is available!"
                            usernameAvailable == false -> "@$username is already taken."
                            else -> "Letters, numbers, underscores, and dots"
                        },
                        color = when {
                            usernameAvailable == true -> OnlineGreen
                            usernameAvailable == false -> CoralError
                            else -> TextSecondary
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_username_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(180) },
                label = { Text("Bio (optional)") },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_bio_input")
            )

            val err = mediaError ?: statusMessage
            if (err != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(err, color = CoralError, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    viewModel.clearStatusMessage()
                    viewModel.completeOnboarding(fullName, username, bio, avatarData, avatarUrl)
                },
                enabled = canSubmit,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_submit_button")
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (canSubmit) Brush.horizontalGradient(listOf(IndigoPrimary, VioletAccent, MintSecondary))
                        else Brush.horizontalGradient(listOf(ObsidianBorder, ObsidianBorder))
                    )
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                } else {
                    Text("Enter Connectly", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onSignOut) {
                Text("Use a different Google account", color = TextSecondary)
            }
        }
    }
}
