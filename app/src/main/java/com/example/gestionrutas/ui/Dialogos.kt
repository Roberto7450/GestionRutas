package com.example.gestionrutas.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.rememberAsyncImagePainter
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// Diálogo para añadir un waypoint con descripción y foto opcional
@Composable
fun DialogoAgregarWaypoint(
    onDismiss: () -> Unit,
    onConfirm: (descripcion: String, fotoPath: String?) -> Unit
) {
    var descripcion by remember { mutableStateOf("") }
    var fotoUri by remember { mutableStateOf<Uri?>(null) }
    var fotoFile by remember { mutableStateOf<File?>(null) }
    val context = LocalContext.current

    // Launcher para capturar foto con la cámara
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && fotoFile != null) {
            fotoUri = Uri.fromFile(fotoFile)
        }
    }

    // Launcher para solicitar permiso de cámara
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val photoFile = createImageFile(context)
            fotoFile = photoFile
            val photoUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            cameraLauncher.launch(photoUri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Añadir Waypoint") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3
                )

                Button(
                    onClick = {
                        when (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        )) {
                            android.content.pm.PackageManager.PERMISSION_GRANTED -> {
                                // Crear archivo para la foto
                                val photoFile = createImageFile(context)
                                fotoFile = photoFile
                                val photoUri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    photoFile
                                )
                                cameraLauncher.launch(photoUri)
                            }
                            else -> {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Tomar foto")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tomar foto (opcional)")
                }

                fotoUri?.let { uri ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Image(
                            painter = rememberAsyncImagePainter(uri),
                            contentDescription = "Vista previa",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (descripcion.isNotBlank()) {
                        // Pasar la ruta absoluta del archivo, no la del Uri
                        onConfirm(descripcion, fotoFile?.absolutePath)
                        onDismiss()
                    }
                },
                enabled = descripcion.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

// Diálogo para guardar o descartar una ruta grabada
@Composable
fun DialogoGuardarRuta(
    onDismiss: () -> Unit,
    onConfirm: (nombre: String) -> Unit,
    onDiscard: () -> Unit
) {
    var nombreRuta by remember {
        mutableStateOf("Ruta ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guardar Ruta") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("¿Deseas guardar esta ruta?")
                OutlinedTextField(
                    value = nombreRuta,
                    onValueChange = { if (it.length <= 30) nombreRuta = it },
                    label = { Text("Nombre de la ruta") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    supportingText = { Text("${nombreRuta.length}/30") }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (nombreRuta.isNotBlank()) {
                        onConfirm(nombreRuta)
                        onDismiss()
                    }
                },
                enabled = nombreRuta.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    onDiscard()
                    onDismiss()
                }) {
                    Text("Descartar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                TextButton(onClick = onDismiss) {
                    Text("Cancelar")
                }
            }
        }
    )
}

// Crea un archivo temporal para guardar la foto del waypoint
private fun createImageFile(context: Context): File {
    val timeStamp: String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    val storageDir: File = context.filesDir
    return File.createTempFile(
        "WAYPOINT_${timeStamp}_",
        ".jpg",
        storageDir
    )
}

// Diálogo informativo sobre la importación de archivos GPX
@Composable
fun DialogoInfoImportacion(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Importar rutas GPX") },
        text = {
            Column {
                Text("Puedes importar rutas desde archivos GPX descargados de otras apps como Wikiloc.")
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Seleccionar archivo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}