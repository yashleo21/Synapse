package org.emreis.syncboard.manager

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresExtension
import org.emreis.syncboard.PlatformDI
import org.emreis.syncboard.models.Peer
import java.net.Inet4Address
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private var discoveryService: DiscoveryService? = null
// An initializer function we'll call from our Android App's Application class
fun initializeDiscoveryService(context: Context) {
    discoveryService = AndroidNsdDiscoveryService()
}

actual fun getDiscoveryService(): DiscoveryService {
    return discoveryService ?: error("DiscoveryService has not been initialized on Android.")
}

class AndroidNsdDiscoveryService: DiscoveryService {

    private val context = PlatformDI.context
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val serviceType = "_clipboard._tcp."
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    // Store callbacks to be able to unregister them later
    private val activeCallbacks = mutableMapOf<String, NsdManager.ServiceInfoCallback>()
    private var executor: ExecutorService? = null

    @RequiresExtension(extension = Build.VERSION_CODES.TIRAMISU, version = 7)
    override fun start(
        myPeer: Peer,
        onPeerFound: (Peer) -> Unit,
        onPeerLost: (Peer) -> Unit
    ) {
        stop()
        executor = Executors.newSingleThreadExecutor()
        registerDevice(myPeer)
        discoverServices(myPeer, onPeerFound, onPeerLost)
    }

    private fun registerDevice(myPeer: Peer) {
        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                println("Android NSD Service Registered: ${serviceInfo.serviceName}")
            }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = myPeer.name
            serviceType = this@AndroidNsdDiscoveryService.serviceType
            port = myPeer.port
        }
        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
    }

    private fun discoverServices(
        myPeer: Peer,
        onPeerFound: (Peer) -> Unit,
        onPeerLost: (Peer) -> Unit
    ) {
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceName != myPeer.name) {
                    // Use the correct API based on the Android version
                    if (Build.VERSION.SDK_INT >= 34) {
                        resolveWithCallback(service, onPeerFound)
                    } else {
                        resolveWithLegacy(service, onPeerFound)
                    }
                }
            }

            @RequiresExtension(extension = Build.VERSION_CODES.TIRAMISU, version = 7)
            override fun onServiceLost(service: NsdServiceInfo) {
                println("NSD Service Lost: ${service.serviceName}")
                // Unregister any active callbacks for this service
                activeCallbacks.remove(service.serviceName)?.let {
                    try { nsdManager.unregisterServiceInfoCallback(it) } catch(e: Exception) {}
                }
                val lostPeer = Peer(service.serviceName, service.serviceName, "", 0)
                onPeerLost(lostPeer)
            }
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
    }

    @RequiresExtension(extension = Build.VERSION_CODES.TIRAMISU, version = 7)
    override fun stop() {
        registrationListener?.let {
            try { nsdManager.unregisterService(it) } catch (e: Exception) {}
            registrationListener = null
        }
        discoveryListener?.let {
            try { nsdManager.stopServiceDiscovery(it) } catch (e: Exception) {}
            discoveryListener = null
        }
        activeCallbacks.values.forEach {
            try { nsdManager.unregisterServiceInfoCallback(it) } catch (e: Exception) {}
        }
        activeCallbacks.clear()

        // Shut down the executor and nullify it
        executor?.shutdown()
        executor = null
    }

    @RequiresApi(34)
    private fun resolveWithCallback(serviceInfo: NsdServiceInfo, onPeerFound: (Peer) -> Unit) {
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceLost() {
                println("Service Lost (Callback API): ${serviceInfo.serviceName}")
            }
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                println("Failed to register ServiceInfoCallback: Error code $errorCode")
            }

            override fun onServiceUpdated(info: NsdServiceInfo) {
                val suitableAddress = info.hostAddresses.find { it is Inet4Address && !it.isLoopbackAddress }
                if (suitableAddress != null) {
                    val discoveredPeer = Peer(
                        id = info.serviceName, name = info.serviceName,
                        ipAddress = suitableAddress.hostAddress, port = info.port
                    )
                    onPeerFound(discoveredPeer)
                }
            }

            override fun onServiceInfoCallbackUnregistered() {
                println("ServiceInfoCallback unregistered for ${serviceInfo.serviceName}")
            }
        }
        activeCallbacks[serviceInfo.serviceName] = callback
        executor?.let {
            nsdManager.registerServiceInfoCallback(serviceInfo, it, callback)
        }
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