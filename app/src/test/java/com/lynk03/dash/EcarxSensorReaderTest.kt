package com.lynk03.dash

import com.lynk03.dash.vehicle.EcarxSensorReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EcarxSensorReaderTest {
    @Test
    fun sensorConstantsMatchEcarxAdaptApi() {
        assertEquals(1050880, EcarxSensorReader.SENSOR_TYPE_RPM)
        assertEquals(1051392, EcarxSensorReader.SENSOR_TYPE_TEMPERATURE_AMBIENT)
        assertEquals(1050624, EcarxSensorReader.SENSOR_TYPE_ENDURANCE_MILEAGE)
        assertEquals(1052416, EcarxSensorReader.SENSOR_TYPE_ENGINE_COOLANT_TEMPERATURE)
    }

    @Test
    fun filtersInvalidTpmsSentinelAndConvertsKpaToBar() {
        assertNull(EcarxSensorReader.validPressureBar(Float.MIN_VALUE))
        assertNull(EcarxSensorReader.validPressureBar(0f))
        assertNull(EcarxSensorReader.validPressureBar(637.5f))
        assertEquals(2.40f, EcarxSensorReader.validPressureBar(240f)!!, 0.001f)
    }

    @Test
    fun decodesDriveModes() {
        assertEquals("ECO", EcarxSensorReader.decodeDriveMode(570491137))
        assertEquals("舒适", EcarxSensorReader.decodeDriveMode(570491138))
        assertEquals("运动", EcarxSensorReader.decodeDriveMode(570491139))
        assertEquals("赛道", EcarxSensorReader.decodeDriveMode(570491157))
        assertNull(EcarxSensorReader.decodeDriveMode(255))
    }

    @Test
    fun normalizesFuelPercent() {
        assertNull(EcarxSensorReader.normalizeFuelPercent(0f))
        assertEquals(42.5f, EcarxSensorReader.normalizeFuelPercent(42.5f)!!, 0.01f)
        assertEquals(38.0f, EcarxSensorReader.normalizeFuelPercent(38000f)!!, 0.01f)
    }

    @Test
    fun recognizesWrappedSecurityExceptionAsPermissionFailure() {
        val wrapped = java.lang.reflect.InvocationTargetException(SecurityException("Permission denied"))
        org.junit.Assert.assertTrue(EcarxSensorReader.isPermissionFailure(wrapped))
        org.junit.Assert.assertTrue(EcarxSensorReader.isPermissionFailure(SecurityException("denied")))
        org.junit.Assert.assertFalse(EcarxSensorReader.isPermissionFailure(IllegalStateException("timeout")))
    }
}
