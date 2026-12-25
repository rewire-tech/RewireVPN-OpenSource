package com.tahmidx.vpn.data.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import okhttp3.Dns
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.SocketFactory

/**
 * Resolves the non-VPN network that carries the control-plane API.
 *
 * While a tunnel is active Android makes the VPN the default network. Catalog
 * and profile requests must use the underlying Wi-Fi/cellular network instead,
 * otherwise an unreachable API host on a VPN node would block server switching.
 */
internal object UnderlyingNetwork {
    fun current(context: Context): Network? {
        val manager = context.applicationContext
            .getSystemService(ConnectivityManager::class.java) ?: return null
        val active = manager.activeNetwork
        val activeCaps = active?.let { manager.getNetworkCapabilities(it) }
        if (activeCaps != null &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            activeCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        ) {
            return active
        }
        return manager.allNetworks.firstOrNull { network ->
            val capabilities = manager.getNetworkCapabilities(network) ?: return@firstOrNull false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
        }
    }
}

internal class UnderlyingNetworkSocketFactory(private val context: Context) : SocketFactory() {
    override fun createSocket(): Socket {
        val socket = Socket()
        UnderlyingNetwork.current(context)?.let { network ->
            runCatching { network.bindSocket(socket) }
        }
        return socket
    }

    override fun createSocket(host: String, port: Int): Socket =
        createSocket().apply { connect(InetSocketAddress(host, port)) }

    override fun createSocket(
        host: String,
        port: Int,
        localHost: InetAddress,
        localPort: Int,
    ): Socket = createSocket().apply {
        bind(InetSocketAddress(localHost, localPort))
        connect(InetSocketAddress(host, port))
    }

    override fun createSocket(host: InetAddress, port: Int): Socket =
        createSocket().apply { connect(InetSocketAddress(host, port)) }

    override fun createSocket(
        address: InetAddress,
        port: Int,
        localAddress: InetAddress,
        localPort: Int,
    ): Socket = createSocket().apply {
        bind(InetSocketAddress(localAddress, localPort))
        connect(InetSocketAddress(address, port))
    }
}

internal class UnderlyingNetworkDns(private val context: Context) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val network = UnderlyingNetwork.current(context) ?: return Dns.SYSTEM.lookup(hostname)
        return network.getAllByName(hostname).toList()
    }
}
