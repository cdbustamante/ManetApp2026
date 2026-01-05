package edu.espe.manetapp1.datos

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.*
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import edu.espe.manetapp1.dominio.GestorTopologia
import edu.espe.manetapp1.modelos.Constantes
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.random.Random

/**
 * GESTOR BLUETOOTH LOW ENERGY (Hardware)
 * Versión Tesis Corregida: Control de concurrencia y limpieza de memoria.
 */
@SuppressLint("MissingPermission")
class GestorBle(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter = bluetoothManager.adapter

    // --- COMPONENTES BLE ---
    private var advertiser: BluetoothLeAdvertiser? = null
    private var scanner: BluetoothLeScanner? = null
    private var gattServer: BluetoothGattServer? = null

    // --- ESTADO Y SEMÁFOROS (CORRECCIÓN CRÍTICA) ---
    private val clientesConectados = mutableListOf<BluetoothDevice>()
    private var gattJefe: BluetoothGatt? = null
    private var soyJefe = false

    // VARIABLE NUEVA: Evita que el timeout se ejecute si ya te conectaste a alguien
    private var rolAsignado = false

    // --- FRAGMENTACIÓN SEGURA (MULTI-DEVICE) ---
    private val buffersRecepcion = ConcurrentHashMap<String, ByteArrayOutputStream>()
    private val DELIMITADOR_FIN: Byte = 0x03

    // Canal hacia el Repositorio
    private val _flujoDatos = MutableSharedFlow<ByteArray>()
    val flujoDatos = _flujoDatos.asSharedFlow()

    // CONSTANTES
    // Asegúrate de que Constantes.SERVICE_UUID sea exactamente igual en todos los dispositivos
    private val SERVICE_UUID = UUID.fromString(Constantes.SERVICE_UUID)
    private val CHAR_UUID = UUID.fromString("00002A37-0000-1000-8000-00805F9B34FB")
    private val MAX_CONEXIONES = 7

    // ----------------------------------------------------------------
    // 0. LIMPIEZA Y NEGOCIACIÓN (CORREGIDO)
    // ----------------------------------------------------------------

    // LLAMA A ESTO DESDE TU REPOSITORIO O ACTIVITY AL INICIAR
    fun resetearEstado() {
        Log.d("GestorBle", "🧹 Limpiando memoria y estados previos...")
        detenerTodo()
        rolAsignado = false
        soyJefe = false
        clientesConectados.clear()
        buffersRecepcion.clear()
    }

    fun iniciarAutonegociacion() {
        if (adapter == null || !adapter.isEnabled) return

        // CORRECCIÓN: Si ya tengo rol, no hago nada.
        if (rolAsignado) return

        Log.i("GestorBle", "Iniciando negociacion de rol...")

        // Reportamos estado inicial
        GestorTopologia.reportarEstadoBle(soyJefe = false, conectadoAJefe = false)

        iniciarEscaneoBuscaJefes()

        val tiempoEspera = Random.nextLong(3000, 6000)

        CoroutineScope(Dispatchers.Main).launch {
            delay(tiempoEspera)
            // CORRECCIÓN: Doble chequeo. Si en estos 5 seg me conecté, NO me hago jefe.
            if (gattJefe == null && !rolAsignado) {
                Log.i("GestorBle", "Timeout. Me convierto en JEFE.")
                detenerEscaneo()
                iniciarComoJefe()
            }
        }
    }

    // ----------------------------------------------------------------
    // 1. ROL DE JEFE
    // ----------------------------------------------------------------

    fun iniciarComoJefe() {
        if (rolAsignado) return // Protección extra

        rolAsignado = true // Bloqueamos para no ser cliente
        soyJefe = true
        iniciarGattServer()

        advertiser = adapter.bluetoothLeAdvertiser
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false) // Dejar false para ahorrar bytes
            .setIncludeTxPowerLevel(false)
            .build()

        val scanResponse = AdvertiseData.Builder()
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        // CORRECCIÓN: Detener anuncio previo antes de iniciar (Matar el Error 3)
        try {
            advertiser?.stopAdvertising(advertiseCallback)
        } catch (e: Exception) { Log.w("GestorBle", "No había anuncio previo") }

        Log.d("GestorBle", "Solicitando inicio de anuncio...")
        advertiser?.startAdvertising(settings, data, scanResponse, advertiseCallback)

        // IMPORTANTE: Reportar a Topología para que la UI se pinte
        GestorTopologia.reportarEstadoBle(soyJefe = true, conectadoAJefe = false)
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartFailure(errorCode: Int) {
            // Si sale error 3, es que no se limpió bien, pero intentaremos seguir
            Log.e("GestorBle", "Error Adv: $errorCode")
        }
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            Log.d("GestorBle", "Adv OK: Soy visible.")
        }
    }

    private fun verificarAforo() {
        if (clientesConectados.size >= MAX_CONEXIONES) {
            Log.w("GestorBle", "Aforo lleno. Pausando anuncios.")
            advertiser?.stopAdvertising(advertiseCallback)
        }
    }

    // ----------------------------------------------------------------
    // 2. ROL DE MIEMBRO
    // ----------------------------------------------------------------

    fun iniciarEscaneoBuscaJefes() {
        scanner = adapter.bluetoothLeScanner

        // CORRECCIÓN: Filtros NULOS temporalmente para que el Huawei vea TODO
        // Si pones el filtro estricto y el paquete del Samsung varía un bit, no se ven.
        // val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE_UUID)).build()
        val filters: List<ScanFilter>? = null

        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()

        scanner?.startScan(filters, settings, scanCallback)
        Log.d("GestorBle", "Buscando Jefes (Modo Abierto)...")
    }

    fun detenerEscaneo() {
        try {
            scanner?.stopScan(scanCallback)
        } catch (e: Exception) { }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult?) {
            if (rolAsignado) return // Si ya tengo rol, ignoro otros jefes

            val dispositivo = result?.device ?: return
            val nombre = result.scanRecord?.deviceName ?: ""
            // Verificamos UUID manualmente ya que quitamos el filtro estricto
            val tieneUuid = result.scanRecord?.serviceUuids?.contains(ParcelUuid(SERVICE_UUID)) == true

            // Condición: Que tenga el UUID O que el nombre parezca correcto (por seguridad)
            if (tieneUuid) {
                Log.i("GestorBle", "¡Jefe encontrado!: ${dispositivo.address}")

                rolAsignado = true // Bloqueo para no convertirme en jefe yo mismo
                detenerEscaneo()

                gattJefe = dispositivo.connectGatt(context, false, gattClientCallback)
            }
        }
    }

    private val gattClientCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.i("GestorBle", "✅ Conectado al Cluster Jefe")
                gatt?.discoverServices()

                // Confirmamos el rol
                rolAsignado = true
                GestorTopologia.reportarEstadoBle(soyJefe = false, conectadoAJefe = true)

            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w("GestorBle", "❌ Desconectado del Jefe")
                gattJefe = null
                rolAsignado = false // Libero el rol para volver a negociar

                GestorTopologia.reportarEstadoBle(soyJefe = false, conectadoAJefe = false)
                // Reiniciar el ciclo
                iniciarAutonegociacion()
            }
        }

        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            super.onCharacteristicChanged(gatt, characteristic)
            val direccionEmisor = gatt.device.address
            procesarFragmentoEntrante(characteristic.value, direccionEmisor)
        }
    }

    // ----------------------------------------------------------------
    // 3. ENVÍO (MANTUVE TU LÓGICA, ESTÁ BIEN)
    // ----------------------------------------------------------------

    fun enviarDatos(bytes: ByteArray, macDestino: String?) {
        val datosConFin = bytes + DELIMITADOR_FIN
        val chunks = datosConFin.toList().chunked(20)

        CoroutineScope(Dispatchers.IO).launch {
            chunks.forEach { chunk ->
                val fragmento = chunk.toByteArray()
                if (soyJefe) {
                    clientesConectados.forEach { cliente ->
                        // Si macDestino es null es Broadcast, si no, filtramos
                        if (macDestino == null || cliente.address == macDestino) {
                            notificarCliente(cliente, fragmento)
                        }
                    }
                } else {
                    gattJefe?.services?.find { it.uuid == SERVICE_UUID }
                        ?.getCharacteristic(CHAR_UUID)?.let { charac ->
                            charac.value = fragmento
                            charac.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                            gattJefe?.writeCharacteristic(charac)
                        }
                }
                delay(45) // Pequeño delay para no saturar el buffer
            }
        }
    }

    private fun notificarCliente(device: BluetoothDevice, data: ByteArray) {
        val charac = gattServer?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID) ?: return
        charac.value = data
        gattServer?.notifyCharacteristicChanged(device, charac, false)
    }

    // ----------------------------------------------------------------
    // 4. RECEPCIÓN SEGURA
    // ----------------------------------------------------------------

    private fun procesarFragmentoEntrante(fragmento: ByteArray, direccionEmisor: String) {
        val buffer = buffersRecepcion.getOrPut(direccionEmisor) { ByteArrayOutputStream() }

        for (byte in fragmento) {
            if (byte == DELIMITADOR_FIN) {
                val completo = buffer.toByteArray()
                buffer.reset()

                CoroutineScope(Dispatchers.Default).launch {
                    _flujoDatos.emit(completo)
                }
                Log.d("GestorBle", "Mensaje recibido de $direccionEmisor: ${completo.size} bytes")
            } else {
                buffer.write(byte.toInt())
            }
        }
    }

    private fun iniciarGattServer() {
        val gattServerCallback = object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    clientesConectados.add(device)
                    Log.i("GestorBle", "Cliente conectado: ${device.address}")
                    verificarAforo()
                    // Reafirmamos que somos jefe
                    GestorTopologia.reportarEstadoBle(soyJefe = true, conectadoAJefe = false)
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    clientesConectados.remove(device)
                    buffersRecepcion.remove(device.address)
                    verificarAforo()
                }
            }

            override fun onCharacteristicWriteRequest(
                device: BluetoothDevice?, requestId: Int, characteristic: BluetoothGattCharacteristic?,
                preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray?
            ) {
                super.onCharacteristicWriteRequest(device, requestId, characteristic, preparedWrite, responseNeeded, offset, value)
                device?.let {
                    procesarFragmentoEntrante(value ?: ByteArray(0), it.address)
                }
                if (responseNeeded) {
                    gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                }
            }
        }

        gattServer = bluetoothManager.openGattServer(context, gattServerCallback)
        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
        val characteristic = BluetoothGattCharacteristic(CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_READ or BluetoothGattCharacteristic.PERMISSION_WRITE)
        service.addCharacteristic(characteristic)
        gattServer?.addService(service)
    }

    fun detenerTodo() {
        Log.d("GestorBle", "Deteniendo todos los servicios BLE.")
        try {
            advertiser?.stopAdvertising(advertiseCallback)
            scanner?.stopScan(scanCallback)
            gattServer?.close()
            gattJefe?.close()
        } catch (e: Exception) {
            Log.e("GestorBle", "Error al detener: ${e.message}")
        }

        GestorTopologia.reportarEstadoBle(soyJefe = false, conectadoAJefe = false)
        buffersRecepcion.clear()
        clientesConectados.clear()
        gattJefe = null
        gattServer = null
    }
}