@file:OptIn(ExperimentalUuidApi::class)

package org.emreis.syncboard.models

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

sealed class ClipboardItem(val id: String) {
    data class Text(val sourcePeerId: String, val content: String): ClipboardItem(id = Uuid.random().toString())
    data class File(val sourcePeerId: String, val fileInfo: FileInfo): ClipboardItem(id = Uuid.random().toString())
}