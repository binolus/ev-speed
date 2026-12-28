package com.evspeed.app.ui.service

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evspeed.app.data.AppLanguage
import com.evspeed.app.data.ChargingPresetEntity
import com.evspeed.app.tracking.EvRangeMath
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import com.evspeed.app.ui.theme.TabularMetricStyle
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun ChargingAnalyticsCard(
    summary: EvRangeMath.ChargingAnalyticsSummary,
    selectedPeriod: Int,
    onPeriodChange: (Int) -> Unit,
    language: AppLanguage
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.background)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    0 to strings.periodThisMonthLabel,
                    1 to strings.periodAllTimeLabel
                ).forEach { (idx, label) ->
                    val selected = selectedPeriod == idx
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = if (selected) palette.accent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clickable { onPeriodChange(idx) }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.onAccent else palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.totalChargingEnergyLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatDecimal(summary.totalEnergyKwh, 2, language)} kWh",
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = palette.accentText
                    )
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.totalChargingCostLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = Formatters.formatRupiah(summary.totalCostIdr, language),
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = palette.textPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.chargingSessionsLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${summary.sessionCount}x",
                        style = TabularMetricStyle.copy(fontSize = 15.sp),
                        color = palette.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.avgTariffLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = if (summary.totalEnergyKwh > 0.0) {
                            "${Formatters.formatRupiah(summary.avgTariffIdrPerKwh, language)}/kWh"
                        } else {
                            "—"
                        },
                        style = TabularMetricStyle.copy(fontSize = 15.sp),
                        color = palette.textPrimary
                    )
                }
            }

            HorizontalDivider(color = palette.border, thickness = 1.dp)

            val effPct = summary.chargerEfficiencyPct
            if (effPct != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = strings.chargerEfficiencyLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                        val lossText = summary.totalLossKwh?.let { loss ->
                            val absLoss = abs(loss)
                            val sign = if (loss < 0.0) "-" else ""
                            " · ${strings.chargingLossPrefix} $sign${Formatters.formatDecimal(absLoss, 2, language)} kWh"
                        }.orEmpty()
                        Text(
                            text = "${strings.smartPlugSessionsPrefix} ${summary.smartPlugSessionCount} ${strings.chargesShortUnit}$lossText",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                    Text(
                        text = "${Formatters.formatDecimal(effPct, 1, language)}%",
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = when {
                            effPct > 100.0 -> palette.warning
                            effPct >= 82.0 -> palette.success
                            effPct >= 70.0 -> palette.warning
                            else -> palette.dangerText
                        }
                    )
                }
            } else {
                Text(
                    text = strings.smartPlugHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun BatteryHealthCard(
    chemistry: String,
    efc: Double,
    ratedCycles: Int,
    estSohPct: Double,
    language: AppLanguage
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val progress = (estSohPct / 100.0).toFloat().coerceIn(0f, 1f)
    val sohColor = when {
        estSohPct >= 90.0 -> palette.success
        estSohPct >= 80.0 -> palette.accentText
        else -> palette.warning
    }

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
                    text = strings.batteryHealthTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = palette.background,
                    border = BorderStroke(1.dp, palette.border)
                ) {
                    Text(
                        text = chemistry,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accentText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = strings.efcCyclesLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatDecimal(efc, 1, language)} / $ratedCycles",
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = palette.textPrimary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.estSohLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                    Text(
                        text = "${Formatters.formatDecimal(estSohPct, 1, language)}%",
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = sohColor
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(palette.border)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(sohColor)
                )
            }

            val cycleUnit = if (language == AppLanguage.EN) "cycles" else "siklus"
            Text(
                text = "${strings.sohNotePrefix} $ratedCycles $cycleUnit",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
internal fun ChargeTimeCalculatorCard(
    bikeId: Long,
    initialSocPct: Int,
    capacityWh: Double,
    savedChargerWattage: Int,
    tariffIdrPerKwh: Int,
    efficiencyFraction: Double,
    isMeasuredEfficiency: Boolean,
    language: AppLanguage,
    onSaveChargerWattage: (Int) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var currentSoc by rememberSaveable(bikeId, initialSocPct) { mutableIntStateOf(initialSocPct.coerceIn(0, 99)) }
    var targetSoc by rememberSaveable(bikeId) { mutableIntStateOf(100) }
    var wattText by rememberSaveable(bikeId) {
        mutableStateOf(if (savedChargerWattage > 0) savedChargerWattage.toString() else "")
    }
    var hasEditedWatt by rememberSaveable(bikeId) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(bikeId, savedChargerWattage) {
        if (!hasEditedWatt && savedChargerWattage > 0) {
            wattText = savedChargerWattage.toString()
        }
    }

    val effectiveWatt = wattText.toIntOrNull()?.takeIf { it in 50..22_000 } ?: 0
    val wattError = wattText.isNotBlank() && effectiveWatt == 0
    val wattDirty = effectiveWatt > 0 && effectiveWatt != savedChargerWattage
    val estimate = remember(currentSoc, targetSoc, capacityWh, effectiveWatt, tariffIdrPerKwh, efficiencyFraction) {
        EvRangeMath.estimateChargeTime(
            currentSocPct = currentSoc,
            targetSocPct = targetSoc,
            capacityWh = capacityWh,
            chargerWattage = effectiveWatt,
            tariffIdrPerKwh = tariffIdrPerKwh,
            efficiencyFraction = efficiencyFraction
        )
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.chargeTimeTitle,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.currentSocLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { currentSoc = (currentSoc - 1).coerceAtLeast(0) },
                        enabled = currentSoc > 0,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "-1%",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "$currentSoc%",
                        style = TabularMetricStyle.copy(fontSize = 18.sp),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(52.dp)
                    )
                    OutlinedButton(
                        onClick = { currentSoc = (currentSoc + 1).coerceAtMost(99) },
                        enabled = currentSoc < 99,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "+1%",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.targetSocLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                listOf(80, 90, 100).forEach { target ->
                    val selected = targetSoc == target
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (selected) palette.accent else palette.background,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.border),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clickable { targetSoc = target }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                text = "$target%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = if (selected) palette.onAccent else palette.textPrimary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = wattText,
                    onValueChange = {
                        wattText = it.filter { ch -> ch.isDigit() }.take(5)
                        hasEditedWatt = true
                    },
                    label = { Text(strings.chargerWattageLabel) },
                    isError = wattError,
                    supportingText = if (wattError) ({ Text("50–22000 W") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.weight(1f)
                )
                if (wattDirty) {
                    TextButton(
                        onClick = {
                            hasEditedWatt = false
                            onSaveChargerWattage(effectiveWatt)
                        },
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(strings.saveAction, color = palette.accentText)
                    }
                }
            }

            if (effectiveWatt <= 0) {
                Text(
                    text = strings.chargerWattageMissingHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            } else {
                val hours = estimate.durationMinutes / 60
                val mins = estimate.durationMinutes % 60
                val durLabel = when {
                    estimate.durationMinutes <= 0 -> "—"
                    hours > 0 && mins > 0 -> if (language == AppLanguage.EN) "${hours}h ${mins}m" else "${hours}j ${mins}m"
                    hours > 0 -> if (language == AppLanguage.EN) "${hours}h" else "${hours}j"
                    else -> Formatters.formatDurationMinutes(mins, language)
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.estDurationLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        Text(
                            text = durLabel,
                            style = TabularMetricStyle.copy(fontSize = 18.sp),
                            color = palette.accentText
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(strings.estWallKwhLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        Text(
                            text = "${Formatters.formatDecimal(estimate.estimatedWallKwh, 2, language)} kWh",
                            style = TabularMetricStyle.copy(fontSize = 16.sp),
                            color = palette.textPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f)) {
                        Text(strings.estCostLabel, style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                        Text(
                            text = Formatters.formatRupiah(estimate.estimatedCostIdr, language),
                            style = TabularMetricStyle.copy(fontSize = 16.sp),
                            color = palette.textPrimary
                        )
                    }
                }

                val effPctDisplay = (efficiencyFraction * 100.0).roundToInt()
                val sourceHint = if (isMeasuredEfficiency) "smart plug" else if (language == AppLanguage.EN) "default" else "bawaan"
                Text(
                    text = "${strings.efficiencyBasisPrefix} ~$effPctDisplay% ($sourceHint)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
internal fun ManageChargingPresetsDialog(
    presets: List<ChargingPresetEntity>,
    defaultPlnTariff: Int,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSavePreset: (ChargingPresetEntity) -> Unit,
    onDeletePreset: (Long) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var editingPreset by remember { mutableStateOf<ChargingPresetEntity?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<ChargingPresetEntity?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.chargingPresetsLabel) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = strings.customTariffHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                if (presets.isEmpty()) {
                    Text(
                        text = strings.presetEmptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                } else {
                    presets.forEach { preset ->
                        val resolved = preset.resolveTariff(defaultPlnTariff)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = palette.background,
                            border = BorderStroke(1.dp, palette.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                    val sub = buildList {
                                        add("${Formatters.formatRupiah(resolved.toLong(), language)}/kWh")
                                        if (preset.usesDefaultTariff) add(strings.usesDefaultPlnBadge)
                                        if (preset.locationLabel.isNotBlank()) add(preset.locationLabel)
                                    }.joinToString(" · ")
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = palette.textSecondary
                                    )
                                }
                                IconButton(onClick = { editingPreset = preset }, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = strings.editPresetTitle,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(onClick = { presetToDelete = preset }, modifier = Modifier.size(44.dp)) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = strings.deleteAction,
                                        tint = palette.dangerText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { creatingNew = true },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = palette.accentText,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.addPresetTitle, color = palette.accentText)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeAction)
            }
        }
    )

    if (creatingNew) {
        PresetEditorDialog(
            title = strings.addPresetTitle,
            initial = null,
            defaultPlnTariff = defaultPlnTariff,
            nextSortOrder = (presets.maxOfOrNull { it.sortOrder } ?: -1) + 1,
            onDismiss = { creatingNew = false },
            onSave = {
                creatingNew = false
                onSavePreset(it)
            }
        )
    }

    editingPreset?.let { preset ->
        PresetEditorDialog(
            title = strings.editPresetTitle,
            initial = preset,
            defaultPlnTariff = defaultPlnTariff,
            nextSortOrder = preset.sortOrder,
            onDismiss = { editingPreset = null },
            onSave = {
                editingPreset = null
                onSavePreset(it)
            }
        )
    }

    presetToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            shape = RoundedCornerShape(4.dp),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(strings.deletePresetTitle) },
            text = { Text("${target.label}\n\n${strings.deletePresetBody}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        presetToDelete = null
                        onDeletePreset(target.id)
                    }
                ) {
                    Text(strings.deleteAction, color = palette.dangerText)
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToDelete = null }) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

@Composable
private fun PresetEditorDialog(
    title: String,
    initial: ChargingPresetEntity?,
    defaultPlnTariff: Int,
    nextSortOrder: Int,
    onDismiss: () -> Unit,
    onSave: (ChargingPresetEntity) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    var label by remember(initial?.id) { mutableStateOf(initial?.label.orEmpty()) }
    var usesDefault by remember(initial?.id) { mutableStateOf(initial?.usesDefaultTariff ?: false) }
    var tariffText by remember(initial?.id) {
        mutableStateOf((initial?.tariffIdrPerKwh ?: defaultPlnTariff).toString())
    }
    var locationLabel by remember(initial?.id) { mutableStateOf(initial?.locationLabel.orEmpty()) }

    val parsedTariff = if (usesDefault) defaultPlnTariff else tariffText.toIntOrNull()
    val tariffError = !usesDefault && tariffText.isNotBlank() && (parsedTariff == null || parsedTariff < 0)
    val canSave = label.trim().isNotEmpty() && !tariffError

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(strings.presetNameLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { usesDefault = !usesDefault },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = usesDefault, onCheckedChange = { usesDefault = it })
                    Text(
                        text = strings.presetUsesDefaultPlnLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary
                    )
                }
                if (!usesDefault) {
                    OutlinedTextField(
                        value = tariffText,
                        onValueChange = { tariffText = it.filter { ch -> ch.isDigit() }.take(7) },
                        label = { Text(strings.tariffField) },
                        isError = tariffError,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = locationLabel,
                    onValueChange = { locationLabel = it },
                    label = { Text(strings.chargingLocationLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val savedTariff = if (usesDefault) {
                        defaultPlnTariff.coerceAtLeast(0)
                    } else {
                        if (tariffText.isBlank()) 0 else parsedTariff!!.coerceAtLeast(0)
                    }
                    onSave(
                        ChargingPresetEntity(
                            id = initial?.id ?: 0L,
                            label = label.trim(),
                            tariffIdrPerKwh = savedTariff,
                            usesDefaultTariff = usesDefault,
                            locationLabel = locationLabel.trim(),
                            sortOrder = initial?.sortOrder ?: nextSortOrder
                        )
                    )
                }
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction)
            }
        }
    )
}
