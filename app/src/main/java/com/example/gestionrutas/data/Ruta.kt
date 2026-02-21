package com.example.gestionrutas.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ruta")
data class Ruta(
    @PrimaryKey val id: Long = System.currentTimeMillis(),
    val nombre: String,
    val distancia: Double = 0.0, // metros
    val duracion: Long = 0L, // milisegundos
    val velocidadMedia: Double = 0.0, // km/h
    val desnivelPositivo: Double = 0.0, // metros acumulados subiendo
    val desnivelNegativo: Double = 0.0, // metros acumulados bajando
    val altitudMinima: Double? = null, // metros sobre el nivel del mar (mínima)
    val altitudMaxima: Double? = null // metros sobre el nivel del mar (máxima)
)