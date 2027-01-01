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
import com.evspeed.app.tracking.GpsSignalState
import com.evspeed.app.tracking.TrackingUiState
import com.evspeed.app.ui.Formatters
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Tesla Dual-Mode Landscape Cockpit Canvas renderer for Android Auto & AARE displays.
 */
object EvSpeedCarSurfaceRenderer {

    private const val COLOR_BG_DARK = 0xFF171A20.toInt()
    private const val COLOR_BG_LIGHT = 0xFFFFFFFF.toInt()
    private const val COLOR_SURFACE_DARK = 0xFF22252A.toInt()
    private const val COLOR_SURFACE_LIGHT = 0xFFF4F4F4.toInt()
    private const val COLOR_BORDER_DARK = 0xFF32363E.toInt()
    private const val COLOR_BORDER_LIGHT = 0xFFE0E0E0.toInt()
    private const val COLOR_PRIMARY_DARK = 0xFFFFFFFF.toInt()
    private const val COLOR_PRIMARY_LIGHT = 0xFF171A20.toInt()
    private const val COLOR_SECONDARY_DARK = 0xFFA2A3A5.toInt()
    private const val COLOR_SECONDARY_LIGHT = 0xFF5C5E62.toInt()
    private const val COLOR_ACCENT = 0xFF3E6AE1.toInt()
    private const val COLOR_DANGER = 0xFFD93025.toInt()
    private const val COLOR_WARNING = 0xFFF59E0B.toInt()

    private val whitespaceRegex = Regex("\\s+")
    private val typefaceBold: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val typefaceNormal: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val batteryFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arrowStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val arrowPath = Path()
    private val arrowHeadPath = Path()

    private val safeRect = RectF()
    private val contentRect = RectF()
    private val speedAreaRect = RectF()
    private val pillRect = RectF()
    private val footerCardRect = RectF()
    private val barOuterRect = RectF()
    private val segRect = RectF()
    private val hudAreaRect = RectF()

