package com.lynk03.dash

import com.lynk03.dash.data.DataSourceMode
import com.lynk03.dash.data.TelemetryState
import com.lynk03.dash.data.TpmsReadings
import com.lynk03.dash.vehicle.GpsSpeedReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GnssTelemetryTest {
    @Test
    fun gnssModeIsDefaultFirstOption() {
        assertEquals(DataSourceMode.GNSS_GPS, DataSourceMode.entries.first())
    }

    @Test
    fun mapsCompassDegreesToChineseCardinalDirections() {
        assertEquals("--", GpsSpeedReader.compassDirectionLabel(null))
        assertEquals("正北", GpsSpeedReader.compassDirectionLabel(0f))
        assertEquals("正北", GpsSpeedReader.compassDirectionLabel(359f))
        assertEquals("东北", GpsSpeedReader.compassDirectionLabel(45f))
        assertEquals("正东", GpsSpeedReader.compassDirectionLabel(90f))
        assertEquals("西南", GpsSpeedReader.compassDirectionLabel(225f))
        assertEquals("西北", GpsSpeedReader.compassDirectionLabel(315f))
    }

    @Test
    fun formatsTripDurationCleanly() {
        assertEquals("00:00", GpsSpeedReader.formatDurationSeconds(0))
        assertEquals("05:09", GpsSpeedReader.formatDurationSeconds(309))
        assertEquals("1:02:03", GpsSpeedReader.formatDurationSeconds(3723))
    }

    @Test
    fun derivesSpeedAndFiltersStationaryGpsJitter() {
        // ~11.1m north over 1s -> ~40 km/h
        val moving = GpsSpeedReader.deriveSpeedKmh(
            lat1 = 31.23000,
            lon1 = 121.47000,
            t1Ms = 1_000L,
            lat2 = 31.23010,
            lon2 = 121.47000,
            t2Ms = 2_000L,
        )
        assertNotNull(moving)
        assertTrue(moving!! in 36f..44f)

        // Sub-meter jitter clamped to 0 km/h
        val parked = GpsSpeedReader.deriveSpeedKmh(
            lat1 = 31.230000,
            lon1 = 121.470000,
            t1Ms = 1_000L,
            lat2 = 31.230003,
            lon2 = 121.470000,
            t2Ms = 2_000L,
        )
        assertEquals(0f, parked!!, 0.001f)
        assertNull(GpsSpeedReader.deriveSpeedKmh(31.23, 121.47, 1_000L, 31.23, 121.47, 1_050L))
    }

    @Test
    fun detectsTpmsPressureAvailabilityAccurately() {
        assertFalse(TelemetryState().hasTpmsPressure)
        assertTrue(TelemetryState(tpms = TpmsReadings(frontLeftBar = 2.4f)).hasTpmsPressure)
    }
}
