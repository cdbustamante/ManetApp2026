package edu.espe.manetpoc1.modelos

/**
 * Representa una CONEXIÓN FÍSICA activa con otro dispositivo.
 * Es la "tubería" directa por donde salen los mensajes.
 *
 * En tu topología manual:
 * - Un Miembro tendrá 1 Vecino (El Jefe - BLE).
 * - Un Jefe tendrá N Vecinos (Miembros + Puente - BLE).
 * - Un Puente tendrá 2 Vecinos (Jefe - BLE, Otro Puente - WIFI).
 */
data class Vecino(
    val idNodo: String,         // ID Largo (Ej: C1_Juan_X9Z) - Para Logs y UI
    val idCorto: String,        // ID AODV (Ej: 1X9Z) - Para encabezados de paquetes
    val direccionHardware: String, // MAC (BLE) o IP (WiFi)
    val tipoEnlace: TipoEnlace, // CRÍTICO: ¿Uso BluetoothGatt o Socket TCP?
    var ultimoVistoMs: Long     // Para saber si se desconectó
) {

    // Actualiza el timestamp (Heartbeat) para que no lo borremos
    fun refrescarVisto(ahoraMs: Long) {
        ultimoVistoMs = ahoraMs
    }

    // Lógica para saber si el enlace físico sigue vivo
    fun estaActivo(ahoraMs: Long, ventanaActivaMs: Long): Boolean {
        return (ahoraMs - ultimoVistoMs) <= ventanaActivaMs
    }

    companion object {
        /**
         * Crea un Vecino parseando automáticamente el ID Largo para obtener el Corto.
         * Esto garantiza coherencia en toda la red.
         */
        fun crear(
            idNodo: String,
            direccionHardware: String,
            tipo: TipoEnlace,
            ahoraMs: Long
        ): Vecino {
            // Lógica de extracción idCorto (Misma regla que en NodoLocal):
            // 1. Separar por "_" -> [C1, Juan, X9Z]
            // 2. Quitar "C" al cluster -> "1"
            // 3. Unir Cluster + Token -> "1X9Z"

            val idCortoGenerado = try {
                val partes = idNodo.split("_")
                if (partes.size >= 3) {
                    val clusterNum = partes[0].replace("C", "")
                    val token = partes[2]
                    "$clusterNum$token"
                } else {
                    // Fallback de seguridad si llega un ID manual raro
                    idNodo.takeLast(4)
                }
            } catch (e: Exception) {
                "UNKNOWN"
            }

            return Vecino(
                idNodo = idNodo,
                idCorto = idCortoGenerado,
                direccionHardware = direccionHardware,
                tipoEnlace = tipo,
                ultimoVistoMs = ahoraMs
            )
        }
    }
}

// Define qué hardware usar para enviar los bytes a este vecino
enum class TipoEnlace {
    BLE,   // Comunicación Intra-cluster (GATT)
    WIFI   // Comunicación Inter-cluster (Socket P2P)
}
