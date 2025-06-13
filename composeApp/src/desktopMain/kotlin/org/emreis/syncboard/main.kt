package org.emreis.syncboard

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.flow.map
import org.emreis.syncboard.clipboard.ClipboardManager
import org.emreis.syncboard.clipboard.DesktopUI
import org.emreis.syncboard.manager.P2PManager
import org.emreis.syncboard.models.FileInfo
import org.emreis.syncboard.ui.theme.ProjectFusionTheme
import java.awt.datatransfer.DataFlavor
import java.awt.dnd.DnDConstants
import java.awt.dnd.DropTarget
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.awt.dnd.DropTargetEvent
import java.awt.dnd.DropTargetListener
import java.io.File
import java.nio.file.Files
import javax.swing.JPanel

fun main(args: Array<String>) = application {
    System.setProperty("compose.interop.blending", "true")

    val port = args.firstOrNull()?.toIntOrNull() ?: 8080
    val p2pManager = P2PManager(port)
    val clipboardManager = ClipboardManager(
        onTextChanged = { newText ->
            p2pManager.broadcastClipboardUpdate(newText)
        },
        onFileCopied = { newFile ->
            val fileInfo = FileInfo(
                name = newFile.name,
                size = newFile.length(),
                type = java.nio.file.Files.probeContentType(newFile.toPath())
            )
            p2pManager.broadcastFileUpdate(fileInfo, newFile.path)
        }
    )

    p2pManager.start()
    clipboardManager.startListening()

    val icon = painterResource("icon.png")

    println("Desktop app is running. P2P Manager is active on port $port.")
    println("Press Ctrl+C to exit.")

    Window(onCloseRequest = {
        p2pManager.stop()
        clipboardManager.stopListening()
        exitApplication()
    }, title = "Synapse - Port $port",
        icon = icon,
    ) {
        var isDragging by remember { mutableStateOf(false) }

        println("DEBUG: About to create DropTargetListener.")
        val dropTargetListener = object: DropTargetListener {
            override fun dragEnter(p0: DropTargetDragEvent?) {
                println("Drag Enter")
                isDragging = true
            }

            override fun dragOver(p0: DropTargetDragEvent?) {
                println("Drag Over")
            }

            override fun dragExit(p0: DropTargetEvent?) {
                println("Drag Exit")
            }

            override fun dropActionChanged(p0: DropTargetDragEvent?) {

            }

            override fun drop(dtde: DropTargetDropEvent) {
                dtde.acceptDrop(DnDConstants.ACTION_COPY)
                val transferable = dtde.transferable

                if (transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                    @Suppress("UNCHECKED_CAST")
                    val fileList = transferable.getTransferData(DataFlavor.javaFileListFlavor) as List<File>

                    fileList.firstOrNull()?.let { file ->
                        val fileInfo = FileInfo(
                            name = file.name,
                            size = file.length(),
                            type = Files.probeContentType(file.toPath())
                        )
                        p2pManager.broadcastFileUpdate(fileInfo, file.path)
                    }
                }
                dtde.dropComplete(true)
                isDragging = false
            }
        }

        // Attach the listener to the window
        println("DEBUG: Attaching DropTarget to window...")
        window.dropTarget = DropTarget(window, dropTargetListener)
        println("DEBUG: DropTarget has been set.")

        // Collect the new history state
        val allPeers by p2pManager.allPeers.collectAsState()
        val onlinePeerIds by p2pManager.activeSessions.map { it.keys }.collectAsState(initial = emptySet())
        val history by p2pManager.clipboardHistory.collectAsState()

        ProjectFusionTheme {
            Box(Modifier.fillMaxSize()) {
                SwingPanel(
                    modifier = Modifier.fillMaxSize(),
                    factory = {
                        JPanel().apply {
                            dropTarget = DropTarget(this, dropTargetListener)
                            background = java.awt.Color(0, 0, 0, 0)
                            isOpaque = false
                        }
                    }
                )

                DesktopUI(
                    allPeers = allPeers.values.toList(),
                    onlinePeerIds = onlinePeerIds, // Pass the Set of online IDs
                    history = history,
                    onCopyText = { text -> clipboardManager.setText(text) },
                    onRequestFile = { fileInfo -> p2pManager.requestFile(fileInfo) }
                )

                if (isDragging) {
                    Surface(color = Color.Black.copy(alpha = 0.3f)) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Drop files to share", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}