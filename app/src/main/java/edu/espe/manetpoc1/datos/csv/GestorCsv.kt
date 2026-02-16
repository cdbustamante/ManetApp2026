package edu.espe.manetpoc1.datos.csv

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import edu.espe.manetpoc1.modelos.Paquete
import java.io.File
import java.io.FileInputStream
import java.io.FileWriter
import java.io.IOException

/**
 * Clase encargada de la persistencia.
 * CORRECCIONES APLICADAS:
 * 1. Limpieza al inicio (evita acumulación histórica).
 * 2. Sincronización de hilos (evita corrupción).
 * 3. Escapado de CSV (evita rotura por comas en payload).
 * 4. Flush inmediato (minimiza pérdida en crash).
 */
class GestorCsv(private val contexto: Context) {

    private val NOMBRE_METRICAS = "metricas_latencia.csv"
    private val NOMBRE_NODO = "datos_nodo.csv"
    private val NOMBRE_PAQUETES = "paquetes_enviados.csv"

    private val HEADER_METRICAS = "nodo_origen,nodo_destino,latencia_ruta_ms,latencia_data_ms,latencia_total_ms"
    // Actualizado a uah para mayor precisión en la tesis
    private val HEADER_NODO = "id_nodo,rol,bateria_inicio_uah,bateria_fin_uah,inicio_sesion_ms,fin_sesion_ms"
    private val HEADER_PAQUETES = "tipo,src,dst,sender,id_msg,ttl,hops,t0,ref_id,payload"

    fun inicializarArchivos() {
        // CORRECCIÓN 1: Borrar archivos previos para iniciar sesión limpia
        borrarSiExiste(NOMBRE_METRICAS)
        borrarSiExiste(NOMBRE_NODO)
        borrarSiExiste(NOMBRE_PAQUETES)

        // Crear nuevos con cabeceras
        escribirPrivado(NOMBRE_METRICAS, HEADER_METRICAS, null)
        escribirPrivado(NOMBRE_NODO, HEADER_NODO, null)
        escribirPrivado(NOMBRE_PAQUETES, HEADER_PAQUETES, null)
    }

    private fun borrarSiExiste(nombre: String) {
        try {
            val file = File(contexto.getExternalFilesDir(null), nombre)
            if (file.exists()) {
                file.delete()
            }
        } catch (e: Exception) {
            Log.e("GestorCsv", "Error borrando archivo antiguo $nombre", e)
        }
    }

    @Synchronized // CORRECCIÓN 2: Evita corrupción por concurrencia
    fun registrarMetricaLatencia(origen: String, destino: String, lRuta: Long, lData: Long, lTotal: Long) {
        val fila = "$origen,$destino,$lRuta,$lData,$lTotal"
        escribirPrivado(NOMBRE_METRICAS, HEADER_METRICAS, fila)
    }

    @Synchronized // CORRECCIÓN 2
    fun registrarPaqueteEnviado(p: Paquete) {
        // CORRECCIÓN 3: Sanitizar Payload (escapar comillas y envolver)
        val payloadSeguro = "\"${p.payload.replace("\"", "\"\"")}\""
        
        val fila = "${p.tipo},${p.src},${p.dst},${p.sender},${p.id},${p.ttl},${p.hops},${p.t0},${p.refId ?: "-"},$payloadSeguro"
        escribirPrivado(NOMBRE_PAQUETES, HEADER_PAQUETES, fila)
    }

    @Synchronized // CORRECCIÓN 2
    fun registrarDatosNodoFinal(datosFila: String) {
        escribirPrivado(NOMBRE_NODO, HEADER_NODO, datosFila)
        // AL FINAL: Exportamos todo a público
        exportarA_DescargasPublicas()
    }

    // Método privado auxiliar para escritura segura
    private fun escribirPrivado(nombre: String, header: String, fila: String?) {
        try {
            val file = File(contexto.getExternalFilesDir(null), nombre)
            val esNuevo = !file.exists()
            // FileWriter en modo append=true
            val writer = FileWriter(file, true)
            
            if (esNuevo) writer.append(header).append("\n")
            if (fila != null) writer.append(fila).append("\n")
            
            writer.flush() // CORRECCIÓN 4: Forzar escritura a disco inmediatamente
            writer.close()
        } catch (e: Exception) { 
            Log.e("GestorCsv", "Error escritura privada", e) 
        }
    }

    /**
     * Copia los archivos internos a la carpeta pública de Descargas.
     * Crea una subcarpeta "Manet_Resultados" y añade timestamp para no sobrescribir.
     */
    private fun exportarA_DescargasPublicas() {
        val timestamp = System.currentTimeMillis()
        copiarAPublico(NOMBRE_METRICAS, "metricas_${timestamp}.csv")
        copiarAPublico(NOMBRE_NODO, "nodo_${timestamp}.csv")
        copiarAPublico(NOMBRE_PAQUETES, "paquetes_enviados_${timestamp}.csv")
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
