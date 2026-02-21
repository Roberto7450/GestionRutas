package com.example.gestionrutas.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gestionrutas.data.AppDatabase
import com.example.gestionrutas.data.PuntoRuta
import com.example.gestionrutas.data.Repository
import com.example.gestionrutas.data.Ruta
import com.example.gestionrutas.data.Waypoint
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class UbicacionViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: Repository
    private var fusedLocationClient: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(application)

    // Estados reactivos para métricas de la ruta en tiempo real
    private val _tiempoTranscurrido = MutableStateFlow(0L) // Milisegundos
    val tiempoTranscurrido: StateFlow<Long> = _tiempoTranscurrido

    private val _distanciaAcumulada = MutableStateFlow(0.0) // Metros
    val distanciaAcumulada: StateFlow<Double> = _distanciaAcumulada

    private val _desnivelPositivo = MutableStateFlow(0.0) // Metros ascendidos
    val desnivelPositivo: StateFlow<Double> = _desnivelPositivo

    private val _desnivelNegativo = MutableStateFlow(0.0) // Metros descendidos
    val desnivelNegativo: StateFlow<Double> = _desnivelNegativo

    private val _altitudMinima = MutableStateFlow<Double?>(null) // Metros sobre nivel del mar
    val altitudMinima: StateFlow<Double?> = _altitudMinima

    private val _altitudMaxima = MutableStateFlow<Double?>(null) // Metros sobre nivel del mar
    val altitudMaxima: StateFlow<Double?> = _altitudMaxima

    // Estado de la ubicación actual del usuario
    private val _ubicacionActual = MutableStateFlow<Ubicacion?>(null)
    val ubicacionActual: StateFlow<Ubicacion?> = _ubicacionActual

    // Estados de control de grabación
    private val _estaGrabando = MutableStateFlow(false)
    val estaGrabando: StateFlow<Boolean> = _estaGrabando

    private val _estaPausado = MutableStateFlow(false)
    val estaPausado: StateFlow<Boolean> = _estaPausado

    private val _rutaIdActual = MutableStateFlow<Long?>(null)
    val rutaIdActual: StateFlow<Long?> = _rutaIdActual

    // Lista de puntos de la ruta actual para dibujar la polilínea en tiempo real
    private val _puntosRutaActual = MutableStateFlow<List<PuntoRuta>>(emptyList())
    val puntosRutaActual: StateFlow<List<PuntoRuta>> = _puntosRutaActual

    // Variables de control interno
    private var isRecording = false
    private var recordingJob: Job? = null // Job para guardar ubicaciones cada 10s
    private var metricasJob: Job? = null // Job para actualizar el temporizador cada 1s
    private var ubicacionJob: Job? = null // Job para actualizar ubicación continua
    private var ultimoPunto: PuntoRuta? = null // Para calcular distancias entre puntos

    init {
        val rutaDao = AppDatabase.getDatabase(application).rutaDao()
        repository = Repository(rutaDao)

        // Iniciar actualización continua de ubicación en segundo plano
        iniciarActualizacionUbicacion()
    }

    override fun onCleared() {
        detenerGrabacionRuta()
        ubicacionJob?.cancel()
        super.onCleared()
    }

    // Actualiza la ubicación cada 10 segundos mientras la app está activa
    private fun iniciarActualizacionUbicacion() {
        ubicacionJob = viewModelScope.launch {
            while (true) {
                obtenerUbicacionActual { _ ->
                    // La ubicación se actualiza automáticamente en _ubicacionActual
                }
                delay(10_000)
            }
        }
    }

    // Inicia la grabación de una ruta con dos temporizadores paralelos
    fun iniciarGrabacionRuta(rutaId: Long) {
        if (isRecording) return

        // Inicializar estados
        isRecording = true
        _estaGrabando.value = true
        _rutaIdActual.value = rutaId
        _puntosRutaActual.value = emptyList()
        ultimoPunto = null
        _tiempoTranscurrido.value = 0L
        _distanciaAcumulada.value = 0.0
        _desnivelPositivo.value = 0.0
        _desnivelNegativo.value = 0.0
        _altitudMinima.value = null
        _altitudMaxima.value = null

        // Temporizador 1: Actualiza el tiempo transcurrido cada segundo
        metricasJob = viewModelScope.launch {
            while (isRecording) {
                delay(1000)
                if (!_estaPausado.value) {
                    _tiempoTranscurrido.value += 1000
                }
            }
        }

        // Temporizador 2: Guarda la ubicación cada 10 segundos
        recordingJob = viewModelScope.launch {
            while (isRecording) {
                if (!_estaPausado.value) {
                    obtenerUbicacionActual { ubicacion ->
                        if (ubicacion != null) {
                            val nuevoPunto = PuntoRuta(
                                rutaId = rutaId,
                                lat = ubicacion.lat,
                                lng = ubicacion.lng,
                                timestamp = System.currentTimeMillis(),
                                altitud = ubicacion.altitud
                            )
                            guardarPuntoRuta(nuevoPunto)

                            // Añadir punto a la lista para dibujar la polilínea en tiempo real
                            _puntosRutaActual.value = _puntosRutaActual.value + nuevoPunto

                            // Actualizar altitud mínima y máxima
                            nuevoPunto.altitud?.let { alt ->
                                if (_altitudMinima.value == null || alt < _altitudMinima.value!!) {
                                    _altitudMinima.value = alt
                                }
                                if (_altitudMaxima.value == null || alt > _altitudMaxima.value!!) {
                                    _altitudMaxima.value = alt
                                }
                            }

                            // Calcular distancia acumulada usando fórmula de Haversine
                            ultimoPunto?.let { anterior ->
                                val dist = calcularDistancia(anterior, nuevoPunto)
                                _distanciaAcumulada.value += dist

                                // Calcular desnivel positivo y negativo
                                if (anterior.altitud != null && nuevoPunto.altitud != null) {
                                    val desnivel = nuevoPunto.altitud - anterior.altitud
                                    if (desnivel > 0) {
                                        _desnivelPositivo.value += desnivel
                                    } else {
                                        _desnivelNegativo.value += kotlin.math.abs(desnivel)
                                    }
                                }
                            }
                            ultimoPunto = nuevoPunto
                        }
                    }
                }
                delay(10_000)
            }
        }
    }

    // Detiene la grabación y limpia todos los estados
    fun detenerGrabacionRuta() {
        isRecording = false
        _estaGrabando.value = false
        _estaPausado.value = false
        _rutaIdActual.value = null
        _puntosRutaActual.value = emptyList()

        recordingJob?.cancel()
        recordingJob = null
        metricasJob?.cancel()
        metricasJob = null

        ultimoPunto = null
    }

    // Pausa la grabación (detiene temporizadores pero mantiene el estado)
    fun pausarGrabacionRuta() {
        _estaPausado.value = true
    }

    // Reanuda la grabación después de una pausa
    fun reanudarGrabacionRuta() {
        _estaPausado.value = false
    }

    // Descarta la ruta sin guardarla y elimina todos sus datos
    suspend fun descartarRuta(rutaId: Long) {
        isRecording = false
        _estaGrabando.value = false
        _estaPausado.value = false
        _rutaIdActual.value = null
        _puntosRutaActual.value = emptyList()

        recordingJob?.cancel()
        recordingJob = null
        metricasJob?.cancel()
        metricasJob = null

        ultimoPunto = null

        // Eliminar la ruta temporal y todos sus datos asociados
        repository.eliminarRuta(rutaId)
    }

    // Crea una nueva ruta en la base de datos y devuelve su ID
    suspend fun crearRuta(ruta: Ruta): Long {
        return repository.insertarRuta(ruta)
    }

    // Guarda un waypoint asociado a una ruta
    fun guardarWaypoint(waypoint: Waypoint) {
        viewModelScope.launch {
            repository.guardarWaypoint(waypoint)
        }
    }

    // Actualiza los datos de una ruta existente
    fun actualizarRuta(ruta: Ruta) {
        viewModelScope.launch {
            repository.actualizarRuta(ruta)
        }
    }

    // Elimina una ruta y todos sus datos asociados
    fun eliminarRuta(rutaId: Long) {
        viewModelScope.launch {
            repository.eliminarRuta(rutaId)
        }
    }

    // Obtiene la ubicación actual del dispositivo usando FusedLocationProvider
    @SuppressLint("MissingPermission")
    fun obtenerUbicacionActual(callback: (Ubicacion?) -> Unit) {
        if (ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            // Solicitar ubicación en tiempo real con alta precisión
            val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                1000
            ).setMaxUpdates(1).build()

            val locationCallback = object : com.google.android.gms.location.LocationCallback() {
                override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                    result.lastLocation?.let {
                        val ubi = Ubicacion(
                            lat = it.latitude,
                            lng = it.longitude,
                            altitud = if (it.hasAltitude()) it.altitude else null
                        )
                        _ubicacionActual.value = ubi
                        callback(ubi)
                    } ?: run {
                        // Fallback: intentar con última ubicación conocida
                        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                            if (location != null) {
                                val ubi = Ubicacion(
                                    lat = location.latitude,
                                    lng = location.longitude,
                                    altitud = if (location.hasAltitude()) location.altitude else null
                                )
                                _ubicacionActual.value = ubi
                                callback(ubi)
                            } else {
                                callback(null)
                            }
                        }
                    }
                    fusedLocationClient.removeLocationUpdates(this)
                }
            }

            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                android.os.Looper.getMainLooper()
            )
        } else {
            callback(null)
        }
    }

    // Guarda un punto de ruta en la base de datos
    private fun guardarPuntoRuta(punto: PuntoRuta) {
        viewModelScope.launch {
            repository.guardarPuntoRuta(punto)
        }
    }

    // Calcula la distancia entre dos puntos usando la fórmula de Haversine
    private fun calcularDistancia(p1: PuntoRuta, p2: PuntoRuta): Double {
        val R = 6371000.0 // Radio de la Tierra en metros
        val lat1 = Math.toRadians(p1.lat)
        val lat2 = Math.toRadians(p2.lat)
        val deltaLat = Math.toRadians(p2.lat - p1.lat)
        val deltaLng = Math.toRadians(p2.lng - p1.lng)
        val a = sin(deltaLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(deltaLng / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return R * c
    }

    // Obtiene todas las rutas guardadas como Flow
    fun obtenerTodasLasRutas(): Flow<List<Ruta>> {
        return repository.obtenerTodasLasRutas()
    }

    // Obtiene los puntos de una ruta específica
    fun obtenerPuntosDeRuta(rutaId: Long): Flow<List<PuntoRuta>> {
        return repository.obtenerPuntosDeRuta(rutaId)
    }

    // Obtiene los waypoints de una ruta específica
    fun obtenerWaypointsDeRuta(rutaId: Long): Flow<List<Waypoint>> {
        return repository.obtenerWaypointsDeRuta(rutaId)
    }

    // Obtiene una ruta por su ID
    suspend fun obtenerRutaPorId(rutaId: Long): Ruta? {
        return repository.obtenerRutaPorId(rutaId)
    }

    // Importa una ruta desde un archivo GPX calculando todas las métricas
    suspend fun importarRutaDesdeGpx(
        nombre: String,
        puntosImportados: List<com.example.gestionrutas.utils.PuntoRutaImportado>,
        waypointsImportados: List<com.example.gestionrutas.utils.WaypointImportado>
    ): Long {
        val nuevaRuta = Ruta(nombre = nombre)
        val rutaId = repository.insertarRuta(nuevaRuta)

        // Variables para calcular métricas durante la inserción
        var distanciaTotal = 0.0
        var altitudMin: Double? = null
        var altitudMax: Double? = null
        var desnivelPos = 0.0
        var desnivelNeg = 0.0
        var puntoAnterior: PuntoRuta? = null

        // Insertar puntos y calcular métricas simultáneamente
        puntosImportados.forEachIndexed { index, puntoImportado ->
            val punto = PuntoRuta(
                rutaId = rutaId,
                lat = puntoImportado.lat,
                lng = puntoImportado.lng,
                timestamp = System.currentTimeMillis() + index * 1000,
                altitud = puntoImportado.altitud
            )
            repository.guardarPuntoRuta(punto)

            // Actualizar altitudes mínima y máxima
            puntoImportado.altitud?.let { alt ->
                if (altitudMin == null || alt < altitudMin!!) altitudMin = alt
                if (altitudMax == null || alt > altitudMax!!) altitudMax = alt
            }

            // Calcular distancia y desniveles
            puntoAnterior?.let { anterior ->
                distanciaTotal += calcularDistancia(anterior, punto)

                if (anterior.altitud != null && punto.altitud != null) {
                    val desnivel = punto.altitud - anterior.altitud
                    if (desnivel > 0) desnivelPos += desnivel
                    else desnivelNeg += kotlin.math.abs(desnivel)
                }
            }
            puntoAnterior = punto
        }

        // Guardar waypoints importados
        waypointsImportados.forEach { wpImportado ->
            val waypoint = Waypoint(
                rutaId = rutaId,
                lat = wpImportado.lat,
                lng = wpImportado.lng,
                descripcion = wpImportado.descripcion,
                fotoPath = null
            )
            repository.guardarWaypoint(waypoint)
        }

        // Actualizar ruta con todas las métricas calculadas
        val rutaActualizada = nuevaRuta.copy(
            id = rutaId,
            distancia = distanciaTotal,
            duracion = 0L, // GPX no incluye duración
            velocidadMedia = 0.0, // GPX no incluye velocidad
            desnivelPositivo = desnivelPos,
            desnivelNegativo = desnivelNeg,
            altitudMinima = altitudMin,
            altitudMaxima = altitudMax
        )
        repository.actualizarRuta(rutaActualizada)

        return rutaId
    }
}