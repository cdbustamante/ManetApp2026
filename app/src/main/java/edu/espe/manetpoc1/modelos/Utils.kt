package edu.espe.manetpoc1.modelos

import java.util.UUID

// Enum para los Roles (Jerarquía de la Tesis)
enum class RolNodo { MIEMBRO, JEFE, PUENTE }

// OBJETO UTILITARIO: Matemáticas y Compresión
object Utils {
    private const val ALFABETO = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"

    // Genera token aleatorio (Ej: "4H5")
    fun generarToken(longitud: Int = 3): String {
        return buildString(longitud) {
            repeat(longitud) { append(ALFABETO.random()) }
        }
    }

    // Convierte números (Long/Int) a Base36 para ahorrar bytes en el paquete
    fun aBase36(valor: Long): String {
        var v = valor
        if (v <= 0L) return "0" // Manejo seguro de 0 o negativos
        val sb = StringBuilder()
        while (v > 0) {
            sb.append(ALFABETO[(v % 36).toInt()])
            v /= 36
        }
        return sb.reverse().toString()
    }

    // Convierte Base36 de vuelta a número
    fun desdeBase36(cadena: String): Long {
        var resultado = 0L
        val limpia = cadena.uppercase().trim()
        for (c in limpia) {
            val index = ALFABETO.indexOf(c)
            if (index != -1) {
                resultado = resultado * 36 + index
            }
        }
        return resultado
    }

    // Helper para generar IDs únicos cortos (4 chars)
    fun uuidCorto(): String = UUID.randomUUID().toString().substring(0, 4).uppercase()
}