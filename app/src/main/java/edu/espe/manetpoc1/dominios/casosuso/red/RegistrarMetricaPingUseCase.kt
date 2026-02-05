package edu.espe.manetpoc1.dominios.casosuso.red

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
        // En este POC simplificado, 'hops' no se está pasando desde el ACK,
        // así que asumimos un valor base o 0. Para la tesis final se debería
        // incluir el campo 'hops' en el paquete ACK.
        repositorioMetricas.registrarPing(
            idDestino = destino, // En el ACK, el destino es quien respondió (el 'src' del paquete original)
            latenciaRuta = latenciaRuta,
            latenciaDatos = latenciaDatos,
            hops = 0 
        )
    }
}
