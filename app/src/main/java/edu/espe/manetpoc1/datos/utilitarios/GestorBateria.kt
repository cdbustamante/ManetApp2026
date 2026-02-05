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
     * Devuelve el porcentaje de batería actual (0 a 100).
     */
    fun obtenerNivelBateria(): Int {
        val servicioBateria = contexto.getSystemService(BATTERY_SERVICE) as BatteryManager
        // Retorna el valor de la propiedad de capacidad de batería
        return servicioBateria.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    }
}