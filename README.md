# GestionRutas

- **Módulo**: PMDM - Programación Multimedia y Dispositivos Móviles
- **Curso**: 2025-2026
- **Centro**: IES Juan Bosco
- **Alumno/s**: Roberto
- **Fecha**: 21/02/2026

---

## 📋 Descripción

**GestionRutas** es una aplicación Android diseñada para registrar y gestionar rutas de actividad física al aire libre (senderismo, running, ciclismo, etc.). Resuelve la necesidad de tener un diario de rutas portable y completamente offline, sin depender de servicios de terceros ni suscripciones.

Va dirigida a cualquier persona aficionada al deporte al aire libre que quiera llevar un registro detallado de sus salidas: distancia recorrida, tiempo empleado, velocidad media, altitud y desnivel. También permite enriquecer cada ruta con puntos de interés geolocalizados (waypoints) a los que se puede añadir descripción y fotografía.

Toda la información se almacena localmente en el dispositivo mediante **Room** (SQLite) y se visualiza sobre un mapa interactivo basado en **OSMDroid** (OpenStreetMap). La interfaz está construida íntegramente con **Jetpack Compose** siguiendo la arquitectura **MVVM**.

---

## 🛠️ Tecnologías utilizadas

| Tecnología | Uso |
|---|---|
| **Jetpack Compose** | Interfaz de usuario declarativa y reactiva |
| **Room (SQLite)** | Base de datos local para rutas, puntos y waypoints |
| **FusedLocationProviderClient** | Obtención de la posición GPS en tiempo real |
| **OSMDroid (OpenStreetMap)** | Mapa interactivo sin necesidad de API key |
| **ViewModel + StateFlow** | Arquitectura MVVM con estado reactivo |
| **Jetpack Navigation** | Navegación entre pantallas |
| **Coil** | Carga y visualización de imágenes en Compose |
| **Firebase (BOM 34.9.0)** | Base para integración con servicios de Google |

---

## ✅ Funcionalidades implementadas

- 📍 **Grabación de rutas GPS** con inicio, pausa y detención
- ⏱️ **Guardado automático de la ubicación** cada 10 segundos
- 📊 **Panel de métricas en tiempo real**: distancia, tiempo, velocidad media, altitud y desnivel
- 📌 **Waypoints**: añadir puntos de interés con descripción y foto opcional (cámara)
- 🗺️ **Mapa interactivo** con polilínea azul de la ruta y marcadores rojos de waypoints
- 📋 **Listado de rutas guardadas** con nombre, distancia, duración y velocidad
- 🔍 **Vista de detalle de ruta** con mapa y estadísticas completas
- 📤 **Exportación de rutas en formato GPX**
- 📥 **Importación de archivos GPX** desde aplicaciones externas (p. ej. Wikiloc)
- ⛰️ **Registro de altitud**, desnivel positivo y negativo

---

## ❌ Funcionalidades NO implementadas (trabajo futuro)

- **Intervalo de grabación configurable**: actualmente el intervalo está fijo a 10 segundos. Se planteó hacerlo ajustable por el usuario pero no se llegó a implementar.
- **Edición y borrado de waypoints** desde la vista de detalle de ruta.
- **Selección del tipo de actividad** (senderismo, ciclismo, running…) para categorizar las rutas.
- **Soporte para proveedores de mapas alternativos** (Mapbox, Google Maps).
- **Notificación persistente en segundo plano** durante la grabación activa.

---

## 🔐 Permisos solicitados

| Permiso | Justificación |
|---|---|
| `ACCESS_FINE_LOCATION` | Obtener la posición GPS precisa para grabar la ruta |
| `ACCESS_COARSE_LOCATION` | Posición aproximada como alternativa de menor consumo |
| `INTERNET` | Cargar los tiles del mapa desde servidores OSMDroid |
| `ACCESS_NETWORK_STATE` | Comprobar la conectividad antes de cargar el mapa |
| `WRITE_EXTERNAL_STORAGE` | Guardar archivos GPX exportados en el almacenamiento externo |
| `CAMERA` | Tomar fotos al añadir waypoints a una ruta |

---

## 📦 Proceso de empaquetado y despliegue

### 1. Generación del APK firmado

#### ¿Por qué hay que firmar la app?

Android **requiere que toda aplicación esté firmada digitalmente** antes de poder instalarse. La firma:
- Identifica al desarrollador y garantiza la autoría.
- Certifica que el APK no ha sido modificado tras su creación.
- Permite al sistema gestionar actualizaciones (solo el mismo Keystore puede actualizar la app).

> ⚠️ **ADVERTENCIA CRÍTICA — El Keystore es irrecuperable.**
> Si pierdes el archivo `.jks` o sus contraseñas no podrás volver a actualizar la aplicación.
> Nunca lo subas a GitHub ni lo compartas. Haz una copia de seguridad en lugar seguro.

#### Versionado del proyecto (`app/build.gradle.kts`)

```kotlin
defaultConfig {
    applicationId = "com.example.gestionrutas"
    minSdk = 24
    targetSdk = 36
    versionCode = 1       // Entero incremental: 1, 2, 3…
    versionName = "1.0.0" // Semántico: mayor.menor.parche
}
```

#### Pasos para generar el APK (primera vez)

1. En Android Studio: **Build → Generate Signed Bundle / APK**
2. Selecciona **APK** y pulsa *Next*
3. Haz clic en **Create new...** para crear el Keystore
4. Rellena el formulario:

