package edu.espe.manetpoc1.datos

import android.content.Context
import android.util.Log
import edu.espe.manetpoc1.datos.ble.BleJefeAdvertiser
import edu.espe.manetpoc1.datos.ble.BleMiembroScanner
import edu.espe.manetpoc1.datos.wifi.SensorWifi
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet

/**
 * Fachada de Hardware: Orquesta los sensores físicos (BLE, WiFi).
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

    override fun iniciarServicios() {
        if (esJefe) {
            jefeAdvertiser = BleJefeAdvertiser(
                context = context,
                alRecibirDatos = procesarPaqueteEntrante,
                alDetectarNuevoMiembro = { mac ->
                    Log.d("RepoManet", "Miembro conectado: $mac. Será registrado por el Motor de Paquetes.")
                }
            ).apply { iniciarAnuncio() }
        } else {
            miembroScanner = BleMiembroScanner(
                context = context,
                alRecibirDatos = procesarPaqueteEntrante,
                alConectarConJefe = { mac ->
                    Log.d("RepoManet", "Conectado a Jefe: $mac. Será registrado por el Motor de Paquetes.")
                }
            ).apply { iniciarEscaneo() }
        }

        sensorWifi = SensorWifi(context, esPuente, idCluster, procesarPaqueteEntrante)
        sensorWifi?.iniciar()
    }

    override fun enviarPaquete(direccion: String, datos: ByteArray) {
        if (direccion.contains(":")) { // Es una MAC de BLE
            if (esJefe) {
                jefeAdvertiser?.enviarRespuesta(direccion, datos)
            } else {
                miembroScanner?.escribirDatos(datos)
            }
        } else { // Es una IP de WiFi
            sensorWifi?.enviarBytes(direccion, datos)
        }
    }

    override fun detenerServicios() {
        jefeAdvertiser?.detener()
        miembroScanner?.detener()
        sensorWifi?.detener()
    }
}
