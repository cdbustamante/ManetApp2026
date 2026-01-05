package edu.espe.manetapp1.dominio

import android.util.Log
import edu.espe.manetapp1.modelos.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * CEREBRO DE MEMORIA Y ESTADO
 * Gestiona Identidad, Vecinos, Rutas y Roles.
 * Mantiene la coherencia entre lo que reporta el BLE y el WiFi.
 */
object GestorTopologia {

    // Estado Observable para la UI
    private val _miNodo = MutableStateFlow<Nodo?>(null)
    val miNodo = _miNodo.asStateFlow()

    // Mapas Thread-Safe
    private val directorioUsuarios = ConcurrentHashMap<String, Usuario>()
    val tablaDeRutas = ConcurrentHashMap<String, Ruta>() // Pública para limpieza por Enrutamiento

    // --- MEMORIA DE ESTADO (Para cálculo de Roles) ---
    private var estadoSoyJefeBle = false
    private var estadoTengoJefeBle = false
    private var estadoTengoWifi = false

    // --- 1. INICIALIZACIÓN ---
    fun inicializarNodo(nombre: String, mac: String) {
        // GENERACIÓN AUTOMÁTICA DE CLUSTER (C + 100..999)
        val idClusterGenerado = "C${Random.nextInt(100, 999)}"
        Log.i("Topologia", "🆔 Cluster Generado: $idClusterGenerado")

        // Nace como AISLADO por defecto
        val nodo = Nodo.crear(nombre, idClusterGenerado, mac, 100)
        _miNodo.value = nodo

        // Registro inicial
        actualizarUsuario(nodo.idLogico)
        GestorMetricas.registrarBateria(100)
        GestorMetricas.registrarVecinos(1)
    }

    // --- 2. LÓGICA DE ROLES CENTRALIZADA ---

    fun reportarEstadoBle(soyJefe: Boolean, conectadoAJefe: Boolean) {
        this.estadoSoyJefeBle = soyJefe
        this.estadoTengoJefeBle = conectadoAJefe
        recalcularRol()
    }

    fun reportarEstadoWifi(conectado: Boolean) {
        this.estadoTengoWifi = conectado
        recalcularRol()
    }

    private fun recalcularRol() {
        val nodo = _miNodo.value ?: return
        var nuevoRol = nodo.rol

        // JERARQUÍA DE ROLES:
        if (estadoSoyJefeBle) {
            nuevoRol = Constantes.ROL_JEFE
        } else if (estadoTengoJefeBle && estadoTengoWifi) {
            // Solo si tengo Jefe (estoy en cluster) y tengo WiFi, soy Puente
            nuevoRol = Constantes.ROL_PUENTE
        } else if (estadoTengoJefeBle) {
            nuevoRol = Constantes.ROL_MIEMBRO
        } else {
            nuevoRol = Constantes.ROL_AISLADO
        }

        if (nuevoRol != nodo.rol) {
            nodo.cambiarRol(nuevoRol)
            _miNodo.value = nodo // Notifica a la UI
            Log.i("Topologia", "🔄 ROL ACTUALIZADO: $nuevoRol")
        }
    }

    // --- 3. VALIDACIÓN DE INTEGRIDAD (Anti-Colisión) ---
    fun validarIntegridadCluster(idClusterVecino: String): Boolean {
        val miCluster = _miNodo.value?.idCluster ?: return false
        if (miCluster == idClusterVecino) {
            Log.e("Topologia", "🚨 COLISIÓN CRÍTICA: Vecino duplicado $miCluster")
            return false // Rechazar conexión
        }
        return true
    }

    // --- 4. GESTIÓN DE DIRECTORIO (USUARIOS) ---
    fun actualizarUsuario(id: String) {
        if (!directorioUsuarios.containsKey(id)) {
            directorioUsuarios[id] = Usuario(id)
            GestorMetricas.registrarVecinos(directorioUsuarios.size)
        }
    }

    fun procesarPaqueteDirectorio(jsonLista: String) {
        try {
            val lista = jsonLista.replace("[","").replace("]","").replace("\"","").split(",")
            var cambios = false
            lista.forEach { rawId ->
                val id = rawId.trim()
                if (id.isNotEmpty() && id.contains("_") && !directorioUsuarios.containsKey(id)) {
                    directorioUsuarios[id] = Usuario(id)
                    cambios = true
                }
            }
            if (cambios) GestorMetricas.registrarVecinos(directorioUsuarios.size)
        } catch (e: Exception) { Log.e("Topologia", "Error procesando directorio") }
    }

    fun obtenerListaUsuarios() = directorioUsuarios.values.toList()

    // --- 5. GESTIÓN DE RUTAS (AODV) ---
    fun actualizarRuta(ruta: Ruta) {
        tablaDeRutas[ruta.idDestino] = ruta
    }

    fun obtenerRutaHacia(id: String) = tablaDeRutas[id]

    fun refrescarRuta(idDestino: String) {
        val ruta = tablaDeRutas[idDestino]
        if (ruta != null) {
            // Renovar vida de la ruta por uso activo (Keep-Alive)
            ruta.expiracion = System.currentTimeMillis() + 15000L
        }
    }

    fun eliminarRuta(id: String) {
        tablaDeRutas.remove(id)
    }

    // --- 6. ESTADO DEL NODO ---
    fun actualizarBateria(nivel: Int) {
        _miNodo.value?.let {
            it.actualizarBateria(nivel)
            GestorMetricas.registrarBateria(nivel)
        }
    }
}