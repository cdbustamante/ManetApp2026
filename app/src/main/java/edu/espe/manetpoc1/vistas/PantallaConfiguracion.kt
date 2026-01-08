package edu.espe.manetpoc1.vistas

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import edu.espe.manetpoc1.vistasModelos.ConfiguracionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaConfiguracion(
    viewModel: ConfiguracionViewModel,
    alIniciarExitoso: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var rol by remember { mutableStateOf("MIEMBRO") }
    var cluster by remember { mutableStateOf("1") }
    val estaCargando by viewModel.estaCargando.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Configuración Nodo") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre del Nodo") },
                modifier = Modifier.fillMaxWidth()
            )

            // Selector simple de Rol (Podría ser un Dropdown)
            Text("Rol del Nodo:")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("MIEMBRO", "JEFE", "PUENTE").forEach { r ->
                    FilterChip(
                        selected = rol == r,
                        onClick = { rol = r },
                        label = { Text(r) }
                    )
                }
            }

            OutlinedTextField(
                value = cluster,
                onValueChange = { cluster = it },
                label = { Text("ID Cluster") },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { viewModel.iniciarNodo(nombre, rol, cluster, alIniciarExitoso) },
                modifier = Modifier.fillMaxWidth(),
                enabled = nombre.isNotBlank() && !estaCargando
            ) {
                if (estaCargando) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Text("Iniciar Servicio")
                }
            }
        }
    }
}
