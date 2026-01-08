package edu.espe.manetpoc1.modelos

// ESTADO DE CADA TARJETA DE USUARIO
// Esto es lo que la UI "observa" para saber qué pintar
data class UsuarioUiState(
    val id: String,              // ID único del nodo (Ej: C1_Juan_X9Z)
    val nombreVisible: String,   // Ej: "Juan (Jefe)"
    val estadoPing: EstadoPing = EstadoPing.Inactivo // El semáforo del botón
)

// MÁQUINA DE ESTADOS DEL BOTÓN PING
sealed class EstadoPing {
    // 1. Botón habilitado, listo para pulsar
    data object Inactivo : EstadoPing() 
    
    // 2. Spinner girando, esperando respuesta
    data object Enviando : EstadoPing() 
    
    // 3. Respuesta recibida (Verde). Guarda los tiempos.
    data class Exitoso(
        val latenciaRutaMs: Long,
        val latenciaPingMs: Long,
        val totalMs: Long
    ) : EstadoPing()
    
    // 4. Error (Rojo). Ej: "Destino inalcanzable"
    data class Error(val mensaje: String) : EstadoPing()
}
