package com.evspeed.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evspeed.app.ui.i18n.LocalAppStrings
import com.evspeed.app.ui.theme.EvTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Dialog crop foto profil berbentuk lingkaran dengan drag dan zoom.
 */
@Composable
fun AvatarCropDialog(
    bitmap: Bitmap,
    onDismiss: () -> Unit,
    onConfirm: (zoom: Float, panXRatio: Float, panYRatio: Float) -> Unit
) {
    val palette = EvTheme.colors
    val strings = LocalAppStrings.current
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    var zoom by remember(bitmap) { mutableFloatStateOf(1f) }
    var offsetX by remember(bitmap) { mutableFloatStateOf(0f) }
    var offsetY by remember(bitmap) { mutableFloatStateOf(0f) }
    var cropBoxPx by remember { mutableFloatStateOf(0f) }
    val overlayPath = remember { Path() }

    fun clampOffsets(rawX: Float, rawY: Float, currentZoom: Float, boxPx: Float): Pair<Float, Float> {
        if (boxPx <= 0f || bitmap.width <= 0 || bitmap.height <= 0) return 0f to 0f
        val baseScale = maxOf(boxPx / bitmap.width.toFloat(), boxPx / bitmap.height.toFloat())
        val dispW = bitmap.width * baseScale * currentZoom
        val dispH = bitmap.height * baseScale * currentZoom
        val maxPanX = ((dispW - boxPx) / 2f).coerceAtLeast(0f)
        val maxPanY = ((dispH - boxPx) / 2f).coerceAtLeast(0f)
        return rawX.coerceIn(-maxPanX, maxPanX) to rawY.coerceIn(-maxPanY, maxPanY)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = {
            Text(
                text = strings.pickPhotoAction,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.background)
                        .onSizeChanged { cropBoxPx = it.width.toFloat() }
                        .pointerInput(bitmap) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 3f)
                                val (clampedX, clampedY) = clampOffsets(
                                    offsetX + pan.x,
                                    offsetY + pan.y,
                                    nextZoom,
                                    cropBoxPx
                                )
                                zoom = nextZoom
                                offsetX = clampedX
                                offsetY = clampedY
                            }
                        }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                    ) {
                        val boxW = size.width
                        val boxH = size.height
                        val baseScale = maxOf(
                            boxW / bitmap.width.toFloat(),
                            boxH / bitmap.height.toFloat()
                        )
                        val totalScale = baseScale * zoom
                        val dispW = bitmap.width * totalScale
                        val dispH = bitmap.height * totalScale
                        val dstX = ((boxW - dispW) / 2f + offsetX).roundToInt()
                        val dstY = ((boxH - dispH) / 2f + offsetY).roundToInt()

                        drawImage(
                            image = imageBitmap,
                            dstOffset = IntOffset(dstX, dstY),
                            dstSize = IntSize(
                                dispW.roundToInt().coerceAtLeast(1),
                                dispH.roundToInt().coerceAtLeast(1)
                            )
                        )

                        overlayPath.reset()
                        overlayPath.fillType = PathFillType.EvenOdd
                        overlayPath.addRect(Rect(0f, 0f, boxW, boxH))
                        overlayPath.addOval(Rect(0f, 0f, boxW, boxH))
                        drawPath(
                            path = overlayPath,
                            color = Color.Black.copy(alpha = 0.62f)
                        )
                        drawCircle(
                            color = palette.accent,
                            radius = size.minDimension / 2f - 1.dp.toPx(),
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }

                Slider(
                    value = zoom,
                    onValueChange = { rawZoom ->
                        val nextZoom = rawZoom.coerceIn(1f, 3f)
                        val (clampedX, clampedY) = clampOffsets(offsetX, offsetY, nextZoom, cropBoxPx)
                        zoom = nextZoom
                        offsetX = clampedX
                        offsetY = clampedY
                    },
                    valueRange = 1f..3f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val safeBox = if (cropBoxPx > 0f) cropBoxPx else 1f
                    onConfirm(zoom, offsetX / safeBox, offsetY / safeBox)
                },
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White
                )
            ) {
                Text(strings.saveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelAction, color = palette.textSecondary)
            }
        }
    )
}

object AvatarStorage {

    private const val AVATAR_DIR = "avatars"
    private const val MAX_DIM_PX = 512
    private const val DISPLAY_MAX_DIM_PX = 256
    private val imageCache = LruCache<String, ImageBitmap>(16)

