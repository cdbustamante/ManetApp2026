package edu.espe.manetpoc1.datos.csv

import android.content.Context
import android.os.Environment
import java.io.File
import java.io.FileWriter
import java.io.IOException

/**
 * Clase encargada de la persistencia de datos en formato CSV.
 * Maneja dos archivos: metricas_latencia.csv y datos_nodo.csv.
 */
class GestorCsv(private val contexto: Context) {

    // Nombres de los archivos
    private val NOMBRE_ARCHIVO_METRICAS = "metricas_latencia.csv"
    private val NOMBRE_ARCHIVO_NODO = "datos_nodo.csv"

    /**
     * Registra una nueva fila en el archivo de métricas de latencia.
     * Formato: origen, destino, latencia_ruta, latencia_data, latencia_total
     */
    fun registrarMetricaLatencia(
        origen: String,
        destino: String,
        latenciaRuta: Long,
        latenciaData: Long,
        latenciaTotal: Long
    ) {
        val encabezado = "nodo_origen,nodo_destino,latencia_ruta_ms,latencia_data_ms,latencia_total_ms"
        val fila = "$origen,$destino,$latenciaRuta,$latenciaData,$latenciaTotal"
        escribirEnArchivo(NOMBRE_ARCHIVO_METRICAS, encabezado, fila)
    }

    /**
     * Registra los datos finales del nodo local al cerrar la sesión.
     * Adaptado al modelo NodoLocal (6 columnas principales).
     */
    fun registrarDatosNodoFinal(
        datosFila: String
    ) {
        // Ajustamos el encabezado para que coincida exactamente con NodoLocal.aFilaCsv()
        val encabezado = "id_nodo,rol,bateria_inicio,bateria_fin,inicio_sesion_ms,fin_sesion_ms"
        escribirEnArchivo(NOMBRE_ARCHIVO_NODO, encabezado, datosFila)
    }

    /**
     * Lógica interna para escribir en el almacenamiento del dispositivo.
     * Usa el modo 'append' para no borrar los registros anteriores.
     */
    private fun escribirEnArchivo(nombreArchivo: String, encabezado: String, contenido: String) {
        try {
            // Obtenemos la carpeta de documentos públicos del dispositivo
            val carpeta = contexto.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            val archivo = File(carpeta, nombreArchivo)

            val existeArchivo = archivo.exists()
            val escritor = FileWriter(archivo, true) // true = agregar al final (append)

            // Si el archivo es nuevo, escribimos primero el encabezado
            if (!existeArchivo) {
                escritor.append(encabezado).append("\n")
            }

            // Escribimos la nueva línea de datos
            escritor.append(contenido).append("\n")

            // Forzamos la escritura y cerramos el flujo
            escritor.flush()
            escritor.close()

        } catch (e: IOException) {
            e.printStackTrace() // En una PoC, imprimimos el error en consola
        }
    }
}
