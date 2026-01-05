package edu.espe.manetapp1.vistas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
// IMPORTANTE:
import edu.espe.manetapp1.vistasModelos.VistaModeloDashboard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VistaPrincipal( // Nombre de función en español
    modelo: VistaModeloDashboard, // Nombre de clase en español
    alSeleccionarUsuario: (String, String) -> Unit,
    alSalir: () -> Unit
) {
    // -------------------------------------------------------------
    // BLOQUE DE SEGURIDAD: CAPTURA EL BOTÓN ATRÁS DEL CELULAR
    // -------------------------------------------------------------
    BackHandler {
        // Si presionan el botón físico "Atrás", ejecutamos
        // EXACTAMENTE la misma lógica que tu botón "Salir" en pantalla.
        alSalir()
    }
    // -------------------------------------------------------------

    val usuarios by modelo.usuarios.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vecinos Conectados") },
                actions = { TextButton(onClick = alSalir) { Text("Salir") } }
            )
        }
    ) { p ->
        if (usuarios.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(p), contentAlignment = Alignment.Center) {
                Text("Buscando nodos cercanos...", color = Color.Gray)
            }
        } else {
            LazyColumn(modifier = Modifier.padding(p).padding(8.dp)) {
                items(usuarios) { usuario ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { alSeleccionarUsuario(usuario.idLogico, usuario.nombreMostrar) },
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Text(usuario.nombreMostrar.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(usuario.nombreMostrar, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Text("ID: ${usuario.idLogico}", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}