    suspend fun loadPreviewBitmap(
        context: Context,
        sourceUri: Uri,
        maxDim: Int = 1024
    ): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val rotation = runCatching {
                context.contentResolver.openInputStream(sourceUri)?.use { exifStream ->
                    when (ExifInterface(exifStream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val decoded = decodeSampledBitmap(context, sourceUri, maxDim) ?: return@runCatching null

            val oriented = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                val rotated = Bitmap.createBitmap(
                    decoded, 0, 0, decoded.width, decoded.height, matrix, true
                )
                if (rotated !== decoded) decoded.recycle()
                rotated
            } else {
                decoded
            }

            val scaled = scaleDownIfNeeded(oriented, maxDim)
            if (scaled !== oriented) oriented.recycle()
            scaled
        }.getOrNull()
    }

    suspend fun saveCroppedImage(
        context: Context,
        sourceBitmap: Bitmap,
        zoom: Float,
        panXRatio: Float,
        panYRatio: Float,
        prefix: String,
        previousPath: String?
    ): String? = withContext(Dispatchers.IO) {
        if (sourceBitmap.width <= 0 || sourceBitmap.height <= 0) return@withContext null
        val dir = File(context.filesDir, AVATAR_DIR).apply { if (!exists()) mkdirs() }
        val minSide = minOf(sourceBitmap.width, sourceBitmap.height).toFloat()
        val cropSideF = (minSide / zoom.coerceIn(1f, 3f)).coerceIn(1f, minSide)
        val cx = sourceBitmap.width / 2f - panXRatio * cropSideF
        val cy = sourceBitmap.height / 2f - panYRatio * cropSideF
        val sideInt = cropSideF.toInt().coerceIn(1, minOf(sourceBitmap.width, sourceBitmap.height))
        val leftInt = (cx - sideInt / 2f).toInt().coerceIn(0, (sourceBitmap.width - sideInt).coerceAtLeast(0))
        val topInt = (cy - sideInt / 2f).toInt().coerceIn(0, (sourceBitmap.height - sideInt).coerceAtLeast(0))

        val cropped = Bitmap.createBitmap(
            sourceBitmap, leftInt, topInt, sideInt, sideInt
        )
        val finalBitmap = if (cropped.width != MAX_DIM_PX || cropped.height != MAX_DIM_PX) {
            val resized = Bitmap.createScaledBitmap(cropped, MAX_DIM_PX, MAX_DIM_PX, true)
            if (resized !== cropped && cropped !== sourceBitmap) cropped.recycle()
            resized
        } else {
            cropped
        }

        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val ok = runCatching {
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            true
        }.getOrDefault(false)
        if (finalBitmap !== sourceBitmap) finalBitmap.recycle()

        if (!ok) {
            outFile.delete()
            return@withContext null
        }

        if (!previousPath.isNullOrBlank()) {
            imageCache.remove(previousPath)
            val prevFile = File(previousPath)
            if (prevFile.exists() && prevFile.absolutePath != outFile.absolutePath) {
                runCatching { prevFile.delete() }
            }
        }
        outFile.absolutePath
    }

    fun deletePhoto(path: String?) {
        if (path.isNullOrBlank()) return
        imageCache.remove(path)
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    fun getCachedAvatar(path: String): ImageBitmap? = imageCache.get(path)

    fun loadAvatarForDisplay(path: String): ImageBitmap? {
        imageCache.get(path)?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sampleSize = 1
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW > DISPLAY_MAX_DIM_PX || rawH > DISPLAY_MAX_DIM_PX) {
            val halfW = rawW / 2
            val halfH = rawH / 2
            while (halfW / sampleSize >= DISPLAY_MAX_DIM_PX && halfH / sampleSize >= DISPLAY_MAX_DIM_PX) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap() ?: return null
        imageCache.put(path, decoded)
        return decoded
    }

    private fun decodeSampledBitmap(context: Context, sourceUri: Uri, reqMaxDim: Int): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        var sampleSize = 1
        if (rawW > reqMaxDim || rawH > reqMaxDim) {
            var halfW = rawW / 2
            var halfH = rawH / 2
            while (halfW / sampleSize >= reqMaxDim && halfH / sampleSize >= reqMaxDim) {
                sampleSize *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOpts)
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}

@Composable
fun LocalAvatarImage(
    photoPath: String?,
    fallbackText: String,
    size: Dp,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = EvTheme.colors
    val cached = remember(photoPath) { photoPath?.let { AvatarStorage.getCachedAvatar(it) } }
    val bitmapState = produceState<ImageBitmap?>(initialValue = cached, key1 = photoPath) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            AvatarStorage.getCachedAvatar(photoPath) ?: withContext(Dispatchers.IO) {
                runCatching { AvatarStorage.loadAvatarForDisplay(photoPath) }.getOrNull()
            }
        }
    }

    val shape = CircleShape
    val loaded = bitmapState.value
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = fallbackText,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(width = androidx.compose.ui.unit.Dp.Hairline * 2, color = palette.border, shape = shape)
        )
    } else {
        val initials = fallbackText.trim()
            .split(" ")
            .filter { it.isNotEmpty() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifEmpty { "EV" }
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(backgroundColor)
                .border(width = androidx.compose.ui.unit.Dp.Hairline * 2, color = palette.border, shape = shape)
        ) {
            Text(
                text = initials,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = (size.value * 0.36f).coerceIn(11f, 20f).sp
            )
        }
    }
}
