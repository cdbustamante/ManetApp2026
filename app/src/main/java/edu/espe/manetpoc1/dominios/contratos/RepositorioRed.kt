package edu.espe.manetpoc1.dominios.contratos

import edu.espe.manetpoc1.modelos.UsuarioUiState
import kotlinx.coroutines.flow.Flow

// CONTRATO: Lo que el ViewModel le pide al sistema (sea Fake o Real)
interface RepositorioRed {
    // Configuración inicial
    suspend fun iniciarServicio(nombre: String, rol: String, cluster: Int)
    suspend fun detenerServicio()

    // Acciones de red
    suspend fun enviarPing(idDestino: String): ResultadoPing // Devuelve el resultado
    
    // Flujo de datos: El ViewModel se "suscribe" a esta lista
    fun obtenerUsuariosEnTiempoReal(): Flow<List<UsuarioUiState>>
}

// Modelo simple para la respuesta del Ping
data class ResultadoPing(
    val exito: Boolean,
    val latenciaRuta: Long,
    val latenciaDatos: Long,
    val mensajeError: String? = null
)
