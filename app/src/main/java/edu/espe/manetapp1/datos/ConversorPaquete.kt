package edu.espe.manetapp1.datos

import android.util.Log
import com.google.gson.Gson
import edu.espe.manetapp1.modelos.Paquete
import java.nio.charset.Charset

/**
 * EL TRADUCTOR (Utility Object):
 * Su única responsabilidad es serializar (Objeto -> Bytes) y deserializar (Bytes -> Objeto).
 * Es usado por GestorBle y GestorWifi antes de enviar o después de recibir.
 */
object ConversorPaquete {

    // Instancia única de Gson para no gastar memoria creando una cada vez
    private val gson = Gson()
    private val charset = Charset.forName("UTF-8")

    // ----------------------------------------------------------------
    // 1. SERIALIZACIÓN (Para enviar por el aire)
    // ----------------------------------------------------------------

    fun paqueteABytes(paquete: Paquete): ByteArray {
        return try {
            // Convertimos el objeto Kotlin a String JSON
            val jsonString = gson.toJson(paquete)
            // Convertimos a Bytes UTF-8 (Estándar universal)
            jsonString.toByteArray(charset)
        } catch (e: Exception) {
            Log.e("Conversor", "Error serializando paquete: ${e.message}")
            ByteArray(0) // Retornamos array vacío para no romper la app
        }
    }

    // Para la sincronización de usuarios (Estrategia de Goteo del Dominio)
    fun listaUsuariosAJson(listaIds: List<String>): String {
        return try {
            gson.toJson(listaIds)
        } catch (e: Exception) {
            "[]"
        }
    }

    // ----------------------------------------------------------------
    // 2. DESERIALIZACIÓN (Al recibir del aire)
    // ----------------------------------------------------------------

    fun bytesAPaquete(bytes: ByteArray): Paquete? {
        return try {
            // El trim es vital: A veces el buffer de red trae espacios o nulos al final
            val jsonString = String(bytes, charset).trim { it <= ' ' }

            // Reconstruimos el objeto
            gson.fromJson(jsonString, Paquete::class.java)
        } catch (e: Exception) {
            Log.e("Conversor", "Error deserializando bytes: ${e.message}")
            // Si llega basura, retornamos null y el Gestor lo ignorará
            null
        }
    }
}