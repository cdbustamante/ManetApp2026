package edu.espe.manetapp1.vistasModelos

import android.content.Context
import android.provider.Settings
import androidx.lifecycle.ViewModel
import edu.espe.manetapp1.dominio.GestorTopologia

class VistaModeloLogin : ViewModel() {

    fun registrarUsuario(nombre: String, context: Context) {
        // Usamos ANDROID_ID como "semilla" para simular una MAC única
        val macSimulada = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "MAC_RANDOM_${System.currentTimeMillis()}"

        // Iniciamos la identidad en el Dominio
        GestorTopologia.inicializarNodo(nombre, macSimulada)
    }
}