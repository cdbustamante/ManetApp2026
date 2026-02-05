package edu.espe.manetpoc1.datos.wifi

import java.net.Socket
import kotlin.concurrent.thread

/**
 * Cliente que abre un socket rápido para enviar datos y se cierra.
 */
class ClienteSocketWifi {
    fun enviar(ip: String, datos: ByteArray) {
        thread {
            try {
                val socket = Socket(ip, 8888)
                socket.outputStream.write(datos)
                socket.outputStream.flush()
                socket.close()
            } catch (e: Exception) {
                // En una PoC, es útil saber por qué falló el envío
                e.printStackTrace()
            }
        }
    }
}
