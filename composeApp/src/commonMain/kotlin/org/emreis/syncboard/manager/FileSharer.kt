package org.emreis.syncboard.manager

import org.emreis.syncboard.models.FileInfo

expect object FileSharer {
    /**
     * Called when a file is selected. It should store a mapping of the file's ID to its location.
     * @param path The platform-specific path or URI string.
     */
    fun trackFile(fileInfo: FileInfo, path: String)

    /**
     * Called when a peer requests a file. This function must start a temporary server
     * to host the file and return the port number it's running on.
     */
    suspend fun serveFile(fileId: String): Int

    /**
     * Called when a file has been downloaded. This function must save the bytes to disk.
     */
    fun saveFile(fileName: String, data: ByteArray)
}