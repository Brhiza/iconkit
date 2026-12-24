package com.alice.toast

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

private val LIGHT_STAGE_PRIMARY = Color(0xFF1F242D)
private val LIGHT_STAGE_SECONDARY = Color(0xFF566070)

@Composable
internal fun SingleToneSheet(state: ToastAppState) {
    val target = state.singleToneTarget ?: return
    val colors = OrangeTheme.colors
    val existing = state.toneProfile.overrides[target.key]
    val fallback = state.toneProfile.global.resolveFor(target.key) ?: IconTone.DEFAULT
    val initial = existing ?: fallback

    var scale by remember(target.key) { mutableIntStateOf(initial.scale) }
    var brightness by remember(target.key) { mutableIntStateOf(initial.brightness) }
    var warmth by remember(target.key) { mutableIntStateOf(initial.warmth) }
    var saturation by remember(target.key) { mutableIntStateOf(initial.saturation) }
    var contrast by remember(target.key) { mutableIntStateOf(initial.contrast) }
    var darkBg by remember { mutableStateOf(true) }

    val previewTone = remember(scale, brightness, warmth, saturation, contrast) {
        IconTone(brightness, warmth, saturation, contrast, scale, false, false)
    }
    val previewRenderedTone = remember(previewTone, state.toneProfile.global, target.key) {
        if (state.toneProfile.global.appliesColor(target.key) && state.toneProfile.global.hasPixelEffect()) {
            previewTone.withForegroundFrom(state.toneProfile.global)
        } else {
            previewTone
        }
    }
    val refCandidates = remember(state.library, state.apps, target.key) {
        state.singleToneReferenceKeys(target.key)
    }
    var refIndex by remember(target.key) { mutableIntStateOf(0) }
    val refKey = refCandidates[refIndex % refCandidates.size]
    val canCycleRef = refCandidates.size > 1

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.singleToneTarget = null },
        title = "微调 · ${target.label}",
        headerTrailing = {
            OrangeChip(
                label = if (darkBg) "浅色底" else "深色底",
                onClick = { darkBg = !darkBg },
                minHeight = 30.dp,
            )
        },
    ) {
        val singleGlassWall = !darkBg && IconBackdrop.needsDarkPreview(state.toneProfile.backdrop, state.toneProfile.global)
        val singleDarkText = darkBg || singleGlassWall
        val stageContent: @Composable () -> Unit = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(G2RoundedCornerShape(12.dp))
                        .then(if (canCycleRef) Modifier.clickable { refIndex = (refIndex + 1) % refCandidates.size } else Modifier)
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ToastIconImage(
                        state.iconLoader,
                        refKey,
                        state.toneProfile.resolve(refKey),
                        68.dp,
                        backdrop = state.toneProfile.resolveBackdrop(refKey),
                    )
                    Spacer(Modifier.height(6.dp))
                    OrangeText(
                        if (canCycleRef) "${state.labelForKey(refKey)} · 换参照" else "参考（全局）",
                        fontSize = 11.sp,
                        color = if (singleDarkText) Color(0xFFD7D9DF) else LIGHT_STAGE_SECONDARY,
                        style = if (singleGlassWall) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(68.dp).background(if (singleDarkText) Color(0x33FFFFFF) else Color(0x22000000)))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(
                        state.iconLoader,
                        target.key,
                        previewRenderedTone,
                        68.dp,
                        backdrop = state.toneProfile.resolveBackdrop(target.key),
                    )
                    Spacer(Modifier.height(6.dp))
                    OrangeText(
                        "当前（实时）",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (singleDarkText) Color.White else LIGHT_STAGE_PRIMARY,
                        style = if (singleGlassWall) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
                    )
                }
            }
        }
        if (singleGlassWall) {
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

        Spacer(Modifier.height(10.dp))
        OrangeDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll()
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TONE_PRESETS.forEachIndexed { idx, preset ->
                    val chosen = if (idx == 0) previewTone.isDefault
                    else brightness == preset.tone.brightness && warmth == preset.tone.warmth &&
                        saturation == preset.tone.saturation && contrast == preset.tone.contrast
                    OrangeChip(
                        label = preset.name,
                        selected = chosen,
                        onClick = {
                            if (idx == 0) scale = IconTone.DEFAULT_SCALE
                            brightness = preset.tone.brightness
                            warmth = preset.tone.warmth
                            saturation = preset.tone.saturation
                            contrast = preset.tone.contrast
                        },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            ToneSliderRow(
                "大小",
                "$scale%",
                scale.toFloat(),
                IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
                IconTone.DEFAULT_SCALE.toFloat(),
            ) { scale = it.roundToInt() }
            ToneSliderRow("亮度", "${if (brightness > 0) "+" else ""}$brightness", brightness.toFloat(), -30f..30f, 0f) { brightness = it.roundToInt() }
            ToneSliderRow("冷暖", if (warmth == 0) "0" else if (warmth < 0) "冷 ${-warmth}" else "暖 $warmth", warmth.toFloat(), -40f..40f, 0f) { warmth = it.roundToInt() }
            ToneSliderRow("饱和度", "$saturation%", saturation.toFloat(), 0f..160f, 100f) { saturation = it.roundToInt() }
            ToneSliderRow("对比度", "${if (contrast > 0) "+" else ""}$contrast", contrast.toFloat(), -30f..30f, 0f) { contrast = it.roundToInt() }
        }

        OrangeDivider()
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OrangeButton(
                onClick = {
                    state.singleToneTarget = null
                    state.clearSingleTone(target.key)
                },
                style = OrangeButtonStyle.Secondary,
                modifier = Modifier.weight(1f),
            ) {
                OrangeText("跟随全局", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
            }
            OrangeButton(
                onClick = {
                    state.singleToneTarget = null
                    state.saveSingleTone(target.key, previewTone)
                },
                style = OrangeButtonStyle.Primary,
                modifier = Modifier.weight(1.3f),
            ) {
                OrangeText("保存此图标", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
