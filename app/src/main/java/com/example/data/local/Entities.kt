package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val chatPeerId: String,
    val senderId: String,
    val senderName: String,
    val content: String,
    val type: String, // "text" or "drawing"
    val timestamp: Long,
    val isReceived: Boolean,
    val isRead: Boolean = false
)

@Entity(tableName = "peers")
data class PeerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatar: String,
    val ip: String,
    val port: Int,
    val lastSeen: Long
)
