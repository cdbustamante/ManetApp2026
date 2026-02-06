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
 * AHORA CON SEPARACIÓN ESTRICTA: ANN no afecta la tabla de rutas.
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
    
    // Cola para guardar paquetes DATA que esperan que se descubra una ruta
    private val paquetesPendientesDeRuta = ConcurrentHashMap<String, Paquete>()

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

            // 1. Verificar Ruta
            val ruta = motorRutas.buscarRuta(idDestino)

            if (ruta != null) {
                // CASO A: RUTA EXISTE
                Log.i("MotorPaquetes", "Ruta existente hacia $idDestino. Enviando DATA directo.")
                contexto.latenciaRuta = 0
                enviarDataPing(idDestino, contexto)
            } else {
                // CASO B: NO HAY RUTA -> INICIAR RREQ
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
                pingsEnVuelo.values.remove(contexto) 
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

        Log.d("MotorPaquetes", "Enviando DATA ID ${dataPing.id}. Esperando ACK...")
        enviarHaciaRuta(dataPing)
    }

    fun procesarEntrada(bytes: ByteArray, hardwareAddr: String) {
        scope.launch(Dispatchers.Default) {
            try {
                val paquete = Paquete.desdeBytes(bytes) ?: return@launch
                val miId = ManejadorEstado.obtenerIdCorto()
                if (paquete.src == miId) return@launch
                
                Log.v("MotorPaquetes", "[FLUJO 4] Rx: ${paquete.tipo} de ${paquete.sender}")

                // CORRECCIÓN CRÍTICA PARA TESIS:
                // Solo aprendemos rutas de paquetes de CONTROL AODV (RREQ, RREP, ACK) o DATOS.
                // El paquete ANN es de "Capa de Aplicación" y NO debe crear rutas AODV.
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
        Log.i("MotorPaquetes", "Procesando ANN de ${paquete.payload}")
        
        val esNuevo = motorUsuarios.obtenerIdLargo(paquete.src) == null
        val nuevoUsuario = Usuario.desdeAnn(paquete.payload, paquete.src, System.currentTimeMillis())
        nuevoUsuario?.let { motorUsuarios.registrarOActualizar(it) }

        // El ANN también sirve para descubrir vecinos FÍSICOS si no los teníamos
        // (Aunque idealmente el Handshake ya lo hizo)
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
            Log.i("MotorPaquetes", "Soy destino RREQ. Respondiendo RREP.")
            val rrep = Paquete.crearRrep(miId, paquete.src, 10, paquete.t0, paquete.id)
            enviarHaciaRuta(rrep)
        } else if (paquete.ttl > 1) {
            reenviarBroadcast(paquete)
        }
    }

    private fun manejarRrep(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        if (paquete.dst == miId) {
            Log.i("MotorPaquetes", "RREP Recibido. Ruta Establecida.")
            
            val contexto = pingsEnVuelo[paquete.src]
            if (contexto != null) {
                val ahora = System.currentTimeMillis()
                contexto.latenciaRuta = ahora - contexto.t0Ruta
                Log.i("MotorPaquetes", "Latencia Ruta: ${contexto.latenciaRuta}ms. Enviando DATA.")
                enviarDataPing(paquete.src, contexto)
            }
        } else {
            enviarHaciaRuta(paquete)
        }
    }

    private fun manejarData(paquete: Paquete) {
        val miId = ManejadorEstado.obtenerIdCorto()
        // Nota: DATA sí refresca rutas existentes (aprendizaje por tráfico)
        motorRutas.buscarRuta(paquete.src) 

        if (paquete.dst == miId) {
            Log.i("MotorPaquetes", "DATA recibido. Enviando ACK.")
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
                Log.i("MotorPaquetes", "ACK recibido. L.Ruta=${contexto.latenciaRuta}, L.Data=$latenciaData")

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
                // Si llegamos aquí con un DATA y no hay ruta, algo falló en la lógica previa
                // o la ruta expiró justo en este milisegundo.
                // Como ya manejamos el inicio de RREQ en enviarPing, aquí solo logueamos.
                Log.e("MotorPaquetes", "Error: Intentando enviar DATA a ${paquete.dst} sin ruta.")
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
