package edu.espe.manetpoc1.modelos

/**
 * Representa una fila en la Tabla de Enrutamiento.
 * Dice: "Para enviar algo a [destinoIdCorto], dáselo a [nextHopId]".
 */
data class Ruta(
    val destinoIdCorto: String,       // CLAVE: ¿A quién quiero llegar? (Ej: 1X9Z)
    var nextHopId: String,            // VALOR: ¿A qué vecino se lo entrego? (Ej: 1A2B)
    var hops: Int,                    // MÉTRICA: Distancia en saltos (Para tu CSV y decisión AODV)
    var expiraMs: Long                // ESTADO: ¿Cuándo caduca esta ruta?
) {

    /**
     * Verifica si la ruta sigue viva.
     * Si devuelve false, el Dominio debe borrarla.
     */
    fun esValida(ahoraMs: Long): Boolean {
        return ahoraMs <= expiraMs
    }

    /**
     * Se llama cuando usamos la ruta o recibimos un "Hola" de nuevo.
     * Extiende su vida útil para no borrarla.
     */
    fun extenderVida(ahoraMs: Long, nuevoTiempoVidaMs: Long) {
        expiraMs = ahoraMs + nuevoTiempoVidaMs
    }

    /**
     * Si descubrimos un camino mejor (menos saltos) o más nuevo,
     * actualizamos la información de golpe.
     */
    fun actualizar(nuevoNextHop: String, nuevosHops: Int, ahoraMs: Long, vidaMs: Long) {
        this.nextHopId = nuevoNextHop
        this.hops = nuevosHops
        this.extenderVida(ahoraMs, vidaMs)
    }
}