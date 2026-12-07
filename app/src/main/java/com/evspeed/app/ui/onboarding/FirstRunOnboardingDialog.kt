package com.evspeed.app.ui.onboarding

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.evspeed.app.data.AppDatabase
import com.evspeed.app.data.AppPreferences
import com.evspeed.app.data.BikeEntity
import com.evspeed.app.media.AvatarCropDialog
import com.evspeed.app.media.AvatarStorage
import com.evspeed.app.media.LocalAvatarImage
import com.evspeed.app.navigation.NavigationNotificationListener
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FirstRunOnboardingDialog(
    onFinished: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val palette = EvTheme.colors
    val scope = rememberCoroutineScope()
    val db = remember(context) { AppDatabase.getInstance(context) }
    val bikeDao = remember(db) { db.bikeDao() }
    val initSettings = remember { AppPreferences.settings.value }

    var step by remember { mutableIntStateOf(0) }
    var activeBike by remember { mutableStateOf<BikeEntity?>(null) }

    var riderName by remember { mutableStateOf(initSettings.riderName) }
    var riderPhotoPath by remember { mutableStateOf(initSettings.riderPhotoPath) }
    var bikeName by remember { mutableStateOf("") }

    var voltageText by remember { mutableStateOf(initSettings.batteryVoltage.toString()) }
    var ahText by remember { mutableStateOf(initSettings.batteryAh.toString()) }
    var odoText by remember { mutableStateOf(initSettings.baseOdometerKm.toString()) }
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    LaunchedEffect(Unit) {
        val loaded = withContext(Dispatchers.IO) {
            bikeDao.getBikeByIdOnce(initSettings.activeBikeId) ?: bikeDao.getAllBikesOnce().firstOrNull()
        }
        if (loaded != null) {
            activeBike = loaded
            bikeName = loaded.name
            voltageText = loaded.batteryVoltage.toString()
            ahText = loaded.batteryAh.toString()
            odoText = loaded.baseOdometerKm.toString()
        } else {
            bikeName = "Motor EV Utama"
        }
    }

    val riderPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = AvatarStorage.loadPreviewBitmap(
                    context = context,
                    sourceUri = uri
                )
                if (bmp != null) {
                    pendingCropBitmap?.recycle()
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    pendingCropBitmap?.let { bmp ->
        AvatarCropDialog(
            bitmap = bmp,
            onDismiss = {
                pendingCropBitmap = null
                bmp.recycle()
            },
            onConfirm = { zoom, panXRatio, panYRatio ->
                pendingCropBitmap = null
                scope.launch {
                    try {
                        val saved = AvatarStorage.saveCroppedImage(
                            context = context,
                            sourceBitmap = bmp,
                            zoom = zoom,
                            panXRatio = panXRatio,
                            panYRatio = panYRatio,
                            prefix = "rider",
                            previousPath = riderPhotoPath
                        )
                        if (saved != null) {
                            riderPhotoPath = saved
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            }
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    AlertDialog(
        onDismissRequest = { },
        shape = RoundedCornerShape(4.dp),
        containerColor = palette.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.onboardingWelcomeTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = when (step) {
                        0 -> strings.onboardingStep1Title
                        1 -> strings.onboardingStep2Title
                        else -> strings.onboardingStep3Title
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.accent
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    0 -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            LocalAvatarImage(
                                photoPath = riderPhotoPath,
                                fallbackText = riderName,
                                size = 56.dp,
                                backgroundColor = palette.accent,
                                textColor = Color.White
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { riderPhotoLauncher.launch("image/*") },
                                    shape = RoundedCornerShape(4.dp)
                                ) {
                                    Text(strings.pickPhotoAction)
                                }
                                if (!riderPhotoPath.isNullOrBlank()) {
                                    IconButton(
                                        onClick = {
                                            AvatarStorage.deletePhoto(riderPhotoPath)
                                            riderPhotoPath = null
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = strings.removePhotoAction,
                                            tint = palette.danger
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = riderName,
                            onValueChange = { riderName = it },
                            label = { Text(strings.riderNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        HorizontalDivider(color = palette.border)

                        OutlinedTextField(
                            value = bikeName,
                            onValueChange = { bikeName = it },
                            label = { Text(strings.bikeNameLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    1 -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = voltageText,
                                onValueChange = { voltageText = it },
                                label = { Text(strings.batteryVoltageLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = ahText,
                                onValueChange = { ahText = it },
                                label = { Text(strings.batteryAhLabel) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = odoText,
                            onValueChange = { odoText = it },
                            label = { Text(strings.baseOdoField) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> {
                        Text(
                            text = strings.permissionBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = {
                                locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (locationGranted) palette.border else palette.accent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (locationGranted) strings.installedBadge else strings.grantLocationCta
                            )
                        }

                        HorizontalDivider(color = palette.border)

                        Text(
                            text = strings.gmapsHudBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        val listenerReady = NavigationNotificationListener.isEnabled(context)
                        OutlinedButton(
                            onClick = { NavigationNotificationListener.openSettings(context) },
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp)
                        ) {
                            Text(
                                text = if (listenerReady) strings.gmapsPermissionGranted
                                else strings.grantNotificationAccess,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (step < 2) {
                Button(
                    onClick = { step += 1 },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    )
                ) {
                    Text(strings.onboardingNextCta)
                }
            } else {
                Button(
                    onClick = {
                        scope.launch {
                            val cleanRider = riderName.trim().ifEmpty { "Rider EV" }
                            val cleanBike = bikeName.trim().ifEmpty { "Motor EV Utama" }
                            val v = voltageText.replace(',', '.').toDoubleOrNull()?.coerceIn(12.0, 200.0) ?: 72.0
                            val ah = ahText.replace(',', '.').toDoubleOrNull()?.coerceIn(1.0, 500.0) ?: 48.0
                            val whKm = activeBike?.avgWhPerKm ?: initSettings.avgWhPerKm.takeIf { it in 5.0..120.0 } ?: 24.0
                            val odo = odoText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

                            AppPreferences.setRiderName(cleanRider)
                            AppPreferences.setRiderPhotoPath(riderPhotoPath)
                            AppPreferences.setBatterySpec(v, ah)
                            AppPreferences.setAvgWhPerKm(whKm)
                            AppPreferences.setBaseOdometerKm(odo)
                            AppPreferences.setOnboardingCompleted(true)

                            withContext(Dispatchers.IO) {
                                val current = activeBike ?: bikeDao.getBikeByIdOnce(initSettings.activeBikeId)
                                if (current != null) {
                                    bikeDao.updateBike(
                                        current.copy(
                                            name = cleanBike,
                                            batteryVoltage = v,
                                            batteryAh = ah,
                                            avgWhPerKm = whKm,
                                            baseOdometerKm = odo
                                        )
                                    )
                                }
                            }
                            onFinished()
                        }
                    },
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    )
                ) {
                    Text(strings.onboardingFinishCta)
                }
            }
        },
        dismissButton = {
            if (step > 0) {
                TextButton(onClick = { step -= 1 }) {
                    Text(strings.onboardingBackCta, color = palette.textSecondary)
                }
            } else {
                Spacer(Modifier.height(1.dp).width(1.dp))
            }
        }
    )
}
