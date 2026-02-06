package edu.espe.manetpoc1.datos

import android.util.Log
import edu.espe.manetpoc1.ManetService
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.modelos.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*

class RepositorioRedReal : RepositorioRed {
    override suspend fun iniciarServicio(nombre: String, rol: RolNodo, cluster: Int) {
        Log.i("RepoRedReal", "[FLUJO 1] Iniciando configuración de Nodo Local: $nombre, $rol")
        ManejadorEstado.inicializarNodo(nombre, rol, cluster)
    }

    override fun obtenerUsuariosEnTiempoReal(): Flow<List<UsuarioUiState>> {
        Log.d("RepoRedReal", "[FLUJO 7] ViewModel solicitó flujo. Iniciando polling del motor...")
        
        // CORRECCIÓN CRÍTICA:
        // Usamos 'flow' builder para poder emitir valores y reintentar si el motor es null.
        return flow {
            // 1. Esperar a que el servicio arranque y el motor esté listo
            var motor = ManetService.motorUsuariosInstancia
            while (motor == null) {
                // Log.v("RepoRedReal", "Esperando a que MotorUsuarios inicie...")
                delay(500) // Reintentar cada medio segundo
                motor = ManetService.motorUsuariosInstancia
            }
            
            Log.i("RepoRedReal", "¡MotorUsuarios conectado! Emitiendo actualizaciones.")

            // 2. Suscribirse al flujo del motor y reemitir transformado
            motor.usuarios.collect { lista ->
                Log.d("RepoRedReal", "Transformando ${lista.size} usuarios de Dominio -> UI")
                val listaUi = lista.map { usuario ->
                    UsuarioUiState(
                        id = usuario.idNodo,
                        nombreVisible = "${usuario.nombreVisible} (C${usuario.clusterId})"
                    )
                }
                emit(listaUi)
            }
        }
    }

    override suspend fun enviarPing(idDestino: String): ResultadoPing {
        Log.i("RepoRedReal", "[PING] Iniciando solicitud de Ping hacia $idDestino")
        val motor = ManetService.motorPaquetesInstancia
        return if (motor != null) {
            val idCorto = idDestino.split("_").lastOrNull() ?: idDestino 
            val usuario = ManetService.motorUsuariosInstancia?.usuarios?.value?.find { it.idNodo == idDestino }
            val destinoFinal = usuario?.idCorto ?: idCorto 

            Log.d("RepoRedReal", "Traduciendo destino UI ($idDestino) -> Red ($destinoFinal)")
            motor.enviarPing(destinoFinal)
        } else {
            Log.e("RepoRedReal", "Fallo Ping: Servicio no activo")
            ResultadoPing(false, "Servicio MANET no activo", 0, 0)
        }
    }

    override suspend fun detenerServicio() {
        Log.d("RepoRedReal", "Solicitando cierre de sesión...")
    }
}
