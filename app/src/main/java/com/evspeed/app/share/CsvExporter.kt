package com.evspeed.app.share

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.data.ChargingLogEntity
import com.evspeed.app.data.ServiceLogEntity
import com.evspeed.app.data.TripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object CsvExporter {

    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private fun formatTimestamp(millis: Long): String {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateFormatter)
    }

    fun buildTripsCsv(trips: List<TripEntity>, bikesById: Map<Long, BikeEntity> = emptyMap()): String {
        val sb = StringBuilder()
        sb.append("id,bike,started_at,ended_at,distance_km,duration_min,avg_speed_kmh,top_speed_kmh,start_soc_pct,end_soc_pct,start_address,end_address\n")
        trips.forEach { t ->
            val bikeName = bikesById[t.bikeId]?.name ?: "Bike #${t.bikeId}"
            val started = formatTimestamp(t.startedAtMillis)
            val ended = formatTimestamp(t.endedAtMillis)
            val distKm = String.format(Locale.US, "%.2f", t.distanceMeters / 1000.0)
            val durMin = String.format(Locale.US, "%.1f", t.durationMillis / 60_000.0)
            val avg = String.format(Locale.US, "%.1f", t.avgSpeedKmh)
            val top = String.format(Locale.US, "%.1f", t.topSpeedKmh)
            sb.append("${t.id},${csvCell(bikeName)},${csvCell(started)},${csvCell(ended)},$distKm,$durMin,$avg,$top,${t.startSocPct ?: ""},${t.endSocPct ?: ""},${csvCell(t.startAddress)},${csvCell(t.endAddress)}\n")
        }
        return sb.toString()
    }

    fun buildServiceLogsCsv(
        logs: List<ServiceLogEntity>,
        bikesById: Map<Long, BikeEntity> = emptyMap(),
        nameMapper: (String) -> String = { it }
    ): String {
        val sb = StringBuilder()
        sb.append("id,bike,date,component,odometer_km,cost_idr,notes\n")
        logs.forEach { log ->
            val bikeName = bikesById[log.bikeId]?.name ?: "Bike #${log.bikeId}"
            val date = formatTimestamp(log.serviceDateMillis)
            val odo = String.format(Locale.US, "%.1f", log.odometerKm)
            sb.append("${log.id},${csvCell(bikeName)},${csvCell(date)},${csvCell(nameMapper(log.itemName))},$odo,${log.costIdr},${csvCell(log.notes)}\n")
        }
        return sb.toString()
    }

    fun buildChargingLogsCsv(logs: List<ChargingLogEntity>, bikesById: Map<Long, BikeEntity> = emptyMap()): String {
        val sb = StringBuilder()
        sb.append("id,bike,charged_at,start_soc_pct,end_soc_pct,energy_kwh,tariff_idr,cost_idr,duration_min,odometer_km,location_label,latitude,longitude,notes\n")
        logs.forEach { c ->
            val bikeName = bikesById[c.bikeId]?.name ?: "Bike #${c.bikeId}"
            val date = formatTimestamp(c.chargedAtMillis)
            val kwh = String.format(Locale.US, "%.2f", c.energyKwh)
            val odo = String.format(Locale.US, "%.1f", c.odometerKm)
            sb.append("${c.id},${csvCell(bikeName)},${csvCell(date)},${c.startSocPct},${c.endSocPct},$kwh,${c.tariffIdrPerKwh},${c.costIdr},${c.durationMinutes},$odo,${csvCell(c.locationLabel)},${c.latitude ?: ""},${c.longitude ?: ""},${csvCell(c.notes)}\n")
        }
        return sb.toString()
    }

    suspend fun exportAndShare(
        context: Context,
        fileName: String,
        csvContent: String,
        chooserTitle: String
    ) {
        val uri = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(csvContent, Charsets.UTF_8)
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun csvCell(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
        val guarded = if (clean.isNotEmpty() && clean[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$clean"
        } else {
            clean
        }
        return if (guarded.contains(',') || guarded.contains('"')) {
            "\"${guarded.replace("\"", "\"\"")}\""
        } else {
            guarded
        }
    }
}
