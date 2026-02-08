package edu.espe.manetpoc1.datos.utilitarios

import android.content.Context
import android.os.BatteryManager
import android.content.Context.BATTERY_SERVICE

/**
 * Clase encargada de obtener el nivel de energía del dispositivo.
 * Desacoplada para ser llamada desde el Repositorio o el Dominio.
 */
class GestorBateria(private val contexto: Context) {

    /**
     * Devuelve la carga de batería actual en microamperios-hora (µAh).
     * Proporciona una granularidad mucho mayor que el porcentaje simple para análisis de tesis.
     */
    fun obtenerNivel(): Int {
        val servicioBateria = contexto.getSystemService(BATTERY_SERVICE) as BatteryManager
        // BATTERY_PROPERTY_CHARGE_COUNTER: Carga restante en microamperios-hora (µAh).
        return servicioBateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
    }
}