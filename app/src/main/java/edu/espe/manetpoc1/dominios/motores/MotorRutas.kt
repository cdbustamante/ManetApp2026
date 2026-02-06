package edu.espe.manetpoc1.dominios.motores

import android.util.Log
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
            // Refresco de ruta por uso
            ruta.extenderVida(ahora, TIEMPO_VIDA_RUTA_MS)
            // Log.v("MotorRutas", "Ruta encontrada y refrescada hacia $destinoIdCorto via ${ruta.nextHopId}")
            ruta
        } else {
            if (ruta != null) Log.w("MotorRutas", "Ruta hacia $destinoIdCorto existe pero EXPIRÓ.")
            null
        }
    }

    /**
     * Agrega o actualiza una ruta (Lógica AODV).
     */
    fun actualizarRuta(nuevaRuta: Ruta) {
        val rutaExistente = tablaRutas[nuevaRuta.destinoIdCorto]
        val ahora = System.currentTimeMillis()

        if (rutaExistente == null || !rutaExistente.esValida(ahora) || nuevaRuta.hops < rutaExistente.hops) {
            nuevaRuta.extenderVida(ahora, TIEMPO_VIDA_RUTA_MS)
            tablaRutas[nuevaRuta.destinoIdCorto] = nuevaRuta
            Log.i("MotorRutas", "[TABLA RUTAS] Nueva/Actualizada: Dest=${nuevaRuta.destinoIdCorto} NextHop=${nuevaRuta.nextHopId} Hops=${nuevaRuta.hops}")
        }
    }

    private fun iniciarCicloLimpieza() {
        scope.launch {
            while (isActive) {
                delay(CICLO_LIMPIEZA_MS)
                val ahora = System.currentTimeMillis()
                
                tablaRutas.entries.removeIf { entry -> 
                    val expirada = !entry.value.esValida(ahora)
                    if (expirada) {
                        Log.i("MotorRutas", "[TABLA RUTAS] Eliminando ruta expirada hacia ${entry.key}")
                    }
                    expirada
                }
            }
        }
    }

    fun limpiarTodo() {
        tablaRutas.clear()
        Log.d("MotorRutas", "Tabla de rutas vaciada.")
    }
}
