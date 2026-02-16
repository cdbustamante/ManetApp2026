package edu.espe.manetpoc1.datos.wifi

import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.concurrent.thread

/**
 * Hilo servidor que escucha paquetes ByteArray entrantes.
 * CORRECCIÓN: Prevención de bloqueos con timeout y manejo robusto.
 */
class ServidorSocketWifi(private val alRecibir: (ByteArray, String) -> Unit) {
    private var puerto = 8888
    @Volatile private var estaActivo = false
    private var socketServidor: ServerSocket? = null

    fun iniciar() {
        if (estaActivo) return
        estaActivo = true
        thread {
            try {
                socketServidor = ServerSocket(puerto)
                // Timeout para interrumpir accept periódicamente si hace falta
                // (Para este hilo simple, cerramos el socket en detener() para interrumpirlo)
                
                while (estaActivo) {
                    try {
                        val cliente = socketServidor?.accept()
                        procesarCliente(cliente)
                    } catch (e: Exception) {
                        if (estaActivo && e !is SocketTimeoutException) e.printStackTrace()
                    }
                }
            } catch (e: Exception) { 
                if (estaActivo) e.printStackTrace() 
            }
        }
    }

    private fun procesarCliente(socket: Socket?) {
        socket?.use { // 'use' cierra el socket automáticamente al terminar
            try {
                val ipEmisor = it.inetAddress.hostAddress ?: ""
                
                // Timeout de LECTURA: 5 segundos. Si no envía nada, se cierra.
                it.soTimeout = 5000 
                
                val input = it.getInputStream()
                val buffer = input.readBytes() // Lee hasta EOF o cierre remoto
                
                if (buffer.isNotEmpty()) {
                    alRecibir(buffer, ipEmisor)
                }
            } catch (e: Exception) {
                // Posible timeout de lectura o error de red
                // e.printStackTrace() // Descomentar para debug
            }
        }
    }

    fun detener() {
        estaActivo = false
        try {
            socketServidor?.close() // Interrumpe el accept()
        } catch (e: Exception) { }
    }
}
