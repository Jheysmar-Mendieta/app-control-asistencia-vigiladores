package com.sgguard.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.sgguard.app.security.CryptoManager
import java.util.UUID

data class GuardSession(
    val legajo: String,
    val dni: String,
    val fullName: String,
    val assignedObjectiveId: String,
    val assignedObjectiveName: String,
    val shift: String,
    val encryptedToken: String
)

data class ObjectiveTarget(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val radiusMeters: Int
)

data class HistoryRecord(
    val id: String,
    val guid: String,
    val category: String, // "ASISTENCIA" o "PATRULLAJE"
    val title: String,    // "Check-in", "Check-out", "Patrullaje"
    val subtitle: String, // "Planta Zárate", "Oficina central", "Punto: Entrada principal"
    val timestampDisplay: String, // "12/06/2025 · 08:15"
    val timestampIso: String,
    val legajo: String,
    val guardName: String,
    val objectiveId: String,
    val objectiveName: String,
    val gpsLat: Double,
    val gpsLng: Double,
    val distanceMeters: Double,
    val withinGeofence: Boolean,
    val mockGpsDetected: Boolean,
    val isUnscheduledCoverage: Boolean,
    val notes: String,
    val photoFacePath: String,
    val photoTorsoPath: String,
    val photoBadgePath: String,
    val photoBootsPath: String,
    val syncStatus: String,   // "SYNCED" o "PENDING_SYNC"
    val reviewStatus: String  // "Approved", "Pending sync", "Rejected"
)

data class PatrolCheckpointItem(
    val id: String,
    val qrCode: String,
    val name: String,
    val completed: Boolean,
    val completedTime: String,
    val gpsLat: Double,
    val gpsLng: Double,
    val incidentNotes: String,
    val syncStatus: String
)

/**
 * RF-08: Base de datos local SQLite con encriptación AES-256-GCM (CryptoManager)
 * y cola de sincronización asíncrona con GUID único idempotente (Sección 6).
 */
