package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.util.Log
import java.util.UUID
import android.os.ParcelUuid

@SuppressLint("MissingPermission")
class BleMiembroScanner(
    private val context: Context,
    private val alRecibirDatos: (ByteArray, String) -> Unit,
    private val alConectarConJefe: (String) -> Unit
) {
    private val adapter = BluetoothAdapter.getDefaultAdapter()
    private val scanner = adapter.bluetoothLeScanner
    private var gattJefe: BluetoothGatt? = null

    // UUIDs deben coincidir con el Jefe
    private val SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val CHAR_UUID = UUID.fromString("00001102-0000-1000-8000-00805F9B34FB")
    private val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb") // Estándar para notificaciones

    fun iniciarEscaneo() {
        Log.d("BleMiembro", "Iniciando escaneo buscando al Jefe...")
        // En producción usa ScanFilter, aquí abierto para facilitar pruebas
        scanner.startScan(scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val record = result.scanRecord
            // Verificamos si es el servicio de nuestro Jefe
            if (record?.serviceUuids?.any { it.uuid == ParcelUuid(SERVICE_UUID).uuid } == true) {
                Log.d("BleMiembro", "Jefe encontrado: ${result.device.address}. Conectando...")
                scanner.stopScan(this)
                conectarAlJefe(result.device)
            }
        }
    }

    private fun conectarAlJefe(device: BluetoothDevice) {
        gattJefe = device.connectGatt(context, false, gattCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d("BleMiembro", "Conexión establecida. Solicitando MTU...")
                alConectarConJefe(gatt.device.address) // Registrar Jefe como vecino
                gatt.requestMtu(185) // Requisito del diagrama
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w("BleMiembro", "Desconectado del Jefe.")
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d("BleMiembro", "MTU $mtu aceptado. Descubriendo servicios...")
                gatt.discoverServices()
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                habilitarNotificaciones(gatt)
            }
        }

        // Aquí recibimos los datos que el Jefe nos envía (Notify)
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            val datos = characteristic.value
            Log.d("BleMiembro", "Datos recibidos del Jefe: ${datos.size} bytes")
            alRecibirDatos(datos, gatt.device.address)
        }
    }

    private fun habilitarNotificaciones(gatt: BluetoothGatt) {
        val characteristic = gatt.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)
        if (characteristic != null) {
            // 1. Habilitar localmente
            gatt.setCharacteristicNotification(characteristic, true)

            // 2. Escribir en el descriptor (CCC) para avisar al Jefe que nos notifique
            val descriptor = characteristic.getDescriptor(CCC_DESCRIPTOR_UUID)
            if (descriptor != null) {
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                gatt.writeDescriptor(descriptor)
                Log.d("BleMiembro", "Suscripción a notificaciones enviada.")
            }
        }
    }

    // Método para enviar datos al Jefe (Write)
    fun escribirDatos(datos: ByteArray) {
        val characteristic = gattJefe?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)
        if (characteristic != null) {
            characteristic.value = datos
            characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            gattJefe?.writeCharacteristic(characteristic)
        }
    }

    fun detener() {
        scanner.stopScan(scanCallback)
        gattJefe?.close()
    }
}