package edu.espe.manetpoc1

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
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
import edu.espe.manetpoc1.modelos.Vecino
import edu.espe.manetpoc1.modelos.RolNodo
import edu.espe.manetpoc1.modelos.TipoEnlace
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

class ManetService : Service() {

    private val serviceScope = MainScope()

    private val motorRutas by lazy { MotorRutas(serviceScope) }
    private val motorVecinos by lazy { MotorVecinos() }
    private val motorUsuarios by lazy { MotorUsuarios() }

    private lateinit var repositorioHardware: RepositorioManetImpl
    private lateinit var repositorioMetricas: RepositorioMetricasImpl
    private lateinit var motorPaquetes: MotorPaquetes
    
    // Variable para mantener la CPU encendida
    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        var motorPaquetesInstancia: MotorPaquetes? = null
        var motorUsuariosInstancia: MotorUsuarios? = null
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("ManetService", "Creando Servicio MANET...")

        // 0. Adquirir WakeLock para evitar que Android "duerma" la CPU con pantalla apagada
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ManetPoc1::ServiceWakeLock")
        wakeLock?.acquire(24 * 60 * 60 * 1000L) // Timeout largo de seguridad (24h)

        // 1. Inicializar Repositorios de Datos
        val gestorCsv = GestorCsv(this)
        val gestorBateria = GestorBateria(this)
        repositorioMetricas = RepositorioMetricasImpl(gestorCsv, gestorBateria)

        // 2. Inicializar Caso de Uso para conectar Motores con Métricas
        val registrarMetricaUseCase = RegistrarMetricaPingUseCase(repositorioMetricas)

        val nodoLocal = ManejadorEstado.nodoLocal
        val esJefeReal = nodoLocal?.rol == RolNodo.JEFE
        val esPuenteReal = nodoLocal?.rol == RolNodo.PUENTE

        // 3. Inicializar Hardware
        repositorioHardware = RepositorioManetImpl(
            context = this,
            esJefe = esJefeReal,
            esPuente = esPuenteReal,
            idCluster = nodoLocal?.clusterId ?: 1,
            procesarPaqueteEntrante = { bytes, hardwareAddr ->
                motorPaquetes.procesarEntrada(bytes, hardwareAddr)
            }
        )

        // 4. Inicializar Motor de Paquetes (Cerebro)
        motorPaquetes = MotorPaquetes(
            repositorio = repositorioHardware,
            motorRutas = motorRutas,
            motorVecinos = motorVecinos,
            motorUsuarios = motorUsuarios,
            scope = serviceScope,
            registrarMetricaUseCase = registrarMetricaUseCase // Inyección de dependencia
        )

        motorPaquetesInstancia = motorPaquetes
        motorUsuariosInstancia = motorUsuarios

        crearNotificacionForeground()
        repositorioHardware.iniciarServicios()
    }

    private fun crearNotificacionForeground() {
        val channelId = "manet_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Servicio MANET", NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Nodo MANET Activo")
            .setContentText("Procesando paquetes de red...")
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .build()

        startForeground(1, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Log.w("ManetService", "Deteniendo Servicio MANET...")
        
        // Liberar WakeLock para permitir que el móvil duerma
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        
        serviceScope.cancel()
        repositorioHardware.detenerServicios()
        motorPaquetesInstancia = null
        motorUsuariosInstancia = null
        super.onDestroy()
    }
}
