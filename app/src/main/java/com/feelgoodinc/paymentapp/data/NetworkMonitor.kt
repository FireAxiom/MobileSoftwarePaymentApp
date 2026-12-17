package com.feelgoodinc.paymentapp.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

/**
 * Watches the device's real connection (Wi-Fi, mobile data, airplane mode) and calls [onChange]
 * on the main thread with true when online. Calls it once at the start with the current state.
 * Returns the function that stops watching.
 */
fun watchNetwork(context: Context, onChange: (online: Boolean) -> Unit): () -> Unit {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val main = Handler(Looper.getMainLooper())

    fun hasInternet(network: Network?): Boolean =
        connectivity.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    onChange(hasInternet(connectivity.activeNetwork))

    // The system calls these on a background thread; Compose state is updated on the main thread.
    val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            main.post { onChange(true) }
        }

        override fun onLost(network: Network) {
            // Only called when no default network is left. Don't ask for activeNetwork here: it can
            // still return the network that was just lost.
            main.post { onChange(false) }
        }
    }
    connectivity.registerDefaultNetworkCallback(callback)
    return { connectivity.unregisterNetworkCallback(callback) }
}
