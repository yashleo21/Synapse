package org.emreis.syncboard

import java.net.NetworkInterface

actual fun getLocalIpAddress(): String? {
    NetworkInterface.getNetworkInterfaces().toList().forEach { networkInterface ->
        networkInterface.inetAddresses.toList().forEach { inetAddress ->
            if (!inetAddress.isLoopbackAddress && inetAddress.hostAddress.matches(Regex("\\d{1,3}(\\.\\d{1,3}){3}"))) {
                return inetAddress.hostAddress
            }
        }
    }
    return null
}