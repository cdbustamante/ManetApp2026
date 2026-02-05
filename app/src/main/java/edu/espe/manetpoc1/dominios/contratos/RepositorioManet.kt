package edu.espe.manetpoc1.dominios.contratos

/**
 * Define las operaciones de transporte físico de la red.
 * Implementado en la capa de Datos (RepositorioManetImpl).
 */
interface RepositorioManet {

    /**
     * Enciende los sensores (BLE y WiFi) y los pone en modo escucha.
     */
    fun iniciarServicios()

    /**
     * Apaga los sensores y libera los recursos de radio.
     */
    fun detenerServicios()

    /**
     * Envía un paquete de bytes a una dirección física específica.
     * @param destinoHardware La MAC (BLE) o IP (WiFi) del siguiente salto.
     * @param datos El paquete serializado en ByteArray.
     */
    fun enviarPaquete(destinoHardware: String, datos: ByteArray)
}