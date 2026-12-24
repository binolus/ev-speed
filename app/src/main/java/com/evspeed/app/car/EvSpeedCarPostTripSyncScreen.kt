package com.evspeed.app.car

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.graphics.drawable.IconCompat
import com.evspeed.app.R
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.ui.Formatters
import java.util.Locale

/**
 * Native Android Auto / AARE screen shown after stopping a trip to confirm actual ending SOC (%)
 * and apply distance-weighted Wh/km baseline calibration without needing to touch the phone.
 */
class EvSpeedCarPostTripSyncScreen(
    carContext: CarContext,
    private val startSocPct: Int?,
    initialEndSocPct: Int,
    private val tripDistanceKm: Double,
    private val totalOdometerKm: Double,
    private val capacityWh: Double,
    private val currentBaselineWhKm: Double,
    private val autoCalibrateEnabled: Boolean,
    private val onSave: (endSocPct: Int, newBaselineWhKm: Double?) -> Unit
) : Screen(carContext) {

    private val maxSoc: Int = (startSocPct ?: 100).coerceIn(1, 100)
    private var endSocPct: Int = initialEndSocPct.coerceIn(0, maxSoc)
    private val minusIcon: CarIcon by lazy {
        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_minus))
            .setTint(CarColor.DEFAULT)
            .build()
    }
    private val plusIcon: CarIcon by lazy {
        CarIcon.Builder(IconCompat.createWithResource(carContext, R.drawable.ic_car_plus))
            .setTint(CarColor.DEFAULT)
            .build()
    }

    override fun onGetTemplate(): Template {
        val isEnglish = AppPreferences.settings.value.language == AppLanguage.EN

        val actualWhKm = if (autoCalibrateEnabled && startSocPct != null && tripDistanceKm >= 1.0) {
            EvRangeMath.calculateActualWhPerKm(
                distanceKm = tripDistanceKm,
                startSocPct = startSocPct,
                endSocPct = endSocPct,
                capacityWh = capacityWh
            )
        } else {
            null
        }
        val blendedWhKm = actualWhKm?.let {
            EvRangeMath.blendWhPerKmBaseline(
                currentBaselineWhKm = currentBaselineWhKm,
                tripActualWhKm = it,
                tripDistanceKm = tripDistanceKm
            )
        }

        return buildPostTripTemplate(
            startSocPct = startSocPct,
            endSocPct = endSocPct,
            tripDistanceKm = tripDistanceKm,
            totalOdometerKm = totalOdometerKm,
            currentBaselineWhKm = currentBaselineWhKm,
            blendedWhKm = blendedWhKm,
            isEnglish = isEnglish,
            minusIcon = minusIcon,
            plusIcon = plusIcon,
            onDecrement = {
                if (endSocPct > 0) {
                    endSocPct = (endSocPct - 1).coerceIn(0, maxSoc)
                    invalidate()
                }
            },
            onIncrement = {
                if (endSocPct < maxSoc) {
                    endSocPct = (endSocPct + 1).coerceIn(0, maxSoc)
                    invalidate()
                }
            },
            onSave = {
                onSave(endSocPct, blendedWhKm)
                screenManager.pop()
            },
            onSkip = {
                screenManager.pop()
            }
        )
    }

    companion object {
        internal fun buildPostTripTemplate(
            startSocPct: Int?,
            endSocPct: Int,
            tripDistanceKm: Double,
            totalOdometerKm: Double,
            currentBaselineWhKm: Double,
            blendedWhKm: Double?,
            isEnglish: Boolean,
            minusIcon: CarIcon,
            plusIcon: CarIcon,
            onDecrement: () -> Unit,
            onIncrement: () -> Unit,
            onSave: () -> Unit,
            onSkip: () -> Unit
        ): PaneTemplate {
            val title = if (isEnglish) "Post-Trip Sync" else "Sync Pasca-Trip"
            val socTitle = if (startSocPct != null) {
                "$startSocPct% → $endSocPct%"
            } else {
                "$endSocPct%"
            }
            val distText = "${Formatters.formatDistanceKm(tripDistanceKm * 1000.0)} km · Odo ${Formatters.formatOdometerKm(totalOdometerKm)} km"
            val baselineTitle = if (blendedWhKm != null) {
                "Wh/km: ${String.format(Locale.US, "%.1f", currentBaselineWhKm)} → ${String.format(Locale.US, "%.1f", blendedWhKm)}"
            } else {
                "Baseline: ${String.format(Locale.US, "%.1f", currentBaselineWhKm)} Wh/km"
            }
            val saveLabel = if (isEnglish) "Save" else "Simpan"
            val skipLabel = if (isEnglish) "Skip" else "Lewati"

            val pane = Pane.Builder()
                .addRow(
                    Row.Builder()
                        .setTitle(socTitle)
                        .addText(distText)
                        .build()
                )
                .addRow(
                    Row.Builder()
                        .setTitle(baselineTitle)
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle(saveLabel)
                        .setFlags(Action.FLAG_PRIMARY)
                        .setOnClickListener(onSave)
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle(skipLabel)
                        .setOnClickListener(onSkip)
                        .build()
                )
                .build()

            val actionStrip = ActionStrip.Builder()
                .addAction(
                    Action.Builder()
                        .setIcon(minusIcon)
                        .setOnClickListener(onDecrement)
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setIcon(plusIcon)
                        .setOnClickListener(onIncrement)
                        .build()
                )
                .build()

            return PaneTemplate.Builder(pane)
                .setTitle(title)
                .setHeaderAction(Action.BACK)
                .setActionStrip(actionStrip)
                .build()
        }
    }
}
