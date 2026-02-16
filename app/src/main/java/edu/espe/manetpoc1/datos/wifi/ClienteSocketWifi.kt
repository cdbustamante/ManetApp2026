package edu.espe.manetpoc1.datos.wifi

import java.net.InetSocketAddress
import java.net.Socket
import kotlin.concurrent.thread

/**
 * Cliente que abre un socket rápido para enviar datos y se cierra.
 * CORRECCIÓN: Timeouts y gestión segura de recursos.
 */
class ClienteSocketWifi {
    fun enviar(ip: String, datos: ByteArray) {
        thread {
            val socket = Socket()
            try {
                // Timeout de conexión: 3 segundos
                socket.connect(InetSocketAddress(ip, 8888), 3000)
                // Timeout de escritura: 5 segundos
                socket.soTimeout = 5000 
                
                socket.outputStream.write(datos)
                socket.outputStream.flush()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try { socket.close() } catch (e: Exception) {}
            }
        }
    }
}
