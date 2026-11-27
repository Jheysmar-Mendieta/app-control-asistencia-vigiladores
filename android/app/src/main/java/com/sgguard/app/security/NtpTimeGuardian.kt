package com.sgguard.app.security

import android.content.Context
import android.os.SystemClock
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Timestamp Securizado (Previsión de Fraude Horario).
object NtpTimeGuardian {
    private const val PREFS_NAME = "sgguard_monotonic_clock"
    private const val KEY_ANCHOR_EPOCH = "anchor_epoch_ms"
    private const val KEY_ANCHOR_ELAPSED = "anchor_elapsed_ms"

    private var anchorServerEpochMs: Long = 0L
    private var anchorElapsedRealtimeMs: Long = 0L
    var isNtpSyncedInSession: Boolean = false
        private set

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedEpoch = prefs.getLong(KEY_ANCHOR_EPOCH, 0L)
        val savedElapsed = prefs.getLong(KEY_ANCHOR_ELAPSED, 0L)
        val nowElapsed = SystemClock.elapsedRealtime()

        if (savedEpoch > 0L && savedElapsed > 0L && nowElapsed >= savedElapsed) {
            anchorServerEpochMs = savedEpoch
            anchorElapsedRealtimeMs = savedElapsed
        } else {
            anchorServerEpochMs = System.currentTimeMillis()
            anchorElapsedRealtimeMs = nowElapsed
            saveAnchor(context, anchorServerEpochMs, anchorElapsedRealtimeMs)
        }
    }

    fun syncWithServerAsync(context: Context, supabaseUrl: String, onSynced: ((Long) -> Unit)? = null) {
        Thread {
            try {
                val targetUrl = if (supabaseUrl.isNotBlank() && supabaseUrl.startsWith("http")) {
                    supabaseUrl
                } else {
                    "https://www.google.com"
                }
                val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                conn.connect()
                val serverDateMs = conn.date
                conn.disconnect()

                if (serverDateMs > 1700000000000L) {
                    val elapsedNow = SystemClock.elapsedRealtime()
                    anchorServerEpochMs = serverDateMs
                    anchorElapsedRealtimeMs = elapsedNow
                    isNtpSyncedInSession = true
                    saveAnchor(context, anchorServerEpochMs, anchorElapsedRealtimeMs)
                    onSynced?.invoke(serverDateMs)
                }
            } catch (_: Exception) {
                // Sin red: continúa operando con el Monotonic Clock resguardado
            }
        }.start()
    }

    private fun saveAnchor(context: Context, epochMs: Long, elapsedMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_ANCHOR_EPOCH, epochMs)
            .putLong(KEY_ANCHOR_ELAPSED, elapsedMs)
            .apply()
    }

    fun getTrustedEpochMs(): Long {
        val deltaElapsed = SystemClock.elapsedRealtime() - anchorElapsedRealtimeMs
        return if (anchorServerEpochMs > 0L && deltaElapsed >= 0L) {
            anchorServerEpochMs + deltaElapsed
        } else {
            System.currentTimeMillis()
        }
    }

    fun getFormattedTimestamp(): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy · HH:mm", Locale.getDefault())
        return sdf.format(Date(getTrustedEpochMs()))
    }

    fun getIsoTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(Date(getTrustedEpochMs()))
    }

    fun getShortTime(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(getTrustedEpochMs()))
    }

    fun getTimeSourceDescription(isOnline: Boolean): String {
        return if (isOnline && isNtpSyncedInSession) {
            "NTP / API Central Securizado"
        } else {
            "Reloj monotónico local (offline)"
        }
    }
}

