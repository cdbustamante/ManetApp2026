package edu.espe.manetpoc1.datos.wifi

import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Hilo servidor que escucha paquetes ByteArray entrantes.
 * Proporciona la IP del emisor para poder gestionar rutas de retorno y registrar vecinos.
 */
class ServidorSocketWifi(private val alRecibir: (ByteArray, String) -> Unit) {
    private var puerto = 8888
    private var estaActivo = false
    private var socketServidor: ServerSocket? = null

    fun iniciar() {
        estaActivo = true
        thread {
            try {
                socketServidor = ServerSocket(puerto)
                while (estaActivo) {
                    val cliente = socketServidor?.accept()
                    cliente?.let {
                        val ipEmisor = it.inetAddress.hostAddress ?: ""
                        val input = it.getInputStream()
                        // readBytes() funciona porque el ClienteSocket cierra el socket tras enviar
                        val buffer = input.readBytes() 
                        alRecibir(buffer, ipEmisor)
                        it.close()
                    }
                }
            } catch (e: Exception) { 
                if (estaActivo) e.printStackTrace() 
            }
        }
    }

    fun detener() {
        estaActivo = false
        try {
            socketServidor?.close()
        } catch (e: Exception) { }
    }
}
