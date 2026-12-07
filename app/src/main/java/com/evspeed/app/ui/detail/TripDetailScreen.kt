package com.evspeed.app.ui.detail

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.RoutePoint
import com.evspeed.app.data.RoutePointCodec
import com.evspeed.app.share.GpxExporter
import com.evspeed.app.share.TouringCardRenderer
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    tripId: Long,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val db = remember(context) { AppDatabase.getInstance(context) }
    val dao = remember(db) { db.tripDao() }
    val bikeDao = remember(db) { db.bikeDao() }
    val trip by dao.observeTripById(tripId).collectAsStateWithLifecycle(initialValue = null)
    val bike by bikeDao.observeBikeById(trip?.bikeId ?: settings.activeBikeId).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var isExportingGpx by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.tripDetailTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backContentDesc,
                            tint = palette.textPrimary
                        )
                    }
                },
                actions = {
                    if (trip != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = strings.deleteRouteContentDesc,
                                tint = palette.textSecondary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.textPrimary
                )
            )
        }
    ) { innerPadding ->
        val currentTrip = trip
        if (currentTrip == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.loadingTrip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
            return@Scaffold
        }

        val points = remember(currentTrip.routeJson) {
            RoutePointCodec.decode(currentTrip.routeJson)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.surface)
            ) {
                OsmRouteMap(
                    points = points,
                    fallbackLat = currentTrip.startLat,
                    fallbackLng = currentTrip.startLng,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${currentTrip.startAddress} -> ${currentTrip.endAddress}",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.textPrimary
                )
                val socSummary = if (currentTrip.startSocPct != null && currentTrip.endSocPct != null) {
                    " · ${strings.batteryLabel} ${currentTrip.startSocPct}% -> ${currentTrip.endSocPct}%"
                } else {
                    ""
                }
                Text(
                    text = "${Formatters.formatDateTime(currentTrip.startedAtMillis)}$socSummary",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DetailMetricCard(
                    label = strings.distanceLabel,
                    value = "${Formatters.formatDistanceKm(currentTrip.distanceMeters)} km",
                    highlight = true,
                    modifier = Modifier.weight(1f)
                )
                DetailMetricCard(
                    label = strings.durationLabel,
                    value = Formatters.formatDuration(currentTrip.durationMillis),
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DetailMetricCard(
                    label = strings.averageLabel,
                    value = "${Formatters.formatSpeedOneDecimal(currentTrip.avgSpeedKmh)} ${strings.speedUnit}",
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
                DetailMetricCard(
                    label = strings.topSpeedLabel,
                    value = "${Formatters.formatSpeedInt(currentTrip.topSpeedKmh)} ${strings.speedUnit}",
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
            }

            if (shareError != null) {
                Text(
                    text = shareError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.danger
                )
            }

            Button(
                onClick = {
                    if (isSharing) return@Button
                    isSharing = true
                    shareError = null
                    scope.launch {
                        try {
                            TouringCardRenderer.renderAndShare(
                                context = context,
                                trip = currentTrip,
                                isDark = palette.isDark,
                                language = settings.language
                            )
                        } catch (e: Exception) {
                            shareError = "${strings.shareCardFailedPrefix} ${e.message ?: "error"}"
                        } finally {
                            isSharing = false
                        }
                    }
                },
                enabled = !isSharing,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSharing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = palette.onAccent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.creatingCard,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onAccent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = palette.onAccent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.shareTouringCard,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onAccent
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    if (isExportingGpx) return@OutlinedButton
                    isExportingGpx = true
                    shareError = null
                    scope.launch {
                        try {
                            GpxExporter.exportAndShare(
                                context = context,
                                trip = currentTrip,
                                bikeName = bike?.name ?: "EV Speed"
                            )
                        } catch (e: Exception) {
                            shareError = "${strings.shareCardFailedPrefix} ${e.message ?: "error"}"
                        } finally {
                            isExportingGpx = false
                        }
                    }
                },
                enabled = !isExportingGpx,
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, palette.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = if (isExportingGpx) strings.exportingGpx else strings.exportGpxCta,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deleteTripTitle) },
            text = { Text(strings.deleteTripBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                dao.deleteTripById(tripId)
                            }
                            onBack()
                        }
                    }
                ) {
                    Text(strings.deleteAction, color = palette.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(strings.cancelAction, color = palette.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun DetailMetricCard(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )
            Text(
                text = value,
                style = TabularMetricStyle.copy(fontSize = 20.sp),
                color = if (highlight) palette.accent else palette.textPrimary
            )
        }
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
private fun OsmRouteMap(
    points: List<RoutePoint>,
    fallbackLat: Double,
    fallbackLng: Double,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val geoPoints = remember(points, fallbackLat, fallbackLng) {
        if (points.isNotEmpty()) {
            points.map { GeoPoint(it.lat, it.lng) }
        } else {
            listOf(GeoPoint(fallbackLat, fallbackLng))
        }
    }
    val routeRenderKey = remember(points, fallbackLat, fallbackLng) {
        points.hashCode() * 31 + fallbackLat.hashCode() * 17 + fallbackLng.hashCode()
    }
    var lastRenderedKey by remember { mutableStateOf<Int?>(null) }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
            controller.setZoom(15.0)
            // Prevent outer verticalScroll from intercepting 1-finger map drags
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_MOVE -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> {
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                    }
                }
                false
            }
        }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { mapView },
            update = { view ->
                if (lastRenderedKey == routeRenderKey) return@AndroidView
                lastRenderedKey = routeRenderKey

                view.overlays.clear()

                if (geoPoints.size >= 2) {
                    val outline = Polyline().apply {
                        setPoints(geoPoints)
                        outlinePaint.color = AndroidColor.parseColor("#FFFFFF")
                        outlinePaint.strokeWidth = 14f
                        outlinePaint.strokeCap = AndroidPaint.Cap.ROUND
                        outlinePaint.strokeJoin = AndroidPaint.Join.ROUND
                    }
                    val inner = Polyline().apply {
                        setPoints(geoPoints)
                        outlinePaint.color = AndroidColor.parseColor("#3E6AE1")
                        outlinePaint.strokeWidth = 8f
                        outlinePaint.strokeCap = AndroidPaint.Cap.ROUND
                        outlinePaint.strokeJoin = AndroidPaint.Join.ROUND
                    }
                    view.overlays.add(outline)
                    view.overlays.add(inner)
                }

                val startMarker = Marker(view).apply {
                    position = geoPoints.first()
                    title = strings.startPointMarker
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                }
                view.overlays.add(startMarker)

                if (geoPoints.size >= 2) {
                    val endMarker = Marker(view).apply {
                        position = geoPoints.last()
                        title = strings.endPointMarker
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    }
                    view.overlays.add(endMarker)
                }

                view.post {
                    fitCameraToRoute(view, geoPoints, animate = false)
                }
                view.invalidate()
            },
            modifier = Modifier.fillMaxSize()
        )

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = palette.background.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, palette.border),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
        ) {
            IconButton(
                onClick = { fitCameraToRoute(mapView, geoPoints, animate = true) },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CenterFocusStrong,
                    contentDescription = strings.focusRouteContentDesc,
                    tint = palette.accent
                )
            }
        }
    }
}

private fun fitCameraToRoute(
    view: MapView,
    geoPoints: List<GeoPoint>,
    animate: Boolean
) {
    if (geoPoints.isEmpty()) return
    val box = BoundingBox.fromGeoPointsSafe(geoPoints)
    if (geoPoints.size >= 2 &&
        (box.latitudeSpan > 0.0005 || box.longitudeSpanWithDateLine > 0.0005)
    ) {
        view.zoomToBoundingBox(box, animate, 72)
    } else {
        view.controller.setZoom(16.0)
        if (animate) {
            view.controller.animateTo(geoPoints.first())
        } else {
            view.controller.setCenter(geoPoints.first())
        }
    }
}
