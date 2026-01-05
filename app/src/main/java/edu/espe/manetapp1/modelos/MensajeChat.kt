package edu.espe.manetapp1.modelos

data class MensajeChat(
    val id: String,
    val idRemitente: String,
    val idDestino: String,   // <--- CAMPO NUEVO NECESARIO
    val texto: String,
    val timestamp: Long,
    val esMio: Boolean
) {
    // Constructor secundario que extrae los datos del Paquete
    constructor(paquete: Paquete, soyYo: Boolean) : this(
        id = paquete.idUnico,
        idRemitente = paquete.idOrigen,
        idDestino = paquete.idDestino, // <--- Aquí guardamos el destino
        texto = paquete.contenido,
        timestamp = paquete.timestampCreacion,
        esMio = soyYo
    )
}