package edu.espe.manetapp1

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

// --- IMPORTAMOS TU BACKEND (Datos y Dominio) ---
import edu.espe.manetapp1.datos.RepositorioRedImpl
import edu.espe.manetapp1.dominio.GestorChat
import edu.espe.manetapp1.dominio.GestorEnrutamiento
import edu.espe.manetapp1.dominio.GestorMetricas // <--- Importante para los CSV

// --- IMPORTAMOS TU FRONTEND (Nombres en Español) ---
import edu.espe.manetapp1.vistas.*
import edu.espe.manetapp1.vistasModelos.*

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    // ------------------------------------------------------------------
    // 1. INICIALIZACIÓN DEL MOTOR (BACKEND)
    // ------------------------------------------------------------------

    // El Repositorio se encarga de crear GestorBle y GestorWifi internamente
    private val repositorio by lazy { RepositorioRedImpl(this) }

    // Capa de Dominio: Lógica de rutas y chat
    private val gestorEnrutamiento by lazy { GestorEnrutamiento(repositorio) }
    private val gestorChat by lazy { GestorChat(gestorEnrutamiento) }


    // ------------------------------------------------------------------
    // 2. CONEXIÓN CON LA INTERFAZ (VIEWMODELS EN ESPAÑOL)
    // ------------------------------------------------------------------

    private val modeloLogin by viewModels<VistaModeloLogin>()

    // Nota: La clase se llama VistaModeloDashboard, aunque la variable sea modeloPrincipal
    private val modeloPrincipal by viewModels<VistaModeloDashboard>()

    // Usamos el Factory para inyectar el GestorChat al ViewModel del Chat
    private val modeloChat by viewModels<VistaModeloChat> {
        VistaModeloFabrica(gestorChat)
    }


    // ------------------------------------------------------------------
    // 3. GESTIÓN DE PERMISOS
    // ------------------------------------------------------------------
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val aceptados = permissions.entries.all { it.value }
        if (!aceptados) {
            Toast.makeText(this, "Faltan permisos. La red MANET no funcionará.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Pedimos permisos apenas arranca la app
        pedirPermisos()

        setContent {
            // Llamamos a la función de navegación
            NavegacionApp()
        }
    }

    // ------------------------------------------------------------------
    // 4. PROTECCIÓN DE DATOS (CICLO DE VIDA)
    // ------------------------------------------------------------------

    // Si Android mata la app o el usuario la cierra desde multitarea,
    // intentamos guardar los datos de emergencia.
    override fun onDestroy() {
        super.onDestroy()
        GestorMetricas.guardarArchivos()
        detenerServicios()
    }

    // --- FUNCIONES DE CONTROL DEL BACKEND ---

    private fun arrancarServiciosBackend() {
        repositorio.inicializar()   // Prepara BLE y WiFi
        repositorio.iniciarEscaneo() // Empieza a buscar vecinos (Discovery)

        // Escucha mensajes entrantes en segundo plano
        CoroutineScope(Dispatchers.IO).launch {
            gestorChat.observarMensajesEntrantes()
        }
    }

    private fun detenerServicios() {
        repositorio.detener()
    }

    // ------------------------------------------------------------------
    // 5. MAPA DE NAVEGACIÓN (Pantallas)
    // ------------------------------------------------------------------
    @Composable
    fun NavegacionApp() {
        val navController = rememberNavController()

        NavHost(navController = navController, startDestination = "login") {

            // PANTALLA 1: LOGIN
            composable("login") {
                VistaLogin(
                    modelo = modeloLogin,
                    alIngresar = {
                        // Al terminar registro, vamos a carga
                        navController.navigate("carga")
                    }
                )
            }

            // PANTALLA 2: CARGA (Transición)
            composable("carga") {
                VistaCarga(alTerminar = {
                    // Encendemos motores
                    arrancarServiciosBackend()
                    // Vamos al menú principal y borramos login del historial
                    navController.navigate("principal") {
                        popUpTo("login") { inclusive = true }
                    }
                })
            }

            // PANTALLA 3: PRINCIPAL (Lista de Vecinos)
            composable("principal") {
                VistaPrincipal(
                    modelo = modeloPrincipal,
                    alSeleccionarUsuario = { id, nombre ->
                        // Configuramos con quién vamos a hablar
                        modeloChat.setChatDestino(id)
                        // Vamos al chat
                        navController.navigate("chat/$nombre")
                    },
                    alSalir = {
                        // --- AQUÍ OCURRE LA MAGIA DEL GUARDADO ---
                        // Esta función se ejecuta tanto con el botón "Salir"
                        // como con el botón físico "Atrás" (gracias al BackHandler en la Vista)

                        // 1. Guardar métricas
                        GestorMetricas.guardarArchivos()

                        // 2. Feedback visual
                        Toast.makeText(this@MainActivity, "Métricas exportadas a Documents", Toast.LENGTH_SHORT).show()

                        // 3. Cerrar todo ordenadamente
                        detenerServicios()
                        finish()
                    }
                )
            }

            // PANTALLA 4: CHAT INDIVIDUAL
            composable(
                "chat/{nombre}",
                arguments = listOf(navArgument("nombre") { type = NavType.StringType })
            ) { entry ->
                val nombre = entry.arguments?.getString("nombre") ?: "Desconocido"
                VistaChat(
                    modelo = modeloChat,
                    nombreDestino = nombre,
                    alVolver = { navController.popBackStack() } // Regresa a Principal
                )
            }
        }
    }

    private fun pedirPermisos() {
        val permisos = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        // Permisos Android 12+ (S)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permisos.add(Manifest.permission.BLUETOOTH_SCAN)
            permisos.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            permisos.add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        // Permisos Android 13+ (Tiramisu) - Necesario para WiFi Direct
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permisos.add(Manifest.permission.NEARBY_WIFI_DEVICES)
        }
        requestPermissionLauncher.launch(permisos.toTypedArray())
    }
}