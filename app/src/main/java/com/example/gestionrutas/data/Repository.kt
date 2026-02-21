package com.example.gestionrutas.data

import kotlinx.coroutines.flow.Flow

// Capa de abstracción entre el ViewModel y el DAO para acceso a datos
class Repository(private val rutaDao: RutaDao) {

    // Inserta una nueva ruta y devuelve su ID
    suspend fun insertarRuta(ruta: Ruta): Long = rutaDao.insertarRuta(ruta)

    // Guarda un punto de ruta
    suspend fun guardarPuntoRuta(punto: PuntoRuta) {
        rutaDao.guardarPuntoRuta(punto)
    }

    // Guarda un waypoint
    suspend fun guardarWaypoint(waypoint: Waypoint) {
        rutaDao.guardarWaypoint(waypoint)
    }

    // Actualiza una ruta existente
    suspend fun actualizarRuta(ruta: Ruta) {
        rutaDao.actualizarRuta(ruta)
    }

    // Elimina una ruta y todos sus datos relacionados
    suspend fun eliminarRuta(rutaId: Long) {
        rutaDao.eliminarPuntosDeRuta(rutaId)
        rutaDao.eliminarWaypointsDeRuta(rutaId)
        rutaDao.eliminarRuta(rutaId)
    }

    // Obtiene todas las rutas como Flow
    fun obtenerTodasLasRutas(): Flow<List<Ruta>> {
        return rutaDao.obtenerTodasLasRutas()
    }

    // Obtiene una ruta por su ID
    suspend fun obtenerRutaPorId(rutaId: Long): Ruta? {
        return rutaDao.obtenerRutaPorId(rutaId)
    }

    // Obtiene todos los puntos de una ruta
    fun obtenerPuntosDeRuta(rutaId: Long): Flow<List<PuntoRuta>> {
        return rutaDao.obtenerPuntosDeRuta(rutaId)
    }

    // Obtiene todos los waypoints de una ruta
    fun obtenerWaypointsDeRuta(rutaId: Long): Flow<List<Waypoint>> {
        return rutaDao.obtenerWaypointsDeRuta(rutaId)
    }
}