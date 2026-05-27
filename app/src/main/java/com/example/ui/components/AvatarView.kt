package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AvatarView(
    avatarKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    showBorder: Boolean = false,
    borderColor: Color = MaterialTheme.colorScheme.primary
) {
    val emoji = when (avatarKey.lowercase()) {
        "fox" -> "🦊"
        "bear" -> "🐻"
        "panda" -> "🐼"
        "cat" -> "🐱"
        "rabbit" -> "🐰"
        "koala" -> "🐨"
        "monkey" -> "🐵"
        "tiger" -> "🐯"
        "lion" -> "🦁"
        else -> "👤"
    }

    // Assign a beautiful dynamic background color based on the hash of the key
    val bgColors = listOf(
        Color(0xFFFFEECC), // Soft orange
        Color(0xFFE2F0D9), // Soft green
        Color(0xFFD9E1F2), // Soft blue
        Color(0xFFFCE4D6), // Soft red
        Color(0xFFE8D9F2), // Soft violet
        Color(0xFFFFF2CC), // Soft yellow
        Color(0xFFE2F0F9), // Soft teal
    )
    val hash = avatarKey.hashCode()
    val bgColor = bgColors[Math.abs(hash) % bgColors.size]

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .then(
                if (showBorder) Modifier.border(2.dp, borderColor, CircleShape)
                else Modifier
            )
    ) {
        val fontSize = (size.value * 0.55).sp
        Text(
            text = emoji,
            fontSize = fontSize
        )
    }
}

val ALL_AVATARS = listOf(
    "panda", "fox", "bear", "cat", "rabbit", "koala", "monkey", "tiger", "lion"
)
