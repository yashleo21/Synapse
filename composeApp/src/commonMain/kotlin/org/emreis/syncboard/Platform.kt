package org.emreis.syncboard

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
expect fun getLocalIpAddress(): String?