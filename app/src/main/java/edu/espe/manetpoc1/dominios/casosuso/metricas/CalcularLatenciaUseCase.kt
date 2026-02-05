package edu.espe.manetpoc1.dominios.casosuso.metricas

/**
 * Caso de Uso: Calcula el tiempo transcurrido entre la creación de una solicitud
 * y la llegada de su respuesta.
 */
class CalcularLatenciaUseCase {

    /**
     * Calcula la latencia simple en milisegundos.
     * @param t0 Timestamp de origen (extraído del paquete)
     * @param tFinal Timestamp de llegada (System.currentTimeMillis())
     * @return Diferencia en ms. Si el tiempo es inconsistente, retorna 0.
     */
    fun ejecutar(t0: Long, tFinal: Long): Long {
        if (t0 <= 0 || tFinal < t0) return 0L
        return tFinal - t0
    }

    /**
     * Calcula la Latencia Total de la operación según tu flujo de tesis:
     * Latencia Total = Latencia de Ruta (RREQ-RREP) + Latencia de Datos (DT-ACK)
     */
    fun calcularTotal(latenciaRuta: Long, latenciaDatos: Long): Long {
        return latenciaRuta + latenciaDatos
    }
}