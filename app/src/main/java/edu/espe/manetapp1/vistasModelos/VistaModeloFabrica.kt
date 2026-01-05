package edu.espe.manetapp1.vistasModelos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import edu.espe.manetapp1.dominio.GestorChat

class VistaModeloFabrica(private val gestorChat: GestorChat) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(VistaModeloChat::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return VistaModeloChat(gestorChat) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida")
    }
}