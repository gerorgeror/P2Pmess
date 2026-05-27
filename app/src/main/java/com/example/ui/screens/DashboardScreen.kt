package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Peer
import com.example.ui.components.AvatarView
import com.example.ui.theme.*
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MeshStatusBadge(isOnline: Boolean) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .background(DarkSurface, RoundedCornerShape(100.dp))
            .border(1.dp, DarkBorder, RoundedCornerShape(100.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(10.dp)) {
            // Glow layer
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .scale(if (isOnline) pulseScale else 1f)
                    .clip(CircleShape)
                    .background(if (isOnline) MeshActiveGreen.copy(alpha = 0.4f) else Color.Gray)
            )
            // Center indicator
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) MeshActiveGreen else Color.LightGray)
            )
        }
        Text(
            text = if (isOnline) "Mesh Active" else "Mesh Offline",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.5.sp
            ),
            color = if (isOnline) MeshActiveGreen else TextSecondary
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToChat: (Peer) -> Unit,
    onEditProfile: () -> Unit
) {
    val savedPeers by viewModel.savedPeers.collectAsState()
    val discoveredPeers by viewModel.discoveredPeers.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val myIp = viewModel.localIpAddress

    var selectedTab by remember { mutableStateOf(0) } // 0: Active Chats, 1: Discovered Nearby
    var showManualConnectDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = DarkBackground,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Nexus",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "P2P",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryAccent
                                    )
                                )
                            }
                            Text(
                                text = if (myIp != null) "Node IP: $myIp" else "Wi-Fi disconnected",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (myIp != null) PrimaryAccent.copy(alpha = 0.8f) else Color(0xFFFFB4AB)
                            )
                        }
                    }
                },
                actions = {
                    MeshStatusBadge(isOnline = myIp != null)
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(
                        onClick = { viewModel.restartDiscovery() },
                        modifier = Modifier.testTag("refresh_discovery_btn")
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "Restart scanning network",
                            tint = PrimaryAccent
                        )
                    }
                    IconButton(
                        onClick = onEditProfile,
                        modifier = Modifier.testTag("edit_profile_btn")
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Edit My Profile",
                            tint = TextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground,
                    titleContentColor = TextPrimary,
                    actionIconContentColor = TextSecondary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showManualConnectDialog = true },
                containerColor = PrimaryAccent,
                contentColor = OnPrimaryAccent,
                modifier = Modifier
                    .testTag("manual_connect_fab")
                    .padding(bottom = 8.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Manual IP Connect")
            }
        },
        modifier = Modifier.testTag("dashboard_screen")
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Sliding Tab selector
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = null)
                            Text("Recent Chats")
                        }
                    },
                    modifier = Modifier.testTag("tab_recent_chats")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Radar, contentDescription = null)
                            Text("Radar Scan")
                        }
                    },
                    modifier = Modifier.testTag("tab_radar_scan")
                )
            }

            // Tab Content
            Box(modifier = Modifier.weight(1f)) {
                if (selectedTab == 0) {
                    RecentChatsTab(
                        savedPeers = savedPeers,
                        viewModel = viewModel,
                        onPeerSelected = onNavigateToChat
                    )
                } else {
                    RadarScanTab(
                        discoveredPeers = discoveredPeers,
                        isScanning = isScanning,
                        onPeerTriggered = onNavigateToChat
                    )
                }
            }
        }
    }

    if (showManualConnectDialog) {
        ManualConnectDialog(
            onDismiss = { showManualConnectDialog = false },
            onConnect = { ip, port, onError ->
                viewModel.connectManually(
                    ip = ip,
                    port = port,
                    onSuccess = {
                        showManualConnectDialog = false
                    },
                    onError = onError
                )
            }
        )
    }
}

