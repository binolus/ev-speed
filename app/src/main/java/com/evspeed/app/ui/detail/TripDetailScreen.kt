package com.evspeed.app.ui.detail

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import com.evspeed.app.tracking.EvRangeMath
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.produceState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.RoutePoint
import com.evspeed.app.data.RoutePointCodec
import com.evspeed.app.share.GpxExporter
import com.evspeed.app.share.TouringCardRenderer
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.service.BaseOdometerDialog
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import com.evspeed.app.widget.EvSpeedWidgetProvider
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
    val activeBikeId = trip?.bikeId ?: settings.activeBikeId
    val bike by bikeDao.observeBikeById(activeBikeId).collectAsStateWithLifecycle(initialValue = null)
    val gpsMetersNullable by dao.observeTotalDistanceMetersByBike(activeBikeId).collectAsStateWithLifecycle(initialValue = 0.0)
    val scope = rememberCoroutineScope()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showOdoDialog by remember { mutableStateOf(false) }
    var isSharing by remember { mutableStateOf(false) }
    var isExportingGpx by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = palette.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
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
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surface)
            ) {
                OsmRouteMap(
                    points = points,
                    fallbackLat = currentTrip.startLat,
                    fallbackLng = currentTrip.startLng,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (points.size >= 2) {
                Text(
                    text = strings.speedHeatmapHint,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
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
                    text = "${Formatters.formatDateTime(currentTrip.startedAtMillis, settings.language)}$socSummary",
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

            if (points.size >= 2) {
                SpeedProfileChartCard(
                    points = points,
                    topSpeedKmh = currentTrip.topSpeedKmh
                )
            }

            val currentBike = bike
            val gpsKm = (gpsMetersNullable ?: 0.0) / 1000.0
            if (currentBike != null) {
                val totalOdoKm = currentBike.baseOdometerKm + gpsKm
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.totalEvOdometerTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${Formatters.formatOdometerKm(totalOdoKm)} km · GPS ${Formatters.formatOdometerKm(gpsKm)} km",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary
                            )
                        }
                        TextButton(onClick = { showOdoDialog = true }) {
                            Text(strings.changeAction, color = palette.accent)
                        }
                    }
                }
            }

            if (settings.autoCalibrateWhKm &&
                currentTrip.startSocPct != null &&
                currentBike != null
            ) {
                val isLatestTripForBike by produceState(
                    initialValue = false,
                    key1 = currentTrip.id,
                    key2 = currentTrip.bikeId
                ) {
                    value = withContext(Dispatchers.IO) {
                        dao.getLatestTripIdByBikeOnce(currentTrip.bikeId) == currentTrip.id
                    }
                }
                WhKmCalibrationCard(
                    tripId = currentTrip.id,
                    startSocPct = currentTrip.startSocPct,
                    initialEndSocPct = currentTrip.endSocPct ?: currentTrip.startSocPct,
                    distanceKm = currentTrip.distanceMeters / 1000.0,
                    capacityWh = currentBike.batteryCapacityWh,
                    currentBaselineWhKm = currentBike.avgWhPerKm,
                    onSaveBaseline = { newEndSoc, newWhKm ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                dao.updateEndSocPct(currentTrip.id, newEndSoc)
                                bikeDao.updateBike(
                                    currentBike.copy(
                                        avgWhPerKm = newWhKm ?: currentBike.avgWhPerKm,
                                        lastSocPct = if (isLatestTripForBike) newEndSoc else currentBike.lastSocPct
                                    )
                                )
                            }
                            if (currentBike.id == settings.activeBikeId) {
                                if (newWhKm != null) AppPreferences.setAvgWhPerKm(newWhKm)
                                if (isLatestTripForBike) AppPreferences.setLastSocPct(newEndSoc)
                            }
                            EvSpeedWidgetProvider.requestUpdate(context)
                        }
                    }
                )
            }

            if (showOdoDialog && currentBike != null) {
                BaseOdometerDialog(
                    currentTotalKm = currentBike.baseOdometerKm + gpsKm,
                    recordedGpsKm = gpsKm,
                    onDismiss = { showOdoDialog = false },
                    onSave = { newBaseKm ->
                        showOdoDialog = false
                        if (currentBike.id == settings.activeBikeId) AppPreferences.setBaseOdometerKm(newBaseKm)
                        scope.launch(Dispatchers.IO) {
                            bikeDao.updateBike(currentBike.copy(baseOdometerKm = newBaseKm))
                            EvSpeedWidgetProvider.requestUpdate(context)
                        }
                    }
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
            shape = RoundedCornerShape(4.dp),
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

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(mapView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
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
                    view.overlays.add(outline)

                    if (points.size >= 2) {
                        val colorFast = AndroidColor.parseColor("#D93025")
                        val colorMed = AndroidColor.parseColor("#3E6AE1")
                        val colorSlow = AndroidColor.parseColor("#2E9E5B")

                        var runColor: Int? = null
                        val runPoints = ArrayList<GeoPoint>()

                        fun flushRun() {
                            val color = runColor ?: return
                            if (runPoints.size >= 2) {
                                val segment = Polyline().apply {
                                    setPoints(runPoints.toList())
                                    outlinePaint.color = color
                                    outlinePaint.strokeWidth = 8f
                                    outlinePaint.strokeCap = AndroidPaint.Cap.ROUND
                                    outlinePaint.strokeJoin = AndroidPaint.Join.ROUND
                                }
                                view.overlays.add(segment)
                            }
                            runPoints.clear()
                        }

                        for (i in 0 until points.size - 1) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            val avgSegSpeed = (p1.speedKmh + p2.speedKmh) / 2f
                            val segColor = when {
                                avgSegSpeed > 60f -> colorFast
                                avgSegSpeed >= 30f -> colorMed
                                else -> colorSlow
                            }
                            if (segColor != runColor) {
                                flushRun()
                                runColor = segColor
                                runPoints.add(GeoPoint(p1.lat, p1.lng))
                            }
                            runPoints.add(GeoPoint(p2.lat, p2.lng))
                        }
                        flushRun()
                    } else {
                        val inner = Polyline().apply {
                            setPoints(geoPoints)
                            outlinePaint.color = AndroidColor.parseColor("#3E6AE1")
                            outlinePaint.strokeWidth = 8f
                            outlinePaint.strokeCap = AndroidPaint.Cap.ROUND
                            outlinePaint.strokeJoin = AndroidPaint.Join.ROUND
                        }
                        view.overlays.add(inner)
                    }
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

@Composable
private fun SpeedProfileChartCard(
    points: List<RoutePoint>,
    topSpeedKmh: Float
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val plotPoints = remember(points) {
        if (points.size <= 200) {
            points
        } else {
            val stride = (points.size - 1).toDouble() / 199.0
            List(200) { idx ->
                points[(idx * stride).roundToInt().coerceIn(0, points.lastIndex)]
            }
        }
    }
    val maxPlotSpeed = remember(plotPoints, topSpeedKmh) {
        max(max(plotPoints.maxOfOrNull { it.speedKmh } ?: 1f, topSpeedKmh), 10f)
    }
    val linePath = remember { Path() }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.speedProfileTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "0 - ${maxPlotSpeed.roundToInt()} ${strings.speedUnit}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.textSecondary
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                if (plotPoints.size < 2) return@Canvas
                val stepX = size.width / (plotPoints.size - 1).coerceAtLeast(1)
                linePath.reset()
                plotPoints.forEachIndexed { idx, p ->
                    val x = idx * stepX
                    val ratio = (p.speedKmh / maxPlotSpeed).coerceIn(0f, 1f)
                    val y = size.height - (ratio * (size.height - 8.dp.toPx())) - 4.dp.toPx()
                    if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                }
                drawPath(
                    path = linePath,
                    color = palette.accent,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

@Composable
private fun WhKmCalibrationCard(
    tripId: Long,
    startSocPct: Int,
    initialEndSocPct: Int,
    distanceKm: Double,
    capacityWh: Double,
    currentBaselineWhKm: Double,
    onSaveBaseline: (endSocPct: Int, newWhKm: Double?) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val baselineBeforeEdit = remember(tripId) { currentBaselineWhKm }
    var endSocFloat by remember(tripId, initialEndSocPct) { mutableFloatStateOf(initialEndSocPct.toFloat()) }
    var savedBanner by remember(tripId) { mutableStateOf(false) }

    val endSocInt = endSocFloat.roundToInt().coerceIn(0, startSocPct)
    val actualWhKm = EvRangeMath.calculateActualWhPerKm(
        distanceKm = distanceKm,
        startSocPct = startSocPct,
        endSocPct = endSocInt,
        capacityWh = capacityWh
    )

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.autoCalibrateTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = "$startSocPct% -> $endSocInt%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = palette.accent
                )
            }

            Text(
                text = "${strings.actualEndSocLabel}: $endSocInt%",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        endSocFloat = (endSocInt - 1).coerceIn(0, startSocPct).toFloat()
                        savedBanner = false
                    },
                    enabled = endSocInt > 0,
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Text("-", color = palette.textPrimary)
                }
                Slider(
                    value = endSocFloat,
                    onValueChange = {
                        endSocFloat = it
                        savedBanner = false
                    },
                    valueRange = 0f..startSocPct.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.background
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        endSocFloat = (endSocInt + 1).coerceIn(0, startSocPct).toFloat()
                        savedBanner = false
                    },
                    enabled = endSocInt < startSocPct,
                    shape = RoundedCornerShape(4.dp),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Text("+", color = palette.textPrimary)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val blendedWhKm = actualWhKm?.let {
                    EvRangeMath.blendWhPerKmBaseline(
                        currentBaselineWhKm = baselineBeforeEdit,
                        tripActualWhKm = it,
                        tripDistanceKm = distanceKm
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    if (actualWhKm != null && blendedWhKm != null) {
                        Text(
                            text = "${strings.calibrateWhKmPromptPrefix} ${String.format(java.util.Locale.US, "%.1f", actualWhKm)} Wh/km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Baseline: ${String.format(java.util.Locale.US, "%.1f", baselineBeforeEdit)} -> ${String.format(java.util.Locale.US, "%.1f", blendedWhKm)} Wh/km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = palette.accent
                        )
                    } else {
                        Text(
                            text = if (savedBanner) strings.baselineUnchangedHint
                            else "Baseline: ${String.format(java.util.Locale.US, "%.1f", currentBaselineWhKm)} Wh/km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (savedBanner) palette.accent else palette.textPrimary
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveBaseline(endSocInt, blendedWhKm)
                        savedBanner = true
                    },
                    enabled = !savedBanner,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = if (savedBanner) strings.savedBadge
                        else if (blendedWhKm != null) strings.calibrateApplyCta
                        else strings.saveAction,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
