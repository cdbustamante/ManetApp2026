package edu.espe.manetapp1.datos

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pDevice
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.WifiP2pManager.PeerListListener
import android.util.Log
import edu.espe.manetapp1.dominio.GestorTopologia
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

/**
 * GESTOR WIFI DIRECT (Hardware Backbone)
 * Maneja la conexión de larga distancia entre Clusters (Inter-Cluster).
 * VERSION FINAL: Sincronizada con GestorTopologia (reportarEstadoWifi).
 */
@SuppressLint("MissingPermission")
class GestorWifi(
    private val context: Context,
    private val manager: WifiP2pManager,
    private val channel: WifiP2pManager.Channel
) {

    // Canal para pasar los datos recibidos al Repositorio
    private val _flujoDatos = MutableSharedFlow<ByteArray>()
    val flujoDatos = _flujoDatos.asSharedFlow()

    // Control de Sockets (Transporte TCP)
    private var serverSocket: ServerSocket? = null
    private var socketCliente: Socket? = null
    private var outputStream: OutputStream? = null

    // Estado interno
    private var estoyConectado = false
    private val PUERTO = 8888

    // ----------------------------------------------------------------
    // 1. DESCUBRIMIENTO Y SELECCIÓN INTELIGENTE
    // ----------------------------------------------------------------

    fun buscarPuentes() {
        // Limpiamos grupos anteriores para evitar errores de estado
        manager.removeGroup(channel, null)

        manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Log.d("GestorWifi", "Busqueda de puentes WiFi iniciada")
            }
            override fun onFailure(reason: Int) {
                Log.e("GestorWifi", "Fallo al iniciar busqueda P2P: $reason")
            }
        })
    }

    /**
     * LÓGICA DE SELECCIÓN DE PUENTES
     * Se ejecuta cuando Android encuentra dispositivos cercanos.
     */
    val peerListListener = PeerListListener { peerList ->
        // Si ya soy un Puente activo, no busco más conexiones para mantener estabilidad
        if (estoyConectado) return@PeerListListener

        val listaTotal = peerList.deviceList
        if (listaTotal.isEmpty()) return@PeerListListener

        // FILTRO: Solo dispositivos AVAILABLE (Estado 3)
        val candidatosLibres = listaTotal.filter {
            it.status == WifiP2pDevice.AVAILABLE
        }

        if (candidatosLibres.isNotEmpty()) {
            // Selección aleatoria para distribuir carga entre clusters
            val elegido = candidatosLibres.random()

            Log.i("GestorWifi", "Candidato puente seleccionado: ${elegido.deviceName}")
            conectarAPuente(elegido)
        }
    }

    private fun conectarAPuente(device: WifiP2pDevice) {
        val config = WifiP2pConfig()
        config.deviceAddress = device.deviceAddress
        config.groupOwnerIntent = 0

        manager.connect(channel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {
                Log.d("GestorWifi", "Negociando conexion con ${device.deviceName}")
            }
            override fun onFailure(reason: Int) {
                Log.e("GestorWifi", "Fallo en negociacion: $reason")
            }
        })
    }

    // ----------------------------------------------------------------
    // 2. GESTIÓN DE SOCKETS (Cuando ya hay conexión física)
    // ----------------------------------------------------------------

    /**
     * Callback llamado desde MainActivity (BroadcastReceiver) cuando cambia el estado WiFi.
     */
    fun onConnectionInfoAvailable(info: WifiP2pInfo) {
        if (info.groupFormed) {
            estoyConectado = true
            Log.i("GestorWifi", "Enlace fisico establecido. Soy Owner: ${info.isGroupOwner}")

            // --- CORRECCIÓN CRÍTICA AQUÍ ---
            // Usamos reportarEstadoWifi (la función nueva) en lugar de evaluarRol
            GestorTopologia.reportarEstadoWifi(conectado = true)
            // -------------------------------

            if (info.isGroupOwner) {
                // Soy el Servidor (Escucho)
                iniciarServerSocket()
            } else {
                // Soy el Cliente (Conecto)
                val host = info.groupOwnerAddress.hostAddress
                if (host != null) iniciarClienteSocket(host)
            }
        }
    }

    // --- ROL SERVIDOR (Group Owner) ---
    private fun iniciarServerSocket() {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                serverSocket = ServerSocket(PUERTO)
                Log.d("GestorWifi", "ServerSocket abierto. Esperando cliente...")

                // Bloqueante hasta que el otro lado se conecte
                val client = serverSocket?.accept()
                socketCliente = client

                Log.i("GestorWifi", "Socket conectado exitosamente")
                manejarTransmision(client?.getInputStream())

            } catch (e: Exception) {
                Log.e("GestorWifi", "Error critico en ServerSocket: ${e.message}")
                cerrarSockets()
            }
        }
    }

    // --- ROL CLIENTE (Peer) ---
    private fun iniciarClienteSocket(host: String) {
        CoroutineScope(Dispatchers.IO).launch {
            var intentos = 0
            var conectado = false

            // Reintentos simples
            while (!conectado && intentos < 5) {
                try {
                    val socket = Socket()
                    socket.bind(null)
                    socket.connect(InetSocketAddress(host, PUERTO), 2000)

                    socketCliente = socket
                    outputStream = socket.getOutputStream()
                    conectado = true
                    Log.i("GestorWifi", "Conectado al Socket del Group Owner")

                    manejarTransmision(socket.getInputStream())

                } catch (e: Exception) {
                    intentos++
                    delay(1000)
                }
            }

            if (!conectado) {
                Log.e("GestorWifi", "No se pudo conectar al Socket tras intentos")
                cerrarSockets()
            }
        }
    }

    // ----------------------------------------------------------------
    // 3. TRANSFERENCIA DE DATOS (Full Duplex)
    // ----------------------------------------------------------------

    private fun manejarTransmision(inputStream: InputStream?) {
        inputStream ?: return
        val buffer = ByteArray(1024)
        var bytesLeidos: Int

        try {
            while (inputStream.read(buffer).also { bytesLeidos = it } != -1) {
                val datosReales = buffer.copyOfRange(0, bytesLeidos)

                CoroutineScope(Dispatchers.Default).launch {
                    _flujoDatos.emit(datosReales)
                }
            }
        } catch (e: Exception) {
            Log.e("GestorWifi", "Conexion interrumpida: ${e.message}")
        } finally {
            cerrarSockets()
        }
    }

    fun enviarDatos(bytes: ByteArray) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (outputStream != null) {
                    outputStream?.write(bytes)
                    outputStream?.flush()
                }
                else if (socketCliente != null) {
                    socketCliente?.getOutputStream()?.let {
                        it.write(bytes)
                        it.flush()
                    }
                }
            } catch (e: Exception) {
                Log.e("GestorWifi", "Error enviando datos: ${e.message}")
            }
        }
    }

    fun cerrarSockets() {
        estoyConectado = false

        // --- CORRECCIÓN CRÍTICA AQUÍ ---
        // Reportamos desconexión al Dominio
        GestorTopologia.reportarEstadoWifi(conectado = false)
        // -------------------------------

        try {
            serverSocket?.close()
            socketCliente?.close()
            outputStream = null
        } catch (e: Exception) {
            Log.e("GestorWifi", "Error cerrando recursos")
        }

        // Reiniciamos búsqueda
        buscarPuentes()
    }
}