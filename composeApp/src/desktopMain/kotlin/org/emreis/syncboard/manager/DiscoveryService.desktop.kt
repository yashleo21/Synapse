package org.emreis.syncboard.manager

import org.emreis.syncboard.models.Peer
import java.net.InetAddress
import javax.jmdns.JmDNS
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

actual fun getDiscoveryService(): DiscoveryService {
    return JmDnsDiscoveryService()
}

class JmDnsDiscoveryService : DiscoveryService {
    private var jmdns: JmDNS? = null
    private val serviceType = "_clipboard._tcp.local."

    override fun start(myPeer: Peer, onPeerFound: (Peer) -> Unit, onPeerLost: (Peer) -> Unit) {
        Thread {
            try {
                // Create a JmDNS instance
                val address = InetAddress.getByName(myPeer.ipAddress)
                jmdns = JmDNS.create(address, myPeer.name)

                // Register a service listener
                jmdns?.addServiceListener(serviceType, object : ServiceListener {
                    override fun serviceAdded(event: javax.jmdns.ServiceEvent) {
                        // A service was found, we need to resolve it to get details
                        jmdns?.requestServiceInfo(event.type, event.name, 1)
                    }

                    override fun serviceRemoved(event: javax.jmdns.ServiceEvent) {
                        println("Service removed: ${event.name}")
                        val lostPeer = Peer(
                            id = event.name, name = event.name,
                            ipAddress = "", port = 0 // IP/port don't matter here
                        )
                        onPeerLost(lostPeer)
                    }

                    override fun serviceResolved(event: javax.jmdns.ServiceEvent) {
                        println("Service resolved: ${event.info.inet4Addresses.first().hostAddress}:${event.info.port}")
                        val discoveredPeer = Peer(
                            id = event.name, // Use the unique service name as ID
                            name = event.name,
                            ipAddress = event.info.inet4Addresses.first().hostAddress,
                            port = event.info.port
                        )
                        println("Discovered peer: $discoveredPeer")
                        onPeerFound(discoveredPeer)
                    }
                })

                // Register our own service
                val serviceInfo = ServiceInfo.create(
                    serviceType,
                    myPeer.id,
                    myPeer.port,
                    "A peer for Project Fusion"
                )
                jmdns?.registerService(serviceInfo)
                println("mDNS service registered for ${myPeer.name} with id ${myPeer.id}")

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }.start()
    }

    override fun stop() {
        jmdns?.unregisterAllServices()
        jmdns?.close()
    }
}