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

    // --- NUEVO: Generación Dinámica de UUIDs por Cluster ---
    // Cambia el segmento "110X" del UUID base para diferenciar canales.
    // Cluster 1 -> 00001101...
    // Cluster 2 -> 00001102...
    fun generarUuidServicio(clusterId: Int): UUID {
        val idSeguro = if (clusterId < 1) 1 else clusterId
        val hexCluster = idSeguro.toString() // Simple para 1 dígito (1..9)
        // Base Bluetooth SIG pero modificada en el tercer bloque
        return UUID.fromString("0000110${hexCluster}-0000-1000-8000-00805F9B34FB")
    }

    // Usamos el mismo patrón para la Característica, aunque podría ser estática.
    fun generarUuidCaracteristica(clusterId: Int): UUID {
        val idSeguro = if (clusterId < 1) 1 else clusterId
        val hexCluster = idSeguro.toString()
        return UUID.fromString("0000111${hexCluster}-0000-1000-8000-00805F9B34FB")
    }
}
