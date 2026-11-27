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
import com.sgguard.app.data.ObjectiveTarget
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

// Conector REST y Storage hacia Supabase PostgreSQL
object SupabaseRepository {
    private const val PREFS_NAME = "sgguard_supabase_prefs"
    private const val KEY_URL = "supabase_url"
    private const val KEY_ANON = "supabase_anon_key"
    private const val STORAGE_BUCKET = "evidence-photos"

    private const val DEFAULT_SUPABASE_URL = "https://cizfsnatlsxlonjshcts.supabase.co"
    private const val DEFAULT_SUPABASE_ANON_KEY = "sb_publishable_tziSAAMYJq37zr1qfwQXgg_55Z-eTK-"

    fun getSupabaseUrl(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_URL, "")?.trim()?.trimEnd('/') ?: ""
        return if (saved.startsWith("https://")) saved else DEFAULT_SUPABASE_URL
    }

    fun getSupabaseAnonKey(context: Context): String {
        val saved = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ANON, "")?.trim() ?: ""
        return saved.ifBlank { DEFAULT_SUPABASE_ANON_KEY }
    }

    fun saveConfig(context: Context, url: String, anonKey: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_URL, url.trim().trimEnd('/'))
            .putString(KEY_ANON, anonKey.trim())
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

    // Autentica contra la RPC segura (bcrypt) con respaldo para esquemas previos
    fun authenticateGuardAsync(
        context: Context,
        empIdOrDni: String,
        password: String,
        onResult: (session: GuardSession?, errorMessage: String?) -> Unit
    ) {
        Thread {
            if (!isNetworkAvailable(context)) {
                onResult(null, "Necesitas conexión a internet para el primer inicio de sesión.")
                return@Thread
            }
            val baseUrl = getSupabaseUrl(context)
            val anonKey = getSupabaseAnonKey(context)

            // 1. Intentar login seguro por RPC (no expone password_hash)
            try {
                val rpcConn = (URL("$baseUrl/rest/v1/rpc/authenticate_guard").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 7000
                    readTimeout = 7000
                    doOutput = true
                    if (anonKey.isNotBlank()) {
                        setRequestProperty("apikey", anonKey)
                        setRequestProperty("Authorization", "Bearer $anonKey")
                    }
                    setRequestProperty("Content-Type", "application/json")
                }
                val reqBody = JSONObject().apply {
                    put("p_identifier", empIdOrDni.trim())
                    put("p_password", password.trim())
                }
                OutputStreamWriter(rpcConn.outputStream, Charsets.UTF_8).use {
                    it.write(reqBody.toString())
                    it.flush()
                }
                val code = rpcConn.responseCode
                if (code in 200..299) {
                    val body = rpcConn.inputStream.bufferedReader().use { it.readText() }
                    rpcConn.disconnect()
                    val json = JSONObject(body)
                    if (json.optBoolean("ok", false)) {
                        val g = json.getJSONObject("guard")
                        onResult(buildGuardSession(g, empIdOrDni), null)
                    } else {
                        onResult(null, json.optString("error", "Credenciales incorrectas."))
                    }
                    return@Thread
                }
                rpcConn.disconnect()
                // Si no es 404 (funcion inexistente), no hacer fallback silencioso
                if (code != 404) {
                    onResult(null, "Error HTTP $code al validar el acceso.")
                    return@Thread
                }
            } catch (e: Exception) {
                onResult(null, "Error de red al verificar tus datos: ${e.message}")
                return@Thread
            }

            // 2. Respaldo si todavía no se ejecutó la migración SQL de authenticate_guard
            try {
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
                    conn.disconnect()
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
                    if (matchedObj == null) {
                        onResult(null, "No se encontró el Legajo/DNI '$empIdOrDni'. Primero date de alta en la Web (Personal).")
                        return@Thread
                    }
                    val expectedPwd = matchedObj.optString("password_hash", "123456").ifBlank { "123456" }
                    if (password.trim() != expectedPwd) {
                        onResult(null, "Contraseña incorrecta para el legajo ${matchedObj.optString("legajo")}.")
                        return@Thread
                    }
                    onResult(buildGuardSession(matchedObj, empIdOrDni), null)
                } else {
                    conn.disconnect()
                    onResult(null, "Error HTTP $code al consultar la tabla 'guards'.")
                }
            } catch (e: Exception) {
                onResult(null, "Error de red al verificar tus datos: ${e.message}")
            }
        }.start()
    }

    private fun buildGuardSession(obj: JSONObject, fallbackId: String): GuardSession {
        val objName = obj.optString("objective_name", "Casa de Pruebas").ifBlank { "Casa de Pruebas" }
        val explicitId = obj.optString("current_objective_id", "").takeIf { it.isNotBlank() && it != "null" }
        val objId = explicitId ?: when {
            objName.contains("Casa", ignoreCase = true) -> "OBJ-005"
            objName.contains("Oficina", ignoreCase = true) -> "OBJ-002"
            objName.contains("Campana", ignoreCase = true) -> "OBJ-003"
            else -> "OBJ-001"
        }
        return GuardSession(
            legajo = obj.optString("legajo", fallbackId.trim()),
            dni = obj.optString("dni", ""),
            fullName = obj.optString("full_name", "Vigilador"),
            assignedObjectiveId = objId,
            assignedObjectiveName = objName,
            shift = obj.optString("shift", "Tarde (14:00 a 22:00)"),
            encryptedToken = "JWT_OFFLINE_${UUID.randomUUID()}"
        )
    }

    // Descarga objetivos, geocercas y puntos QR desde Supabase y actualiza SQLite
    fun syncObjectivesAndCheckpointsAsync(
        context: Context,
        db: GuardOfflineDatabase,
        targetObjectiveId: String?,
        targetObjectiveName: String?,
        onSynced: (() -> Unit)? = null
    ) {
        Thread {
            if (!isNetworkAvailable(context)) return@Thread
            val baseUrl = getSupabaseUrl(context)
            val anonKey = getSupabaseAnonKey(context)
            if (!baseUrl.startsWith("http")) return@Thread
            try {
                val conn = (URL("$baseUrl/rest/v1/objectives?select=*").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6000
                    readTimeout = 6000
                    if (anonKey.isNotBlank()) {
                        setRequestProperty("apikey", anonKey)
                        setRequestProperty("Authorization", "Bearer $anonKey")
                    }
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    val arr = JSONArray(body)
                    val parsed = mutableListOf<ObjectiveTarget>()
                    var matchedCheckpoints: List<Pair<String, String>>? = null

                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val id = o.optString("id", "").trim()
                        val name = o.optString("name", "").trim()
                        if (id.isBlank() || name.isBlank()) continue
                        parsed.add(
                            ObjectiveTarget(
                                id = id,
                                name = name,
                                address = o.optString("address", ""),
                                lat = o.optDouble("lat", 0.0),
                                lng = o.optDouble("lng", 0.0),
                                radiusMeters = o.optInt("geofence_radius", 100)
                            )
                        )
                        val matchesId = !targetObjectiveId.isNullOrBlank() && id.equals(targetObjectiveId, ignoreCase = true)
                        val matchesName = !targetObjectiveName.isNullOrBlank() && name.equals(targetObjectiveName, ignoreCase = true)
                        if (matchesId || matchesName) {
                            val cpArr = o.optJSONArray("checkpoints_json")
                            if (cpArr != null && cpArr.length() > 0) {
                                val list = mutableListOf<Pair<String, String>>()
                                for (j in 0 until cpArr.length()) {
                                    val cp = cpArr.getJSONObject(j)
                                    val cpName = cp.optString("name", "").replace(Regex("^\\d+\\s*-\\s*"), "").trim()
                                    val cpQr = cp.optString("qr", "").trim()
                                    if (cpName.isNotBlank() && cpQr.isNotBlank()) {
                                        list.add(cpName to cpQr)
                                    }
                                }
                                if (list.isNotEmpty()) matchedCheckpoints = list
                            }
                        }
                    }
                    if (parsed.isNotEmpty()) {
                        db.upsertObjectivesFromServer(parsed)
                    }
                    if (matchedCheckpoints != null) {
                        db.syncPatrolCheckpointsFromServer(matchedCheckpoints)
                    }
                    onSynced?.invoke()
                } else {
                    conn.disconnect()
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    // Sube la foto comprimida a Supabase Storage y devuelve la URL pública (o Data URI si Storage no está habilitado)
    private fun uploadPhotoOrFallbackDataUri(
        baseUrl: String,
        anonKey: String,
        filePath: String,
        objectPath: String,
        quality: Int
    ): String {
        if (filePath.isBlank()) return ""
        return try {
            val file = File(filePath)
            if (!file.exists()) return ""
            val rawBmp = BitmapFactory.decodeFile(file.absolutePath) ?: return ""
            val maxDim = 800
            val ratio = minOf(maxDim.toFloat() / rawBmp.width, maxDim.toFloat() / rawBmp.height, 1f)
            val targetW = (rawBmp.width * ratio).toInt().coerceAtLeast(1)
            val targetH = (rawBmp.height * ratio).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(rawBmp, targetW, targetH, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            val jpegBytes = baos.toByteArray()

            // 1. Intentar subida a Supabase Storage
            try {
                val uploadUrl = "$baseUrl/storage/v1/object/$STORAGE_BUCKET/$objectPath"
                val conn = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    if (anonKey.isNotBlank()) {
                        setRequestProperty("apikey", anonKey)
                        setRequestProperty("Authorization", "Bearer $anonKey")
                    }
                    setRequestProperty("Content-Type", "image/jpeg")
                    setRequestProperty("x-upsert", "true")
                }
                conn.outputStream.use {
                    it.write(jpegBytes)
                    it.flush()
                }
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..299) {
                    return "$baseUrl/storage/v1/object/public/$STORAGE_BUCKET/$objectPath"
                }
            } catch (_: Exception) {
            }

            // 2. Respaldo compacto Base64 si el bucket aún no existe
            val fallbackDim = 420
            val fRatio = minOf(fallbackDim.toFloat() / rawBmp.width, fallbackDim.toFloat() / rawBmp.height, 1f)
            val fScaled = Bitmap.createScaledBitmap(
                rawBmp,
                (rawBmp.width * fRatio).toInt().coerceAtLeast(1),
                (rawBmp.height * fRatio).toInt().coerceAtLeast(1),
                true
            )
            val fBaos = ByteArrayOutputStream()
            fScaled.compress(Bitmap.CompressFormat.JPEG, quality, fBaos)
            "data:image/jpeg;base64," + Base64.encodeToString(fBaos.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            ""
        }
    }

    // Sincroniza la cola local SQLite con Supabase en segundo plano
    fun syncPendingQueueAsync(
        context: Context,
        db: GuardOfflineDatabase,
        onRetakeAlert: ((photoNotice: String) -> Unit)? = null,
        onComplete: (syncedCount: Int, statusMessage: String) -> Unit
    ) {
        Thread {
            val pending = db.getPendingSyncRecords()
            if (!isNetworkAvailable(context)) {
                onComplete(0, "Sin conexión. ${pending.size} registros guardados en el dispositivo.")
                return@Thread
            }

            val baseUrl = getSupabaseUrl(context)
            val anonKey = getSupabaseAnonKey(context)
            var syncedCount = 0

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

            val msg = if (syncedCount > 0) {
                "Se enviaron $syncedCount registros correctamente."
            } else {
                "Todo sincronizado."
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
                    put("round_id", "RND-${record.objectiveId}")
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
                val prefix = "checkins/${record.legajo}/${record.guid}"
                val faceUrl = if (includePhotos) uploadPhotoOrFallbackDataUri(baseUrl, anonKey, record.photoFacePath, "${prefix}_face.jpg", 82) else ""
                val torsoUrl = if (includePhotos) uploadPhotoOrFallbackDataUri(baseUrl, anonKey, record.photoTorsoPath, "${prefix}_torso.jpg", 60) else ""
                val badgeUrl = if (includePhotos) uploadPhotoOrFallbackDataUri(baseUrl, anonKey, record.photoBadgePath, "${prefix}_badge.jpg", 82) else ""
                val bootsUrl = if (includePhotos) uploadPhotoOrFallbackDataUri(baseUrl, anonKey, record.photoBootsPath, "${prefix}_boots.jpg", 60) else ""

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
                    put("photo_face", faceUrl)
                    put("photo_torso", torsoUrl)
                    put("photo_badge", badgeUrl)
                    put("photo_boots", bootsUrl)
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
                setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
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
