package org.emreis.syncboard.models

import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

@Serializable
data class Peer(
    val id: String,
    val name: String,
    val ipAddress: String,
    val port: Int
)

@OptIn(ExperimentalUuidApi::class)
@Serializable
data class FileInfo(
    val id: String = Uuid.random().toString(),
    val name: String,
    val size: Long,
    val type: String?
)

@Serializable
sealed class NetworkMessage {
    @Serializable
    data class AnnouncePresence(val peer: Peer): NetworkMessage()

    @Serializable
    data class ClipboardTextUpdate(val sourcePeerId: String, val text: String): NetworkMessage()

    @Serializable
    data class ClipboardFileUpdate(val sourcePeerId: String, val fileInfo: FileInfo): NetworkMessage()

    @Serializable
    data class RequestFileTransfer(val fileId: String): NetworkMessage()

    @Serializable
    data class FileTransferResponse(val fileId: String, val port: Int, val peerId: String): NetworkMessage()
}