# 🛡️ SG-Guard | App Móvil de Control de Asistencia y Patrullaje + Backoffice Web

Solución punta a punta para seguridad privada (**80 vigiladores distribuidos en 15 objetivos operativos**) con operación **Offline-First**, **Android Nativo en Kotlin (API 28+)**, base de datos local encriptada **SQLite (AES-256-GCM)** y sincronización centralizada con **Supabase (PostgreSQL + REST API)**.

---

## 📂 Estructura Unificada del Proyecto

Esta carpeta es simultáneamente un **Proyecto de Android Studio** listo para abrir y compilar, y el **Backoffice Web de Supervisión**:

- **[`app/`](app/)**: Código fuente nativo de la App Móvil Android en **Kotlin** (`minSdk = 28` / Android 9.0+):
  - [`MainActivity.kt`](app/src/main/java/com/sgguard/app/MainActivity.kt): Implementación de las **Pantallas 1 a 5** de los bocetos oficiales (*Login*, *Inicio*, *Historial*, *Check-in 4 Fotos / Check-out 1 Foto*, *Patrullaje QR*).
  - [`CameraAnalyzerView.kt`](app/src/main/java/com/sgguard/app/ui/CameraAnalyzerView.kt): Cámara en vivo con guías gráficas superpuestas (óvalo rostro, torso, credencial OCR, calzado y lector QR), corrección automática de efecto espejo en cámara frontal, control de linterna/flash automático en penumbra, validación previa no bloqueante de desenfoque/luminancia (`RF-04`) y compresión JPEG diferenciada (`85%` / `60%`).
  - [`GuardOfflineDatabase.kt`](app/src/main/java/com/sgguard/app/data/GuardOfflineDatabase.kt): Base de datos local **SQLite Offline-First** encriptada con `AndroidKeyStore` (`AES-256-GCM`) y cola de sincronización con `GUID` único idempotente.
  - [`NtpTimeGuardian.kt`](app/src/main/java/com/sgguard/app/security/NtpTimeGuardian.kt): Prevención de fraude horario (`RF-02`) mediante servidor central/NTP + reloj monotónico interno (`SystemClock.elapsedRealtime()`).
  - [`SupabaseRepository.kt`](app/src/main/java/com/sgguard/app/network/SupabaseRepository.kt): Cliente REST hacia **Supabase PostgreSQL** con subida priorizada de metadatos JSON livianos e idempotencia por `on_conflict=guid`.
- **[`apk/SG-Guard-App-debug.apk`](apk/SG-Guard-App-debug.apk)**: Archivo instalable `.apk` compilado y listo para instalar en cualquier smartphone Android 9.0+ o emulador.
- **[`index.html`](index.html), [`css/styles.css`](css/styles.css), [`js/app.js`](js/app.js)**: Backoffice Web Desktop **SG-Guard** con las **Pantallas 6 a 10** (*Bandeja de Revisión Quíntuple*, *Monitoreo de Rondas QR en Tiempo Real*, *Gestión de Vigiladores y Legajos*, *Gestión de Objetivos, Geocercas y Puntos QR*, *Reportes y Exportación Excel/PDF*).
- **[`supabase/schema.sql`](supabase/schema.sql)**: Script SQL completo para crear las tablas (`objectives`, `guards`, `checkins`, `patrol_scans`), políticas RLS y función RPC `get_server_ntp_time()` en **Supabase**.
- **[`docs/`](docs/)**: Especificación técnica en PDF y los 10 bocetos oficiales (`Screen 1` a `Screen 10`).

---

## 🚀 Cómo Usar

1. **Instalar el APK en Android**:
   - Instala [`apk/SG-Guard-App-debug.apk`](apk/SG-Guard-App-debug.apk) en tu teléfono Android o emulador.
   - Credenciales de prueba precargadas (funcionan 100% offline y online):
     - **ID de empleado / Legajo**: `12345` o `4512` (Juan Pérez) | `3910` (Lucas Gómez) | `4892` (María Delgado)
     - **Contraseña**: `123456`
2. **Abrir en Android Studio**:
   - Abre directamente esta carpeta raíz en **Android Studio** para editar o ejecutar `:app`.
3. **Conectar a tu Proyecto Supabase (PostgreSQL)**:
   - Ejecuta el contenido de [`supabase/schema.sql`](supabase/schema.sql) en el **SQL Editor** de tu proyecto en Supabase.
   - Ingresa tu `SUPABASE_URL` y `SUPABASE_ANON_KEY` en la pestaña **Configuración (Supabase)** del Backoffice Web (`index.html`) y en el botón **Configurar conexión Supabase** de la App Android.

