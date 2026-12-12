package dev.hermes.android

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import dev.hermes.android.data.HermesRepository
import dev.hermes.android.notifications.BackgroundSyncWorker
import dev.hermes.android.notifications.NotificationChannels

/**
 * Process-wide application container keeping [HermesRepository] and its gateway WebSocket
 * alive across Activity lifecycle transitions and background foreground-service sync.
 */
class DoomieApplication : Application() {

    val repository: HermesRepository by lazy {
        HermesRepository(this)
    }

    private var networkCallbackRegistered = false

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.ensureCreated(this)
        registerNetworkCallback()
        runCatching { BackgroundSyncWorker.schedulePeriodic(this) }
    }

    private fun registerNetworkCallback() {
        if (networkCallbackRegistered) return
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        repository.onNetworkAvailable()
                    }

                    override fun onCapabilitiesChanged(
                        network: Network,
                        networkCapabilities: NetworkCapabilities,
                    ) {
                        if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                            repository.onNetworkAvailable()
                        }
                    }
                },
            )
            networkCallbackRegistered = true
        }
    }
}
