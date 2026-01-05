package edu.espe.manetapp1.vistasModelos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import edu.espe.manetapp1.dominio.GestorChat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MensajeUi(val texto: String, val esMio: Boolean, val timestamp: Long)

class VistaModeloChat(private val gestorChat: GestorChat) : ViewModel() {

    private val _mensajes = MutableStateFlow<List<MensajeUi>>(emptyList())
    val mensajes = _mensajes.asStateFlow()

    private var idDestinoActual: String? = null

    fun setChatDestino(idDestino: String) {
        idDestinoActual = idDestino
        cargarMensajes()
    }

    private fun cargarMensajes() {
        viewModelScope.launch {
            gestorChat.historial.collect { listaChat ->
                // CORRECCIÓN AQUÍ:
                val filtrados = listaChat.filter { msj ->
                    // Caso 1: Yo lo envié (esMio) Y el destino es la persona actual
                    (msj.esMio && msj.idDestino == idDestinoActual) ||
                            // Caso 2: Me lo enviaron (no esMio) Y el remitente es la persona actual
                            (!msj.esMio && msj.idRemitente == idDestinoActual)
                }.map { msj ->
                    MensajeUi(msj.texto, msj.esMio, msj.timestamp)
                }
                _mensajes.value = filtrados
            }
        }
    }

    fun enviarMensaje(texto: String) {
        val destino = idDestinoActual ?: return
        viewModelScope.launch {
            gestorChat.enviarMensaje(texto, destino)
        }
    }
}