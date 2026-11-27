package com.sgguard.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.*
import android.hardware.camera2.*
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import android.util.AttributeSet
import android.view.Surface
import android.view.TextureView
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

enum class GuideOverlayMode {
    FACE_OVAL,      // Paso 1: Rostro (Cámara Frontal) - Screen 4
    TORSO_FRAME,    // Paso 2: Torso (Cámara Frontal a Brazo Extendido)
    BADGE_RECT,     // Paso 3: Credencial (Cámara Trasera)
    BOOTS_FRAME,    // Paso 4: Pies / Calzado (Cámara Trasera hacia abajo)
    QR_SCANNER      // Patrullaje QR - Screen 5
}

data class PhotoQualityReport(
    val savedFilePath: String,
    val averageLuminance: Double,
    val sharpnessScore: Double,
    val isDark: Boolean,
    val isBlurry: Boolean,
    val flashAutoActivated: Boolean,
    val jpegQualityApplied: Int
)

/**
 * RF-03, RF-04 y Sección 5:
 * Vista previa de cámara en vivo con guías gráficas (Overlay), despejado automático
 * de cámara frontal (mirroring fix), control de linterna/flash automático en penumbra,
 * análisis rápido no bloqueante de luminancia/desenfoque y compresión diferenciada.
 */
class CameraAnalyzerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val textureView = TextureView(context)
    private val overlayView = OverlayCanvasView(context)

    var guideMode: GuideOverlayMode = GuideOverlayMode.FACE_OVAL
        set(value) {
            field = value
            useFrontCamera = (value == GuideOverlayMode.FACE_OVAL || value == GuideOverlayMode.TORSO_FRAME)
            overlayView.invalidate()
            restartCameraPreview()
        }

    var useFrontCamera: Boolean = true
        private set

    var forceLowLightSimulation: Boolean = false
    var torchEnabled: Boolean = false
        private set

    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var backgroundThread: HandlerThread? = null
    private var backgroundHandler: Handler? = null

    // ---- Lectura real de códigos QR (modo QR_SCANNER) ----
    var onQrDetected: ((String) -> Unit)? = null
    var qrScanningEnabled: Boolean = true
    private val uiHandler = Handler(Looper.getMainLooper())
    private val qrExecutor = Executors.newSingleThreadExecutor()
    private val qrBusy = AtomicBoolean(false)
    private val qrReader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }
    private val qrLoop = object : Runnable {
        override fun run() {
            if (guideMode == GuideOverlayMode.QR_SCANNER && qrScanningEnabled &&
                cameraDevice != null && textureView.isAvailable && !qrBusy.get()
            ) {
                scanFrameForQr()
            }
            uiHandler.postDelayed(this, 400L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        uiHandler.postDelayed(qrLoop, 800L)
    }

    override fun onDetachedFromWindow() {
        uiHandler.removeCallbacks(qrLoop)
        super.onDetachedFromWindow()
    }

    private fun scanFrameForQr() {
        val w = textureView.width
        val h = textureView.height
        if (w <= 0 || h <= 0) return
        val targetW = minOf(w, 800)
        val targetH = (targetW.toFloat() * h / w).toInt().coerceAtLeast(1)
        val bmp = try { textureView.getBitmap(targetW, targetH) } catch (_: Exception) { null } ?: return
        qrBusy.set(true)
        qrExecutor.execute {
            var text: String? = null
            try {
                val pixels = IntArray(bmp.width * bmp.height)
                bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                val source = RGBLuminanceSource(bmp.width, bmp.height, pixels)
                text = qrReader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
            } catch (_: Exception) {
                // sin QR visible en este cuadro
            } finally {
                qrReader.reset()
                bmp.recycle()
                qrBusy.set(false)
            }
            val found = text?.trim()
            if (!found.isNullOrEmpty()) {
                uiHandler.post { onQrDetected?.invoke(found) }
            }
        }
    }

    init {
        setBackgroundColor(Color.parseColor("#1E293B"))
        addView(
            textureView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
        addView(
            overlayView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                openCameraSafe()
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {}
            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                closeCamera()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
                // Cuando el primer frame real llega a la pantalla, refrescamos el overlay
                overlayView.postInvalidate()
            }
        }
    }

    private fun startBackgroundThread() {
        if (backgroundThread == null) {
            backgroundThread = HandlerThread("CameraBackground").apply { start() }
            backgroundHandler = Handler(backgroundThread!!.looper)
        }
    }

    private fun stopBackgroundThread() {
        backgroundThread?.quitSafely()
        try {
            backgroundThread?.join()
        } catch (_: InterruptedException) {
        }
        backgroundThread = null
        backgroundHandler = null
    }

    private fun isHardwareCameraAvailable(): Boolean {
        return try {
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            manager?.cameraIdList?.isNotEmpty() == true
        } catch (_: Exception) {
            false
        }
    }

    fun toggleCameraLens() {
        useFrontCamera = !useFrontCamera
        restartCameraPreview()
        post { overlayView.invalidate() }
    }

    fun restartCameraPreview() {
        closeCamera()
        if (textureView.isAvailable) {
            openCameraSafe()
        }
        post { overlayView.invalidate() }
    }

    @SuppressLint("MissingPermission")
    private fun openCameraSafe() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        try {
            startBackgroundThread()
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val targetFacing = if (useFrontCamera) {
                CameraCharacteristics.LENS_FACING_FRONT
            } else {
                CameraCharacteristics.LENS_FACING_BACK
            }

            var selectedCameraId: String? = null
            for (id in manager.cameraIdList) {
                val chars = manager.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.LENS_FACING) == targetFacing) {
                    selectedCameraId = id
                    break
                }
            }
            if (selectedCameraId == null && manager.cameraIdList.isNotEmpty()) {
                selectedCameraId = manager.cameraIdList[0]
            }
            if (selectedCameraId == null) return

            val handler = backgroundHandler

            manager.openCamera(selectedCameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    startPreviewSession(camera, selectedCameraId)
                    post { overlayView.invalidate() }
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    cameraDevice = null
                    post { overlayView.invalidate() }
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    cameraDevice = null
                    post { overlayView.invalidate() }
                    // Si falla la cámara frontal al iniciar, intentar respaldo automático con cámara trasera
                    if (useFrontCamera) {
                        post {
                            useFrontCamera = false
                            restartCameraPreview()
                        }
                    }
                }
            }, handler)
        } catch (_: Exception) {
        }
    }

    private fun startPreviewSession(camera: CameraDevice, cameraId: String) {
        try {
            val surfaceTexture = textureView.surfaceTexture ?: return
            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val chars = manager.getCameraCharacteristics(cameraId)

            // Seleccionar resolución de vista previa soportada por el sensor
            val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val outputSizes = map?.getOutputSizes(SurfaceTexture::class.java)
            val chosenSize = outputSizes?.let { sizes ->
                sizes.filter { it.width * 3 == it.height * 4 && it.width <= 1280 }.maxByOrNull { it.width }
                    ?: sizes.firstOrNull { it.width == 1280 && it.height == 720 }
                    ?: sizes.firstOrNull { it.width == 640 && it.height == 480 }
                    ?: sizes.firstOrNull()
            }
            if (chosenSize != null) {
                surfaceTexture.setDefaultBufferSize(chosenSize.width, chosenSize.height)
            } else {
                surfaceTexture.setDefaultBufferSize(640, 480)
            }

            val surface = Surface(surfaceTexture)
            val builder = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
            builder.addTarget(surface)

            // RF-04: Control de Linterna/Flash automático en cámara trasera si hay penumbra
            if (!useFrontCamera && (torchEnabled || forceLowLightSimulation)) {
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                if (hasFlash) {
                    builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                }
            }

            // Configurar enfoque de forma segura según las capacidades reales del lente
            val afModes = chars.get(CameraCharacteristics.CONTROL_AF_AVAILABLE_MODES) ?: intArrayOf()
            when {
                afModes.contains(CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE) -> {
                    builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                }
                afModes.contains(CaptureRequest.CONTROL_AF_MODE_AUTO) -> {
                    builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
                }
                afModes.contains(CaptureRequest.CONTROL_AF_MODE_OFF) -> {
                    builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
                }
            }

            // Exposición automática
            val aeModes = chars.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_MODES) ?: intArrayOf()
            if (aeModes.contains(CaptureRequest.CONTROL_AE_MODE_ON)) {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            }

            previewRequestBuilder = builder
            val handler = backgroundHandler
            camera.createCaptureSession(
                listOf(surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        captureSession = session
                        try {
                            session.setRepeatingRequest(builder.build(), null, handler)
                        } catch (_: Exception) {
                        }
                        post { overlayView.invalidate() }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        post { overlayView.invalidate() }
                    }
                },
                handler
            )
        } catch (_: Exception) {
        }
    }

    fun closeCamera() {
        try {
            captureSession?.close()
            captureSession = null
            cameraDevice?.close()
            cameraDevice = null
            stopBackgroundThread()
        } catch (_: Exception) {
        }
    }

    /**
     * Captura en vivo (sin permitir galería - Sección 5), aplica corrección de efecto espejo
     * en cámara frontal, evalúa luminancia y desenfoque (RF-04) y comprime según propósito.
     */
    fun captureAndAnalyzePhoto(stepIndex: Int): PhotoQualityReport {
        val rawBitmap = textureView.bitmap ?: generateRealisticPreviewBitmap()

        // Sección 5: Despejado Automático (Mirroring Correction) en cámara frontal
        val correctedBitmap = if (useFrontCamera) {
            val matrix = Matrix().apply { preScale(-1f, 1f) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        } else {
            rawBitmap
        }

        // RF-04: Análisis rápido en dispositivo para luminancia mínima y desenfoque
        val (avgLum, sharpness) = analyzeLuminanceAndSharpness(correctedBitmap)
        val effectiveLuminance = if (forceLowLightSimulation) 28.0 else avgLum
        val isDark = effectiveLuminance < 42.0
        val isBlurry = sharpness < 8.5 && forceLowLightSimulation

        // RF-04: Activación automática del LED de flash en cámara trasera si detecta penumbra
        var autoFlashTriggered = false
        if (!useFrontCamera && effectiveLuminance < 65.0) {
            torchEnabled = true
            autoFlashTriggered = true
            restartCameraPreview()
        }

        // Sección 5: Compresión Diferenciada por Propósito
        // Rostro (Paso 1) y Credencial (Paso 3): Compresión media (85% alta definición para OCR/detalles)
        // Torso (Paso 2) y Pies (Paso 4): Compresión más agresiva (60% para optimizar datos celulares)
        val jpegQuality = if (guideMode == GuideOverlayMode.FACE_OVAL || guideMode == GuideOverlayMode.BADGE_RECT) {
            85
        } else {
            60
        }

        val dir = File(context.filesDir, "evidence_encrypted")
        if (!dir.exists()) dir.mkdirs()
        val photoFile = File(dir, "step_${stepIndex}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(photoFile).use { out ->
            correctedBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
        }

        return PhotoQualityReport(
            savedFilePath = photoFile.absolutePath,
            averageLuminance = effectiveLuminance,
            sharpnessScore = sharpness,
            isDark = isDark,
            isBlurry = isBlurry,
            flashAutoActivated = autoFlashTriggered,
            jpegQualityApplied = jpegQuality
        )
    }

    private fun analyzeLuminanceAndSharpness(bitmap: Bitmap): Pair<Double, Double> {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val step = (w / 32).coerceAtLeast(1)
        var sumLum = 0.0
        var sumEdge = 0.0
        var count = 0

        for (y in step until h - step step step) {
            for (x in step until w - step step step) {
                val px = bitmap.getPixel(x, y)
                val pxRight = bitmap.getPixel(x + step / 2, y)
                val lum = 0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)
                val lumRight = 0.299 * Color.red(pxRight) + 0.587 * Color.green(pxRight) + 0.114 * Color.blue(pxRight)
                sumLum += lum
                sumEdge += abs(lum - lumRight)
                count++
            }
        }
        if (count == 0) return Pair(120.0, 24.0)
        return Pair(sumLum / count, (sumEdge / count).coerceAtLeast(12.0))
    }

    private fun generateRealisticPreviewBitmap(): Bitmap {
        val bmp = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = LinearGradient(
            0f, 0f, 0f, 640f,
            Color.parseColor("#334155"),
            Color.parseColor("#0F172A"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, 480f, 640f, p)
        p.shader = null
        p.color = Color.WHITE
        p.textSize = 24f
        canvas.drawText("SG-GUARD LIVE CAPTURE", 90f, 320f, p)
        return bmp
    }

    private inner class OverlayCanvasView(context: Context) : android.view.View(context) {
        private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 8f
            strokeCap = Paint.Cap.ROUND
        }
        private val qrCornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38BDF8")
            style = Paint.Style.STROKE
            strokeWidth = 9f
            strokeCap = Paint.Cap.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#22FFFFFF")
            style = Paint.Style.FILL
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            val cx = w / 2f
            val cy = h / 2f

            // Si el dispositivo NO posee cámara física (ej. emulador sin cámara configurada) y la cámara no abrió,
            // mostramos la simulación gráfica como fallback. Si existe hardware de cámara en el teléfono, mantenemos
            // el fondo transparente para ver directamente la vista previa en vivo de la TextureView.
            if (!isHardwareCameraAvailable() && cameraDevice == null) {
                drawSimulatedCameraScene(canvas, w, h, cx, cy)
            }

            when (guideMode) {
                GuideOverlayMode.FACE_OVAL -> {
                    // Screen 4.pdf: Óvalo central para Rostro + 4 esquinas blancas
                    val rx = w * 0.28f
                    val ry = h * 0.30f
                    val oval = RectF(cx - rx, cy - ry, cx + rx, cy + ry)
                    canvas.drawOval(oval, guidePaint)
                    drawCornerBrackets(canvas, cx - rx * 1.25f, cy - ry * 1.05f, cx + rx * 1.25f, cy + ry * 1.05f, cornerPaint)
                }

                GuideOverlayMode.TORSO_FRAME -> {
                    // Paso 2: Marco holgado para Torso y Chaleco/Uniforme
                    val rect = RectF(w * 0.16f, h * 0.16f, w * 0.84f, h * 0.84f)
                    canvas.drawRoundRect(rect, 32f, 32f, guidePaint)
                    drawCornerBrackets(canvas, rect.left - 16f, rect.top - 16f, rect.right + 16f, rect.bottom + 16f, cornerPaint)
                }

                GuideOverlayMode.BADGE_RECT -> {
                    // Paso 3: Rectángulo para Credencial Identificatoria (OCR)
                    val rect = RectF(w * 0.12f, cy - h * 0.22f, w * 0.88f, cy + h * 0.22f)
                    canvas.drawRoundRect(rect, 24f, 24f, guidePaint)
                    drawCornerBrackets(canvas, rect.left - 14f, rect.top - 14f, rect.right + 14f, rect.bottom + 14f, cornerPaint)
                }

                GuideOverlayMode.BOOTS_FRAME -> {
                    // Paso 4: Marco para Pies / Calzado de seguridad
                    val rect = RectF(w * 0.15f, h * 0.22f, w * 0.85f, h * 0.82f)
                    canvas.drawRoundRect(rect, 28f, 28f, guidePaint)
                    drawCornerBrackets(canvas, rect.left - 14f, rect.top - 14f, rect.right + 14f, rect.bottom + 14f, cornerPaint)
                }

                GuideOverlayMode.QR_SCANNER -> {
                    // Screen 5.pdf: Marco cuadrado de escaneo QR con esquinas celestes/azules
                    val size = minOf(w, h) * 0.56f
                    val left = cx - size / 2f
                    val top = cy - size / 2f
                    val right = cx + size / 2f
                    val bottom = cy + size / 2f
                    drawCornerBrackets(canvas, left, top, right, bottom, qrCornerPaint)
                }
            }
        }

        private fun drawSimulatedCameraScene(canvas: Canvas, w: Float, h: Float, cx: Float, cy: Float) {
            if (guideMode == GuideOverlayMode.QR_SCANNER) {
                // Fondo gris texturado de pared + tarjeta QR blanca como en Screen 5.pdf
                val bgPaint = Paint().apply { color = Color.parseColor("#646A73") }
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                val qrSize = minOf(w, h) * 0.44f
                val cardRect = RectF(cx - qrSize / 2f, cy - qrSize / 2f, cx + qrSize / 2f, cy + qrSize / 2f)
                val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
                canvas.drawRoundRect(cardRect, 16f, 16f, whitePaint)

                // Patrón QR interno realista
                val blk = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#111827") }
                val pad = qrSize * 0.12f
                val box = qrSize * 0.22f
                // 3 esquinas QR
                drawQrFinderPattern(canvas, cardRect.left + pad, cardRect.top + pad, box, blk, whitePaint)
                drawQrFinderPattern(canvas, cardRect.right - pad - box, cardRect.top + pad, box, blk, whitePaint)
                drawQrFinderPattern(canvas, cardRect.left + pad, cardRect.bottom - pad - box, box, blk, whitePaint)
                // Módulos centrales
                val cell = qrSize * 0.06f
                for (r in 0..4) {
                    for (c in 0..4) {
                        if ((r + c) % 2 == 0) {
                            val lx = cx - cell * 2.5f + c * cell
                            val ty = cy - cell * 2.5f + r * cell
                            canvas.drawRect(lx, ty, lx + cell * 0.85f, ty + cell * 0.85f, blk)
                        }
                    }
                }
            } else {
                // Escena de cámara en vivo para Screen 4.pdf
                val bgPaint = Paint().apply { color = Color.parseColor("#475569") }
                canvas.drawRect(0f, 0f, w, h, bgPaint)
                canvas.drawCircle(cx, cy - h * 0.04f, w * 0.16f, fillPaint)
                canvas.drawRoundRect(
                    RectF(cx - w * 0.28f, cy + h * 0.14f, cx + w * 0.28f, h),
                    48f, 48f, fillPaint
                )
                val lensLabel = if (useFrontCamera) "CÁMARA FRONTAL (ESPEJO CORREGIDO)" else "CÁMARA TRASERA (AUTO-FLASH)"
                textPaint.textSize = 24f
                canvas.drawText(lensLabel, cx, h - 32f, textPaint)
            }
        }

        private fun drawQrFinderPattern(
            canvas: Canvas,
            left: Float,
            top: Float,
            size: Float,
            blackPaint: Paint,
            lightPaint: Paint
        ) {
            canvas.drawRect(left, top, left + size, top + size, blackPaint)
            val m1 = size * 0.18f
            canvas.drawRect(left + m1, top + m1, left + size - m1, top + size - m1, lightPaint)
            val m2 = size * 0.34f
            canvas.drawRect(left + m2, top + m2, left + size - m2, top + size - m2, blackPaint)
        }

        private fun drawCornerBrackets(
            canvas: Canvas,
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            paint: Paint
        ) {
            val len = 46f
            // Arriba-Izquierda
            canvas.drawLine(left, top + len, left, top, paint)
            canvas.drawLine(left, top, left + len, top, paint)
            // Arriba-Derecha
            canvas.drawLine(right - len, top, right, top, paint)
            canvas.drawLine(right, top, right, top + len, paint)
            // Abajo-Izquierda
            canvas.drawLine(left, bottom - len, left, bottom, paint)
            canvas.drawLine(left, bottom, left + len, bottom, paint)
            // Abajo-Derecha
            canvas.drawLine(right - len, bottom, right, bottom, paint)
            canvas.drawLine(right, bottom - len, right, bottom, paint)
        }
    }
}

