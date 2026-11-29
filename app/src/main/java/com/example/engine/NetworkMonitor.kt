package com.example.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkTransport {
    WIFI,
    CELLULAR,
    OTHER,
    NONE
}

data class NetworkStatus(
    val isConnected: Boolean = false,
    val transport: NetworkTransport = NetworkTransport.NONE
)

interface ConnectivityChecker {
    val status: StateFlow<NetworkStatus>
    fun isOnlineNow(): Boolean
}

class NetworkMonitor(context: Context) : ConnectivityChecker {

    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val _status = MutableStateFlow(queryCurrentStatus())
    override val status: StateFlow<NetworkStatus> = _status.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshStatus()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _status.value = evaluateCapabilities(networkCapabilities)
        }

        override fun onLost(network: Network) {
            refreshStatus()
        }

        override fun onUnavailable() {
            _status.value = NetworkStatus(isConnected = false, transport = NetworkTransport.NONE)
        }
    }

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }
    }

    override fun isOnlineNow(): Boolean {
        val current = queryCurrentStatus()
        _status.value = current
        return current.isConnected
    }

    fun refreshStatus() {
        _status.value = queryCurrentStatus()
    }

    private fun queryCurrentStatus(): NetworkStatus {
        val cm = connectivityManager ?: return NetworkStatus()
        return runCatching {
            val active = cm.activeNetwork ?: return NetworkStatus()
            val caps = cm.getNetworkCapabilities(active) ?: return NetworkStatus()
            evaluateCapabilities(caps)
        }.getOrDefault(NetworkStatus())
    }

    private fun evaluateCapabilities(caps: NetworkCapabilities): NetworkStatus {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val connected = hasInternet && isValidated
        val transport = when {
            !connected -> NetworkTransport.NONE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            else -> NetworkTransport.OTHER
        }
        return NetworkStatus(isConnected = connected, transport = transport)
    }

    fun release() {
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
    }
}
