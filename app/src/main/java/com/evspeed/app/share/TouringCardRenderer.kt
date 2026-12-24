package com.evspeed.app.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.RoutePoint
import com.evspeed.app.data.RoutePointCodec
import com.evspeed.app.data.TripEntity
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object TouringCardRenderer {

    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350

    suspend fun renderAndShare(
        context: Context,
        trip: TripEntity,
        isDark: Boolean = true,
        language: AppLanguage = AppLanguage.ID
    ) {
        val strings = stringsFor(language)
        val uri = withContext(Dispatchers.IO) {
            val bitmap = renderBitmap(trip, isDark, language)
            try {
                saveBitmapToCache(context, trip.id, bitmap)
            } finally {
                bitmap.recycle()
            }
        }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "EV Speed: ${trip.startAddress} -> ${trip.endAddress} (${Formatters.formatDistanceKm(trip.distanceMeters, language)} km)"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, strings.shareTouringCard)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    internal fun renderBitmap(
        trip: TripEntity,
        isDark: Boolean = true,
        language: AppLanguage = AppLanguage.ID
    ): Bitmap {
        val strings = stringsFor(language)
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgColor = Color.parseColor(if (isDark) "#171A20" else "#FFFFFF")
        val surfaceColor = Color.parseColor(if (isDark) "#22262E" else "#F4F4F4")
        val borderColor = Color.parseColor(if (isDark) "#2C313A" else "#EEEEEE")
        val textPrimary = Color.parseColor(if (isDark) "#FFFFFF" else "#171A20")
        val textSecondary = Color.parseColor(if (isDark) "#9BA1AB" else "#5C5E62")
        val accentBlue = Color.parseColor("#3E6AE1")

        canvas.drawColor(bgColor)

        val margin = 64f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.22f
        }
        canvas.drawText("EV SPEED", margin, 110f, headerPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            Formatters.formatDateTime(trip.startedAtMillis, language),
            CARD_WIDTH - margin,
            110f,
            datePaint
        )

        // Route visualization box (Tesla crisp 12f corner radius, no heavy glow)
        val mapRect = RectF(margin, 154f, CARD_WIDTH - margin, 740f)
        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(mapRect, 12f, 12f, boxPaint)

        val strokeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(mapRect, 12f, 12f, strokeBorderPaint)

        val points = RoutePointCodec.decode(trip.routeJson)
        drawNormalizedRoute(canvas, mapRect, points, accentBlue, textPrimary, surfaceColor)

        // Origin -> Destination title
        val routeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val routeTitle = "${trip.startAddress} -> ${trip.endAddress}"
        val ellipsizedRoute = TextUtils.ellipsize(
            routeTitle,
            routeTextPaint,
            CARD_WIDTH - margin * 2,
            TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(ellipsizedRoute, margin, 830f, routeTextPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val subtitle = if (language == AppLanguage.EN) "GPS Route Summary" else "Ringkasan Rute GPS"
        canvas.drawText(subtitle, margin, 874f, subPaint)

        // 2x2 Telemetry grid
        val gridTop = 924f
        val cellGap = 24f
        val cellWidth = (CARD_WIDTH - margin * 2 - cellGap) / 2f
        val cellHeight = 160f

        drawMetricBox(
            canvas = canvas,
            rect = RectF(margin, gridTop, margin + cellWidth, gridTop + cellHeight),
            label = strings.distanceLabel,
            value = "${Formatters.formatDistanceKm(trip.distanceMeters, language)} km",
            surfaceColor = surfaceColor,
            labelColor = textSecondary,
            valueColor = accentBlue
        )
        drawMetricBox(
            canvas = canvas,
            rect = RectF(margin + cellWidth + cellGap, gridTop, CARD_WIDTH - margin, gridTop + cellHeight),
            label = strings.durationLabel,
            value = Formatters.formatDuration(trip.durationMillis),
            surfaceColor = surfaceColor,
            labelColor = textSecondary,
            valueColor = textPrimary
        )

        val row2Top = gridTop + cellHeight + cellGap
        drawMetricBox(
            canvas = canvas,
            rect = RectF(margin, row2Top, margin + cellWidth, row2Top + cellHeight),
            label = strings.averageLabel,
            value = "${Formatters.formatSpeedOneDecimal(trip.avgSpeedKmh, language)} ${strings.speedUnit}",
            surfaceColor = surfaceColor,
            labelColor = textSecondary,
            valueColor = textPrimary
        )
        drawMetricBox(
            canvas = canvas,
            rect = RectF(margin + cellWidth + cellGap, row2Top, CARD_WIDTH - margin, row2Top + cellHeight),
            label = strings.topSpeedLabel,
            value = "${Formatters.formatSpeedInt(trip.topSpeedKmh)} ${strings.speedUnit}",
            surfaceColor = surfaceColor,
            labelColor = textSecondary,
            valueColor = textPrimary
        )

        return bitmap
    }

    private fun drawNormalizedRoute(
        canvas: Canvas,
        bounds: RectF,
        points: List<RoutePoint>,
        accentColor: Int,
        startColor: Int,
        surfaceColor: Int
    ) {
        if (points.isEmpty()) return

        val pad = 72f
        val drawLeft = bounds.left + pad
        val drawTop = bounds.top + pad
        val drawWidth = (bounds.width() - pad * 2).coerceAtLeast(1f)
        val drawHeight = (bounds.height() - pad * 2).coerceAtLeast(1f)

        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLng = points.minOf { it.lng }
        val maxLng = points.maxOf { it.lng }

        val latSpan = maxLat - minLat
        val lngSpan = maxLng - minLng

        if (latSpan < 1e-6 && lngSpan < 1e-6) {
            val cx = bounds.centerX()
            val cy = bounds.centerY()
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, 18f, dotPaint)
            return
        }

        val midLatRad = Math.toRadians((minLat + maxLat) / 2.0)
        val lngCos = kotlin.math.cos(midLatRad).coerceAtLeast(0.1)
        val scaledLngSpan = (lngSpan * lngCos).coerceAtLeast(1e-6)
        val safeLatSpan = latSpan.coerceAtLeast(1e-6)
        val scale = minOf(drawWidth / scaledLngSpan, drawHeight / safeLatSpan)
        val contentWidth = scaledLngSpan * scale
        val contentHeight = safeLatSpan * scale
        val offsetX = drawLeft + ((drawWidth - contentWidth) / 2.0).toFloat()
        val offsetY = drawTop + ((drawHeight - contentHeight) / 2.0).toFloat()

        fun mapX(lng: Double): Float = offsetX + (((lng - minLng) * lngCos) * scale).toFloat()
        fun mapY(lat: Double): Float = offsetY + ((maxLat - lat) * scale).toFloat()

        val path = Path()
        points.forEachIndexed { idx, pt ->
            val x = mapX(pt.lng)
            val y = mapY(pt.lat)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.STROKE
            strokeWidth = 12f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(path, linePaint)

        val sx = mapX(points.first().lng)
        val sy = mapY(points.first().lat)
        val startFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor
            style = Paint.Style.FILL
        }
        val startRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = startColor
            style = Paint.Style.STROKE
            strokeWidth = 7f
        }
        canvas.drawCircle(sx, sy, 14f, startFill)
        canvas.drawCircle(sx, sy, 14f, startRing)

        val ex = mapX(points.last().lng)
        val ey = mapY(points.last().lat)
        val endDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(ex, ey, 16f, endDot)
    }

    private fun drawMetricBox(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        surfaceColor: Int,
        labelColor: Int,
        valueColor: Int
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, 12f, 12f, bgPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = labelColor
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = valueColor
            textSize = 46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(label, rect.left + 28f, rect.top + 52f, labelPaint)
        canvas.drawText(value, rect.left + 28f, rect.top + 118f, valuePaint)
    }

    private fun saveBitmapToCache(context: Context, tripId: Long, bitmap: Bitmap): Uri {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "evspeed_trip_${tripId}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }
}
