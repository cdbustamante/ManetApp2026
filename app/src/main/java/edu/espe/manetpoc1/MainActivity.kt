package edu.espe.manetpoc1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import edu.espe.manetpoc1.datos.RepositorioRedFake
import edu.espe.manetpoc1.vistas.PantallaConfiguracion
import edu.espe.manetpoc1.vistas.PantallaDashboard
import edu.espe.manetpoc1.vistasModelos.ConfiguracionViewModel
import edu.espe.manetpoc1.vistasModelos.DashboardViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 1. INYECCIÓN MANUAL DE DEPENDENCIAS
        // Creamos una ÚNICA instancia del repositorio para toda la app
        val repositorio = RepositorioRedFake()
        
        // Creamos los ViewModels pasándoles el repositorio
        val configViewModel = ConfiguracionViewModel(repositorio)
        val dashboardViewModel = DashboardViewModel(repositorio)

        setContent {
            // Sistema de navegación simple de Compose
            val navController = rememberNavController()

            NavHost(navController = navController, startDestination = "configuracion") {
                
                // PANTALLA 1: CONFIGURACIÓN
                composable("configuracion") {
                    PantallaConfiguracion(
                        viewModel = configViewModel,
                        alIniciarExitoso = {
                            // Cuando el login es exitoso, navegamos al dashboard
                            navController.navigate("dashboard")
                        }
                    )
                }

                // PANTALLA 2: DASHBOARD
                composable("dashboard") {
                    PantallaDashboard(
                        viewModel = dashboardViewModel,
                        alCerrarSesion = {
                            // Al salir, volvemos al inicio y limpiamos la pila (backstack)
                            navController.popBackStack("configuracion", inclusive = false)
                        }
                    )
                }
            }
        }
    }
}
