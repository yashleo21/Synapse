package org.emreis.syncboard.manager

import android.content.Context
import android.content.SharedPreferences
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.emreis.syncboard.PlatformDI
import androidx.core.content.edit

actual object Settings {
    private const val PREFS_NAME = "project_fusion_prefs"
    private const val DEVICE_NAME_KEY = "device_name"
    private const val FILE_MAP_KEY = "file_source_map"

    private val prefs: SharedPreferences by lazy {
        PlatformDI.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    actual fun getDeviceName(): String? {
        return prefs.getString(DEVICE_NAME_KEY, null)
    }

    actual fun saveDeviceName(name: String) {
        prefs.edit { putString(DEVICE_NAME_KEY, name) }
    }

    actual fun getFileMap(): Map<String, String> {
        val jsonString = prefs.getString(FILE_MAP_KEY, null)
        return if (jsonString != null) {
            try {
                Json.decodeFromString(
                    MapSerializer(String.serializer(), String.serializer()),
                    jsonString
                )
            } catch (e: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }
    }

    actual fun saveFileMap(map: Map<String, String>) {
        val jsonString = Json.encodeToString(
            MapSerializer(String.serializer(), String.serializer()),
            map
        )
        prefs.edit().putString(FILE_MAP_KEY, jsonString).apply()
    }
}