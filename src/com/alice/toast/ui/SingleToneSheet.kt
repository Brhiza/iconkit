package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.style.TextAlign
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
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

private val LIGHT_STAGE_PRIMARY = Color(0xFF1F242D)
private val LIGHT_STAGE_SECONDARY = Color(0xFF566070)

@Composable
internal fun SingleToneSheet(state: ToastAppState) {
    val target = state.singleToneTarget ?: return
    if (state.isGlassPack) {
        GlassSingleStyleSheet(state, target)
    } else {
        ClassicSingleToneSheet(state, target)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassSingleStyleSheet(state: ToastAppState, target: SingleToneTarget) {
    val colors = OrangeTheme.colors
    val existingFull = state.toneProfile.styleOverrides[target.key]
    val existingTone = state.toneProfile.overrides[target.key]
    val globalBackdrop = state.effectiveBackdrop()
    val globalTone = state.effectiveGlobalTone()

    val initialBackdrop = remember(target.key) {
        existingFull?.backdrop ?: globalBackdrop
    }
    val initialTone = remember(target.key) {
        when {
            existingFull != null -> existingFull.tone
            existingTone != null -> {
                if (globalTone.appliesColor(target.key) && globalTone.hasPixelEffect()) {
                    existingTone.withForegroundFrom(globalTone)
                } else {
                    existingTone
                }
            }
            else -> globalTone
        }
    }

    var draftBackdrop by remember(target.key) { mutableStateOf(initialBackdrop) }
    var draftTone by remember(target.key) { mutableStateOf(initialTone) }
    var customized by remember(target.key) { mutableStateOf(existingFull != null || existingTone != null) }
    var tabIndex by remember(target.key) { mutableIntStateOf(0) }
    var darkBg by remember { mutableStateOf(true) }

    val refCandidates = remember(state.library, state.apps, target.key) {
        state.singleToneReferenceKeys(target.key)
    }
    var refIndex by remember(target.key) { mutableIntStateOf(0) }
    val refKey = refCandidates[refIndex % refCandidates.size]
    val canCycleRef = refCandidates.size > 1

    val previewBackdrop = if (customized) draftBackdrop.takeIf { it.isEnabled } else state.effectiveBackdropFor(target.key)
    val previewTone = if (customized) draftTone else state.effectiveToneFor(target.key)
    val hasCuratedTuning = remember(target.key, state.glassIconTuning) {
        state.glassIconTuning.entryForKey(target.key) != null
    }
    val statusLabel = when {
        customized -> "已单独定制"
        hasCuratedTuning -> "内置精选优化"
        else -> "跟随全局"
    }

    val fadeColor = colors.pageBackground.copy(alpha = 0.94f)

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
                        .then(if (canCycleRef) Modifier.clickable { refIndex = (refIndex + 1) % refCandidates.size } else Modifier)
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ToastIconImage(
                        state.iconLoader,
                        refKey,
                        state.effectiveToneFor(refKey),
                        68.dp,
                        backdrop = state.effectiveBackdropFor(refKey),
                    )
                    Spacer(Modifier.height(5.dp))
                    OrangeText(
                        if (canCycleRef) "${state.labelForKey(refKey)} · 换参照" else "参考（全局）",
                        fontSize = 11.sp,
                        color = if (lightText) Color(0xFFD7D9DF) else LIGHT_STAGE_SECONDARY,
                        style = if (glassWall) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(modifier = Modifier.width(1.dp).height(68.dp).background(if (lightText) Color(0x33FFFFFF) else Color(0x22000000)))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(
                        state.iconLoader,
                        target.key,
                        previewTone,
                        68.dp,
                        backdrop = previewBackdrop,
                    )
                    Spacer(Modifier.height(5.dp))
                    OrangeText(
                        statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (lightText) Color.White else LIGHT_STAGE_PRIMARY,
                        style = if (glassWall) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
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

        Spacer(Modifier.height(10.dp))
        OrangeSegmentedTabRow(
            tabs = listOf("外观", "调色"),
            selectedIndex = tabIndex,
            onTabSelected = { tabIndex = it },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll()
                .padding(bottom = 12.dp),
        ) {
            if (tabIndex == 0) {
                OrangeText(
                    "快速套用预设",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(GLASS_LOOK_PRESETS, key = { it.id }) { preset ->
                        val selected = preset.matches(draftBackdrop, draftTone)
                        val stageShape = G2RoundedCornerShape(14.dp)
                        Column(
                            modifier = Modifier
                                .width(64.dp)
                                .clip(G2RoundedCornerShape(15.dp))
                                .clickable {
                                    val (nb, nt) = preset.applyTo(draftBackdrop, draftTone)
                                    draftBackdrop = nb
                                    draftTone = nt
                                    customized = true
                                }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(stageShape)
                                    .background(if (preset.darkCardStage) GlassShowcaseBrush else GlassLightShowcaseBrush)
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) colors.primary else colors.divider,
                                        shape = stageShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                ToastIconImage(
                                    loader = state.iconLoader,
                                    key = target.key,
                                    tone = preset.tone.copy(scale = IconTone.DEFAULT_SCALE),
                                    size = 38.dp,
                                    backdrop = preset.backdrop.takeIf { it.isEnabled },
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            OrangeText(
                                preset.name,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.primary else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                OrangeText(
                    "底板基底",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
                val family = currentBaseFamily(draftBackdrop)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GlassBaseFamily.entries.forEach { targetFamily ->
                        OrangeChip(
                            label = targetFamily.label,
                            selected = family == targetFamily,
                            minHeight = 30.dp,
                            onClick = {
                                val (nb, nt) = switchBaseFamily(targetFamily, draftBackdrop, draftTone)
                                draftBackdrop = nb
                                draftTone = nt
                                customized = true
                            },
                        )
                    }
                }

                val fgUsesCustomColor = draftTone.fgStyle == IconTone.FG_MONO_CUSTOM || draftTone.fgStyle == IconTone.FG_OUTLINE_CUSTOM
                val showPlateTintStrip = !fgUsesCustomColor && draftBackdrop.hasPlate() && !draftBackdrop.dualColorPlate && draftBackdrop.style != IconBackdrop.STYLE_DARK
                if (fgUsesCustomColor || showPlateTintStrip) {
                    OrangeText(
                        if (fgUsesCustomColor) "前景颜色" else "底板主色",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    )
                    val selectedColor = if (fgUsesCustomColor) draftTone.fgCustomColor else draftBackdrop.customColor
                    MonetQuickColorStrip(
                        selected = selectedColor,
                        wallpaperColors = state.wallpaperPaletteColors,
                        fadeColor = fadeColor,
                        onSelect = { color ->
                            if (fgUsesCustomColor) {
                                draftTone = draftTone.copy(fgCustomColor = color)
                            } else {
                                draftBackdrop = when {
                                    draftBackdrop.isGlass() || draftBackdrop.isOutline() ->
                                        draftBackdrop.copy(glassTint = IconBackdrop.GLASS_TINT_CUSTOM, customColor = color)
                                    else ->
                                        draftBackdrop.copy(brandMode = IconBackdrop.BRAND_MODE_CUSTOM, customColor = color)
                                }
                                if (draftBackdrop.style == IconBackdrop.STYLE_BRAND &&
                                    (draftTone.fgStyle == IconTone.FG_AUTO || draftTone.fgStyle == IconTone.FG_MONO_WHITE || draftTone.fgStyle == IconTone.FG_MONO_CHARCOAL)
                                ) {
                                    val bright = IconBackdrop.relativeLuminance(color) > 0.56
                                    draftTone = draftTone.copy(fgStyle = if (bright) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE)
                                }
                            }
                            customized = true
                        },
                    )
                }

                OrangeText(
                    "前景材质",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                )
                val displayedFg = if (!draftBackdrop.hasPlate() && draftTone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else draftTone.fgStyle
                BackdropChoiceRow(
                    if (draftBackdrop.hasPlate()) FOREGROUND_MATERIALS else NO_PLATE_FOREGROUND_MATERIALS,
                    displayedFg,
                ) { fg ->
                    draftTone = draftTone.copy(fgStyle = fg)
                    customized = true
                }

                if (draftTone.fgStyle == IconTone.FG_DUOTONE) {
                    Spacer(Modifier.height(6.dp))
                    DuotonePaletteStrip(
                        selectedStart = draftTone.fgCustomColor,
                        selectedEnd = draftTone.fgSecondaryColor,
                        fadeColor = fadeColor,
                        onSelect = { pal ->
                            draftTone = draftTone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor)
                            customized = true
                        },
                    )
                }

                Spacer(Modifier.height(6.dp))
                val effFg = draftTone.resolvedFgStyle(draftBackdrop)
                if (draftTone.isOutlineStyle() || effFg >= IconTone.FG_FROSTED_WHITE) {
                    BackdropSlider(
                        label = if (draftTone.isOutlineStyle()) "线条粗细" else "材质浓度",
                        value = draftTone.fgTint,
                        defaultValue = IconTone.DEFAULT_FG_TINT,
                    ) {
                        draftTone = draftTone.copy(fgTint = it)
                        customized = true
                    }
                }
                BackdropSlider("前景立体", draftTone.fgEmboss, 0) {
                    draftTone = draftTone.copy(fgEmboss = it)
                    customized = true
                }
                BackdropSlider("霓虹辉光", draftTone.fgGlow, 0) {
                    draftTone = draftTone.copy(fgGlow = it)
                    customized = true
                }
                val defShadow = if (draftBackdrop.hasPlate()) IconBackdrop.defaultFgShadow(draftBackdrop.style) else 0
                BackdropSlider("前景投影", draftTone.resolvedFgShadow(draftBackdrop), defShadow) {
                    draftTone = draftTone.copy(fgShadow = it)
                    customized = true
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TONE_PRESETS.forEachIndexed { idx, preset ->
                        val chosen = if (idx == 0) {
                            draftTone.isColorDefault && draftTone.scale == IconTone.DEFAULT_SCALE
                        } else {
                            draftTone.brightness == preset.tone.brightness &&
                                draftTone.warmth == preset.tone.warmth &&
                                draftTone.saturation == preset.tone.saturation &&
                                draftTone.contrast == preset.tone.contrast
                        }
                        OrangeChip(
                            label = preset.name,
                            selected = chosen,
                            onClick = {
                                draftTone = draftTone.copy(
                                    scale = if (idx == 0) IconTone.DEFAULT_SCALE else draftTone.scale,
                                    brightness = preset.tone.brightness,
                                    warmth = preset.tone.warmth,
                                    saturation = preset.tone.saturation,
                                    contrast = preset.tone.contrast,
                                )
                                customized = true
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ToneSliderRow(
                    "大小",
                    "${draftTone.scale}%",
                    draftTone.scale.toFloat(),
                    IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
                    IconTone.DEFAULT_SCALE.toFloat(),
                ) {
                    draftTone = draftTone.copy(scale = it.roundToInt())
                    customized = true
                }
                ToneSliderRow(
                    "亮度",
                    "${if (draftTone.brightness > 0) "+" else ""}${draftTone.brightness}",
                    draftTone.brightness.toFloat(),
                    -30f..30f,
                    0f,
                ) {
                    draftTone = draftTone.copy(brightness = it.roundToInt())
                    customized = true
                }
                ToneSliderRow(
                    "冷暖",
                    if (draftTone.warmth == 0) "0" else if (draftTone.warmth < 0) "冷 ${-draftTone.warmth}" else "暖 ${draftTone.warmth}",
                    draftTone.warmth.toFloat(),
                    -40f..40f,
                    0f,
                ) {
                    draftTone = draftTone.copy(warmth = it.roundToInt())
                    customized = true
                }
                ToneSliderRow(
                    "饱和度",
                    "${draftTone.saturation}%",
                    draftTone.saturation.toFloat(),
                    0f..160f,
                    100f,
                ) {
                    draftTone = draftTone.copy(saturation = it.roundToInt())
                    customized = true
                }
                ToneSliderRow(
                    "对比度",
                    "${if (draftTone.contrast > 0) "+" else ""}${draftTone.contrast}",
                    draftTone.contrast.toFloat(),
                    -30f..30f,
                    0f,
                ) {
                    draftTone = draftTone.copy(contrast = it.roundToInt())
                    customized = true
                }
            }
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
                    state.saveSingleStyle(target.key, draftBackdrop, draftTone)
                },
                style = OrangeButtonStyle.Primary,
                modifier = Modifier.weight(1.3f),
            ) {
                OrangeText("保存此图标", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ClassicSingleToneSheet(state: ToastAppState, target: SingleToneTarget) {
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
