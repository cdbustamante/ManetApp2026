package edu.espe.manetapp1.modelos

/**
 * Modelo único para cualquier fila de log (Batería, Tráfico o Usuarios).
 * Se convierte en una línea de texto CSV al momento de guardar.
 */
data class RegistroMetrica(
    val timestamp: Long,       // Hora exacta del evento
    val categoria: String,     // "BATERIA", "USUARIOS", "TRAFICO"

    // Datos flexibles (pueden ser nulos si no aplican a la categoría)
    val valorNumerico: Double? = null, // Ej: 98% bateria, 5 usuarios, 150ms latencia
    val origen: String? = null,        // Ej: "C1_Juan"
    val destino: String? = null,       // Ej: "C2_Pepe"
    val tipoPaquete: String? = null,   // Ej: "RREQ", "CHAT"
    val estado: String? = null         // Ej: "ENVIADO", "ENTREGADO", "FALLIDO"
) {
    /**
     * Convierte el objeto a formato CSV según la categoría.
     * Esto facilita tener formatos distintos para archivos distintos.
     */
    fun aLineaCsv(): String {
        return when (categoria) {
            "BATERIA" -> "$timestamp,${valorNumerico?.toInt() ?: 0}\n"
            "USUARIOS" -> "$timestamp,${valorNumerico?.toInt() ?: 0}\n"
            "TRAFICO" -> "$timestamp,$tipoPaquete,$origen,$destino,${valorNumerico?.toLong() ?: 0},$estado\n"
            else -> "$timestamp,UNKNOWN\n"
        }
    }
}