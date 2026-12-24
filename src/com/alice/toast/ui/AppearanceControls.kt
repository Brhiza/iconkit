package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

private val STAGE_LIGHT_PRIMARY = Color(0xFF1F242D)
private val STAGE_LIGHT_SECONDARY = Color(0xFF566070)

/** Single luminance threshold used to choose light/dark foreground contrast across appearance controls. */
internal object ColorContrastPolicy {
    fun isBright(argb: Int): Boolean = IconBackdrop.relativeLuminance(argb) > 0.56
}

/** Shared brightness / warmth / saturation / contrast sliders (plus optional scale). */
@Composable
internal fun ToneColorSliders(
    tone: IconTone,
    includeScale: Boolean = false,
    onChange: (IconTone) -> Unit,
) {
    if (includeScale) {
        ToneSliderRow(
            "大小",
            "${tone.scale}%",
            tone.scale.toFloat(),
            IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
            IconTone.DEFAULT_SCALE.toFloat(),
        ) { onChange(tone.copy(scale = it.roundToInt())) }
    }
    ToneSliderRow(
        "亮度",
        "${if (tone.brightness > 0) "+" else ""}${tone.brightness}",
        tone.brightness.toFloat(),
        -30f..30f,
        0f,
    ) { onChange(tone.copy(brightness = it.roundToInt())) }
    ToneSliderRow(
        "冷暖",
        if (tone.warmth == 0) "0" else if (tone.warmth < 0) "冷 ${-tone.warmth}" else "暖 ${tone.warmth}",
        tone.warmth.toFloat(),
        -40f..40f,
        0f,
    ) { onChange(tone.copy(warmth = it.roundToInt())) }
    ToneSliderRow(
        "饱和度",
        "${tone.saturation}%",
        tone.saturation.toFloat(),
        0f..160f,
        100f,
    ) { onChange(tone.copy(saturation = it.roundToInt())) }
    ToneSliderRow(
        "对比度",
        "${if (tone.contrast > 0) "+" else ""}${tone.contrast}",
        tone.contrast.toFloat(),
        -30f..30f,
        0f,
    ) { onChange(tone.copy(contrast = it.roundToInt())) }
}

/** Shared foreground opacity / material tint / emboss / glow / shadow controls. */
@Composable
internal fun ForegroundFxSliders(
    tone: IconTone,
    backdrop: IconBackdrop,
    hasPlate: Boolean,
    showOpacity: Boolean,
    tintLabel: String,
    embossLabel: String = "立体浮雕",
    glowLabel: String = "品牌辉光",
    onChange: (IconTone) -> Unit,
) {
    if (showOpacity) {
        BackdropSlider(
            "不透明度",
            tone.fgOpacity,
            IconTone.DEFAULT_FG_OPACITY,
            IconTone.MIN_FG_OPACITY..IconTone.MAX_FG_OPACITY,
        ) { onChange(tone.copy(fgOpacity = it)) }
    }
    val displayedFg = if (!hasPlate && tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle
    if (displayedFg != IconTone.FG_ORIGINAL || tone.isOutlineStyle()) {
        BackdropSlider(tintLabel, tone.fgTint, IconTone.DEFAULT_FG_TINT) {
            onChange(tone.copy(fgTint = it))
        }
    }
    BackdropSlider(embossLabel, tone.fgEmboss, 0) {
        onChange(tone.copy(fgEmboss = it))
    }
    BackdropSlider(glowLabel, tone.fgGlow, 0) {
        onChange(tone.copy(fgGlow = it))
    }
    val resolvedShadow = tone.resolvedFgShadow(backdrop)
    val defaultShadow = if (hasPlate) IconBackdrop.defaultFgShadow(backdrop.style) else 0
    ToneSliderRow(
        "前景投影",
        "$resolvedShadow%",
        resolvedShadow.toFloat(),
        0f..100f,
        defaultShadow.toFloat(),
    ) { value ->
        val next = value.roundToInt()
        onChange(tone.copy(fgShadow = if (hasPlate && next == defaultShadow) IconTone.FG_SHADOW_AUTO else next))
    }
}

/** Shared side-by-side reference vs. edited icon comparison stage for single-icon tuning sheets. */
@Composable
internal fun DualIconCompareStage(
    state: ToastAppState,
    refKey: String,
    refLabel: String,
    canCycleRef: Boolean,
    onCycleRef: () -> Unit,
    targetKey: String,
    targetLabel: String,
    previewTone: IconTone?,
    previewBackdrop: IconBackdrop?,
    refTone: IconTone?,
    refBackdrop: IconBackdrop?,
    darkBg: Boolean,
) {
    val stageBackdrop = previewBackdrop ?: IconBackdrop.NONE
    val glassWall = !darkBg && IconBackdrop.needsDarkPreview(stageBackdrop, previewTone)
    val lightText = darkBg || glassWall
    val stageContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(G2RoundedCornerShape(12.dp))
                    .then(if (canCycleRef) Modifier.clickable(onClick = onCycleRef) else Modifier)
                    .padding(vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ToastIconImage(
                    state.iconLoader,
                    refKey,
                    refTone,
                    68.dp,
                    backdrop = refBackdrop,
                )
                Spacer(Modifier.height(5.dp))
                OrangeText(
                    refLabel,
                    fontSize = 11.sp,
                    color = if (lightText) Color(0xFFD7D9DF) else STAGE_LIGHT_SECONDARY,
                    style = if (glassWall) GlassWallpaperLabelStyle else TextStyle.Default,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(68.dp)
                    .background(if (lightText) Color(0x33FFFFFF) else Color(0x22000000)),
            )
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                ToastIconImage(
                    state.iconLoader,
                    targetKey,
                    previewTone,
                    68.dp,
                    backdrop = previewBackdrop,
                )
                Spacer(Modifier.height(5.dp))
                OrangeText(
                    targetLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (lightText) Color.White else STAGE_LIGHT_PRIMARY,
                    style = if (glassWall) GlassWallpaperLabelStyle else TextStyle.Default,
                    maxLines = 1,
                )
            }
        }
    }
    if (glassWall) {
        GlassShowcaseSurface(
            state = state,
            allowLiveWindow = false,
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(18.dp)),
        ) {
            stageContent()
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(18.dp))
                .background(if (darkBg) SolidColor(Color(0xFF292C34)) else SolidColor(Color(0xFFE6E9ED))),
        ) {
            stageContent()
        }
    }
}
