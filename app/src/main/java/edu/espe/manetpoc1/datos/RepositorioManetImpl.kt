package edu.espe.manetpoc1.datos

import android.content.Context
import android.util.Log
import edu.espe.manetpoc1.ManetService
import edu.espe.manetpoc1.datos.ble.BleJefeAdvertiser
import edu.espe.manetpoc1.datos.ble.BleMiembroScanner
import edu.espe.manetpoc1.datos.csv.GestorCsv
import edu.espe.manetpoc1.datos.wifi.SensorWifi
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.modelos.Paquete
import edu.espe.manetpoc1.modelos.TipoEnlace
import edu.espe.manetpoc1.modelos.Vecino
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Fachada de Hardware: Orquesta los sensores físicos (BLE, WiFi).
 */
class RepositorioManetImpl(
    private val context: Context,
    private val esJefe: Boolean,
    private val esPuente: Boolean,
    private val idCluster: Int,
    private val gestorCsv: GestorCsv,
    private val procesarPaqueteEntrante: (ByteArray, String) -> Unit
) : RepositorioManet {

    private var jefeAdvertiser: BleJefeAdvertiser? = null
    private var miembroScanner: BleMiembroScanner? = null
    private var sensorWifi: SensorWifi? = null

    private val hardwareScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val colaEnviosBle = ConcurrentLinkedQueue<Pair<String, ByteArray>>()

    @Volatile
    private var bleConectado = false

    override fun iniciarServicios() {
        Log.i("RepoManet", "[Fase 1] Iniciando Sensores Físicos (Cluster $idCluster)...")

        hardwareScope.launch {
            if (esJefe) {
                jefeAdvertiser = BleJefeAdvertiser(
                    context = context,
                    idCluster = idCluster, // PASAMOS EL CLUSTER PARA GENERAR EL UUID CORRECTO
                    alRecibirDatos = { bytes, mac -> procesarEntradaFisica(bytes, mac) },
                    alDetectarNuevoMiembro = { mac ->
                        Log.i("RepoManet", "Físico: Cliente conectado ($mac)")
                        bleConectado = true
                        procesarColaPendiente()
                        iniciarHandshakeConReintento(mac, TipoEnlace.BLE)
                    }
                ).apply { iniciarAnuncio() }
            } else {
                miembroScanner = BleMiembroScanner(
                    context = context,
                    idCluster = idCluster, // PASAMOS EL CLUSTER PARA ESCANEAR SOLO EL UUID CORRECTO
                    alRecibirDatos = { bytes, mac -> procesarEntradaFisica(bytes, mac) },
                    alConectarConJefe = { mac ->
                        Log.i("RepoManet", "Físico: Conectado a Jefe ($mac)")
                        bleConectado = true
                        procesarColaPendiente()
                        iniciarHandshakeConReintento(mac, TipoEnlace.BLE)
                    }
                ).apply { iniciarEscaneo() }
            }

            if (esPuente) {
                delay(3000)
                sensorWifi = SensorWifi(context, esPuente, idCluster, 
                    alRecibirPaquete = { bytes, ip -> procesarEntradaFisica(bytes, ip) }
                )
                sensorWifi?.iniciar()
            }
        }
    }

    private fun iniciarHandshakeConReintento(direccion: String, tipo: TipoEnlace) {
        hardwareScope.launch {
            val miIdLargo = ManejadorEstado.nodoLocal?.idNodo ?: "UNKNOWN"
            val payload = "HANDSHAKE|$miIdLargo".toByteArray()
            for (i in 1..3) {
                Log.d("RepoManet", "Intento $i: Enviando Handshake a $direccion")
                enviarPaquete(direccion, payload)
                delay(2000)
            }
        }
    }

    private fun procesarEntradaFisica(bytes: ByteArray, direccion: String) {
        val texto = String(bytes)
        if (texto.startsWith("HANDSHAKE|")) {
            val idVecino = texto.substringAfter("|")
            val miClusterPrefix = "C${ManejadorEstado.nodoLocal?.clusterId ?: 1}_"

            // FILTRO DE CLUSTER (SEGURIDAD LÓGICA REDUNDANTE PERO NECESARIA PARA WIFI)
            if (idVecino.startsWith(miClusterPrefix) || esPuente) {
                Log.i("RepoManet", "Handshake aceptado de $idVecino (esPuente: $esPuente)")
                val nuevoVecino = Vecino.crear(
                    idVecino, 
                    direccion, 
                    if (direccion.contains(":")) TipoEnlace.BLE else TipoEnlace.WIFI, 
                    System.currentTimeMillis()
                )
                ManetService.motorVecinosInstancia?.registrarOActualizarVecino(nuevoVecino)
                ManetService.motorPaquetesInstancia?.saludarNuevoVecino(direccion)
            } else {
                Log.w("RepoManet", "Handshake RECHAZADO: $idVecino no pertenece al cluster $miClusterPrefix")
            }
        } else {
            procesarPaqueteEntrante(bytes, direccion)
        }
    }

    override fun enviarPaquete(direccion: String, datos: ByteArray) {
        // REGISTRO DE PAQUETE EN CSV
        try {
            val paquete = Paquete.desdeBytes(datos)
            if (paquete != null) {
                gestorCsv.registrarPaqueteEnviado(paquete)
            }
        } catch (e: Exception) {
            Log.v("RepoManet", "Paquete no serializado (posible Handshake)")
        }

        if (direccion.contains(":") && !direccion.contains(".")) { 
            if (bleConectado) {
                if (esJefe) jefeAdvertiser?.enviarRespuesta(direccion, datos)
                else miembroScanner?.escribirDatos(datos)
            } else {
                colaEnviosBle.add(direccion to datos)
            }
        } else { 
            sensorWifi?.enviarBytes(direccion, datos)
        }
    }

    private fun procesarColaPendiente() {
        hardwareScope.launch {
            while (colaEnviosBle.isNotEmpty()) {
                val (dir, data) = colaEnviosBle.poll() ?: continue
                enviarPaquete(dir, data)
                delay(50)
            }
        }
    }

    override fun detenerServicios() {
        jefeAdvertiser?.detener()
        miembroScanner?.detener()
        sensorWifi?.detener()
        hardwareScope.cancel()
    }
}
