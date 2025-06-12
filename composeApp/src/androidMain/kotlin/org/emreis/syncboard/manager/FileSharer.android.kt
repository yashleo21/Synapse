package org.emreis.syncboard.manager

import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.emreis.syncboard.models.FileInfo
import androidx.core.net.toUri
import io.ktor.http.ContentDisposition
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondFile
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.util.reflect.TypeInfo
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.emreis.syncboard.PlatformDI
import org.slf4j.MDC.put
import java.io.File
import kotlin.reflect.typeOf

actual object FileSharer {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val fileSourceMap = mutableMapOf<String, Uri>()

    /**
     * Called when a file is selected. It should store a mapping of the file's ID to its location.
     * @param path The platform-specific path or URI string.
     */
    actual fun trackFile(fileInfo: FileInfo, path: String) {
        fileSourceMap[fileInfo.id] = path.toUri()
        println("Tracking file URI: $path with ID: ${fileInfo.id}")
    }

    /**
     * Called when a peer requests a file. This function must start a temporary server
     * to host the file and return the port number it's running on.
     */
    actual suspend fun serveFile(fileId: String): Int {
        val fileUri = fileSourceMap[fileId]
            ?: throw Exception("File with ID $fileId not found for serving.")
        val server = embeddedServer(CIO, port = 0) {
            routing {
                get("/download") {
                    val contentResolver = PlatformDI.context.contentResolver
                    val inputStream = contentResolver.openInputStream(fileUri)
                    val fileName = fileSourceMap[fileId]?.lastPathSegment ?: "file"

                    if (inputStream != null) {
                        val outgoingContent = object : OutgoingContent.ReadChannelContent() {
                            override fun readFrom(): ByteReadChannel = inputStream.toByteReadChannel()
                        }

                        call.response.header(
                            HttpHeaders.ContentDisposition,
                            ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, fileName).toString()
                        )

                        call.respond(outgoingContent)
                    } else {
                        call.respondText("File not found or unreadable.", status = HttpStatusCode.NotFound)
                    }
                }
            }
        }.start(wait = false)
        val port = server.engine.resolvedConnectors().first().port
        println("Temporary file server started on port $port for URI $fileUri")
        scope.launch {
            delay(60_000)
            server.stop(1000, 1000)
            fileSourceMap.remove(fileId)
            println("Temporary file server on port $port stopped.")
        }
        return port
    }

    /**
     * Called when a file has been downloaded. This function must save the bytes to disk.
     */
    actual fun saveFile(fileName: String, data: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Modern Scoped Storage for Android 10+
            val contentResolver = PlatformDI.context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                contentResolver.openOutputStream(uri)?.use { it.write(data) }
                println("File saved to Downloads using MediaStore: $fileName")
            }
        } else {
            // Legacy storage for Android 9 and older
            @Suppress("DEPRECATION")
            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val file = File(downloadsDir, fileName) // Note: This requires WRITE_EXTERNAL_STORAGE permission
            file.writeBytes(data)
            println("File saved to Downloads using legacy method: $fileName")
        }
    }
}