package edu.espe.manetpoc1.modelos

/**
 * PAQUETE DE RED DEFINITIVO (AODV-LITE)
 *
 * Formato Serializado (String separado por pipes):
 * TIPO|SRC|DST|ID|TTL|HOPS|T0|REFID|PAYLOAD
 * Ejemplo: D|1X9Z|2A3B|F1A2|5|1|L9X1|A1B2|PING
 */
data class Paquete(
    val tipo: TipoPaquete,
    val src: String,        // Origen (ID Corto)
    val dst: String,        // Destino (ID Corto)
    val id: String,         // ID único del mensaje
    var ttl: Int,           // Time To Live
    var hops: Int = 0,      // Contador de saltos (Métrica)
    val t0: Long = 0L,      // Timestamp creación (Métrica Latencia)
    val refId: String? = null, // ID del paquete al que se responde (Vital para PING/ACK)
    val payload: String = ""   // Contenido
) {

    // Serializa a bytes para enviar por Bluetooth/WiFi
    fun aBytes(): ByteArray = serializar().toByteArray(Charsets.UTF_8)

    // Convierte el objeto a String comprimido
    fun serializar(): String {
        // Validaciones básicas antes de enviar
        if (src.isBlank()) throw IllegalArgumentException("SRC vacío")
        if (dst.isBlank()) throw IllegalArgumentException("DST vacío")

        val ttl36 = Utils.aBase36(ttl.toLong())
        val hops36 = Utils.aBase36(hops.toLong())
        val t0Base36 = Utils.aBase36(t0)
        val rId = refId ?: "-" // Si es null, ponemos un guion

        return "${tipo.codigo}|$src|$dst|$id|$ttl36|$hops36|$t0Base36|$rId|$payload"
    }

    // Crea copia para reenviar (baja TTL, sube Hops)
    fun reenviado(): Paquete {
        return this.copy(ttl = ttl - 1, hops = hops + 1)
    }

    companion object {
        // Deserializa bytes recibidos -> Objeto Paquete
        fun desdeBytes(bytes: ByteArray): Paquete? {
            return try {
                val texto = String(bytes, Charsets.UTF_8)
                val partes = texto.split("|", limit = 9)

                // Validación de integridad
                if (partes.size < 9) return null

                Paquete(
                    tipo = TipoPaquete.desdeCodigo(partes[0]),
                    src = partes[1],
                    dst = partes[2],
                    id = partes[3],
                    ttl = Utils.desdeBase36(partes[4]).toInt(),
                    hops = Utils.desdeBase36(partes[5]).toInt(),
                    t0 = Utils.desdeBase36(partes[6]),
                    refId = if (partes[7] == "-") null else partes[7],
                    payload = partes[8]
                )
            } catch (e: Exception) {
                // Si llega basura, retornamos null y el Dominio lo ignora
                null
            }
        }

        // --- FACTORIES (Constructores rápidos para el Dominio) ---

        // 1. Anuncio (Broadcast)
        fun crearAnn(src: String, ttl: Int, t0: Long, payloadInfo: String) =
            Paquete(TipoPaquete.ANN, src, "BROADCAST", Utils.uuidCorto(), ttl, 0, t0, null, payloadInfo)

        // 2. Solicitud de Ruta (RREQ)
        fun crearRreq(src: String, dst: String, ttl: Int, t0: Long) =
            Paquete(TipoPaquete.RREQ, src, dst, Utils.uuidCorto(), ttl, 0, t0, null, "")

        // 3. Respuesta de Ruta (RREP) - ¡Usa refId para apuntar al RREQ!
        fun crearRrep(src: String, dst: String, ttl: Int, t0: Long, idRreqOriginal: String) =
            Paquete(TipoPaquete.RREP, src, dst, Utils.uuidCorto(), ttl, 0, t0, idRreqOriginal, "")

        // 4. Datos (Ping)
        fun crearPing(src: String, dst: String, ttl: Int, t0: Long) =
            Paquete(TipoPaquete.DATA, src, dst, Utils.uuidCorto(), ttl, 0, t0, null, "PING")

        // 5. Confirmación (ACK) - ¡Usa refId para apuntar al Ping!
        // IMPORTANTE: t0Original debe ser el del Ping, para calcular latencia total
        fun crearAck(src: String, dst: String, ttl: Int, t0Original: Long, idPingOriginal: String) =
            Paquete(TipoPaquete.ACK, src, dst, Utils.uuidCorto(), ttl, 0, t0Original, idPingOriginal, "ACK")
    }
}

enum class TipoPaquete(val codigo: String) {
    ANN("A"), RREQ("Q"), RREP("P"), DATA("D"), ACK("K");

    companion object {
        fun desdeCodigo(codigo: String) = entries.find { it.codigo == codigo } ?: DATA
    }
}