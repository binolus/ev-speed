package com.evspeed.app.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * Android Auto & AARE (prototux/AARE) CarAppService exposing the live EV Speed Cockpit
 * on motorcycle head-unit displays using NavigationTemplate + SurfaceCallback Canvas rendering.
 */
class EvSpeedCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return EvSpeedCarSession()
    }
}

class EvSpeedCarSession : Session() {
    private var cockpitScreen: EvSpeedCarCockpitScreen? = null

    override fun onCreateScreen(intent: Intent): Screen {
        return EvSpeedCarCockpitScreen(carContext).also { cockpitScreen = it }
    }

    override fun onCarConfigurationChanged(newConfiguration: Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
        val nightMode = newConfiguration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        val isHostDark = when (nightMode) {
            Configuration.UI_MODE_NIGHT_YES -> true
            Configuration.UI_MODE_NIGHT_NO -> false
            else -> carContext.isDarkMode
        }
        cockpitScreen?.onHostDarkModeChanged(isHostDark)
    }
}
