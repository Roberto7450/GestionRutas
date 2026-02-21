package com.example.gestionrutas.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "punto_ruta",
    foreignKeys = [ForeignKey(
        entity = Ruta::class,
        parentColumns = ["id"],
        childColumns = ["rutaId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["rutaId"])]
)
data class PuntoRuta(
    @PrimaryKey val id: Long = System.currentTimeMillis(),
    val rutaId: Long,
    val lat: Double,
    val lng: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val altitud: Double? = null // en metros sobre el nivel del mar
)