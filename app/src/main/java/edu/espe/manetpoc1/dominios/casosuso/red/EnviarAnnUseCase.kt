package edu.espe.manetpoc1.dominios.casosuso.red

import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.dominios.motores.MotorVecinos
import edu.espe.manetpoc1.modelos.Paquete

/**
 * Caso de Uso: Difunde un paquete de anuncio (ANN) para descubrimiento de nodos.
 */
class EnviarAnnUseCase(
    private val repositorio: RepositorioManet,
    private val motorVecinos: MotorVecinos
) {

    operator fun invoke() {
        val nodo = ManejadorEstado.nodoLocal ?: return
        val miId = nodo.idCorto

        // El payload del ANN es el ID Largo (ej: C1_Juan_X9Z)
        val payloadIdNodo = nodo.idNodo

        // Crear paquete ANN
        val paqueteAnn = Paquete.crearAnn(
            src = miId,
            ttl = 5, // Salto máximo para anuncios
            t0 = System.currentTimeMillis(),
            payloadInfo = payloadIdNodo
        )

        // Flooding inicial a todos los vecinos físicos detectados
        val listaVecinos = motorVecinos.vecinos.value
        listaVecinos.forEach { vecino ->
            paqueteAnn.sender = miId
            repositorio.enviarPaquete(vecino.direccionHardware, paqueteAnn.aBytes())
        }
    }
}