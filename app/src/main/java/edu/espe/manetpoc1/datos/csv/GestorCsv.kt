package edu.espe.manetpoc1.datos.csv

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileWriter
import java.io.IOException

/**
 * Clase encargada de la persistencia.
 * ESTRATEGIA HÍBRIDA:
 * 1. Escribe en tiempo real en carpeta privada (seguro y rápido).
 * 2. Al cerrar sesión, COPIA los archivos a la carpeta pública "Download" para fácil acceso.
 */
class GestorCsv(private val contexto: Context) {

    private val NOMBRE_METRICAS = "metricas_latencia.csv"
    private val NOMBRE_NODO = "datos_nodo.csv"

    private val HEADER_METRICAS = "nodo_origen,nodo_destino,latencia_ruta_ms,latencia_data_ms,latencia_total_ms"
    private val HEADER_NODO = "id_nodo,rol,bateria_inicio,bateria_fin,inicio_sesion_ms,fin_sesion_ms"

    fun inicializarArchivos() {
        escribirPrivado(NOMBRE_METRICAS, HEADER_METRICAS, null)
        escribirPrivado(NOMBRE_NODO, HEADER_NODO, null)
    }

    fun registrarMetricaLatencia(origen: String, destino: String, lRuta: Long, lData: Long, lTotal: Long) {
        val fila = "$origen,$destino,$lRuta,$lData,$lTotal"
        escribirPrivado(NOMBRE_METRICAS, HEADER_METRICAS, fila)
    }

    fun registrarDatosNodoFinal(datosFila: String) {
        escribirPrivado(NOMBRE_NODO, HEADER_NODO, datosFila)
        // AL FINAL: Exportamos todo a público
        exportarA_DescargasPublicas()
    }

    private fun escribirPrivado(nombre: String, header: String, fila: String?) {
        try {
            val file = File(contexto.getExternalFilesDir(null), nombre)
            val esNuevo = !file.exists()
            val writer = FileWriter(file, true)
            if (esNuevo) writer.append(header).append("\n")
            if (fila != null) writer.append(fila).append("\n")
            writer.close()
        } catch (e: Exception) { Log.e("GestorCsv", "Error escritura privada", e) }
    }

    /**
     * Copia los archivos internos a la carpeta pública de Descargas.
     * Crea una subcarpeta "Manet_Resultados" y añade timestamp para no sobrescribir.
     */
    private fun exportarA_DescargasPublicas() {
        val timestamp = System.currentTimeMillis()
        copiarAPublico(NOMBRE_METRICAS, "metricas_${timestamp}.csv")
        copiarAPublico(NOMBRE_NODO, "nodo_${timestamp}.csv")
    }

    private fun copiarAPublico(nombreOrigen: String, nombreDestino: String) {
        try {
            val fileOrigen = File(contexto.getExternalFilesDir(null), nombreOrigen)
            if (!fileOrigen.exists()) return

            val resolver = contexto.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, nombreDestino)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Manet_Resultados")
            }

            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            
            if (uri != null) {
                resolver.openOutputStream(uri).use { output ->
                    FileInputStream(fileOrigen).use { input ->
                        input.copyTo(output!!)
                    }
                }
                Log.i("GestorCsv", "¡EXPORTADO ÉXITO! Ver en Descargas/Manet_Resultados/$nombreDestino")
            }
        } catch (e: Exception) {
            Log.e("GestorCsv", "Error exportando a público", e)
        }
    }
}
