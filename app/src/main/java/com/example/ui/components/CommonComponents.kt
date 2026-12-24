package com.example.ui.components

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.MediaHelper
import com.example.data.TimeFormatters
import com.example.ui.theme.AmberAdmin
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.IndigoBright
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MintSecondary
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.SeenTickColor
import com.example.ui.theme.TextMuted
import com.example.ui.theme.VioletAccent

@Composable
fun AvatarView(
    name: String,
    avatarData: String,
    avatarUrl: String,
    size: Dp = 48.dp,
    online: Boolean? = null,
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(avatarData) {
        if (avatarData.isNotBlank()) MediaHelper.decodeBase64Bitmap(avatarData) else null
    }
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "C"
    val borderBrush = if (isAdmin) {
        Brush.linearGradient(listOf(AmberAdmin, Color(0xFFFDE68A)))
    } else if (online == true) {
        Brush.linearGradient(listOf(IndigoPrimary, MintSecondary))
    } else {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)))
    }

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(width = if (isAdmin || online == true) 2.dp else 1.dp, brush = borderBrush, shape = CircleShape)
                .padding(2.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(IndigoPrimary.copy(alpha = 0.85f), VioletAccent.copy(alpha = 0.75f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "$name profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                avatarUrl.isNotBlank() -> {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "$name profile picture",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Text(
                        text = initial,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.36f).sp
                    )
                }
            }
        }
        if (online != null) {
            val dotSize = (size.value * 0.28f).coerceIn(10f, 16f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(ObsidianBg)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(if (online) OnlineGreen else TextMuted)
            )
        }
    }
}

@Composable
fun AdminBadge(
    label: String = "Official Admin",
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AmberSoft,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier.border(1.dp, AmberAdmin.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 4.dp
            )
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = "Verified official admin",
                tint = AmberAdmin,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = AmberAdmin,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StatusTicks(status: String, modifier: Modifier = Modifier) {
    when (status) {
        "seen" -> Icon(
            imageVector = Icons.Filled.DoneAll,
            contentDescription = "Seen",
            tint = SeenTickColor,
            modifier = modifier.size(16.dp)
        )
        "delivered" -> Icon(
            imageVector = Icons.Filled.DoneAll,
            contentDescription = "Delivered",
            tint = TextMuted,
            modifier = modifier.size(16.dp)
        )
        "sent" -> Icon(
            imageVector = Icons.Filled.Done,
            contentDescription = "Sent",
            tint = TextMuted,
            modifier = modifier.size(16.dp)
        )
    }
}

@Composable
fun VoiceNoteBubble(
    durationSec: Int,
    isPlaying: Boolean,
    isOutgoing: Boolean,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isOutgoing) Color.White else MintSecondary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.width(208.dp)
    ) {
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier
                .testTag("voice_play_button")
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f))
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                tint = accent
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(22.dp)
            ) {
                val heights = listOf(8, 14, 20, 12, 18, 9, 16, 21, 13, 17, 10, 15, 8, 12)
                heights.forEachIndexed { idx, h ->
                    val barAlpha = if (isPlaying && idx % 2 == 0) 1f else 0.65f
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accent.copy(alpha = barAlpha))
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.8f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isPlaying) "Playing • ${TimeFormatters.formatDuration(durationSec)}" else TimeFormatters.formatDuration(durationSec),
                    color = accent.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

private val QuickEmojis = listOf(
    "😀", "😂", "🥰", "😎", "🤩", "🙌", "🔥", "✨",
    "❤️", "💜", "💙", "🎉", "👏", "🤝", "👍", "🙏",
    "😍", "🤗", "🤔", "😅", "🚀", "🌟", "💯", "🎶"
)

@Composable
fun EmojiPickerBar(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurfaceHigh,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 48.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(QuickEmojis) { emoji ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onEmojiSelected(emoji) }
                ) {
                    Text(text = emoji, fontSize = 22.sp)
                }
            }
        }
    }
}

@Composable
fun OnlinePill(online: Boolean, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (online) OnlineGreen.copy(alpha = 0.14f)
                else Color.White.copy(alpha = 0.06f)
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (online) OnlineGreen else TextMuted)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = if (online) "Online" else "Offline",
            style = MaterialTheme.typography.labelSmall,
            color = if (online) OnlineGreen else TextMuted,
            maxLines = 1
        )
    }
}
