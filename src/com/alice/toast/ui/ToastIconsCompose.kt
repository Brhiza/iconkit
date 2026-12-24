package com.alice.toast

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key as compositionKey
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

@OptIn(ExperimentalCoroutinesApi::class)
private val IconDecodeDispatcher = Dispatchers.IO.limitedParallelism(4)

@OptIn(ExperimentalCoroutinesApi::class)
private val BackdropRenderDispatcher = Dispatchers.Default.limitedParallelism(2)

/** Convert IconTone parameters into the exact same Compose ColorFilter as IconTone.java. */
internal fun toastColorFilter(tone: IconTone?): ColorFilter? {
    if (tone == null || tone.isColorDefault) return null
    return ColorFilter.colorMatrix(ColorMatrix(tone.matrixArray()))
}

@Composable
internal fun ToastIconImage(
    loader: IconLoader,
    key: String?,
    tone: IconTone?,
    size: Dp,
    modifier: Modifier = Modifier,
    fullRes: Boolean = false,
    backdrop: IconBackdrop? = null,
) {
    if (key == null) {
        Box(
            modifier = modifier
                .size(size)
                .clip(G2RoundedCornerShape(14.dp))
                .background(OrangeTheme.colors.buttonGrayFill),
            contentAlignment = Alignment.Center,
        ) {
            ToastAppsIcon(size = size * 0.48f, tint = OrangeTheme.colors.textTertiary)
        }
        return
    }
    val regionSpec = remember(key) {
        if (key.startsWith("r/")) RegionSeries.parseSynthetic(key.substring(2)) else null
    }
    val targetPx = with(LocalDensity.current) { size.roundToPx().coerceIn(96, 256) }
    val bitmap = compositionKey(loader, key, targetPx, fullRes) {
        val cachedInitial = remember(loader, key, targetPx, fullRes) {
            if (fullRes) loader.getCachedFull(key) ?: loader.getCachedThumbnail(key, targetPx)
            else loader.getCachedThumbnail(key, targetPx)
        }
        val bitmap by produceState<Bitmap?>(initialValue = cachedInitial, loader, key, targetPx, fullRes) {
            val exact = if (fullRes) loader.getCachedFull(key) else loader.getCachedThumbnail(key, targetPx)
            if (exact != null) {
                value = exact
            } else {
                value = cachedInitial
                value = withContext(IconDecodeDispatcher) {
                    if (fullRes) loader.loadBaseFullSync(key) else loader.loadBaseThumbnailSync(key, targetPx)
                }
            }
        }
        bitmap
    }
    val current = bitmap?.takeUnless { it.isRecycled }
    val needsBitmap = (backdrop != null && backdrop.isEnabled) || (tone != null && tone.hasPixelEffect()) || regionSpec != null
    if (needsBitmap) {
        BackdropIconImage(loader, key, current, targetPx, tone, backdrop ?: IconBackdrop.NONE, regionSpec, modifier.size(size))
    } else if (current != null) {
        val filter = remember(tone?.brightness, tone?.warmth, tone?.saturation, tone?.contrast) {
            toastColorFilter(tone)
        }
        val scale = tone?.scaleFactor() ?: 1f
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = filter,
            modifier = modifier
                .size(size)
                .then(if (scale > 1f) Modifier.clipToBounds() else Modifier)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    } else {
        Box(modifier = modifier.size(size))
    }
}

internal val GlassShowcaseBrush = Brush.linearGradient(
    listOf(Color(0xFF0E2356), Color(0xFF144C72), Color(0xFF156E7F), Color(0xFF0E224F)),
)

internal val GlassLightShowcaseBrush = Brush.linearGradient(
    listOf(Color(0xFFF3F6FC), Color(0xFFE5EDF8), Color(0xFFEDF2FA)),
)

internal val GlassWallpaperLabelStyle = TextStyle(
    shadow = Shadow(
        color = Color(0xB8000000),
        offset = Offset(0f, 1.5f),
        blurRadius = 5f,
    ),
)

internal fun useDarkShowcase(backdrop: IconBackdrop?, tone: IconTone?): Boolean =
    IconBackdrop.needsDarkPreview(backdrop, tone)

