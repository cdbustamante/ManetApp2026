package edu.espe.manetpoc1.vistasModelos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.modelos.EstadoPing
import edu.espe.manetpoc1.modelos.UsuarioUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class DashboardViewModel(
    // Inyección de dependencias (Aquí le pasas el Fake hoy, y el Real mañana)
    private val repositorio: RepositorioRed 
) : ViewModel() {

    // ESTADO DE LA UI: Lista de usuarios
    private val _usuarios = MutableStateFlow<List<UsuarioUiState>>(emptyList())
    val usuarios: StateFlow<List<UsuarioUiState>> = _usuarios.asStateFlow()

    init {
        // Escuchar cambios en la red (Si aparece un nodo nuevo, actualiza la lista)
        viewModelScope.launch {
            repositorio.obtenerUsuariosEnTiempoReal().collect { listaActualizada ->
                // Lógica simplificada: actualizamos la lista si no hay pings activos
                // Para una versión más robusta se comparan IDs.
                _usuarios.value = listaActualizada
            }
        }
    }

    // FUNCIÓN PRINCIPAL: Al hacer clic en PING
    fun ejecutarPing(idDestino: String) {
        viewModelScope.launch {
            // 1. CAMBIAR ESTADO A "ENVIANDO..." (Desactiva botón, muestra spinner)
            actualizarEstadoUsuario(idDestino, EstadoPing.Enviando)

            // 2. LLAMADA AL BACKEND (Simulada o Real)
            val resultado = repositorio.enviarPing(idDestino)

            // 3. PROCESAR RESPUESTA
            if (resultado.exito) {
                val estadoExito = EstadoPing.Exitoso(
                    latenciaRutaMs = resultado.latenciaRuta,
                    latenciaPingMs = resultado.latenciaDatos,
                    totalMs = resultado.latenciaRuta + resultado.latenciaDatos
                )
                actualizarEstadoUsuario(idDestino, estadoExito)

                // 4. TEMPORIZADOR DE 6 SEGUNDOS (Requerimiento Tesis)
                delay(6000) 
                
                // 5. RESETEAR BOTÓN (Vuelve a estar habilitado)
                actualizarEstadoUsuario(idDestino, EstadoPing.Inactivo)

            } else {
                // Manejo de error
                actualizarEstadoUsuario(idDestino, EstadoPing.Error(resultado.mensajeError ?: "Error"))
                delay(3000) // El error se muestra 3 segundos
                actualizarEstadoUsuario(idDestino, EstadoPing.Inactivo)
            }
        }
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            repositorio.detenerServicio()
        }
    }

    // Helper para actualizar un solo usuario dentro de la lista inmutable
    private fun actualizarEstadoUsuario(id: String, nuevoEstado: EstadoPing) {
        _usuarios.value = _usuarios.value.map { usuario ->
            if (usuario.id == id) {
                usuario.copy(estadoPing = nuevoEstado)
            } else {
                usuario
            }
        }
    }
}
