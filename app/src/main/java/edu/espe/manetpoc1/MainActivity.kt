package edu.espe.manetpoc1

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.navigation.compose.*
import edu.espe.manetpoc1.datos.RepositorioRedReal
import edu.espe.manetpoc1.vistas.*
import edu.espe.manetpoc1.vistasModelos.*

class MainActivity : ComponentActivity() {

    private val permisosNecesarios = mutableListOf<String>().apply {
        add(Manifest.permission.ACCESS_FINE_LOCATION)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.NEARBY_WIFI_DEVICES)
            add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_SCAN)
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            add(Manifest.permission.BLUETOOTH)
            add(Manifest.permission.BLUETOOTH_ADMIN)
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permisos ->
        val todosConcedidos = permisos.all { it.value }
        if (todosConcedidos) {
            verificarBluetoothEncendidoSeguro()
        } else {
            Toast.makeText(
                this,
                "Se requieren permisos para operar la red MANET",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val enableBtLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* POC: no validamos resultado */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        verificarPermisos()

        val repositorio = RepositorioRedReal()
        val configVM = ConfiguracionViewModel(repositorio)
        val dashboardVM = DashboardViewModel(repositorio)

        setContent {
            val navController = rememberNavController()
            NavHost(navController, startDestination = "configuracion") {

                composable("configuracion") {
                    PantallaConfiguracion(
                        viewModel = configVM,
                        alIniciarExitoso = {
                            val intent = Intent(this@MainActivity, ManetService::class.java)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                startForegroundService(intent)
                            } else {
                                startService(intent)
                            }
                            navController.navigate("dashboard")
                        }
                    )
                }

                composable("dashboard") {
                    PantallaDashboard(
                        viewModel = dashboardVM,
                        alCerrarSesion = {
                            stopService(Intent(this@MainActivity, ManetService::class.java))
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }

    private fun verificarPermisos() {
        val faltantes = permisosNecesarios.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (faltantes.isNotEmpty()) {
            requestPermissionLauncher.launch(faltantes.toTypedArray())
        } else {
            verificarBluetoothEncendidoSeguro()
        }
    }

    /**
     * ✔ FUNCIÓN CRÍTICA CORREGIDA
     * Nunca toca Bluetooth si BLUETOOTH_CONNECT no está concedido (Android 12+)
     */
    private fun verificarBluetoothEncendidoSeguro() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val permiso = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            )
            if (permiso != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        val bluetoothAdapter = BluetoothAdapter.getDefaultAdapter()
        if (bluetoothAdapter?.isEnabled == false) {
            val enableBtIntent = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            enableBtLauncher.launch(enableBtIntent)
        }
    }
}
