package edu.espe.manetpoc1.dominios.motores

import edu.espe.manetpoc1.modelos.Ruta
import kotlinx.coroutines.*
import java.util.concurrent.ConcurrentHashMap

/**
 * Gestiona la tabla de rutas AODV en memoria.
 * Incluye un ciclo de limpieza automático para rutas expiradas.
 */
class MotorRutas(private val scope: CoroutineScope) {

    // Tabla de rutas: Clave = idCorto Destino
    private val tablaRutas = ConcurrentHashMap<String, Ruta>()

    // Configuración de tiempos (como definimos en el flujo)
    private val CICLO_LIMPIEZA_MS = 5000L      // 5 segundos
    private val TIEMPO_VIDA_RUTA_MS = 30000L   // 30 segundos inicial/refresco

    init {
        iniciarCicloLimpieza()
    }

    /**
     * Busca una ruta hacia un destino.
     * Si existe y es válida, refresca su tiempo de vida (30s).
     */
    fun buscarRuta(destinoIdCorto: String): Ruta? {
        val ruta = tablaRutas[destinoIdCorto]
        val ahora = System.currentTimeMillis()

        return if (ruta != null && ruta.esValida(ahora)) {
            // Refresco de ruta por uso (Data passing through)
            ruta.extenderVida(ahora, TIEMPO_VIDA_RUTA_MS)
            ruta
        } else {
            null
        }
    }

    /**
     * Agrega o actualiza una ruta (Lógica AODV).
     * Solo actualiza si es una ruta más corta (menos hops) o es más nueva.
     */
    fun actualizarRuta(nuevaRuta: Ruta) {
        val rutaExistente = tablaRutas[nuevaRuta.destinoIdCorto]
        val ahora = System.currentTimeMillis()

        if (rutaExistente == null || !rutaExistente.esValida(ahora) || nuevaRuta.hops < rutaExistente.hops) {
            nuevaRuta.extenderVida(ahora, TIEMPO_VIDA_RUTA_MS)
            tablaRutas[nuevaRuta.destinoIdCorto] = nuevaRuta
        }
    }

    /**
     * Hilo de fondo que limpia la tabla cada 5 segundos.
     */
    private fun iniciarCicloLimpieza() {
        scope.launch {
            while (isActive) {
                delay(CICLO_LIMPIEZA_MS)
                val ahora = System.currentTimeMillis()
                val antes = tablaRutas.size

                tablaRutas.entries.removeIf { !it.value.esValida(ahora) }

                // Log opcional para debug en Tesis
                // if (antes != tablaRutas.size) println("Rutas limpiadas. Quedan: ${tablaRutas.size}")
            }
        }
    }

    fun limpiarTodo() {
        tablaRutas.clear()
    }
}