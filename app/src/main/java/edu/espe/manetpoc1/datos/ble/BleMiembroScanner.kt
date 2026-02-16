package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import edu.espe.manetpoc1.modelos.Utils
import kotlinx.coroutines.*
import java.util.UUID
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

@SuppressLint("MissingPermission")
class BleMiembroScanner(
    private val context: Context,
    private val idCluster: Int,
    private val alRecibirDatos: (ByteArray, String) -> Unit,
    private val alConectarConJefe: (String) -> Unit
) {

    private val adapter: BluetoothAdapter?
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val scanner
        get() = adapter?.bluetoothLeScanner

    private var gattJefe: BluetoothGatt? = null

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // UUIDs Dinámicos por Cluster
    private val SERVICE_UUID: UUID = Utils.generarUuidServicio(idCluster)
    private val CHAR_UUID: UUID = Utils.generarUuidCaracteristica(idCluster)
    private val CCC_DESCRIPTOR_UUID =
        UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // ---- Estado fino BLE ----
    private var caracteristica: BluetoothGattCharacteristic? = null
    private val escribiendo = AtomicBoolean(false)
    private val colaEnvio = ConcurrentLinkedQueue<ByteArray>()

    fun iniciarEscaneo() {
        val leScanner = scanner
        if (leScanner == null) {
            Log.e("BleMiembro", "BluetoothLeScanner no disponible.")
            return
        }
        Log.d("BleMiembro", "Iniciando escaneo BLE para Cluster $idCluster (buscando $SERVICE_UUID)...")
        
        // FILTRO DE HARDWARE: Solo notifica si encuentra el UUID de MI CLUSTER
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()
            
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY) // Búsqueda agresiva
            .build()

        leScanner.startScan(listOf(filter), settings, scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            // Gracias al filtro, si entra aquí YA ES SEGURO que es mi Jefe
            Log.i("BleMiembro", "¡Jefe de Cluster $idCluster encontrado!: ${result.device.address}")
            scanner?.stopScan(this)
            conectarAlJefe(result.device)
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BleMiembro", "Fallo escaneo BLE: $errorCode")
        }
    }

    private fun conectarAlJefe(device: BluetoothDevice) {
        Log.d("BleMiembro", "Conectando a Jefe ${device.address} ...")
        gattJefe = device.connectGatt(context, false, gattCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int
        ) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d("BleMiembro", "Conectado. Solicitando MTU...")
                gatt.requestMtu(185)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w("BleMiembro", "Desconectado del Jefe. Reiniciando escaneo...")
                gatt.close()
                gattJefe = null
                iniciarEscaneo()
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d("BleMiembro", "MTU aceptado ($mtu). Descubriendo servicios...")
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e("BleMiembro", "Error descubriendo servicios: $status")
                return
            }

            caracteristica =
                gatt.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)

            if (caracteristica == null) {
                Log.e("BleMiembro", "Característica BLE no encontrada ($CHAR_UUID).")
                return
            }

            Log.d("BleMiembro", "Servicios OK. Habilitando notificaciones...")
            habilitarNotificaciones(gatt)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            if (status == BluetoothGatt.GATT_SUCCESS &&
                descriptor.uuid == CCC_DESCRIPTOR_UUID
            ) {
                Log.i("BleMiembro", "Suscripción BLE confirmada.")
                gatt.device.address.let { alConectarConJefe(it) }
            } else {
                Log.w("BleMiembro", "Fallo CCC ($status). Continuando igualmente.")
                gatt.device.address.let { alConectarConJefe(it) }
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            Log.v("BleMiembro", "Datos recibidos (${value.size} bytes)")
            alRecibirDatos(value, gatt.device.address)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            escribiendo.set(false)

            if (status != BluetoothGatt.GATT_SUCCESS) {
                Log.e("BleMiembro", "Error escritura BLE: $status")
            }

            procesarCola()
        }
    }

    private fun habilitarNotificaciones(gatt: BluetoothGatt) {
        val c = caracteristica ?: return

        gatt.setCharacteristicNotification(c, true)
        val descriptor = c.getDescriptor(CCC_DESCRIPTOR_UUID)

        if (descriptor == null) {
            Log.w("BleMiembro", "CCC no encontrado, continuando.")
            alConectarConJefe(gatt.device.address)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    fun escribirDatos(datos: ByteArray) {
        colaEnvio.add(datos)
        procesarCola()
    }

    private fun procesarCola() {
        if (escribiendo.get()) return

        val dato = colaEnvio.poll() ?: return
        val gatt = gattJefe ?: return
        val c = caracteristica ?: return

        escribiendo.set(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(
                c,
                dato,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            )
        } else {
            @Suppress("DEPRECATION")
            c.value = dato
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(c)
        }

        Log.d("BleMiembro", "Enviando ${dato.size} bytes por BLE")
    }

    fun detener() {
        try {
            scanner?.stopScan(scanCallback)
            gattJefe?.close()
            scope.cancel()
        } catch (_: Exception) {
        }
    }
}
