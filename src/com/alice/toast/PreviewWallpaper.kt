package com.alice.toast

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

internal enum class PreviewBackdropMode(val prefValue: String, val label: String) {
    SYSTEM("system", "系统壁纸"),
    CUSTOM("custom", "相册壁纸"),
    PRESET("preset", "默认深蓝");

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