class GuardOfflineDatabase(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "sgguard_encrypted_offline.db"
        private const val DATABASE_VERSION = 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        // 1. Sesión Persistente Encriptada (RF-01)
        db.execSQL(
            """
            CREATE TABLE session_store (
                id INTEGER PRIMARY KEY CHECK (id = 1),
                legajo TEXT NOT NULL,
                dni TEXT NOT NULL,
                full_name TEXT NOT NULL,
                objective_id TEXT NOT NULL,
                objective_name TEXT NOT NULL,
                shift TEXT NOT NULL,
                encrypted_token TEXT NOT NULL
            )
            """.trimIndent()
        )

        // 2. Objetivos Operativos y Geocercas (RF-07)
        db.execSQL(
            """
            CREATE TABLE objectives_local (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                address TEXT NOT NULL,
                lat REAL NOT NULL,
                lng REAL NOT NULL,
                radius_meters INTEGER NOT NULL
            )
            """.trimIndent()
        )

        // 3. Marcaciones y Registros de Historial con GUID Único Idempotente (RF-08, RF-09, Sección 6)
        db.execSQL(
            """
            CREATE TABLE history_records (
                id TEXT PRIMARY KEY,
                guid TEXT NOT NULL UNIQUE,
                category TEXT NOT NULL,
                title TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                timestamp_display TEXT NOT NULL,
                timestamp_iso TEXT NOT NULL,
                legajo TEXT NOT NULL,
                guard_name TEXT NOT NULL,
                objective_id TEXT NOT NULL,
                objective_name TEXT NOT NULL,
                gps_lat REAL NOT NULL,
                gps_lng REAL NOT NULL,
                distance_meters REAL NOT NULL,
                within_geofence INTEGER NOT NULL,
                mock_gps_detected INTEGER NOT NULL,
                is_unscheduled_coverage INTEGER NOT NULL,
                encrypted_notes TEXT,
                photo_face_path TEXT,
                photo_torso_path TEXT,
                photo_badge_path TEXT,
                photo_boots_path TEXT,
                sync_status TEXT NOT NULL,
                review_status TEXT NOT NULL,
                created_epoch_ms INTEGER NOT NULL
            )
            """.trimIndent()
        )

        // 4. Puntos de Control QR de Rondas Perimetrales (RF-13 - Screen 5)
        db.execSQL(
            """
            CREATE TABLE patrol_checkpoints (
                id TEXT PRIMARY KEY,
                qr_code TEXT NOT NULL,
                name TEXT NOT NULL,
                completed INTEGER NOT NULL,
                completed_time TEXT,
                gps_lat REAL,
                gps_lng REAL,
                incident_notes TEXT,
                sync_status TEXT NOT NULL
            )
            """.trimIndent()
        )

        seedInitialData(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS session_store")
        db.execSQL("DROP TABLE IF EXISTS objectives_local")
        db.execSQL("DROP TABLE IF EXISTS history_records")
        db.execSQL("DROP TABLE IF EXISTS patrol_checkpoints")
        onCreate(db)
    }

    private fun seedInitialData(db: SQLiteDatabase) {
        // Objetivos Operativos (coinciden con Bocetos Screen 2, 3, 6, 7, 8, 9, 10)
        val objectives = listOf(
            ObjectiveTarget("OBJ-001", "Planta Zárate", "Ruta Nacional 9, Km 84, Zárate, Buenos Aires", -34.09845, -59.02847, 200),
            ObjectiveTarget("OBJ-002", "Oficina central", "Av. Leandro N. Alem 855, CABA", -34.59620, -58.37120, 120),
            ObjectiveTarget("OBJ-003", "Planta Campana", "Ruta 6 Km 4.5, Campana", -34.16850, -58.95920, 180),
            ObjectiveTarget("OBJ-004", "Terminal Portuaria Dock Sud", "Av. Debenedetti s/n, Dock Sud", -34.64650, -58.34910, 220)
        )
        objectives.forEach { obj ->
            val cv = ContentValues().apply {
                put("id", obj.id)
                put("name", obj.name)
                put("address", obj.address)
                put("lat", obj.lat)
                put("lng", obj.lng)
                put("radius_meters", obj.radiusMeters)
            }
            db.insert("objectives_local", null, cv)
        }

        // 5 Puntos de Control QR exactos de Screen 5.pdf (3/5 completados inicialmente)
        val checkpoints = listOf(
            PatrolCheckpointItem("CP-01", "QR-ZAR-01", "Entrada principal", true, "09:20", -34.09840, -59.02840, "", "SYNCED"),
            PatrolCheckpointItem("CP-02", "QR-ZAR-02", "Oficina de seguridad", true, "09:32", -34.09850, -59.02855, "", "SYNCED"),
            PatrolCheckpointItem("CP-03", "QR-ZAR-03", "Patio interno", true, "09:48", -34.09860, -59.02830, "", "SYNCED"),
            PatrolCheckpointItem("CP-04", "QR-ZAR-04", "Depósito", false, "", 0.0, 0.0, "", "PENDING_SYNC"),
            PatrolCheckpointItem("CP-05", "QR-ZAR-05", "Estacionamiento", false, "", 0.0, 0.0, "", "PENDING_SYNC")
        )
        checkpoints.forEach { cp ->
            val cv = ContentValues().apply {
                put("id", cp.id)
                put("qr_code", cp.qrCode)
                put("name", cp.name)
                put("completed", if (cp.completed) 1 else 0)
                put("completed_time", cp.completedTime)
                put("gps_lat", cp.gpsLat)
                put("gps_lng", cp.gpsLng)
                put("incident_notes", cp.incidentNotes)
                put("sync_status", cp.syncStatus)
            }
            db.insert("patrol_checkpoints", null, cv)
        }

        // Registros iniciales de Historial exactos de Screen 3.pdf + 2 pendientes de sincronizar (Screen 2.pdf)
        val now = System.currentTimeMillis()
        val seedHistory = listOf(
            HistoryRecord(
                id = "CHK-101",
                guid = UUID.randomUUID().toString(),
                category = "ASISTENCIA",
                title = "Check-in",
                subtitle = "Oficina central",
                timestampDisplay = "23/10/2026 · 08:15",
                timestampIso = "2026-10-23 08:15:00",
                legajo = "12345",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 12.0,
                withinGeofence = true,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "Ingreso en puesto sin novedades.",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "SYNCED",
                reviewStatus = "Approved"
            ),
            HistoryRecord(
                id = "PAT-102",
                guid = UUID.randomUUID().toString(),
                category = "PATRULLAJE",
                title = "Patrullaje",
                subtitle = "Punto: Entrada principal",
                timestampDisplay = "23/10/2026 · 09:20",
                timestampIso = "2026-10-23 09:20:00",
                legajo = "12345",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 8.5,
                withinGeofence = true,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "QR Entrada principal verificado.",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "SYNCED",
                reviewStatus = "Approved"
            ),
            HistoryRecord(
                id = "CHK-103",
                guid = UUID.randomUUID().toString(),
                category = "ASISTENCIA",
                title = "Check-out",
                subtitle = "Oficina central",
                timestampDisplay = "23/10/2026 · 17:45",
                timestampIso = "2026-10-23 17:45:00",
                legajo = "12345",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 15.0,
                withinGeofence = true,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "Marcación realizada en subsuelo sin señal (cola offline).",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "PENDING_SYNC",
                reviewStatus = "Pending sync"
            ),
            HistoryRecord(
                id = "PAT-104",
                guid = UUID.randomUUID().toString(),
                category = "PATRULLAJE",
                title = "Patrullaje",
                subtitle = "Punto: Depósito",
                timestampDisplay = "22/10/2026 · 19:10",
                timestampIso = "2026-10-22 19:10:00",
                legajo = "12345",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 240.0,
                withinGeofence = false,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "Foto de evidencia borrosa en sector depósito.",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "SYNCED",
                reviewStatus = "Rejected"
            ),
            HistoryRecord(
                id = "CHK-105",
                guid = UUID.randomUUID().toString(),
                category = "ASISTENCIA",
                title = "Check-in",
                subtitle = "Planta Zárate (Offline)",
                timestampDisplay = "22/10/2026 · 22:01",
                timestampIso = "2026-10-22 22:01:00",
                legajo = "4512",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 14.0,
                withinGeofence = true,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "Se recibe puesto sin novedades, luz perimetral sector B dañada.",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "PENDING_SYNC",
                reviewStatus = "Pending sync"
            ),
            HistoryRecord(
                id = "PAT-106",
                guid = UUID.randomUUID().toString(),
                category = "PATRULLAJE",
                title = "Patrullaje",
                subtitle = "Punto: Patio interno",
                timestampDisplay = "21/10/2026 · 09:03",
                timestampIso = "2026-10-21 09:03:00",
                legajo = "12345",
                guardName = "Juan Pérez",
                objectiveId = "OBJ-001",
                objectiveName = "Planta Zárate",
                gpsLat = -34.09845,
                gpsLng = -59.02847,
                distanceMeters = 10.0,
                withinGeofence = true,
                mockGpsDetected = false,
                isUnscheduledCoverage = false,
                notes = "Ronda conforme.",
                photoFacePath = "",
                photoTorsoPath = "",
                photoBadgePath = "",
                photoBootsPath = "",
                syncStatus = "SYNCED",
                reviewStatus = "Approved"
            )
        )

        seedHistory.forEachIndexed { idx, rec ->
            insertHistoryInternal(db, rec, now - idx * 3600_000L)
        }
    }

    private fun insertHistoryInternal(db: SQLiteDatabase, rec: HistoryRecord, epochMs: Long) {
        val cv = ContentValues().apply {
            put("id", rec.id)
            put("guid", rec.guid)
            put("category", rec.category)
            put("title", rec.title)
            put("subtitle", rec.subtitle)
            put("timestamp_display", rec.timestampDisplay)
            put("timestamp_iso", rec.timestampIso)
            put("legajo", rec.legajo)
            put("guard_name", rec.guardName)
            put("objective_id", rec.objectiveId)
            put("objective_name", rec.objectiveName)
            put("gps_lat", rec.gpsLat)
            put("gps_lng", rec.gpsLng)
            put("distance_meters", rec.distanceMeters)
            put("within_geofence", if (rec.withinGeofence) 1 else 0)
            put("mock_gps_detected", if (rec.mockGpsDetected) 1 else 0)
            put("is_unscheduled_coverage", if (rec.isUnscheduledCoverage) 1 else 0)
            put("encrypted_notes", CryptoManager.encrypt(rec.notes))
            put("photo_face_path", rec.photoFacePath)
            put("photo_torso_path", rec.photoTorsoPath)
            put("photo_badge_path", rec.photoBadgePath)
            put("photo_boots_path", rec.photoBootsPath)
            put("sync_status", rec.syncStatus)
            put("review_status", rec.reviewStatus)
            put("created_epoch_ms", epochMs)
        }
        db.insertWithOnConflict("history_records", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // =========================================================================
    // SESIÓN PERSISTENTE OFFLINE (RF-01)
    // =========================================================================
    fun saveSession(session: GuardSession) {
        val db = writableDatabase
        val cv = ContentValues().apply {
            put("id", 1)
            put("legajo", session.legajo)
            put("dni", session.dni)
            put("full_name", session.fullName)
            put("objective_id", session.assignedObjectiveId)
            put("objective_name", session.assignedObjectiveName)
            put("shift", session.shift)
            put("encrypted_token", CryptoManager.encrypt(session.encryptedToken))
        }
        db.insertWithOnConflict("session_store", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getActiveSession(): GuardSession? {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT * FROM session_store WHERE id = 1", null)
        return cursor.use {
            if (it.moveToFirst()) {
                GuardSession(
                    legajo = it.getString(it.getColumnIndexOrThrow("legajo")),
                    dni = it.getString(it.getColumnIndexOrThrow("dni")),
                    fullName = it.getString(it.getColumnIndexOrThrow("full_name")),
                    assignedObjectiveId = it.getString(it.getColumnIndexOrThrow("objective_id")),
                    assignedObjectiveName = it.getString(it.getColumnIndexOrThrow("objective_name")),
                    shift = it.getString(it.getColumnIndexOrThrow("shift")),
                    encryptedToken = CryptoManager.decrypt(it.getString(it.getColumnIndexOrThrow("encrypted_token")))
                )
            } else null
        }
    }

    fun clearSession() {
        writableDatabase.delete("session_store", null, null)
    }

    // =========================================================================
    // OBJETIVOS Y GEOCERCAS (RF-07)
    // =========================================================================
    fun getAllObjectives(): List<ObjectiveTarget> {
        val list = mutableListOf<ObjectiveTarget>()
        val cursor = readableDatabase.rawQuery("SELECT * FROM objectives_local", null)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    ObjectiveTarget(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        name = it.getString(it.getColumnIndexOrThrow("name")),
                        address = it.getString(it.getColumnIndexOrThrow("address")),
                        lat = it.getDouble(it.getColumnIndexOrThrow("lat")),
                        lng = it.getDouble(it.getColumnIndexOrThrow("lng")),
                        radiusMeters = it.getInt(it.getColumnIndexOrThrow("radius_meters"))
                    )
                )
            }
        }
        return list
    }

    // =========================================================================
    // MARCACIONES Y COLA OFFLINE-FIRST (RF-08, RF-09)
    // =========================================================================
    fun insertHistoryRecord(record: HistoryRecord) {
        insertHistoryInternal(writableDatabase, record, System.currentTimeMillis())
    }

    fun getHistoryRecords(categoryFilter: String = "TODOS"): List<HistoryRecord> {
        val list = mutableListOf<HistoryRecord>()
        val sql = if (categoryFilter == "TODOS") {
            "SELECT * FROM history_records ORDER BY created_epoch_ms DESC"
        } else {
            "SELECT * FROM history_records WHERE category = ? ORDER BY created_epoch_ms DESC"
        }
        val args = if (categoryFilter == "TODOS") null else arrayOf(categoryFilter)
        val cursor = readableDatabase.rawQuery(sql, args)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    HistoryRecord(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        guid = it.getString(it.getColumnIndexOrThrow("guid")),
                        category = it.getString(it.getColumnIndexOrThrow("category")),
                        title = it.getString(it.getColumnIndexOrThrow("title")),
                        subtitle = it.getString(it.getColumnIndexOrThrow("subtitle")),
                        timestampDisplay = it.getString(it.getColumnIndexOrThrow("timestamp_display")),
                        timestampIso = it.getString(it.getColumnIndexOrThrow("timestamp_iso")),
                        legajo = it.getString(it.getColumnIndexOrThrow("legajo")),
                        guardName = it.getString(it.getColumnIndexOrThrow("guard_name")),
                        objectiveId = it.getString(it.getColumnIndexOrThrow("objective_id")),
                        objectiveName = it.getString(it.getColumnIndexOrThrow("objective_name")),
                        gpsLat = it.getDouble(it.getColumnIndexOrThrow("gps_lat")),
                        gpsLng = it.getDouble(it.getColumnIndexOrThrow("gps_lng")),
                        distanceMeters = it.getDouble(it.getColumnIndexOrThrow("distance_meters")),
                        withinGeofence = it.getInt(it.getColumnIndexOrThrow("within_geofence")) == 1,
                        mockGpsDetected = it.getInt(it.getColumnIndexOrThrow("mock_gps_detected")) == 1,
                        isUnscheduledCoverage = it.getInt(it.getColumnIndexOrThrow("is_unscheduled_coverage")) == 1,
                        notes = CryptoManager.decrypt(it.getString(it.getColumnIndexOrThrow("encrypted_notes")) ?: ""),
                        photoFacePath = it.getString(it.getColumnIndexOrThrow("photo_face_path")) ?: "",
                        photoTorsoPath = it.getString(it.getColumnIndexOrThrow("photo_torso_path")) ?: "",
                        photoBadgePath = it.getString(it.getColumnIndexOrThrow("photo_badge_path")) ?: "",
                        photoBootsPath = it.getString(it.getColumnIndexOrThrow("photo_boots_path")) ?: "",
                        syncStatus = it.getString(it.getColumnIndexOrThrow("sync_status")),
                        reviewStatus = it.getString(it.getColumnIndexOrThrow("review_status"))
                    )
                )
            }
        }
        return list
    }

    fun getPendingSyncRecords(): List<HistoryRecord> {
        return getHistoryRecords("TODOS").filter { it.syncStatus == "PENDING_SYNC" }
    }

    fun getPendingSyncCount(): Int {
        val cursor = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM history_records WHERE sync_status = 'PENDING_SYNC'",
            null
        )
        return cursor.use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun markRecordSynced(guid: String, newReviewStatus: String = "Approved") {
        val cv = ContentValues().apply {
            put("sync_status", "SYNCED")
            put("review_status", newReviewStatus)
        }
        writableDatabase.update("history_records", cv, "guid = ?", arrayOf(guid))
    }

    fun updateReviewStatusByGuid(guid: String, newReviewStatus: String) {
        val cv = ContentValues().apply {
            put("review_status", newReviewStatus)
        }
        writableDatabase.update("history_records", cv, "guid = ?", arrayOf(guid))
    }

    // =========================================================================
    // RONDAS PERIMETRALES QR (RF-13)
    // =========================================================================
    fun getPatrolCheckpoints(): List<PatrolCheckpointItem> {
        val list = mutableListOf<PatrolCheckpointItem>()
        val cursor = readableDatabase.rawQuery("SELECT * FROM patrol_checkpoints ORDER BY id ASC", null)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    PatrolCheckpointItem(
                        id = it.getString(it.getColumnIndexOrThrow("id")),
                        qrCode = it.getString(it.getColumnIndexOrThrow("qr_code")),
                        name = it.getString(it.getColumnIndexOrThrow("name")),
                        completed = it.getInt(it.getColumnIndexOrThrow("completed")) == 1,
                        completedTime = it.getString(it.getColumnIndexOrThrow("completed_time")) ?: "",
                        gpsLat = it.getDouble(it.getColumnIndexOrThrow("gps_lat")),
                        gpsLng = it.getDouble(it.getColumnIndexOrThrow("gps_lng")),
                        incidentNotes = it.getString(it.getColumnIndexOrThrow("incident_notes")) ?: "",
                        syncStatus = it.getString(it.getColumnIndexOrThrow("sync_status"))
                    )
                )
            }
        }
        return list
    }

    fun completePatrolCheckpoint(
        checkpointId: String,
        timeStr: String,
        lat: Double,
        lng: Double,
        incidentNotes: String,
        isOnline: Boolean
    ) {
        val cv = ContentValues().apply {
            put("completed", 1)
            put("completed_time", timeStr)
            put("gps_lat", lat)
            put("gps_lng", lng)
            put("incident_notes", incidentNotes)
            put("sync_status", if (isOnline) "SYNCED" else "PENDING_SYNC")
        }
        writableDatabase.update("patrol_checkpoints", cv, "id = ?", arrayOf(checkpointId))
    }

    fun resetPatrolRound() {
        val cv = ContentValues().apply {
            put("completed", 0)
            put("completed_time", "")
            put("incident_notes", "")
            put("sync_status", "PENDING_SYNC")
        }
        writableDatabase.update("patrol_checkpoints", cv, null, null)
    }
}

