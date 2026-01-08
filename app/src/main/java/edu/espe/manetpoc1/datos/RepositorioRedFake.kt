package edu.espe.manetpoc1.datos

import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.dominios.contratos.ResultadoPing
import edu.espe.manetpoc1.modelos.EstadoPing
import edu.espe.manetpoc1.modelos.UsuarioUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.random.Random

// ESTA CLASE FINGE SER EL BLUETOOTH/WIFI
class RepositorioRedFake : RepositorioRed {

    // Simulamos una lista de usuarios que va creciendo
    private val _usuariosFalsos = MutableStateFlow<List<UsuarioUiState>>(emptyList())

    override suspend fun iniciarServicio(nombre: String, rol: String, cluster: Int) {
        // Simulamos que el servicio arranca
        delay(1000) 
        // Agregamos usuarios falsos automáticamente para que veas algo en pantalla
        val usuariosSimulados = listOf(
            UsuarioUiState("id_1", "Pedro (Miembro C1)"),
            UsuarioUiState("id_2", "Maria (Puente C1)"),
            UsuarioUiState("id_3", "Carlos (Jefe C2)")
        )
        _usuariosFalsos.value = usuariosSimulados
    }

    override suspend fun detenerServicio() {
        _usuariosFalsos.value = emptyList()
    }

    override suspend fun enviarPing(idDestino: String): ResultadoPing {
        // SIMULACIÓN DE LA RED REAL
        delay(1500) // 1.5 segundos simulando viaje RREQ -> RREP
        
        // Simulamos éxito el 90% de las veces
        return if (Random.nextBoolean()) {
            ResultadoPing(true, 450, 200, null)
        } else {
            ResultadoPing(false, 0, 0, "Tiempo de espera agotado")
        }
    }

    override fun obtenerUsuariosEnTiempoReal(): Flow<List<UsuarioUiState>> {
        return _usuariosFalsos
    }
}
