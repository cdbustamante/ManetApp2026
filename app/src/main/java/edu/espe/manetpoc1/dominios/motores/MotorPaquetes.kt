package edu.espe.manetpoc1.dominios.motores

import android.util.Log
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.modelos.*
import edu.espe.manetpoc1.dominios.casosuso.red.RegistrarMetricaPingUseCase
import kotlinx.coroutines.*
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * El Cerebro del protocolo AODV-Lite.
 */
class MotorPaquetes(
    private val repositorio: RepositorioManet,
    private val motorRutas: MotorRutas,
    private val motorUsuarios: MotorUsuarios,
    private val motorVecinos: MotorVecinos,
    private val scope: CoroutineScope,
    private val registrarMetricaUseCase: RegistrarMetricaPingUseCase? = null
) {
    private val pingsEnVuelo = ConcurrentHashMap<String, ContextoPing>()
    
    private data class ContextoPing(
        val promesa: CompletableDeferred<ResultadoPing>,
        var t0Ruta: Long = 0,    
        var latenciaRuta: Long = 0,
        var t0Data: Long = 0     
    )

    fun saludarNuevoVecino(macDireccion: String) {
        scope.launch(Dispatchers.IO) {
            delay(100) 
            val miId = ManejadorEstado.obtenerIdCorto()
            val miNombre = ManejadorEstado.nodoLocal?.idNodo ?: ""
            
            Log.i("MotorPaquetes", "[FLUJO 3] Nuevo vecino detectado ($macDireccion). Enviando saludo ANN.")

            val paqueteAnn = Paquete.crearAnn(
                src = miId,
                ttl = 2,
                t0 = System.currentTimeMillis(),
                payloadInfo = miNombre
            )
            paqueteAnn.sender = miId
            repositorio.enviarPaquete(macDireccion, paqueteAnn.aBytes())
        }
    }

    suspend fun enviarPing(idDestino: String): ResultadoPing {
        return withContext(Dispatchers.IO) {
            val deferred = CompletableDeferred<ResultadoPing>()
            val contexto = ContextoPing(deferred)

            val ruta = motorRutas.buscarRuta(idDestino)

            if (ruta != null) {
                Log.i("MotorPaquetes", "Ruta existente hacia $idDestino. Enviando DATA directo.")
                contexto.latenciaRuta = 0
                enviarDataPing(idDestino, contexto)
            } else {
                Log.i("MotorPaquetes", "No hay ruta hacia $idDestino. Iniciando RREQ.")
                contexto.t0Ruta = System.currentTimeMillis()
                pingsEnVuelo[idDestino] = contexto
                
                val rreq = Paquete.crearRreq(
                    src = ManejadorEstado.obtenerIdCorto(),
                    dst = idDestino,
                    ttl = 5,
                    t0 = contexto.t0Ruta
                )
                reenviarBroadcast(rreq)
            }

            try {
                withTimeout(15000) { 
                    deferred.await()
                }
            } catch (e: TimeoutCancellationException) {
                Log.w("MotorPaquetes", "Timeout global del Ping hacia $idDestino")
                pingsEnVuelo.remove(idDestino)
                
                // CORRECCIÓN: Registrar fallo en MotorUsuarios si hay timeout
                motorUsuarios.registrarFalloPing(idDestino)
                
                ResultadoPing(false, "Tiempo de espera agotado", 0, 0)
            }
        }
    }

    private fun enviarDataPing(idDestino: String, contexto: ContextoPing) {
        val miId = ManejadorEstado.obtenerIdCorto()
        val t0Data = System.currentTimeMillis()
        contexto.t0Data = t0Data

        val dataPing = Paquete.crearPing(
            src = miId,
            dst = idDestino,
            ttl = 10,
            t0 = t0Data
        )

        pingsEnVuelo.remove(idDestino) 
        pingsEnVuelo[dataPing.id] = contexto

        enviarHaciaRuta(dataPing)
    }

    fun procesarEntrada(bytes: ByteArray, hardwareAddr: String) {
        scope.launch(Dispatchers.Default) {
            try {
                val paquete = Paquete.desdeBytes(bytes) ?: return@launch
                val miId = ManejadorEstado.obtenerIdCorto()
                if (paquete.src == miId) return@launch
                
                if (paquete.tipo != TipoPaquete.ANN) {
                    motorRutas.actualizarRuta(
                        Ruta(
                            destinoIdCorto = paquete.src,
                            nextHopId = paquete.sender,
                            hops = paquete.hops + 1,
                            expiraMs = 0
                        )
                    )
                }

                when (paquete.tipo) {
                    TipoPaquete.ANN -> manejarAnn(paquete, hardwareAddr)
                    TipoPaquete.RREQ -> manejarRreq(paquete)
                    TipoPaquete.RREP -> manejarRrep(paquete)
                    TipoPaquete.DATA -> manejarData(paquete)
                    TipoPaquete.ACK -> manejarAck(paquete)
                }
            } catch (e: Exception) {
                Log.e("MotorPaquetes", "Error procesando", e)
            }
        }
    }

    private fun manejarAnn(paquete: Paquete, hardwareAddr: String) {
        val esNuevo = motorUsuarios.obtenerIdLargo(paquete.src) == null
        val nuevoUsuario = Usuario.desdeAnn(paquete.payload, paquete.src, System.currentTimeMillis())
        nuevoUsuario?.let { motorUsuarios.registrarOActualizar(it) }

        val nuevoVecino = Vecino.crear(
            idNodo = paquete.payload,
            direccionHardware = hardwareAddr,
            tipo = if (hardwareAddr.contains(".")) TipoEnlace.WIFI else TipoEnlace.BLE,
            ahoraMs = System.currentTimeMillis()
        )
        motorVecinos.registrarOActualizarVecino(nuevoVecino)

        if (esNuevo) saludarNuevoVecino(hardwareAddr) 
        if (paquete.ttl > 1) reenviarBroadcast(paquete)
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
            val contexto = pingsEnVuelo[paquete.src]
            if (contexto != null) {
                val ahora = System.currentTimeMillis()
                contexto.latenciaRuta = ahora - contexto.t0Ruta
                enviarDataPing(paquete.src, contexto)
            }
        } else {
            enviarHaciaRuta(paquete)
        }
    }

    private fun manejarData(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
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
            val idDataOriginal = paquete.refId ?: ""
            val contexto = pingsEnVuelo.remove(idDataOriginal)
            
            if (contexto != null) {
                val ahora = System.currentTimeMillis()
                val latenciaData = ahora - contexto.t0Data

                registrarMetricaUseCase?.ejecutar(
                    origen = paquete.dst,
                    destino = paquete.src,
                    latenciaRuta = contexto.latenciaRuta,
                    latenciaDatos = latenciaData
                )

                val resultado = ResultadoPing(true, null, contexto.latenciaRuta, latenciaData)
                contexto.promesa.complete(resultado)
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
        } else {
            if (paquete.tipo == TipoPaquete.DATA) {
                Log.e("MotorPaquetes", "Error: No hay ruta para DATA.")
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
