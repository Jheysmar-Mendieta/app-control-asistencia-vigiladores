# SG-Guard

Sistema de control de asistencia y patrullaje para vigiladores. Incluye una app Android en Kotlin y un panel web para supervisores conectados a Supabase.

## Estructura

- `app/`: código fuente de la app Android (login, check-in con 4 fotos, check-out, lector QR de rondas, historial y almacenamiento local offline con SQLite).
- `apk/SG-Guard-App-debug.apk`: instalador compilado para Android 9 o superior.
- `index.html`, `login.html`, `css/`, `js/`: panel web de supervisión (revisión de fichajes, rondas en mapa, personal, objetivos y exportación CSV).
- `server.js`: servidor local en Node.js con autenticación para la web.
- `supabase/schema.sql`: script SQL con las tablas del proyecto.
- `docs/`: documentación y bocetos.

## Cómo ejecutarlo

### Base de datos
1. Crear un proyecto en Supabase.
2. Ejecutar `supabase/schema.sql` en el SQL Editor.

### Panel web
1. Copiar `server.config.example.json` como `server.config.local.json` y definir usuario y contraseña.
2. Levantar el servidor:
   ```bash
   node server.js
   ```
3. Abrir `http://localhost:3000`.

### App Android
Instalar `apk/SG-Guard-App-debug.apk` en el celular o abrir esta carpeta en Android Studio para compilar el módulo `:app`.
