package edu.espe.manetpoc1.vistas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import edu.espe.manetpoc1.modelos.EstadoPing
import edu.espe.manetpoc1.modelos.UsuarioUiState
import edu.espe.manetpoc1.vistasModelos.DashboardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaDashboard(
    viewModel: DashboardViewModel,
    alCerrarSesion: () -> Unit
) {
    // CORRECCIÓN: Usar collectAsStateWithLifecycle para garantizar actualizaciones de UI
    val listaUsuarios by viewModel.usuarios.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MANET Híbrida PoC") },
                actions = {
                    Button(onClick = {
                        viewModel.cerrarSesion()
                        alCerrarSesion()
                    }) {
                        Text("Salir")
                    }
                }
            )
        }
    ) { padding ->
        // Contenedor de la lista (LazyColumn es eficiente para listas grandes)
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listaUsuarios, key = { it.id }) { usuario ->
                ItemUsuario(
                    usuario = usuario,
                    onPingClick = { viewModel.ejecutarPing(usuario.id) }
                )
            }
        }
    }
}

// COMPONENTE TARJETA DE USUARIO (EL CONTENEDOR)
@Composable
fun ItemUsuario(
    usuario: UsuarioUiState,
    onPingClick: () -> Unit
) {
    Card(
        elevation = CardDefaults.cardElevation(4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            
            // FILA SUPERIOR: NOMBRE + BOTÓN
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = usuario.nombreVisible, style = MaterialTheme.typography.titleMedium)

                // El botón cambia según el estado
                Button(
                    onClick = onPingClick,
                    enabled = usuario.estadoPing is EstadoPing.Inactivo // Solo habilitado si está inactivo
                ) {
                    if (usuario.estadoPing is EstadoPing.Enviando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("PING")
                    }
                }
            }

            // FILA INFERIOR: MENSAJES DE RESULTADO (SOLO SI ES EXITOSO)
            if (usuario.estadoPing is EstadoPing.Exitoso) {
                val resultado = usuario.estadoPing as EstadoPing.Exitoso
                Spacer(modifier = Modifier.height(8.dp))
                
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE8F5E9)) // Verde clarito
                        .padding(8.dp)
                ) {
                    Text("¡Paquete Recibido!", color = Color(0xFF2E7D32), style = MaterialTheme.typography.labelLarge)
                    Text("Latencia Ruta: ${resultado.latenciaRutaMs} ms")
                    Text("Latencia Ping: ${resultado.latenciaPingMs} ms")
                    Text("Total: ${resultado.totalMs} ms", style = MaterialTheme.typography.bodyLarge)
                }
            }
            
            // MENSAJE DE ERROR
             if (usuario.estadoPing is EstadoPing.Error) {
                val error = usuario.estadoPing as EstadoPing.Error
                Text(text = error.mensaje, color = Color.Red, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}
