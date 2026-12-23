package com.lynk03.dash

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lynk03.dash.data.DashPreferences
import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.data.DataSourceMode
import com.lynk03.dash.data.TelemetryRepository
import com.lynk03.dash.obd.Elm327WifiClient
import com.lynk03.dash.ui.DashboardRoot

class MainActivity : ComponentActivity() {
    private lateinit var repository: TelemetryRepository
    private var themeMode by mutableStateOf(DashThemeMode.LYNK_SPORT)
    private var sourceMode by mutableStateOf(DataSourceMode.AUTO_HEADUNIT)
    private var shiftRpm by mutableIntStateOf(5800)
    private var redlineRpm by mutableIntStateOf(6500)
    private var speedAlertKmh by mutableIntStateOf(120)
    private var audioAlertsEnabled by mutableStateOf(true)
    private var wifiHost by mutableStateOf(Elm327WifiClient.DEFAULT_HOST)
    private var wifiPort by mutableIntStateOf(Elm327WifiClient.DEFAULT_PORT)
    private var pairedDevices by mutableStateOf<List<Pair<String, String>>>(emptyList())

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            pairedDevices = repository.pairedBluetoothDevices()
            if (sourceMode == DataSourceMode.AUTO_HEADUNIT) {
                repository.setSourceMode(DataSourceMode.AUTO_HEADUNIT)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        repository = TelemetryRepository(applicationContext)
        themeMode = DashPreferences.loadTheme(this)
        sourceMode = DashPreferences.loadSource(this)
        shiftRpm = DashPreferences.loadShiftRpm(this)
        redlineRpm = DashPreferences.loadRedlineRpm(this)
        speedAlertKmh = DashPreferences.loadSpeedAlertKmh(this)
        audioAlertsEnabled = DashPreferences.loadAudioAlerts(this)
        val wifi = DashPreferences.loadWifiObd(this)
        wifiHost = wifi.first
        wifiPort = wifi.second

        requestNeededPermissions()
        repository.start()
        pairedDevices = repository.pairedBluetoothDevices()

        setContent {
            val telemetry by repository.state.collectAsState()
            DashboardRoot(
                state = telemetry,
                themeMode = themeMode,
                sourceMode = sourceMode,
                shiftRpm = shiftRpm,
                redlineRpm = redlineRpm,
                speedAlertKmh = speedAlertKmh,
                audioAlertsEnabled = audioAlertsEnabled,
                wifiHost = wifiHost,
                wifiPort = wifiPort,
                pairedDevices = pairedDevices,
                onThemeSelected = {
                    themeMode = it
                    DashPreferences.saveTheme(this, it)
                },
                onSourceSelected = {
                    sourceMode = it
                    repository.setSourceMode(it)
                },
                onConnectObd = { mac, name ->
                    sourceMode = DataSourceMode.OBD_BLUETOOTH
                    repository.connectObd(mac, name)
                },
                onConnectWifiObd = { host, port ->
                    wifiHost = host
                    wifiPort = port
                    sourceMode = DataSourceMode.OBD_WIFI
                    repository.connectWifiObd(host, port)
                },
                onToggleRecording = repository::toggleRecording,
                onToggleAudioAlerts = { enabled ->
                    audioAlertsEnabled = enabled
                    repository.audioAlertsEnabled = enabled
                    DashPreferences.saveAudioAlerts(this, enabled)
                },
                onReadDtcs = repository::readDtcs,
                onClearDtcs = repository::clearDtcs,
                onResetPeaks = repository::resetPeaks,
                onUpdateShiftRpm = {
                    shiftRpm = it
                    repository.shiftRpmThreshold = it
                    DashPreferences.saveShiftRpm(this, it)
                },
                onUpdateSpeedAlert = {
                    speedAlertKmh = it
                    repository.speedAlertThreshold = it
                    DashPreferences.saveSpeedAlertKmh(this, it)
                },
                onRefreshDevices = {
                    pairedDevices = repository.pairedBluetoothDevices()
                },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
    }

    override fun onDestroy() {
        repository.stop()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun requestNeededPermissions() {
        val needed = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 31) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
