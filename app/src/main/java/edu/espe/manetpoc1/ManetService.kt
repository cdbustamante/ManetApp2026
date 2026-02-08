package edu.espe.manetpoc1

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import edu.espe.manetpoc1.datos.RepositorioManetImpl
import edu.espe.manetpoc1.datos.RepositorioMetricasImpl
import edu.espe.manetpoc1.datos.csv.GestorCsv
import edu.espe.manetpoc1.datos.utilitarios.GestorBateria
import edu.espe.manetpoc1.dominios.ManejadorEstado
import edu.espe.manetpoc1.dominios.casosuso.red.RegistrarMetricaPingUseCase
import edu.espe.manetpoc1.dominios.motores.*
import edu.espe.manetpoc1.modelos.RolNodo
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

class ManetService : Service() {

    private val serviceScope = MainScope()

    private val motorRutas by lazy { MotorRutas(serviceScope) }
    private val motorVecinos by lazy { MotorVecinos() }
    private val motorUsuarios by lazy { MotorUsuarios() }

    private lateinit var repositorioHardware: RepositorioManetImpl
    private lateinit var repositorioMetricas: RepositorioMetricasImpl
    private lateinit var gestorBateria: GestorBateria
    private lateinit var motorPaquetes: MotorPaquetes
    
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: android.net.wifi.WifiManager.WifiLock? = null

    companion object {
        var motorPaquetesInstancia: MotorPaquetes? = null
        var motorUsuariosInstancia: MotorUsuarios? = null
        // Nueva instancia global para acceso desde Repo (Fase 1)
        var motorVecinosInstancia: MotorVecinos? = null
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("ManetService", ">>> INICIANDO SERVICIO BLINDADO <<<")

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ManetPoc1::ServiceWakeLock")
        wakeLock?.acquire(24 * 60 * 60 * 1000L)

        val wifiManager = getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiLock = wifiManager.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_LOW_LATENCY, "ManetPoc1::WifiLock")
        } else {
            @Suppress("DEPRECATION")
            wifiLock = wifiManager.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL, "ManetPoc1::WifiLock")
        }
        wifiLock?.acquire()

        crearNotificacionForeground()

        val gestorCsv = GestorCsv(this)
        gestorCsv.inicializarArchivos()

        gestorBateria = GestorBateria(this)
        repositorioMetricas = RepositorioMetricasImpl(gestorCsv, gestorBateria)

        ManejadorEstado.nodoLocal?.let {
            it.bateriaInicio = gestorBateria.obtenerNivel()
            it.inicioSesionMs = System.currentTimeMillis()
        }

        val registrarMetricaUseCase = RegistrarMetricaPingUseCase(repositorioMetricas)
        
        repositorioHardware = RepositorioManetImpl(
            context = this,
            esJefe = ManejadorEstado.nodoLocal?.rol == RolNodo.JEFE,
            esPuente = ManejadorEstado.nodoLocal?.rol == RolNodo.PUENTE,
            idCluster = ManejadorEstado.nodoLocal?.clusterId ?: 1,
            gestorCsv = gestorCsv,
            procesarPaqueteEntrante = { bytes, hwAddr ->
                motorPaquetes.procesarEntrada(bytes, hwAddr)
            }
        )

        motorPaquetes = MotorPaquetes(
            repositorio = repositorioHardware,
            motorRutas = motorRutas,
            motorVecinos = motorVecinos,
            motorUsuarios = motorUsuarios,
            scope = serviceScope,
            registrarMetricaUseCase = registrarMetricaUseCase
        )

        // Asignación de instancias globales
        motorPaquetesInstancia = motorPaquetes
        motorUsuariosInstancia = motorUsuarios
        motorVecinosInstancia = motorVecinos

        repositorioHardware.iniciarServicios()
    }

    private fun crearNotificacionForeground() {
        val channelId = "manet_service_high"
        val manager = getSystemService(NotificationManager::class.java)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, 
                "Servicio MANET Crítico", 
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Mantiene la red activa en segundo plano"
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Nodo MANET Activo")
            .setContentText("Red operando...")
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        } else {
            startForeground(1, notification)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.w("ManetService", ">>> DETENIENDO SERVICIO <<<")
        
        val bateriaFinal = gestorBateria.obtenerNivel()
        repositorioMetricas.guardarYExportar(bateriaFinal) { 
            Log.d("ManetService", "Cierre de sesión registrado en CSV.") 
        }
        
        if (wakeLock?.isHeld == true) wakeLock?.release()
        if (wifiLock?.isHeld == true) wifiLock?.release()
        
        serviceScope.cancel()
        repositorioHardware.detenerServicios()
        motorPaquetesInstancia = null
        motorUsuariosInstancia = null
        motorVecinosInstancia = null // Limpieza
        super.onDestroy()
    }
}
