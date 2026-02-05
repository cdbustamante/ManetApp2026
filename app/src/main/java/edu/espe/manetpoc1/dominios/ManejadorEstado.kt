package edu.espe.manetpoc1.dominios

import edu.espe.manetpoc1.modelos.NodoLocal
import edu.espe.manetpoc1.modelos.RolNodo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Singleton que gestiona el estado global de la identidad del nodo.
 * Mantiene el objeto NodoLocal activo durante toda la vida de la aplicación.
 */
object ManejadorEstado {

    // Almacena la identidad configurada (ID Largo, ID Corto, Rol, etc.)
    private val _nodoLocal = MutableStateFlow<NodoLocal?>(null)
    val nodoLocalFlow = _nodoLocal.asStateFlow()

    var nodoLocal: NodoLocal?
        get() = _nodoLocal.value
        set(value) { _nodoLocal.value = value }

    /**
     * Inicializa el nodo local con los datos de configuración.
     */
    fun inicializarNodo(nombre: String, rol: RolNodo, cluster: Int) {
        val nuevoNodo = NodoLocal(
            nombreVisible = nombre,
            rol = rol,
            clusterId = cluster
        )
        nuevoNodo.inicializarIdentificadores()
        nodoLocal = nuevoNodo
    }

    /**
     * Retorna verdadero si el usuario ya pasó por la pantalla de configuración.
     */
    fun estaInicializado(): Boolean = nodoLocal != null

    /**
     * Obtiene el ID Corto del nodo actual para los encabezados de los paquetes.
     * Si no está inicializado, retorna una cadena vacía o error.
     */
    fun obtenerIdCorto(): String = nodoLocal?.idCorto ?: ""

    /**
     * Se llama al cerrar sesión para borrar los datos en memoria y permitir
     * que otro usuario inicie sesión en el mismo dispositivo.
     */
    fun limpiarEstado() {
        nodoLocal = null
    }
}
