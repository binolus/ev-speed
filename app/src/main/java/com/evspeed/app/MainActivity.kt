package com.evspeed.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.platform.LocalConfiguration
import com.evspeed.app.ui.onboarding.FirstRunOnboardingDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.cockpit.CockpitScreen
import com.evspeed.app.ui.components.PostTripSyncDialog
import com.evspeed.app.ui.detail.TripDetailScreen
import com.evspeed.app.ui.history.HistoryScreen
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.i18n.stringsFor
import com.evspeed.app.ui.service.ServiceScreen
import com.evspeed.app.ui.settings.ChangelogScreen
import com.evspeed.app.ui.settings.ProfileScreen
import com.evspeed.app.ui.settings.SettingsScreen
import com.evspeed.app.ui.theme.EvSpeedTheme
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.widget.EvSpeedWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object Routes {
    const val COCKPIT = "cockpit"
    const val HISTORY = "history"
    const val SERVICE = "service"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val CHANGELOG = "changelog"
    const val DETAIL = "detail/{tripId}"

    fun detail(tripId: Long): String = "detail/$tripId"
}

private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private var pendingNavRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractNavRoute(intent)?.let { pendingNavRoute = it }

        setContent {
            val settings by AppPreferences.settings.collectAsStateWithLifecycle()
            LaunchedEffect(settings.isDarkTheme) {
                if (settings.isDarkTheme) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#171A20")),
                        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#171A20"))
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(
                            android.graphics.Color.parseColor("#FFFFFF"),
                            android.graphics.Color.parseColor("#FFFFFF")
                        ),
                        navigationBarStyle = SystemBarStyle.light(
                            android.graphics.Color.parseColor("#FFFFFF"),
                            android.graphics.Color.parseColor("#FFFFFF")
                        )
                    )
                }
            }

            CompositionLocalProvider(LocalAppStrings provides stringsFor(settings.language)) {
                EvSpeedTheme(darkTheme = settings.isDarkTheme) {
                    EvSpeedRoot(
                        pendingNavRoute = pendingNavRoute,
                        onNavRouteConsumed = { pendingNavRoute = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNavRoute(intent)?.let { pendingNavRoute = it }
    }

    private fun extractNavRoute(intent: Intent?): String? {
        val raw = intent?.getStringExtra(EXTRA_NAV_ROUTE)?.takeIf { it.isNotBlank() } ?: return null
        return raw.takeIf { it in ALLOWED_NAV_ROUTES }
    }

    companion object {
        const val EXTRA_NAV_ROUTE = "com.evspeed.app.extra.NAV_ROUTE"
        const val ROUTE_SERVICE = Routes.SERVICE
        const val ROUTE_PROFILE = Routes.PROFILE
        private val ALLOWED_NAV_ROUTES = setOf(
            Routes.COCKPIT,
            Routes.HISTORY,
            Routes.SERVICE,
            Routes.PROFILE,
            Routes.SETTINGS,
            Routes.CHANGELOG
        )
    }
}

private data class PendingTripSync(
    val tripId: Long,
    val bike: BikeEntity,
    val currentTotalOdoKm: Double,
    val recordedGpsKm: Double,
    val startSocPct: Int?,
    val initialEndSocPct: Int,
    val tripDistanceKm: Double
)

@Composable
private fun EvSpeedRoot(
    pendingNavRoute: String?,
    onNavRouteConsumed: () -> Unit
) {
    val context = LocalContext.current
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val db = remember(context) { AppDatabase.getInstance(context) }
    val bikeDao = remember(db) { db.bikeDao() }
    val tripDao = remember(db) { db.tripDao() }
    val scope = rememberCoroutineScope()
    var pendingTripSync by remember { mutableStateOf<PendingTripSync?>(null) }

    LaunchedEffect(pendingNavRoute) {
        val route = pendingNavRoute ?: return@LaunchedEffect
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        onNavRouteConsumed()
    }

    LaunchedEffect(Unit) {
        TrackingRepository.savedTripEvents.collect { savedTripId ->
            navController.navigate(Routes.detail(savedTripId)) {
                launchSingleTop = true
            }
            val syncData = withContext(Dispatchers.IO) {
                val trip = tripDao.observeTripById(savedTripId).first()
                val targetBikeId = trip?.bikeId ?: AppPreferences.settings.value.activeBikeId
                val bike = bikeDao.getBikeByIdOnce(targetBikeId)
                    ?: bikeDao.getAllBikesOnce().firstOrNull()
                if (bike != null) {
                    val gpsKm = (tripDao.getTotalDistanceMetersByBikeOnce(bike.id) ?: 0.0) / 1000.0
                    PendingTripSync(
                        tripId = savedTripId,
                        bike = bike,
                        currentTotalOdoKm = bike.baseOdometerKm + gpsKm,
                        recordedGpsKm = gpsKm,
                        startSocPct = trip?.startSocPct,
                        initialEndSocPct = trip?.endSocPct ?: bike.lastSocPct,
                        tripDistanceKm = (trip?.distanceMeters ?: 0.0) / 1000.0
                    )
                } else {
                    null
                }
            }
            if (syncData != null) {
                pendingTripSync = syncData
            }
        }
    }

    pendingTripSync?.let { sync ->
        PostTripSyncDialog(
            currentTotalOdoKm = sync.currentTotalOdoKm,
            recordedGpsKm = sync.recordedGpsKm,
            startSocPct = sync.startSocPct,
            initialEndSocPct = sync.initialEndSocPct,
            tripDistanceKm = sync.tripDistanceKm,
            capacityWh = sync.bike.batteryCapacityWh,
            currentBaselineWhKm = sync.bike.avgWhPerKm,
            defaultAutoCalibrate = settings.autoCalibrateWhKm,
            onDismiss = { pendingTripSync = null },
            onSave = { newBaseOdo, newEndSoc, newWhKm ->
                pendingTripSync = null
                val liveActiveBikeId = AppPreferences.settings.value.activeBikeId
                if (sync.bike.id == liveActiveBikeId) {
                    AppPreferences.setBaseOdometerKm(newBaseOdo)
                    AppPreferences.setLastSocPct(newEndSoc)
                    if (newWhKm != null) AppPreferences.setAvgWhPerKm(newWhKm)
                }
                scope.launch(Dispatchers.IO) {
                    tripDao.updateEndSocAndCalibration(sync.tripId, newEndSoc, calibrated = newWhKm != null)
                    val freshBike = bikeDao.getBikeByIdOnce(sync.bike.id) ?: sync.bike
                    val updatedWh = newWhKm ?: freshBike.avgWhPerKm
                    bikeDao.updateBike(
                        freshBike.copy(
                            baseOdometerKm = newBaseOdo,
                            lastSocPct = newEndSoc,
                            avgWhPerKm = updatedWh
                        )
                    )
                    EvSpeedWidgetProvider.requestUpdate(context)
                }
            }
        )
    }

    if (!settings.onboardingCompleted) {
        FirstRunOnboardingDialog(
            onFinished = { AppPreferences.setOnboardingCompleted(true) }
        )
    }

    val tabs = listOf(
        NavTab(Routes.COCKPIT, strings.navCockpit, Icons.Default.Speed),
        NavTab(Routes.HISTORY, strings.navHistory, Icons.AutoMirrored.Filled.List),
        NavTab(Routes.SERVICE, strings.navService, Icons.Default.Build),
        NavTab(Routes.PROFILE, strings.navSettings, Icons.Default.Person)
    )
    val showTopLevelNav = tabs.any { it.route == currentRoute }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            if (showTopLevelNav && !isLandscape) {
                Column {
                    HorizontalDivider(color = palette.border, thickness = 1.dp)
                    NavigationBar(
                        containerColor = palette.background,
                        contentColor = palette.textPrimary,
                        tonalElevation = 0.dp
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(imageVector = tab.icon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.accentText,
                                    selectedTextColor = palette.accentText,
                                    indicatorColor = palette.accent.copy(alpha = 0.14f),
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showTopLevelNav && isLandscape) {
                NavigationRail(
                    containerColor = palette.surface,
                    contentColor = palette.textPrimary,
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(72.dp)
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(imageVector = tab.icon, contentDescription = tab.label)
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            alwaysShowLabel = false,
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = palette.accentText,
                                selectedTextColor = palette.accentText,
                                indicatorColor = palette.accent.copy(alpha = 0.16f),
                                unselectedIconColor = palette.textSecondary,
                                unselectedTextColor = palette.textSecondary
                            )
                        )
                    }
                }
                VerticalDivider(color = palette.border, thickness = 1.dp)
            }

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.COCKPIT
                ) {
                    composable(Routes.COCKPIT) {
                        CockpitScreen()
                    }
                    composable(Routes.HISTORY) {
                        HistoryScreen(
                            onOpenTrip = { tripId ->
                                navController.navigate(Routes.detail(tripId))
                            },
                            onGoToCockpit = { navigateToTab(Routes.COCKPIT) }
                        )
                    }
                    composable(Routes.SERVICE) {
                        ServiceScreen()
                    }
                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            onOpenSettings = {
                                navController.navigate(Routes.SETTINGS)
                            }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenChangelog = {
                                navController.navigate(Routes.CHANGELOG)
                            }
                        )
                    }
                    composable(Routes.CHANGELOG) {
                        ChangelogScreen(
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(navArgument("tripId") { type = NavType.LongType })
                    ) { entry ->
                        val tripId = entry.arguments?.getLong("tripId") ?: return@composable
                        TripDetailScreen(
                            tripId = tripId,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
