package com.lynk03.dash

import com.lynk03.dash.vehicle.EcarxSensorReader
import com.lynk03.dash.vehicle.LynkHeadUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LynkHeadUnitTest {
    @Test
    fun detects2025Lynk03Cs11HeadUnit() {
        val info = LynkHeadUnit.inspect(
            brand = "desaysv",
            manufacturer = "DesaySV",
            model = "CS11_A4",
            product = "geely_fx11",
            device = "msmnile_gvmq",
            fingerprint = "DesaySV/geely_fx11/msmnile_gvmq:11/...",
            release = "11",
        )
        assertTrue(info.isLynk03)
        assertEquals("领克 03 (CS11_A4)", info.displayLabel)
    }

    @Test
    fun genericDeviceStaysNonLynk() {
        val info = LynkHeadUnit.inspect(
            brand = "google",
            manufacturer = "Google",
            model = "Pixel 8",
            product = "shiba",
            device = "shiba",
            fingerprint = "google/shiba:15/...",
            release = "15",
        )
        assertFalse(info.isLynk03)
    }

    @Test
    fun decodesEcarxGearCodes() {
        assertEquals("P", EcarxSensorReader.decodeGear(2097712))
        assertEquals("R", EcarxSensorReader.decodeGear(2097728))
        assertEquals("N", EcarxSensorReader.decodeGear(2097680))
        assertEquals("D", EcarxSensorReader.decodeGear(2097696))
        assertEquals("M3", EcarxSensorReader.decodeGear(2097667))
    }
}
