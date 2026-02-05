package edu.espe.manetpoc1.datos

import edu.espe.manetpoc1.datos.csv.GestorCsv
import edu.espe.manetpoc1.datos.utilitarios.GestorBateria
import edu.espe.manetpoc1.datos.utilitarios.GestorTiempo
import edu.espe.manetpoc1.dominios.contratos.RepositorioMetricas
import edu.espe.manetpoc1.dominios.ManejadorEstado

class RepositorioMetricasImpl(
    private val gestorCsv: GestorCsv,
    private val gestorBateria: GestorBateria
) : RepositorioMetricas {

    private var bateriaInicial: Int = 0

    override fun registrarInicioSesion(nombre: String, idCorto: String, bateriaInicial: Int) {
        this.bateriaInicial = bateriaInicial
        // Guardamos el nivel inicial para comparar al final
    }

    override fun registrarPing(idDestino: String, latenciaRuta: Long, latenciaDatos: Long, hops: Int) {
        val miId = ManejadorEstado.obtenerIdCorto()
        val total = latenciaRuta + latenciaDatos

        // Llamamos al gestor CSV que ya tienes para escribir la fila
        gestorCsv.registrarMetricaLatencia(
            origen = miId,
            destino = idDestino,
            latenciaRuta = latenciaRuta,
            latenciaData = latenciaDatos,
            latenciaTotal = total
        )
    }

    override fun guardarYExportar(bateriaFinal: Int, onResultado: (Boolean) -> Unit) {
        val nodo = ManejadorEstado.nodoLocal
        if (nodo != null) {
            // Actualizamos los campos finales en el modelo NodoLocal
            nodo.bateriaFin = bateriaFinal
            nodo.finSesionMs = GestorTiempo.obtenerTiempoActualMs()

            // Usamos tu función de GestorCsv para guardar la fila final del nodo
            gestorCsv.registrarDatosNodoFinal(nodo.aFilaCsv())
            onResultado(true)
        } else {
            onResultado(false)
        }
    }
}