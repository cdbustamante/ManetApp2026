package edu.espe.manetapp1.dominio

import android.os.Environment
import android.util.Log
import edu.espe.manetapp1.modelos.RegistroMetrica
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue

object GestorMetricas {

    private val logBateria = ConcurrentLinkedQueue<RegistroMetrica>()
    private val logUsuarios = ConcurrentLinkedQueue<RegistroMetrica>()
    private val logTrafico = ConcurrentLinkedQueue<RegistroMetrica>()
    private val cronometroRreq = HashMap<String, Long>()

    // --- MÉTODOS DE CAPTURA ---

    fun registrarBateria(nivel: Int) {
        logBateria.add(RegistroMetrica(System.currentTimeMillis(), "BATERIA", valorNumerico = nivel.toDouble()))
    }

    // AQUÍ ESTÁ LA FUNCIÓN QUE TE FALTABA
    fun registrarVecinos(total: Int) {
        logUsuarios.add(RegistroMetrica(System.currentTimeMillis(), "USUARIOS", valorNumerico = total.toDouble()))
    }

    fun registrarEventoTrafico(tipo: String, origen: String, destino: String, estado: String, latencia: Long = 0) {
        logTrafico.add(RegistroMetrica(
            System.currentTimeMillis(), "TRAFICO",
            latencia.toDouble(), origen, destino, tipo, estado
        ))
    }

    // --- AODV RTT ---
    fun iniciarCronometroAODV(clusterDestino: String) {
        cronometroRreq[clusterDestino] = System.currentTimeMillis()
        registrarEventoTrafico("RREQ", "YO", clusterDestino, "ENVIADO")
    }

    fun finalizarCronometroAODV(clusterDestino: String) {
        val inicio = cronometroRreq.remove(clusterDestino)
        if (inicio != null) {
            val rtt = System.currentTimeMillis() - inicio
            registrarEventoTrafico("RREP", "RED", "YO", "EXITO", latencia = rtt)
            Log.i("Metricas", "Latencia AODV: ${rtt}ms")
        }
    }

    // --- EXPORTAR ---
    fun guardarArchivos() {
        val fecha = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val path = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

        guardarArchivo(File(path, "Manet_Bateria_$fecha.csv"), "TIMESTAMP,NIVEL\n", logBateria)
        guardarArchivo(File(path, "Manet_Usuarios_$fecha.csv"), "TIMESTAMP,TOTAL\n", logUsuarios)
        guardarArchivo(File(path, "Manet_Trafico_$fecha.csv"), "TIMESTAMP,TIPO,ORIGEN,DESTINO,LATENCIA_MS,ESTADO\n", logTrafico)

        Log.d("Metricas", "Logs exportados")
        logBateria.clear(); logUsuarios.clear(); logTrafico.clear()
    }

    private fun guardarArchivo(archivo: File, header: String, lista: ConcurrentLinkedQueue<RegistroMetrica>) {
        if (lista.isEmpty()) return
        try {
            FileOutputStream(archivo).use { out ->
                out.write(header.toByteArray())
                for (reg in lista) out.write(reg.aLineaCsv().toByteArray())
            }
        } catch (e: Exception) { Log.e("Metricas", "Error guardando CSV: ${e.message}") }
    }
}