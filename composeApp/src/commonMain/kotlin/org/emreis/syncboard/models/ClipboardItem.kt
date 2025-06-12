package org.emreis.syncboard.models

sealed class ClipboardItem {
    data class Text(val sourcePeerId: String, val content: String): ClipboardItem()
    data class File(val sourcePeerId: String, val fileInfo: FileInfo): ClipboardItem()
}