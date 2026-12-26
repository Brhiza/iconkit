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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeSlider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

private val STAGE_LIGHT_PRIMARY = Color(0xFF1F242D)
private val STAGE_LIGHT_SECONDARY = Color(0xFF566070)

/** Single luminance threshold used to choose light/dark foreground contrast across appearance controls. */
internal object ColorContrastPolicy {
    fun isBright(argb: Int): Boolean = IconBackdrop.relativeLuminance(argb) > 0.56
}

internal fun formatAngleLabel(angle: Int): String = when (((angle % 360) + 360) % 360) {
    0 -> "0° 上"
    45 -> "45° 右上"
    90 -> "90° 右"
    135 -> "135° 右下"
    180 -> "180° 下"
    225 -> "225° 左下"
    270 -> "270° 左"
    315 -> "315° 左上"
    else -> "${((angle % 360) + 360) % 360}°"
}

/** Shared list of up to 9 real sample icons for preview stages and recipe miniatures. */
internal fun studioSampleIconOptions(state: ToastAppState): List<Pair<String, String>> {
    val preferredSpecs = listOf(
        "iconbe3df197" to "微信",
        "icon9b94ba82" to "支付宝",
        "icon2613de68" to "B站",
        "icona348903a" to "网易云",
        "cn_douyin" to "抖音",
        "iconb9b8465e" to "知乎",
        "cn_meituan" to "美团",
        "cn_red" to "小红书",
        "icone350847b" to "高德",
    )
    val found = ArrayList<Pair<String, String>>(9)
    for ((id, label) in preferredSpecs) {
        if (state.hasIcon(id)) {
            found.add("t/$id" to label)
        }
    }
    if (found.isEmpty()) {
        state.library.asSequence().filter { !it.officialOnly }.take(9).forEach {
            found.add("t/${it.id}" to it.shortLabel)
        }
    }
    if (found.isEmpty()) {
        found.add("t/toast_self" to "自身")
    }
    return found
}

