package edu.espe.manetapp1.dominio

import edu.espe.manetapp1.modelos.Nodo
import edu.espe.manetapp1.modelos.Paquete
import edu.espe.manetapp1.modelos.Ruta
import kotlinx.coroutines.flow.Flow

interface IRepositorioRed {
    // Ciclo de Vida
    fun inicializar()
    fun detener()

    // Descubrimiento
    fun iniciarEscaneo()
    fun detenerEscaneo()
    fun obtenerVecinos(): Flow<List<Nodo>>

    // Transporte
    suspend fun enviarPaquete(paquete: Paquete, ruta: Ruta)
    fun obtenerPaquetesEntrantes(): Flow<Paquete>
}