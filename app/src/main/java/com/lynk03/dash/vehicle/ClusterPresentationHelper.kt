package com.lynk03.dash.vehicle

import android.app.Presentation
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Bundle
import android.os.IBinder
import android.view.Display
import android.view.View
import com.lynk03.dash.data.DashThemeMode
import com.lynk03.dash.data.TelemetryState

/**
 * Pure read-only secondary display / cluster projection helper.
 *
 * Uses only public Android [DisplayManager] + [Presentation] APIs — zero root, zero CAN writes,
 * safe for lifetime warranty. Probes `DimNaviService` read-only solely to report firmware status.
 */
object ClusterPresentationHelper {
    data class DisplayInfo(val id: Int, val name: String, val width: Int, val height: Int, val isPresentation: Boolean)

    private var activePresentation: SpeedClusterPresentation? = null
    private var activeDisplayId: Int? = null

    fun listSecondaryDisplays(context: Context): List<DisplayInfo> {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return emptyList()
        val presentationIds = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .map { it.displayId }
            .toSet()
        return dm.displays
            .filter { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
            .map { d ->
                val mode = d.mode
                DisplayInfo(
                    id = d.displayId,
                    name = d.name.orEmpty().ifBlank { "Display #${d.displayId}" },
                    width = mode.physicalWidth,
                    height = mode.physicalHeight,
                    isPresentation = d.displayId in presentationIds,
                )
            }
    }

    fun probeDimNaviStatus(): String {
        val service = runCatching {
            Class.forName("android.os.ServiceManager")
                .getMethod("checkService", String::class.java)
                .invoke(null, "DimNaviService") as? IBinder
        }.getOrNull() ?: return "固件未开放 DimNaviService（仪表原生显示车速）"
        val desc = runCatching { service.interfaceDescriptor }.getOrNull().orEmpty()
        return if (desc == "ecarx.dimprotocol.custom.service.IDimNaviService") {
            "检测到 DimNaviService（可配合导航箭头通道，纯只读）"
        } else {
            "发现未知服务接口: ${desc.ifBlank { "none" }}"
        }
    }

    fun update(context: Context, enabled: Boolean, state: TelemetryState, themeMode: DashThemeMode): String {
        if (!enabled) {
            dismiss()
            return "未开启副屏投射"
        }
        val dm = context.getSystemService(DisplayManager::class.java)
            ?: return "系统 DisplayManager 不可用"
        val target = dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            .firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }
            ?: dm.displays.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
            ?: run {
                dismiss()
                return "未检测到车机开放的第二屏/仪表投射屏"
            }

        return runCatching {
            if (activePresentation == null || activeDisplayId != target.displayId) {
                dismiss()
                val presentation = SpeedClusterPresentation(context, target)
                presentation.show()
                activePresentation = presentation
                activeDisplayId = target.displayId
            }
            activePresentation?.render(state, themeMode)
            "正在投射至: ${target.name} (#${target.displayId})"
        }.getOrElse { err ->
            dismiss()
            "副屏窗口被车机拒绝: ${err.javaClass.simpleName}"
        }
    }

    fun dismiss() {
        runCatching { activePresentation?.dismiss() }
        activePresentation = null
        activeDisplayId = null
    }
}

private class SpeedClusterPresentation(
    context: Context,
    display: Display,
) : Presentation(context, display) {
    private lateinit var view: ClusterGaugeView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        view = ClusterGaugeView(context)
        setContentView(view)
    }

    fun render(state: TelemetryState, themeMode: DashThemeMode) {
        if (::view.isInitialized) {
            view.update(state, themeMode)
        }
    }
}

private class ClusterGaugeView(context: Context) : View(context) {
    private var state = TelemetryState()
    private var lightStyle = true
    private var redNeedle = true

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val arcRect = RectF()

    fun update(next: TelemetryState, themeMode: DashThemeMode) {
        state = next
        lightStyle = themeMode == DashThemeMode.PORSCHE_WHITE || themeMode == DashThemeMode.WHITE_BLACK_CLASSIC
        redNeedle = themeMode != DashThemeMode.WHITE_BLACK_CLASSIC
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val bg = if (lightStyle) 0xFFF3F5F8.toInt() else 0xFF07090E.toInt()
        val fg = if (lightStyle) 0xFF0F172A.toInt() else 0xFFF8FAFC.toInt()
        val muted = if (lightStyle) 0xFF475569.toInt() else 0xFF94A3B8.toInt()
        val track = if (lightStyle) 0xFFCBD5E1.toInt() else 0xFF1E293B.toInt()
        val needle = if (redNeedle) 0xFFDC2626.toInt() else 0xFF0F172A.toInt()

        bgPaint.color = bg
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val d = minOf(w * 0.42f, h * 0.84f)
        val cx = w / 2f
        val cy = h / 2f + d * 0.05f
        arcRect.set(cx - d / 2f, cy - d / 2f, cx + d / 2f, cy + d / 2f)

        ringPaint.strokeWidth = d * 0.07f
        ringPaint.color = track
        canvas.drawArc(arcRect, 140f, 260f, false, ringPaint)

        val progressFrac = if (state.hasObdEngineData) {
            (state.rpm / 8000f).coerceIn(0f, 1f)
        } else {
            (state.speedKmh / 240f).coerceIn(0f, 1f)
        }
        ringPaint.color = if (state.hasObdEngineData && state.rpm >= 6000) 0xFFDC2626.toInt() else needle
        canvas.drawArc(arcRect, 140f, 260f * progressFrac, false, ringPaint)

        val angle = Math.toRadians((140f + 260f * progressFrac).toDouble())
        needlePaint.color = needle
        needlePaint.strokeWidth = d * 0.025f
        canvas.drawLine(
            cx,
            cy,
            cx + (kotlin.math.cos(angle) * d * 0.42f).toFloat(),
            cy + (kotlin.math.sin(angle) * d * 0.42f).toFloat(),
            needlePaint,
        )

        textPaint.color = needle
        textPaint.textSize = d * 0.14f
        canvas.drawText(state.gear, cx, cy - d * 0.18f, textPaint)

        textPaint.color = fg
        textPaint.textSize = d * 0.34f
        canvas.drawText("${state.speedKmh.toInt()}", cx, cy + d * 0.12f, textPaint)

        textPaint.color = muted
        textPaint.textSize = d * 0.075f
        val footer = if (state.hasObdEngineData) {
            val boostStr = state.boostBar?.let { " • %.2f bar".format(it) }.orEmpty()
            "km/h • ${state.rpm} RPM$boostStr"
        } else {
            "km/h • 最高 ${state.maxSpeedKmh.toInt()} • 行程 %.1fkm".format(state.tripDistanceKm)
        }
        canvas.drawText(footer, cx, cy + d * 0.25f, textPaint)
    }
}
