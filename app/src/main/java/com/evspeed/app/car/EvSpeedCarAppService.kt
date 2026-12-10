package com.evspeed.app.car

import android.content.Intent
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
    override fun onCreateScreen(intent: Intent): Screen {
        return EvSpeedCarCockpitScreen(carContext)
    }
}
