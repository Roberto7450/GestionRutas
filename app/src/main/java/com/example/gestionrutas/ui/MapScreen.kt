package com.example.gestionrutas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.gestionrutas.data.Ruta
import com.example.gestionrutas.data.Waypoint
import com.example.gestionrutas.viewmodel.UbicacionViewModel
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun MapScreen(viewModel: UbicacionViewModel) {
    val scope = rememberCoroutineScope()
    val isRecording by viewModel.estaGrabando.collectAsState()
    val isPaused by viewModel.estaPausado.collectAsState()
    val currentRutaId by viewModel.rutaIdActual.collectAsState()
    var showSaveDialog by remember { mutableStateOf(false) }
    var showWaypointDialog by remember { mutableStateOf(false) }

    // Estados de métricas en tiempo real
    val tiempoTranscurrido by viewModel.tiempoTranscurrido.collectAsState()
    val distanciaAcumulada by viewModel.distanciaAcumulada.collectAsState()
    val desnivelPositivo by viewModel.desnivelPositivo.collectAsState()
    val desnivelNegativo by viewModel.desnivelNegativo.collectAsState()
    val ubicacionActual by viewModel.ubicacionActual.collectAsState()
    val altitudActual = ubicacionActual?.altitud

    // Observar waypoints para mostrarlos en el mapa durante la grabación
    val waypointsActuales by remember(currentRutaId) {
        currentRutaId?.let { viewModel.obtenerWaypointsDeRuta(it) }
            ?: kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    // Observar puntos para dibujar la polilínea en tiempo real
    val puntosRutaActual by viewModel.puntosRutaActual.collectAsState()

    // Calcular velocidad media en tiempo real
    val velocidadMedia = remember(distanciaAcumulada, tiempoTranscurrido) {
        if (tiempoTranscurrido > 0) {
            (distanciaAcumulada / 1000) / (tiempoTranscurrido / 3600000.0)
        } else {
            0.0
        }
    }

    // Formatear tiempo a MM:SS
    val tiempoFormateado = remember(tiempoTranscurrido) {
        String.format(
            Locale.getDefault(),
            "%02d:%02d",
            TimeUnit.MILLISECONDS.toMinutes(tiempoTranscurrido),
            TimeUnit.MILLISECONDS.toSeconds(tiempoTranscurrido) -
                    TimeUnit.MINUTES.toSeconds(TimeUnit.MILLISECONDS.toMinutes(tiempoTranscurrido))
        )
    }


    // Diálogo para añadir waypoint
    if (showWaypointDialog) {
        DialogoAgregarWaypoint(
            onDismiss = { showWaypointDialog = false },
            onConfirm = { descripcion, fotoPath ->
                currentRutaId?.let { rutaId ->
                    viewModel.obtenerUbicacionActual { ubicacion ->
                        if (ubicacion != null) {
                            val waypoint = Waypoint(
                                rutaId = rutaId,
                                lat = ubicacion.lat,
                                lng = ubicacion.lng,
                                descripcion = descripcion,
                                fotoPath = fotoPath
                            )
                            viewModel.guardarWaypoint(waypoint)
                        }
                    }
                }
            }
        )
    }

    // Diálogo para guardar o descartar la ruta
    if (showSaveDialog) {
        DialogoGuardarRuta(
            onDismiss = { showSaveDialog = false },
            onConfirm = { nombre ->
                scope.launch {
                    currentRutaId?.let { id ->
                        // Capturar métricas antes de detener la grabación
                        val distanciaFinal = viewModel.distanciaAcumulada.value
                        val duracionFinal = viewModel.tiempoTranscurrido.value
                        val desnivelPosFinal = viewModel.desnivelPositivo.value
                        val desnivelNegFinal = viewModel.desnivelNegativo.value
                        val altMinFinal = viewModel.altitudMinima.value
                        val altMaxFinal = viewModel.altitudMaxima.value
                        val velocidadFinal = if (duracionFinal > 0) {
                            (distanciaFinal / 1000) / (duracionFinal / 3600000.0)
                        } else 0.0

                        // Detener la grabación
                        viewModel.detenerGrabacionRuta()

                        // Actualizar la ruta con las métricas finales
                        val ruta = viewModel.obtenerRutaPorId(id)
                        ruta?.let { r ->
                            val rutaActualizada = r.copy(
                                nombre = nombre,
                                distancia = distanciaFinal,
                                duracion = duracionFinal,
                                velocidadMedia = velocidadFinal,
                                desnivelPositivo = desnivelPosFinal,
                                desnivelNegativo = desnivelNegFinal,
                                altitudMinima = altMinFinal,
                                altitudMaxima = altMaxFinal
                            )
                            viewModel.actualizarRuta(rutaActualizada)
                        }
                    }
                    showSaveDialog = false
                }
            },
            onDiscard = {
                scope.launch {
                    currentRutaId?.let { id ->
                        viewModel.descartarRuta(id)
                    }
                    showSaveDialog = false
                }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                factory = { ctx ->
                    Configuration.getInstance().userAgentValue = ctx.packageName
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(15.0)

                        // Centrar mapa en ubicación inicial
                        viewModel.obtenerUbicacionActual { ubicacion ->
                            if (ubicacion != null) {
                                val geoPoint = GeoPoint(ubicacion.lat, ubicacion.lng)
                                controller.setCenter(geoPoint)
                            }
                        }
                    }
                },
                update = { mapView ->
                    mapView.overlays.clear()

                    // Dibujar polilínea azul de la ruta en tiempo real
                    if (isRecording && puntosRutaActual.size >= 2) {
                        val polyline = org.osmdroid.views.overlay.Polyline()
                        polyline.setPoints(puntosRutaActual.map { GeoPoint(it.lat, it.lng) })
                        polyline.outlinePaint.color = android.graphics.Color.BLUE
                        polyline.outlinePaint.strokeWidth = 8f
                        mapView.overlays.add(polyline)
                    }

                    // Marcador de ubicación actual
                    ubicacionActual?.let { ubicacion ->
                        val geoPoint = GeoPoint(ubicacion.lat, ubicacion.lng)

                        // Centrar mapa durante la grabación
                        if (isRecording) {
                            mapView.controller.setCenter(geoPoint)
                        }

                        // Añadir marcador de ubicación
                        val marker = org.osmdroid.views.overlay.Marker(mapView)
                        marker.position = geoPoint
                        marker.setAnchor(org.osmdroid.views.overlay.Marker.ANCHOR_CENTER, org.osmdroid.views.overlay.Marker.ANCHOR_CENTER)
                        marker.title = "Tu ubicación"
                        marker.icon = mapView.context.getDrawable(android.R.drawable.ic_menu_mylocation)
                        mapView.overlays.add(marker)
                    }

                    // Marcadores de waypoints durante la grabación
                    if (isRecording && waypointsActuales.isNotEmpty()) {
                        waypointsActuales.forEach { waypoint ->
                            val markerWaypoint = org.osmdroid.views.overlay.Marker(mapView)
                            markerWaypoint.position = GeoPoint(waypoint.lat, waypoint.lng)
                            markerWaypoint.setAnchor(org.osmdroid.views.overlay.Marker.ANCHOR_CENTER, org.osmdroid.views.overlay.Marker.ANCHOR_BOTTOM)
                            markerWaypoint.title = waypoint.descripcion

                            // Icono rojo para waypoints
                            val drawable = mapView.context.getDrawable(android.R.drawable.ic_dialog_map)?.mutate()
                            drawable?.setTint(android.graphics.Color.RED)
                            markerWaypoint.icon = drawable

                            mapView.overlays.add(markerWaypoint)
                        }
                    }

                    mapView.invalidate()
                }
            )
        }

        if (isRecording) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp)
            ) {
                Text(
                    if (isPaused) "Ruta pausada" else "Grabando ruta...",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isPaused) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text("Distancia: ${String.format(Locale.getDefault(), "%.1f", distanciaAcumulada)} m")
                Text("Tiempo: $tiempoFormateado")
                Text("Velocidad media: ${String.format(Locale.getDefault(), "%.2f", velocidadMedia)} km/h")

                // Mostrar altitud actual si está disponible
                altitudActual?.let { alt ->
                    Text("Altitud actual: ${String.format(Locale.getDefault(), "%.0f", alt)} m")
                }

                // Mostrar desniveles acumulados
                if (desnivelPositivo > 0.0 || desnivelNegativo > 0.0) {
                    Text("Desnivel: ↑ ${String.format(Locale.getDefault(), "%.1f", desnivelPositivo)} m  " +
                         "↓ ${String.format(Locale.getDefault(), "%.1f", desnivelNegativo)} m")
                }
            }
        }

        // Botones de control de grabación
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Botón Iniciar/Pausar/Seguir
            Button(
                onClick = {
                    if (!isRecording) {
                        scope.launch {
                            val nuevaRuta = Ruta(
                                nombre = "Ruta temporal ${System.currentTimeMillis()}"
                            )
                            val id = viewModel.crearRuta(nuevaRuta)
                            viewModel.iniciarGrabacionRuta(id)
                        }
                    } else {
                        if (isPaused) {
                            viewModel.reanudarGrabacionRuta()
                        } else {
                            viewModel.pausarGrabacionRuta()
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    when {
                        !isRecording -> "Iniciar Ruta"
                        isPaused -> "Seguir"
                        else -> "Pausar"
                    }
                )
            }

            // Botón Detener (solo visible durante grabación)
            if (isRecording) {
                Button(
                    onClick = { showSaveDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Detener")
                }
            }

            // Botón Waypoint (solo visible durante grabación)
            if (isRecording) {
                Button(
                    onClick = { showWaypointDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text("Waypoint")
                }
            }
        }
    }
}