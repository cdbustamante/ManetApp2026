package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.*
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import java.util.UUID

@SuppressLint("MissingPermission")
class BleJefeAdvertiser(
    private val context: Context,
    private val alRecibirDatos: (ByteArray, String) -> Unit, // Callback para pasar datos al Dominio
    private val alDetectarNuevoMiembro: (String) -> Unit // Callback para registrar vecino
) {
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val adapter = bluetoothManager.adapter
    private val advertiser = adapter.bluetoothLeAdvertiser
    private var gattServer: BluetoothGattServer? = null

    // UUIDs constantes (Deben coincidir con los del Miembro)
    private val SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val CHAR_UUID = UUID.fromString("00001102-0000-1000-8000-00805F9B34FB")

    fun iniciarAnuncio() {
        Log.d("BleJefe", "Iniciando configuración de Servidor y Anuncio...")
        setupGattServer()
        startAdvertising()
    }

    private fun setupGattServer() {
        gattServer = bluetoothManager.openGattServer(context, gattServerCallback)

        val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)

        // Propiedades: WRITE (para que el miembro escriba) y NOTIFY (para responderle)
        val characteristic = BluetoothGattCharacteristic(
            CHAR_UUID,
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
            BluetoothGattCharacteristic.PERMISSION_WRITE or BluetoothGattCharacteristic.PERMISSION_READ
        )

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

    // Callbacks del Servidor GATT
    private val gattServerCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d("BleJefe", "Nuevo Miembro conectado: ${device.address}")
                alDetectarNuevoMiembro(device.address) // Actualizar Tabla de Vecinos
            }
        }

        // Aquí recibimos los datos del Miembro (Write)
        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray
        ) {
            Log.d("BleJefe", "Datos recibidos de ${device.address}: ${value.size} bytes")

            // Pasar los datos hacia arriba (Dominio)
            alRecibirDatos(value, device.address)

            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }
        }
    }

    // Método para enviar datos de vuelta al Miembro (Notificación)
    fun enviarRespuesta(macDestino: String, datos: ByteArray) {
        val device = adapter.getRemoteDevice(macDestino)
        val characteristic = gattServer?.getService(SERVICE_UUID)?.getCharacteristic(CHAR_UUID)

        if (characteristic != null) {
            characteristic.value = datos
            // NOTIFY es clave para la bidireccionalidad desde el Servidor
            gattServer?.notifyCharacteristicChanged(device, characteristic, false)
            Log.d("BleJefe", "Respuesta notificada a $macDestino")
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