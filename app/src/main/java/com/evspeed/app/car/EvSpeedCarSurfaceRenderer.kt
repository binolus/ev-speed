package com.evspeed.app.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppSettings
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.navigation.ManeuverDirection
import com.evspeed.app.navigation.NavigationHudState
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.tracking.TrackingUiState
import com.evspeed.app.ui.Formatters
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tesla Dual-Mode Landscape Cockpit Canvas renderer for Android Auto & AARE displays.
 */
object EvSpeedCarSurfaceRenderer {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)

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

        val padX = (safeRect.width() * 0.04f).coerceIn(18f, 44f)
        val padY = (safeRect.height() * 0.045f).coerceIn(14f, 32f)
        val content = RectF(
            safeRect.left + padX,
            safeRect.top + padY,
            safeRect.right - padX,
            safeRect.bottom - padY
        )
        if (content.width() <= 60f || content.height() <= 60f) return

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

        // Top-left header (stays clear of top-right ActionStrip): Bike name + REC/PAUSED pill
        val headerSize = (content.height() * 0.052f).coerceIn(15f, 26f)
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textSize = headerSize
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = primaryColor
        val brandText = "EV SPEED"
        val brandBaseline = speedArea.top + headerSize
        canvas.drawText(brandText, speedArea.left, brandBaseline, textPaint)

        val bikeName = activeBike?.name?.ifBlank { "" }.orEmpty()
        var nextHeaderX = speedArea.left + textPaint.measureText(brandText) + 14f
        if (bikeName.isNotEmpty()) {
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textPaint.color = accentColor
            canvas.drawText(bikeName, nextHeaderX, brandBaseline, textPaint)
            nextHeaderX += textPaint.measureText(bikeName) + 14f
        }

        if (tracking.isRecording) {
            val badgeText = when {
                tracking.isAutoPaused && isEnglish -> "PAUSED"
                tracking.isAutoPaused -> "JEDA"
                isEnglish -> "REC"
                else -> "REKAM"
            }
            val badgeSize = (headerSize * 0.78f).coerceIn(12f, 20f)
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = badgeSize
            val badgeTextW = textPaint.measureText(badgeText)
            val pillRect = RectF(
                nextHeaderX,
                speedArea.top + 2f,
                nextHeaderX + badgeTextW + 20f,
                brandBaseline + 4f
            )
            pillPaint.color = if (tracking.isAutoPaused) warningColor else dangerColor
            canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(badgeText, pillRect.centerX(), pillRect.centerY() + badgeSize * 0.35f, textPaint)
        }

        // Bottom Footer Card (Tesla Landscape style)
        val hasFooter = settings.showCockpitTrip ||
            settings.showCockpitDuration ||
            settings.showCockpitRange ||
            settings.showCockpitAvgEfficiency ||
            settings.showCockpitBattery
        val footerHeight = if (hasFooter) (speedArea.height() * 0.28f).coerceIn(76f, 136f) else 0f
        val footerTop = speedArea.bottom - footerHeight

        // Giant Hero Speedometer centered cleanly between header and footer
        val heroTop = brandBaseline + padY * 0.6f
        val heroBottom = footerTop - padY * 0.5f
        val heroHeight = (heroBottom - heroTop).coerceAtLeast(60f)
        val heroCenterX = speedArea.centerX()
        val speedFontSize = min(speedArea.width() * 0.42f, heroHeight * 0.68f).coerceIn(58f, 210f)
        val unitSize = (speedFontSize * 0.17f).coerceIn(15f, 30f)
        val extraLineOffset = if (panelEstimateKmh != null) unitSize * 1.1f else 0f
        val heroBaseline = heroTop + (heroHeight / 2f) + (speedFontSize * 0.24f) - (extraLineOffset * 0.5f)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = speedFontSize
        textPaint.color = if (isOverSpeed) dangerColor else primaryColor
        canvas.drawText(Formatters.formatSpeedInt(tracking.currentSpeedKmh), heroCenterX, heroBaseline, textPaint)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.textSize = unitSize
        textPaint.color = secondaryColor
        val unitText = if (isEnglish) "km/h" else "km/j"
        canvas.drawText(unitText, heroCenterX, heroBaseline + unitSize * 1.25f, textPaint)

        if (panelEstimateKmh != null) {
            textPaint.textSize = (unitSize * 0.78f).coerceIn(13f, 22f)
            val panelLabel = if (isEnglish) "Bike speedo" else "Speedo motor"
            canvas.drawText(
                "$panelLabel ${Formatters.formatSpeedInt(panelEstimateKmh)} $unitText",
                heroCenterX,
                heroBaseline + unitSize * 2.25f,
                textPaint
            )
        }

        // Draw Bottom Telemetry Card
        if (hasFooter) {
            val footerCard = RectF(speedArea.left, footerTop, speedArea.right, speedArea.bottom)
            surfacePaint.color = surfaceColor
            borderPaint.color = borderColor
            borderPaint.strokeWidth = 2f
            canvas.drawRoundRect(footerCard, 8f, 8f, surfacePaint)
            canvas.drawRoundRect(footerCard, 8f, 8f, borderPaint)

            val fPadX = 16f
            val fPadY = 10f
            val fLeft = footerCard.left + fPadX
            val fRight = footerCard.right - fPadX

            val metricSize = (footerCard.height() * 0.21f).coerceIn(14f, 24f)
            val row1Y = footerCard.top + fPadY + metricSize
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = metricSize
            if (settings.showCockpitTrip) {
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.color = primaryColor
                canvas.drawText(
                    "TRIP ${Formatters.formatDistanceKm(tracking.distanceMeters)} km",
                    fLeft,
                    row1Y,
                    textPaint
                )
            }
            if (settings.showCockpitDuration) {
                textPaint.textAlign = Paint.Align.RIGHT
                textPaint.color = if (tracking.elapsedMillis > 0L) primaryColor else secondaryColor
                canvas.drawText(
                    Formatters.formatDuration(tracking.elapsedMillis),
                    fRight,
                    row1Y,
                    textPaint
                )
            }

            val subSize = (metricSize * 0.80f).coerceIn(12f, 20f)
            val row2Y = row1Y + subSize * 1.30f
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textPaint.textSize = subSize
            if (settings.showCockpitRange) {
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.color = accentColor
                val rangePrefix = if (isEnglish) "Est. Range" else "Est. Jarak"
                canvas.drawText("$rangePrefix ~${remainingRangeKm.roundToInt()} km", fLeft, row2Y, textPaint)
            }
            if (settings.showCockpitAvgEfficiency) {
                textPaint.textAlign = Paint.Align.RIGHT
                textPaint.color = secondaryColor
                canvas.drawText("${bikeWhPerKm.roundToInt()} Wh/km", fRight, row2Y, textPaint)
            }

            if (settings.showCockpitBattery) {
                val barBottom = footerCard.bottom - fPadY
                val barHeight = (footerCard.height() * 0.24f).coerceIn(16f, 28f)
                val barTop = (barBottom - barHeight).coerceAtLeast(row2Y + 6f)
                val socTextWidth = metricSize * 3.1f
                val barRight = fRight - socTextWidth

                bgPaint.color = bgColor
                val barOuter = RectF(fLeft, barTop, barRight, barBottom)
                canvas.drawRoundRect(barOuter, 6f, 6f, bgPaint)
                canvas.drawRoundRect(barOuter, 6f, 6f, borderPaint)

                val segPad = 3f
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
                    fRight,
                    barOuter.centerY() + metricSize * 0.35f,
                    textPaint
                )
            }
        }

        // Right 44% Navigation HUD Panel (Vela Maps / Google Maps) when active
        if (showHud) {
            val dividerX = speedArea.right + padX * 0.45f
            borderPaint.color = borderColor
            borderPaint.strokeWidth = 2f
            canvas.drawLine(dividerX, content.top, dividerX, content.bottom, borderPaint)

            val topClearance = (content.height() * 0.16f).coerceIn(44f, 84f)
            val hudArea = RectF(
                dividerX + padX * 0.45f,
                content.top + topClearance,
                content.right,
                content.bottom
            )
            if (hudArea.width() > 40f && hudArea.height() > 40f) {
                canvas.save()
                canvas.clipRect(hudArea)

                val hudCenterX = hudArea.centerX()
                val maxTextW = (hudArea.width() - 16f).coerceAtLeast(40f)
                val arrowSize = min(hudArea.width() * 0.30f, hudArea.height() * 0.30f).coerceIn(44f, 96f)
                val distSize = (hudArea.height() * 0.13f).coerceIn(22f, 48f)
                val instrSize = (hudArea.height() * 0.072f).coerceIn(15f, 26f)
                val metaSize = (instrSize * 0.85f).coerceIn(13f, 22f)

                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.textSize = instrSize
                val instrLines = wrapTextToLines(navHud.instruction, textPaint, maxTextW, maxLines = 2)
                val hasDist = navHud.distanceText.isNotEmpty()
                val meta = listOf(navHud.remainingText, navHud.etaText)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")

                val totalBlockH = arrowSize +
                    (if (hasDist) distSize * 1.25f else 0f) +
                    (instrLines.size * instrSize * 1.32f) +
                    (if (meta.isNotEmpty()) metaSize * 1.45f else 0f) +
                    12f

                var cursorY = (hudArea.centerY() - totalBlockH / 2f).coerceAtLeast(hudArea.top + 4f)

                drawManeuverArrow(
                    canvas = canvas,
                    direction = navHud.direction,
                    left = hudCenterX - arrowSize / 2f,
                    top = cursorY,
                    size = arrowSize,
                    tint = primaryColor
                )
                cursorY += arrowSize + 10f

                if (hasDist) {
                    textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = distSize
                    textPaint.color = primaryColor
                    cursorY += distSize * 0.95f
                    canvas.drawText(
                        ellipsizeSingleLine(navHud.distanceText, textPaint, maxTextW),
                        hudCenterX,
                        cursorY,
                        textPaint
                    )
                    cursorY += distSize * 0.30f
                }

                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = instrSize
                textPaint.color = primaryColor
                for (line in instrLines) {
                    cursorY += instrSize * 1.25f
                    canvas.drawText(line, hudCenterX, cursorY, textPaint)
                }

                if (meta.isNotEmpty()) {
                    textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textPaint.textSize = metaSize
                    textPaint.color = accentColor
                    cursorY += metaSize * 1.45f
                    canvas.drawText(
                        ellipsizeSingleLine(meta, textPaint, maxTextW),
                        hudCenterX,
                        cursorY,
                        textPaint
                    )
                }

                canvas.restore()
            }
        }
    }

    private fun wrapTextToLines(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty() || maxLines <= 0) return emptyList()
        if (paint.measureText(clean) <= maxWidth) return listOf(clean)

        val words = clean.split(' ')
        val lines = ArrayList<String>(maxLines)
        var current = ""

        for (i in words.indices) {
            val word = words[i]
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = candidate
            } else {
                if (lines.size == maxLines - 1) {
                    val remaining = listOf(current, words.subList(i, words.size).joinToString(" "))
                        .filter { it.isNotEmpty() }
                        .joinToString(" ")
                    lines.add(ellipsizeSingleLine(remaining, paint, maxWidth))
                    return lines
                }
                if (current.isNotEmpty()) {
                    lines.add(current)
                    current = word
                } else {
                    lines.add(ellipsizeSingleLine(word, paint, maxWidth))
                    current = ""
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(ellipsizeSingleLine(current, paint, maxWidth))
        }
        return lines
    }

    private fun ellipsizeSingleLine(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellW = paint.measureText(ellipsis)
        var end = text.length
        while (end > 1 && paint.measureText(text, 0, end) + ellW > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private fun drawManeuverArrow(
        canvas: Canvas,
        direction: ManeuverDirection,
        left: Float,
        top: Float,
        size: Float,
        tint: Int
    ) {
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.STROKE
            strokeWidth = (size * 0.11f).coerceAtLeast(4f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tint
            style = Paint.Style.FILL
        }

        val w = size
        val h = size
        fun px(fx: Float) = left + w * fx
        fun py(fy: Float) = top + h * fy

        val path = Path()
        val head = Path()
        when (direction) {
            ManeuverDirection.RIGHT, ManeuverDirection.SHARP_RIGHT -> {
                path.moveTo(px(0.30f), py(0.84f))
                path.lineTo(px(0.30f), py(0.36f))
                path.lineTo(px(0.78f), py(0.36f))
                head.moveTo(px(0.60f), py(0.18f))
                head.lineTo(px(0.80f), py(0.36f))
                head.lineTo(px(0.60f), py(0.54f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
            ManeuverDirection.LEFT, ManeuverDirection.SHARP_LEFT -> {
                path.moveTo(px(0.70f), py(0.84f))
                path.lineTo(px(0.70f), py(0.36f))
                path.lineTo(px(0.22f), py(0.36f))
                head.moveTo(px(0.40f), py(0.18f))
                head.lineTo(px(0.20f), py(0.36f))
                head.lineTo(px(0.40f), py(0.54f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
            ManeuverDirection.SLIGHT_RIGHT -> {
                path.moveTo(px(0.32f), py(0.84f))
                path.lineTo(px(0.32f), py(0.52f))
                path.lineTo(px(0.72f), py(0.22f))
                head.moveTo(px(0.52f), py(0.18f))
                head.lineTo(px(0.74f), py(0.20f))
                head.lineTo(px(0.72f), py(0.42f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
            ManeuverDirection.SLIGHT_LEFT -> {
                path.moveTo(px(0.68f), py(0.84f))
                path.lineTo(px(0.68f), py(0.52f))
                path.lineTo(px(0.28f), py(0.22f))
                head.moveTo(px(0.48f), py(0.18f))
                head.lineTo(px(0.26f), py(0.20f))
                head.lineTo(px(0.28f), py(0.42f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
            ManeuverDirection.UTURN -> {
                path.moveTo(px(0.68f), py(0.84f))
                path.lineTo(px(0.68f), py(0.32f))
                path.lineTo(px(0.32f), py(0.32f))
                path.lineTo(px(0.32f), py(0.68f))
                head.moveTo(px(0.18f), py(0.54f))
                head.lineTo(px(0.32f), py(0.70f))
                head.lineTo(px(0.46f), py(0.54f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
            ManeuverDirection.ROUNDABOUT -> {
                canvas.drawCircle(px(0.50f), py(0.48f), w * 0.20f, strokePaint)
                canvas.drawLine(px(0.50f), py(0.68f), px(0.50f), py(0.86f), strokePaint)
                canvas.drawLine(px(0.64f), py(0.34f), px(0.80f), py(0.18f), strokePaint)
            }
            ManeuverDirection.ARRIVE -> {
                canvas.drawCircle(px(0.50f), py(0.44f), w * 0.24f, strokePaint)
                canvas.drawCircle(px(0.50f), py(0.44f), w * 0.08f, fillPaint)
                canvas.drawLine(px(0.50f), py(0.68f), px(0.50f), py(0.86f), strokePaint)
            }
            else -> {
                path.moveTo(px(0.50f), py(0.84f))
                path.lineTo(px(0.50f), py(0.20f))
                head.moveTo(px(0.28f), py(0.40f))
                head.lineTo(px(0.50f), py(0.18f))
                head.lineTo(px(0.72f), py(0.40f))
                canvas.drawPath(path, strokePaint)
                canvas.drawPath(head, strokePaint)
            }
        }
    }
}
