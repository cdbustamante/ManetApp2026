package edu.espe.manetpoc1.datos

import android.content.Context
import android.util.Log
import edu.espe.manetpoc1.ManetService
import edu.espe.manetpoc1.datos.ble.BleJefeAdvertiser
import edu.espe.manetpoc1.datos.ble.BleMiembroScanner
import edu.espe.manetpoc1.datos.wifi.SensorWifi
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.modelos.TipoEnlace
import edu.espe.manetpoc1.modelos.Vecino
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Fachada de Hardware: Orquesta los sensores físicos (BLE, WiFi).
 * AHORA CON ARRANQUE ESCALONADO PARA MEJORAR COEXISTENCIA EN CHIPS COMPARTIDOS.
 */
class RepositorioManetImpl(
    private val context: Context,
    private val esJefe: Boolean,
    private val esPuente: Boolean,
    private val idCluster: Int,
    private val procesarPaqueteEntrante: (ByteArray, String) -> Unit
) : RepositorioManet {

    private var jefeAdvertiser: BleJefeAdvertiser? = null
    private var miembroScanner: BleMiembroScanner? = null
    private var sensorWifi: SensorWifi? = null
    
    private val hardwareScope = CoroutineScope(Dispatchers.Default)
    private val colaEnviosBle = ConcurrentLinkedQueue<Pair<String, ByteArray>>()
    private var bleListo = false

    override fun iniciarServicios() {
        Log.i("RepoManet", "[Fase 1] Iniciando Sensores Físicos...")

        hardwareScope.launch {
            // 1. INICIAR BLE PRIMERO
            try {
                if (esJefe) {
                    jefeAdvertiser = BleJefeAdvertiser(
                        context = context,
                        alRecibirDatos = { bytes, mac -> procesarEntradaFisica(bytes, mac) },
                        alDetectarNuevoMiembro = { mac ->
                            Log.i("RepoManet", "Físico: Cliente conectado ($mac). Iniciando Handshake...")
                            bleListo = true
                            procesarColaPendiente()
                            iniciarHandshakeConReintento(mac, TipoEnlace.BLE)
                        }
                    ).apply { iniciarAnuncio() }
                    bleListo = true 
                } else {
                    miembroScanner = BleMiembroScanner(
                        context = context,
                        alRecibirDatos = { bytes, mac -> procesarEntradaFisica(bytes, mac) },
                        alConectarConJefe = { mac ->
                            Log.i("RepoManet", "Físico: Conectado a Jefe ($mac). Iniciando Handshake...")
                            bleListo = true
                            procesarColaPendiente()
                            iniciarHandshakeConReintento(mac, TipoEnlace.BLE)
                        }
                    ).apply { iniciarEscaneo() }
                }
            } catch (e: Exception) {
                Log.e("RepoManet", "Error BLE", e)
            }

            // 2. PEQUEÑA PAUSA PARA ESTABILIZAR RADIO
            if (esPuente) {
                Log.d("RepoManet", "Esperando estabilización de radio antes de iniciar WiFi...")
                delay(3000) 

                // 3. INICIAR WIFI DIRECT
                try {
                    sensorWifi = SensorWifi(context, esPuente, idCluster, 
                        alRecibirPaquete = { bytes, ip -> procesarEntradaFisica(bytes, ip) }
                    )
                    sensorWifi?.iniciar()
                } catch (e: Exception) {
                    Log.e("RepoManet", "FATAL: Error iniciando WiFi", e)
                }
            }
        }
    }

    private fun iniciarHandshakeConReintento(direccion: String, tipo: TipoEnlace) {
        hardwareScope.launch {
            val miIdLargo = ManejadorEstado.nodoLocal?.idNodo ?: "UNKNOWN"
            val payloadHandshake = "HANDSHAKE|$miIdLargo"
            
            for (i in 1..3) {
                Log.d("RepoManet", "Intento $i: Enviando Handshake a $direccion")
                enviarPaquete(direccion, payloadHandshake.toByteArray())
                delay(2000) 
            }
        }
    }

    private fun procesarEntradaFisica(bytes: ByteArray, direccion: String) {
        val texto = String(bytes)
        
        if (texto.startsWith("HANDSHAKE|")) {
            val idVecino = texto.substringAfter("|")
            Log.i("RepoManet", "Handshake recibido de $idVecino ($direccion). Registrando Vecino.")
            
            val nuevoVecino = Vecino.crear(
                idNodo = idVecino,
                direccionHardware = direccion,
                tipo = if (direccion.contains(":")) TipoEnlace.BLE else TipoEnlace.WIFI,
                ahoraMs = System.currentTimeMillis()
            )
            
            ManetService.motorVecinosInstancia?.registrarOActualizarVecino(nuevoVecino)
            ManetService.motorPaquetesInstancia?.saludarNuevoVecino(direccion)
            
        } else {
            procesarPaqueteEntrante(bytes, direccion)
        }
    }

    override fun enviarPaquete(direccion: String, datos: ByteArray) {
        if (direccion.contains(":") && !direccion.contains(".")) { 
            if (bleListo) enviarBleDirecto(direccion, datos)
            else colaEnviosBle.add(Pair(direccion, datos))
        } else if (direccion.contains(".") || !direccion.contains(":")) { 
            sensorWifi?.enviarBytes(direccion, datos)
        }
    }

    private fun enviarBleDirecto(direccion: String, datos: ByteArray) {
        if (esJefe) jefeAdvertiser?.enviarRespuesta(direccion, datos)
        else miembroScanner?.escribirDatos(datos)
    }

    private fun procesarColaPendiente() {
        while (!colaEnviosBle.isEmpty()) {
            val (dir, data) = colaEnviosBle.poll() ?: break
            enviarBleDirecto(dir, data)
            Thread.sleep(50)
        }
    }

    override fun detenerServicios() {
        jefeAdvertiser?.detener()
        miembroScanner?.detener()
        sensorWifi?.detener()
    }
}
