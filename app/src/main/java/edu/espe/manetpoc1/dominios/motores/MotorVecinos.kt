package edu.espe.manetpoc1.dominios.motores

import edu.espe.manetpoc1.modelos.Vecino
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Gestiona los vecinos detectados físicamente por los sensores (BLE/WiFi).
 * Es fundamental para el enrutamiento de "Siguiente Salto" (Next Hop).
 */
class MotorVecinos {

    // Mapa para búsqueda rápida: Clave = ID Corto del vecino
    private val mapaVecinos = ConcurrentHashMap<String, Vecino>()

    // Estado observable para la UI o para monitoreo de la red física
    private val _vecinos = MutableStateFlow<List<Vecino>>(emptyList())
    val vecinos: StateFlow<List<Vecino>> = _vecinos.asStateFlow()

    /**
     * Registra un vecino detectado por los sensores.
     * Si el vecino ya existe, actualiza su timestamp y dirección física.
     */
    fun registrarOActualizarVecino(vecino: Vecino) {
        mapaVecinos[vecino.idCorto] = vecino
        notificarCambios()
    }

    /**
     * Función CRÍTICA para MotorPaquetes:
     * Traduce un ID Corto de AODV a una dirección de Hardware (MAC o IP).
     */
    fun obtenerDireccionHardware(idCorto: String): String? {
        return mapaVecinos[idCorto]?.direccionHardware
    }

    /**
     * Limpia vecinos que ya no están en el rango de los sensores.
     * Se puede llamar desde un ciclo similar al de MotorRutas.
     */
    fun limpiarVecinosPerdidos(ventanaMs: Long) {
        val ahora = System.currentTimeMillis()
        val inicial = mapaVecinos.size

        mapaVecinos.entries.removeIf { (_, vecino) ->
            (ahora - vecino.ultimoVistoMs) > ventanaMs
        }

        if (mapaVecinos.size != inicial) {
            notificarCambios()
        }
    }

    fun limpiarTodo() {
        mapaVecinos.clear()
        notificarCambios()
    }

    private fun notificarCambios() {
        _vecinos.value = mapaVecinos.values.toList()
    }
}