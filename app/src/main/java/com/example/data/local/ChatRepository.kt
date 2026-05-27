package com.example.data.local

import com.example.data.model.Message
import com.example.data.model.Peer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(private val chatDao: ChatDao) {

    fun getMessagesForPeer(peerId: String): Flow<List<Message>> {
        return chatDao.getMessagesForPeer(peerId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun insertMessage(message: Message) {
        chatDao.insertMessage(message.toEntity())
    }

    fun getAllPeers(): Flow<List<Peer>> {
        return chatDao.getAllPeers().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    suspend fun insertPeer(peer: Peer) {
        chatDao.insertPeer(peer.toEntity())
    }

    suspend fun getPeerById(peerId: String): Peer? {
        return chatDao.getPeerById(peerId)?.toDomain()
    }

    suspend fun deleteMessagesForPeer(peerId: String) {
        chatDao.deleteMessagesForPeer(peerId)
    }

    suspend fun deletePeer(peerId: String) {
        chatDao.deletePeer(peerId)
    }
}

// Mappers
fun MessageEntity.toDomain() = Message(
    id = id,
    chatPeerId = chatPeerId,
    senderId = senderId,
    senderName = senderName,
    content = content,
    type = type,
    timestamp = timestamp,
    isReceived = isReceived,
    isRead = isRead
)

fun Message.toEntity() = MessageEntity(
    id = id,
    chatPeerId = chatPeerId,
    senderId = senderId,
    senderName = senderName,
    content = content,
    type = type,
    timestamp = timestamp,
    isReceived = isReceived,
    isRead = isRead
)

fun PeerEntity.toDomain() = Peer(
    id = id,
    name = name,
    avatar = avatar,
    ip = ip,
    port = port,
    isOnline = false,
    lastSeen = lastSeen
)

fun Peer.toEntity() = PeerEntity(
    id = id,
    name = name,
    avatar = avatar,
    ip = ip,
    port = port,
    lastSeen = lastSeen
)
