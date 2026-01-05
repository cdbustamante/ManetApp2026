package edu.espe.manetapp1.dominio

import android.util.Log
import edu.espe.manetapp1.modelos.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class GestorChat(private val enrutador: GestorEnrutamiento) {

    private val _historial = MutableStateFlow<List<MensajeChat>>(emptyList())
    val historial = _historial.asStateFlow()

    suspend fun observarMensajesEntrantes() {
        enrutador.mensajesParaMi.collect { paquete ->
            if (paquete.tipo == Constantes.TIPO_MENSAJE) {
                // METRICA: Latencia de Chat
                val latencia = System.currentTimeMillis() - paquete.timestampCreacion
                GestorMetricas.registrarEventoTrafico("CHAT", paquete.idOrigen, "YO", "ENTREGADO", latencia)

                agregarAlHistorial(MensajeChat(paquete, false))
            }
        }
    }

    suspend fun enviarMensaje(texto: String, idDestino: String) {
        val soyYo = GestorTopologia.miNodo.value ?: return
        val paquete = Paquete.crear(Constantes.TIPO_MENSAJE, soyYo.idLogico, idDestino, texto)

        agregarAlHistorial(MensajeChat(paquete, true))
        GestorMetricas.registrarEventoTrafico("CHAT", soyYo.idLogico, idDestino, "ENVIADO")
        enrutador.procesarPaquete(paquete)
    }

    private fun agregarAlHistorial(msg: MensajeChat) {
        val lista = _historial.value.toMutableList()
        lista.add(msg)
        _historial.value = lista
    }
}