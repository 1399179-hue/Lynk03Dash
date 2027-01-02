package com.lynk03.dash

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.lynk03.dash.data.DashPreferences
import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.data.DataSourceMode
import com.lynk03.dash.data.TelemetryRepository
import com.lynk03.dash.obd.Elm327WifiClient
import com.lynk03.dash.ui.DashboardRoot
import com.lynk03.dash.ui.theme.paletteFor
import com.lynk03.dash.vehicle.ClusterPresentationHelper
import com.lynk03.dash.vehicle.HeadunitProbeLogger

class MainActivity : ComponentActivity() {
    private lateinit var repository: TelemetryRepository
    private var themeMode by mutableStateOf(DashThemeMode.PORSCHE_WHITE)
    private var sourceMode by mutableStateOf(DataSourceMode.AUTO_HEADUNIT)
    private var shiftRpm by mutableIntStateOf(5800)
    private var redlineRpm by mutableIntStateOf(6500)
    private var speedAlertKmh by mutableIntStateOf(120)
    private var audioAlertsEnabled by mutableStateOf(true)
    private var clusterProjectionEnabled by mutableStateOf(false)
    private var clusterProjectionStatus by mutableStateOf("未开启副屏投射")
    private var secondaryDisplays by mutableStateOf<List<ClusterPresentationHelper.DisplayInfo>>(emptyList())
    private var dimNaviStatus by mutableStateOf("检测中…")
    private var probeReportPath by mutableStateOf<String?>(null)
    private var probeExporting by mutableStateOf(false)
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
        keepStatusBarVisible(paletteFor(DashPreferences.loadTheme(this)).isLight)

        repository = TelemetryRepository(applicationContext)
        themeMode = DashPreferences.loadTheme(this)
        sourceMode = DashPreferences.loadSource(this)
        shiftRpm = DashPreferences.loadShiftRpm(this)
        redlineRpm = DashPreferences.loadRedlineRpm(this)
        speedAlertKmh = DashPreferences.loadSpeedAlertKmh(this)
        audioAlertsEnabled = DashPreferences.loadAudioAlerts(this)
        clusterProjectionEnabled = DashPreferences.loadClusterProjection(this)
        secondaryDisplays = ClusterPresentationHelper.listSecondaryDisplays(this)
        dimNaviStatus = ClusterPresentationHelper.probeDimNaviStatus()
        probeReportPath = HeadunitProbeLogger.lastReportPath
        val wifi = DashPreferences.loadWifiObd(this)
        wifiHost = wifi.first
        wifiPort = wifi.second

        requestNeededPermissions()
        repository.start()
        pairedDevices = repository.pairedBluetoothDevices()
        // Auto-run strictly read-only head-unit capability probe once in background.
        HeadunitProbeLogger.runStartupProbeAsync(applicationContext) { saved ->
            runOnUiThread { probeReportPath = saved }
        }

        setContent {
            val telemetry by repository.state.collectAsState()
            val palette = paletteFor(themeMode)
            LaunchedEffect(themeMode) {
                keepStatusBarVisible(palette.isLight)
                @Suppress("DEPRECATION")
                window.statusBarColor = palette.background.toArgb()
            }
            LaunchedEffect(clusterProjectionEnabled, telemetry, themeMode) {
                clusterProjectionStatus = ClusterPresentationHelper.update(
                    this@MainActivity,
                    clusterProjectionEnabled,
                    telemetry,
                    themeMode,
                )
            }
            DashboardRoot(
                state = telemetry,
                themeMode = themeMode,
                sourceMode = sourceMode,
                shiftRpm = shiftRpm,
                redlineRpm = redlineRpm,
                speedAlertKmh = speedAlertKmh,
                audioAlertsEnabled = audioAlertsEnabled,
                clusterProjectionEnabled = clusterProjectionEnabled,
                clusterProjectionStatus = clusterProjectionStatus,
                secondaryDisplays = secondaryDisplays,
                dimNaviStatus = dimNaviStatus,
                probeReportPath = probeReportPath,
                probeExporting = probeExporting,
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
                onToggleClusterProjection = { enabled ->
                    clusterProjectionEnabled = enabled
                    DashPreferences.saveClusterProjection(this, enabled)
                    secondaryDisplays = ClusterPresentationHelper.listSecondaryDisplays(this)
                },
                onExportProbeReport = {
                    if (!probeExporting) {
                        probeExporting = true
                        HeadunitProbeLogger.exportNowAsync(applicationContext) { saved ->
                            runOnUiThread {
                                probeReportPath = saved
                                probeExporting = false
                            }
                        }
                    }
                },
                onReadDtcs = repository::readDtcs,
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
                    val activity = this
                    uiBackgroundExecutor.execute {
                        val paired = repository.pairedBluetoothDevices()
                        val displays = ClusterPresentationHelper.listSecondaryDisplays(activity)
                        val dimStatus = ClusterPresentationHelper.probeDimNaviStatus()
                        runOnUiThread {
                            pairedDevices = paired
                            secondaryDisplays = displays
                            dimNaviStatus = dimStatus
                        }
                    }
                },
            )
        }
    }

    private val uiBackgroundExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
        Thread(r, "lynk03-ui-probe").apply { isDaemon = true }
    }

    override fun onResume() {
        super.onResume()
        keepStatusBarVisible(paletteFor(themeMode).isLight)
    }

    override fun onDestroy() {
        uiBackgroundExecutor.shutdownNow()
        ClusterPresentationHelper.dismiss()
        repository.stop()
        super.onDestroy()
    }

    private fun keepStatusBarVisible(lightIcons: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.statusBars())
            isAppearanceLightStatusBars = lightIcons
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
