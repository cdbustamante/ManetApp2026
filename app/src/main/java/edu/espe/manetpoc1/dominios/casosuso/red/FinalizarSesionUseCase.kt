package edu.espe.manetpoc1.dominios.casosuso.red

import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.contratos.RepositorioManet
import edu.espe.manetpoc1.dominios.motores.MotorRutas
import edu.espe.manetpoc1.dominios.motores.MotorUsuarios
import edu.espe.manetpoc1.dominios.motores.MotorVecinos

/**
 * Caso de Uso: Cierra servicios, limpia memoria y guarda métricas finales.
 */
class FinalizarSesionUseCase(
    private val repositorio: RepositorioManet,
    private val motorRutas: MotorRutas,
    private val motorUsuarios: MotorUsuarios,
    private val motorVecinos: MotorVecinos
    // Aquí inyectarías el repositorio del CSV más adelante
) {

    operator fun invoke(onCompletado: () -> Unit) {
        // 1. Obtener métricas finales (Batería, Tiempo)
        val bateriaFinal = 0 // TODO: Obtener del sensor de batería real
        val tiempoFinal = System.currentTimeMillis()

        // 2. Ordenar el volcado del CSV (Capa de Datos)
        // repositorioCsv.guardarYExportar(...)

        // 3. Detener sensores (BLE/WiFi)
        repositorio.detenerServicios()

        // 4. Limpiar motores (Encerrar estructuras de datos)
        motorRutas.limpiarTodo()
        motorUsuarios.limpiarTodo()
        motorVecinos.limpiarTodo()

        // 5. Resetear identidad
        ManejadorEstado.limpiarEstado()

        onCompletado()
    }
}