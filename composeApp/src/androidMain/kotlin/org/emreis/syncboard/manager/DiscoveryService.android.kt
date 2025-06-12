package org.emreis.syncboard.manager

import android.annotation.SuppressLint
import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.ext.SdkExtensions
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresExtension
import org.emreis.syncboard.models.Peer
import java.net.Inet4Address
import java.util.concurrent.Executors

private var discoveryService: DiscoveryService? = null
// An initializer function we'll call from our Android App's Application class
fun initializeDiscoveryService(context: Context) {
    discoveryService = AndroidNsdDiscoveryService(context)
}

actual fun getDiscoveryService(): DiscoveryService {
    return discoveryService ?: error("DiscoveryService has not been initialized on Android.")
}

class AndroidNsdDiscoveryService(private val context: Context): DiscoveryService {

    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val serviceTypeNsd = "_clipboard._tcp."
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private val activeCallbacks = mutableMapOf<String, NsdManager.ServiceInfoCallback>()
    private val executor = Executors.newSingleThreadExecutor()

    override fun start(myPeer: Peer, onPeerFound: (Peer) -> Unit) {
        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                // The service is now advertised on the network
                println("Android NSD Service Registered: ${serviceInfo.serviceName}")
            }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                println("Android NSD Service registration failed: Error code $errorCode")
            }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = myPeer.name
            serviceType = serviceTypeNsd
            port = myPeer.port
        }
        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)

        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceName != myPeer.name) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) { // API 34+
                        resolveWithCallback(service, onPeerFound)
                    } else {
                        resolveWithLegacy(service, onPeerFound)
                    }
                }
            }
            @SuppressLint("NewApi")
            override fun onServiceLost(service: NsdServiceInfo) {
                println("NSD Service Lost: ${service.serviceName}")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    activeCallbacks.remove(service.serviceName)?.let {
                        try { nsdManager.unregisterServiceInfoCallback(it) } catch (e: Exception) {e.printStackTrace()}
                    }
                }
            }
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                nsdManager.stopServiceDiscovery(this)
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        nsdManager.discoverServices(serviceTypeNsd, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
    }

    override fun stop() {
        registrationListener?.let {
            try { nsdManager.unregisterService(it) } catch (e: Exception) { /* ignore */ }
            registrationListener = null
        }
        discoveryListener?.let {
            try { nsdManager.stopServiceDiscovery(it) } catch (e: Exception) { /* ignore */ }
            discoveryListener = null
        }
        activeCallbacks.values.forEach {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && SdkExtensions.getExtensionVersion(
                        Build.VERSION_CODES.TIRAMISU) >= 7) {
                    nsdManager.unregisterServiceInfoCallback(it)
                }
            } catch (e: Exception) { /* ignore */ }
        }
        activeCallbacks.clear()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveWithCallback(serviceInfo: NsdServiceInfo, onPeerFound: (Peer) -> Unit) {
        // This is the new, correct implementation of the callback
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceLost() {
                // This is called when the specific service we are subscribed to is lost
                println("Service Lost (Callback API): ${serviceInfo.serviceName}")
            }

            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                println("Failed to register ServiceInfoCallback: Error code $errorCode")
            }

            override fun onServiceInfoCallbackUnregistered() {
                println("ServiceInfoCallback unregistered for ${serviceInfo.serviceName}")
            }

            override fun onServiceUpdated(info: NsdServiceInfo) {
                println("Service Updated (Callback API): ${info.serviceName}")
                val suitableAddress = info.hostAddresses.find { it is Inet4Address && !it.isLoopbackAddress }
                if (suitableAddress != null) {
                    val discoveredPeer = Peer(
                        id = info.serviceName, name = info.serviceName,
                        ipAddress = suitableAddress.hostAddress ?: "N/A", port = info.port
                    )
                    onPeerFound(discoveredPeer)
                }
            }
        }

        activeCallbacks[serviceInfo.serviceName] = callback
        nsdManager.registerServiceInfoCallback(serviceInfo, executor, callback)
    }

    private fun resolveWithLegacy(serviceInfo: NsdServiceInfo, onPeerFound: (Peer) -> Unit) {
        @Suppress("DEPRECATION")
        nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                val peerIp = resolvedInfo.host?.hostAddress
                if (peerIp != null) {
                    val discoveredPeer = Peer(
                        id = resolvedInfo.serviceName, name = resolvedInfo.serviceName,
                        ipAddress = peerIp, port = resolvedInfo.port
                    )
                    onPeerFound(discoveredPeer)
                }
            }
        })
    }
}