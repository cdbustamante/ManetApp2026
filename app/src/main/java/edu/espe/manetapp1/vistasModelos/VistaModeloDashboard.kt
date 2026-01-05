package edu.espe.manetapp1.vistasModelos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.espe.manetapp1.dominio.GestorTopologia
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// Modelo simple solo para la UI
data class UsuarioUi(val idLogico: String, val nombreMostrar: String)

class VistaModeloDashboard : ViewModel() {

    private val _usuarios = MutableStateFlow<List<UsuarioUi>>(emptyList())
    val usuarios = _usuarios.asStateFlow()

    init {
        // Sondeo cada 2 segundos para ver si hay nuevos vecinos
        viewModelScope.launch {
            while (true) {
                actualizarLista()
                delay(2000)
            }
        }
    }

    private fun actualizarLista() {
        val listaDominio = GestorTopologia.obtenerListaUsuarios()
        val miId = GestorTopologia.miNodo.value?.idLogico ?: ""

        val listaMapeada = listaDominio.mapNotNull { usuario ->
            // Filtramos para no mostrarnos a nosotros mismos
            if (usuario.idLogico == miId) return@mapNotNull null

            // Extraemos el nombre limpio del ID (Cluster_Nombre_Token)
            val partes = usuario.idLogico.split("_")
            val nombreLimpio = if (partes.size >= 2) partes[1] else usuario.idLogico

            UsuarioUi(usuario.idLogico, nombreLimpio)
        }
        _usuarios.value = listaMapeada
    }
}