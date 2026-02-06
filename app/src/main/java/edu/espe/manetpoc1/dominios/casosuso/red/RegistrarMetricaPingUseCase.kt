package edu.espe.manetpoc1.dominios.casosuso.red

import android.util.Log
import edu.espe.manetpoc1.dominios.contratos.RepositorioMetricas

/**
 * Caso de Uso: Intermediario para que el Motor de Paquetes registre
 * los datos de latencia en el CSV sin acoplarse directamente a la implementación.
 */
class RegistrarMetricaPingUseCase(
    private val repositorioMetricas: RepositorioMetricas
) {
    /**
     * Ejecuta el registro de una fila en el CSV de la tesis.
     */
    fun ejecutar(
        origen: String,
        destino: String,
        latenciaRuta: Long,
        latenciaDatos: Long
    ) {
        Log.d("UseCaseMetrics", "Guardando métrica: $origen -> $destino (${latenciaDatos}ms)")
        
        // En este POC simplificado, 'hops' no se está pasando desde el ACK,
        // así que asumimos un valor base o 0.
        repositorioMetricas.registrarPing(
            idDestino = destino, 
            latenciaRuta = latenciaRuta,
            latenciaDatos = latenciaDatos,
            hops = 0 
        )
    }
}
