package com.listok.app.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Показывает фотографию растения из файла во внутреннем хранилище. */
@Composable
fun LocalPhoto(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { decodeScaled(path) }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

private fun decodeScaled(path: String): ImageBitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return null

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 1080) sample *= 2

        val bitmap = BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply { inSampleSize = sample },
        ) ?: return null
        bitmap.asImageBitmap()
    }.getOrNull()
}

/** Копирует выбранное фото в хранилище приложения, уменьшает и разворачивает по EXIF. */
suspend fun importPlantPhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return@runCatching null

        persistPhoto(context, orient(bitmap, orientation))
    }.getOrNull()
}

/** То же самое для снимка с камеры, сохранённого во временный файл. */
suspend fun importPlantPhoto(context: Context, source: File): String? = withContext(Dispatchers.IO) {
    runCatching {
        val orientation = runCatching {
            ExifInterface(source.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bitmap = BitmapFactory.decodeFile(source.absolutePath)
            ?: return@runCatching null

        persistPhoto(context, orient(bitmap, orientation))
    }.getOrNull()
}

private fun persistPhoto(context: Context, bitmap: Bitmap): String {
    val scaled = downscale(bitmap, 1200)
    val dir = File(context.filesDir, "plants").apply { mkdirs() }
    val file = File(dir, "plant_${System.currentTimeMillis()}.jpg")
    file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    if (scaled !== bitmap) scaled.recycle()
    return file.absolutePath
}

/** Сохраняет встроенную демо-фотографию во внутреннее хранилище при первом запуске. */
suspend fun saveDemoPhoto(
    context: Context,
    @DrawableRes resId: Int,
    name: String,
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bitmap = BitmapFactory.decodeResource(context.resources, resId)
            ?: return@runCatching null
        val scaled = downscale(bitmap, 1200)
        val dir = File(context.filesDir, "plants").apply { mkdirs() }
        val file = File(dir, "demo_$name.jpg")
        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        if (scaled !== bitmap) scaled.recycle()
        file.absolutePath
    }.getOrNull()
}

private fun downscale(bitmap: Bitmap, maxSide: Int): Bitmap {
    val longest = maxOf(bitmap.width, bitmap.height)
    if (longest <= maxSide) return bitmap
    val ratio = maxSide.toFloat() / longest
    return Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1),
        true,
    )
}

private fun orient(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
