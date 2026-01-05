package edu.espe.manetapp1.modelos
import java.util.UUID
data class Nodo(
    // inmutables
    val nombreUsuario: String,
    val idCluster: String,
    val tokenUnico: String,

    // mutables
    var direccionMac: String,
    var rol: Byte = Constantes.ROL_AISLADO,
    var nivelBateria: Int = 0
) {

    //identificación lógica
    val idLogico: String
        get() = "${idCluster}_${nombreUsuario}_${tokenUnico}"

    fun actualizarMac(nuevaMac: String) {
        if (nuevaMac.isNotEmpty() && nuevaMac != direccionMac) {
            this.direccionMac = nuevaMac
        }
    }

    fun actualizarBateria(nuevoNivel: Int) {
        if (nuevoNivel in 0..100) {
            this.nivelBateria = nuevoNivel
        }
    }

    fun cambiarRol(nuevoRol: Byte) {
        if (nuevoRol == Constantes.ROL_AISLADO ||
            nuevoRol == Constantes.ROL_MIEMBRO ||
            nuevoRol == Constantes.ROL_JEFE ||
            nuevoRol == Constantes.ROL_PUENTE) {
            this.rol = nuevoRol
        }
    }

    // Metodo factory
    companion object {
        fun crear(nombre: String, cluster: String, macInicial: String, bateriaInicial: Int): Nodo {
            // Genera un token hexadecimal de 3 caracteres (0 a FFF -> 4096 comb.)
            val tokenGenerado = UUID.randomUUID().toString().substring(0, 3).uppercase()
            return Nodo(
                nombreUsuario = nombre,
                idCluster = cluster,
                tokenUnico = tokenGenerado,
                direccionMac = macInicial,
                nivelBateria = bateriaInicial
            )
        }
    }
}