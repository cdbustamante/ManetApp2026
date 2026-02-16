package edu.espe.manetpoc1.datos.wifi

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.NetworkInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log

/**
 * Escucha cambios en el estado de WiFi Direct.
 * CORRECCIÓN: Filtrado por Tipo de Dispositivo (Teléfonos) y Robustez.
 */
class WifiDirectReceiver(
    private val manager: WifiP2pManager?,
    private val canal: WifiP2pManager.Channel?,
    private val alCambiarEstado: (String) -> Unit
) : BroadcastReceiver() {

    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                manager?.requestPeers(canal) { peers ->
                    // FILTRO: Intentar conectar SOLO a Teléfonos ("10-") o Computadoras ("1-")
                    // Evita conectarse a Impresoras ("3-"), TVs, etc.
                    val target = peers.deviceList.find { device ->
                        // "10-" es el prefijo estándar para Mobile Phone
                        // "1-" es el prefijo para Computadora
                        val esTelefono = device.primaryDeviceType?.startsWith("10-") == true
                        val esPC = device.primaryDeviceType?.startsWith("1-") == true
                        val estaDisponible = device.status == WifiP2pDevice.AVAILABLE
                        
                        (esTelefono || esPC) && estaDisponible
                    }

                    if (target != null) {
                        Log.i("WiFiReceiver", "Dispositivo compatible encontrado: ${target.deviceName}. Intentando conectar...")
                        val config = WifiP2pConfig().apply {
                            deviceAddress = target.deviceAddress
                            // groupOwnerIntent = 0 // Preferimos ser clientes
                        }
                        manager?.connect(canal, config, null)
                    }
                }
            }

            WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {
                val networkInfo = intent.getParcelableExtra<NetworkInfo>(WifiP2pManager.EXTRA_NETWORK_INFO)
                
                if (networkInfo?.isConnected == true) {
                    manager?.requestConnectionInfo(canal) { info ->
                        if (info.groupFormed) {
                            if (info.isGroupOwner) {
                                Log.d("WiFiReceiver", "Soy Group Owner. Esperando saludo...")
                                alCambiarEstado("ESPERAR_SALUDO") 
                            } else {
                                val ipDueño = info.groupOwnerAddress.hostAddress
                                Log.i("WiFiReceiver", "Conectado a $ipDueño")
                                alCambiarEstado(ipDueño ?: "")
                            }
                        }
                    }
                } else if (networkInfo?.state == NetworkInfo.State.DISCONNECTED) {
                    Log.w("WiFiReceiver", "Red WiFi P2P Desconectada.")
                    alCambiarEstado("DISCONNECTED")
                }
            }
        }
    }
}
