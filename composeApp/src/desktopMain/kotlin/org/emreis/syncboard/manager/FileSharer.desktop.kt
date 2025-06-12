package org.emreis.syncboard.manager

import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondFile
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.emreis.syncboard.models.FileInfo
import java.io.File
import java.io.FileOutputStream
import io.ktor.server.application.*

actual object FileSharer {

    private val fileSourceMap = Settings.getFileMap().toMutableMap()
    private val scope = CoroutineScope(Dispatchers.IO)


    actual fun trackFile(fileInfo: FileInfo, path: String) {
        // Add the new file to the in-memory map
        fileSourceMap[fileInfo.id] = path
        // Immediately save the updated map to disk
        Settings.saveFileMap(fileSourceMap)
        println("Tracking file: ${File(path).name} with ID: ${fileInfo.id}. Map saved.")
    }


    actual suspend fun serveFile(fileId: String): Int {
        // Get the path from our map, then create the File object
        val filePath = fileSourceMap[fileId]
            ?: throw Exception("File with ID $fileId not found in persistent map.")

        val file = File(filePath)

        // ... (The rest of the serveFile function is exactly the same) ...
        val server = embeddedServer(CIO, port = 0) {
            routing {
                get("/download") {
                    call.respondFile(file)
                }
            }
        }
        server.start(wait = false)
        val port = server.engine.resolvedConnectors().first().port

        scope.launch {
            delay(60_000)
            server.stop(1000, 1000)
            // No need to remove from map here anymore, let it persist
            println("Temporary file server on port $port stopped.")
        }
        return port
    }


    actual fun saveFile(fileName: String, data: ByteArray) {
        val downloadsDir = File(System.getProperty("user.home"), "Downloads")
        // Ensure the Downloads directory exists
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }
        var destinationFile = File(downloadsDir, fileName)
        if (destinationFile.exists()) {
            val baseName = fileName.substringBeforeLast('.', missingDelimiterValue = fileName)
            val extension = fileName.substringAfterLast('.', "")
            var counter = 1

            // Loop until we find a filename that doesn't exist
            do {
                val newName = if (extension.isEmpty()) {
                    "$baseName ($counter)"
                } else {
                    "$baseName ($counter).$extension"
                }
                destinationFile = File(downloadsDir, newName)
                counter++
            } while (destinationFile.exists())
        }
        FileOutputStream(destinationFile).use {
            it.write(data)
        }
        println("File saved to ${destinationFile.absolutePath}")
    }

}