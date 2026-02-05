package edu.espe.manetpoc1.vistasModelos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.espe.manetpoc1.dominios.contratos.RepositorioRed
import edu.espe.manetpoc1.modelos.RolNodo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConfiguracionViewModel(private val repositorio: RepositorioRed) : ViewModel() {
    private val _estaCargando = MutableStateFlow(false)
    val estaCargando = _estaCargando.asStateFlow()

    fun iniciarNodo(nombre: String, rol: String, cluster: String, onExito: () -> Unit) {
        viewModelScope.launch {
            _estaCargando.value = true
            val clusterInt = cluster.toIntOrNull() ?: 1
            repositorio.iniciarServicio(nombre, RolNodo.valueOf(rol), clusterInt)
            _estaCargando.value = false
            onExito()
        }
    }
}
