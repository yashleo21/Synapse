package org.emreis.syncboard.clipboard

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.emreis.syncboard.models.FileInfo
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.io.File
import java.nio.file.Files

class ClipboardManager(
    private val onTextChanged: (String) -> Unit,
    private val onFileCopied: (File) -> Unit,
) {
    private val clipboard = Toolkit.getDefaultToolkit().systemClipboard
    private var lastClipboardText: String? = null
    private var lastFilePaths: String? = null

    private var isSettingInternally = false

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun startListening() {
        scope.launch {
            while (currentCoroutineContext().isActive) {
                try {
                    if (isSettingInternally) {
                        delay(200) // Small delay to let the clipboard operation settle
                        continue
                    }

                    if (clipboard.isDataFlavorAvailable(DataFlavor.javaFileListFlavor)) {
                        @Suppress("UNCHECKED_CAST")
                        val fileList = clipboard.getData(DataFlavor.javaFileListFlavor) as? List<File>

                        // For our MVP, we'll only handle the first file if multiple are copied
                        val firstFile = fileList?.firstOrNull()
                        val currentFilePaths = fileList?.joinToString { it.path }

                        if (firstFile != null && currentFilePaths != lastFilePaths) {
                            lastFilePaths = currentFilePaths
                            lastClipboardText = null
                            onFileCopied(firstFile)
                        }
                    } else if (clipboard.isDataFlavorAvailable(DataFlavor.stringFlavor)) {
                        val currentText = clipboard.getData(DataFlavor.stringFlavor) as String
                        if (currentText != lastClipboardText) {
                            lastClipboardText = currentText
                            onTextChanged(currentText)
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    println("Could not read clipboard: ${e.message}")
                }
                delay(750)
            }
        }
    }

    fun setText(text: String) {
        if (text != lastClipboardText) {
            try {
                // Raise the flag before changing the clipboard
                isSettingInternally = true
                val selection = StringSelection(text)
                clipboard.setContents(selection, selection)
                lastClipboardText = text
                lastFilePaths = null
            } catch (e: IllegalStateException) {
                e.printStackTrace()
            } finally {
                // Always lower the flag after the operation
                isSettingInternally = false
            }
        }
    }

    fun stopListening() {
        scope.cancel()
    }
}