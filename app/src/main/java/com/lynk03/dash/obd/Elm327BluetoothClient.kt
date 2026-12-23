package com.lynk03.dash.obd

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Standard Bluetooth SPP client for ELM327 OBD-II adapters.
 */
class Elm327BluetoothClient(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val bluetoothManager = appContext.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var socket: BluetoothSocket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null
    @Volatile var connectedAddress: String? = null
        private set

    fun hasBluetoothPermission(): Boolean = if (Build.VERSION.SDK_INT >= 31) {
        appContext.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        appContext.checkSelfPermission(android.Manifest.permission.BLUETOOTH) ==
            PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun pairedDevices(): List<Pair<String, String>> {
        if (!hasBluetoothPermission()) return emptyList()
        val bonded = adapter?.bondedDevices ?: return emptyList()
        return bonded.map { (it.name ?: "未知蓝牙设备") to it.address }
            .sortedBy { it.first.lowercase() }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String): Boolean {
        close()
        if (!hasBluetoothPermission()) return false
        val bt = adapter ?: return false
        val device: BluetoothDevice = runCatching { bt.getRemoteDevice(address) }.getOrNull() ?: return false
        return try {
            runCatching { bt.cancelDiscovery() }
            val s = device.createRfcommSocketToServiceRecord(SPP_UUID)
            s.connect()
            socket = s
            input = s.inputStream
            output = s.outputStream
            initializeAdapter()
            connectedAddress = address
            true
        } catch (_: Exception) {
            close()
            false
        }
    }

    private fun initializeAdapter() {
        sendCommand("ATZ", timeoutMs = 1500)
        sendCommand("ATE0")
        sendCommand("ATL0")
        sendCommand("ATS0")
        sendCommand("ATH0")
        sendCommand("ATSP0")
    }

    @Synchronized
    fun sendCommand(command: String, timeoutMs: Long = 600): String? {
        val out = output ?: return null
        val inp = input ?: return null
        return try {
            while (inp.available() > 0) inp.read()
            out.write("$command\r".toByteArray(Charsets.US_ASCII))
            out.flush()
            val sb = StringBuilder()
            val deadline = System.currentTimeMillis() + timeoutMs
            while (System.currentTimeMillis() < deadline) {
                if (inp.available() > 0) {
                    val ch = inp.read()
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
            close()
            null
        }
    }

    override fun close() {
        connectedAddress = null
        runCatching { input?.close() }
        runCatching { output?.close() }
        runCatching { socket?.close() }
        input = null
        output = null
        socket = null
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
