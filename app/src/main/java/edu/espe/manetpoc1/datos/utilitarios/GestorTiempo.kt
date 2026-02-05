package edu.espe.manetpoc1.datos.utilitarios

/**
 * Provee la estampa de tiempo oficial para la aplicación.
 * Centralizar esto permite, en el futuro, cambiar la fuente de tiempo
 * (ej. un servidor NTP) sin tocar el resto del código.
 */
object GestorTiempo {

    /**
     * Devuelve el tiempo actual en milisegundos (Formato Long).
     * Es el "ahora" que usaremos en T0, expiración de rutas y CSV.
     */
    fun obtenerTiempoActualMs(): Long {
        return System.currentTimeMillis()
    }

    /**
     * Calcula la diferencia entre un tiempo pasado y el actual.
     * Útil para medir latencias de ida y vuelta (RTT).
     */
    fun calcularDiferencia(tiempoPasadoMs: Long): Long {
        val ahora = obtenerTiempoActualMs()
        return if (ahora > tiempoPasadoMs) ahora - tiempoPasadoMs else 0L
    }
}