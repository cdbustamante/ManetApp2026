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
import java.util.UUID

@SuppressLint("MissingPermission")
class BleJefeAdvertiser(
    private val context: Context,
    private val alRecibirDatos: (ByteArray, String) -> Unit,
    private val alDetectarNuevoMiembro: (String) -> Unit
) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter = bluetoothManager.adapter
    private val advertiser = adapter.bluetoothLeAdvertiser
    private var gattServer: BluetoothGattServer? = null

    // UUIDs constantes
    private val SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val CHAR_UUID = UUID.fromString("00001102-0000-1000-8000-00805F9B34FB")
    // Client Characteristic Configuration Descriptor (CCC) UUID
    private val CCC_DESCRIPTOR_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    fun iniciarAnuncio() {
        Log.d("BleJefe", "Iniciando configuración de Servidor y Anuncio...")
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

        // *** CORRECCIÓN CRÍTICA: Añadir el descriptor a la característica ***
        // Sin esto, el cliente no puede suscribirse a las notificaciones.
        val descriptor = BluetoothGattDescriptor(CCC_DESCRIPTOR_UUID, BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE)
        characteristic.addDescriptor(descriptor)
        
        service.addCharacteristic(characteristic)
        gattServer?.addService(service)
    }

    private fun startAdvertising() {
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()

        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .addServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()

        advertiser.startAdvertising(settings, data, advertiseCallback)
    }

    private val gattServerCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d("BleJefe", "Nuevo Miembro conectado: ${device.address}")
                alDetectarNuevoMiembro(device.address) 
            }
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            Log.d("BleJefe", "Datos recibidos de ${device.address}: ${value.size} bytes")
            alRecibirDatos(value, device.address)
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        }
    }

    fun enviarRespuesta(macDestino: String, datos: ByteArray) {
        val device = adapter.getRemoteDevice(macDestino)
        val characteristic = gattServer?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)

        if (characteristic != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gattServer?.notifyCharacteristicChanged(device, characteristic, false, datos)
            } else {
                @Suppress("DEPRECATION")
                characteristic.value = datos
                @Suppress("DEPRECATION")
                gattServer?.notifyCharacteristicChanged(device, characteristic, false)
            }
            Log.d("BleJefe", "Respuesta notificada a $macDestino (${datos.size} bytes)")
        }
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            Log.i("BleJefe", "Anuncio BLE iniciado correctamente.")
        }
        override fun onStartFailure(errorCode: Int) {
            Log.e("BleJefe", "Fallo al iniciar anuncio: $errorCode")
        }
    }

    fun detener() {
        advertiser?.stopAdvertising(advertiseCallback)
        gattServer?.close()
    }
}
