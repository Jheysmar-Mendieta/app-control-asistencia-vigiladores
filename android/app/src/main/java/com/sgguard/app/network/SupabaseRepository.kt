package com.sgguard.app.network

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import com.sgguard.app.data.GuardOfflineDatabase
import com.sgguard.app.data.GuardSession
import com.sgguard.app.data.HistoryRecord
import com.sgguard.app.security.CryptoManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/**
 * Conector REST oficial con Supabase (PostgreSQL + Realtime) con soporte Offline-First,
 * envío de las 4 fotos reales capturadas en el celular (codificadas y comprimidas),
 * Idempotencia por GUID (Sección 6) y sincronización bidireccional del dictamen del supervisor.
 */
object SupabaseRepository {
    private const val PREFS_NAME = "sgguard_supabase_config"
    private const val KEY_URL = "supabase_url"
    private const val KEY_ANON = "supabase_anon_key"
    private const val DEFAULT_SUPABASE_URL = "https://cizfsnatlsxlonjshcts.supabase.co"
    private const val DEFAULT_SUPABASE_KEY = "sb_publishable_tziSAAMYJq37zr1qfwQXgg_55Z-eTK-"

    fun getSupabaseUrl(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_URL, "") ?: ""
        return if (saved.startsWith("https://")) saved else DEFAULT_SUPABASE_URL
    }

    fun getSupabaseAnonKey(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enc = prefs.getString(KEY_ANON, "") ?: ""
        val dec = if (enc.isNotEmpty()) CryptoManager.decrypt(enc) else ""
        return if (dec.isNotBlank()) dec else DEFAULT_SUPABASE_KEY
    }

    fun saveConfig(context: Context, url: String, anonKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URL, url.trim().removeSuffix("/"))
            .putString(KEY_ANON, CryptoManager.encrypt(anonKey.trim()))
            .apply()
    }

    fun isConfigured(context: Context): Boolean {
        val url = getSupabaseUrl(context)
        return url.startsWith("http") && (getSupabaseAnonKey(context).isNotBlank() || url.contains(":3000"))
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * RF-01: Autentica al vigilador contra la tabla `guards` de Supabase PostgreSQL
     * (donde el usuario se da de alta desde el Backoffice Web en Screen 8: Personal).
     */
    fun authenticateGuardAsync(
        context: Context,
        empIdOrDni: String,
        password: String,
        onResult: (session: GuardSession?, errorMessage: String?) -> Unit
    ) {
        Thread {
            if (!isNetworkAvailable(context)) {
                onResult(null, "Necesitas conexión a internet para el primer inicio de sesión con tus datos de la Web.")
                return@Thread
            }
            try {
                val baseUrl = getSupabaseUrl(context)
                val anonKey = getSupabaseAnonKey(context)
                val endpoint = "$baseUrl/rest/v1/guards?select=*"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    if (anonKey.isNotBlank()) {
                        setRequestProperty("apikey", anonKey)
                        setRequestProperty("Authorization", "Bearer $anonKey")
                    }
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    val cleanInput = empIdOrDni.trim().replace(".", "")
                    var matchedObj: JSONObject? = null
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val leg = obj.optString("legajo", "").trim()
                        val dni = obj.optString("dni", "").trim().replace(".", "")
                        if (leg.equals(empIdOrDni.trim(), ignoreCase = true) || (cleanInput.isNotEmpty() && dni.equals(cleanInput, ignoreCase = true))) {
                            matchedObj = obj
                            break
                        }
                    }
                    conn.disconnect()

                    if (matchedObj == null) {
                        onResult(null, "No se encontró el Legajo/DNI '$empIdOrDni'. Primero date de alta en la Web (Personal - Screen 8) y pulsa Guardar Vigilador.")
                        return@Thread
                    }

                    val expectedPwd = matchedObj.optString("password_hash", "123456").ifBlank { "123456" }
                    if (password.trim() != expectedPwd) {
                        onResult(null, "Contraseña incorrecta para el legajo ${matchedObj.optString("legajo")}.")
                        return@Thread
                    }

                    val objName = matchedObj.optString("objective_name", "Planta Zárate").ifBlank { "Planta Zárate" }
                    val objId = when {
                        objName.contains("Casa", ignoreCase = true) -> "OBJ-005"
                objName.contains("Oficina", ignoreCase = true) -> "OBJ-002"
                        objName.contains("Campana", ignoreCase = true) -> "OBJ-003"
                        else -> "OBJ-001"
                    }

                    val session = GuardSession(
                        legajo = matchedObj.optString("legajo", empIdOrDni.trim()),
                        dni = matchedObj.optString("dni", ""),
                        fullName = matchedObj.optString("full_name", "Vigilador"),
                        assignedObjectiveId = objId,
                        assignedObjectiveName = objName,
                        shift = matchedObj.optString("shift", "Nocturno (22:00 a 06:00)"),
                        encryptedToken = "JWT_OFFLINE_${UUID.randomUUID()}"
                    )
                    onResult(session, null)
                } else {
                    conn.disconnect()
                    onResult(null, "Error HTTP $code al consultar la tabla 'guards' en Supabase.")
                }
            } catch (e: Exception) {
                onResult(null, "Error de red al verificar tus datos en Supabase: ${e.message}")
            }
        }.start()
    }

    /**
     * Convierte una foto capturada en el celular a Data URI JPEG compacta para que el
     * Backoffice Web la muestre en tiempo real en la Bandeja Quíntuple (Screen 6).
     */
    private fun encodePhotoFileToDataUri(filePath: String, quality: Int): String {
        if (filePath.isBlank()) return ""
        return try {
            val file = File(filePath)
            if (!file.exists()) return ""
            val rawBmp = BitmapFactory.decodeFile(file.absolutePath) ?: return ""
            val maxDim = 420
            val ratio = minOf(maxDim.toFloat() / rawBmp.width, maxDim.toFloat() / rawBmp.height, 1f)
            val targetW = (rawBmp.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (rawBmp.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rawBmp, targetW, targetH, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Sincroniza la cola local SQLite con Supabase PostgreSQL en segundo plano:
     * 1. Usa `on_conflict=guid` y `Prefer: resolution=merge-duplicates` para idempotencia estricta (Sección 6).
     * 2. Reintentos exponenciales (1s, 2s, 4s) ante microcortes de señal (Sección 6: Operación Offline Prolongada).
     * 3. Si hay 20+ marcaciones acumuladas (Sección 6), envía primero los metadatos JSON livianos (prioridad alta)
     *    y en segunda pasada sube las imágenes pesadas sin ahogar el ancho de banda móvil.
     */
    fun syncPendingQueueAsync(
        context: Context,
        db: GuardOfflineDatabase,
        onRetakeAlert: ((photoNotice: String) -> Unit)? = null,
        onComplete: (syncedCount: Int, statusMessage: String) -> Unit
    ) {
        Thread {
            val pending = db.getPendingSyncRecords()
            if (!isNetworkAvailable(context)) {
                onComplete(0, "Sin conexión a red. ${pending.size} registros permanecen resguardados en SQLite encriptado.")
                return@Thread
            }

            val baseUrl = getSupabaseUrl(context)
            val anonKey = getSupabaseAnonKey(context)
            var syncedCount = 0

            // Caso Borde Sección 6: Acumulación de 20+ Marcaciones Locales -> Prioridad alta a metadatos JSON livianos
            if (pending.size >= 20 && baseUrl.startsWith("http")) {
                for (record in pending) {
                    pushRecordWithExponentialBackoff(baseUrl, anonKey, record, includePhotos = false)
                }
            }

            for (record in pending) {
                val pushedRemotely = if (baseUrl.startsWith("http")) {
                    pushRecordWithExponentialBackoff(baseUrl, anonKey, record, includePhotos = true)
                } else {
                    Thread.sleep(200)
                    true
                }

                if (pushedRemotely) {
                    db.markRecordSynced(record.guid, "Approved")
                    syncedCount++
                }
            }

            if (baseUrl.startsWith("http")) {
                val retakeNotice = pullSupervisorReviewsFromSupabase(baseUrl, anonKey, db)
                if (!retakeNotice.isNullOrBlank()) {
                    onRetakeAlert?.invoke(retakeNotice)
                }
            }

            val msg = if (baseUrl.startsWith("http")) {
                if (syncedCount > 0) {
                    "Se subieron $syncedCount registros en tiempo real a PostgreSQL (Supabase) y ya son visibles en la Web."
                } else {
                    "Sincronizado con PostgreSQL (Supabase)."
                }
            } else {
                "Cola local procesada ($syncedCount registros). Configura la URL de Supabase para enviarlos a la Web en tiempo real."
            }
            onComplete(syncedCount, msg)
        }.start()
    }

    private fun pushRecordWithExponentialBackoff(
        baseUrl: String,
        anonKey: String,
        record: HistoryRecord,
        includePhotos: Boolean
    ): Boolean {
        val backoffDelaysMs = listOf(0L, 1000L, 2000L, 4000L)
        for (delayMs in backoffDelaysMs) {
            if (delayMs > 0) {
                try { Thread.sleep(delayMs) } catch (_: Exception) {}
            }
            if (pushRecordToSupabase(baseUrl, anonKey, record, includePhotos)) {
                return true
            }
        }
        return false
    }

    private fun pushRecordToSupabase(
        baseUrl: String,
        anonKey: String,
        record: HistoryRecord,
        includePhotos: Boolean = true
    ): Boolean {
        return try {
            val isPatrol = record.category == "PATRULLAJE"
            val endpoint = if (isPatrol) {
                "$baseUrl/rest/v1/patrol_scans?on_conflict=guid"
            } else {
                "$baseUrl/rest/v1/checkins?on_conflict=guid"
            }

            val payload = if (isPatrol) {
                JSONObject().apply {
                    put("id", record.id)
                    put("guid", record.guid)
                    put("round_id", "RND-ZAR-N1")
                    put("checkpoint_id", record.id)
                    put("checkpoint_name", record.subtitle.removePrefix("Punto: "))
                    put("qr_hash", "QR-${record.id}")
                    put("legajo", record.legajo)
                    put("guard_name", record.guardName)
                    put("objective_id", record.objectiveId)
                    put("scanned_at", record.timestampIso)
                    put("gps_lat", record.gpsLat)
                    put("gps_lng", record.gpsLng)
                    put("gps_status", if (record.withinGeofence) "OK" else "FUERA_DE_RADIO")
                    put("is_offline_sync", true)
                    put("incident_text", record.notes)
                    put("approval_status", "APROBADO")
                }
            } else {
                // Sección 5: Compresión diferenciada (82-85% Rostro y Credencial, 60% Torso y Calzado)
                val faceDataUri = if (includePhotos) encodePhotoFileToDataUri(record.photoFacePath, 82) else ""
                val torsoDataUri = if (includePhotos) encodePhotoFileToDataUri(record.photoTorsoPath, 60) else ""
                val badgeDataUri = if (includePhotos) encodePhotoFileToDataUri(record.photoBadgePath, 82) else ""
                val bootsDataUri = if (includePhotos) encodePhotoFileToDataUri(record.photoBootsPath, 60) else ""

                JSONObject().apply {
                    put("id", record.id)
                    put("guid", record.guid)
                    put("legajo", record.legajo)
                    put("guard_name", record.guardName)
                    put("objective_id", record.objectiveId)
                    put("objective_name", record.objectiveName)
                    put("type", if (record.title.contains("out", true)) "SALIDA" else "ENTRADA")
                    put("timestamp_ntp", record.timestampIso)
                    put("time_source", "NTP / Monotonic Clock Android")
                    put("is_offline_sync", record.syncStatus == "PENDING_SYNC")
                    put("is_unscheduled_coverage", record.isUnscheduledCoverage)
                    put("gps_lat", record.gpsLat)
                    put("gps_lng", record.gpsLng)
                    put("distance_to_center", record.distanceMeters)
                    put("within_geofence", record.withinGeofence)
                    put("geofence_status", if (record.withinGeofence) "DENTRO_DE_RADIO" else "FUERA_DE_RADIO")
                    put("mock_location_detected", record.mockGpsDetected)
                    put("photo_face", faceDataUri)
                    put("photo_torso", torsoDataUri)
                    put("photo_badge", badgeDataUri)
                    put("photo_boots", bootsDataUri)
                    put("notes", record.notes)
                    put("review_status", "PENDIENTE")
                }
            }

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8000
                readTimeout = 8000
                doOutput = true
                if (anonKey.isNotBlank()) {
                    setRequestProperty("apikey", anonKey)
                    setRequestProperty("Authorization", "Bearer $anonKey")
                }
                setRequestProperty("Content-Type", "application/json")
                // Idempotencia en Sincronización (Sección 6 del PDF)
                setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (e: Exception) {
            false
        }
    }

    private fun pullSupervisorReviewsFromSupabase(
        baseUrl: String,
        anonKey: String,
        db: GuardOfflineDatabase
    ): String? {
        var retakeAlertMessage: String? = null
        try {
            val endpoint = "$baseUrl/rest/v1/checkins?select=guid,review_status,review_notes&limit=50"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                if (anonKey.isNotBlank()) {
                    setRequestProperty("apikey", anonKey)
                    setRequestProperty("Authorization", "Bearer $anonKey")
                }
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val guid = obj.optString("guid")
                    val status = obj.optString("review_status")
                    val notes = obj.optString("review_notes", "")
                    val mapped = when (status) {
                        "APROBADO", "APROBADO_EXCEPCIONAL" -> "Approved"
                        "RECHAZADO", "RETOMAR_FOTO" -> "Rejected"
                        else -> "Pending sync"
                    }
                    if (status == "RETOMAR_FOTO" && retakeAlertMessage == null) {
                        retakeAlertMessage = notes.ifBlank { "El supervisor solicitó repetir una fotografía desde la cámara en vivo." }
                    }
                    if (guid.isNotBlank()) {
                        db.updateReviewStatusByGuid(guid, mapped)
                    }
                }
            }
            conn.disconnect()
        } catch (_: Exception) {
        }
        return retakeAlertMessage
    }
}
