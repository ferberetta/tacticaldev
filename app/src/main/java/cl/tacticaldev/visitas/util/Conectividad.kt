package cl.tacticaldev.visitas.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

// Informa si hay internet. Es una interfaz para poder simularla en pruebas.
interface Conectividad {
    val disponible: Flow<Boolean>
}

class ConectividadAndroid(context: Context) : Conectividad {

    private val manager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    override val disponible: Flow<Boolean> = callbackFlow {
        // Redes con internet disponibles en este momento. Se cuentan una a una
        // porque al perder una red el sistema puede seguir informándola como
        // activa unos instantes; así el "false" siempre llega y el "true"
        // siguiente dispara la sincronización.
        val redes = mutableSetOf<Network>()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                synchronized(redes) { redes.add(network) }
                trySend(true)
            }

            override fun onLost(network: Network) {
                val quedan = synchronized(redes) {
                    redes.remove(network)
                    redes.isNotEmpty()
                }
                trySend(quedan)
            }
        }

        val inicial = manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        trySend(inicial)
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        manager.registerNetworkCallback(request, callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
