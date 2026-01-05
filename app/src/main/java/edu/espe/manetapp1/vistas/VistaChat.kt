package edu.espe.manetapp1.vistas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
// IMPORTANTE:
import edu.espe.manetapp1.vistasModelos.VistaModeloChat
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VistaChat(
    modelo: VistaModeloChat, // Nombre de clase en español
    nombreDestino: String,
    alVolver: () -> Unit
) {
    val mensajes by modelo.mensajes.collectAsState()
    var texto by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(mensajes.size) {
        if (mensajes.isNotEmpty()) listState.animateScrollToItem(mensajes.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(nombreDestino) },
                navigationIcon = { TextButton(onClick = alVolver) { Text("< Atrás") } }
            )
        }
    ) { p ->
        Column(modifier = Modifier.padding(p).fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).padding(8.dp)) {
                items(mensajes) { m ->
                    val alineacion = if (m.esMio) Alignment.End else Alignment.Start
                    val colorFondo = if (m.esMio) Color(0xFFDCF8C6) else Color.White

                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = alineacion) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = colorFondo),
                            modifier = Modifier.padding(4.dp).widthIn(max = 280.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(m.texto)
                                Text(
                                    text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.timestamp)),
                                    fontSize = 10.sp, color = Color.Gray, modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }
            Divider()
            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = texto,
                    onValueChange = { if (it.length <= 140) texto = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Mensaje...") }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (texto.isNotBlank()) {
                            modelo.enviarMensaje(texto)
                            texto = ""
                        }
                    }
                ) {
                    Text("Enviar")
                }
            }
        }
    }
}