@Composable
internal fun GlassShowcaseSurface(
    state: ToastAppState,
    allowLiveWindow: Boolean,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val customBmp = state.customWallpaperBitmap?.takeUnless { it.isRecycled }
    val mode = state.previewBackdropMode
    val bgModifier = when {
        mode == PreviewBackdropMode.CUSTOM && customBmp != null -> Modifier
        mode == PreviewBackdropMode.SYSTEM && allowLiveWindow -> Modifier.background(Color(0x280B1426))
        mode == PreviewBackdropMode.SYSTEM -> Modifier.background(state.systemWallpaperBrush)
        mode == PreviewBackdropMode.LIGHT -> Modifier.background(GlassLightShowcaseBrush)
        else -> Modifier.background(GlassShowcaseBrush)
    }
    Box(
        modifier = modifier.then(bgModifier),
        contentAlignment = contentAlignment,
    ) {
        if (mode == PreviewBackdropMode.CUSTOM && customBmp != null) {
            Image(
                bitmap = customBmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
        content()
    }
}

@Composable
private fun BackdropIconImage(
    loader: IconLoader,
    key: String,
    current: Bitmap?,
    targetPx: Int,
    tone: IconTone?,
    backdrop: IconBackdrop,
    regionSpec: RegionSeries.Spec?,
    modifier: Modifier,
) {
    val toneKey = tone?.cacheKey()
    val backdropKey = backdrop.cacheKey()
    val cacheKey = remember(key, targetPx, toneKey, backdropKey, regionSpec?.badge) {
        "bp:$targetPx:$key|${toneKey.orEmpty()}|$backdropKey|${regionSpec?.badge.orEmpty()}"
    }
    val composite by produceState<Bitmap?>(loader.getBackdropPreview(cacheKey), current, cacheKey) {
        val hit = loader.getBackdropPreview(cacheKey)
        if (hit != null) {
            value = hit
            return@produceState
        }
        if (current == null || current.isRecycled) {
            value = null
            return@produceState
        }
        // Light 32ms coalescing keeps slider drags responsive without flooding render threads.
        delay(32L)
        val cancelFlag = AtomicBoolean(false)
        val job = coroutineContext[kotlinx.coroutines.Job]
        val handle = job?.invokeOnCompletion { cancelFlag.set(true) }
        try {
            val rendered = withContext(BackdropRenderDispatcher) {
                if (!isActive || cancelFlag.get()) null
                else renderBackdropPreview(current, targetPx, tone, backdrop, regionSpec, cancelFlag)
            }
            if (rendered != null && isActive && !cancelFlag.get()) {
                loader.putBackdropPreview(cacheKey, rendered)
                value = rendered
            } else if (rendered != null && rendered !== value) {
                rendered.recycle()
            }
        } finally {
            handle?.dispose()
        }
    }
    val rendered = composite
    if (rendered != null && !rendered.isRecycled) {
        Image(
            bitmap = rendered.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Box(modifier = modifier)
    }
}

private fun renderBackdropPreview(
    source: Bitmap,
    targetPx: Int,
    tone: IconTone?,
    backdrop: IconBackdrop,
    regionSpec: RegionSeries.Spec?,
    cancelled: AtomicBoolean,
): Bitmap? {
    if (source.isRecycled || cancelled.get()) return null
    val result = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
    try {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val hasEffect = backdrop.isEnabled || (tone != null && tone.hasPixelEffect())
        if (hasEffect) {
            IconBackdrop.drawForegroundOnBackdrop(
                AndroidCanvas(result), RectF(0f, 0f, targetPx.toFloat(), targetPx.toFloat()),
                source, tone, backdrop, paint, { cancelled.get() },
            )
        } else {
            paint.colorFilter = tone?.filter
            val canvas = AndroidCanvas(result)
            val f = tone?.scaleFactor() ?: 1f
            val fit = minOf(targetPx.toFloat() / source.width, targetPx.toFloat() / source.height) * f
            val hw = source.width * fit / 2f
            val hh = source.height * fit / 2f
            val cx = targetPx / 2f
            canvas.drawBitmap(source, null, RectF(cx - hw, cx - hh, cx + hw, cx + hh), paint)
        }
        if (cancelled.get()) {
            result.recycle()
            return null
        }
        if (regionSpec != null) {
            val badged = RegionBadge.apply(result, regionSpec.badge)
            if (badged !== result) {
                result.recycle()
                return badged
            }
        }
    } catch (e: RuntimeException) {
        result.recycle()
        if (source.isRecycled) return null
        throw e
    }
    if (source.isRecycled || cancelled.get()) {
        result.recycle()
        return null
    }
    return result
}

@Composable
internal fun PackPreviewImage(
    loader: IconLoader,
    pack: IconSources.PackIcons,
    name: String,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val targetPx = with(LocalDensity.current) { size.roundToPx().coerceIn(96, 192) }
    val bitmap by produceState<Bitmap?>(initialValue = null, pack.pkg, name, targetPx) {
        value = null
        value = withContext(Dispatchers.IO) { loader.loadPackPreviewSync(pack, name, targetPx) }
    }
    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(G2RoundedCornerShape(10.dp))
                .background(OrangeTheme.colors.buttonGrayFill),
        )
    }
}

@Composable
internal fun LauncherDrawableImage(
    component: String,
    size: Dp,
    modifier: Modifier = Modifier,
    loader: IconLoader? = null,
) {
    val ctx = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx().coerceIn(96, 256) }
    val cachedInitial = remember(component, px, loader) {
        loader?.getCachedLauncherIcon(component, px)
    }
    val bitmap by produceState<Bitmap?>(initialValue = cachedInitial, component, px, loader) {
        val cached = loader?.getCachedLauncherIcon(component, px)
        if (cached != null) {
            value = cached
        } else {
            value = null
            value = withContext(Dispatchers.IO) {
                if (loader != null) {
                    loader.loadLauncherIconSync(component, px)
                } else {
                    val drawable = RedrawStore.loadLauncherDrawable(ctx, component)
                    drawable?.let { LocalIcons.render(it, px) }
                }
            }
        }
    }
    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.size(size),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(G2RoundedCornerShape(14.dp))
                .background(OrangeTheme.colors.buttonGrayFill),
            contentAlignment = Alignment.Center,
        ) {
            ToastAppsIcon(size = size * 0.48f, tint = OrangeTheme.colors.textTertiary)
        }
    }
}

