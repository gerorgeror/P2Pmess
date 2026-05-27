package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.example.data.model.Message
import com.example.data.model.Peer
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Collections
import java.util.UUID

class P2pManager(
    private val context: Context,
    private val myUserId: String,
    private val myUsernameProvider: () -> String,
    private val myAvatarProvider: () -> String,
    private val onMessageReceived: (Message) -> Unit,
    private val onPeerDetailsResolved: (Peer) -> Unit
) {
    private val tag = "P2pManager"
    private val serviceType = "_p2p-chat._tcp."

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var wifiMulticastLock: WifiManager.MulticastLock? = null

    private var serverSocket: ServerSocket? = null
    private var serverPort = 0
    private var isRunning = false

    private val coroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // List of active discovered NSD peers
    private val _discoveredPeers = MutableStateFlow<List<Peer>>(emptyList())
    val discoveredPeers: StateFlow<List<Peer>> = _discoveredPeers.asStateFlow()

    // Map of active persistent TCP connections by Peer ID -> ConnectionInstance
    private val activeConnections = Collections.synchronizedMap(mutableMapOf<String, ConnectionInstance>())

    // State of active scanning
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    init {
        try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            wifiMulticastLock = wifiManager.createMulticastLock("p2p_chat_multicast_lock").apply {
                setReferenceCounted(true)
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to create MulticastLock", e)
        }
    }

    fun start() {
        if (isRunning) return
        isRunning = true
        acquireMulticastLock()

        // Start Server Socket
        coroutineScope.launch(Dispatchers.IO) {
            try {
                // Open dynamic server socket
                val socket = ServerSocket(0)
                serverSocket = socket
                serverPort = socket.localPort
                Log.d(tag, "P2P Server Socket started on port: $serverPort")

                // Register service with NSD
                registerNsdService(serverPort)

                while (isRunning) {
                    val clientSocket = socket.accept()
                    Log.d(tag, "Accepted connection from: ${clientSocket.inetAddress.hostAddress}")
                    handleIncomingSocket(clientSocket)
                }
            } catch (e: Exception) {
                Log.e(tag, "Server Socket error", e)
            }
        }

        // Start scanning for other peers
        startDiscovery()
    }

    fun stop() {
        isRunning = false
        stopDiscovery()
        unregisterNsdService()
        releaseMulticastLock()

        try {
            serverSocket?.close()
        } catch (e: Exception) {
            Log.e(tag, "Error closing ServerSocket", e)
        }

        synchronized(activeConnections) {
            for (conn in activeConnections.values) {
                conn.close()
            }
            activeConnections.clear()
        }

        coroutineScope.cancel()
    }

    private fun acquireMulticastLock() {
        try {
            if (wifiMulticastLock?.isHeld == false) {
                wifiMulticastLock?.acquire()
                Log.d(tag, "MulticastLock acquired")
            }
        } catch (e: Exception) {
            Log.e(tag, "Error acquiring multicast lock", e)
        }
    }

    private fun releaseMulticastLock() {
        try {
            if (wifiMulticastLock?.isHeld == true) {
                wifiMulticastLock?.release()
                Log.d(tag, "MulticastLock released")
            }
        } catch (e: Exception) {
            Log.e(tag, "Error releasing multicast lock", e)
        }
    }

    // --- NSD Registration ---
    private fun registerNsdService(port: Int) {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "P2PChat-$myUserId"
            setServiceType(this@P2pManager.serviceType)
            setPort(port)
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                Log.d(tag, "NSD Service registered successfully: ${info.serviceName}")
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.e(tag, "NSD Registration failed: $errorCode")
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                Log.d(tag, "NSD Service unregistered: ${info.serviceName}")
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                Log.e(tag, "NSD Unregistration failed: $errorCode")
            }
        }

        try {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
        } catch (e: Exception) {
            Log.e(tag, "NSD registerService error", e)
        }
    }

    private fun unregisterNsdService() {
        registrationListener?.let {
            try {
                nsdManager.unregisterService(it)
            } catch (e: Exception) {
                Log.e(tag, "Error unregistering NSD service", e)
            }
        }
    }

    // --- NSD Discovery ---
    fun startDiscovery() {
        if (_isScanning.value) return
        _isScanning.value = true
        _discoveredPeers.value = emptyList()

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(tag, "NSD Discovery start failed: $errorCode")
                _isScanning.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(tag, "NSD Discovery stop failed: $errorCode")
                _isScanning.value = false
            }

            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(tag, "NSD Discovery started")
                _isScanning.value = true
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(tag, "NSD Discovery stopped")
                _isScanning.value = false
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.d(tag, "NSD Service found: ${serviceInfo.serviceName}")
                // Skip registering self
                if (serviceInfo.serviceName.contains(myUserId) || serviceInfo.serviceName == "P2PChat-$myUserId") {
                    Log.d(tag, "Skipping self service discovery")
                    return
                }

                // Resolve service details (IP & Port)
                resolveDecoupledService(serviceInfo)
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.d(tag, "NSD Service lost: ${serviceInfo.serviceName}")
                val peerId = serviceInfo.serviceName.replace("P2PChat-", "")
                _discoveredPeers.value = _discoveredPeers.value.filterNot { it.id == peerId }
            }
        }

        try {
            nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        } catch (e: Exception) {
            Log.e(tag, "NSD discoverServices error", e)
            _isScanning.value = false
        }
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
            } catch (e: Exception) {
                Log.e(tag, "Error stopping NSD discovery", e)
            }
        }
        discoveryListener = null
        _isScanning.value = false
    }

    private fun resolveDecoupledService(serviceInfo: NsdServiceInfo) {
        // Run resolve in IO
        coroutineScope.launch(Dispatchers.IO) {
            try {
                nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                        Log.e(tag, "NSD Resolve failed for ${info.serviceName} with error: $errorCode")
                    }

                    override fun onServiceResolved(info: NsdServiceInfo) {
                        val peerId = info.serviceName.replace("P2PChat-", "")
                        val hostAddress = info.host?.hostAddress ?: ""
                        val port = info.port

                        Log.d(tag, "NSD Resolved service: ${info.serviceName} at $hostAddress:$port")

                        // Query metadata by connecting or standard handshake
                        coroutineScope.launch(Dispatchers.Default) {
                            // Pre-fill peer if we can find its attributes or temporary placeholders,
                            // we will update once handshake completes or direct resolve.
                            val tempPeer = Peer(
                                id = peerId,
                                name = peerId.take(8), // Placeholder
                                avatar = "panda",
                                ip = hostAddress,
                                port = port,
                                isOnline = true
                            )
                            updateDiscoveredPeers(tempPeer)

                            // Ping / Handshake to get their proper username and avatar details
                            launchAndHandshake(tempPeer)
                        }
                    }
                })
            } catch (e: Exception) {
                Log.e(tag, "Resolve service exception", e)
            }
        }
    }

    private fun updateDiscoveredPeers(peer: Peer) {
        synchronized(_discoveredPeers) {
            val list = _discoveredPeers.value.toMutableList()
            val index = list.indexOfFirst { it.id == peer.id }
            if (index >= 0) {
                // Keep online status and overwrite attributes
                list[index] = peer.copy(isOnline = true)
            } else {
                list.add(peer.copy(isOnline = true))
            }
            _discoveredPeers.value = list
        }
    }

    private fun launchAndHandshake(peer: Peer) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val socket = Socket(peer.ip, peer.port)
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))

                // Send my handshake
                val handshakeJson = JSONObject().apply {
                    put("type", "handshake")
                    put("userId", myUserId)
                    put("name", myUsernameProvider())
                    put("avatar", myAvatarProvider())
                }
                writer.println(handshakeJson.toString())

                // Wait for their response handshake
                val responseLine = reader.readLine()
                if (responseLine != null) {
                    val responseJson = JSONObject(responseLine)
                    if (responseJson.optString("type") == "handshake") {
                        val resolvedName = responseJson.getString("name")
                        val resolvedAvatar = responseJson.getString("avatar")
                        val resolvedUserId = responseJson.getString("userId")

                        val resolvedPeer = Peer(
                            id = resolvedUserId,
                            name = resolvedName,
                            avatar = resolvedAvatar,
                            ip = peer.ip,
                            port = peer.port,
                            isOnline = true
                        )

                        Log.d(tag, "Handshake completed! Peer: $resolvedName ($resolvedAvatar)")
                        updateDiscoveredPeers(resolvedPeer)
                        onPeerDetailsResolved(resolvedPeer)

                        // Wrap socket into persistent session if not already connected
                        setupPersistentSession(resolvedUserId, socket, reader, writer, resolvedName, resolvedAvatar)
                    } else {
                        socket.close()
                    }
                } else {
                    socket.close()
                }
            } catch (e: Exception) {
                Log.e(tag, "Failed handshake connection with ${peer.id} at ${peer.ip}:${peer.port}")
            }
        }
    }

    // --- Managing Socket Connections ---
    private fun handleIncomingSocket(socket: java.net.Socket) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)

                // The first message MUST be a Handshake JSON
                val firstLine = reader.readLine()
                if (firstLine != null) {
                    val json = JSONObject(firstLine)
                    if (json.optString("type") == "handshake") {
                        val peerId = json.getString("userId")
                        val peerName = json.getString("name")
                        val peerAvatar = json.getString("avatar")
                        val peerIp = socket.inetAddress.hostAddress ?: ""
                        val peerPort = socket.port

                        // Respond with my handshake
                        val responseJson = JSONObject().apply {
                            put("type", "handshake")
                            put("userId", myUserId)
                            put("name", myUsernameProvider())
                            put("avatar", myAvatarProvider())
                        }
                        writer.println(responseJson.toString())

                        val resolvedPeer = Peer(
                            id = peerId,
                            name = peerName,
                            avatar = peerAvatar,
                            ip = peerIp,
                            port = peerPort,
                            isOnline = true
                        )

                        updateDiscoveredPeers(resolvedPeer)
                        onPeerDetailsResolved(resolvedPeer)

                        setupPersistentSession(peerId, socket, reader, writer, peerName, peerAvatar)
                    } else {
                        socket.close()
                    }
                } else {
                    socket.close()
                }
            } catch (e: Exception) {
                Log.e(tag, "Error handling incoming connection", e)
            }
        }
    }

    private fun setupPersistentSession(
        peerId: String,
        socket: Socket,
        reader: BufferedReader,
        writer: PrintWriter,
        peerName: String,
        peerAvatar: String
    ) {
        synchronized(activeConnections) {
            // If already have an active socket, close the old one
            activeConnections[peerId]?.let {
                Log.d(tag, "Closing redundant existing socket for $peerId")
                it.close()
            }

            val conn = ConnectionInstance(peerId, socket, reader, writer, peerName, peerAvatar,
                onMessage = { line ->
                    parseAndProcessMessage(line, peerId, peerName, peerAvatar)
                },
                onDisconnect = {
                    Log.d(tag, "Peer disconnected: $peerId")
                    activeConnections.remove(peerId)
                    // Mark resolved offline status
                    val currentDiscovered = _discoveredPeers.value.map { p ->
                        if (p.id == peerId) p.copy(isOnline = false) else p
                    }
                    _discoveredPeers.value = currentDiscovered
                }
            )
            activeConnections[peerId] = conn
            conn.startReadingLoop(coroutineScope)
        }
    }

    private fun parseAndProcessMessage(line: String, peerId: String, peerName: String, peerAvatar: String) {
        try {
            val json = JSONObject(line)
            val type = json.optString("type")
            if (type == "msg") {
                val msgId = json.getString("id")
                val content = json.getString("content")
                val msgType = json.getString("msgType") // "text" or "drawing"
                val timestamp = json.getLong("timestamp")

                val message = Message(
                    id = msgId,
                    chatPeerId = peerId,
                    senderId = peerId,
                    senderName = peerName,
                    content = content,
                    type = msgType,
                    timestamp = timestamp,
                    isReceived = true,
                    isRead = false
                )
                onMessageReceived(message)
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to parse incoming message JSON", e)
        }
    }

    /**
     * Send a local message to a peer over TCP
     */
    fun sendMessage(peer: Peer, text: String, type: String = "text"): Boolean {
        // 1. Get or create active session
        var conn = activeConnections[peer.id]
        if (conn == null || !conn.isValid) {
            // Synchronously try to connect
            try {
                Log.d(tag, "No active connection to ${peer.name}. Opening new connection to ${peer.ip}:${peer.port}")
                val socket = Socket(peer.ip, peer.port)
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))

                // Send handshake
                val handshakeJson = JSONObject().apply {
                    put("type", "handshake")
                    put("userId", myUserId)
                    put("name", myUsernameProvider())
                    put("avatar", myAvatarProvider())
                }
                writer.println(handshakeJson.toString())

                // Response handshake
                val responseLine = reader.readLine()
                if (responseLine != null) {
                    val responseJson = JSONObject(responseLine)
                    if (responseJson.optString("type") == "handshake") {
                        val resolvedName = responseJson.getString("name")
                        val resolvedAvatar = responseJson.getString("avatar")
                        val resolvedUserId = responseJson.getString("userId")

                        setupPersistentSession(resolvedUserId, socket, reader, writer, resolvedName, resolvedAvatar)
                        conn = activeConnections[resolvedUserId]
                    }
                }
            } catch (e: Exception) {
                Log.e(tag, "Could not open connection to peer ${peer.name} at ${peer.ip}:${peer.port}", e)
                return false
            }
        }

        val activeConn = conn
        if (activeConn != null && activeConn.isValid) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val msgId = UUID.randomUUID().toString()
                    val payload = JSONObject().apply {
                        put("type", "msg")
                        put("id", msgId)
                        put("chatPeerId", myUserId)
                        put("senderId", myUserId)
                        put("senderName", myUsernameProvider())
                        put("content", text)
                        put("msgType", type)
                        put("timestamp", System.currentTimeMillis())
                    }

                    activeConn.write(payload.toString())
                    Log.d(tag, "Sent message $msgId successfully over persistent TCP")
                } catch (e: Exception) {
                    Log.e(tag, "Failed to transmit payload", e)
                }
            }
            return true
        }
        return false
    }

    /**
     * Manually connect to an IP and Port
     */
    fun connectToManualIp(ip: String, port: Int, onSuccess: (Peer) -> Unit, onError: (String) -> Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            try {
                Log.d(tag, "Attempting manual IP connection to $ip:$port")
                val socket = Socket(ip, port)
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))

                // Send Handshake
                val handshakeJson = JSONObject().apply {
                    put("type", "handshake")
                    put("userId", myUserId)
                    put("name", myUsernameProvider())
                    put("avatar", myAvatarProvider())
                }
                writer.println(handshakeJson.toString())

                // Response handshake
                val responseLine = reader.readLine()
                if (responseLine != null) {
                    val responseJson = JSONObject(responseLine)
                    if (responseJson.optString("type") == "handshake") {
                        val peerId = responseJson.getString("userId")
                        val peerName = responseJson.getString("name")
                        val peerAvatar = responseJson.getString("avatar")

                        val resolvedPeer = Peer(
                            id = peerId,
                            name = peerName,
                            avatar = peerAvatar,
                            ip = ip,
                            port = port,
                            isOnline = true
                        )

                        withContext(Dispatchers.Main) {
                            onPeerDetailsResolved(resolvedPeer)
                            updateDiscoveredPeers(resolvedPeer)
                            onSuccess(resolvedPeer)
                        }

                        setupPersistentSession(peerId, socket, reader, writer, peerName, peerAvatar)
                    } else {
                        socket.close()
                        withContext(Dispatchers.Main) { onError("Invalid handshake response from Peer.") }
                    }
                } else {
                    socket.close()
                    withContext(Dispatchers.Main) { onError("Peer terminated connection during handshake.") }
                }
            } catch (e: Exception) {
                Log.e(tag, "Manual connection failed", e)
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: "Connection failed. Check IP and port.")
                }
            }
        }
    }

    fun isPeerOnline(peerId: String): Boolean {
        val conn = activeConnections[peerId]
        return conn != null && conn.isValid
    }

    // Class wrapping a single open read/write persistent session over plain TCP Sockets
    private class ConnectionInstance(
        val peerId: String,
        private val socket: Socket,
        private val reader: BufferedReader,
        private val writer: PrintWriter,
        val peerName: String,
        val peerAvatar: String,
        private val onMessage: (String) -> Unit,
        private val onDisconnect: () -> Unit
    ) {
        var isValid = true
            private set

        fun startReadingLoop(scope: CoroutineScope) {
            scope.launch(Dispatchers.IO) {
                try {
                    while (isValid) {
                        val line = reader.readLine() ?: break // EOF
                        onMessage(line)
                    }
                } catch (e: Exception) {
                    Log.e("ConnectionInstance", "Reading loop finished or crashed for $peerId", e)
                } finally {
                    handleDisconnect()
                }
            }
        }

        fun write(data: String) {
            try {
                writer.println(data)
            } catch (e: Exception) {
                Log.e("ConnectionInstance", "Failed writing data into socket", e)
                handleDisconnect()
            }
        }

        fun close() {
            isValid = false
            try { socket.close() } catch (e: Exception) {}
        }

        private fun handleDisconnect() {
            if (isValid) {
                isValid = false
                try { socket.close() } catch (e: Exception) {}
                onDisconnect()
            }
        }
    }

    companion object {
        fun getLocalIpAddress(): String? {
            try {
                val interfaces = Collections.list(NetworkInterface.getNetworkInterfaces())
                for (intf in interfaces) {
                    val addrs = Collections.list(intf.inetAddresses)
                    for (addr in addrs) {
                        if (!addr.isLoopbackAddress) {
                            val hostAddress = addr.hostAddress ?: ""
                            val isIPv4 = hostAddress.indexOf(':') < 0
                            if (isIPv4) {
                                return hostAddress
                            }
                        }
                    }
                }
            } catch (ex: Exception) {
                Log.e("P2pManager", "Error getting local IP address", ex)
            }
            return null
        }
    }
}
