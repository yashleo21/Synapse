@file:OptIn(ExperimentalMaterial3Api::class)

package org.emreis.syncboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.map
import org.emreis.syncboard.clipboard.AndroidUI
import org.emreis.syncboard.clipboard.service.ClipboardService
import org.emreis.syncboard.manager.P2PManager

class MainActivity : ComponentActivity() {
    private var p2pManager by mutableStateOf<P2PManager?>(null)
    private var isBound = false
    private val TAG = "MainActivity"

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as ClipboardService.LocalBinder
            this@MainActivity.p2pManager = binder.getService().p2pManager
            isBound = true
            Log.d(TAG, "Service connected P2P Manager: $p2pManager")
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            isBound = false
            Log.d(TAG, "Service disconnected")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        Intent(this, ClipboardService::class.java).also { intent ->
            startService(intent)
            bindService(intent, connection, Context.BIND_AUTO_CREATE)
        }

        setContent {
            val manager = p2pManager
            if (manager != null) {
                val allPeers by manager.allPeers.map { it.values.toList() }.collectAsState(initial = emptyList())
                val onlinePeerIds by manager.activeSessions.map { it.keys }.collectAsState(initial = emptySet())
                val history by manager.clipboardHistory.collectAsState()

                AndroidUI(
                    allPeers = allPeers,
                    onlinePeerIds = onlinePeerIds,
                    history = history,
                    onCopyText = { text ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("Copied Text", text)
                        clipboard.setPrimaryClip(clip)
                    },
                    onRequestFile = { fileInfo ->
                        manager.requestFile(fileInfo)
                    }
                )
            } else {
                MaterialTheme {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text("Project Fusion") },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    titleContentColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    ) { paddingValues ->
                        Text("Connecting to P2P Manager...",
                            modifier = Modifier.padding(paddingValues))
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }
}