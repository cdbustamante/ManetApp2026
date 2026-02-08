package edu.espe.manetpoc1.datos.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log
import edu.espe.manetpoc1.ManetService
import edu.espe.manetpoc1.modelos.TipoEnlace
import edu.espe.manetpoc1.modelos.Vecino

/**
 * Implementación del sensor WiFi Direct con Receiver integrado.
 * Resiliencia añadida: Reinicia el descubrimiento si se pierde la conexión.
 */
class SensorWifi(
    private val contexto: Context,
    private val esNodoPuente: Boolean,
    private val idCluster: Int,
    private val alRecibirPaquete: (ByteArray, String) -> Unit
) {
    private val manager: WifiP2pManager? = contexto.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private val canal: WifiP2pManager.Channel? = manager?.initialize(contexto, contexto.mainLooper, null)
    private var servidorSocket: ServidorSocketWifi? = null
    private var receiver: WifiDirectReceiver? = null

    @SuppressLint("MissingPermission")
    fun iniciar() {
        if (!esNodoPuente) {
            Log.d("WiFiSensor", "Sensor inactivo: Este nodo no es Puente.")
            return 
        }

        Log.i("WiFiSensor", "Iniciando WiFi Direct como PUENTE (Cluster $idCluster)")

        // REGISTRAR RECEIVER
        registrarReceiver()

        iniciarLogicaConexion()
    }

    @SuppressLint("MissingPermission")
    private fun iniciarLogicaConexion() {
        if (idCluster == 1) {
            manager?.createGroup(canal, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Log.i("WiFiSensor", "Grupo P2P creado (Dueño). Esperando clientes...")
                    iniciarServidorEscucha()
                }
                override fun onFailure(reason: Int) { 
                    Log.e("WiFiSensor", "Error creando grupo: $reason") 
                    // Reintentar si falla la creación del grupo (ej: busy)
                    if (reason == WifiP2pManager.BUSY) {
                        manager?.removeGroup(canal, object : WifiP2pManager.ActionListener {
                            override fun onSuccess() { iniciarLogicaConexion() }
                            override fun onFailure(r: Int) {}
                        })
                    }
                }
            })
        } else {
            Log.d("WiFiSensor", "Iniciando descubrimiento de pares...")
            descubrirYConectarse()
            iniciarServidorEscucha()
        }
    }

    private fun registrarReceiver() {
        if (receiver != null) {
            try { contexto.unregisterReceiver(receiver) } catch (e: Exception) {}
        }

        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
        }

        receiver = WifiDirectReceiver(manager, canal) { ipDestino ->
            if (ipDestino == "DISCONNECTED") {
                Log.w("WiFiSensor", "Desconexión detectada. Reiniciando lógica...")
                iniciarLogicaConexion()
            } else if (ipDestino != "ESPERAR_SALUDO") {
                Log.i("WiFiSensor", "¡CONEXIÓN WIFI ESTABLECIDA con $ipDestino!")
                enviarSaludoInicial(ipDestino)
            }
        }
        contexto.registerReceiver(receiver, intentFilter)
    }

    private fun enviarSaludoInicial(ip: String) {
        val miId = edu.espe.manetpoc1.dominios.ManejadorEstado.nodoLocal?.idNodo ?: "UNKNOWN"
        val handshake = "HANDSHAKE|$miId"
        Log.d("WiFiSensor", "Enviando saludo inicial WiFi a $ip: $handshake")
        enviarBytes(ip, handshake.toByteArray())
    }

    private fun iniciarServidorEscucha() {
        if (servidorSocket == null) {
            servidorSocket = ServidorSocketWifi { bytes, ipEmisor ->
                Log.d("WiFiSensor", "Datos recibidos por Socket de $ipEmisor")
                alRecibirPaquete(bytes, ipEmisor)
            }
            servidorSocket?.iniciar()
        }
    }

    @SuppressLint("MissingPermission")
    private fun descubrirYConectarse() {
        manager?.discoverPeers(canal, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { Log.d("WiFiSensor", "Busqueda de pares OK.") }
            override fun onFailure(reason: Int) { 
                Log.e("WiFiSensor", "Fallo busqueda: $reason")
                // Reintentar tras un breve delay si falla
                if (reason == WifiP2pManager.BUSY) {
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        descubrirYConectarse()
                    }, 5000)
                }
            }
        })
    }

    fun enviarBytes(ipDestino: String, datos: ByteArray) {
        if (esNodoPuente) {
            ClienteSocketWifi().enviar(ipDestino, datos)
        }
    }

    fun detener() {
        try {
            if (receiver != null) contexto.unregisterReceiver(receiver)
        } catch (e: Exception) {}
        
        servidorSocket?.detener()
        servidorSocket = null
        manager?.removeGroup(canal, null)
    }
}