@Composable
internal fun BackdropSectionTitle(label: String) {
    OrangeText(
        label,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = OrangeTheme.colors.textPrimary,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackdropChoiceRow(options: List<Pair<String, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { (label, value) ->
            OrangeChip(
                label = label,
                selected = selected == value,
                onClick = { onSelect(value) },
                minHeight = 32.dp,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackdropColorSwatches(selected: Int, onSelect: (Int) -> Unit) {
    val colors = OrangeTheme.colors
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BRAND_COLORS.forEach { (label, value) ->
            val checked = selected == value
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .selectable(selected = checked, role = Role.RadioButton, onClick = { onSelect(value) })
                    .semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Box(Modifier.size(34.dp).border(2.dp, colors.textPrimary, CircleShape))
                }
                Box(
                    Modifier
                        .size(26.dp)
                        .background(Color(value), CircleShape)
                        .border(1.dp, colors.textPrimary.copy(alpha = .20f), CircleShape),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackdropColorPicker(
    selected: Int,
    defaultColor: Int = IconBackdrop.DEFAULT_CUSTOM_COLOR,
    wallpaperColors: List<Int> = emptyList(),
    compact: Boolean = false,
    onSelect: (Int) -> Unit,
) {
    val colors = OrangeTheme.colors
    val hsv = remember(selected) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(selected, it) }
    }
    val defHsv = remember(defaultColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(defaultColor, it) }
    }
    var savedHue by remember { mutableFloatStateOf(hsv[0]) }
    var expandHsv by remember(compact) { mutableStateOf(!compact) }
    LaunchedEffect(selected) {
        if (hsv[1] > 0.02f) savedHue = hsv[0]
    }
    val displayHue = if (hsv[1] > 0.02f) hsv[0] else savedHue

    Column(modifier = Modifier.fillMaxWidth()) {
        if (wallpaperColors.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrangeText(
                    "壁纸取色",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textSecondary,
                )
                wallpaperColors.forEachIndexed { idx, value ->
                    val checked = selected == value
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .selectable(selected = checked, role = Role.RadioButton, onClick = {
                                val nextHsv = FloatArray(3)
                                android.graphics.Color.colorToHSV(value, nextHsv)
                                if (nextHsv[1] > 0.02f) savedHue = nextHsv[0]
                                onSelect(value)
                            })
                            .semantics { contentDescription = "壁纸色 ${idx + 1}" },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (checked) {
                            Box(Modifier.size(28.dp).border(2.dp, colors.textPrimary, CircleShape))
                        }
                        Box(
                            Modifier
                                .size(22.dp)
                                .background(Color(value), CircleShape)
                                .border(1.dp, colors.textPrimary.copy(alpha = .24f), CircleShape),
                        )
                    }
                }
            }
        }
        BackdropColorSwatches(selected) { swatch ->
            val nextHsv = FloatArray(3)
            android.graphics.Color.colorToHSV(swatch, nextHsv)
            if (nextHsv[1] > 0.02f) savedHue = nextHsv[0]
            onSelect(swatch)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compact) Modifier.clickable { expandHsv = !expandHsv } else Modifier)
                .padding(top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(18.dp)
                    .background(Color(selected), CircleShape)
                    .border(1.dp, colors.textPrimary.copy(alpha = .24f), CircleShape),
            )
            OrangeText(
                if (compact) "自调色值 ${String.format("#%06X", selected and 0xFFFFFF)}"
                else String.format("#%06X", selected and 0xFFFFFF),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (compact) colors.primary else colors.textSecondary,
                modifier = if (compact) Modifier.weight(1f) else Modifier,
            )
            if (compact) {
                if (expandHsv) ToastChevronUpIcon(size = 14.dp, tint = colors.primary)
                else ToastChevronDownIcon(size = 14.dp, tint = colors.primary)
            }
        }
        if (expandHsv) {
            ToneSliderRow("色相", "${displayHue.roundToInt()}°", displayHue, 0f..360f, defHsv[0]) { h ->
                savedHue = h
                onSelect(android.graphics.Color.HSVToColor(floatArrayOf(h, hsv[1].coerceAtLeast(0.08f), hsv[2].coerceAtLeast(0.10f))))
            }
            ToneSliderRow("饱和度", "${(hsv[1] * 100f).roundToInt()}%", hsv[1] * 100f, 0f..100f, defHsv[1] * 100f) { s ->
                onSelect(android.graphics.Color.HSVToColor(floatArrayOf(displayHue, s / 100f, hsv[2])))
            }
            ToneSliderRow("明度", "${(hsv[2] * 100f).roundToInt()}%", hsv[2] * 100f, 10f..100f, defHsv[2] * 100f) { v ->
                onSelect(android.graphics.Color.HSVToColor(floatArrayOf(displayHue, hsv[1], v / 100f)))
            }
        }
    }
}

@Composable
internal fun BackdropCheckbox(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = modifier.clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrangeCheckbox(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(8.dp))
        OrangeText(label, fontSize = 13.sp, color = OrangeTheme.colors.textPrimary)
    }
}

@Composable
internal fun BackdropSlider(
    label: String,
    value: Int,
    defaultValue: Int,
    range: IntRange = 0..100,
    onChange: (Int) -> Unit,
) {
    ToneSliderRow(
        label = label,
        valueText = "$value%",
        value = value.toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        defaultValue = defaultValue.toFloat(),
    ) { onChange(it.roundToInt()) }
}

