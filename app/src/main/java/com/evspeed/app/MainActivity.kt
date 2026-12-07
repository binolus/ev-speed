package com.evspeed.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.TrackingRepository
import com.evspeed.app.ui.cockpit.CockpitScreen
import com.evspeed.app.ui.detail.TripDetailScreen
import com.evspeed.app.ui.history.HistoryScreen
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.i18n.stringsFor
import com.evspeed.app.ui.service.ServiceScreen
import com.evspeed.app.ui.settings.ChangelogScreen
import com.evspeed.app.ui.settings.SettingsScreen
import com.evspeed.app.ui.theme.EvSpeedTheme
import com.evspeed.app.ui.theme.EvTheme

private object Routes {
    const val COCKPIT = "cockpit"
    const val HISTORY = "history"
    const val SERVICE = "service"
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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppPreferences.init(this)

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
                    EvSpeedRoot()
                }
            }
        }
    }
}

@Composable
private fun EvSpeedRoot() {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(Unit) {
        TrackingRepository.savedTripEvents.collect { savedTripId ->
            navController.navigate(Routes.detail(savedTripId)) {
                launchSingleTop = true
            }
        }
    }

    val tabs = listOf(
        NavTab(Routes.COCKPIT, strings.navCockpit, Icons.Default.Speed),
        NavTab(Routes.HISTORY, strings.navHistory, Icons.AutoMirrored.Filled.List),
        NavTab(Routes.SERVICE, strings.navService, Icons.Default.Build),
        NavTab(Routes.SETTINGS, strings.navSettings, Icons.Default.Settings)
    )
    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        containerColor = palette.background,
        bottomBar = {
            if (showBottomBar) {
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
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(imageVector = tab.icon, contentDescription = tab.label)
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.accent,
                                    selectedTextColor = palette.accent,
                                    indicatorColor = Color.Transparent,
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
        NavHost(
            navController = navController,
            startDestination = Routes.COCKPIT,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.COCKPIT) {
                CockpitScreen()
            }
            composable(Routes.HISTORY) {
                HistoryScreen(
                    onOpenTrip = { tripId ->
                        navController.navigate(Routes.detail(tripId))
                    },
                    onGoToCockpit = {
                        navController.navigate(Routes.COCKPIT) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(Routes.SERVICE) {
                ServiceScreen()
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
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
