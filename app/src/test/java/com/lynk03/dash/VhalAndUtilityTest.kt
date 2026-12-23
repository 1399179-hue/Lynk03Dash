package com.lynk03.dash

import com.lynk03.dash.data.AlertCoordinator
import com.lynk03.dash.data.CsvDatalogger
import com.lynk03.dash.data.TelemetryState
import com.lynk03.dash.vehicle.VhalVehicleReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VhalAndUtilityTest {
    @Test
    fun decodesAospGearBitmasks() {
        assertEquals("N", VhalVehicleReader.decodeAospGear(1))
        assertEquals("R", VhalVehicleReader.decodeAospGear(2))
        assertEquals("P", VhalVehicleReader.decodeAospGear(4))
        assertEquals("D", VhalVehicleReader.decodeAospGear(8))
        assertEquals("M1", VhalVehicleReader.decodeAospGear(16))
        assertEquals("M7", VhalVehicleReader.decodeAospGear(1024))
        assertNull(VhalVehicleReader.decodeAospGear(0))
    }

    @Test
    fun normalizesVhalAndSensorRangeKm() {
        assertEquals(450, VhalVehicleReader.normalizeRangeKm(450f))
        assertEquals(450, VhalVehicleReader.normalizeRangeKm(450000f))
        assertNull(VhalVehicleReader.normalizeRangeKm(-1f))
        assertNull(VhalVehicleReader.normalizeRangeKm(0f))
    }

    @Test
    fun formatsCsvDatalogRow() {
        val row = CsvDatalogger.formatCsvRow(
            1250L,
            TelemetryState(
                speedKmh = 88.4f,
                rpm = 3450,
                gear = "M4",
                boostBar = 0.72f,
                coolantTempC = 90.0f,
                oilTempC = 98.5f,
                batteryVolts = 14.12f,
                ambientTempC = 21.0f,
            ),
        )
        assertEquals("1250,88.4,3450,M4,0.72,90.0,98.5,,,14.12,21.0", row)
    }

    @Test
    fun evaluatesOverspeedAndThermalAlerts() {
        val ok = AlertCoordinator.computeStatus(
            TelemetryState(speedKmh = 80f, rpm = 3000, coolantTempC = 90f, oilTempC = 95f),
            speedAlertKmh = 120,
            shiftRpm = 5800,
        )
        assertFalse(ok.overspeed)
        assertNull(ok.bannerMessage)

        val hot = AlertCoordinator.computeStatus(
            TelemetryState(speedKmh = 135f, rpm = 6100, coolantTempC = 110f),
            speedAlertKmh = 120,
            shiftRpm = 5800,
        )
        assertTrue(hot.overspeed)
        assertTrue(hot.highCoolant)
        assertTrue(hot.shiftReady)
        assertTrue(hot.bannerMessage!!.contains("冷却液"))
    }
}
