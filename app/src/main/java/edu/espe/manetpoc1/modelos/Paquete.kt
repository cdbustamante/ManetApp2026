package edu.espe.manetpoc1.modelos

/**
 * PAQUETE DE RED DEFINITIVO (AODV-LITE)
 *
 * Formato Serializado (String separado por pipes):
 * TIPO|SRC|DST|SENDER|ID|TTL|HOPS|T0|REFID|PAYLOAD
 * Ejemplo: D|1X9Z|2A3B|1X9Z|F1A2|5|1|L9X1|A1B2|PING
 */
data class Paquete(
    val tipo: TipoPaquete,
    val src: String,        // Origen final (ID Corto)
    val dst: String,        // Destino final (ID Corto)
    var sender: String,     // Remitente inmediato (ID Corto del vecino que lo entrega)
    val id: String,         // ID único del mensaje
    var ttl: Int,           // Time To Live
    var hops: Int = 0,      // Contador de saltos (Métrica)
    val t0: Long = 0L,      // Timestamp creación (Métrica Latencia)
    val refId: String? = null, // ID del paquete al que se responde
    val payload: String = ""   // Contenido
) {

    // Serializa a bytes para enviar por Bluetooth/WiFi
    fun aBytes(): ByteArray = serializar().toByteArray(Charsets.UTF_8)

    // Convierte el objeto a String comprimido
    fun serializar(): String {
        // Validaciones básicas antes de enviar
        if (src.isBlank()) throw IllegalArgumentException("SRC vacío")
        if (dst.isBlank()) throw IllegalArgumentException("DST vacío")
        if (sender.isBlank()) throw IllegalArgumentException("SENDER vacío")

        val ttl36 = Utils.aBase36(ttl.toLong())
        val hops36 = Utils.aBase36(hops.toLong())
        val t0Base36 = Utils.aBase36(t0)
        val rId = refId ?: "-" // Si es null, ponemos un guion

        return "${tipo.codigo}|$src|$dst|$sender|$id|$ttl36|$hops36|$t0Base36|$rId|$payload"
    }

    // Crea copia para reenviar (baja TTL, sube Hops, actualiza Sender)
    fun reenviado(nuevoSender: String): Paquete {
        return this.copy(ttl = ttl - 1, hops = hops + 1, sender = nuevoSender)
    }

    companion object {
        // Deserializa bytes recibidos -> Objeto Paquete
        fun desdeBytes(bytes: ByteArray): Paquete? {
            return try {
                val texto = String(bytes, Charsets.UTF_8)
                val partes = texto.split("|", limit = 10)

                // Validación de integridad (ahora 10 campos)
                if (partes.size < 10) return null

                Paquete(
                    tipo = TipoPaquete.desdeCodigo(partes[0]),
                    src = partes[1],
                    dst = partes[2],
                    sender = partes[3],
                    id = partes[4],
                    ttl = Utils.desdeBase36(partes[5]).toInt(),
                    hops = Utils.desdeBase36(partes[6]).toInt(),
                    t0 = Utils.desdeBase36(partes[7]),
                    refId = if (partes[8] == "-") null else partes[8],
                    payload = partes[9]
                )
            } catch (e: Exception) {
                null
            }
        }

        // --- FACTORIES (Constructores rápidos para el Dominio) ---
        // Al crear un paquete nuevo, el sender inicial es el mismo src

        fun crearAnn(src: String, ttl: Int, t0: Long, payloadInfo: String) =
            Paquete(TipoPaquete.ANN, src, "BROADCAST", src, Utils.uuidCorto(), ttl, 0, t0, null, payloadInfo)

        fun crearRreq(src: String, dst: String, ttl: Int, t0: Long) =
            Paquete(TipoPaquete.RREQ, src, dst, src, Utils.uuidCorto(), ttl, 0, t0, null, "")

        fun crearRrep(src: String, dst: String, ttl: Int, t0: Long, idRreqOriginal: String) =
            Paquete(TipoPaquete.RREP, src, dst, src, Utils.uuidCorto(), ttl, 0, t0, idRreqOriginal, "")

        fun crearPing(src: String, dst: String, ttl: Int, t0: Long) =
            Paquete(TipoPaquete.DATA, src, dst, src, Utils.uuidCorto(), ttl, 0, t0, null, "PING")

        fun crearAck(src: String, dst: String, ttl: Int, t0Original: Long, idPingOriginal: String) =
            Paquete(TipoPaquete.ACK, src, dst, src, Utils.uuidCorto(), ttl, 0, t0Original, idPingOriginal, "ACK")
    }
}

enum class TipoPaquete(val codigo: String) {
    ANN("A"), RREQ("Q"), RREP("P"), DATA("D"), ACK("K");

    companion object {
        fun desdeCodigo(codigo: String) = entries.find { it.codigo == codigo } ?: DATA
    }
}
