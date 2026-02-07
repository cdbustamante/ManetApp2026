package edu.espe.manetpoc1.datos.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.ParcelUuid
import android.util.Log
import java.util.*

// UUID del servicio que buscamos
private val SERVICE_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

@SuppressLint("MissingPermission")
class BleScannerHelper(
    context: Context,
    private val onDeviceFound: (BluetoothDevice) -> Unit
) {
    private val bluetoothAdapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private val scanner = bluetoothAdapter?.bluetoothLeScanner

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            // Detener escaneo al encontrar el primer dispositivo para ahorrar batería
            stopScanning()
            Log.i("BleScanner", "Jefe encontrado: ${result.device.address}")
            onDeviceFound(result.device)
        }

        override fun onScanFailed(errorCode: Int) {
            Log.e("BleScanner", "Fallo en el escaneo: $errorCode")
        }
    }

    fun startScanning() {
        if (scanner == null || bluetoothAdapter?.isEnabled == false) {
            Log.e("BleScanner", "No se puede escanear. Adaptador no disponible.")
            return
        }
        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(SERVICE_UUID))
            .build()
        
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        
        Log.d("BleScanner", "Iniciando escaneo...")
        scanner.startScan(listOf(filter), settings, scanCallback)
    }

    fun stopScanning() {
        scanner?.stopScan(scanCallback)
        Log.d("BleScanner", "Escaneo detenido.")
    }
}
