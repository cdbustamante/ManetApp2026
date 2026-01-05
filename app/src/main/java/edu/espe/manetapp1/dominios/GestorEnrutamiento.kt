package edu.espe.manetapp1.dominio

import android.util.Log
import edu.espe.manetapp1.modelos.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.Collections

class GestorEnrutamiento(private val repositorio: IRepositorioRed) {

    // Canal hacia el Chat
    private val _mensajesParaMi = MutableSharedFlow<Paquete>()
    val mensajesParaMi = _mensajesParaMi.asSharedFlow()

    // CACHÉ ANTI-BROADCAST STORM
    private val cachePaquetesProcesados = Collections.synchronizedSet(HashSet<String>())

    suspend fun procesarPaquete(paquete: Paquete) {
        // 1. FILTRO DE DUPLICADOS
        if (cachePaquetesProcesados.contains(paquete.idUnico)) return
        cachePaquetesProcesados.add(paquete.idUnico)
        if (cachePaquetesProcesados.size > 1000) cachePaquetesProcesados.clear()

        val soyYo = GestorTopologia.miNodo.value ?: return

        // 2. ¿ES PARA MÍ?
        if (paquete.idDestino == soyYo.idLogico || paquete.idDestino == "BROADCAST") {
            GestorMetricas.registrarEventoTrafico("PAQUETE_ENTRANTE", paquete.idOrigen, "YO", "RECIBIDO")

            if (paquete.tipo == Constantes.TIPO_RREP) {
                procesarRREP(paquete)
            } else if (paquete.tipo == Constantes.TIPO_RREQ && paquete.contenido == soyYo.idCluster) {
                enviarRREP(paquete)
            } else {
                _mensajesParaMi.emit(paquete)
            }

            if (paquete.idDestino != "BROADCAST") return
        }

        // 3. TTL
        if (paquete.saltos > 10) return

        // 4. REENVÍO
        paquete.saltos++
        val clusterDestino = try { paquete.idDestino.split("_")[0] } catch (e: Exception) { "?" }

        if (clusterDestino == soyYo.idCluster) {
            // INTRA-CLUSTER (BLE)
            repositorio.enviarPaquete(paquete, Ruta.crearRutaBle(paquete.idDestino, paquete.idDestino))
        } else {
            // INTER-CLUSTER (WiFi)
            val ruta = GestorTopologia.obtenerRutaHacia(clusterDestino)

            if (ruta != null && !ruta.haExpirado()) {
                // --- RENOVACIÓN DE RUTA ---
                GestorTopologia.refrescarRuta(clusterDestino)
                repositorio.enviarPaquete(paquete, ruta)
            } else {
                iniciarDescubrimientoRuta(clusterDestino, soyYo.idLogico)
            }
        }
    }

    // --- AODV AUXILIARES ---
    private suspend fun iniciarDescubrimientoRuta(cluster: String, miId: String) {
        Log.w("AODV", "Iniciando RREQ para $cluster")
        GestorMetricas.iniciarCronometroAODV(cluster)

        val rreq = Paquete.crear(Constantes.TIPO_RREQ, miId, "BROADCAST", cluster)
        val rutaBroadcast = Ruta.crearRutaWifi("BROADCAST", "255.255.255.255", 0, 0, 1000)
        repositorio.enviarPaquete(rreq, rutaBroadcast)
    }

    private suspend fun enviarRREP(paqueteRREQ: Paquete) {
        val rrep = Paquete.crear(Constantes.TIPO_RREP, GestorTopologia.miNodo.value!!.idLogico, paqueteRREQ.idOrigen, "Ruta Encontrada")
        procesarPaquete(rrep)
    }

    private fun procesarRREP(paquete: Paquete) {
        val clusterOrigen = paquete.idOrigen.split("_")[0]
        GestorMetricas.finalizarCronometroAODV(clusterOrigen)
    }

    // --- MANTENIMIENTO ---
    suspend fun iniciarLimpiezaRutas() {
        while (true) {
            delay(5000)
            val iter = GestorTopologia.tablaDeRutas.iterator()
            while (iter.hasNext()) {
                val entry = iter.next()
                if (entry.value.tipoTecnologia == Constantes.TEC_WIFI && entry.value.haExpirado()) {
                    iter.remove()
                    Log.d("AODV", "🗑️ Ruta expirada eliminada: ${entry.key}")
                }
            }
        }
    }
}