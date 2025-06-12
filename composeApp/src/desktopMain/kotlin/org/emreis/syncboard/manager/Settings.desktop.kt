package org.emreis.syncboard.manager

import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.prefs.Preferences

actual object Settings {
    private const val DEVICE_NAME_KEY = "device_name"
    private const val FILE_MAP_KEY = "file_source_map"

    private val prefs: Preferences = Preferences.userNodeForPackage(Settings::class.java)

    actual fun getDeviceName(): String? {
        return prefs.get(DEVICE_NAME_KEY, null)
    }

    actual fun saveDeviceName(name: String) {
        prefs.put(DEVICE_NAME_KEY, name)
    }

    actual fun getFileMap(): Map<String, String> {
        val jsonString = prefs.get(FILE_MAP_KEY, null)
        return if (jsonString != null) {
            try {
                // Deserialize the JSON string back into a map
                Json.decodeFromString(
                    MapSerializer(String.serializer(), String.serializer()),
                    jsonString
                )
            } catch (e: Exception) {
                emptyMap() // Return empty map if JSON is corrupted
            }
        } else {
            emptyMap()
        }
    }

    actual fun saveFileMap(map: Map<String, String>) {
        // Serialize the map into a JSON string
        val jsonString = Json.encodeToString(
            MapSerializer(String.serializer(), String.serializer()),
            map
        )
        prefs.put(FILE_MAP_KEY, jsonString)
    }
}