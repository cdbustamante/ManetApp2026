package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import android.util.Log
import edu.espe.manetpoc1.modelos.Utils
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

@SuppressLint("MissingPermission")
class BleJefeAdvertiser(
    private val context: Context,
    private val idCluster: Int,
    private val alRecibirDatos: (ByteArray, String) -> Unit,
    private val alDetectarNuevoMiembro: (String) -> Unit
) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter: BluetoothAdapter? = bluetoothManager.adapter
    private val advertiser get() = adapter?.bluetoothLeAdvertiser

    private var gattServer: BluetoothGattServer? = null

    // UUIDs Dinámicos por Cluster
    private val SERVICE_UUID: UUID = Utils.generarUuidServicio(idCluster)
    private val CHAR_UUID: UUID = Utils.generarUuidCaracteristica(idCluster)
    private val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // ---- Estado fino por cliente ----
    private val clientesConectados = ConcurrentHashMap<String, Boolean>()

    fun iniciarAnuncio() {
        Log.d("BleJefe", "Iniciando servidor GATT + Advertising (Cluster $idCluster) -> $SERVICE_UUID")
        setupGattServer()
        startAdvertising()
    }

    private fun setupGattServer() {
        gattServer = bluetoothManager.openGattServer(context, gattServerCallback)

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

        val characteristic = BluetoothGattCharacteristic(
            CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_WRITE or BluetoothGattCharacteristic.PERMISSION_READ
        )

        val descriptor = BluetoothGattDescriptor(
            CCC_DESCRIPTOR_UUID,
            BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
        )

        characteristic.addDescriptor(descriptor)
        service.addCharacteristic(characteristic)
        gattServer?.addService(service)
    }

    private fun startAdvertising() {
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        advertiser?.startAdvertising(settings, data, advertiseCallback)
    }

    private val gattServerCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.i("BleJefe", "Cliente conectado: ${device.address}")
                clientesConectados[device.address] = false
                alDetectarNuevoMiembro(device.address)
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.w("BleJefe", "Cliente desconectado: ${device.address}")
                clientesConectados.remove(device.address)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            if (descriptor.uuid == CCC_DESCRIPTOR_UUID) {
                clientesConectados[device.address] = true
                Log.i("BleJefe", "Cliente listo para NOTIFY: ${device.address}")
            }

            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            Log.v("BleJefe", "RX ${value.size} bytes de ${device.address}")
            alRecibirDatos(value, device.address)

            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        }

        override fun onNotificationSent(device: BluetoothDevice, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.v("BleJefe", "NOTIFY enviado OK a ${device.address}")
            } else {
                Log.e("BleJefe", "Fallo NOTIFY a ${device.address}: $status")
            }
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            Log.i("BleJefe", "Anuncio BLE iniciado correctamente (Cluster $idCluster).")
        }
        override fun onStartFailure(errorCode: Int) {
            Log.e("BleJefe", "Fallo al iniciar anuncio: $errorCode")
        }
    }

    fun enviarRespuesta(macDestino: String, datos: ByteArray) {
        val device = adapter?.getRemoteDevice(macDestino) ?: return
        val characteristic = gattServer?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)

        if (characteristic != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gattServer?.notifyCharacteristicChanged(device, characteristic, false, datos)
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = datos
                gattServer?.notifyCharacteristicChanged(device, characteristic, false)
            }
            Log.d("BleJefe", "Respuesta notificada a $macDestino (${datos.size} bytes)")
        }
    }

    fun detener() {
        try {
            advertiser?.stopAdvertising(advertiseCallback)
            gattServer?.close()
        } catch (e: Exception) {}
    }
}
