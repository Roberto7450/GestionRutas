package com.example.gestionrutas.utils

import android.content.Context
import com.example.gestionrutas.data.PuntoRuta
import com.example.gestionrutas.data.Ruta
import com.example.gestionrutas.data.Waypoint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object GpxUtils {

    // Exporta una ruta completa a formato GPX
    fun exportarRutaAGpx(
        context: Context,
        ruta: Ruta,
        puntos: List<PuntoRuta>,
        waypoints: List<Waypoint>
    ): File {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        // Sanitizar el nombre del archivo eliminando caracteres no válidos
        val nombreSanitizado = ruta.nombre
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .take(50)
        val fileName = "ruta_${nombreSanitizado}_$timestamp.gpx"
        val file = File(context.filesDir, fileName)

        try {
            val gpxContent = generarContenidoGpx(ruta, puntos, waypoints)

            FileOutputStream(file).use { output ->
                output.write(gpxContent.toByteArray())
            }

            return file
        } catch (e: Exception) {
            e.printStackTrace()
            throw e
        }
    }

    // Genera el contenido XML del archivo GPX
    private fun generarContenidoGpx(
        ruta: Ruta,
        puntos: List<PuntoRuta>,
        waypoints: List<Waypoint>
    ): String {
        val sb = StringBuilder()

        // Cabecera XML del GPX
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<gpx version=\"1.1\" creator=\"GestionRutas\" ")
        sb.append("xmlns=\"http://www.topografix.com/GPX/1/1\" ")
        sb.append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" ")
        sb.append("xsi:schemaLocation=\"http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd\">\n")

        // Metadatos de la ruta
        sb.append("  <metadata>\n")
        sb.append("    <name>${escaparXml(ruta.nombre)}</name>\n")
        sb.append("    <time>${formatearFechaIso(ruta.id)}</time>\n")
        sb.append("  </metadata>\n")

        // Waypoints (puntos de interés con descripción)
        waypoints.forEach { wp ->
            sb.append("  <wpt lat=\"${wp.lat}\" lon=\"${wp.lng}\">\n")
            sb.append("    <name>${escaparXml(wp.descripcion)}</name>\n")
            sb.append("  </wpt>\n")
        }

        // Track (secuencia de puntos de la ruta)
        if (puntos.isNotEmpty()) {
            sb.append("  <trk>\n")
            sb.append("    <name>${escaparXml(ruta.nombre)}</name>\n")
            sb.append("    <trkseg>\n")

            puntos.forEach { punto ->
                sb.append("      <trkpt lat=\"${punto.lat}\" lon=\"${punto.lng}\">\n")
                punto.altitud?.let { alt ->
                    sb.append("        <ele>$alt</ele>\n")
                }
                sb.append("        <time>${formatearFechaIso(punto.timestamp)}</time>\n")
                sb.append("      </trkpt>\n")
            }

            sb.append("    </trkseg>\n")
            sb.append("  </trk>\n")
        }

        sb.append("</gpx>")

        return sb.toString()
    }

    // Importa una ruta desde un archivo GPX
    fun importarRutaDesdeGpx(file: File): RutaImportada? {
        return try {
            val contenido = file.readText()
            parsearGpx(contenido, file.name)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    // Parsea el contenido XML de un archivo GPX
    private fun parsearGpx(contenido: String, nombreArchivo: String): RutaImportada {
        val puntos = mutableListOf<PuntoRutaImportado>()
        val waypoints = mutableListOf<WaypointImportado>()
        var nombreRuta = nombreArchivo.replace(".gpx", "")

        // Extraer nombre de la ruta del GPX
        val nombreMatch = Regex("<name>(.+?)</name>").find(contenido)
        nombreMatch?.let {
            nombreRuta = it.groupValues[1]
        }

        // Extraer waypoints usando regex
        val wptPattern = Regex("<wpt lat=\"([^\"]+)\" lon=\"([^\"]+)\">.*?<name>(.+?)</name>.*?</wpt>", RegexOption.DOT_MATCHES_ALL)
        wptPattern.findAll(contenido).forEach { match ->
            val lat = match.groupValues[1].toDoubleOrNull() ?: return@forEach
            val lng = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            val nombre = match.groupValues[3]
            waypoints.add(WaypointImportado(lat, lng, nombre))
        }

        // Extraer puntos del track usando regex
        val trkptPattern = Regex("<trkpt lat=\"([^\"]+)\" lon=\"([^\"]+)\">.*?(?:<ele>([^<]+)</ele>)?.*?</trkpt>", RegexOption.DOT_MATCHES_ALL)
        trkptPattern.findAll(contenido).forEach { match ->
            val lat = match.groupValues[1].toDoubleOrNull() ?: return@forEach
            val lng = match.groupValues[2].toDoubleOrNull() ?: return@forEach
            val altitud = match.groupValues[3].toDoubleOrNull()
            puntos.add(PuntoRutaImportado(lat, lng, altitud))
        }

        return RutaImportada(nombreRuta, puntos, waypoints)
    }

    // Escapa caracteres especiales para XML
    private fun escaparXml(texto: String): String {
        return texto
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    // Formatea timestamp a formato ISO 8601
    private fun formatearFechaIso(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(timestamp))
    }
}

// Clases auxiliares para la importación de GPX
data class RutaImportada(
    val nombre: String,
    val puntos: List<PuntoRutaImportado>,
    val waypoints: List<WaypointImportado>
)

data class PuntoRutaImportado(
    val lat: Double,
    val lng: Double,
    val altitud: Double?
)

data class WaypointImportado(
    val lat: Double,
    val lng: Double,
    val descripcion: String
)