@Composable
private fun VectorGlyph(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
    drawBlock: androidx.compose.ui.graphics.drawscope.DrawScope.(Float, Color, Stroke) -> Unit,
) {
    Canvas(modifier = modifier.size(size)) {
        val u = minOf(this.size.width, this.size.height) / 24f
        val stroke = Stroke(width = 1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawBlock(u, tint, stroke)
    }
}

@Composable
fun ToastGridIcon(size: Dp = 22.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val r = CornerRadius(2.2f * u)
        val s = Size(7f * u, 7f * u)
        drawRoundRect(color, Offset(3.5f * u, 3.5f * u), s, r, st)
        drawRoundRect(color, Offset(13.5f * u, 3.5f * u), s, r, st)
        drawRoundRect(color, Offset(3.5f * u, 13.5f * u), s, r, st)
        drawRoundRect(color, Offset(13.5f * u, 13.5f * u), s, r, st)
    }

@Composable
fun ToastAppsIcon(size: Dp = 22.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawRoundRect(color, Offset(6f * u, 2.8f * u), Size(12f * u, 18.4f * u), CornerRadius(2.6f * u), st)
        drawLine(color, Offset(10f * u, 18f * u), Offset(14f * u, 18f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(9.5f * u, 7.5f * u), Offset(14.5f * u, 7.5f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(9.5f * u, 11.2f * u), Offset(14.5f * u, 11.2f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastExportIcon(size: Dp = 22.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(12f * u, 3.5f * u)
            lineTo(12f * u, 15.2f * u)
            moveTo(7.5f * u, 11f * u)
            lineTo(12f * u, 15.5f * u)
            lineTo(16.5f * u, 11f * u)
            moveTo(4f * u, 16.2f * u)
            lineTo(4f * u, 18.8f * u)
            quadraticTo(4f * u, 20.5f * u, 5.7f * u, 20.5f * u)
            lineTo(18.3f * u, 20.5f * u)
            quadraticTo(20f * u, 20.5f * u, 20f * u, 18.8f * u)
            lineTo(20f * u, 16.2f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastFeedbackIcon(size: Dp = 22.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(5f * u, 4.2f * u)
            lineTo(19f * u, 4.2f * u)
            quadraticTo(20.8f * u, 4.2f * u, 20.8f * u, 6f * u)
            lineTo(20.8f * u, 15f * u)
            quadraticTo(20.8f * u, 16.8f * u, 19f * u, 16.8f * u)
            lineTo(9.5f * u, 16.8f * u)
            lineTo(4.6f * u, 20.4f * u)
            lineTo(4.6f * u, 16.8f * u)
            quadraticTo(3.2f * u, 16.5f * u, 3.2f * u, 15f * u)
            lineTo(3.2f * u, 6f * u)
            quadraticTo(3.2f * u, 4.2f * u, 5f * u, 4.2f * u)
        }
        drawPath(p, color, style = st)
        drawLine(color, Offset(8f * u, 9f * u), Offset(16f * u, 9f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(8f * u, 12.6f * u), Offset(13.5f * u, 12.6f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastTuneIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawLine(color, Offset(4f * u, 7f * u), Offset(20f * u, 7f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(4f * u, 12f * u), Offset(20f * u, 12f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(4f * u, 17f * u), Offset(20f * u, 17f * u), st.width, StrokeCap.Round)
        drawCircle(color, 2.2f * u, Offset(9f * u, 7f * u), style = st)
        drawCircle(color, 2.2f * u, Offset(15.5f * u, 12f * u), style = st)
        drawCircle(color, 2.2f * u, Offset(10.5f * u, 17f * u), style = st)
    }

@Composable
fun ToastHeartIcon(filled: Boolean, size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(12f * u, 20f * u)
            cubicTo(6.5f * u, 16.1f * u, 3.2f * u, 12.8f * u, 3.2f * u, 8.9f * u)
            cubicTo(3.2f * u, 6f * u, 5.4f * u, 4f * u, 8.1f * u, 4f * u)
            cubicTo(9.9f * u, 4f * u, 11.2f * u, 5f * u, 12f * u, 6.4f * u)
            cubicTo(12.8f * u, 5f * u, 14.1f * u, 4f * u, 15.9f * u, 4f * u)
            cubicTo(18.6f * u, 4f * u, 20.8f * u, 6f * u, 20.8f * u, 8.9f * u)
            cubicTo(20.8f * u, 12.8f * u, 17.5f * u, 16.1f * u, 12f * u, 20f * u)
            close()
        }
        if (filled) drawPath(p, color) else drawPath(p, color, style = st)
    }

@Composable
fun ToastRedrawIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(4.2f * u, 19.8f * u)
            lineTo(5.2f * u, 15.4f * u)
            lineTo(15.6f * u, 5f * u)
            quadraticTo(17.1f * u, 3.5f * u, 18.6f * u, 5f * u)
            lineTo(19f * u, 5.4f * u)
            quadraticTo(20.5f * u, 6.9f * u, 19f * u, 8.4f * u)
            lineTo(8.6f * u, 18.8f * u)
            close()
        }
        drawPath(p, color, style = st)
        drawLine(color, Offset(13.6f * u, 7f * u), Offset(17f * u, 10.4f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastRefreshIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawArc(
            color = color,
            startAngle = -60f,
            sweepAngle = 285f,
            useCenter = false,
            topLeft = Offset(4.5f * u, 4.5f * u),
            size = Size(15f * u, 15f * u),
            style = st,
        )
        val p = Path().apply {
            moveTo(15.5f * u, 3.8f * u)
            lineTo(18.8f * u, 6.6f * u)
            lineTo(15f * u, 9.2f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastTrashIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawLine(color, Offset(4.5f * u, 6.8f * u), Offset(19.5f * u, 6.8f * u), st.width, StrokeCap.Round)
        val p = Path().apply {
            moveTo(9f * u, 6.8f * u)
            lineTo(9.6f * u, 4.2f * u)
            lineTo(14.4f * u, 4.2f * u)
            lineTo(15f * u, 6.8f * u)
            moveTo(6.5f * u, 6.8f * u)
            lineTo(7.4f * u, 19.4f * u)
            quadraticTo(7.5f * u, 20.5f * u, 8.7f * u, 20.5f * u)
            lineTo(15.3f * u, 20.5f * u)
            quadraticTo(16.5f * u, 20.5f * u, 16.6f * u, 19.4f * u)
            lineTo(17.5f * u, 6.8f * u)
        }
        drawPath(p, color, style = st)
        drawLine(color, Offset(10.4f * u, 11f * u), Offset(10.4f * u, 16.5f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(13.6f * u, 11f * u), Offset(13.6f * u, 16.5f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastRestoreIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawArc(
            color = color,
            startAngle = 210f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(5f * u, 5f * u),
            size = Size(14f * u, 14f * u),
            style = st,
        )
        val p = Path().apply {
            moveTo(4.2f * u, 6.8f * u)
            lineTo(5.6f * u, 11f * u)
            lineTo(9.6f * u, 9.6f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastImageIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawRoundRect(color, Offset(3.5f * u, 4.5f * u), Size(17f * u, 15f * u), CornerRadius(2.4f * u), st)
        drawCircle(color, 1.5f * u, Offset(8.5f * u, 9.5f * u), style = st)
        val p = Path().apply {
            moveTo(4.5f * u, 17f * u)
            lineTo(9.5f * u, 12.5f * u)
            lineTo(13.5f * u, 16f * u)
            lineTo(16f * u, 13.5f * u)
            lineTo(19.5f * u, 17f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastBackdropIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawRoundRect(color, Offset(3.6f * u, 3.6f * u), Size(16.8f * u, 16.8f * u), CornerRadius(4.6f * u), st)
        drawCircle(color, 3.8f * u, Offset(12f * u, 12f * u), style = st)
    }

@Composable
fun ToastSearchIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawCircle(color, 6.2f * u, Offset(10.8f * u, 10.8f * u), style = st)
        drawLine(color, Offset(15.4f * u, 15.4f * u), Offset(19.8f * u, 19.8f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastBackIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(14.5f * u, 5.2f * u)
            lineTo(7.7f * u, 12f * u)
            lineTo(14.5f * u, 18.8f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastCheckIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(4.8f * u, 12.4f * u)
            lineTo(9.8f * u, 17.4f * u)
            lineTo(19.2f * u, 7f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastCloseIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawLine(color, Offset(6f * u, 6f * u), Offset(18f * u, 18f * u), st.width, StrokeCap.Round)
        drawLine(color, Offset(18f * u, 6f * u), Offset(6f * u, 18f * u), st.width, StrokeCap.Round)
    }

@Composable
fun ToastChevronDownIcon(size: Dp = 16.dp, tint: Color = OrangeTheme.colors.textSecondary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(6.5f * u, 9.5f * u)
            lineTo(12f * u, 15f * u)
            lineTo(17.5f * u, 9.5f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastChevronUpIcon(size: Dp = 16.dp, tint: Color = OrangeTheme.colors.textSecondary) =
    VectorGlyph(size, tint) { u, color, st ->
        val p = Path().apply {
            moveTo(6.5f * u, 14.5f * u)
            lineTo(12f * u, 9f * u)
            lineTo(17.5f * u, 14.5f * u)
        }
        drawPath(p, color, style = st)
    }

@Composable
fun ToastInfoIcon(size: Dp = 20.dp, tint: Color = OrangeTheme.colors.textPrimary) =
    VectorGlyph(size, tint) { u, color, st ->
        drawCircle(color, 8.4f * u, Offset(12f * u, 12f * u), style = st)
        drawLine(color, Offset(12f * u, 11f * u), Offset(12f * u, 16.2f * u), st.width, StrokeCap.Round)
        drawCircle(color, 1.1f * u, Offset(12f * u, 7.8f * u))
    }
