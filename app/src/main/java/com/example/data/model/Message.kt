package com.example.data.model

data class Peer(
    val id: String, // Can be user name or IP or a UUID
    val name: String,
    val avatar: String, // Avatar icon key (e.g., "fox", "bear", etc.)
    val ip: String,
    val port: Int,
    val isOnline: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis()
)

data class Message(
    val id: String,
    val chatPeerId: String, // Who is this conversation with
    val senderId: String,
    val senderName: String,
    val content: String,
    val type: String, // "text" or "drawing"
    val timestamp: Long,
    val isReceived: Boolean,
    val isRead: Boolean = false
)
