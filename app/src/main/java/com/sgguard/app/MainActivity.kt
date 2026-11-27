package com.sgguard.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.sgguard.app.data.GuardOfflineDatabase
import com.sgguard.app.data.GuardSession
import com.sgguard.app.data.HistoryRecord
import com.sgguard.app.data.ObjectiveTarget
import com.sgguard.app.network.SupabaseRepository
import com.sgguard.app.security.NtpTimeGuardian
import com.sgguard.app.ui.CameraAnalyzerView
import com.sgguard.app.ui.GuideOverlayMode
import java.util.UUID
import kotlin.math.*

class MainActivity : AppCompatActivity() {

    private lateinit var db: GuardOfflineDatabase
    private lateinit var rootContainer: FrameLayout

    // Estado de sesión y geolocalización en vivo (RF-01, RF-07)
    private var activeSession: GuardSession? = null
    private var selectedObjective: ObjectiveTarget? = null
    private var isUnscheduledCoverage: Boolean = false

    private var currentLat: Double = 0.0
    private var currentLng: Double = 0.0
    private var currentDistanceMeters: Double = 0.0
    private var isWithinGeofence: Boolean = false
    private var hasLocationFix: Boolean = false
    private var qrDialogOpen: Boolean = false
    private var lastWrongQrAt: Long = 0L
    private var isMockGpsDetected: Boolean = false
    private var isIndoorNoGpsMode: Boolean = false

    // Estado de navegación
    private enum class ScreenState {
        SCREEN_1_LOGIN,
        SCREEN_2_HOME,
        SCREEN_3_HISTORY,
        SCREEN_4_CAMERA,
        SCREEN_5_PATROL,
        SCREEN_PROFILE
    }

    private var currentScreen: ScreenState = ScreenState.SCREEN_1_LOGIN
    private var historyFilter: String = "TODOS" // TODOS, ASISTENCIA, PATRULLAJE

    // Flujo de Cámara Guiada (RF-03: 4 fotos Entrada / 1 foto Salida)
    private var isCheckInFlow: Boolean = true
    private var currentCameraStep: Int = 1 // 1..4 para Entrada, 1..1 para Salida
    private val capturedPhotoPaths = mutableMapOf<Int, String>()
    private var activeCameraView: CameraAnalyzerView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        db = GuardOfflineDatabase(this)
        NtpTimeGuardian.init(this)
        NtpTimeGuardian.syncWithServerAsync(this, SupabaseRepository.getSupabaseUrl(this))

        val objectives = db.getAllObjectives()
        selectedObjective = objectives.firstOrNull()

        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        setContentView(rootContainer)

        // RF-01: Persistencia de sesión encriptada para operación offline sin re-login
        activeSession = db.getActiveSession()
        if (activeSession != null) {
            selectedObjective = objectives.find { it.id == activeSession?.assignedObjectiveId } ?: objectives.firstOrNull()
            navigateTo(ScreenState.SCREEN_2_HOME)
        } else {
            navigateTo(ScreenState.SCREEN_1_LOGIN)
        }

