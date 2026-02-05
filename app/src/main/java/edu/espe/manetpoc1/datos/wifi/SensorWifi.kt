package edu.espe.manetpoc1.datos.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log

/**
 * Implementación del sensor WiFi Direct. 
 * Basado en el flujo: Solo se activa si el Nodo Local es PUENTE.
 */
class SensorWifi(
    private val contexto: Context,
    private val esNodoPuente: Boolean, // Decisión inicial del flujo
    private val idCluster: Int,
    private val alRecibirPaquete: (ByteArray, String) -> Unit
) {
    private val manager: WifiP2pManager? = contexto.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val canal: WifiP2pManager.Channel? = manager?.initialize(contexto, contexto.mainLooper, null)
    private var servidorSocket: ServidorSocketWifi? = null

    @SuppressLint("MissingPermission")
    fun iniciar() {
        // BLOQUE: ¿Nodo Local es puente?
        if (!esNodoPuente) {
            Log.d("WiFi", "Sensor inactivo: Este nodo no es Puente.")
            return 
        }

        // BLOQUE: ¿Cluster = C1? (Determina quién crea el grupo inter-cluster)
        if (idCluster == 1) {
            manager?.createGroup(canal, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Log.d("WiFi", "Puente C1: Actuando como Group Owner Inter-cluster")
                    iniciarServidorEscucha()
                }
                override fun onFailure(reason: Int) { Log.e("WiFi", "Error: $reason") }
            })
        } else {
            // BLOQUE: Descubrir y conectar al Puente del Cluster 1
            descubrirYConectarse()
            iniciarServidorEscucha()
        }
    }

    private fun iniciarServidorEscucha() {
        servidorSocket = ServidorSocketWifi(alRecibirPaquete)
        servidorSocket?.iniciar()
    }

    @SuppressLint("MissingPermission")
    private fun descubrirYConectarse() {
        manager?.discoverPeers(canal, null)
        // La conexión se completa en el WifiDirectReceiver al detectar al otro puente
    }

    fun enviarBytes(ipDestino: String, datos: ByteArray) {
        if (esNodoPuente) {
            ClienteSocketWifi().enviar(ipDestino, datos)
        }
    }

    fun detener() {
        servidorSocket?.detener()
        manager?.removeGroup(canal, null)
    }
}
