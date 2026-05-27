package com.example.ui.viewmodel

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ChatRepository
import com.example.data.local.LocalProfileManager
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.data.model.Message
import com.example.data.model.Peer
import com.example.network.P2pManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface Screen {
    object ProfileSetup : Screen
    object Dashboard : Screen
    data class ChatRoom(val peer: Peer) : Screen
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val tag = "MainViewModel"

    private val database = AppDatabase.getDatabase(application)
    private val chatDao = database.chatDao()
    private val repository = ChatRepository(chatDao)
    private val profileManager = LocalProfileManager(application)

    // Current app screen
    private val _currentScreen = MutableStateFlow<Screen>(
        if (profileManager.isSetupComplete()) Screen.Dashboard else Screen.ProfileSetup
    )
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // My user ID
    val myUserId = profileManager.getUserId()

    // Profile states for editing/setup
    var setupName by mutableStateOf(profileManager.getUsername())
    var setupAvatar by mutableStateOf(profileManager.getAvatar())

    // Known peers loaded from SQLite
    val savedPeers: StateFlow<List<Peer>> = repository.getAllPeers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live list of discovered peers on Wi-Fi network (via NSD)
    val discoveredPeers = MutableStateFlow<List<Peer>>(emptyList())
    val isScanning = MutableStateFlow(false)

    // Current chat messages
    private val _chatMessages = MutableStateFlow<List<Message>>(emptyList())
    val chatMessages: StateFlow<List<Message>> = _chatMessages.asStateFlow()

    private var p2pManager: P2pManager? = null

    // Monitor connectivity IP address
    var localIpAddress by mutableStateOf<String?>(null)

    init {
        localIpAddress = P2pManager.getLocalIpAddress()
        
        if (profileManager.isSetupComplete()) {
            initP2pEngine()
        }
    }

    fun initP2pEngine() {
        if (p2pManager != null) return

        Log.d(tag, "Initializing P2P Engine for $myUserId (${profileManager.getUsername()})")
        
        p2pManager = P2pManager(
            context = getApplication(),
            myUserId = myUserId,
            myUsernameProvider = { profileManager.getUsername() },
            myAvatarProvider = { profileManager.getAvatar() },
            onMessageReceived = { incomingMsg ->
                viewModelScope.launch(Dispatchers.IO) {
                    // Update database
                    repository.insertMessage(incomingMsg)

                    // Also make sure this sender peer is saved or updated in SQLite
                    val existingPeer = repository.getPeerById(incomingMsg.chatPeerId)
                    if (existingPeer == null) {
                        repository.insertPeer(
                            Peer(
                                id = incomingMsg.chatPeerId,
                                name = incomingMsg.senderName,
                                avatar = "panda", // Default or fallback, we resolve this eventually
                                ip = "",
                                port = 0,
                                isOnline = true,
                                lastSeen = System.currentTimeMillis()
                            )
                        )
                    } else {
                        repository.insertPeer(
                            existingPeer.copy(
                                name = incomingMsg.senderName,
                                lastSeen = System.currentTimeMillis()
                            )
                        )
                    }

                    // If we are currently viewing this chat, refresh the message flow
                    val activeScreen = _currentScreen.value
                    if (activeScreen is Screen.ChatRoom && activeScreen.peer.id == incomingMsg.chatPeerId) {
                        loadMessagesForPeer(incomingMsg.chatPeerId)
                    }
                }
            },
            onPeerDetailsResolved = { resolvedPeer ->
                viewModelScope.launch(Dispatchers.IO) {
                    // Update peer metadata in database
                    val existing = repository.getPeerById(resolvedPeer.id)
                    val updatedPeer = if (existing != null) {
                        existing.copy(
                            name = resolvedPeer.name,
                            avatar = resolvedPeer.avatar,
                            ip = resolvedPeer.ip,
                            port = resolvedPeer.port,
                            lastSeen = System.currentTimeMillis()
                        )
                    } else {
                        resolvedPeer.copy(lastSeen = System.currentTimeMillis())
                    }
                    repository.insertPeer(updatedPeer)
                }
            }
        ).apply {
            start()
        }

        // Sync scanning & discovered flows with UI
        viewModelScope.launch {
            p2pManager?.isScanning?.collect { isScanning.value = it }
        }
        viewModelScope.launch {
            p2pManager?.discoveredPeers?.collect { list ->
                discoveredPeers.value = list
            }
        }
    }

    fun saveProfile(name: String, avatar: String) {
        profileManager.saveProfile(name, avatar)
        initP2pEngine()
        _currentScreen.value = Screen.Dashboard
    }

    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
        if (screen is Screen.ChatRoom) {
            loadMessagesForPeer(screen.peer.id)
        }
    }

    fun loadMessagesForPeer(peerId: String) {
        viewModelScope.launch {
            repository.getMessagesForPeer(peerId).collect { list ->
                _chatMessages.value = list
            }
        }
    }

    fun sendMessage(peer: Peer, text: String, type: String = "text") {
        if (text.isBlank()) return

        val messageId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()

        val newMessage = Message(
            id = messageId,
            chatPeerId = peer.id,
            senderId = myUserId,
            senderName = profileManager.getUsername(),
            content = text,
            type = type,
            timestamp = timestamp,
            isReceived = false,
            isRead = true
        )

        viewModelScope.launch(Dispatchers.IO) {
            // Save to local database
            repository.insertMessage(newMessage)

            // Save peer in case they are not persisted yet
            repository.insertPeer(peer.copy(lastSeen = timestamp))

            // Attempt to send over network
            val sentSuccessfully = p2pManager?.sendMessage(peer, text, type) ?: false
            Log.d(tag, "Message delivery status to ${peer.name}: $sentSuccessfully")

            // Overwrite details or reload messages
            loadMessagesForPeer(peer.id)
        }
    }

    fun connectManually(ip: String, port: Int, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val targetIp = ip.trim()
        if (targetIp.isEmpty()) {
            onError("IP address cannot be empty.")
            return
        }
        if (port !in 1..65535) {
            onError("Port must be between 1 and 65535.")
            return
        }

        p2pManager?.connectToManualIp(
            ip = targetIp,
            port = port,
            onSuccess = { resolvedPeer ->
                viewModelScope.launch(Dispatchers.Main) {
                    onSuccess()
                    navigateTo(Screen.ChatRoom(resolvedPeer))
                }
            },
            onError = { errMsg ->
                viewModelScope.launch(Dispatchers.Main) {
                    onError(errMsg)
                }
            }
        )
    }

    fun deleteChat(peerId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteMessagesForPeer(peerId)
            repository.deletePeer(peerId)
        }
    }

    fun restartDiscovery() {
        localIpAddress = P2pManager.getLocalIpAddress()
        p2pManager?.stopDiscovery()
        p2pManager?.startDiscovery()
    }

    fun isPeerOnline(peerId: String): Boolean {
        return p2pManager?.isPeerOnline(peerId) ?: false
    }

    override fun onCleared() {
        p2pManager?.stop()
        super.onCleared()
    }
}
