package com.evspeed.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.evspeed.app.ui.theme.EvTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object AvatarStorage {

    private const val AVATAR_DIR = "avatars"
    private const val MAX_DIM_PX = 512

    suspend fun savePickedImage(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        previousPath: String?
    ): String? {
        return withContext(Dispatchers.IO) {
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext null
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            val scaled = scaleDownIfNeeded(decoded, MAX_DIM_PX)

            val dir = File(context.filesDir, AVATAR_DIR).apply { mkdirs() }
            val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { stream ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, stream)
                stream.flush()
            }
            if (scaled !== decoded) decoded.recycle()
            scaled.recycle()

            if (!previousPath.isNullOrBlank() && previousPath != outFile.absolutePath) {
                runCatching { File(previousPath).delete() }
            }
            outFile.absolutePath
        }
    }

    fun deletePhoto(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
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
    val bitmapState = produceState<ImageBitmap?>(initialValue = null, key1 = photoPath) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(photoPath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
                }.getOrNull()
            }
        }
    }

    val shape = RoundedCornerShape(4)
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
