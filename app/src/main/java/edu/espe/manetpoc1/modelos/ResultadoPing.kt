package edu.espe.manetpoc1.modelos

data class ResultadoPing(
    val exito: Boolean,
    val mensajeError: String? = null,
    val latenciaRuta: Long = 0,    // Tiempo en descubrir el camino
    val latenciaDatos: Long = 0    // Tiempo del Ping (ida y vuelta)
)
