package edu.espe.manetpoc1.datos

import edu.espe.manetpoc1.ManetService
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.modelos.*
import kotlinx.coroutines.flow.*

class RepositorioRedReal : RepositorioRed {
    override suspend fun iniciarServicio(nombre: String, rol: RolNodo, cluster: Int) {
        // Inicializamos el estado global del nodo
        ManejadorEstado.inicializarNodo(nombre, rol, cluster)
    }

    override fun obtenerUsuariosEnTiempoReal(): Flow<List<UsuarioUiState>> {
        // Accedemos al motor de usuarios y mapeamos de Modelo de Dominio a Modelo de UI
        return ManetService.motorUsuariosInstancia?.usuarios?.map { lista ->
            lista.map { usuario ->
                UsuarioUiState(
                    id = usuario.idNodo,
                    nombreVisible = "${usuario.nombreVisible} (C${usuario.clusterId})"
                )
            }
        } ?: flowOf(emptyList())
    }

    override suspend fun enviarPing(idDestino: String): ResultadoPing {
        val motor = ManetService.motorPaquetesInstancia
        return if (motor != null) {
            motor.enviarPing(idDestino)
        } else {
            ResultadoPing(false, "Servicio MANET no activo", 0, 0)
        }
    }

    override suspend fun detenerServicio() {
        // La limpieza se hace al destruir el servicio
    }
}