@Composable
internal fun ToneSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float,
    onChange: (Float) -> Unit,
) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrangeText(
            label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(64.dp),
        )
        OrangeSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            bipolarCenter = defaultValue,
            onDoubleTapReset = { onChange(defaultValue) },
            modifier = Modifier.weight(1f),
        )
        OrangeText(
            valueText,
            fontSize = 12.sp,
            color = colors.textSecondary,
            textAlign = TextAlign.End,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(62.dp),
        )
    }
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
    val resolvedTintLabel = when (displayedFg) {
        IconTone.FG_LINE_NEON -> "线条粗细"
        IconTone.FG_DUOTONE_REMAP -> "复古扫描线"
        IconTone.FG_METAL_REMAP -> "金属光泽"
        IconTone.FG_ACCENT_REMAP -> "点睛鲜艳"
        IconTone.FG_STICKER_BORDER -> "边框浓淡"
        IconTone.FG_DOT_MATRIX -> "灯珠亮度"
        else -> tintLabel
    }
    val resolvedEmbossLabel = when (displayedFg) {
        IconTone.FG_LINE_NEON -> "灯管白芯"
        IconTone.FG_DUOTONE_REMAP -> "像素锐度"
        IconTone.FG_METAL_REMAP -> "拉丝浮雕"
        IconTone.FG_ACCENT_REMAP -> "壳体层次"
        IconTone.FG_STICKER_BORDER -> "镭射光泽"
        IconTone.FG_DOT_MATRIX -> "点阵锐度"
        else -> embossLabel
    }
    val resolvedGlowLabel = when (displayedFg) {
        IconTone.FG_LINE_NEON -> "霓虹辉光"
        IconTone.FG_DUOTONE_REMAP -> "荧光余辉"
        IconTone.FG_METAL_REMAP -> "边缘微光"
        IconTone.FG_ACCENT_REMAP -> "按键微光"
        IconTone.FG_STICKER_BORDER -> "贴纸辉光"
        IconTone.FG_DOT_MATRIX -> "灯珠光晕"
        else -> glowLabel
    }
    if (displayedFg != IconTone.FG_ORIGINAL || tone.isOutlineStyle()) {
        BackdropSlider(resolvedTintLabel, tone.fgTint, IconTone.DEFAULT_FG_TINT) {
            onChange(tone.copy(fgTint = it))
        }
    }
    BackdropSlider(resolvedEmbossLabel, tone.fgEmboss, 0) {
        onChange(tone.copy(fgEmboss = it))
    }
    BackdropSlider(resolvedGlowLabel, tone.fgGlow, 0) {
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

@Composable
internal fun DuotonePaletteStrip(
    selectedStart: Int,
    selectedEnd: Int,
    fadeColor: Color,
    palettes: List<DuotonePalette> = DUOTONE_PALETTES,
    onSelect: (DuotonePalette) -> Unit,
) {
    val colors = OrangeTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(palettes, key = { it.name }) { pal ->
                val checked = selectedStart == pal.startColor && selectedEnd == pal.endColor
                Row(
                    modifier = Modifier
                        .clip(G2RoundedCornerShape(16.dp))
                        .background(if (checked) colors.primary.copy(alpha = 0.14f) else colors.buttonGrayFill)
                        .border(
                            width = if (checked) 1.5.dp else 1.dp,
                            color = if (checked) colors.primary else colors.divider,
                            shape = G2RoundedCornerShape(16.dp),
                        )
                        .clickable { onSelect(pal) }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(pal.startColor), Color(pal.endColor))))
                            .border(1.dp, colors.textPrimary.copy(alpha = 0.2f), CircleShape),
                    )
                    OrangeText(
                        pal.name,
                        fontSize = 11.sp,
                        fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                        color = if (checked) colors.primary else colors.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(18.dp)
                .height(30.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, fadeColor))),
        )
    }
}

