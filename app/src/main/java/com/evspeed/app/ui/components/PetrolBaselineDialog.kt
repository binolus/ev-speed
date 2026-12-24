package com.evspeed.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.AppSettings
import com.evspeed.app.ui.Formatters
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme

@Composable
fun PetrolBaselineDialog(
    initialKmPerLiter: Double,
    initialPriceIdrPerLiter: Long,
    onDismiss: () -> Unit,
    onSave: (kmPerLiter: Double, priceIdrPerLiter: Long) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val settings by AppPreferences.settings.collectAsStateWithLifecycle()
    var kmLInput by remember(initialKmPerLiter, initialPriceIdrPerLiter) {
        mutableStateOf(Formatters.formatDecimalInput(initialKmPerLiter))
    }
    var priceInput by remember(initialKmPerLiter, initialPriceIdrPerLiter) {
        mutableStateOf(initialPriceIdrPerLiter.toString())
    }

    val parsedKmL = Formatters.parseFlexibleDouble(kmLInput)
    val parsedPrice = priceInput.toLongOrNull()
    val kmLError = parsedKmL == null || parsedKmL !in 5.0..200.0
    val priceError = parsedPrice == null || parsedPrice !in 1_000L..100_000L
    val canSave = !kmLError && !priceError

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(strings.petrolBaselineTitle) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = kmLInput,
                    onValueChange = { kmLInput = it },
                    label = { Text(strings.petrolKmPerLiterLabel) },
                    isError = kmLError,
                    supportingText = if (kmLError) ({ Text("5–200 km/L") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { priceInput = it.filter { ch -> ch.isDigit() }.take(6) },
                    label = { Text(strings.petrolPricePerLiterLabel) },
                    isError = priceError,
                    supportingText = if (priceError) ({ Text("${Formatters.formatRupiah(1_000L, settings.language)}–${Formatters.formatRupiah(100_000L, settings.language)}") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialKmPerLiter != AppSettings.DEFAULT_PETROL_KM_PER_LITER ||
                    initialPriceIdrPerLiter != AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER
                ) {
                    OutlinedButton(
                        onClick = {
                            kmLInput = Formatters.formatDecimalInput(AppSettings.DEFAULT_PETROL_KM_PER_LITER)
                            priceInput = AppSettings.DEFAULT_PETROL_PRICE_IDR_PER_LITER.toString()
                        },
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                    ) {
                        Text(strings.resetAction, color = palette.accentText)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = { onSave(parsedKmL!!, parsedPrice!!) }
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
