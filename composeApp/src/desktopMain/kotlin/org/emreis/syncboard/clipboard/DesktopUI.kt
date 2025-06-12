package org.emreis.syncboard.clipboard

import androidx.compose.desktop.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Topic
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.emreis.syncboard.models.ClipboardItem
import org.emreis.syncboard.models.FileInfo
import org.emreis.syncboard.models.Peer

@Composable
fun DesktopUI(
    allPeers: List<Peer>, // We now receive ALL peers
    onlinePeerIds: Set<String>, // And a SET of IDs for who is online
    history: List<ClipboardItem>,
    onCopyText: (String) -> Unit,
    onRequestFile: (FileInfo) -> Unit
) {
    MaterialTheme {
        Row(Modifier.fillMaxSize()) {
            Surface(modifier = Modifier.width(200.dp).fillMaxHeight(), elevation = 4.dp) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Peer Status", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Iterate through the master list of all peers
                        items(allPeers) { peer ->
                            // Check if the current peer's ID is in the set of online IDs
                            val isOnline = onlinePeerIds.contains(peer.id)
                            PeerStatusItem(peer, isOnline)
                        }
                    }
                }
            }


            // Main content area for the history
            Column(modifier = Modifier.padding(16.dp).weight(1f)) {
                Text("Shared History", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    reverseLayout = true // Shows newest items at the top
                ) {
                    items(history) { item ->
                        when (item) {
                            is ClipboardItem.Text -> {
                                val sourceName = allPeers.find { it.id == item.sourcePeerId }?.name ?: item.sourcePeerId

                                TextHistoryItem(item.content, sourceName, onCopyText)
                            }
                            is ClipboardItem.File -> {
                                val isAvailable = onlinePeerIds.contains(item.sourcePeerId)
                                val sourceName = allPeers.find { it.id == item.sourcePeerId }?.name ?: item.sourcePeerId
                                FileHistoryItem(item.fileInfo, sourceName, isAvailable, onRequestFile)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PeerStatusItem(peer: Peer, isOnline: Boolean) {
    val statusColor = if (isOnline) Color(0xFF2E7D32) else Color.Gray // Dark Green or Gray
    val textColor = if (isOnline) MaterialTheme.colors.onSurface else Color.Gray

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Default.Circle,
            contentDescription = "Status",
            tint = statusColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = peer.name,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TextHistoryItem(text: String, sourcePeerName: String, onCopyClick: (String) -> Unit) {
    Card(elevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, contentDescription = "Text item", modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(16.dp))
                Text(
                    text = text,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(16.dp))
                IconButton(onClick = { onCopyClick(text) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy text")
                }
            }
            // Add the source name at the bottom
            Text(
                text = "from: $sourcePeerName",
                fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                style = MaterialTheme.typography.caption
            )
        }
    }
}

@Composable
fun FileHistoryItem(fileInfo: FileInfo, sourcePeerName: String, isAvailable: Boolean, onSaveClick: (FileInfo) -> Unit) {
    Card(
        elevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer(alpha = if (isAvailable) 1f else 0.5f)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Topic, contentDescription = "File item", modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(fileInfo.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Add the source name below the file name
                Text("from: $sourcePeerName", fontSize = 12.sp, style = MaterialTheme.typography.caption)
            }
            Spacer(Modifier.width(16.dp))
            IconButton(
                onClick = { onSaveClick(fileInfo) },
                enabled = isAvailable
            ) {
                Icon(Icons.Default.Download, contentDescription = "Save file")
            }
        }
    }
}