@Composable
internal fun MonetQuickColorStrip(
    selected: Int,
    wallpaperColors: List<Int>,
    fadeColor: Color,
    onSelect: (Int) -> Unit,
) {
    val colors = OrangeTheme.colors
    val palette = remember(wallpaperColors) {
        buildList {
            wallpaperColors.forEachIndexed { idx, c -> add("壁纸色 ${idx + 1}" to c) }
            MONET_QUICK_COLORS.forEach { (label, c) ->
                if (none { it.second == c }) add(label to c)
            }
        }
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(palette, key = { "${it.first}_${it.second}" }) { (label, value) ->
                val checked = selected == value
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .selectable(selected = checked, role = Role.RadioButton, onClick = { onSelect(value) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (checked) {
                        Box(Modifier.size(28.dp).border(2.dp, colors.textPrimary, CircleShape))
                    }
                    Box(
                        Modifier
                            .size(22.dp)
                            .background(Color(value), CircleShape)
                            .border(1.dp, colors.textPrimary.copy(alpha = 0.24f), CircleShape),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(18.dp)
                .height(32.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, fadeColor))),
        )
    }
}

/** Shared foreground material chips with complete single/dual/metal color pickers. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ForegroundMaterialSection(
    state: ToastAppState,
    tone: IconTone,
    hasPlate: Boolean,
    fadeColor: Color,
    title: String = "前景材质",
    onUpdateTone: (IconTone) -> Unit,
) {
    var editFgEnd by remember(tone.fgStyle) { mutableStateOf(false) }
    BackdropSectionTitle(title)
    val displayedFg = if (!hasPlate && tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle
    BackdropChoiceRow(
        foregroundMaterialsForPack(hasPlate),
        displayedFg,
    ) { fg ->
        val next = when (fg) {
            IconTone.FG_LINE_NEON -> tone.copy(fgStyle = fg, fgTint = 50, fgEmboss = if (tone.fgEmboss == 0) 55 else tone.fgEmboss, fgGlow = if (tone.fgGlow == 0) 68 else tone.fgGlow)
            IconTone.FG_DUOTONE_REMAP -> if (tone.fgStyle == fg) tone else tone.copy(fgStyle = fg, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFF4EFE6.toInt(), fgTint = 0)
            IconTone.FG_METAL_REMAP -> if (tone.fgStyle == fg) tone else tone.copy(fgStyle = fg, fgCustomColor = 0xFFE6C173.toInt(), fgSecondaryColor = 0xFF14161B.toInt(), fgTint = 56)
            IconTone.FG_ACCENT_REMAP -> if (tone.fgStyle == fg) tone else tone.copy(fgStyle = fg, fgCustomColor = 0xFFE85B20.toInt(), fgSecondaryColor = 0xFFEAE7E0.toInt(), fgTint = 66)
            IconTone.FG_STICKER_BORDER -> if (tone.fgStyle == fg) tone else tone.copy(fgStyle = fg, fgCustomColor = 0xFF7DD3FC.toInt(), fgSecondaryColor = 0xFFFF7CE5.toInt(), fgTint = 100, fgEmboss = 72, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 100)
            IconTone.FG_DOT_MATRIX -> if (tone.fgStyle == fg) tone else tone.copy(fgStyle = fg, fgCustomColor = 0xFF38BDF8.toInt(), fgSecondaryColor = 0xFF0B0E14.toInt(), fgTint = 78, fgEmboss = 52, fgGlow = 46, colorHarmony = IconTone.HARMONY_NONE, colorHarmonyStrength = 0)
            else -> tone.copy(fgStyle = fg)
        }
        onUpdateTone(next)
    }
    when {
        tone.fgStyle == IconTone.FG_MONO_CUSTOM || tone.fgStyle == IconTone.FG_OUTLINE_CUSTOM -> {
            BackdropColorPicker(
                selected = tone.fgCustomColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateTone(tone.copy(fgCustomColor = color))
            }
        }
        tone.fgStyle == IconTone.FG_LINE_NEON && tone.colorHarmony == IconTone.HARMONY_WALLPAPER -> {
            Spacer(Modifier.height(4.dp))
            DuotonePaletteStrip(
                selectedStart = tone.fgCustomColor,
                selectedEnd = tone.fgSecondaryColor,
                fadeColor = fadeColor,
                palettes = DUOTONE_PALETTES,
                onSelect = { pal ->
                    onUpdateTone(tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor))
                },
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OrangeChip(label = "起色", selected = !editFgEnd, minHeight = 28.dp, onClick = { editFgEnd = false })
                OrangeChip(label = "终色", selected = editFgEnd, minHeight = 28.dp, onClick = { editFgEnd = true })
                OrangeChip(
                    label = "单色对齐",
                    selected = tone.fgSecondaryColor == tone.fgCustomColor,
                    minHeight = 28.dp,
                    onClick = { onUpdateTone(tone.copy(fgSecondaryColor = tone.fgCustomColor)) },
                )
            }
            BackdropColorPicker(
                selected = if (editFgEnd) tone.fgSecondaryColor else tone.fgCustomColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateTone(if (editFgEnd) tone.copy(fgSecondaryColor = color) else tone.copy(fgCustomColor = color))
            }
        }
        tone.fgStyle == IconTone.FG_DUOTONE || tone.fgStyle == IconTone.FG_METAL_RELIEF ||
            tone.fgStyle == IconTone.FG_DUOTONE_REMAP || tone.fgStyle == IconTone.FG_METAL_REMAP ||
            tone.fgStyle == IconTone.FG_ACCENT_REMAP || tone.fgStyle == IconTone.FG_STICKER_BORDER ||
            tone.fgStyle == IconTone.FG_DOT_MATRIX -> {
            val palettes = when (tone.fgStyle) {
                IconTone.FG_METAL_RELIEF -> METAL_RELIEF_PALETTES
                IconTone.FG_DUOTONE_REMAP -> MAC84_PALETTES
                IconTone.FG_METAL_REMAP -> BLACKGOLD_PALETTES
                IconTone.FG_ACCENT_REMAP -> BRAUN_PALETTES
                IconTone.FG_STICKER_BORDER -> STICKER_PALETTES
                IconTone.FG_DOT_MATRIX -> DOTMATRIX_PALETTES
                else -> DUOTONE_PALETTES
            }
            val (firstLabel, secondLabel) = when (tone.fgStyle) {
                IconTone.FG_DUOTONE_REMAP -> "暗部色" to "亮部色"
                IconTone.FG_METAL_REMAP -> "金属色" to "底壳色"
                IconTone.FG_ACCENT_REMAP -> "点睛色" to "外壳色"
                IconTone.FG_STICKER_BORDER -> "边框起色" to "边框终色"
                IconTone.FG_DOT_MATRIX -> "灯珠色" to "面板色"
                else -> "起色" to "终色"
            }
            Spacer(Modifier.height(4.dp))
            DuotonePaletteStrip(
                selectedStart = tone.fgCustomColor,
                selectedEnd = tone.fgSecondaryColor,
                fadeColor = fadeColor,
                palettes = palettes,
                onSelect = { pal ->
                    val next = if (tone.fgStyle == IconTone.FG_STICKER_BORDER) {
                        tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor, colorHarmony = IconTone.HARMONY_NONE, colorHarmonyStrength = 0)
                    } else if (tone.fgStyle == IconTone.FG_DOT_MATRIX) {
                        tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100)
                    } else {
                        tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor)
                    }
                    onUpdateTone(next)
                },
            )
            Spacer(Modifier.height(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (tone.fgStyle == IconTone.FG_DOT_MATRIX) {
                    val mono = tone.colorHarmony == IconTone.HARMONY_WALLPAPER
                    OrangeChip(
                        label = "原彩灯珠",
                        selected = !mono,
                        minHeight = 28.dp,
                        onClick = { onUpdateTone(tone.copy(colorHarmony = IconTone.HARMONY_NONE, colorHarmonyStrength = 0)) },
                    )
                    OrangeChip(
                        label = "单色灯珠",
                        selected = mono,
                        minHeight = 28.dp,
                        onClick = { onUpdateTone(tone.copy(colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100)) },
                    )
                }
                OrangeChip(label = firstLabel, selected = !editFgEnd, minHeight = 28.dp, onClick = { editFgEnd = false })
                OrangeChip(label = secondLabel, selected = editFgEnd, minHeight = 28.dp, onClick = { editFgEnd = true })
                if (tone.fgStyle == IconTone.FG_DUOTONE_REMAP) {
                    OrangeChip(
                        label = "反色互换",
                        selected = false,
                        minHeight = 28.dp,
                        onClick = {
                            onUpdateTone(tone.copy(fgCustomColor = tone.fgSecondaryColor, fgSecondaryColor = tone.fgCustomColor))
                        },
                    )
                } else if (tone.fgStyle == IconTone.FG_STICKER_BORDER) {
                    val holo = tone.colorHarmony == IconTone.HARMONY_CYBER_COOL
                    OrangeChip(
                        label = "幻彩镭射",
                        selected = holo,
                        minHeight = 28.dp,
                        onClick = {
                            onUpdateTone(
                                tone.copy(
                                    colorHarmony = if (holo) IconTone.HARMONY_NONE else IconTone.HARMONY_CYBER_COOL,
                                    colorHarmonyStrength = if (holo) 0 else 100,
                                ),
                            )
                        },
                    )
                }
            }
            BackdropColorPicker(
                selected = if (editFgEnd) tone.fgSecondaryColor else tone.fgCustomColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateTone(if (editFgEnd) tone.copy(fgSecondaryColor = color) else tone.copy(fgCustomColor = color))
            }
        }
    }
}

/** Shared color-harmony selector, intensity slider, and wallpaper anchor swatch picker. */
@Composable
internal fun ColorHarmonySection(
    state: ToastAppState,
    tone: IconTone,
    fadeColor: Color,
    title: String = "氛围色系",
    onUpdateTone: (IconTone) -> Unit,
) {
    val supportsHarmony = tone.fgStyle == IconTone.FG_ORIGINAL ||
        tone.fgStyle == IconTone.FG_AUTO ||
        tone.fgStyle == IconTone.FG_TINTED_GLASS ||
        tone.fgStyle == IconTone.FG_DEBOSSED ||
        tone.fgStyle == IconTone.FG_INK_OUTLINE ||
        tone.fgStyle == IconTone.FG_LINE_NEON
    if (!supportsHarmony) return

    BackdropSectionTitle(title)
    BackdropChoiceRow(COLOR_HARMONIES, tone.colorHarmony) { mode ->
        val anchor = if (mode == IconTone.HARMONY_WALLPAPER) {
            state.wallpaperPaletteColors.firstOrNull() ?: tone.fgCustomColor
        } else {
            tone.fgCustomColor
        }
        onUpdateTone(
            tone.copy(
                colorHarmony = mode,
                fgCustomColor = anchor,
                colorHarmonyStrength = if (mode == IconTone.HARMONY_NONE) 0
                else if (tone.colorHarmonyStrength < 20) 70 else tone.colorHarmonyStrength,
            ),
        )
    }
    if (tone.colorHarmony != IconTone.HARMONY_NONE) {
        BackdropSlider("氛围浓度", tone.colorHarmonyStrength, 70) {
            onUpdateTone(tone.copy(colorHarmonyStrength = it))
        }
        if (tone.colorHarmony == IconTone.HARMONY_WALLPAPER) {
            Spacer(Modifier.height(4.dp))
            MonetQuickColorStrip(
                selected = tone.fgCustomColor,
                wallpaperColors = state.wallpaperPaletteColors,
                fadeColor = fadeColor,
                onSelect = { color ->
                    onUpdateTone(tone.copy(fgCustomColor = color))
                },
            )
        }
    }
}

/** Shared live preview stage for full-screen style/tone studios (5-icon row on phone, 3×3 grid on wide/foldable). */
@Composable
internal fun StudioLivePreviewStage(
    state: ToastAppState,
    icons: List<Pair<String, String>>,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = OrangeTheme.colors
    val stageShape = G2RoundedCornerShape(22.dp)
    val darkText = state.previewBackdropMode == PreviewBackdropMode.LIGHT

    GlassShowcaseSurface(
        state = state,
        allowLiveWindow = false,
        modifier = modifier
            .clip(stageShape)
            .border(1.dp, colors.divider, stageShape),
    ) {
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                icons.forEach { (key, label) ->
                    StudioPreviewIconCell(state = state, key = key, label = label, darkText = darkText, iconSize = 50)
                }
            }
        } else {
            val rows = remember(icons) { icons.chunked(3) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                rows.forEach { rowIcons ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowIcons.forEach { (key, label) ->
                            StudioPreviewIconCell(state = state, key = key, label = label, darkText = darkText, iconSize = 58)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPreviewIconCell(
    state: ToastAppState,
    key: String,
    label: String,
    darkText: Boolean,
    iconSize: Int,
) {
    val textColor = if (darkText) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    Column(
        modifier = Modifier.width((iconSize + 14).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ToastIconImage(
            loader = state.iconLoader,
            key = key,
            tone = state.effectiveToneFor(key),
            size = iconSize.dp,
            backdrop = state.effectiveBackdropFor(key),
        )
        Spacer(Modifier.height(5.dp))
        OrangeText(
            text = label,
            fontSize = if (iconSize >= 56) 11.sp else 10.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = if (darkText) TextStyle.Default else GlassWallpaperLabelStyle,
        )
    }
}

/** Shared horizontal wallpaper mode + harmony action bar for studios. */
@Composable
internal fun StudioWallpaperQuickRow(
    state: ToastAppState,
    activeTag: String,
    fadeColor: Color,
    onPickWallpaper: () -> Unit,
    onApplyWallpaperHarmony: () -> Unit,
) {
    val colors = OrangeTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "active_tag") {
                OrangeText(
                    text = activeTag,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 4.dp),
                )
            }
            item(key = "bg_system") {
                OrangeChip(
                    label = "系统",
                    selected = state.previewBackdropMode == PreviewBackdropMode.SYSTEM,
                    minHeight = 28.dp,
                    onClick = { state.setPreviewBackdropModeValue(PreviewBackdropMode.SYSTEM) },
                )
            }
            item(key = "bg_custom") {
                OrangeChip(
                    label = "相册",
                    selected = state.previewBackdropMode == PreviewBackdropMode.CUSTOM,
                    minHeight = 28.dp,
                    onClick = {
                        if (state.customWallpaperBitmap == null) onPickWallpaper()
                        else state.setPreviewBackdropModeValue(PreviewBackdropMode.CUSTOM)
                    },
                )
            }
            if (state.customWallpaperBitmap != null) {
                item(key = "bg_pick") {
                    OrangeChip(
                        label = "换图",
                        minHeight = 28.dp,
                        onClick = onPickWallpaper,
                    )
                }
            }
            item(key = "bg_preset") {
                OrangeChip(
                    label = "深蓝",
                    selected = state.previewBackdropMode == PreviewBackdropMode.PRESET,
                    minHeight = 28.dp,
                    onClick = { state.setPreviewBackdropModeValue(PreviewBackdropMode.PRESET) },
                )
            }
            item(key = "bg_light") {
                OrangeChip(
                    label = "浅雾",
                    selected = state.previewBackdropMode == PreviewBackdropMode.LIGHT,
                    minHeight = 28.dp,
                    onClick = { state.setPreviewBackdropModeValue(PreviewBackdropMode.LIGHT) },
                )
            }
            if (state.wallpaperPaletteColors.isNotEmpty()) {
                item(key = "harmony") {
                    OrangeChip(
                        label = "随壁纸配色",
                        minHeight = 28.dp,
                        onClick = onApplyWallpaperHarmony,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(18.dp)
                .height(28.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, fadeColor))),
        )
    }
}

/** Shared visual preset card for both GlassStylesPage and ToneStudioPage. */
@Composable
internal fun StudioPresetGridCard(
    loader: IconLoader,
    sampleKey: String,
    label: String,
    backdrop: IconBackdrop?,
    tone: IconTone,
    tuning: GlassIconTuning = GlassIconTuning.EMPTY,
    brandColors: BrandColorTable = BrandColorTable.EMPTY,
    darkStage: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val cardShape = G2RoundedCornerShape(18.dp)
    val stageShape = G2RoundedCornerShape(14.dp)
    val activeBackdrop = backdrop?.takeIf { Product.BACKDROP && it.isEnabled }
    val tuningActive = !tuning.isEmpty && (activeBackdrop != null || !tone.isDefault)
    val brandHint = remember(sampleKey, brandColors) {
        if (!brandColors.isEmpty()) brandColors.colorForKey(sampleKey) else 0
    }
    val tunedBackdrop = remember(sampleKey, activeBackdrop?.cacheKey(), tuning, tuningActive, brandHint) {
        val baseBd = if (activeBackdrop != null && tuningActive) tuning.applyBackdrop(sampleKey, activeBackdrop)
        else activeBackdrop
        if (baseBd != null && baseBd.tintOverride == 0 && brandHint != 0) baseBd.withTintOverride(brandHint)
        else baseBd
    }
    val previewTone = remember(sampleKey, tone.cacheKey(), tunedBackdrop?.cacheKey(), tuning, tuningActive, brandHint) {
        val base = tone.copy(scale = IconTone.DEFAULT_SCALE)
        val tuned = if (tuningActive) tuning.applyTone(sampleKey, base, tunedBackdrop) ?: base else base
        if (tuned.brandHint == 0 && brandHint != 0) tuned.withBrandHint(brandHint) else tuned
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(if (selected) colors.primary.copy(alpha = 0.08f) else colors.cardSurface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.primary else colors.divider,
                shape = cardShape,
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .clip(stageShape)
                .background(if (darkStage) GlassShowcaseBrush else GlassLightShowcaseBrush),
            contentAlignment = Alignment.Center,
        ) {
            ToastIconImage(
                loader = loader,
                key = sampleKey,
                tone = previewTone,
                size = 56.dp,
                backdrop = tunedBackdrop,
            )
        }
        Spacer(Modifier.height(6.dp))
        OrangeText(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) colors.primary else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
        )
    }
}

/** Shared bottom action bar for GlassStylesPage, ToneStudioPage, and AppearanceLiveDock. */
@Composable
internal fun StudioActionBar(
    canReset: Boolean,
    hasDraftChanges: Boolean,
    comparingOriginal: Boolean,
    onReset: () -> Unit,
    onToggleCompare: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
    applyLabel: String = "应用",
) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().height(44.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canReset) {
            OrangeButton(
                onClick = onReset,
                style = OrangeButtonStyle.Secondary,
                minHeight = 36.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                OrangeText("重置", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
            }
        }
        if (hasDraftChanges) {
            OrangeChip(
                label = if (comparingOriginal) "原样" else "对比",
                selected = comparingOriginal,
                minHeight = 36.dp,
                onClick = onToggleCompare,
            )
        }
        Spacer(Modifier.weight(1f))
        OrangeButton(
            onClick = onCancel,
            style = OrangeButtonStyle.Secondary,
            minHeight = 36.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        ) {
            OrangeText("取消", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
        }
        OrangeButton(
            onClick = onApply,
            style = OrangeButtonStyle.Primary,
            minHeight = 36.dp,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
        ) {
            OrangeText(applyLabel, fontSize = 13.sp, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Shared banner card linking to per-icon overrides management. */
@Composable
internal fun StudioOverridesHintCard(
    overrideCount: Int,
    onClick: () -> Unit,
) {
    if (overrideCount <= 0) return
    val colors = OrangeTheme.colors
    Spacer(Modifier.height(8.dp))
    OrangeCard(
        containerColor = colors.primary.copy(alpha = 0.08f),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
        onClick = onClick,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OrangeText(
                "另有 $overrideCount 枚单枚微调优先于全局",
                fontSize = 12.sp,
                color = colors.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            OrangeText("管理", fontSize = 12.sp, color = colors.primary, fontWeight = FontWeight.Bold)
        }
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
