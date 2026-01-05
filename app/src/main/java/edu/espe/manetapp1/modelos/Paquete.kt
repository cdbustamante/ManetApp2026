package edu.espe.manetapp1.modelos

import java.util.UUID

/**
 * El "Sobre" que viaja por la red.
 * Puede contener un chat, una solicitud AODV o una actualización de directorio.
 */
data class Paquete(
    // CABECERA AODV / RED
    val idUnico: String,      // UUID del paquete (Para evitar re-procesar duplicados)
    val tipo: Byte,           // ¿Qué soy? (RREQ, MENSAJE, ETC)

    // ENRUTAMIENTO
    val idOrigen: String,     // Quién lo creó (C1_Cristian)
    val idDestino: String,    // Para quién es (C2_Pepe o "BROADCAST")

    // CARGA ÚTIL (PAYLOAD)
    val contenido: String,    // Texto del chat O JSON de control AODV

    // MÉTRICAS
    var saltos: Int = 0,             // Se incrementa en cada reenvío
    val timestampCreacion: Long = System.currentTimeMillis() // Para medir latencia
) {
    // Fábrica para crear paquetes rápidos
    companion object {
        fun crear(tipo: Byte, origen: String, destino: String, contenido: String): Paquete {
            return Paquete(
                idUnico = UUID.randomUUID().toString(),
                tipo = tipo,
                idOrigen = origen,
                idDestino = destino,
                contenido = contenido
            )
        }
    }
}