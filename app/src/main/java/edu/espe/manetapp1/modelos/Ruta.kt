package edu.espe.manetapp1.modelos

data class Ruta(
    // CLAVE: El destino final (Cluster o Usuario)
    val idDestino: String,

    // DATOS DE ENLACE (Mutables porque AODV puede encontrar un mejor vecino)
    var idSiguienteSalto: String,
    val tipoTecnologia: Byte, // Constantes.TEC_BLE o Constantes.TEC_WIFI

    // MÉTRICAS AODV (Mutables para actualización)
    var numeroSaltos: Int,
    var numeroSecuencia: Int,
    var expiracion: Long, // Timestamp del sistema

    // ESTADO
    var esValida: Boolean = true
) {


    fun haExpirado(): Boolean {
        // Si la expiración es "Infinita", nunca ha expirado.
        if (expiracion == Long.MAX_VALUE) return false

        // Si no, miramos el reloj del sistema.
        return System.currentTimeMillis() > expiracion
    }

    fun actualizarMetricasWifi(nuevoSalto: String, saltos: Int, secuencia: Int, tiempoVidaExtra: Long) {
        // Actualizamos el vecino si cambió (camino más corto)
        this.idSiguienteSalto = nuevoSalto

        // Actualizamos métricas
        this.numeroSaltos = saltos
        this.numeroSecuencia = secuencia

        // "Renovamos el contrato": Tiempo actual + Tiempo de vida extra
        this.expiracion = System.currentTimeMillis() + tiempoVidaExtra

        // La marcamos como válida por si estaba marcada como rota
        this.esValida = true
    }

    /**
     * Marca la ruta como rota (RERR).
     * Se usa cuando el hardware avisa que el vecino se desconectó.
     */
    fun invalidar() {
        this.esValida = false
        // En AODV, a veces se incrementa la secuencia aquí (impar),
        // pero para tu tesis basta con marcarla inválida.
    }

    // ---------------------------------------------------------
    // FÁBRICAS INTELIGENTES (Tus reglas de negocio)
    // ---------------------------------------------------------
    companion object {

        /**
         * Crea una ruta BLE Local.
         * AUTOMÁTICAMENTE pone métricas fijas: 1 Salto, Sin Secuencia, Sin Expiración.
         */
        fun crearRutaBle(destino: String, macVecino: String): Ruta {
            return Ruta(
                idDestino = destino,
                idSiguienteSalto = macVecino,
                tipoTecnologia = Constantes.TEC_BLE,

                // REGLAS FIJAS BLE:
                numeroSaltos = 1,
                numeroSecuencia = 0, // No aplica
                expiracion = Long.MAX_VALUE // Infinito (solo muere si se desconecta)
            )
        }

        /**
         * Crea una ruta WiFi (AODV) Backbone.
         * OBLIGA a pasar las métricas calculadas por el algoritmo.
         */
        fun crearRutaWifi(
            destinoCluster: String,
            ipPuenteSiguiente: String,
            saltos: Int,
            secuencia: Int,
            tiempoVida: Long
        ): Ruta {
            return Ruta(
                idDestino = destinoCluster,
                idSiguienteSalto = ipPuenteSiguiente,
                tipoTecnologia = Constantes.TEC_WIFI,

                // REGLAS DINÁMICAS WIFI:
                numeroSaltos = saltos,
                numeroSecuencia = secuencia,
                expiracion = System.currentTimeMillis() + tiempoVida
            )
        }
    }
}