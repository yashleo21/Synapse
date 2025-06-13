@file:OptIn(ExperimentalMaterial3Api::class)

package org.emreis.syncboard.clipboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Topic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.emreis.syncboard.models.ClipboardItem
import org.emreis.syncboard.models.FileInfo
import org.emreis.syncboard.models.Peer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidUI(
    allPeers: List<Peer>,
    onlinePeerIds: Set<String>,
    history: List<ClipboardItem>,
    onCopyText: (String) -> Unit,
    onRequestFile: (FileInfo) -> Unit,
    onShareText: (String) -> Unit, // New callback for sharing text
    onShareFile: () -> Unit // New callback to launch the file picker
) {
    var showTextDialog by remember { mutableStateOf(false) }

    MaterialTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Project Fusion") },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.primary,
                    )
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { showTextDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Share new item")
                }
            }
        ) { paddingValues ->
            if (showTextDialog) {
                ShareTextDialog(
                    onDismiss = { showTextDialog = false },
                    onConfirm = { text ->
                        onShareText(text)
                        showTextDialog = false
                    },
                    onShareFileClicked = {
                        onShareFile()
                        showTextDialog = false
                    }
                )
            }
            Column(Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 8.dp)) {
                // Peer Status Section
                Text("Peer Status", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(100.dp)) {
                    items(allPeers) { peer ->
                        PeerStatusItem(peer, onlinePeerIds.contains(peer.id))
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                // Shared History Section
                Text("Shared History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    reverseLayout = true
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
    val statusColor = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = "Status",
            tint = statusColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = peer.name,
            color = statusColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Composable
fun TextHistoryItem(text: String, sourcePeerName: String, onCopyClick: (String) -> Unit) {
    Card(elevation = CardDefaults.cardElevation(2.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, contentDescription = "Text item", modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(16.dp))
                Text(text = text, modifier = Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(16.dp))
                IconButton(onClick = { onCopyClick(text) }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy text")
                }
            }
            Text(text = "from: $sourcePeerName", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
fun FileHistoryItem(fileInfo: FileInfo, sourcePeerName: String, isAvailable: Boolean, onSaveClick: (FileInfo) -> Unit) {
    Card(
        elevation = CardDefaults.cardElevation(2.dp),
        modifier = Modifier.fillMaxWidth().graphicsLayer(alpha = if (isAvailable) 1f else 0.5f)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Topic, contentDescription = "File item", modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(fileInfo.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("from: $sourcePeerName", fontSize = 12.sp, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.width(16.dp))
            IconButton(onClick = { onSaveClick(fileInfo) }, enabled = isAvailable) {
                Icon(Icons.Default.Download, contentDescription = "Save file")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareTextDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    onShareFileClicked: () -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share New Item") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Enter text to share") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onShareFileClicked, modifier = Modifier.fillMaxWidth()) {
                    Text("Or Share a File...")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) onConfirm(text) },
                enabled = text.isNotBlank()
            ) {
                Text("Share Text")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}