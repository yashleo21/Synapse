package org.emreis.syncboard.manager

expect object Settings {
    fun getDeviceName(): String?
    fun saveDeviceName(name: String)
    fun getFileMap(): Map<String, String>
    fun saveFileMap(map: Map<String, String>)
}