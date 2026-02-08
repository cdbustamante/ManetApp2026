package edu.espe.manetpoc1.dominios.motores

import android.util.Log
import edu.espe.manetpoc1.modelos.Usuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Gestiona la lista de usuarios descubiertos en la MANET.
 * Se actualiza principalmente mediante paquetes ANN (Anuncios).
 */
class MotorUsuarios {
    // Estado interno: Mapa para búsqueda rápida por ID Largo
    private val mapaUsuarios = mutableMapOf<String, Usuario>()
    
    // Contador de fallos de Ping por usuario (idCorto -> fallos)
    private val fallosPorUsuario = mutableMapOf<String, Int>()

    // Estado para la UI: Lista observable
    private val _usuarios = MutableStateFlow<List<Usuario>>(emptyList())
    val usuarios: StateFlow<List<Usuario>> = _usuarios.asStateFlow()

    /**
     * Registra un nuevo usuario o actualiza el timestamp de uno existente.
     * Se llama cuando llega un paquete ANN o cualquier paquete de control.
     */
    fun registrarOActualizar(usuario: Usuario) {
        val esNuevo = !mapaUsuarios.containsKey(usuario.idNodo)
        mapaUsuarios[usuario.idNodo] = usuario
        
        // Si vuelve a aparecer, reseteamos sus fallos
        fallosPorUsuario[usuario.idCorto] = 0
        
        if (esNuevo) {
            Log.i("MotorUsuarios", "[FLUJO 5] ¡Usuario NUEVO registrado!: ${usuario.nombreVisible} (${usuario.idNodo})")
        } else {
            Log.d("MotorUsuarios", "Usuario actualizado: ${usuario.nombreVisible}")
        }
        
        notificarCambios()
    }

    /**
     * Incrementa el contador de fallos para un usuario.
     * Si llega a 2, se elimina.
     */
    fun registrarFalloPing(idCorto: String) {
        val fallos = (fallosPorUsuario[idCorto] ?: 0) + 1
        fallosPorUsuario[idCorto] = fallos
        
        Log.w("MotorUsuarios", "Fallo detectado para $idCorto. Total fallos: $fallos")
        
        if (fallos >= 2) {
            Log.e("MotorUsuarios", "Eliminando usuario $idCorto por inactividad (2 fallos)")
            eliminarPorIdCorto(idCorto)
        }
    }

    private fun eliminarPorIdCorto(idCorto: String) {
        val idLargo = obtenerIdLargo(idCorto)
        if (idLargo != null) {
            mapaUsuarios.remove(idLargo)
            fallosPorUsuario.remove(idCorto)
            notificarCambios()
        }
    }

    /**
     * Devuelve el ID Largo asociado a un ID Corto.
     * Útil para mapear quién es quién en la red AODV.
     */
    fun obtenerIdLargo(idCorto: String): String? {
        return mapaUsuarios.values.find { it.idCorto == idCorto }?.idNodo
    }

    /**
     * Limpia usuarios que no han enviado señales en mucho tiempo.
     * @param ventanaMs Tiempo máximo de inactividad (ej: 60 segundos)
     */
    fun limpiarInactivos(ventanaMs: Long) {
        val ahora = System.currentTimeMillis()
        val inicial = mapaUsuarios.size
        mapaUsuarios.entries.removeIf { !it.value.estaActivo(ahora, ventanaMs) }

        if (mapaUsuarios.size != inicial) {
            Log.w("MotorUsuarios", "Limpieza: Se eliminaron ${inicial - mapaUsuarios.size} usuarios inactivos.")
            notificarCambios()
        }
    }

    fun limpiarTodo() {
        mapaUsuarios.clear()
        fallosPorUsuario.clear()
        notificarCambios()
    }

    private fun notificarCambios() {
        val lista = mapaUsuarios.values.toList().sortedBy { it.nombreVisible }
        _usuarios.value = lista
        Log.d("MotorUsuarios", "[FLUJO 6] Notificando a UI. Total usuarios: ${lista.size}")
    }
}