    fun draw(
        canvas: Canvas,
        visibleArea: Rect,
        tracking: TrackingUiState,
        settings: AppSettings,
        activeBike: BikeEntity?,
        navHud: NavigationHudState,
        isDarkOverride: Boolean? = null
    ) {
        val isDark = isDarkOverride ?: settings.isDarkTheme
        val isEnglish = settings.language == AppLanguage.EN

        val bgColor = if (isDark) COLOR_BG_DARK else COLOR_BG_LIGHT
        val surfaceColor = if (isDark) COLOR_SURFACE_DARK else COLOR_SURFACE_LIGHT
        val borderColor = if (isDark) COLOR_BORDER_DARK else COLOR_BORDER_LIGHT
        val primaryColor = if (isDark) COLOR_PRIMARY_DARK else COLOR_PRIMARY_LIGHT
        val secondaryColor = if (isDark) COLOR_SECONDARY_DARK else COLOR_SECONDARY_LIGHT
        val accentColor = COLOR_ACCENT
        val dangerColor = COLOR_DANGER
        val warningColor = COLOR_WARNING

        bgPaint.color = bgColor
        canvas.drawRect(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat(), bgPaint)

        val hasValidVisibleArea = !visibleArea.isEmpty && visibleArea.width() > 100 && visibleArea.height() > 100
        val leftEdge = if (hasValidVisibleArea) visibleArea.left.toFloat() else 0f
        val rightEdge = if (hasValidVisibleArea) visibleArea.right.toFloat() else canvas.width.toFloat()
        val bottomEdge = if (hasValidVisibleArea) visibleArea.bottom.toFloat() else canvas.height.toFloat()
        val actionStripBottom = if (hasValidVisibleArea && visibleArea.top > 0) {
            visibleArea.top.toFloat()
        } else {
            (canvas.height * 0.16f).coerceIn(48f, 96f)
        }

        // Use full top-to-bottom viewport on the left (only respecting left rail & bottom bar)
        // so the top-left header aligns horizontally with the top-right ActionStrip instead of
        // leaving an empty band above the speedometer.
        safeRect.set(leftEdge, 0f, rightEdge, bottomEdge)

        val padX = (safeRect.width() * 0.035f).coerceIn(16f, 40f)
        val padY = (safeRect.height() * 0.04f).coerceIn(14f, 28f)
        contentRect.set(
            safeRect.left + padX,
            safeRect.top + padY,
            safeRect.right - padX,
            safeRect.bottom - padY
        )
        val content = contentRect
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

        if (showHud) {
            speedAreaRect.set(content.left, content.top, content.left + content.width() * 0.56f, content.bottom)
        } else {
            speedAreaRect.set(content)
        }
        val speedArea = speedAreaRect

        // Top-left header (clipped to speedArea so long bike names never overflow into HUD or ActionStrip)
        val headerSize = (content.height() * 0.052f).coerceIn(15f, 26f)
        val brandBaseline = speedArea.top + headerSize
        val headerClipRight = if (showHud) {
            speedArea.right
        } else {
            (speedArea.right - 220f).coerceAtLeast(speedArea.left + 140f)
        }
        canvas.save()
        canvas.clipRect(speedArea.left, speedArea.top - 4f, headerClipRight, brandBaseline + 10f)

        textPaint.typeface = typefaceBold
        textPaint.textSize = headerSize
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.color = primaryColor
        val brandText = "EV SPEED"
        canvas.drawText(brandText, speedArea.left, brandBaseline, textPaint)

        val statusPill: Pair<String, Int>? = when {
            tracking.isRecording && tracking.isAutoPaused ->
                (if (isEnglish) "PAUSED" else "JEDA") to warningColor
            tracking.isRecording ->
                (if (isEnglish) "REC" else "REKAM") to dangerColor
            tracking.gpsSignal == GpsSignalState.PERMISSION_REQUIRED ->
                (if (isEnglish) "NO GPS" else "IZIN GPS") to dangerColor
            tracking.gpsSignal == GpsSignalState.SEARCHING ->
                (if (isEnglish) "GPS..." else "CARI GPS") to warningColor
            tracking.gpsSignal == GpsSignalState.WEAK ->
                (if (isEnglish) "WEAK GPS" else "GPS LEMAH") to warningColor
            else -> null
        }

        val badgeSize = (headerSize * 0.78f).coerceIn(12f, 20f)
        val pillReserveW = if (statusPill != null) {
            textPaint.typeface = typefaceBold
            textPaint.textSize = badgeSize
            textPaint.measureText(statusPill.first) + 34f
        } else {
            0f
        }

        val bikeName = activeBike?.name?.ifBlank { "" }.orEmpty()
        var nextHeaderX = speedArea.left + textPaint.let {
            it.typeface = typefaceBold
            it.textSize = headerSize
            it.measureText(brandText)
        } + 14f
        if (bikeName.isNotEmpty()) {
            textPaint.typeface = typefaceNormal
            textPaint.textSize = headerSize
            textPaint.color = accentColor
            val maxBikeW = (headerClipRight - nextHeaderX - pillReserveW).coerceAtLeast(48f)
            val fittedBike = ellipsizeSingleLine(bikeName, textPaint, maxBikeW)
            canvas.drawText(fittedBike, nextHeaderX, brandBaseline, textPaint)
            nextHeaderX += textPaint.measureText(fittedBike) + 14f
        }

        if (statusPill != null) {
            val (badgeText, badgeBg) = statusPill
            textPaint.typeface = typefaceBold
            textPaint.textSize = badgeSize
            val badgeTextW = textPaint.measureText(badgeText)
            pillRect.set(
                nextHeaderX,
                speedArea.top + 2f,
                nextHeaderX + badgeTextW + 20f,
                brandBaseline + 4f
            )
            pillPaint.color = badgeBg
            canvas.drawRoundRect(pillRect, 6f, 6f, pillPaint)
            textPaint.color = Color.WHITE
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(badgeText, pillRect.centerX(), pillRect.centerY() + badgeSize * 0.35f, textPaint)
        }
        canvas.restore()

        // Bottom Footer Card (Tesla Landscape style)
        val hasRow1 = settings.showCockpitTrip || settings.showCockpitDuration
        val hasRow2 = settings.showCockpitRange || settings.showCockpitAvgEfficiency
        val hasFooter = hasRow1 || hasRow2 || settings.showCockpitBattery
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

        textPaint.typeface = typefaceBold
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = speedFontSize
        textPaint.color = if (isOverSpeed) dangerColor else primaryColor
        canvas.drawText(Formatters.formatSpeedInt(tracking.currentSpeedKmh), heroCenterX, heroBaseline, textPaint)

        textPaint.typeface = typefaceNormal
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
            footerCardRect.set(speedArea.left, footerTop, speedArea.right, speedArea.bottom)
            val footerCard = footerCardRect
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
            val subSize = (metricSize * 0.80f).coerceIn(12f, 20f)
            var lastRowBottomY = footerCard.top + fPadY

            if (hasRow1) {
                val row1Y = lastRowBottomY + metricSize
                textPaint.typeface = typefaceBold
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
                lastRowBottomY = row1Y
            }

            if (hasRow2) {
                val row2Y = if (hasRow1) lastRowBottomY + subSize * 1.30f else lastRowBottomY + subSize
                textPaint.typeface = typefaceNormal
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
                lastRowBottomY = row2Y
            }

            if (settings.showCockpitBattery) {
                val barBottom = footerCard.bottom - fPadY
                val desiredBarHeight = (footerCard.height() * 0.24f).coerceIn(14f, 28f)
                val minBarTop = lastRowBottomY + 6f
                val barTop = (barBottom - desiredBarHeight).coerceAtLeast(minBarTop)
                if (barBottom - barTop >= 8f) {
                    val socTextWidth = metricSize * 3.1f
                    val barRight = fRight - socTextWidth

                    bgPaint.color = bgColor
                    barOuterRect.set(fLeft, barTop, barRight, barBottom)
                    canvas.drawRoundRect(barOuterRect, 6f, 6f, bgPaint)
                    canvas.drawRoundRect(barOuterRect, 6f, 6f, borderPaint)

                    val segPad = 3f
                    val segGap = 4f
                    val segWidth = ((barOuterRect.width() - segPad * 2 - segGap * 9) / 10f).coerceAtLeast(2f)
                    val filledSegments = (displayedSocPct / 10f).roundToInt().coerceIn(0, 10)
                    batteryFillPaint.color = if (isLowBattery) dangerColor else primaryColor
                    for (i in 0 until filledSegments) {
                        val left = barOuterRect.left + segPad + i * (segWidth + segGap)
                        segRect.set(left, barOuterRect.top + segPad, left + segWidth, barOuterRect.bottom - segPad)
                        canvas.drawRoundRect(segRect, 3f, 3f, batteryFillPaint)
                    }

                    textPaint.typeface = typefaceBold
                    textPaint.textSize = metricSize
                    textPaint.textAlign = Paint.Align.RIGHT
                    textPaint.color = if (isLowBattery) dangerColor else primaryColor
                    canvas.drawText(
                        "$displayedSocPct%",
                        fRight,
                        barOuterRect.centerY() + metricSize * 0.35f,
                        textPaint
                    )
                }
            }
        }

