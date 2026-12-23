package com.lynk03.dash.obd

import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * TCP/IP client for Wi-Fi ELM327 OBD-II adapters (commonly `192.168.0.10:35000`).
 * Useful when head-unit Bluetooth is dedicated to wireless CarPlay.
 */
class Elm327WifiClient : Elm327Transport {
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    @Volatile
    override var endpointLabel: String? = null
        private set

    fun connect(host: String = DEFAULT_HOST, port: Int = DEFAULT_PORT, timeoutMs: Int = 2500): Boolean {
        close()
        return try {
            val s = Socket()
            s.connect(InetSocketAddress(host.trim(), port), timeoutMs)
            s.soTimeout = timeoutMs
            socket = s
            input = s.getInputStream()
            output = s.getOutputStream()
            Elm327Session.initializeAdapter(this)
            endpointLabel = "$host:$port"
            true
        } catch (_: Exception) {
            close()
            false
        }
    }

    @Synchronized
    override fun sendCommand(command: String, timeoutMs: Long): String? {
        val inp = input ?: return null
        val out = output ?: return null
        return Elm327Session.exchangeCommand(inp, out, command, timeoutMs, ::close)
    }

    override fun close() {
        endpointLabel = null
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    companion object {
        const val DEFAULT_HOST = "192.168.0.10"
        const val DEFAULT_PORT = 35000
    }
}
