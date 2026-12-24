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
import kotlin.math.roundToInt

/**
 * Native Android Auto / AARE screen to confirm or adjust starting battery SOC (%) per 1%
 * before starting route recording, mirroring the phone app's StartTripSocDialog.
 */
class EvSpeedCarStartSocScreen(
    carContext: CarContext,
    initialSocPct: Int,
    private val avgWhPerKm: Double,
    private val batteryCapacityWh: Double,
    private val onStartWithSoc: (Int?) -> Unit
) : Screen(carContext) {

    private var socPct: Int = initialSocPct.coerceIn(0, 100)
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
        return buildStartSocTemplate(
            socPct = socPct,
            avgWhPerKm = avgWhPerKm,
            batteryCapacityWh = batteryCapacityWh,
            isEnglish = isEnglish,
            minusIcon = minusIcon,
            plusIcon = plusIcon,
            onDecrement = {
                if (socPct > 0) {
                    socPct = (socPct - 1).coerceIn(0, 100)
                    invalidate()
                }
            },
            onIncrement = {
                if (socPct < 100) {
                    socPct = (socPct + 1).coerceIn(0, 100)
                    invalidate()
                }
            },
            onConfirm = {
                onStartWithSoc(socPct)
                screenManager.pop()
            },
            onSkip = {
                onStartWithSoc(null)
                screenManager.pop()
            }
        )
    }

    companion object {
        internal fun buildStartSocTemplate(
            socPct: Int,
            avgWhPerKm: Double,
            batteryCapacityWh: Double,
            isEnglish: Boolean,
            minusIcon: CarIcon,
            plusIcon: CarIcon,
            onDecrement: () -> Unit,
            onIncrement: () -> Unit,
            onConfirm: () -> Unit,
            onSkip: () -> Unit
        ): PaneTemplate {
            val estRangeKm = EvRangeMath.estimateRemainingRangeKm(
                currentSocPct = socPct,
                whPerKm = avgWhPerKm,
                capacityWh = batteryCapacityWh
            ).roundToInt()

            val title = if (isEnglish) "Current Battery Level?" else "Baterai Saat Ini?"
            val rangePrefix = if (isEnglish) "Est. Range" else "Est. Jarak"
            val startLabel = if (isEnglish) "Start ($socPct%)" else "Mulai ($socPct%)"
            val skipLabel = if (isEnglish) "Skip" else "Lewati"

            val pane = Pane.Builder()
                .addRow(
                    Row.Builder()
                        .setTitle("$socPct%")
                        .addText("$rangePrefix ~$estRangeKm km · ${avgWhPerKm.roundToInt()} Wh/km")
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle(startLabel)
                        .setFlags(Action.FLAG_PRIMARY)
                        .setOnClickListener(onConfirm)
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
