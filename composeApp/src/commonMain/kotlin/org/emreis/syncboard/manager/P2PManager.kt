package org.emreis.syncboard.manager

import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.statement.readBytes
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.WebSocketSession
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.emreis.syncboard.getLocalIpAddress
import org.emreis.syncboard.models.ClipboardItem
import org.emreis.syncboard.models.FileInfo
import org.emreis.syncboard.models.NetworkMessage
import org.emreis.syncboard.models.Peer

class P2PManager(port: Int) {

    private val baseName = getOrCreateDeviceName()
    private val uniqueInstanceName = "$baseName ($port)"

    private val myPeer: Peer = Peer(
        id = uniqueInstanceName,
        name = uniqueInstanceName,
        ipAddress = getLocalIpAddress() ?: "127.0.0.1",
        port = port
    )

    private val _allPeers = MutableStateFlow<Map<String, Peer>>(emptyMap())
    val allPeers = _allPeers.asStateFlow()

    private val _activeSessions = MutableStateFlow<Map<String, WebSocketSession>>(emptyMap())
    val activeSessions = _activeSessions.asStateFlow()

    private val _clipboardHistory = MutableStateFlow<List<ClipboardItem>>(emptyList())
    val clipboardHistory = _clipboardHistory.asStateFlow()

    private val pendingDownloads = mutableMapOf<String, FileInfo>()

    private val coroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private val client = HttpClient { install(io.ktor.client.plugins.websocket.WebSockets) }
    private val discoveryService = getDiscoveryService()
    private var hasSyncedHistory = false


    fun start() {
        println("Starting P2P Manager for peer: ${myPeer.name} at ${myPeer.ipAddress}")
        coroutineScope.launch { startServer() }
        discoveryService.start(
            myPeer = myPeer,
            onPeerFound = { discoveredPeer ->
                if (discoveredPeer.id != myPeer.id) {
                    println("Peer found: ${discoveredPeer.name}. Adding to list and connecting.")
                    _allPeers.update { it + (discoveredPeer.id to discoveredPeer) }
                    if (!_activeSessions.value.containsKey(discoveredPeer.id)) {
                        coroutineScope.launch { connectToPeer(discoveredPeer) }
                    }
                }
            },
            onPeerLost = { lostPeer ->
                println("Peer lost: ${lostPeer.name}. Removing from lists.")
                _allPeers.update { it - lostPeer.id }
                _activeSessions.update { it - lostPeer.id } // Also remove from active sessions
            }
        )
    }

    private suspend fun connectToPeer(peer: Peer, retries: Int = 3) {
        println("Discovered new peer, attempting to connect: ${peer.name}")
        if (retries <= 0) {
            println("Failed to connect to ${peer.name} after multiple retries. Marking as disconnected.")
            return
        }
        println("Attempting to connect via WebSocket to: ${peer.name} (Retries left: $retries)")
        try {
            client.webSocket(host = peer.ipAddress, port = peer.port, path = "/clipboard") {
                println("Successfully connected to peer: ${peer.name}")
                // On successful connection, add them to the "connected" list.
                _activeSessions.update { it + (peer.id to this) }
                val announcementJson = Json.encodeToString<NetworkMessage>(NetworkMessage.AnnouncePresence(myPeer))
                send(Frame.Text(announcementJson))
                handleIncomingMessages(this)
            }
        } catch (e: Exception) {
            println("Failed to connect to peer ${peer.name}: ${e.message}")
            delay(3000) // Wait 3 seconds before retrying
            connectToPeer(peer, retries - 1) // Decrement retry counter
        } finally {
            // When a connection ends for any reason, remove from connected/active lists.
            // mDNS will re-discover them if they are still online.
            println("WebSocket connection to ${peer.name} ended.")
            _activeSessions.update { it - peer.id }
        }
    }

    private fun startServer() {
        if (myPeer.port < 1024) {
            println("WARNING: Attempting to bind to a privileged port (${myPeer.port}). This might fail without root permissions.")
        }
       server = embeddedServer(CIO, port = myPeer.port) {
            install(WebSockets)
            routing {
                webSocket("/clipboard") {
                    println("Source: ${myPeer.ipAddress}:${myPeer.port} A peer has established a WebSocket connection with us!")
                    // We don't know who this is yet until they announce themselves
                    handleIncomingMessages(this)
                }
            }
        }
        server?.start(wait = false)
    }

