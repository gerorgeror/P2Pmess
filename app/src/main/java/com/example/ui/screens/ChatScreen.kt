package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.Message
import com.example.data.model.Peer
import com.example.ui.components.AvatarView
import com.example.ui.components.DrawingPadDialog
import com.example.ui.components.DrawingPreview
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    peer: Peer,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val messages by viewModel.chatMessages.collectAsState()
    val isOnline = viewModel.isPeerOnline(peer.id)

    var inputMessage by remember { mutableStateOf("") }
    var showDrawingPad by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()

    // Auto-scroll to the bottom when messages update
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val quickEmojis = listOf("👋", "👍", "🔥", "😂", "🚀", "❤️", "🎨", "🤖")

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Return to Dashboard",
                            tint = TextSecondary
                        )
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvatarView(avatarKey = peer.avatar, size = 42.dp)
                        Column {
                            Text(
                                text = peer.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) MeshActiveGreen else Color.Gray)
                                )
                                Text(
                                    text = if (isOnline) "Mesh Signal Connected" else "Node Offline (retrying...)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isOnline) MeshActiveGreen else TextSecondary
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground,
                    titleContentColor = TextPrimary
                ),
                modifier = Modifier.border(width = (0.5).dp, color = DarkBorder)
            )
        },
        modifier = Modifier.testTag("chat_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Message Thread View
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (messages.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Initiate Intermesh Session",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Any text or canvas drawings you send are packets transmitted straight to ${peer.name}'s IP address.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messages) { message ->
                            ChatBubble(message = message, myUserId = viewModel.myUserId)
                        }
                    }
                }
            }

            // Quick Emojis Selection Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                quickEmojis.forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .testTag("quick_emoji_$emoji")
                            .clip(CircleShape)
                            .clickable {
                                viewModel.sendMessage(peer, emoji, "text")
                            }
                            .padding(4.dp)
                    ) {
                        Text(text = emoji, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            // Input Bar
            Surface(
                color = DarkSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(width = 1.dp, color = DarkBorder, shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            ) {
                Row(
                    modifier = Modifier
                        .padding(12.dp)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Sketch button (Opens drawing dialog) - styled with lavender accent
                    IconButton(
                        onClick = { showDrawingPad = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("sketch_btn"),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = DarkBackground,
                            contentColor = PrimaryAccent
                        )
                    ) {
                        Icon(
                            Icons.Default.Brush,
                            contentDescription = "Send Sketch Note",
                            tint = PrimaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Text Input - styled with dark frame colors
                    OutlinedTextField(
                        value = inputMessage,
                        onValueChange = { inputMessage = it },
                        placeholder = { Text("Write directly...", color = TextSecondary) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_text_input"),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = PrimaryAccent,
                            unfocusedBorderColor = DarkBorder,
                            cursorColor = PrimaryAccent
                        ),
                        maxLines = 4
                    )

                    // Send Button - styled with lavender primary
                    IconButton(
                        onClick = {
                            if (inputMessage.isNotBlank()) {
                                viewModel.sendMessage(peer, inputMessage, "text")
                                inputMessage = ""
                            }
                        },
                        enabled = inputMessage.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_msg_btn"),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = PrimaryAccent,
                            contentColor = OnPrimaryAccent,
                            disabledContainerColor = DarkBorder,
                            disabledContentColor = TextSecondary.copy(alpha = 0.5f)
                        )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showDrawingPad) {
        DrawingPadDialog(
            onDismissRequest = { showDrawingPad = false },
            onSendDrawing = { serialized ->
                viewModel.sendMessage(peer, serialized, "drawing")
                showDrawingPad = false
            }
        )
    }
}

@Composable
fun ChatBubble(message: Message, myUserId: String) {
    val isMyMessage = message.senderId == myUserId

    val bubbleShape = if (isMyMessage) {
        RoundedCornerShape(20.dp, 20.dp, 4.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)
    }

    val containerColor = if (isMyMessage) {
        PrimaryAccent
    } else {
        DarkSurface
    }

    val contentColor = if (isMyMessage) {
        OnPrimaryAccent
    } else {
        TextPrimary
    }

    val alignmentModifier = if (isMyMessage) {
        Modifier
            .fillMaxWidth()
            .padding(start = 64.dp, end = 4.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 64.dp)
    }

    Box(
        modifier = alignmentModifier
    ) {
        Column(
            modifier = Modifier.align(if (isMyMessage) Alignment.CenterEnd else Alignment.CenterStart)
        ) {
            // Sender Nickname above bubble if incoming
            if (!isMyMessage) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
                )
            }

            Surface(
                color = containerColor,
                contentColor = contentColor,
                shape = bubbleShape,
                border = if (!isMyMessage) BorderStroke(width = 1.dp, color = DarkBorder) else null,
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier.padding(12.dp)
                ) {
                    if (message.type == "drawing") {
                        // Custom Sketch preview inside bubble structure
                        DrawingPreview(
                            serializedData = message.content,
                            modifier = Modifier
                                .width(220.dp)
                                .height(140.dp),
                            strokeColorOverride = if (isMyMessage) OnPrimaryAccent else TextPrimary
                        )
                    } else {
                        // Standard plain text format
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                    val timeString = sdf.format(Date(message.timestamp))
                    Text(
                        text = timeString,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.7f),
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}
