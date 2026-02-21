package com.example.gestionrutas.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.gestionrutas.data.Ruta
import com.example.gestionrutas.utils.GpxUtils
import com.example.gestionrutas.viewmodel.UbicacionViewModel
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun RoutesScreen(
    viewModel: UbicacionViewModel,
    onRutaClick: (Long) -> Unit = {}
) {
    val rutas by viewModel.obtenerTodasLasRutas().collectAsState(initial = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showInfoDialog by remember { mutableStateOf(false) }

    // Launcher para seleccionar e importar archivo GPX
    val gpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            scope.launch {
                try {
                    // Copiar archivo a temporal
                    val inputStream = context.contentResolver.openInputStream(uri)
                    val tempFile = java.io.File(context.cacheDir, "temp_import.gpx")
                    inputStream?.use { input ->
                        tempFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }

                    // Parsear e importar GPX
                    val rutaImportada = GpxUtils.importarRutaDesdeGpx(tempFile)
                    if (rutaImportada != null) {
                        viewModel.importarRutaDesdeGpx(
                            rutaImportada.nombre,
                            rutaImportada.puntos,
                            rutaImportada.waypoints
                        )
                        Toast.makeText(context, "Ruta importada: ${rutaImportada.nombre}", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, "Error al leer el archivo GPX", Toast.LENGTH_SHORT).show()
                    }

                    tempFile.delete()
                } catch (e: Exception) {
                    Toast.makeText(context, "Error al importar: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Diálogo informativo sobre importación GPX
    if (showInfoDialog) {
        DialogoInfoImportacion(
            onDismiss = { showInfoDialog = false },
            onConfirm = {
                showInfoDialog = false
                gpxLauncher.launch("*/*")
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
        Text(
            text = "Rutas Guardadas",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (rutas.isEmpty()) {
            Text(
                text = "No hay rutas guardadas todavía",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(rutas) { ruta ->
                    RutaItem(
                        ruta = ruta,
                        onClick = { onRutaClick(ruta.id) }
                    )
                }
            }
        }
    }

        // Botón flotante para importar GPX
        FloatingActionButton(
            onClick = { showInfoDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Importar GPX")
        }
    }
}

@Composable
fun RutaItem(ruta: Ruta, onClick: () -> Unit = {}) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = ruta.nombre,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Distancia",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.2f km", ruta.distancia / 1000),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Column {
                    Text(
                        text = "Duración",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatearTiempo(ruta.duracion),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Column {
                    Text(
                        text = "Velocidad Media",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = String.format(Locale.getDefault(), "%.2f km/h", ruta.velocidadMedia),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

private fun formatearTiempo(milisegundos: Long): String {
    val horas = TimeUnit.MILLISECONDS.toHours(milisegundos)
    val minutos = TimeUnit.MILLISECONDS.toMinutes(milisegundos) - TimeUnit.HOURS.toMinutes(horas)
    val segundos = TimeUnit.MILLISECONDS.toSeconds(milisegundos) -
                   TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(milisegundos))

    return when {
        horas > 0 -> String.format(Locale.getDefault(), "%02d:%02d:%02d", horas, minutos, segundos)
        else -> String.format(Locale.getDefault(), "%02d:%02d", minutos, segundos)
    }
}