package com.example.gestionrutas.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RutaDao {
    @Insert
    suspend fun insertarRuta(ruta: Ruta): Long

    @Insert
    suspend fun guardarPuntoRuta(punto: PuntoRuta)

    @Insert
    suspend fun guardarWaypoint(waypoint: Waypoint)

    @Update
    suspend fun actualizarRuta(ruta: Ruta)

    @Query("DELETE FROM ruta WHERE id = :rutaId")
    suspend fun eliminarRuta(rutaId: Long)

    @Query("DELETE FROM punto_ruta WHERE rutaId = :rutaId")
    suspend fun eliminarPuntosDeRuta(rutaId: Long)

    @Query("DELETE FROM waypoint WHERE rutaId = :rutaId")
    suspend fun eliminarWaypointsDeRuta(rutaId: Long)

    @Query("SELECT * FROM ruta ORDER BY id DESC")
    fun obtenerTodasLasRutas(): Flow<List<Ruta>>

    @Query("SELECT * FROM ruta WHERE id = :rutaId")
    suspend fun obtenerRutaPorId(rutaId: Long): Ruta?

    @Query("SELECT * FROM punto_ruta WHERE rutaId = :rutaId ORDER BY timestamp ASC")
    fun obtenerPuntosDeRuta(rutaId: Long): Flow<List<PuntoRuta>>

    @Query("SELECT * FROM waypoint WHERE rutaId = :rutaId")
    fun obtenerWaypointsDeRuta(rutaId: Long): Flow<List<Waypoint>>
}