package com.alice.toast

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.abs
import kotlin.math.min

internal enum class PreviewBackdropMode(val prefValue: String, val label: String) {
    SYSTEM("system", "系统壁纸"),
    CUSTOM("custom", "相册壁纸"),
    PRESET("preset", "默认深蓝"),
    LIGHT("light", "浅雾白");

    companion object {
        fun fromPref(raw: String?): PreviewBackdropMode =
            entries.firstOrNull { it.prefValue == raw } ?: SYSTEM
    }
}

/** Zero-permission preview wallpaper helper: system wallpaper colors + user-picked local image. */
internal object PreviewWallpaper {
    private const val MAX_EDGE = 1440
    private const val FILE_NAME = "preview-wallpaper.jpg"

    fun customFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun importFromUri(context: Context, uri: Uri): Bitmap? {
        val decoded = try {
            if (Build.VERSION.SDK_INT >= 28) decodeModern(context, uri) else decodeLegacy(context, uri)
        } catch (_: Exception) {
            return null
        } ?: return null
        val target = customFile(context)
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        var ok = false
        try {
            FileOutputStream(tmp).use { out ->
                if (!decoded.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw IOException("encode failed")
            }
            if (target.exists()) target.delete()
            ok = tmp.renameTo(target)
            if (!ok) {
                tmp.copyTo(target, overwrite = true)
                ok = true
            }
        } catch (_: Exception) {
            decoded.recycle()
            return null
        } finally {
            if (tmp.exists()) tmp.delete()
        }
        return if (ok) decoded else null
    }

    fun loadCustom(context: Context): Bitmap? {
        val file = customFile(context)
        if (!file.isFile || file.length() <= 0L) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCustom(context: Context) {
        try {
            customFile(context).delete()
        } catch (_: Exception) {}
    }

    fun readSystemColors(context: Context): Brush {
        if (Build.VERSION.SDK_INT < 27) return GlassShowcaseBrush
        return try {
            val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return GlassShowcaseBrush
            val c1 = Color(colors.primaryColor.toArgb())
            val c2 = colors.secondaryColor?.let { Color(it.toArgb()) } ?: c1.copy(alpha = 1f)
            val c3 = colors.tertiaryColor?.let { Color(it.toArgb()) } ?: c2
            Brush.linearGradient(listOf(c1, c2, c3))
        } catch (_: Exception) {
            GlassShowcaseBrush
        }
    }

    fun readSystemPalette(context: Context): List<Int> {
        if (Build.VERSION.SDK_INT < 27) return emptyList()
        return try {
            val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: return emptyList()
            val raw = listOfNotNull(
                colors.primaryColor.toArgb(),
                colors.secondaryColor?.toArgb(),
                colors.tertiaryColor?.toArgb(),
            )
            dedupePalette(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun extractBitmapPalette(bitmap: Bitmap?): List<Int> {
        if (bitmap == null || bitmap.isRecycled) return emptyList()
        val w = bitmap.width
        val h = bitmap.height
        if (w < 4 || h < 4) return emptyList()
        val grid = 24
        val buckets = IntArray(12)
        val sumR = LongArray(12)
        val sumG = LongArray(12)
        val sumB = LongArray(12)
        val weights = LongArray(12)
        var fallbackR = 0L
        var fallbackG = 0L
        var fallbackB = 0L
        var fallbackCount = 0L
        val hsv = FloatArray(3)
        for (row in 0 until grid) {
            val y = ((row + 0.5f) * h / grid).toInt().coerceIn(0, h - 1)
            for (col in 0 until grid) {
                val x = ((col + 0.5f) * w / grid).toInt().coerceIn(0, w - 1)
                val px = bitmap.getPixel(x, y)
                if (AndroidColor.alpha(px) < 128) continue
                val r = AndroidColor.red(px)
                val g = AndroidColor.green(px)
                val b = AndroidColor.blue(px)
                fallbackR += r
                fallbackG += g
                fallbackB += b
                fallbackCount++
                AndroidColor.colorToHSV(px, hsv)
                if (hsv[1] < 0.18f || hsv[2] < 0.16f) continue
                val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                val weight = ((hsv[1] * 100f) * (0.4f + 0.6f * hsv[2])).toLong().coerceAtLeast(1L)
                buckets[bucket]++
                sumR[bucket] += r * weight
                sumG[bucket] += g * weight
                sumB[bucket] += b * weight
                weights[bucket] += weight
            }
        }
        val ranked = (0 until 12)
            .filter { weights[it] > 0L }
            .sortedByDescending { weights[it] }
            .map { idx ->
                AndroidColor.rgb(
                    (sumR[idx] / weights[idx]).toInt().coerceIn(0, 255),
                    (sumG[idx] / weights[idx]).toInt().coerceIn(0, 255),
                    (sumB[idx] / weights[idx]).toInt().coerceIn(0, 255),
                )
            }
        val deduped = dedupePalette(ranked)
        if (deduped.isNotEmpty()) return deduped
        if (fallbackCount == 0L) return emptyList()
        return listOf(
            AndroidColor.rgb(
                (fallbackR / fallbackCount).toInt().coerceIn(0, 255),
                (fallbackG / fallbackCount).toInt().coerceIn(0, 255),
                (fallbackB / fallbackCount).toInt().coerceIn(0, 255),
            ),
        )
    }

    fun activeWallpaperColors(context: Context, mode: PreviewBackdropMode, customBitmap: Bitmap?): List<Int> {
        return when (mode) {
            PreviewBackdropMode.CUSTOM -> extractBitmapPalette(customBitmap).ifEmpty { readSystemPalette(context) }
            PreviewBackdropMode.SYSTEM -> readSystemPalette(context)
            PreviewBackdropMode.PRESET -> listOf(0xFF4F8FF7.toInt(), 0xFF28B8C8.toInt(), 0xFF8B9DC3.toInt())
            PreviewBackdropMode.LIGHT -> listOf(0xFF5B8DEF.toInt(), 0xFF38BDF8.toInt(), 0xFF8B5CF6.toInt())
        }
    }

    private fun dedupePalette(colors: List<Int>): List<Int> {
        val out = ArrayList<Int>(3)
        val hsvA = FloatArray(3)
        val hsvB = FloatArray(3)
        for (raw in colors) {
            val c = raw or 0xFF000000.toInt()
            AndroidColor.colorToHSV(c, hsvA)
            val distinct = out.none { existing ->
                AndroidColor.colorToHSV(existing, hsvB)
                val hueDiff = min(abs(hsvA[0] - hsvB[0]), 360f - abs(hsvA[0] - hsvB[0]))
                hueDiff < 24f && abs(hsvA[1] - hsvB[1]) < 0.25f && abs(hsvA[2] - hsvB[2]) < 0.25f
            }
            if (distinct) {
                out.add(c)
                if (out.size >= 3) break
            }
        }
        return out
    }

    private fun decodeModern(context: Context, uri: Uri): Bitmap {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val ratio = minOf(1.0, MAX_EDGE.toDouble() / maxOf(w, h).coerceAtLeast(1))
            decoder.setTargetSize(maxOf(1, (w * ratio).toInt()), maxOf(1, (h * ratio).toInt()))
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE)
        }
    }

    private fun decodeLegacy(context: Context, uri: Uri): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        if (opts.outWidth < 1 || opts.outHeight < 1) return null
        val max = maxOf(opts.outWidth, opts.outHeight)
        opts.inJustDecodeBounds = false
        opts.inSampleSize = 1
        while (max / opts.inSampleSize > MAX_EDGE * 2) opts.inSampleSize *= 2
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    }
}
