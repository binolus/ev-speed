package com.evspeed.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dialog terpadu pasca-trip untuk menyinkronkan total odometer panel motor,
 * baterai akhir aktual (%), dan kalibrasi otomatis konsumsi Wh/km sekaligus.
 */
@Composable
fun PostTripSyncDialog(
    currentTotalOdoKm: Double,
    recordedGpsKm: Double,
    startSocPct: Int?,
    initialEndSocPct: Int,
    tripDistanceKm: Double,
    capacityWh: Double,
    currentBaselineWhKm: Double,
    defaultAutoCalibrate: Boolean,
    onDismiss: () -> Unit,
    onSave: (newBaseOdoKm: Double, newEndSocPct: Int, newBaselineWhKm: Double?) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    var odoInput by remember(currentTotalOdoKm) {
        mutableStateOf(Formatters.formatOdometerKm(currentTotalOdoKm))
    }
    val maxSocFloat = (startSocPct ?: 100).coerceIn(1, 100).toFloat()
    var endSocFloat by remember(startSocPct, initialEndSocPct) {
        mutableFloatStateOf(initialEndSocPct.coerceIn(0, maxSocFloat.toInt()).toFloat())
    }
    var applyCalibration by remember(defaultAutoCalibrate) {
        mutableStateOf(defaultAutoCalibrate)
    }

    val endSocInt = endSocFloat.roundToInt().coerceIn(0, maxSocFloat.toInt())
    val actualWhKm = if (startSocPct != null && tripDistanceKm >= 1.0) {
        EvRangeMath.calculateActualWhPerKm(
            distanceKm = tripDistanceKm,
            startSocPct = startSocPct,
            endSocPct = endSocInt,
            capacityWh = capacityWh
        )
    } else {
        null
    }
    val enteredTotalParsed = Formatters.parseFlexibleDouble(odoInput)
    val odoInvalid = odoInput.isNotBlank() && enteredTotalParsed == null

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.postTripSyncTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.postTripSyncBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )

                OutlinedTextField(
                    value = odoInput,
                    onValueChange = { odoInput = it },
                    label = { Text(strings.baseOdoField) },
                    isError = odoInvalid,
                    supportingText = if (odoInvalid) ({ Text(strings.invalidNumberError) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.actualEndSocLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        val socSummary = if (startSocPct != null) {
                            "$startSocPct% → $endSocInt%"
                        } else {
                            "$endSocInt%"
                        }
                        Text(
                            text = socSummary,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.accentText
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { endSocFloat = (endSocInt - 1).coerceIn(0, maxSocFloat.toInt()).toFloat() },
                            enabled = endSocInt > 0,
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Text("-")
                        }
                        Slider(
                            value = endSocFloat,
                            onValueChange = { endSocFloat = it },
                            valueRange = 0f..maxSocFloat,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.border
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { endSocFloat = (endSocInt + 1).coerceIn(0, maxSocFloat.toInt()).toFloat() },
                            enabled = endSocInt < maxSocFloat.toInt(),
                            shape = RoundedCornerShape(4.dp),
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Text("+")
                        }
                    }
                }

                if (startSocPct != null && tripDistanceKm >= 1.0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = palette.background,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = actualWhKm != null) {
                                applyCalibration = !applyCalibration
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.applyAutoCalibrateLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                                val blendedPreview = actualWhKm?.let {
                                    EvRangeMath.blendWhPerKmBaseline(
                                        currentBaselineWhKm = currentBaselineWhKm,
                                        tripActualWhKm = it,
                                        tripDistanceKm = tripDistanceKm
                                    )
                                }
                                if (actualWhKm != null && blendedPreview != null) {
                                    Text(
                                        text = "${strings.calibrateWhKmPromptPrefix} ${String.format(Locale.US, "%.1f", actualWhKm)} Wh/km",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                    Text(
                                        text = "${strings.baselinePrefix} ${String.format(Locale.US, "%.1f", currentBaselineWhKm)} → ${String.format(Locale.US, "%.1f", blendedPreview)} Wh/km",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.accentText
                                    )
                                } else {
                                    Text(
                                        text = "${strings.baselinePrefix} ${String.format(Locale.US, "%.1f", currentBaselineWhKm)} Wh/km",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                            }
                            if (actualWhKm != null) {
                                Checkbox(
                                    checked = applyCalibration,
                                    onCheckedChange = { applyCalibration = it },
                                    colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !odoInvalid,
                onClick = {
                    val enteredTotal = enteredTotalParsed ?: currentTotalOdoKm.coerceAtLeast(0.0)
                    val newBaseOdo = EvRangeMath.computeBaseOdometerFromTotal(
                        enteredTotalKm = enteredTotal,
                        recordedGpsKm = recordedGpsKm
                    )
                    val blendedWhKm = if (applyCalibration && actualWhKm != null) {
                        EvRangeMath.blendWhPerKmBaseline(
                            currentBaselineWhKm = currentBaselineWhKm,
                            tripActualWhKm = actualWhKm,
                            tripDistanceKm = tripDistanceKm
                        )
                    } else {
                        null
                    }
                    onSave(newBaseOdo, endSocInt, blendedWhKm)
                }
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textPrimary)
            }
        }
    )
}
