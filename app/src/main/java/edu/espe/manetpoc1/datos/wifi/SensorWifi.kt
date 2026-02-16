package edu.espe.manetpoc1.datos.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.content.IntentFilter
import android.net.wifi.p2p.WifiP2pManager
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Implementación del sensor WiFi Direct con Receiver integrado.
 * CORRECCIÓN: Watchdog de reconexión y limpieza de grupos.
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

    // Watchdog para mantener el descubrimiento vivo
    private val handler = Handler(Looper.getMainLooper())
    private var estaConectado = false
    private val INTERVALO_REINTENTO = 15000L // 15 segundos

    private val watchdogRunnable = object : Runnable {
        override fun run() {
            if (!estaConectado && esNodoPuente) {
                Log.d("WiFiSensor", "Watchdog: Intentando recuperar conexión WiFi...")
                iniciarLogicaConexion()
            }
            handler.postDelayed(this, INTERVALO_REINTENTO)
        }
    }

    @SuppressLint("MissingPermission")
    fun iniciar() {
        if (!esNodoPuente) return

        Log.i("WiFiSensor", "Iniciando WiFi Direct (Cluster $idCluster) con Watchdog.")
        registrarReceiver()
        
        // Arrancar watchdog
        handler.post(watchdogRunnable)
        iniciarServidorEscucha()
    }

    @SuppressLint("MissingPermission")
    private fun iniciarLogicaConexion() {
        // Verificar estado actual antes de romper todo
        manager?.requestConnectionInfo(canal) { info ->
            if (info != null && info.groupFormed) {
                estaConectado = true
                return@requestConnectionInfo
            }
            
            // Si NO hay grupo, limpiar y reintentar
            manager?.removeGroup(canal, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { procederConConexion() }
                override fun onFailure(reason: Int) { procederConConexion() }
            })
        }
    }

    @SuppressLint("MissingPermission")
    private fun procederConConexion() {
        if (idCluster == 1) {
            manager?.createGroup(canal, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    Log.i("WiFiSensor", "Grupo creado (Owner). Esperando clientes...")
                }
                override fun onFailure(reason: Int) { 
                    Log.e("WiFiSensor", "Error creando grupo: $reason") 
                }
            })
        } else {
            manager?.discoverPeers(canal, object : WifiP2pManager.ActionListener {
                override fun onSuccess() { Log.d("WiFiSensor", "Descubrimiento iniciado.") }
                override fun onFailure(reason: Int) { Log.e("WiFiSensor", "Fallo descubrimiento: $reason") }
            })
        }
    }

    private fun registrarReceiver() {
        if (receiver != null) try { contexto.unregisterReceiver(receiver) } catch (e: Exception) {}

        val intentFilter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
        }

        receiver = WifiDirectReceiver(manager, canal) { estado ->
            if (estado == "DISCONNECTED") {
                estaConectado = false
                Log.w("WiFiSensor", "WiFi desconectado. Watchdog se encargará.")
            } else if (estado == "ESPERAR_SALUDO") {
                estaConectado = true 
            } else {
                estaConectado = true
                Log.i("WiFiSensor", "Conectado a $estado")
                enviarSaludoInicial(estado)
            }
        }
        contexto.registerReceiver(receiver, intentFilter)
    }

    private fun enviarSaludoInicial(ip: String) {
        val miId = edu.espe.manetpoc1.dominios.ManejadorEstado.nodoLocal?.idNodo ?: "UNKNOWN"
        val handshake = "HANDSHAKE|$miId"
        enviarBytes(ip, handshake.toByteArray())
    }

    private fun iniciarServidorEscucha() {
        if (servidorSocket == null) {
            servidorSocket = ServidorSocketWifi { bytes, ipEmisor ->
                alRecibirPaquete(bytes, ipEmisor)
            }
            servidorSocket?.iniciar()
        }
    }

    fun enviarBytes(ipDestino: String, datos: ByteArray) {
        if (esNodoPuente) {
            ClienteSocketWifi().enviar(ipDestino, datos)
        }
    }

    fun detener() {
        handler.removeCallbacks(watchdogRunnable)
        try { if (receiver != null) contexto.unregisterReceiver(receiver) } catch (e: Exception) {}
        
        servidorSocket?.detener()
        servidorSocket = null
        manager?.removeGroup(canal, null)
    }
}
