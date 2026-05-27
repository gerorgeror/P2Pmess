package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.ALL_AVATARS
import com.example.ui.components.AvatarView
import com.example.ui.theme.*

@Composable
fun ProfileSetupScreen(
    currentName: String,
    currentAvatar: String,
    onSaveProfile: (String, String) -> Unit
) {
    var nameInput by remember { mutableStateOf(currentName) }
    var selectedAvatar by remember { mutableStateOf(currentAvatar) }
    var isError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp)
            .testTag("profile_setup_screen")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Stylized App Icon / Logo - using lavender accent in Elegant Dark
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(DarkSurface)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = null,
                    tint = PrimaryAccent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Nexus P2P Mesh",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = "No Cloud Servers. No Center Authority. Fully Local Wifi Intermesh.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.padding(top = 6.dp, bottom = 28.dp),
                textAlign = TextAlign.Center
            )

            // Name Input
            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    if (it.isNotBlank()) isError = false
                },
                label = { Text("Profile Nickname") },
                placeholder = { Text("e.g., Alex Murphy, Sarah K...") },
                singleLine = true,
                isError = isError,
                supportingText = {
                    if (isError) {
                        Text("Nickname cannot be empty", color = MaterialTheme.colorScheme.error)
                    } else {
                        Text("This is how other nodes see you on the network.", color = TextSecondary)
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedLabelColor = PrimaryAccent,
                    unfocusedLabelColor = TextSecondary,
                    focusedBorderColor = PrimaryAccent,
                    unfocusedBorderColor = DarkBorder,
                    errorBorderColor = MaterialTheme.colorScheme.error,
                    cursorColor = PrimaryAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_name_input"),
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Choose Avatar Grid Header
            Text(
                text = "Choose Your Vector Profile Node",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Avatar Options Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(ALL_AVATARS) { avatarName ->
                    val isSelected = selectedAvatar == avatarName
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .testTag("avatar_option_$avatarName")
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { selectedAvatar = avatarName }
                            .padding(4.dp)
                    ) {
                        AvatarView(
                            avatarKey = avatarName,
                            size = 64.dp,
                            showBorder = isSelected,
                            borderColor = PrimaryAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Continue Button (Stylized lavender primary)
            Button(
                onClick = {
                    if (nameInput.trim().isBlank()) {
                        isError = true
                    } else {
                        onSaveProfile(nameInput.trim(), selectedAvatar)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryAccent,
                    contentColor = OnPrimaryAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("save_profile_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Initiate Mesh Session",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
