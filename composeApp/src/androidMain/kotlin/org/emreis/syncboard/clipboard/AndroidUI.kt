@file:OptIn(ExperimentalMaterial3Api::class)

package org.emreis.syncboard.clipboard

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Topic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.compose_util.BannerAd
import org.emreis.syncboard.application.MyClipboardApp
import org.emreis.syncboard.models.ClipboardItem
import org.emreis.syncboard.models.FileInfo
import org.emreis.syncboard.models.Peer
import org.emreis.syncboard.ui.theme.ProjectFusionTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AndroidUI(
    allPeers: List<Peer>,
    onlinePeerIds: Set<String>,
    history: List<ClipboardItem>,
    onCopyText: (String) -> Unit,
    onRequestFile: (FileInfo) -> Unit,
    onShareText: (String) -> Unit,
    onShareFile: () -> Unit
) {
    var showTextDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val adView = remember { AdView(context) }
    val adSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(LocalContext.current, 360)
    adView.adUnitId = "ca-app-pub-3940256099942544/9214589741"
    adView.setAdSize(adSize)

    LaunchedEffect(Unit) {
        val adRequest = AdRequest.Builder().build()
        adView.loadAd(adRequest)
    }

    ProjectFusionTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        title = { Text("Synapse") },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                        actions = {
                            // The new Peer Status Chip
                            AssistChip(
                                onClick = { isSheetOpen = true },
                                label = { Text("${onlinePeerIds.size} / ${allPeers.size} Peers") },
                                leadingIcon = { Icon(Icons.Default.People, contentDescription = "Peers") },
                                colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.padding(end = 16.dp)
                            )
                        }
                    )
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { showTextDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Share new item")
                    }
                }
            ) { paddingValues ->
                Column(Modifier.fillMaxSize().padding(paddingValues).padding(horizontal = 8.dp)) {
                    Text("Shared History", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (history.isEmpty()) {
                            EmptyHistoryState()
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
                                reverseLayout = true
                            ) {
                                items(history, key = {it.id}) { item ->
                                    when (item) {
                                        is ClipboardItem.Text -> {
                                            val sourceName = allPeers.find { it.id == item.sourcePeerId }?.name ?: item.sourcePeerId
                                            TextHistoryItem(
                                                modifier = Modifier.animateItem(),
                                                item.content, sourceName, onCopyText)
                                        }
                                        is ClipboardItem.File -> {
                                            val isAvailable = onlinePeerIds.contains(item.sourcePeerId)
                                            val sourceName = allPeers.find { it.id == item.sourcePeerId }?.name ?: item.sourcePeerId
                                            FileHistoryItem(modifier = Modifier.animateItem(),
                                                item.fileInfo, sourceName, isAvailable, onRequestFile)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    // --- The space for our future ad banner ---
                    Box(
                        modifier = Modifier.fillMaxWidth().height(60.dp).background(MaterialTheme.colorScheme.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        BannerAd(adView, Modifier)
                    }
                }

                if (isSheetOpen) {
                    ModalBottomSheet(
                        onDismissRequest = { isSheetOpen = false },
                        sheetState = sheetState
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Peer Status", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 16.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                items(allPeers) { peer ->
                                    val isOnline = onlinePeerIds.contains(peer.id)
                                    PeerStatusItem(peer, isOnline)
                                }
                            }
                        }
                    }
                }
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
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            adView.destroy()
        }
    }
}

@Composable
fun EmptyHistoryState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Sensors,
                contentDescription = "Empty State",
                modifier = Modifier.size(72.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
            Text(
                "Awaiting Transmission...",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                "Share an item from a peer or use the '+' button to begin.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}


@Composable
fun PeerStatusItem(peer: Peer, isOnline: Boolean) {
    val statusColor = if (isOnline) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(imageVector = Icons.Default.Circle, contentDescription = "Status", tint = statusColor, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(12.dp))
        Text(text = peer.name, color = statusColor, fontSize = 16.sp)
    }
}


@Composable
fun TextHistoryItem(modifier: Modifier,
                    item: String, sourcePeerName: String, onCopyClick: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    var isExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .clickable { isExpanded = !isExpanded }
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.TextFields, contentDescription = "Text item", tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(16.dp))
                Text(
                    text = item,
                    modifier = Modifier.weight(1f).animateContentSize(),
                    maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopyClick(item)
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy text", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                text = "from: $sourcePeerName",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun FileHistoryItem(modifier: Modifier,
                    item: FileInfo, sourcePeerName: String, isAvailable: Boolean, onSaveClick: (FileInfo) -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer(alpha = if (isAvailable) 1f else 0.5f)
            .clickable(enabled = isAvailable) { if (isAvailable) onSaveClick(item) }
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Topic, contentDescription = "File item", tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("from: $sourcePeerName", style = MaterialTheme.typography.labelSmall)
            }
            Icon(
                Icons.Default.Download, contentDescription = "Save file",
                tint = if (isAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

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

fun Modifier.glow(color: Color, alpha: Float = 0.2f, blurRadius: Float = 20f) = this.drawBehind {
    val paint = Paint()
    val frameworkPaint = paint.asFrameworkPaint()
    frameworkPaint.color = color.copy(alpha = alpha).toArgb()
    frameworkPaint.setShadowLayer(blurRadius, 0f, 0f, color.toArgb())
    drawIntoCanvas {
        it.drawRoundRect(
            0f, 0f, this.size.width, this.size.height,
            16.dp.toPx(), 16.dp.toPx(), paint
        )
    }
}