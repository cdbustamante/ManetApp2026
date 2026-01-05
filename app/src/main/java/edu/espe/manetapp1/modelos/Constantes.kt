package edu.espe.manetapp1.modelos

object Constantes {
    // --- ROLES DE JERARQUÍA ---
    const val ROL_AISLADO: Byte = 0
    const val ROL_MIEMBRO: Byte = 1
    const val ROL_JEFE: Byte = 2
    const val ROL_PUENTE: Byte = 3

    // --- TECNOLOGÍA DE TRANSPORTE ---
    const val TEC_BLE: Byte = 0      // Local
    const val TEC_WIFI: Byte = 1     // Backbone

    // --- TIPOS DE PAQUETE (EL CEREBRO DE TU PREGUNTA) ---
    // AODV (Control - No se ve en el Chat)
    const val TIPO_RREQ: Byte = 1        // Busco ruta
    const val TIPO_RREP: Byte = 2        // Encontré ruta
    const val TIPO_RERR: Byte = 3        // Ruta rota

    // APLICACIÓN (Datos - Se ve en el Chat/UI)
    const val TIPO_MENSAJE: Byte = 4     // Texto del usuario
    const val TIPO_DIRECTORIO: Byte = 5  // Lista de usuarios (JSON)
    const val TIPO_ACK: Byte = 6         // Confirmación de entrega

    // UUID FIJO PARA TU TESIS
    const val SERVICE_UUID = "0000180D-0000-1000-8000-00805F9B34FB"
}