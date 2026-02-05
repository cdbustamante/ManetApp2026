package edu.espe.manetpoc1.dominios.motores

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

    // Estado para la UI: Lista observable
    private val _usuarios = MutableStateFlow<List<Usuario>>(emptyList())
    val usuarios: StateFlow<List<Usuario>> = _usuarios.asStateFlow()

    /**
     * Registra un nuevo usuario o actualiza el timestamp de uno existente.
     * Se llama cuando llega un paquete ANN o cualquier paquete de control.
     */
    fun registrarOActualizar(usuario: Usuario) {
        mapaUsuarios[usuario.idNodo] = usuario
        notificarCambios()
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
            notificarCambios()
        }
    }

    fun limpiarTodo() {
        mapaUsuarios.clear()
        notificarCambios()
    }

    private fun notificarCambios() {
        _usuarios.value = mapaUsuarios.values.toList().sortedBy { it.nombreVisible }
    }
}