| Campo | Valor usado |
|---|---|
| Key store path | `app/keystore/keystore.jks` |
| Key store password | *(contraseña segura, anótala)* |
| Key alias | `gestionrutas_release` |
| Key password | *(contraseña del alias)* |
| Validity | 25 años |
| First and Last Name | Roberto |
| Organizational Unit | DAM - IES Juan Bosco |
| Organization | IES Juan Bosco |
| City / Locality | Alcázar de San Juan |
| State / Province | Ciudad Real |
| Country Code | ES |

5. Selecciona **release** como Build Variant
6. Marca **V1 (Jar Signature)** y **V2 (Full APK Signature)**
7. Haz clic en **Finish**

El APK generado queda en: `app/release/app-release.apk`

#### Seguridad del Keystore en el repositorio

El archivo `.gitignore` incluye las siguientes reglas para que el Keystore **nunca** se suba a GitHub:

```
# Keystore files
*.jks
*.keystore
keystore/
release/
```

#### Generación de versiones posteriores (actualizaciones)

1. Incrementa los valores en `build.gradle.kts`:
   ```kotlin
   versionCode = 2
   versionName = "1.1.0"
   ```
2. **Build → Generate Signed Bundle / APK**
3. Selecciona **Choose existing...** y apunta al mismo `keystore.jks`
4. Introduce las contraseñas originales y genera el nuevo APK

> Es **obligatorio** usar siempre el mismo Keystore. Usar uno diferente hace que Android trate la app como una app distinta e impide la actualización.

---

### 2. Configuración de Firebase App Distribution

#### ¿Qué es Firebase App Distribution?

Es un servicio **gratuito** de Google que permite distribuir versiones de prueba a un grupo de testers invitados por email, sin pasar por la revisión de Google Play.

| | Firebase App Distribution | Google Play Store |
|---|---|---|
| **Coste** | Gratis | 25 $ (pago único) |
| **Tiempo de revisión** | Minutos | 1-7 días |
| **Público** | Testers invitados | Público general |
| **Ideal para** | Desarrollo y testing | Lanzamiento oficial |

#### Creación del proyecto en Firebase

1. Ve a [https://console.firebase.google.com/](https://console.firebase.google.com/) e inicia sesión con tu cuenta Google.
2. Haz clic en **Agregar proyecto**.
3. Nombre del proyecto: `[PMDM] GestionRutas - Curso 2025-26`
4. Desactiva Google Analytics (no es necesario) y crea el proyecto.

#### Registro de la app Android

1. En el overview del proyecto pulsa el icono de Android.
2. Rellena:
   - **Android package name**: `com.example.gestionrutas` *(debe coincidir exactamente con el `applicationId` del `build.gradle.kts`)*
   - **App nickname**: GestionRutas
3. Descarga `google-services.json` y cópialo en la carpeta `app/` del proyecto.
4. El plugin `com.google.gms.google-services` ya está declarado en `app/build.gradle.kts`:
   ```kotlin
   id("com.google.gms.google-services")
   ```

#### Activar App Distribution y añadir al profesor como tester

1. En Firebase Console, menú lateral → **App Distribution**
2. Acepta los términos del servicio.
3. Ve a la pestaña **Testers** y añade:
   - 📧 `antoniomartinez@iesjuanbosco.es` *(profesor — **obligatorio para la evaluación**)*
   - Tu propio email para auto-testing
4. (Opcional) Crea un grupo llamado `PMDM-2026-Clase` y añade a todos los testers.

---

### 3. Subida del APK a Firebase App Distribution

1. En App Distribution haz clic en **Subir compilación**.
2. Selecciona `app/release/app-release.apk`.
3. Añade las notas de la versión:

```
## Versión 1.0.0 - Lanzamiento inicial

### Funcionalidades implementadas:
- Grabación de rutas GPS con inicio, pausa y detención
- Panel de métricas en tiempo real (distancia, tiempo, velocidad)
- Añadir waypoints con descripción y foto opcional
- Mapa OSMDroid con polilínea de la ruta y marcadores de waypoints
- Listado de rutas guardadas con estadísticas
- Exportación de rutas en formato GPX
- Importación de rutas GPX externas (ej: Wikiloc)
- Registro de altitud, desnivel positivo y negativo

### Bugs conocidos:
- La altitud GPS puede ser imprecisa en interiores
```

4. Haz clic en **Distribuir a testers** y asegúrate de que el **profesor está seleccionado**.

---

### 4. Instalación en dispositivo físico (proceso del tester)

1. El tester recibe un email de Firebase con el enlace de descarga.
2. Abre el enlace **desde el móvil** (no desde el ordenador).
3. Si no tiene la app Firebase App Distribution, se le pedirá instalarla desde Play Store.
4. Acepta la invitación y descarga el APK.
5. Android mostrará el aviso de *"instalar apps de fuentes desconocidas"*:
   - **Configuración → Apps → [Navegador/Firebase] → Instalar apps desconocidas → Permitir**
6. Instala la aplicación y comprueba que aparece en el launcher.

> ℹ️ **Aviso de Play Protect**: es **normal** que aparezca la advertencia *"Play Protect no ha comprobado esta app"*. La app es segura: está firmada digitalmente y proviene de Firebase (servicio oficial de Google). Pulsa **"Instalar de todos modos"**.

---

## 👤 Autor

[Roberto7450](https://github.com/Roberto7450)

Última actualización: 21/02/2026
Estado del proyecto: ✅ Completado — Listo para producción