        requestAppPermissionsIfNeeded()
        startLiveGpsTracking()
        registerAutoBackgroundSyncOnReconnect()
    }

    /**
     * RF-08: Sincronización automática en segundo plano en cuanto el dispositivo recupere
     * conectividad de datos móviles o Wi-Fi, más alerta inmediata si el supervisor pidió repetir foto (RF-11).
     */
    private fun registerAutoBackgroundSyncOnReconnect() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    if (activeSession != null && db.getPendingSyncCount() > 0) {
                        SupabaseRepository.syncPendingQueueAsync(
                            context = this@MainActivity,
                            db = db,
                            onRetakeAlert = { notice ->
                                runOnUiThread { showSupervisorRetakeAlert(notice) }
                            },
                            onComplete = { syncedCount, msg ->
                                if (syncedCount > 0) {
                                    runOnUiThread {
                                        Toast.makeText(this@MainActivity, "🔄 Auto-Sync RF-08: $msg", Toast.LENGTH_SHORT).show()
                                        if (currentScreen == ScreenState.SCREEN_2_HOME || currentScreen == ScreenState.SCREEN_3_HISTORY) {
                                            navigateTo(currentScreen)
                                        }
                                    }
                                }
                            }
                        )
                    }
                }
            })
        } catch (_: Exception) {
        }
    }

    private fun showSupervisorRetakeAlert(notice: String) {
        AlertDialog.Builder(this)
            .setTitle("📷 Alerta de Supervisión (RF-11)")
            .setMessage("$notice\n\n¿Deseas abrir la cámara en vivo ahora para repetir la fotografía observada?")
            .setPositiveButton("Tomar Foto Nueva") { _, _ ->
                isCheckInFlow = true
                currentCameraStep = when {
                    notice.contains("Foto 2", true) || notice.contains("Torso", true) -> 2
                    notice.contains("Foto 3", true) || notice.contains("Credencial", true) -> 3
                    notice.contains("Foto 4", true) || notice.contains("Calzado", true) -> 4
                    else -> 1
                }
                navigateTo(ScreenState.SCREEN_4_CAMERA)
            }
            .setNegativeButton("Más tarde", null)
            .show()
    }

    private fun requestAppPermissionsIfNeeded() {
        val perms = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), 1001)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val cameraIndex = permissions.indexOf(Manifest.permission.CAMERA)
            if (cameraIndex != -1 && grantResults.getOrNull(cameraIndex) == PackageManager.PERMISSION_GRANTED) {
                activeCameraView?.restartCameraPreview()
            }
            val fineIdx = permissions.indexOf(Manifest.permission.ACCESS_FINE_LOCATION)
            val coarseIdx = permissions.indexOf(Manifest.permission.ACCESS_COARSE_LOCATION)
            val locGranted = (fineIdx != -1 && grantResults.getOrNull(fineIdx) == PackageManager.PERMISSION_GRANTED) ||
                (coarseIdx != -1 && grantResults.getOrNull(coarseIdx) == PackageManager.PERMISSION_GRANTED)
            if (locGranted) {
                startLiveGpsTracking()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!hasLocationFix) {
            startLiveGpsTracking()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        activeCameraView?.closeCamera()
        activeCameraView = null
    }

    private var gpsTrackingStarted: Boolean = false

    @SuppressLint("MissingPermission")
    private fun startLiveGpsTracking() {
        val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) {
            return
        }
        try {
            val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager

            // 1. Tomar de inmediato la última ubicación conocida más reciente (evita quedar trabado bajo techo)
            val providersToCheck = mutableListOf<String>()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                providersToCheck.add(LocationManager.FUSED_PROVIDER)
            }
            providersToCheck.add(LocationManager.GPS_PROVIDER)
            providersToCheck.add(LocationManager.NETWORK_PROVIDER)
            providersToCheck.add(LocationManager.PASSIVE_PROVIDER)

            val bestLast = providersToCheck
                .mapNotNull { p -> try { lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
                .maxByOrNull { it.time }
            if (bestLast != null) {
                val mock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    bestLast.isMock
                } else {
                    @Suppress("DEPRECATION")
                    bestLast.isFromMockProvider
                }
                applyLocation(bestLast.latitude, bestLast.longitude, mock)
            }

            // 2. Pedir una lectura fresca única en Android 11+ (funciona rápido bajo techo y con ahorro de batería)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val activeProvider = when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.allProviders.contains(LocationManager.FUSED_PROVIDER) ->
                        LocationManager.FUSED_PROVIDER
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                    lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                    else -> null
                }
                if (activeProvider != null) {
                    try {
                        lm.getCurrentLocation(activeProvider, null, mainExecutor) { loc ->
                            if (loc != null) {
                                val mock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    loc.isMock
                                } else {
                                    @Suppress("DEPRECATION")
                                    loc.isFromMockProvider
                                }
                                applyLocation(loc.latitude, loc.longitude, mock)
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            if (gpsTrackingStarted) return
            gpsTrackingStarted = true

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    val mock = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        location.isMock
                    } else {
                        @Suppress("DEPRECATION")
                        location.isFromMockProvider
                    }
                    applyLocation(location.latitude, location.longitude, mock)
                }

                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && lm.allProviders.contains(LocationManager.FUSED_PROVIDER)) {
                try {
                    lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, 3000L, 2f, listener)
                } catch (_: Exception) {
                }
            }
            if (hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 3000L, 2f, listener)
            }
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 4000L, 5f, listener)
            }
        } catch (_: Exception) {
        }
    }

    private fun applyLocation(lat: Double, lng: Double, mock: Boolean) {
        val before = Triple(hasLocationFix, isWithinGeofence, isMockGpsDetected)
        currentLat = lat
        currentLng = lng
        hasLocationFix = true
        isMockGpsDetected = mock
        recalculateGeofenceDistance()
        val after = Triple(hasLocationFix, isWithinGeofence, isMockGpsDetected)
        if (before != after && currentScreen == ScreenState.SCREEN_2_HOME) {
            navigateTo(ScreenState.SCREEN_2_HOME)
        }
    }

    private fun recalculateGeofenceDistance() {
        val obj = selectedObjective ?: return
        if (!hasLocationFix) {
            isWithinGeofence = false
            return
        }
        currentDistanceMeters = calculateHaversineMeters(currentLat, currentLng, obj.lat, obj.lng)
        isWithinGeofence = currentDistanceMeters <= obj.radiusMeters
    }

    private fun calculateHaversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    private fun navigateTo(screen: ScreenState) {
        activeCameraView?.closeCamera()
        activeCameraView = null
        currentScreen = screen
        rootContainer.removeAllViews()

        when (screen) {
            ScreenState.SCREEN_1_LOGIN -> {
                setStatusBarStyle("#071A33", lightIcons = true)
                rootContainer.addView(buildScreen1Login())
            }
            ScreenState.SCREEN_2_HOME -> {
                setStatusBarStyle("#FFFFFF", lightIcons = false)
                rootContainer.addView(buildMainScaffold(buildScreen2Home(), activeTab = 0))
            }
            ScreenState.SCREEN_3_HISTORY -> {
                setStatusBarStyle("#FFFFFF", lightIcons = false)
                rootContainer.addView(buildMainScaffold(buildScreen3History(), activeTab = 1))
            }
            ScreenState.SCREEN_PROFILE -> {
                setStatusBarStyle("#FFFFFF", lightIcons = false)
                rootContainer.addView(buildMainScaffold(buildScreenProfile(), activeTab = 2))
            }
            ScreenState.SCREEN_4_CAMERA -> {
                setStatusBarStyle("#071A33", lightIcons = true)
                rootContainer.addView(buildScreen4Camera())
            }
            ScreenState.SCREEN_5_PATROL -> {
                setStatusBarStyle("#071A33", lightIcons = true)
                rootContainer.addView(buildScreen5Patrol())
            }
        }
    }

    private fun setStatusBarStyle(colorHex: String, lightIcons: Boolean) {
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.parseColor(colorHex)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightStatusBars = !lightIcons
    }

    // =========================================================================
    // SCREEN 1: LOGIN (Boceto Screen 1.pdf - RF-01)
    // =========================================================================
    private fun buildScreen1Login(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#071A33"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(48), dp(28), dp(32))
        }

        // Escudo Superior (Screen 1.pdf)
        val shieldBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                bottomMargin = dp(24)
            }
            background = roundedDrawable("#0F294A", dp(48), strokeColor = "#FFFFFF", strokeWidth = dp(3))
        }
        val shieldIcon = TextView(this).apply {
            text = "🛡️"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 40f)
            gravity = Gravity.CENTER
        }
        shieldBox.addView(shieldIcon, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        container.addView(shieldBox)

        // Título Principal
        val titleTv = TextView(this).apply {
            text = "Guard Attendance\n& Patrol App"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.15f)
        }
        container.addView(titleTv)

        val subtitleTv = TextView(this).apply {
            text = "Inicia sesión para continuar"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(32))
        }
        container.addView(subtitleTv)

        // Tarjeta Input 1: ID de empleado / Legajo (Screen 1.pdf)
        val idCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable("#1E3352", dp(16))
            setPadding(dp(20), dp(14), dp(20), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(16)
            }
        }
        val idLabel = TextView(this).apply {
            text = "👤  ID de empleado (Legajo o DNI)"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val idInput = EditText(this).apply {
            hint = "Ingresá tu Legajo o DNI"
            setText("")
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            background = null
            inputType = InputType.TYPE_CLASS_TEXT
            setPadding(dp(24), dp(6), 0, 0)
        }
        idCard.addView(idLabel)
        idCard.addView(idInput)
        container.addView(idCard)

        // Tarjeta Input 2: Contraseña con botón de visibilidad (Screen 1.pdf)
        val passCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedDrawable("#1E3352", dp(16))
            setPadding(dp(20), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(28)
            }
        }
        val passCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val passLabel = TextView(this).apply {
            text = "🔒  Contraseña"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val passInput = EditText(this).apply {
            hint = "Ingresá tu contraseña"
            setText("")
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            background = null
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(dp(24), dp(6), 0, 0)
        }
        passCol.addView(passLabel)
        passCol.addView(passInput)

        var passwordVisible = false
        val eyeBtn = TextView(this).apply {
            text = "👁"
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            setOnClickListener {
                passwordVisible = !passwordVisible
                passInput.inputType = if (passwordVisible) {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                } else {
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                }
                passInput.setSelection(passInput.text.length)
            }
        }
        passCard.addView(passCol)
        passCard.addView(eyeBtn)
        container.addView(passCard)

        val loginBtnText = TextView(this).apply {
            text = "Iniciar sesión      →"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Botón Azul: Iniciar sesión -> (Screen 1.pdf - Autentica contra tabla `guards` en Supabase)
        val loginBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundedDrawable("#0D6EFD", dp(16))
            setPadding(dp(24), dp(18), dp(24), dp(18))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(20)
            }
            setOnClickListener {
                val empId = idInput.text.toString().trim()
                val pwd = passInput.text.toString().trim()
                if (empId.isEmpty() || pwd.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Ingresá tu Legajo/DNI y tu contraseña", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                isEnabled = false
                loginBtnText.text = "Verificando..."
                SupabaseRepository.authenticateGuardAsync(this@MainActivity, empId, pwd) { session, errorMessage ->
                    runOnUiThread {
                        isEnabled = true
                        loginBtnText.text = "Iniciar sesión      →"
                        if (session != null) {
                            db.saveSession(session)
                            activeSession = session
                            val objs = db.getAllObjectives()
                            selectedObjective = objs.find { it.id == session.assignedObjectiveId } ?: objs.firstOrNull()
                            recalculateGeofenceDistance()
                            Toast.makeText(this@MainActivity, "¡Bienvenido, ${session.fullName}!", Toast.LENGTH_SHORT).show()
                            navigateTo(ScreenState.SCREEN_2_HOME)
                        } else {
                            AlertDialog.Builder(this@MainActivity)
                                .setTitle("No se pudo iniciar sesión")
                                .setMessage(errorMessage ?: "Verificá tu Legajo/DNI y contraseña.")
                                .setPositiveButton("Entendido", null)
                                .show()
                        }
                    }
                }
            }
        }
        loginBtn.addView(loginBtnText)
        container.addView(loginBtn)

        // Pie de página: Seguridad · Control · Confianza (Screen 1.pdf)
        val footerTv = TextView(this).apply {
            text = "Seguridad   ·   Control   ·   Confianza"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, dp(8))
        }
        container.addView(footerTv)

        scroll.addView(container)
        return scroll
    }

    // =========================================================================
    // SCAFFOLD CON BARRA DE NAVEGACIÓN INFERIOR (Inicio | Historial | Perfil)
    // =========================================================================
    private fun buildMainScaffold(contentView: View, activeTab: Int): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#F8FAFC"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        contentFrame.addView(contentView)
        root.addView(contentFrame)

        // Línea divisoria superior de barra inferior
        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#E2E8F0"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
        }
        root.addView(divider)

        // Barra inferior (Screen 2.pdf & Screen 3.pdf)
        val bottomNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

        val tabs = listOf(
            Triple("🏠", "Inicio", ScreenState.SCREEN_2_HOME),
            Triple("🕒", "Historial", ScreenState.SCREEN_3_HISTORY),
            Triple("👤", "Perfil", ScreenState.SCREEN_PROFILE)
        )

        tabs.forEachIndexed { index, (icon, label, targetScreen) ->
            val isSelected = index == activeTab
            val itemLayout = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (currentScreen != targetScreen) {
                        navigateTo(targetScreen)
                    }
                }
            }
            val iconTv = TextView(this).apply {
                text = icon
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
                gravity = Gravity.CENTER
            }
            val labelTv = TextView(this).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(if (isSelected) Color.parseColor("#0D6EFD") else Color.parseColor("#64748B"))
                typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                gravity = Gravity.CENTER
            }
            itemLayout.addView(iconTv)
            itemLayout.addView(labelTv)
            bottomNav.addView(itemLayout)
        }

        root.addView(bottomNav)
        return root
    }

    // =========================================================================
    // SCREEN 2: INICIO / HOME DEL VIGILADOR (Boceto Screen 2.pdf)
    // =========================================================================
    private fun buildScreen2Home(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.WHITE)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(24))
        }

        // 1. Encabezado con fecha/hora
        val dateTv = TextView(this).apply {
            text = activeSession?.shift?.let { "Turno: $it" } ?: ""
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(dp(2), dp(4), 0, dp(14))
        }
        container.addView(dateTv)

        // 2. Perfil del Vigilador: Avatar + "Hola, Juan Pérez" + "Empleado #12345" (Screen 2.pdf)
        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(22)
            }
        }
        val avatarBox = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply {
                rightMargin = dp(16)
            }
            background = roundedDrawable("#E2E8F0", dp(32))
        }
        val avatarIcon = TextView(this).apply {
            text = "👤"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f)
            gravity = Gravity.CENTER
        }
        avatarBox.addView(avatarIcon, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val greetingCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val helloTv = TextView(this).apply {
            text = "Hola, ${activeSession?.fullName ?: "Juan Pérez"}"
            setTextColor(Color.parseColor("#0F172A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val empIdTv = TextView(this).apply {
            val objLabel = selectedObjective?.name ?: "Planta Zárate"
            val covTag = if (isUnscheduledCoverage) " (Cobertura)" else ""
            text = "Empleado #${activeSession?.legajo ?: "12345"} · $objLabel$covTag"
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        }
        greetingCol.addView(helloTv)
        greetingCol.addView(empIdTv)
        profileRow.addView(avatarBox)
        profileRow.addView(greetingCol)
        container.addView(profileRow)

        // 3. Tarjeta de Geolocalización y Geofencing Informativo (RF-07 - Screen 2.pdf)
        recalculateGeofenceDistance()
        val gpsBgColor = when {
            !hasLocationFix -> "#64748B"
            isMockGpsDetected -> "#DC2626"
            isIndoorNoGpsMode -> "#6366F1"
            isWithinGeofence -> "#169C4B"
            else -> "#D97706"
        }
        val gpsTitle = when {
            !hasLocationFix -> "Buscando tu ubicación…"
            isMockGpsDetected -> "Ubicación falsa detectada"
            isIndoorNoGpsMode -> "Sin señal GPS precisa"
            isWithinGeofence -> "Estás en el objetivo"
            else -> "Estás a ${currentDistanceMeters.roundToInt()}m fuera del radio"
        }
        val gpsSubtitle = when {
            !hasLocationFix -> "Activá el GPS y esperá unos segundos"
            isMockGpsDetected -> "Desactivá las ubicaciones falsas de tu teléfono"
            isIndoorNoGpsMode -> "Se usará tu última ubicación conocida"
            isWithinGeofence -> "Ubicación verificada · ${NtpTimeGuardian.getShortTime()}"
            else -> "Podés fichar igual: queda registrado como fuera de radio"
        }

        container.addView(
            buildActionCard(
                bgColorHex = gpsBgColor,
                textColorHex = "#FFFFFF",
                subtitleColorHex = "#E2F8EB",
                iconText = "📍",
                title = gpsTitle,
                subtitle = gpsSubtitle,
                showChevron = false,
                onClick = {}
            )
        )

        // 4. Tarjeta de Cola de Sincronización Offline-First (RF-08 - Screen 2.pdf)
        val pendingCount = db.getPendingSyncCount()
        container.addView(
            buildActionCard(
                bgColorHex = "#EFF6FF",
                textColorHex = "#0F172A",
                subtitleColorHex = "#64748B",
                iconText = "🔄",
                title = "$pendingCount pendientes",
                subtitle = "Registros por enviar · Tocá para sincronizar",
                onClick = {
                    Toast.makeText(this@MainActivity, "Sincronizando...", Toast.LENGTH_SHORT).show()
                    SupabaseRepository.syncPendingQueueAsync(
                        context = this@MainActivity,
                        db = db,
                        onRetakeAlert = { notice ->
                            runOnUiThread { showSupervisorRetakeAlert(notice) }
                        },
                        onComplete = { _, msg ->
                            runOnUiThread {
                                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                                navigateTo(ScreenState.SCREEN_2_HOME)
                            }
                        }
                    )
                }
            )
        )

        // 5. Tarjeta Azul: Check-in / Registrar entrada (4 fotos obligatorias - Screen 2.pdf)
        container.addView(
            buildActionCard(
                bgColorHex = "#0D6EFD",
                textColorHex = "#FFFFFF",
                subtitleColorHex = "#DBEAFE",
                iconText = "🕒",
                title = "Check-in",
                subtitle = "Registrar entrada (4 fotos)",
                onClick = {
                    isCheckInFlow = true
                    currentCameraStep = 1
                    capturedPhotoPaths.clear()
                    navigateTo(ScreenState.SCREEN_4_CAMERA)
                }
            )
        )

        // 6. Tarjeta Azul Oscuro: Check-out / Registrar salida (1 foto obligatoria - Screen 2.pdf)
        container.addView(
            buildActionCard(
                bgColorHex = "#1E45B8",
                textColorHex = "#FFFFFF",
                subtitleColorHex = "#DBEAFE",
                iconText = "🕘",
                title = "Check-out",
                subtitle = "Registrar salida (1 foto)",
                onClick = {
                    isCheckInFlow = false
                    currentCameraStep = 1
                    capturedPhotoPaths.clear()
                    navigateTo(ScreenState.SCREEN_4_CAMERA)
                }
            )
        )

        // 7. Tarjeta Verde: Iniciar patrullaje / Escanear puntos de control (Screen 2.pdf)
        container.addView(
            buildActionCard(
                bgColorHex = "#159947",
                textColorHex = "#FFFFFF",
                subtitleColorHex = "#DCFCE7",
                iconText = "🛡️",
                title = "Iniciar patrullaje",
                subtitle = "Escanear puntos de control",
                onClick = {
                    navigateTo(ScreenState.SCREEN_5_PATROL)
                }
            )
        )

        scroll.addView(container)
        return scroll
    }

    private fun buildActionCard(
        bgColorHex: String,
        textColorHex: String,
        subtitleColorHex: String,
        iconText: String,
        title: String,
        subtitle: String,
        showChevron: Boolean = true,
        onClick: () -> Unit
    ): View {
        val card = LinearLayout(this).apply {
            elevation = dp(3).toFloat()
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedDrawable(bgColorHex, dp(18))
            setPadding(dp(20), dp(20), dp(20), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
            if (showChevron) setOnClickListener { onClick() }
        }

        val iconTv = TextView(this).apply {
            text = iconText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            background = roundedDrawable("#26FFFFFF", dp(14))
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(16) }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val titleTv = TextView(this).apply {
            text = title
            setTextColor(Color.parseColor(textColorHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val subTv = TextView(this).apply {
            text = subtitle
            setTextColor(Color.parseColor(subtitleColorHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, dp(3), 0, 0)
        }

        textCol.addView(titleTv)
        textCol.addView(subTv)

        val chevronTv = TextView(this).apply {
            text = "›"
            setTextColor(Color.parseColor(textColorHex))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            setPadding(dp(8), 0, 0, 0)
        }

        card.addView(iconTv)
        card.addView(textCol)
        if (showChevron) card.addView(chevronTv)
        return card
    }

    // =========================================================================
    // SCREEN 3: HISTORIAL DE MARCACIONES EN EL MÓVIL (Boceto Screen 3.pdf - RF-09)
    // =========================================================================
    private fun buildScreen3History(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.WHITE)
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(24))
        }

        // Encabezado: 🕒 Historial
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(20)
            }
        }
        val titleTv = TextView(this).apply {
            text = "🕒   Historial"
            setTextColor(Color.parseColor("#0F172A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        headerRow.addView(titleTv)
        container.addView(headerRow)

        // Chips de Filtro: Todos | Asistencia | Patrullaje (Screen 3.pdf)
        val filterRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(20)
            }
        }
        val filters = listOf(
            "TODOS" to "Todos",
            "ASISTENCIA" to "Asistencia",
            "PATRULLAJE" to "Patrullaje"
        )
        filters.forEach { (key, label) ->
            val selected = historyFilter == key
            val pill = TextView(this).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#1E293B"))
                background = roundedDrawable(if (selected) "#0D6EFD" else "#F1F5F9", dp(24))
                setPadding(dp(22), dp(10), dp(22), dp(10))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = dp(10)
                }
                setOnClickListener {
                    historyFilter = key
                    navigateTo(ScreenState.SCREEN_3_HISTORY)
                }
            }
            filterRow.addView(pill)
        }
        container.addView(filterRow)

        // Listado de Registros (Screen 3.pdf)
        val records = db.getHistoryRecords(historyFilter)
        records.forEach { rec ->
            val itemRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(16), 0, dp(16))
                setOnClickListener {
                    if (rec.reviewStatus == "Rejected") {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Re-toma Solicitada por Supervisor")
                            .setMessage("Observación: ${rec.notes}\n\n¿Deseas abrir la cámara en vivo para tomar una nueva evidencia fotográfica?")
                            .setPositiveButton("Repetir Foto Ahora") { _, _ ->
                                isCheckInFlow = true
                                currentCameraStep = 1
                                navigateTo(ScreenState.SCREEN_4_CAMERA)
                            }
                            .setNegativeButton("Cancelar", null)
                            .show()
                    } else {
                        Toast.makeText(
                            this@MainActivity,
                            "GUID: ${rec.guid}\nNotas: ${rec.notes}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }

            val leftIcon = TextView(this).apply {
                text = when {
                    rec.syncStatus == "PENDING_SYNC" -> "🔄"
                    rec.category == "PATRULLAJE" -> "🛡️"
                    else -> "✅"
                }
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                setPadding(0, 0, dp(16), 0)
            }

            val centerCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val recTitle = TextView(this).apply {
                text = rec.title
                setTextColor(Color.parseColor("#0F172A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val recSub = TextView(this).apply {
                text = rec.subtitle
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, dp(2), 0, dp(2))
            }
            val recTime = TextView(this).apply {
                text = rec.timestampDisplay
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }
            centerCol.addView(recTitle)
            centerCol.addView(recSub)
            centerCol.addView(recTime)

            // Badge de estado (Approved, Pending sync, Rejected - Screen 3.pdf)
            val (badgeBg, badgeTextColor) = when (rec.reviewStatus) {
                "Pending sync" -> "#FEF08A" to "#92400E"
                "Rejected" -> "#FECACA" to "#991B1B"
                else -> "#4ADE80" to "#064E3B"
            }
            val badgeTv = TextView(this).apply {
                text = rec.reviewStatus
                setTextColor(Color.parseColor(badgeTextColor))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                background = roundedDrawable(badgeBg, dp(16))
                setPadding(dp(14), dp(6), dp(14), dp(6))
            }

            itemRow.addView(leftIcon)
            itemRow.addView(centerCol)
            itemRow.addView(badgeTv)
            container.addView(itemRow)

            val div = View(this).apply {
                setBackgroundColor(Color.parseColor("#F1F5F9"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            }
            container.addView(div)
        }

        scroll.addView(container)
        return scroll
    }

    // =========================================================================
    // SCREEN 4: CAPTURA GUIADA DE EVIDENCIA FOTOGRÁFICA (Boceto Screen 4.pdf)
    // =========================================================================
    private fun buildScreen4Camera(): View {
        val totalSteps = if (isCheckInFlow) 4 else 1

        val (stepTitle, stepInstruction, overlayMode) = when (currentCameraStep) {
            1 -> Triple(
                if (isCheckInFlow) "Paso 1 de 4: Rostro" else "Paso 1 de 1: Rostro (Salida)",
                "Coloca tu rostro dentro del marco",
                GuideOverlayMode.FACE_OVAL
            )
            2 -> Triple(
                "Paso 2 de 4: Torso",
                "Extiende el brazo para verificar chaqueta y distintivos",
                GuideOverlayMode.TORSO_FRAME
            )
            3 -> Triple(
                "Paso 3 de 4: Credencial",
                "Enfoca en detalle el carnet identificatorio (OCR)",
                GuideOverlayMode.BADGE_RECT
            )
            else -> Triple(
                "Paso 4 de 4: Pies / Calzado",
                "Apunta hacia abajo para verificar calzado reglamentario",
                GuideOverlayMode.BOOTS_FRAME
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#071A33"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Header: <-  Check-in / Check-out (Screen 4.pdf)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(12))
        }
        val backBtn = TextView(this).apply {
            text = "←"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(dp(4), dp(4), dp(16), dp(4))
            setOnClickListener { navigateTo(ScreenState.SCREEN_2_HOME) }
        }
        val headerTitle = TextView(this).apply {
            text = if (isCheckInFlow) "Check-in" else "Check-out"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val flashIndicator = TextView(this).apply {
            text = ""
            minWidth = dp(40)
            setTextColor(Color.parseColor("#93C5FD"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
        }
        header.addView(backBtn)
        header.addView(headerTitle)
        header.addView(flashIndicator)
        root.addView(header)

        // 2. Stepper de 4 círculos conectados (Screen 4.pdf)
        if (isCheckInFlow) {
            val stepperRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(dp(40), dp(8), dp(40), dp(14))
            }
            for (s in 1..4) {
                val dot = View(this).apply {
                    val active = s <= currentCameraStep
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                    background = roundedDrawable(
                        if (active) "#0D6EFD" else "#334155",
                        dp(11),
                        strokeColor = if (s == currentCameraStep) "#FFFFFF" else null,
                        strokeWidth = dp(4)
                    )
                }
                stepperRow.addView(dot)
                if (s < 4) {
                    val line = View(this).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(44), dp(3))
                        setBackgroundColor(if (s < currentCameraStep) Color.parseColor("#0D6EFD") else Color.parseColor("#334155"))
                    }
                    stepperRow.addView(line)
                }
            }
            root.addView(stepperRow)
        }

        // 3. Subtítulo del Paso e Instrucción (Screen 4.pdf)
        val stepTv = TextView(this).apply {
            text = stepTitle
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val instructionTv = TextView(this).apply {
            text = stepInstruction
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(4), dp(20), dp(16))
        }
        root.addView(stepTv)
        root.addView(instructionTv)

        // 4. Visor de Cámara con Guías Superpuestas (Screen 4.pdf)
        val cameraWrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                leftMargin = dp(20)
                rightMargin = dp(20)
            }
        }
        val camView = CameraAnalyzerView(this).apply {
            guideMode = overlayMode
        }
        activeCameraView = camView
        cameraWrapper.addView(camView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(cameraWrapper)

        // 5. Controles Inferiores: Disparador Circular + Botón Rotar Cámara (Screen 4.pdf)
        val bottomControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(32))
        }

        val leftSpacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
        }

        // Botón obturador circular con anillo azul (Screen 4.pdf)
        val shutterBtn = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(78), dp(78)).apply { leftMargin = dp(36); rightMargin = dp(36) }
            background = roundedDrawable("#FFFFFF", dp(39), strokeColor = "#0D6EFD", strokeWidth = dp(5))
            setOnClickListener {
                val report = camView.captureAndAnalyzePhoto(currentCameraStep)
                if (report.flashAutoActivated) {
                    Toast.makeText(this@MainActivity, "⚡ Poca luz: se activó el flash", Toast.LENGTH_SHORT).show()
                }
                if (report.isDark || report.isBlurry) {
                    // RF-04: Validación Previa No Bloqueante
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("La foto salió oscura o borrosa")
                        .setMessage("Para una buena verificación conviene repetirla. ¿Querés volver a tomarla?")
                        .setPositiveButton("Repetir foto") { _, _ ->
                            camView.forceLowLightSimulation = false
                        }
                        .setNegativeButton("Continuar sin bloquear") { _, _ ->
                            camView.forceLowLightSimulation = false
                            advanceCameraStepOrFinish(report.savedFilePath, totalSteps)
                        }
                        .show()
                } else {
                    advanceCameraStepOrFinish(report.savedFilePath, totalSteps)
                }
            }
        }

        val flipBtn = TextView(this).apply {
            text = "🔄"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            gravity = Gravity.CENTER
            background = roundedDrawable("#1E3352", dp(26))
            layoutParams = LinearLayout.LayoutParams(dp(52), dp(52))
            setOnClickListener { camView.toggleCameraLens() }
        }

        bottomControls.addView(leftSpacer)
        bottomControls.addView(shutterBtn)
        bottomControls.addView(flipBtn)
        root.addView(bottomControls)

        return root
    }

    private fun advanceCameraStepOrFinish(savedPath: String, totalSteps: Int) {
        capturedPhotoPaths[currentCameraStep] = savedPath
        if (currentCameraStep < totalSteps) {
            currentCameraStep++
            navigateTo(ScreenState.SCREEN_4_CAMERA)
        } else {
            showConfirmAttendanceDialog()
        }
    }

    /**
     * RF-06: Observaciones de Inicio de Turno + Confirmación de Fichaje con Timestamp NTP/Monotonic (RF-02)
     */
    private fun showConfirmAttendanceDialog() {
        val input = EditText(this).apply {
            hint = "Ej: Sin novedades"
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }

        val objName = selectedObjective?.name ?: "Planta Zárate"
        val gpsNotice = if (!hasLocationFix) {
            "📍 Todavía no tenemos tu ubicación. Podés fichar igual y quedará registrado sin ubicación."
        } else if (isWithinGeofence) {
            "✅ Estás dentro del objetivo $objName"
        } else {
            "⚠️ Estás a ${currentDistanceMeters.roundToInt()} m fuera del radio asignado. Podés fichar igual y quedará registrado."
        }

        AlertDialog.Builder(this)
            .setTitle(if (isCheckInFlow) "Confirmar Check-in" else "Confirmar Check-out")
            .setMessage("$gpsNotice\n\nObservaciones (opcional):")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Confirmar Fichaje") { _, _ ->
                val online = SupabaseRepository.isNetworkAvailable(this)
                val supabaseReady = SupabaseRepository.isConfigured(this)
                val guid = UUID.randomUUID().toString()
                val rec = HistoryRecord(
                    id = "CHK-${System.currentTimeMillis() % 100000}",
                    guid = guid,
                    category = "ASISTENCIA",
                    title = if (isCheckInFlow) "Check-in" else "Check-out",
                    subtitle = if (isUnscheduledCoverage) "$objName (Cobertura)" else objName,
                    timestampDisplay = NtpTimeGuardian.getFormattedTimestamp(),
                    timestampIso = NtpTimeGuardian.getIsoTimestamp(),
                    legajo = activeSession?.legajo ?: "12345",
                    guardName = activeSession?.fullName ?: "Juan Pérez",
                    objectiveId = selectedObjective?.id ?: "OBJ-001",
                    objectiveName = objName,
                    gpsLat = currentLat,
                    gpsLng = currentLng,
                    distanceMeters = currentDistanceMeters,
                    withinGeofence = isWithinGeofence,
                    mockGpsDetected = isMockGpsDetected,
                    isUnscheduledCoverage = isUnscheduledCoverage,
                    notes = input.text.toString().ifBlank { "Sin novedades reportadas." },
                    photoFacePath = capturedPhotoPaths[1] ?: "",
                    photoTorsoPath = capturedPhotoPaths[2] ?: "",
                    photoBadgePath = capturedPhotoPaths[3] ?: "",
                    photoBootsPath = capturedPhotoPaths[4] ?: "",
                    syncStatus = "PENDING_SYNC",
                    reviewStatus = "Pending sync"
                )
                db.insertHistoryRecord(rec)

                if (online && supabaseReady) {
                    SupabaseRepository.syncPendingQueueAsync(this, db) { _, msg ->
                        runOnUiThread {
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                            navigateTo(ScreenState.SCREEN_2_HOME)
                        }
                    }
                } else {
                    Toast.makeText(
                        this,
                        "Sin conexión: fichaje guardado. Se enviará automáticamente.",
                        Toast.LENGTH_LONG
                    ).show()
                    navigateTo(ScreenState.SCREEN_2_HOME)
                }
            }
            .show()
    }

    // =========================================================================
    // SCREEN 5: PATRULLAJE / RONDAS PERIMETRALES QR (Boceto Screen 5.pdf - RF-13)
    // =========================================================================
    private fun buildScreen5Patrol(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#071A33"))
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        // 1. Header: <-  Patrullaje (Screen 5.pdf)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(14))
        }
        val backBtn = TextView(this).apply {
            text = "←"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(dp(4), dp(4), dp(18), dp(4))
            setOnClickListener { navigateTo(ScreenState.SCREEN_2_HOME) }
        }
        val titleTv = TextView(this).apply {
            text = "Patrullaje"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val resetBtn = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(1))
        }
        header.addView(backBtn)
        header.addView(titleTv)
        header.addView(resetBtn)
        root.addView(header)

        // 2. Visor QR Superior con esquinas azules (Screen 5.pdf)
        val qrCamWrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(250)).apply {
                leftMargin = dp(18)
                rightMargin = dp(18)
                bottomMargin = dp(14)
            }
        }
        val qrCam = CameraAnalyzerView(this).apply {
            guideMode = GuideOverlayMode.QR_SCANNER
            onQrDetected = { text -> handleScannedQr(text) }
        }
        activeCameraView = qrCam
        qrCamWrapper.addView(qrCam, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        val scanHint = TextView(this).apply {
            text = "Apuntá la cámara al código QR del punto"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            background = roundedDrawable("#B3071A33", dp(20))
            setPadding(dp(16), dp(8), dp(16), dp(8))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = dp(12)
            }
        }
        qrCamWrapper.addView(scanHint)
        root.addView(qrCamWrapper)

        // 3. Hoja Blanca Inferior: Puntos de control (solo esquinas superiores redondeadas)
        val bottomSheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val r = dp(24).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.WHITE)
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
            setPadding(dp(22), dp(22), dp(22), dp(16))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val checkpoints = db.getPatrolCheckpoints()
        val completedCount = checkpoints.count { it.completed }

        val sheetHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
        }
        val cpHeaderTitle = TextView(this).apply {
            text = "Puntos de control"
            setTextColor(Color.parseColor("#0F172A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val cpCounterTv = TextView(this).apply {
            text = "$completedCount/${checkpoints.size}"
            setTextColor(Color.parseColor("#334155"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        }
        sheetHeader.addView(cpHeaderTitle)
        sheetHeader.addView(cpCounterTv)
        bottomSheet.addView(sheetHeader)

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        checkpoints.forEach { cp ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(14), 0, dp(14))
            }

            // Círculo verde con check o círculo gris vacío (Screen 5.pdf)
            val statusCircle = TextView(this).apply {
                text = if (cp.completed) "✓" else ""
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                    rightMargin = dp(16)
                }
                background = if (cp.completed) {
                    roundedDrawable("#169C4B", dp(17))
                } else {
                    roundedDrawable("#FFFFFF", dp(17), strokeColor = "#CBD5E1", strokeWidth = dp(3))
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val nameTv = TextView(this).apply {
                text = cp.name
                setTextColor(Color.parseColor("#0F172A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val subTv = TextView(this).apply {
                val anomalyTag = if (cp.incidentNotes.isNotBlank()) " · ⚠ ${cp.incidentNotes}" else ""
                text = if (cp.completed) "Completado · ${cp.completedTime}$anomalyTag" else "Pendiente"
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, dp(2), 0, 0)
            }
            textCol.addView(nameTv)
            textCol.addView(subTv)

            val chevron = TextView(this).apply {
                text = "›"
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            }

            row.addView(statusCircle)
            row.addView(textCol)
            listCol.addView(row)

            val div = View(this).apply {
                setBackgroundColor(Color.parseColor("#F1F5F9"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            }
            listCol.addView(div)
        }

        listScroll.addView(listCol)
        bottomSheet.addView(listScroll)
        root.addView(bottomSheet)
        return root
    }

    private fun handleScannedQr(rawText: String) {
        if (currentScreen != ScreenState.SCREEN_5_PATROL || qrDialogOpen) return
        val code = rawText.trim()
        val cp = db.getPatrolCheckpoints().firstOrNull { it.qrCode.equals(code, ignoreCase = true) }
        val now = System.currentTimeMillis()
        when {
            cp == null -> {
                if (now - lastWrongQrAt > 2500) {
                    lastWrongQrAt = now
                    Toast.makeText(this, "Este código QR no pertenece a este objetivo.", Toast.LENGTH_SHORT).show()
                }
            }
            cp.completed -> {
                if (now - lastWrongQrAt > 2500) {
                    lastWrongQrAt = now
                    Toast.makeText(this, "Ya registraste \"${cp.name}\" en esta ronda.", Toast.LENGTH_SHORT).show()
                }
            }
            else -> {
                qrDialogOpen = true
                activeCameraView?.qrScanningEnabled = false
                promptScanQrCheckpoint(cp.id, cp.name)
            }
        }
    }

    private fun promptScanQrCheckpoint(checkpointId: String, checkpointName: String) {
        val dialogLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(6))
        }
        val incidentInput = EditText(this).apply {
            hint = "Novedad (opcional). Ej: candado roto"
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        var attachedAnomalyPhotoPath = ""
        val attachPhotoCheck = CheckBox(this).apply {
            text = "📷 Adjuntar foto de la novedad"
            setTextColor(Color.parseColor("#0F172A"))
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) {
                    val report = activeCameraView?.captureAndAnalyzePhoto(1)
                    attachedAnomalyPhotoPath = report?.savedFilePath ?: ""
                    Toast.makeText(this@MainActivity, "📷 Foto adjuntada.", Toast.LENGTH_SHORT).show()
                } else {
                    attachedAnomalyPhotoPath = ""
                }
            }
        }
        dialogLayout.addView(incidentInput)
        dialogLayout.addView(attachPhotoCheck)

        AlertDialog.Builder(this)
            .setTitle("Punto escaneado: $checkpointName")
            .setOnDismissListener {
                qrDialogOpen = false
                activeCameraView?.qrScanningEnabled = true
            }
            .setMessage(
                "Punto: $checkpointName\nHora: ${NtpTimeGuardian.getShortTime()} hs"
            )
            .setView(dialogLayout)
            .setPositiveButton("Confirmar Escaneo QR") { _, _ ->
                val shortTime = NtpTimeGuardian.getShortTime()
                val online = SupabaseRepository.isNetworkAvailable(this)
                val rawNotes = incidentInput.text.toString().trim()
                val notes = if (attachedAnomalyPhotoPath.isNotBlank()) {
                    "${rawNotes.ifBlank { "Anomalía reportada" }} [Foto adjunta]"
                } else {
                    rawNotes
                }

                db.completePatrolCheckpoint(
                    checkpointId = checkpointId,
                    timeStr = shortTime,
                    lat = currentLat,
                    lng = currentLng,
                    incidentNotes = notes,
                    isOnline = online && SupabaseRepository.isConfigured(this)
                )

                val patrolRec = HistoryRecord(
                    id = "PAT-${System.currentTimeMillis() % 100000}",
                    guid = UUID.randomUUID().toString(),
                    category = "PATRULLAJE",
                    title = "Patrullaje",
                    subtitle = "Punto: $checkpointName",
                    timestampDisplay = NtpTimeGuardian.getFormattedTimestamp(),
                    timestampIso = NtpTimeGuardian.getIsoTimestamp(),
                    legajo = activeSession?.legajo ?: "1001",
                    guardName = activeSession?.fullName ?: "Vigilador",
                    objectiveId = selectedObjective?.id ?: "OBJ-001",
                    objectiveName = selectedObjective?.name ?: "Planta Zárate",
                    gpsLat = currentLat,
                    gpsLng = currentLng,
                    distanceMeters = currentDistanceMeters,
                    withinGeofence = isWithinGeofence,
                    mockGpsDetected = isMockGpsDetected,
                    isUnscheduledCoverage = isUnscheduledCoverage,
                    notes = notes.ifBlank { "Punto verificado sin novedades." },
                    photoFacePath = attachedAnomalyPhotoPath,
                    photoTorsoPath = "",
                    photoBadgePath = "",
                    photoBootsPath = "",
                    syncStatus = "PENDING_SYNC",
                    reviewStatus = "Pending sync"
                )
                db.insertHistoryRecord(patrolRec)

                if (online && SupabaseRepository.isConfigured(this)) {
                    SupabaseRepository.syncPendingQueueAsync(this, db) { _, _ -> }
                }

                Toast.makeText(this, "Punto '$checkpointName' registrado ($shortTime hs)", Toast.LENGTH_SHORT).show()
                navigateTo(ScreenState.SCREEN_5_PATROL)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // =========================================================================
    // PANTALLA PERFIL Y CONFIGURACIÓN SUPABASE / CASOS BORDE (Sección 6)
    // =========================================================================
    private fun buildScreenProfile(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.WHITE)
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(24))
        }

        val avatar = TextView(this).apply {
            text = (activeSession?.fullName ?: "V").trim().take(1).uppercase()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = roundedDrawable("#0D6EFD", dp(48))
            layoutParams = LinearLayout.LayoutParams(dp(96), dp(96)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
        }
        container.addView(avatar)
        container.addView(TextView(this).apply {
            text = activeSession?.fullName ?: "Vigilador"
            setTextColor(Color.parseColor("#0F172A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
        })
        container.addView(TextView(this).apply {
            text = "Legajo #${activeSession?.legajo ?: ""}"
            setTextColor(Color.parseColor("#64748B"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(22))
        })

        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable("#F8FAFC", dp(18), strokeColor = "#E2E8F0", strokeWidth = dp(1))
            setPadding(dp(20), dp(10), dp(20), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(22)
            }
        }
        val details = listOf(
            "DNI" to (activeSession?.dni ?: "-"),
            "Objetivo" to (selectedObjective?.name ?: "-"),
            "Turno" to (activeSession?.shift ?: "-")
        )
        details.forEachIndexed { i, (label, value) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(12), 0, dp(12))
            }
            row.addView(TextView(this).apply {
                text = label
                setTextColor(Color.parseColor("#64748B"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = value
                setTextColor(Color.parseColor("#0F172A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                gravity = Gravity.END
            })
            infoCard.addView(row)
            if (i < details.size - 1) {
                infoCard.addView(View(this).apply {
                    setBackgroundColor(Color.parseColor("#E2E8F0"))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
                })
            }
        }
        container.addView(infoCard)

        // Botón Cerrar Sesión con validación de datos pendientes (Caso Borde Sección 6)
        container.addView(
            buildActionCard(
                bgColorHex = "#FEE2E2",
                textColorHex = "#991B1B",
                subtitleColorHex = "#B91C1C",
                iconText = "🚪",
                title = "Cerrar sesión",
                subtitle = "Salir de tu cuenta",
                onClick = { handleLogoutWithPendingCheck() }
            )
        )

        scroll.addView(container)
        return scroll
    }

    /**
     * Caso Borde Sección 6: Cambio de Dispositivo con Datos Pendientes.
     * Se emite una alerta visual en la app si el usuario intenta cerrar sesión teniendo
     * registros en cola pendientes de sincronización.
     */
    private fun handleLogoutWithPendingCheck() {
        val pendingCount = db.getPendingSyncCount()
        if (pendingCount > 0) {
            AlertDialog.Builder(this)
                .setTitle("⚠️ Datos Pendientes de Sincronización")
                .setMessage(
                    "Tienes $pendingCount marcaciones en la base de datos SQLite local pendientes de envío.\n\n" +
                            "Según el protocolo operativo (Sección 6), te recomendamos sincronizar antes de cerrar sesión o cambiar de dispositivo."
                )
                .setPositiveButton("Sincronizar Ahora") { _, _ ->
                    SupabaseRepository.syncPendingQueueAsync(this, db) { _, msg ->
                        runOnUiThread {
                            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                            navigateTo(ScreenState.SCREEN_PROFILE)
                        }
                    }
                }
                .setNegativeButton("Cerrar Sesión Igual") { _, _ ->
                    db.clearSession()
                    activeSession = null
                    navigateTo(ScreenState.SCREEN_1_LOGIN)
                }
                .setNeutralButton("Cancelar", null)
                .show()
        } else {
            db.clearSession()
            activeSession = null
            navigateTo(ScreenState.SCREEN_1_LOGIN)
        }
    }

    // =========================================================================
    // HELPERS UI
    // =========================================================================
    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun roundedDrawable(
        fillColorHex: String,
        radiusPx: Int,
        strokeColor: String? = null,
        strokeWidth: Int = 0
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx.toFloat()
            setColor(Color.parseColor(fillColorHex))
            if (strokeColor != null && strokeWidth > 0) {
                setStroke(strokeWidth, Color.parseColor(strokeColor))
            }
        }
    }
}

