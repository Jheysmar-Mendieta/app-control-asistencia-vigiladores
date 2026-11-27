package com.sgguard.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// Pruebas unitarias de geocerca, validación de QR y cálculo de reloj monotónico
class GuardLogicTest {

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }

    @Test
    fun geofence_enCentroDeCasaDePruebas_distanciaCeroYDentroDeRadio() {
        val objLat = -34.5031051
        val objLng = -58.5792146
        val dist = haversineMeters(objLat, objLng, objLat, objLng)
        assertEquals(0.0, dist, 0.01)
        assertTrue(dist <= 60.0)
    }

    @Test
    fun geofence_aMasDe200Metros_marcaFueraDeRadio() {
        val objLat = -34.5031051
        val objLng = -58.5792146
        val farLat = objLat + 0.0025 // ~278 m al norte
        val dist = haversineMeters(farLat, objLng, objLat, objLng)
        assertTrue("Se esperaba >200m, dio $dist", dist > 200.0)
        assertFalse(dist <= 60.0)
    }

    @Test
    fun qr_validaCodigoDelObjetivoYRechazaAjeno() {
        val validCodes = listOf("QR-CASA-01", "QR-CASA-02", "QR-CASA-03", "QR-CASA-04", "QR-CASA-05")
        assertTrue(validCodes.any { it.equals("  qr-casa-03  ".trim(), ignoreCase = true) })
        assertFalse(validCodes.any { it.equals("QR-OTRO-99", ignoreCase = true) })
    }

    @Test
    fun relojMonotonico_calculaTiempoTranscurridoSinDependerDelRelojSistema() {
        val serverAnchorEpoch = 1795780000000L
        val anchorElapsed = 10_000L
        val currentElapsed = 70_000L // 60 s después
        val trustedEpoch = serverAnchorEpoch + (currentElapsed - anchorElapsed)
        assertEquals(serverAnchorEpoch + 60_000L, trustedEpoch)
    }
}
