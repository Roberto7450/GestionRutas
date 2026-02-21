package com.example.gestionrutas.viewmodel

data class Ubicacion(
    val lat: Double,
    val lng: Double,
    val altitud: Double? = null // en metros sobre el nivel del mar
)