@Composable
fun RecentChatsTab(
    savedPeers: List<Peer>,
    viewModel: MainViewModel,
    onPeerSelected: (Peer) -> Unit
) {
    if (savedPeers.isEmpty()) {
        EmptyDashboardState(
            icon = Icons.Default.ChatBubbleOutline,
            title = "No Conversations Yet",
            subtitle = "Switch to 'Radar Scan' on the tab above to automatically find local users on your Wi-Fi subnet."
        )
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(savedPeers) { peer ->
                // Check if this peer is actively registered as live in P2pManager
                val isOnline = viewModel.isPeerOnline(peer.id)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPeerSelected(peer.copy(isOnline = isOnline)) }
                        .testTag("recent_chat_item_${peer.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = DarkSurface
                    ),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isOnline) MeshActiveGreen.copy(alpha = 0.6f) else DarkBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar view with custom online indicator badge matching HTML spec
                        Box {
                            AvatarView(avatarKey = peer.avatar, size = 56.dp)
                            // Online Badge indicator overlayed
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(DarkBackground)
                                    .align(Alignment.BottomEnd),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) MeshActiveGreen else Color.Gray)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = peer.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "IP Context: ${peer.ip}:${peer.port}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        // Last connection date + Delete history action icon
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                            val dateStr = sdf.format(Date(peer.lastSeen))
                            Text(
                                text = dateStr,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            IconButton(
                                onClick = { viewModel.deleteChat(peer.id) },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("delete_chat_${peer.id}")
                            ) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "Delete chat history",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RadarScanTab(
    discoveredPeers: List<Peer>,
    isScanning: Boolean,
    onPeerTriggered: (Peer) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("radar_scan_tab_content"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // RADAR ANIMATION RIPPLE - customized with lavender pulse
        Box(
            modifier = Modifier
                .height(140.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val infiniteTransition = rememberInfiniteTransition(label = "RadarRipple")
            val scale by infiniteTransition.animateFloat(
                initialValue = 0.6f,
                targetValue = 1.6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "scale"
            )
            val alpha by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(2000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "alpha"
            )

            // Ripple Circle overlayed (lavender primary accent color)
            Box(
                modifier = Modifier
                    .size(90.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(PrimaryAccent.copy(alpha = alpha * 0.25f))
            )

            // Main Core Radar Icon
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(DarkSurface)
                    .border(1.dp, PrimaryAccent.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Radar,
                    contentDescription = "Scanning on Wi-Fi subnet",
                    tint = PrimaryAccent,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Text(
            text = "Scanning Wi-Fi subnetwork...",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary
        )
        Text(
            text = "Keep other devices active on the same Wi-Fi router to connect automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (discoveredPeers.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No peers discovered yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(discoveredPeers) { peer ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPeerTriggered(peer) }
                            .testTag("discovered_peer_item_${peer.id}"),
                        colors = CardDefaults.cardColors(containerColor = DarkSurface),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, DarkBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarView(avatarKey = peer.avatar, size = 56.dp)

                            Spacer(modifier = Modifier.width(16.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = peer.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "IP resolved: ${peer.ip}:${peer.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }

                            Button(
                                onClick = { onPeerTriggered(peer) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryAccent,
                                    contentColor = OnPrimaryAccent
                                ),
                                modifier = Modifier.testTag("connect_peer_btn_${peer.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Chat")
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
fun EmptyDashboardState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
fun ManualConnectDialog(
    onDismiss: () -> Unit,
    onConnect: (String, Int, (String) -> Unit) -> Unit
) {
    var ip by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("7077") }
    var isConnecting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("manual_connect_dialog"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Direct Connection",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Connect by typing the host IP address and dynamic port of your conversation partner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = ip,
                    onValueChange = {
                        ip = it
                        errorMessage = null
                    },
                    label = { Text("IP Address") },
                    placeholder = { Text("e.g., 192.168.1.15") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_ip_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = port,
                    onValueChange = {
                        port = it
                        errorMessage = null
                    },
                    label = { Text("Port") },
                    placeholder = { Text("Default: 7077") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_port_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        enabled = !isConnecting
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            isConnecting = true
                            errorMessage = null
                            onConnect(ip, port.toIntOrNull() ?: 7077) { error ->
                                isConnecting = false
                                errorMessage = error
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("manual_connect_submit"),
                        enabled = !isConnecting
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Connect")
                        }
                    }
                }
            }
        }
    }
}
