package com.evspeed.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.TripEntity
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle

@Composable
fun HistoryScreen(
    onOpenTrip: (Long) -> Unit,
    onGoToCockpit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val dao = remember(context) { AppDatabase.getInstance(context).tripDao() }
    val trips by dao.observeAllTrips().collectAsStateWithLifecycle(initialValue = emptyList())

    val totalDistanceMeters = remember(trips) { trips.sumOf { it.distanceMeters } }
    val dateGroups = remember(trips) { groupTripsByDate(trips) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Riwayat Perjalanan",
            style = MaterialTheme.typography.titleLarge,
            color = palette.textPrimary
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Flat Tesla-style summary block
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Odometer GPS Tersimpan",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatDistanceKm(totalDistanceMeters)} km",
                        style = TabularMetricStyle.copy(fontSize = 26.sp),
                        color = palette.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Total Trip",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${trips.size}",
                        style = TabularMetricStyle.copy(fontSize = 26.sp),
                        color = palette.accent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (trips.isEmpty()) {
            EmptyHistoryState(onGoToCockpit = onGoToCockpit)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                dateGroups.forEach { group ->
                    item(key = "header_${group.dateKey}") {
                        DateGroupHeader(group = group)
                    }
                    items(group.trips, key = { it.id }) { trip ->
                        TripRowItem(
                            trip = trip,
                            onClick = { onOpenTrip(trip.id) }
                        )
                        HorizontalDivider(color = palette.border, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateGroupHeader(group: TripDateGroup) {
    val palette = EvTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = group.headerLabel,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        Text(
            text = "${group.trips.size} trip · ${Formatters.formatDistanceKm(group.totalDistanceMeters)} km",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = palette.textSecondary
        )
    }
}

@Composable
private fun TripRowItem(
    trip: TripEntity,
    onClick: () -> Unit
) {
    val palette = EvTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "${trip.startAddress} -> ${trip.endAddress}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
            )
            Text(
                text = "${Formatters.formatDistanceKm(trip.distanceMeters)} km",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.accent
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = Formatters.formatTimeOnly(trip.startedAtMillis),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
            Text(
                text = "Durasi ${Formatters.formatDuration(trip.durationMillis)} · Top ${Formatters.formatSpeedInt(trip.topSpeedKmh)} km/j",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun EmptyHistoryState(onGoToCockpit: () -> Unit) {
    val palette = EvTheme.colors
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Belum ada rute tersimpan",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Tekan Mulai Rekam Rute di tab Kokpit saat berkendara. Setelah selesai, rute peta, alamat asal dan tujuan, serta kartu touring akan muncul di sini.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onGoToCockpit,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Text(
                    text = "Buka Kokpit",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.onAccent
                )
            }
        }
    }
}
