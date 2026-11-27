# SG-Guard

Sistema de control de asistencia y patrullaje para vigiladores. Incluye una app Android en Kotlin y un panel web para supervisores conectados a Supabase.

## Estructura

- `android/`: proyecto Android Studio en Kotlin (login, check-in con 4 fotos, check-out, lector QR, historial y soporte offline con SQLite).
- `web/`: panel web de supervisión (`index.html`, `login.html`, `css/`, `js/` y servidor `server.js`).
- `apk/`: instalador `SG-Guard-App-debug.apk` listo para instalar en Android 9+.
- `supabase/`: script SQL (`schema.sql`) y migraciones.
- `docs/`: documentación y bocetos.

## Cómo ejecutarlo

### Base de datos
1. Crear un proyecto en Supabase.
2. Ejecutar `supabase/schema.sql` en el SQL Editor.

### Panel web
1. Copiar `web/server.config.example.json` como `web/server.config.local.json` y definir usuario y contraseña.
2. Levantar el servidor:
   ```bash
   node web/server.js
   ```
3. Abrir `http://localhost:3000`.

### App Android
Instalar `apk/SG-Guard-App-debug.apk` en el celular o abrir la carpeta `android/` en Android Studio para compilar.
