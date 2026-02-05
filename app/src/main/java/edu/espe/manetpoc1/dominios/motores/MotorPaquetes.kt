package edu.espe.manetpoc1.dominios.motores

import android.util.Log
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.modelos.*
import edu.espe.manetpoc1.dominios.casosuso.red.RegistrarMetricaPingUseCase
import kotlinx.coroutines.*
import java.util.UUID

/**
 * El Cerebro del protocolo AODV-Lite.
 * Procesa bytes entrantes, gestiona buffers y decide el siguiente salto.
 */
class MotorPaquetes(
    private val repositorio: RepositorioManet,
    private val motorRutas: MotorRutas,
    private val motorUsuarios: MotorUsuarios,
    private val motorVecinos: MotorVecinos,
    private val scope: CoroutineScope,
    private val registrarMetricaUseCase: RegistrarMetricaPingUseCase? = null
) {
    // MAPA DE PROMESAS: Aquí guardamos los pings que están "volando" esperando volver
    private val pingsActivos = mutableMapOf<String, CompletableDeferred<ResultadoPing>>()

    /**
     * Envía un ping y espera el ACK de forma asíncrona.
     */
    suspend fun enviarPing(idDestino: String): ResultadoPing {
        val miId = ManejadorEstado.obtenerIdCorto()
        val idPaquete = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<ResultadoPing>()
        
        pingsActivos[idPaquete] = deferred

        val dataPing = Paquete.crearPing(
            src = miId,
            dst = idDestino,
            ttl = 10,
            t0 = System.currentTimeMillis()
        ).copy(id = idPaquete)
        
        enviarHaciaRuta(dataPing)
        Log.d("MotorPaquetes", "Ping enviado a $idDestino con ID $idPaquete. Esperando ACK...")

        return try {
            withTimeout(5000) {
                deferred.await()
            }
        } catch (e: TimeoutCancellationException) {
            pingsActivos.remove(idPaquete)
            ResultadoPing(false, "Tiempo de espera agotado (Timeout)", 0, 0)
        }
    }

    /**
     * Punto de entrada principal para paquetes recibidos por BLE o WiFi.
     */
    fun procesarEntrada(bytes: ByteArray, hardwareAddr: String) {
        val paquete = Paquete.desdeBytes(bytes) ?: return
        val miId = ManejadorEstado.obtenerIdCorto()

        if (paquete.src == miId) return

        motorRutas.actualizarRuta(
            Ruta(
                destinoIdCorto = paquete.src,
                nextHopId = paquete.sender,
                hops = paquete.hops + 1,
                expiraMs = 0
            )
        )

        when (paquete.tipo) {
            TipoPaquete.ANN -> manejarAnn(paquete, hardwareAddr)
            TipoPaquete.RREQ -> manejarRreq(paquete)
            TipoPaquete.RREP -> manejarRrep(paquete)
            TipoPaquete.DATA -> manejarData(paquete)
            TipoPaquete.ACK -> manejarAck(paquete)
        }
    }

    private fun manejarAnn(paquete: Paquete, hardwareAddr: String) {
        val nuevoUsuario = Usuario.desdeAnn(paquete.payload, paquete.src, System.currentTimeMillis())
        nuevoUsuario?.let { motorUsuarios.registrarOActualizar(it) }

        // Aquí el Motor de Paquetes crea al Vecino con información completa
        val nuevoVecino = Vecino.crear(
            idNodo = paquete.payload,
            direccionHardware = hardwareAddr,
            tipo = if (hardwareAddr.contains(".")) TipoEnlace.WIFI else TipoEnlace.BLE,
            ahoraMs = System.currentTimeMillis()
        )
        motorVecinos.registrarOActualizarVecino(nuevoVecino)

        if (paquete.ttl > 1) {
            reenviarBroadcast(paquete)
        }
    }

    private fun manejarRreq(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        if (paquete.dst == miId) {
            val rrep = Paquete.crearRrep(miId, paquete.src, 10, paquete.t0, paquete.id)
            enviarHaciaRuta(rrep)
        } else if (paquete.ttl > 1) {
            reenviarBroadcast(paquete)
        }
    }

    private fun manejarRrep(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        if (paquete.dst == miId) {
            enviarHaciaRuta(Paquete.crearPing(miId, paquete.src, 10, System.currentTimeMillis()))
        } else {
            enviarHaciaRuta(paquete)
        }
    }

    private fun manejarData(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        motorRutas.buscarRuta(paquete.src)

        if (paquete.dst == miId) {
            val ack = Paquete.crearAck(miId, paquete.src, 10, paquete.t0, paquete.id)
            enviarHaciaRuta(ack)
        } else {
            enviarHaciaRuta(paquete)
        }
    }

    private fun manejarAck(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()

        if (paquete.dst == miId) {
            val idPingOriginal = paquete.refId ?: ""
            val promesa = pingsActivos.remove(idPingOriginal)
            
            if (promesa != null) {
                val ahora = System.currentTimeMillis()
                val latenciaTotal = ahora - paquete.t0
                
                // Registro de métrica para la tesis (CSV)
                registrarMetricaUseCase?.ejecutar(
                    origen = paquete.dst, // En el ACK, dst es el origen del ping
                    destino = paquete.src,
                    latenciaRuta = 0, // Simplificación
                    latenciaDatos = latenciaTotal
                )

                val resultado = ResultadoPing(true, null, 0, latenciaTotal)
                promesa.complete(resultado)
            }
        } else {
            enviarHaciaRuta(paquete)
        }
    }

    private fun enviarHaciaRuta(paquete: Paquete) {
        val ruta = motorRutas.buscarRuta(paquete.dst)
        if (ruta != null) {
            val nexthopHw = motorVecinos.obtenerDireccionHardware(ruta.nextHopId)
            if (nexthopHw != null) {
                paquete.sender = ManejadorEstado.obtenerIdCorto()
                repositorio.enviarPaquete(nexthopHw, paquete.reenviado(paquete.sender).aBytes())
            }
        }
    }

    private fun reenviarBroadcast(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        val listaVecinos = motorVecinos.vecinos.value

        listaVecinos.forEach { vecino ->
            if (vecino.idCorto != paquete.sender) {
                val pReenviado = paquete.reenviado(miId)
                repositorio.enviarPaquete(vecino.direccionHardware, pReenviado.aBytes())
            }
        }
    }
}
