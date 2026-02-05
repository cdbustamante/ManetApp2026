package edu.espe.manetpoc1.dominios.contratos

/**
 * Define cómo se guardan y exportan los datos experimentales de la red.
 */
interface RepositorioMetricas {

    /**
     * Registra los datos iniciales cuando el nodo se une a la red.
     */
    fun registrarInicioSesion(nombre: String, idCorto: String, bateriaInicial: Int)

    /**
     * Guarda el resultado de un Ping exitoso en el log temporal.
     * @param idDestino Nodo que respondió.
     * @param latenciaRuta Tiempo RREQ-RREP.
     * @param latenciaDatos Tiempo DT-ACK.
     * @param hops Cantidad de saltos que dio el paquete.
     */
    fun registrarPing(
        idDestino: String,
        latenciaRuta: Long,
        latenciaDatos: Long,
        hops: Int
    )

    /**
     * Captura los datos finales y vuelca todo el contenido al archivo CSV real
     * en el almacenamiento del teléfono.
     */
    fun guardarYExportar(bateriaFinal: Int, onResultado: (Boolean) -> Unit)
}