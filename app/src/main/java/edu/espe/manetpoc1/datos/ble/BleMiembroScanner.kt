package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.*
import java.util.UUID
import android.os.ParcelUuid

@SuppressLint("MissingPermission")
class BleMiembroScanner(
    private val context: Context,
    private val alRecibirDatos: (ByteArray, String) -> Unit,
    private val alConectarConJefe: (String) -> Unit
) {
    private val adapter: BluetoothAdapter? 
        get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val scanner 
        get() = adapter?.bluetoothLeScanner

    private var gattJefe: BluetoothGatt? = null
    
    private val scope = CoroutineScope(Dispatchers.Default)

    private val SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val CHAR_UUID = UUID.fromString("00001102-0000-1000-8000-00805F9B34FB")
    private val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb") 

    fun iniciarEscaneo() {
        val leScanner = scanner
        if (leScanner != null) {
            Log.d("BleMiembro", "Iniciando escaneo buscando al Jefe...")
            leScanner.startScan(scanCallback)
        } else {
            Log.e("BleMiembro", "ERROR CRÍTICO: No se pudo obtener el BluetoothLeScanner.")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val record = result.scanRecord
            if (record?.serviceUuids?.any { it.uuid == ParcelUuid(SERVICE_UUID).uuid } == true) {
                Log.i("BleMiembro", "Jefe encontrado: ${result.device.address}. Conectando...")
                scanner?.stopScan(this)
                conectarAlJefe(result.device)
            }
        }
        
        override fun onScanFailed(errorCode: Int) {
            Log.e("BleMiembro", "Fallo al escanear: $errorCode")
        }
    }

    private fun conectarAlJefe(device: BluetoothDevice) {
        gattJefe = device.connectGatt(context, false, gattCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d("BleMiembro", "Conexión física establecida. Solicitando MTU...")
                gatt.requestMtu(185) 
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
                Log.d("BleMiembro", "Servicios descubiertos. Habilitando notificaciones...")
                habilitarNotificaciones(gatt)
            }
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt?, descriptor: BluetoothGattDescriptor?, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && descriptor?.uuid == CCC_DESCRIPTOR_UUID) {
                Log.i("BleMiembro", "Suscripción confirmada por el Jefe. Canal 100% Listo.")
                gatt?.device?.address?.let { alConectarConJefe(it) }
            } else {
                Log.e("BleMiembro", "Fallo al suscribirse a notificaciones: $status")
                // PLAN B: Si la suscripción falla, asumimos canal de escritura listo y saludamos.
                gatt?.device?.address?.let { alConectarConJefe(it) }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            procesarEntrada(characteristic.value, gatt.device.address)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            procesarEntrada(value, gatt.device.address)
        }
        
        private fun procesarEntrada(datos: ByteArray, direccion: String) {
            Log.v("BleMiembro", "Datos recibidos del Jefe: ${datos.size} bytes")
            alRecibirDatos(datos, direccion)
        }
    }

    private fun habilitarNotificaciones(gatt: BluetoothGatt) {
        val characteristic = gatt.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)
        if (characteristic != null) {
            gatt.setCharacteristicNotification(characteristic, true)

            val descriptor = characteristic.getDescriptor(CCC_DESCRIPTOR_UUID)
            if (descriptor != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(descriptor)
                }
            } else {
                Log.e("BleMiembro", "Descriptor CCC no encontrado. Procediendo con Plan B (saludo directo).")
                // PLAN C: Si el descriptor no existe, no podemos esperar a onDescriptorWrite. Saludamos ya.
                alConectarConJefe(gatt.device.address)
            }
        } else {
            Log.e("BleMiembro", "Característica no encontrada. Imposible comunicar.")
        }
    }

    fun escribirDatos(datos: ByteArray) {
        val characteristic = gattJefe?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)
        if (characteristic == null) {
            Log.e("BleMiembro", "No se puede escribir: Característica es NULL.")
            return
        }

        if (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE == 0) {
            Log.e("BleMiembro", "Error: La característica no soporta escritura.")
            return
        }
        
        try {
            Log.d("BleMiembro", "Intentando escribir ${datos.size} bytes...")
            val success: Boolean
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val status = gattJefe?.writeCharacteristic(characteristic, datos, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
                success = status == BluetoothGatt.GATT_SUCCESS
                Log.d("BleMiembro", "Resultado de escritura (API 33+): $status")
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = datos
                @Suppress("DEPRECATION")
                characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                @Suppress("DEPRECATION")
                success = gattJefe?.writeCharacteristic(characteristic) ?: false
                Log.d("BleMiembro", "Resultado de escritura (Legacy): $success")
            }
            if (!success) {
                Log.e("BleMiembro", "writeCharacteristic() devolvió false. Escritura fallida.")
            }
        } catch (e: Exception) {
            Log.e("BleMiembro", "Excepción al escribir datos", e)
        }
    }

    fun detener() {
        scanner?.stopScan(scanCallback)
        gattJefe?.close()
        try { scope.cancel() } catch(e:Exception){}
    }
}
