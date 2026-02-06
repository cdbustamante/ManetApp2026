package edu.espe.manetpoc1.vistasModelos

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.modelos.EstadoPing
import edu.espe.manetpoc1.modelos.UsuarioUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class DashboardViewModel(
    private val repositorio: RepositorioRed 
) : ViewModel() {

    // Flujo privado para manejar los estados de ping internamente
    private val pingEstados = MutableStateFlow<Map<String, EstadoPing>>(emptyMap())

    // Flujo público que combina usuarios de la red con sus estados de ping
    val usuarios: StateFlow<List<UsuarioUiState>> = repositorio.obtenerUsuariosEnTiempoReal()
        .combine(pingEstados) { usuarios, pings ->
            Log.d("DashboardViewModel", "[COMBINE] Actualizando UI. Usuarios: ${usuarios.size}, Pings: ${pings.size}")
            usuarios.map { usuario ->
                usuario.copy(estadoPing = pings[usuario.id] ?: EstadoPing.Inactivo)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000), // Mantiene el flujo activo 5s después de que la UI desaparece
            initialValue = emptyList()
        )

    init {
        Log.d("DashboardViewModel", "ViewModel Iniciado.")
    }

    fun ejecutarPing(idDestino: String) {
        Log.i("DashboardViewModel", "Botón PING presionado para: $idDestino")
        viewModelScope.launch {
            actualizarEstadoUsuario(idDestino, EstadoPing.Enviando)

            val resultado = repositorio.enviarPing(idDestino)

            if (resultado.exito) {
                Log.i("DashboardViewModel", "Ping ÉXITO. Total: ${resultado.latenciaDatos}ms")
                val estadoExito = EstadoPing.Exitoso(
                    latenciaRutaMs = resultado.latenciaRuta,
                    latenciaPingMs = resultado.latenciaDatos,
                    totalMs = resultado.latenciaRuta + resultado.latenciaDatos
                )
                actualizarEstadoUsuario(idDestino, estadoExito)
                delay(6000) 
                actualizarEstadoUsuario(idDestino, EstadoPing.Inactivo)

            } else {
                Log.e("DashboardViewModel", "Ping FALLO: ${resultado.mensajeError}")
                actualizarEstadoUsuario(idDestino, EstadoPing.Error(resultado.mensajeError ?: "Error"))
                delay(3000) 
                actualizarEstadoUsuario(idDestino, EstadoPing.Inactivo)
            }
        }
    }

    fun cerrarSesion() {
        viewModelScope.launch {
            repositorio.detenerServicio()
        }
    }

    private fun actualizarEstadoUsuario(id: String, nuevoEstado: EstadoPing) {
        pingEstados.value = pingEstados.value.toMutableMap().apply {
            this[id] = nuevoEstado
        }
    }
}
