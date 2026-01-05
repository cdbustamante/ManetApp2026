package edu.espe.manetapp1.datos

import android.content.Context
import android.net.wifi.p2p.WifiP2pManager
import android.util.Log
import edu.espe.manetapp1.dominio.GestorTopologia
import edu.espe.manetapp1.dominio.IRepositorioRed
import edu.espe.manetapp1.modelos.Constantes
import edu.espe.manetapp1.modelos.Nodo
import edu.espe.manetapp1.modelos.Paquete
import edu.espe.manetapp1.modelos.Ruta
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge

/**
 * IMPLEMENTACIÓN DEL REPOSITORIO
 * Ajustado para trabajar con el nuevo GestorBle Inteligente.
 */
class RepositorioRedImpl(
    private val context: Context
) : IRepositorioRed {

    // --- INSTANCIAS DE HARDWARE ---

    // 1. BLE (Red Local)
    val gestorBle = GestorBle(context)

    // 2. WiFi Direct (Backbone)
    private val wifiManager = context.getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager
    private val wifiChannel = wifiManager.initialize(context, context.mainLooper, null)
    val gestorWifi = GestorWifi(context, wifiManager, wifiChannel)

    // ----------------------------------------------------------------
    // 1. GESTIÓN DEL CICLO DE VIDA
    // ----------------------------------------------------------------

    override fun inicializar() {
        Log.i("RepositorioRed", "Inicializando servicios de red...")

        val miNodo = GestorTopologia.miNodo.value
        if (miNodo != null) {
            // CORRECCIÓN: El nuevo GestorBle se limpia solo al llamar a esto.
            // Ya no hace falta llamar a 'resetearEstado()' manualmente.
            gestorBle.iniciarAutonegociacion()

            // Iniciamos WiFi
            gestorWifi.buscarPuentes()
        } else {
            Log.e("RepositorioRed", "Error: No hay identidad en Topologia")
        }
    }

    override fun detener() {
        Log.i("RepositorioRed", "Deteniendo todos los servicios...")
        gestorBle.detenerTodo()
        gestorWifi.cerrarSockets()
    }

    // ----------------------------------------------------------------
    // 2. DESCUBRIMIENTO
    // ----------------------------------------------------------------

    override fun iniciarEscaneo() {
        // CORRECCIÓN:
        // 'resetearEstado' ya no existe públicamente.
        // Llamar a 'iniciarAutonegociacion' reinicia todo el proceso (limpieza + escaneo).
        gestorBle.iniciarAutonegociacion()
    }

    override fun detenerEscaneo() {
        // CORRECCIÓN:
        // 'detenerEscaneo' es privado en GestorBle para proteger la lógica.
        // Si la UI pide detener, detenemos todo el servicio BLE por seguridad.
        gestorBle.detenerTodo()
    }

    override fun obtenerVecinos(): Flow<List<Nodo>> {
        // La UI observa directamente a GestorTopologia.
        return emptyFlow()
    }

    // ----------------------------------------------------------------
    // 3. TRANSPORTE
    // ----------------------------------------------------------------

    override suspend fun enviarPaquete(paquete: Paquete, ruta: Ruta) {
        val bytes = ConversorPaquete.paqueteABytes(paquete)
        if (bytes.isEmpty()) return

        if (ruta.tipoTecnologia == Constantes.TEC_BLE) {
            // ENVÍO LOCAL (BLE)
            // Asegúrate que ruta.idSiguienteSalto tenga la MAC del destino
            gestorBle.enviarDatos(bytes, ruta.idSiguienteSalto)

        } else if (ruta.tipoTecnologia == Constantes.TEC_WIFI) {
            // ENVÍO BACKBONE (WiFi)
            gestorWifi.enviarDatos(bytes)
        }
    }

    override fun obtenerPaquetesEntrantes(): Flow<Paquete> {
        // Escuchamos BLE y WiFi simultáneamente
        return merge(gestorBle.flujoDatos, gestorWifi.flujoDatos)
            .mapNotNull { bytes ->
                ConversorPaquete.bytesAPaquete(bytes)
            }
    }
}