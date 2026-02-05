package edu.espe.manetpoc1.datos.wifi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.wifi.p2p.WifiP2pManager

/**
 * Escucha cambios en el estado de WiFi Direct (Conexiones, Peers)
 */
class WifiDirectReceiver(
    private val manager: WifiP2pManager?,
    private val canal: WifiP2pManager.Channel?,
    private val alConectarse: (String) -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                // BLOQUE: Obtener IP del nodo conectado
                manager?.requestConnectionInfo(canal) { info ->
                    if (info.groupFormed) {
                        val ip = if (info.isGroupOwner) "CLIENT_IP" else info.groupOwnerAddress.hostAddress
                        alConectarse(ip ?: "")
                    }
                }
            }
        }
    }
}