package edu.espe.manetpoc1.modelos

/**
 * Representa a un Nodo Remoto descubierto en la red.
 * Se llena principalmente al recibir paquetes tipo ANN (Anuncios).
 */
data class Usuario(
    val idNodo: String,        // ID Largo único (Ej: C1_Juan_X9Z) -> Clave primaria UI
    val idCorto: String,       // ID Corto (Ej: 1X9Z) -> Clave para Enrutamiento AODV
    val nombreVisible: String, // Ej: Juan
    val clusterId: Int,        // Ej: 1
    val token3: String,        // Ej: X9Z
    var ultimaVezMs: Long      // Timestamp de la última vez que supimos de él
) {

    // Lógica de negocio: ¿Este usuario sigue en la red o se fue?
    fun estaActivo(ahoraMs: Long, ventanaTiempoMs: Long): Boolean {
        return (ahoraMs - ultimaVezMs) <= ventanaTiempoMs
    }

    companion object {

        /**
         * FACTORY PRINCIPAL: Crea un Usuario a partir del Payload de un ANN.
         * * Lógica:
         * 1. El paquete ANN trae en el payload el ID Largo: "C1_Cristian_4H5"
         * 2. Descomponemos esa cadena para llenar el objeto.
         * 3. El idCorto viene en el encabezado del paquete (src), pero también lo podemos deducir.
         */
        fun desdeAnn(payloadIdNodo: String, srcIdCorto: String, ahoraMs: Long): Usuario? {
            return try {
                // Formato esperado: C1_Cristian_4H5
                val partes = payloadIdNodo.split("_")

                // Si la trama está incompleta, devolvemos null para no ensuciar la lista
                if (partes.size < 3) return null

                val parteCluster = partes[0] // "C1"
                val nombre = partes[1]       // "Cristian"
                val token = partes[2]        // "4H5"

                // Limpieza del Cluster ID ("C1" -> 1)
                val clusterNum = parteCluster.replace("C", "").toIntOrNull() ?: 1

                Usuario(
                    idNodo = payloadIdNodo,
                    idCorto = srcIdCorto, // Usamos el que viene en el paquete AODV
                    nombreVisible = nombre,
                    clusterId = clusterNum,
                    token3 = token,
                    ultimaVezMs = ahoraMs
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null // Protección contra crashes si llega basura
            }
        }

        // Constructor manual por si necesitas inyectar usuarios falsos (Testing)
        fun crearManual(idNodo: String, idCorto: String, nombre: String, cluster: Int): Usuario {
            return Usuario(idNodo, idCorto, nombre, cluster, "000", System.currentTimeMillis())
        }
    }
}