    // A generic function to handle all incoming messages from any session
    private suspend fun handleIncomingMessages(session: WebSocketSession) {
        var peerId: String? = null
        try {
            for (frame in session.incoming) {
                frame as? Frame.Text ?: continue
                val receivedText = frame.readText()
                val message = Json.decodeFromString<NetworkMessage>(receivedText)
                println("Received message: $message")

                when (message) {
                    is NetworkMessage.AnnouncePresence -> {
                        peerId = message.peer.id
                        val announcedPeer = message.peer
                        _allPeers.update { it + (announcedPeer.id to announcedPeer) }
                        _activeSessions.update { it + (announcedPeer.id to session) }
                        println("Peer ${message.peer.name} announced itself.")
                    }
                    is NetworkMessage.ClipboardTextUpdate -> {
                        val newItem = ClipboardItem.Text(message.sourcePeerId, message.text)
                        _clipboardHistory.update { listOf(newItem) + it }
                    }
                    is NetworkMessage.ClipboardFileUpdate -> {
                        println("Received file update: ${message.fileInfo.name}")

                        val newItem = ClipboardItem.File(message.sourcePeerId, message.fileInfo)
                        _clipboardHistory.update { listOf(newItem) + it }

                    }
                    is NetworkMessage.RequestFileTransfer -> {
                        val downloadPort = FileSharer.serveFile(message.fileId)
                        val response = NetworkMessage.FileTransferResponse(message.fileId, downloadPort, myPeer.id)
                        session.send(Frame.Text(Json.encodeToString<NetworkMessage>(response)))
                    }
                    is NetworkMessage.FileTransferResponse -> {
                        val peer = _allPeers.value[message.peerId]
                        println("Peer? $peer ")
                        if (peer != null) {
                            val fileInfo = pendingDownloads[message.fileId]
                            val fileName = fileInfo?.name ?: "download_${message.fileId}.unknown"
                            coroutineScope.launch {
                                downloadFile(peer, message, fileName)
                                pendingDownloads.remove(message.fileId)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            println("Error in session: ${e.message}")
        } finally {
            peerId?.let {
                println("Session for peer $it has ended.")
                _activeSessions.update { it - peerId }
            }
        }
    }

    // A generic function to send a message to all connected peers
    private suspend fun broadcast(message: NetworkMessage, fromPeerId: String? = null) {
        val messageJson = Json.encodeToString<NetworkMessage>(message)
        _activeSessions.value.forEach { (peerId, session) ->
            if (peerId != fromPeerId) {
                println("Broadcasting message to peer $peerId: MessageType: ${message::class.simpleName}")
                try {
                    session.send(Frame.Text(messageJson))
                } catch (e: Exception) {
                    println("Failed to send to peer $peerId: ${e.message}")
                }
            }
        }
    }

    private suspend fun downloadFile(peer: Peer, response: NetworkMessage.FileTransferResponse, fileName: String) {
        try {
            val url = "http://${peer.ipAddress}:${response.port}/download"
            println("Downloading file from: $url")

            val fileBytes = client.get(url).readBytes()
            FileSharer.saveFile(fileName, fileBytes) // Use the passed-in name

            println("File download successfully: $fileName")
        } catch (e: Exception) {
            println("File download failed: ${e.message}")
        }
    }

    private fun getOrCreateDeviceName(): String {
        var name = Settings.getDeviceName()
        if (name == null) {
            name = NameGenerator.generate()
            Settings.saveDeviceName(name)
        }
        return name
    }

    fun broadcastClipboardUpdate(text: String) {
        val newItem = ClipboardItem.Text(myPeer.id, text)
        _clipboardHistory.update { listOf(newItem) + it } // Update own history immediately
        coroutineScope.launch {
            broadcast(NetworkMessage.ClipboardTextUpdate(myPeer.id, text), fromPeerId = myPeer.id)
        }
    }

    fun broadcastFileUpdate(fileInfo: FileInfo, path: String) {
        FileSharer.trackFile(fileInfo, path)
        val newItem = ClipboardItem.File(myPeer.id, fileInfo)
        _clipboardHistory.update { listOf(newItem) + it } // Update own history immediately
        println("Broadcasting file update: ${fileInfo.name}")
        coroutineScope.launch {
            broadcast(NetworkMessage.ClipboardFileUpdate(myPeer.id, fileInfo), fromPeerId = myPeer.id)
        }
    }

    fun requestFile(fileInfo: FileInfo) {
        println("UI requested to download file: ${fileInfo.name} (ID: ${fileInfo.id})")
        pendingDownloads[fileInfo.id] = fileInfo
        coroutineScope.launch {
            broadcast(NetworkMessage.RequestFileTransfer(fileInfo.id), fromPeerId = myPeer.id)
        }
    }

    fun stop() {
        println("Stopping P2P Manager.")
        discoveryService.stop()
        server?.stop(1000, 5000)
        coroutineScope.cancel()
    }
}