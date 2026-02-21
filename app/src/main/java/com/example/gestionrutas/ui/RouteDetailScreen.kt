package com.example.gestionrutas.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import com.example.gestionrutas.utils.GpxUtils
import com.example.gestionrutas.viewmodel.UbicacionViewModel
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailScreen(
    rutaId: Long,
    viewModel: UbicacionViewModel,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var ruta by remember { mutableStateOf<com.example.gestionrutas.data.Ruta?>(null) }
    val puntos by viewModel.obtenerPuntosDeRuta(rutaId).collectAsState(initial = emptyList())
    val waypoints by viewModel.obtenerWaypointsDeRuta(rutaId).collectAsState(initial = emptyList())
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(rutaId) {
        scope.launch {
            ruta = viewModel.obtenerRutaPorId(rutaId)
        }
    }

    // Exporta la ruta a GPX y la comparte mediante Intent
    fun exportarYCompartir() {
        scope.launch {
            try {
                ruta?.let { r ->
                    Toast.makeText(context, "Exportando ruta: ${r.nombre}...", Toast.LENGTH_SHORT).show()

                    // Exportar a formato GPX
                    val archivoGpx = GpxUtils.exportarRutaAGpx(context, r, puntos, waypoints)

                    // Verificar que el archivo se creó correctamente
                    if (!archivoGpx.exists()) {
                        Toast.makeText(context, "Error: No se pudo crear el archivo GPX", Toast.LENGTH_SHORT).show()
                        return@launch
                    }

                    Toast.makeText(context, "Archivo creado: ${archivoGpx.name}", Toast.LENGTH_SHORT).show()

                    // Crear URI con FileProvider para compartir
                    val uri = try {
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            archivoGpx
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Error FileProvider: ${e.message}", Toast.LENGTH_LONG).show()
                        e.printStackTrace()
                        return@launch
                    }

                    // Intent para compartir
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/gpx+xml"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Ruta: ${r.nombre}")
                        putExtra(Intent.EXTRA_TEXT, "Te comparto mi ruta registrada con GestionRutas")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }

                    context.startActivity(Intent.createChooser(shareIntent, "Compartir ruta"))
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Error: ${e.javaClass.simpleName}: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Diálogo de confirmación para eliminar
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Eliminar ruta") },
            text = { Text("¿Estás seguro de que quieres eliminar esta ruta? Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            viewModel.eliminarRuta(rutaId)
                            showDeleteDialog = false
                            onBack()
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ruta?.nombre ?: "Detalle de Ruta") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    // Botón de compartir
                    IconButton(onClick = { exportarYCompartir() }) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartir ruta",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    // Botón de eliminar
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Eliminar ruta",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Mapa con la ruta
            Box(modifier = Modifier.weight(1f)) {
                AndroidView(
                    factory = { ctx ->
                        Configuration.getInstance().userAgentValue = ctx.packageName
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(15.0)
                        }
                    },
                    update = { mapView ->
                        mapView.overlays.clear()

                        if (puntos.isNotEmpty()) {
                            // Centrar el mapa en el primer punto
                            val primerPunto = puntos.first()
                            mapView.controller.setCenter(GeoPoint(primerPunto.lat, primerPunto.lng))

                            // Dibujar polilínea azul con los puntos de la ruta
                            val polyline = Polyline().apply {
                                setPoints(puntos.map { GeoPoint(it.lat, it.lng) })
                                outlinePaint.color = android.graphics.Color.BLUE
                                outlinePaint.strokeWidth = 8f
                            }
                            mapView.overlays.add(polyline)

                            // Añadir marcadores rojos para los waypoints
                            waypoints.forEach { wp ->
                                val marker = Marker(mapView).apply {
                                    position = GeoPoint(wp.lat, wp.lng)
                                    title = wp.descripcion
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    // Usar icono por defecto coloreado de rojo
                                    val drawable = mapView.context.getDrawable(android.R.drawable.ic_dialog_map)?.mutate()
                                    drawable?.setTint(android.graphics.Color.RED)
                                    icon = drawable
                                }
                                mapView.overlays.add(marker)
                            }

                            mapView.invalidate()
                        }
                    }
                )
            }

            // Panel con información de la ruta
            ruta?.let { r ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Información de la Ruta",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            InfoItem(
                                label = "Distancia",
                                value = String.format(Locale.getDefault(), "%.2f km", r.distancia / 1000)
                            )
                            InfoItem(
                                label = "Duración",
                                value = formatearTiempo(r.duracion)
                            )
                            InfoItem(
                                label = "Velocidad Media",
                                value = String.format(Locale.getDefault(), "%.2f km/h", r.velocidadMedia)
                            )
                        }

                        // Mostrar altitudes y desniveles si hay datos
                        if (r.altitudMinima != null && r.altitudMaxima != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                InfoItem(
                                    label = "Alt. min",
                                    value = String.format(Locale.getDefault(), "%.0f m", r.altitudMinima)
                                )
                                InfoItem(
                                    label = "Alt. max",
                                    value = String.format(Locale.getDefault(), "%.0f m", r.altitudMaxima)
                                )
                                InfoItem(
                                    label = "Desnivel",
                                    value = String.format(Locale.getDefault(),
                                        "↑%.0f ↓%.0f m", r.desnivelPositivo, r.desnivelNegativo)
                                )
                            }
                        }

                        if (waypoints.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            Text(
                                text = "Puntos de interés: ${waypoints.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            // Mostrar waypoints con fotos
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(waypoints) { waypoint ->
                                    WaypointCard(waypoint)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WaypointCard(waypoint: com.example.gestionrutas.data.Waypoint) {
    Card(
        modifier = Modifier
            .width(200.dp)
            .height(150.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Mostrar foto si existe
            waypoint.fotoPath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    Image(
                        painter = rememberAsyncImagePainter(file),
                        contentDescription = waypoint.descripcion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Descripción
            Text(
                text = waypoint.descripcion,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(8.dp),
                maxLines = 2
            )
        }
    }
}

@Composable
private fun InfoItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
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