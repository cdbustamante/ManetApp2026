package edu.espe.manetpoc1.modelos

/**
 * Representa al dispositivo actual y su estado para la Tesis.
 * Incluye datos de identidad (AODV) y métricas (CSV).
 */
data class NodoLocal(
    // DATOS CONFIGURADOS EN LA VISTA (LOGIN)
    var nombreVisible: String = "",    // Ej: "Cristian"
    var clusterId: Int = 1,            // 1 o 2 (Seleccionado en UI)
    var rol: RolNodo = RolNodo.MIEMBRO,

    // IDENTIFICADORES INTERNOS (Se autogeneran al iniciar)
    var token3: String = Utils.generarToken(3), // Ej: "4H5" (Para desempatar nombres iguales)
    var idNodo: String = "",       // ID Largo para UI: "C1_Cristian_4H5"
    var idCorto: String = "",      // ID Corto para Paquetes: "14H5" (Cluster + Token)

    // MÉTRICAS PARA EL CSV (TESIS)
    // Se llenan al iniciar y al cerrar sesión
    var bateriaInicio: Int = 0,
    var bateriaFin: Int = 0,
    var inicioSesionMs: Long = 0L,
    var finSesionMs: Long = 0L
) {

    /**
     * Llama a esto justo después de que el usuario pulse "Iniciar".
     * Construye los IDs basándose en el nombre y cluster elegidos.
     */
    fun inicializarIdentificadores() {
        // Validación de seguridad
        if (clusterId < 1) clusterId = 1

        // 1. Construcción ID Largo (Formato: C{Cluster}_{Nombre}_{Token})
        // Ej: C1_Cristian_4H5
        // Este ID es el que se guarda en el CSV para identificar al nodo.
        idNodo = "C${clusterId}_${nombreVisible}_${token3}"

        // 2. Construcción ID Corto (Formato: {Cluster}{Token})
        // Ej: 14H5
        // Este ID viaja en los encabezados AODV (src/dst) para ahorrar bytes.
        idCorto = "${clusterId}${token3}"
    }

    // Función auxiliar para exportar datos a CSV fácilmente luego
    fun aFilaCsv(): String {
        return "$idNodo,$rol,$bateriaInicio,$bateriaFin,$inicioSesionMs,$finSesionMs"
    }
}