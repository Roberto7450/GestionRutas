package com.example.gestionrutas.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Ruta::class, PuntoRuta::class, Waypoint::class], version = 4, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun rutaDao(): RutaDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rutas_database"
                )
                    .fallbackToDestructiveMigration() // Permite recrear la BD en caso de cambio de versión
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}