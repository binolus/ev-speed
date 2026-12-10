package com.evspeed.app.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppSettings
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.navigation.NavigationHudState
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.TrackingUiState
import com.evspeed.app.ui.Formatters
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tesla Dual-Mode Canvas renderer for Android Auto & AARE motorcycle head-unit surfaces.
 */
object EvSpeedCarSurfaceRenderer {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun draw(
        canvas: Canvas,
        visibleArea: Rect,
        tracking: TrackingUiState,
        settings: AppSettings,
        activeBike: BikeEntity?,
        navHud: NavigationHudState
    ) {
        val isDark = settings.isDarkTheme
        val isEnglish = settings.language == AppLanguage.EN

        val bgColor = if (isDark) Color.parseColor("#171A20") else Color.parseColor("#FFFFFF")
        val surfaceColor = if (isDark) Color.parseColor("#22252A") else Color.parseColor("#F4F4F4")
        val borderColor = if (isDark) Color.parseColor("#32363E") else Color.parseColor("#E0E0E0")
        val primaryColor = if (isDark) Color.parseColor("#FFFFFF") else Color.parseColor("#171A20")
        val secondaryColor = if (isDark) Color.parseColor("#A2A3A5") else Color.parseColor("#5C5E62")
        val accentColor = Color.parseColor("#3E6AE1")
        val dangerColor = Color.parseColor("#D93025")
        val warningColor = Color.parseColor("#F59E0B")

        bgPaint.color = bgColor
        canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), bgPaint)

        val safeRect = if (!visibleArea.isEmpty && visibleArea.width() > 100 && visibleArea.height() > 100) {
            RectF(visibleArea)
        } else {
            RectF(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat())
        }

        val pad = min(safeRect.width(), safeRect.height()) * 0.045f
        val content = RectF(
            safeRect.left + pad,
            safeRect.top + pad,
            safeRect.right - pad,
            safeRect.bottom - pad
        )
        if (content.width() <= 40f || content.height() <= 40f) return

        val bikeCapacityWh = activeBike?.batteryCapacityWh ?: settings.batteryCapacityWh
        val bikeWhPerKm = activeBike?.avgWhPerKm ?: settings.avgWhPerKm
        val bikeLastSoc = activeBike?.lastSocPct ?: settings.lastSocPct
        val bikePanelRef = activeBike?.speedoRefPanelKmh ?: settings.speedoRefPanelKmh
        val bikeGpsRef = activeBike?.speedoRefGpsKmh ?: settings.speedoRefGpsKmh

        val displayedSocPct = if (tracking.isRecording && tracking.activeStartSocPct != null) {
            EvRangeMath.estimateRemainingSocPct(
                startSocPct = tracking.activeStartSocPct,
                distanceKm = tracking.distanceMeters / 1000.0,
                whPerKm = bikeWhPerKm,
                capacityWh = bikeCapacityWh
            )
        } else {
            bikeLastSoc
        }
        val remainingRangeKm = EvRangeMath.estimateRemainingRangeKm(
            currentSocPct = displayedSocPct,
            whPerKm = bikeWhPerKm,
            capacityWh = bikeCapacityWh
        )
        val panelEstimateKmh = if (settings.showPanelSpeedoEstimate) {
            EvRangeMath.estimatePanelSpeedKmh(tracking.currentSpeedKmh, bikePanelRef, bikeGpsRef)
        } else {
            null
        }
        val isOverSpeed = settings.speedLimitKmh > 0 && tracking.currentSpeedKmh >= settings.speedLimitKmh
        val isLowBattery = settings.lowBatteryAlertPct > 0 && displayedSocPct <= settings.lowBatteryAlertPct
        val showHud = settings.gmapsHudEnabled && navHud.isActive

        val speedArea = if (showHud) {
            RectF(content.left, content.top, content.left + content.width() * 0.56f, content.bottom)
        } else {
            RectF(content)
        }

        // Top header: Bike name + REC/PAUSED status
        val headerSize = (content.height() * 0.055f).coerceIn(16f, 28f)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = headerSize
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = accentColor
        val bikeLabel = activeBike?.name?.ifBlank { "EV SPEED" } ?: "EV SPEED"
        canvas.drawText(bikeLabel, speedArea.left, speedArea.top + headerSize, textPaint)

        if (tracking.isRecording) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = if (tracking.isAutoPaused) warningColor else dangerColor
            val badgeText = when {
                tracking.isAutoPaused && isEnglish -> "PAUSED"
                tracking.isAutoPaused -> "JEDA"
                isEnglish -> "REC"
                else -> "REKAM"
            }
            canvas.drawText(badgeText, speedArea.right, speedArea.top + headerSize, textPaint)
        }

        // Giant Hero Speedometer
        val footerTop = speedArea.bottom - speedArea.height() * 0.28f
        val heroCenterY = (speedArea.top + headerSize + footerTop) / 2f
        val heroCenterX = speedArea.centerX()
        val speedFontSize = (min(speedArea.width() * 0.45f, (footerTop - speedArea.top) * 0.62f))
            .coerceIn(56f, 220f)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = speedFontSize
        textPaint.color = if (isOverSpeed) dangerColor else primaryColor
        val speedStr = Formatters.formatSpeedInt(tracking.currentSpeedKmh)
        canvas.drawText(speedStr, heroCenterX, heroCenterY + speedFontSize * 0.28f, textPaint)

        val unitSize = (speedFontSize * 0.19f).coerceIn(16f, 34f)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.textSize = unitSize
        textPaint.color = secondaryColor
        val unitText = if (isEnglish) "km/h" else "km/j"
        canvas.drawText(unitText, heroCenterX, heroCenterY + speedFontSize * 0.28f + unitSize * 1.35f, textPaint)

        if (panelEstimateKmh != null) {
            textPaint.textSize = (unitSize * 0.78f).coerceIn(13f, 24f)
            val panelLabel = if (isEnglish) "Bike speedo" else "Speedo motor"
            canvas.drawText(
                "$panelLabel ${Formatters.formatSpeedInt(panelEstimateKmh)} $unitText",
                heroCenterX,
                heroCenterY + speedFontSize * 0.28f + unitSize * 2.45f,
                textPaint
            )
        }

        // Bottom Telemetry Footer (Trip, Duration, Range, Avg Wh/km, 10-segment Battery bar)
        val metricSize = (content.height() * 0.052f).coerceIn(15f, 26f)
        val row1Y = footerTop + metricSize
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = metricSize
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = primaryColor
        if (settings.showCockpitTrip) {
            canvas.drawText(
                "TRIP ${Formatters.formatDistanceKm(tracking.distanceMeters)} km",
                speedArea.left,
                row1Y,
                textPaint
            )
        }
        if (settings.showCockpitDuration) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = if (tracking.elapsedMillis > 0L) primaryColor else secondaryColor
            canvas.drawText(
                Formatters.formatDuration(tracking.elapsedMillis),
                speedArea.right,
                row1Y,
                textPaint
            )
        }

        val row2Y = row1Y + metricSize * 1.25f
        val subSize = (metricSize * 0.82f).coerceIn(13f, 22f)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.textSize = subSize
        if (settings.showCockpitRange) {
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = accentColor
            canvas.drawText("~${remainingRangeKm.roundToInt()} km", speedArea.left, row2Y, textPaint)
        }
        if (settings.showCockpitAvgEfficiency) {
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = secondaryColor
            canvas.drawText("${bikeWhPerKm.roundToInt()} Wh/km", speedArea.right, row2Y, textPaint)
        }

        if (settings.showCockpitBattery) {
            val barTop = row2Y + subSize * 0.55f
            val barHeight = (content.height() * 0.06f).coerceIn(18f, 34f)
            val socTextWidth = metricSize * 3.1f
            val barRight = speedArea.right - socTextWidth

            surfacePaint.color = surfaceColor
            borderPaint.color = borderColor
            borderPaint.strokeWidth = 2f
            val barOuter = RectF(speedArea.left, barTop, barRight, barTop + barHeight)
            canvas.drawRoundRect(barOuter, 6f, 6f, surfacePaint)
            canvas.drawRoundRect(barOuter, 6f, 6f, borderPaint)

            val segPad = 4f
            val segGap = 4f
            val segWidth = ((barOuter.width() - segPad * 2 - segGap * 9) / 10f).coerceAtLeast(2f)
            val filledSegments = (displayedSocPct / 10f).roundToInt().coerceIn(0, 10)
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isLowBattery) dangerColor else primaryColor
            }
            for (i in 0 until filledSegments) {
                val left = barOuter.left + segPad + i * (segWidth + segGap)
                canvas.drawRoundRect(
                    RectF(left, barOuter.top + segPad, left + segWidth, barOuter.bottom - segPad),
                    3f,
                    3f,
                    fillPaint
                )
            }

            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = metricSize
            textPaint.textAlign = Paint.Align.RIGHT
            textPaint.color = if (isLowBattery) dangerColor else primaryColor
            canvas.drawText(
                "$displayedSocPct%",
                speedArea.right,
                barOuter.centerY() + metricSize * 0.35f,
                textPaint
            )
        }

        // Right 42% Navigation HUD Panel (Vela Maps / Google Maps) when active
        if (showHud) {
            val dividerX = speedArea.right + pad * 0.5f
            borderPaint.color = borderColor
            borderPaint.strokeWidth = 2f
            canvas.drawLine(dividerX, content.top, dividerX, content.bottom, borderPaint)

            val hudArea = RectF(dividerX + pad * 0.5f, content.top, content.right, content.bottom)
            val hudCenterX = hudArea.centerX()
            val hudCenterY = hudArea.centerY()

            val distSize = (hudArea.height() * 0.14f).coerceIn(24f, 64f)
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = distSize
            textPaint.color = primaryColor
            if (navHud.distanceText.isNotEmpty()) {
                canvas.drawText(navHud.distanceText, hudCenterX, hudCenterY - distSize * 0.2f, textPaint)
            }

            val instrSize = (hudArea.height() * 0.068f).coerceIn(16f, 32f)
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textPaint.textSize = instrSize
            textPaint.color = primaryColor
            val shortInstr = navHud.instruction.take(32)
            canvas.drawText(shortInstr, hudCenterX, hudCenterY + instrSize * 1.2f, textPaint)

            val meta = listOf(navHud.remainingText, navHud.etaText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotEmpty()) {
                textPaint.textSize = (instrSize * 0.8f).coerceIn(14f, 24f)
                textPaint.color = accentColor
                canvas.drawText(meta.take(36), hudCenterX, hudCenterY + instrSize * 2.5f, textPaint)
            }
        }
    }
}
