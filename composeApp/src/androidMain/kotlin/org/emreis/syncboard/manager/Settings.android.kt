package org.emreis.syncboard.manager

import android.content.Context
import android.content.SharedPreferences
import org.emreis.syncboard.PlatformDI

actual object Settings {
    private const val PREFS_NAME = "project_fusion_prefs"
    private const val DEVICE_NAME_KEY = "device_name"

    private val prefs: SharedPreferences by lazy {
        PlatformDI.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    actual fun getDeviceName(): String? {
        return prefs.getString(DEVICE_NAME_KEY, null)
    }

    actual fun saveDeviceName(name: String) {
        prefs.edit().putString(DEVICE_NAME_KEY, name).apply()
    }
}