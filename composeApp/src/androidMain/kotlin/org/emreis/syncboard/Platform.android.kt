package org.emreis.syncboard

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import org.emreis.syncboard.manager.initializeDiscoveryService
import java.net.Inet4Address

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

@SuppressLint("StaticFieldLeak")
object PlatformDI {
    lateinit var context: Context
}

fun initializePlatform(context: Context) {
    PlatformDI.context = context
    initializeDiscoveryService(context) // Continue to initialize the discovery service
}

actual fun getPlatform(): Platform = AndroidPlatform()
actual fun getLocalIpAddress(): String? {
    val connectivityManager =
        PlatformDI.context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return null
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return null

    // We are interested in Wi-Fi or Ethernet, not cellular data for local network
    if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capabilities.hasTransport(
            NetworkCapabilities.TRANSPORT_ETHERNET
        )
    ) {
        val linkProperties = connectivityManager.getLinkProperties(network) ?: return null
        // Iterate through the link addresses to find the first IPv4 address
        for (linkAddress in linkProperties.linkAddresses) {
            val address = linkAddress.address
            if (address is Inet4Address && !address.isLoopbackAddress) {
                return address.hostAddress
            }
        }
    }
    return null // Return null if no suitable address is found
}