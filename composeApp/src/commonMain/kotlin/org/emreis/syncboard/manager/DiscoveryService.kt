package org.emreis.syncboard.manager

import org.emreis.syncboard.models.Peer

interface DiscoveryService {
    fun start(myPeer: Peer, onPeerFound: (Peer) -> Unit, onPeerLost: (Peer) -> Unit)
    fun stop()
}

expect fun getDiscoveryService(): DiscoveryService