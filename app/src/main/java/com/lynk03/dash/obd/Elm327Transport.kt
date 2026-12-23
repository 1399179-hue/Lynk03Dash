package com.lynk03.dash.obd

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Shared contract and AT initialization helper for ELM327 Bluetooth and Wi-Fi adapters.
 */
interface Elm327Transport : Closeable {
    val endpointLabel: String?
    fun sendCommand(command: String, timeoutMs: Long = 600): String?
}

internal object Elm327Session {
    fun initializeAdapter(transport: Elm327Transport) {
        transport.sendCommand("ATZ", timeoutMs = 1500)
        transport.sendCommand("ATE0")
        transport.sendCommand("ATL0")
        transport.sendCommand("ATS0")
        transport.sendCommand("ATH0")
        transport.sendCommand("ATSP0")
    }

    fun exchangeCommand(
        input: InputStream,
        output: OutputStream,
        command: String,
        timeoutMs: Long,
        onIoError: () -> Unit,
    ): String? {
        return try {
            while (input.available() > 0) input.read()
            output.write("$command\r".toByteArray(Charsets.US_ASCII))
            output.flush()
            val sb = StringBuilder()
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (input.available() > 0) {
                    val ch = input.read()
                    if (ch < 0) break
                    val c = ch.toChar()
                    if (c == '>') break
                    sb.append(c)
                } else {
                    Thread.sleep(8)
                }
            }
            sb.toString()
        } catch (_: IOException) {
            onIoError()
            null
        }
    }
}
