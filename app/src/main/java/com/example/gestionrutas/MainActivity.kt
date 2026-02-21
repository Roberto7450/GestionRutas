package com.example.gestionrutas

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.example.gestionrutas.ui.MainScreen
import com.example.gestionrutas.ui.theme.GestionRutasTheme
import com.example.gestionrutas.viewmodel.UbicacionViewModel

class MainActivity : ComponentActivity() {

    private val ubicacionViewModel: UbicacionViewModel by viewModels()

    private var showRationaleDialog by mutableStateOf(false)

    // Launcher para solicitar permisos de ubicación
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                // Permiso concedido
            } else {
                // Permiso denegado
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        verificarYPedirPermisosDeUbicacion()

        setContent {
            GestionRutasTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(ubicacionViewModel)

                    // Diálogo explicativo si el permiso requiere justificación
                    if (showRationaleDialog) {
                        AlertDialog(
                            onDismissRequest = { showRationaleDialog = false },
                            title = { Text("Permiso de ubicación necesario") },
                            text = { Text("Esta app necesita tu ubicación para registrar rutas y mostrarte en el mapa.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    showRationaleDialog = false
                                    requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }) { Text("Aceptar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showRationaleDialog = false }) { Text("Cancelar") }
                            }
                        )
                    }
                }
            }
        }
    }

    // Verifica y solicita permisos de ubicación si es necesario
    private fun verificarYPedirPermisosDeUbicacion() {
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permiso ya concedido
            }
            shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) -> {
                showRationaleDialog = true
            }
            else -> {
                requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }
}