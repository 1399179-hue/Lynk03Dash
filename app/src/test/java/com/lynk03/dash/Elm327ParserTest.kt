package com.lynk03.dash

import com.lynk03.dash.obd.Elm327Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Elm327ParserTest {
    @Test
    fun parsesStandardMode01Responses() {
        assertEquals(2500, Elm327Parser.parseRpm("41 0C 27 10\r\n>"))
        assertEquals(88f, Elm327Parser.parseSpeedKmh("410D58")!!, 0.01f)
        assertEquals(90f, Elm327Parser.parseCoolantTempC("41 05 82")!!, 0.01f)
        assertEquals(95f, Elm327Parser.parseOilTempC("41 5C 87")!!, 0.01f)
        assertEquals(32f, Elm327Parser.parseIntakeTempC("41 0F 48")!!, 0.01f)
        assertEquals(14.15f, Elm327Parser.parseBatteryVolts("41 42 37 46")!!, 0.01f)
        assertEquals(1.0f, Elm327Parser.parseBoostBar("41 0B C9")!!, 0.02f)
    }

    @Test
    fun handlesNoDataAndErrorsGracefully() {
        assertNull(Elm327Parser.parseRpm("NO DATA"))
        assertNull(Elm327Parser.parseBoostBar("UNABLE TO CONNECT"))
    }

    @Test
    fun decodesStoredDiagnosticTroubleCodes() {
        val codes = Elm327Parser.parseDtcs("43 01 03 04 20 00 00")
        assertEquals(listOf("P0103", "P0420"), codes)
        assertTrue(Elm327Parser.parseDtcs("43 00 00").isEmpty())
    }
}
