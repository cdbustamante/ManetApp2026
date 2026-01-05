package edu.espe.manetapp1.vistas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
// IMPORTANTE: Asegúrate de que tu archivo en vistasModelos tenga este nombre de clase:
import edu.espe.manetapp1.vistasModelos.VistaModeloLogin

@Composable
fun VistaLogin(
    modelo: VistaModeloLogin, // Nombre en español
    alIngresar: () -> Unit
) {
    var nombre by remember { mutableStateOf("") }
    var aceptoTerminos by remember { mutableStateOf(false) }
    var mostrarTerminos by remember { mutableStateOf(false) }
    val context = LocalContext.current

    if (mostrarTerminos) {
        VistaTerminos(alCerrar = { mostrarTerminos = false })
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("MANET App", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = nombre,
            onValueChange = { input ->
                if (input.length <= 12 && input.all { it.isLetterOrDigit() }) {
                    nombre = input
                }
            },
            label = { Text("Usuario (Sin espacios)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = aceptoTerminos, onCheckedChange = { aceptoTerminos = it })
            Text(
                text = "Acepto Términos y Condiciones",
                modifier = Modifier.clickable { mostrarTerminos = true },
                color = MaterialTheme.colorScheme.secondary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                modelo.registrarUsuario(nombre, context)
                alIngresar()
            },
            enabled = aceptoTerminos && nombre.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("INGRESAR A LA RED")
        }
    }
}

@Composable
fun VistaTerminos(alCerrar: () -> Unit) {
    Dialog(onDismissRequest = alCerrar) {
        Card(modifier = Modifier.fillMaxWidth().height(400.dp).padding(16.dp)) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Términos del Experimento", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    Text("1. Esta app es parte de una Tesis.\n2. Usa Bluetooth y WiFi intensivamente.\n3. Los mensajes no están encriptados.")
                }
                Button(onClick = alCerrar, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
            }
        }
    }
}