        // Right 44% Navigation HUD Panel (Vela Maps / Google Maps) when active
        if (showHud) {
            val dividerX = speedArea.right + padX * 0.45f
            borderPaint.color = borderColor
            borderPaint.strokeWidth = 2f
            canvas.drawLine(dividerX, content.top, dividerX, content.bottom, borderPaint)

            val hudTop = maxOf(content.top, actionStripBottom + padY * 0.35f)
            hudAreaRect.set(
                dividerX + padX * 0.45f,
                hudTop,
                content.right,
                content.bottom
            )
            val hudArea = hudAreaRect
            if (hudArea.width() > 40f && hudArea.height() > 40f) {
                canvas.save()
                canvas.clipRect(hudArea)

                val hudCenterX = hudArea.centerX()
                val maxTextW = (hudArea.width() - 16f).coerceAtLeast(40f)
                val arrowSize = min(hudArea.width() * 0.30f, hudArea.height() * 0.30f).coerceIn(44f, 96f)
                val distSize = (hudArea.height() * 0.13f).coerceIn(22f, 48f)
                val instrSize = (hudArea.height() * 0.072f).coerceIn(15f, 26f)
                val metaSize = (instrSize * 0.85f).coerceIn(13f, 22f)

                textPaint.typeface = typefaceNormal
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
                    textPaint.typeface = typefaceBold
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

                textPaint.typeface = typefaceNormal
                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = instrSize
                textPaint.color = primaryColor
                for (line in instrLines) {
                    cursorY += instrSize * 1.25f
                    canvas.drawText(line, hudCenterX, cursorY, textPaint)
                }

                if (meta.isNotEmpty()) {
                    textPaint.typeface = typefaceBold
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
        val clean = text.trim().replace(whitespaceRegex, " ")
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
            if (end > 0 && Character.isLowSurrogate(text[end])) {
                end--
            }
        }
        return text.substring(0, end.coerceAtLeast(1)).trimEnd() + ellipsis
    }

    private fun drawManeuverArrow(
        canvas: Canvas,
        direction: ManeuverDirection,
        left: Float,
        top: Float,
        size: Float,
        tint: Int
    ) {
        arrowStrokePaint.color = tint
        arrowStrokePaint.strokeWidth = (size * 0.11f).coerceAtLeast(4f)
        arrowFillPaint.color = tint

        val w = size
        val h = size
        fun px(fx: Float) = left + w * fx
        fun py(fy: Float) = top + h * fy

        val path = arrowPath
        val head = arrowHeadPath
        path.reset()
        head.reset()
        when (direction) {
            ManeuverDirection.RIGHT, ManeuverDirection.SHARP_RIGHT -> {
                path.moveTo(px(0.30f), py(0.84f))
                path.lineTo(px(0.30f), py(0.36f))
                path.lineTo(px(0.78f), py(0.36f))
                head.moveTo(px(0.60f), py(0.18f))
                head.lineTo(px(0.80f), py(0.36f))
                head.lineTo(px(0.60f), py(0.54f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.LEFT, ManeuverDirection.SHARP_LEFT -> {
                path.moveTo(px(0.70f), py(0.84f))
                path.lineTo(px(0.70f), py(0.36f))
                path.lineTo(px(0.22f), py(0.36f))
                head.moveTo(px(0.40f), py(0.18f))
                head.lineTo(px(0.20f), py(0.36f))
                head.lineTo(px(0.40f), py(0.54f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.SLIGHT_RIGHT -> {
                path.moveTo(px(0.32f), py(0.84f))
                path.lineTo(px(0.32f), py(0.52f))
                path.lineTo(px(0.72f), py(0.22f))
                head.moveTo(px(0.52f), py(0.18f))
                head.lineTo(px(0.74f), py(0.20f))
                head.lineTo(px(0.72f), py(0.42f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.SLIGHT_LEFT -> {
                path.moveTo(px(0.68f), py(0.84f))
                path.lineTo(px(0.68f), py(0.52f))
                path.lineTo(px(0.28f), py(0.22f))
                head.moveTo(px(0.48f), py(0.18f))
                head.lineTo(px(0.26f), py(0.20f))
                head.lineTo(px(0.28f), py(0.42f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.UTURN -> {
                path.moveTo(px(0.68f), py(0.84f))
                path.lineTo(px(0.68f), py(0.32f))
                path.lineTo(px(0.32f), py(0.32f))
                path.lineTo(px(0.32f), py(0.68f))
                head.moveTo(px(0.18f), py(0.54f))
                head.lineTo(px(0.32f), py(0.70f))
                head.lineTo(px(0.46f), py(0.54f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.ROUNDABOUT -> {
                canvas.drawCircle(px(0.50f), py(0.48f), w * 0.20f, arrowStrokePaint)
                canvas.drawLine(px(0.50f), py(0.68f), px(0.50f), py(0.86f), arrowStrokePaint)
                canvas.drawLine(px(0.64f), py(0.34f), px(0.80f), py(0.18f), arrowStrokePaint)
                head.moveTo(px(0.66f), py(0.18f))
                head.lineTo(px(0.80f), py(0.18f))
                head.lineTo(px(0.80f), py(0.32f))
                canvas.drawPath(head, arrowStrokePaint)
            }
            ManeuverDirection.ARRIVE -> {
                canvas.drawCircle(px(0.50f), py(0.44f), w * 0.24f, arrowStrokePaint)
                canvas.drawCircle(px(0.50f), py(0.44f), w * 0.08f, arrowFillPaint)
                canvas.drawLine(px(0.50f), py(0.68f), px(0.50f), py(0.86f), arrowStrokePaint)
            }
            else -> {
                path.moveTo(px(0.50f), py(0.84f))
                path.lineTo(px(0.50f), py(0.20f))
                head.moveTo(px(0.28f), py(0.40f))
                head.lineTo(px(0.50f), py(0.18f))
                head.lineTo(px(0.72f), py(0.40f))
                canvas.drawPath(path, arrowStrokePaint)
                canvas.drawPath(head, arrowStrokePaint)
            }
        }
    }
}
