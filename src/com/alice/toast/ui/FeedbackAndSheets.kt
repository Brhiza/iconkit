package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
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
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDialog
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeFilterChip
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeSlider
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import com.orange.ui.OrangeTextArea
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class TonePreset(val name: String, val tone: IconTone)

private val TONE_PRESETS = listOf(
    TonePreset("默认", IconTone.DEFAULT),
    TonePreset("明亮", IconTone(8, -7, 108, 3)),
    TonePreset("冷白", IconTone(4, -18, 100, 2)),
    TonePreset("暖调", IconTone(3, 14, 95, 0)),
    TonePreset("黑白", IconTone(2, 0, 0, 8)),
)

private val BACKDROP_PRESETS = listOf(
    "无底板" to IconBackdrop.NONE,
    "曜石暗" to IconBackdrop.OBSIDIAN_ROUND,
    "浅混搭" to IconBackdrop.LIGHT_ADAPTIVE,
    "澎湃玻璃" to IconBackdrop.HYPER_GLASS,
    "清透原彩" to IconBackdrop.CLEAR_GLASS,
)

private val COMPATIBLE_BACKDROPS = listOf(IconBackdrop.WHITE_CARD, IconBackdrop.SOFT_CARD, IconBackdrop.TINT_CARD)

private val FOREGROUND_MATERIALS = listOf(
    "自动" to IconBackdrop.FG_AUTO,
    "原彩" to IconBackdrop.FG_ORIGINAL,
    "霜白" to IconBackdrop.FG_FROSTED_WHITE,
    "淡彩" to IconBackdrop.FG_TINTED_GLASS,
    "纯白" to IconBackdrop.FG_MONO_WHITE,
)

private data class BackdropShape(val label: String, val corner: Int, val squircle: Boolean = false)

private val CORNER_PRESETS = listOf(
    BackdropShape("小圆角", 14),
    BackdropShape("超椭圆", 25, squircle = true),
    BackdropShape("正圆", 50),
)

private enum class BackdropPreviewBackground(val label: String, val brush: Brush) {
    Ocean("深海", Brush.linearGradient(listOf(Color(0xFF111C49), Color(0xFF164463), Color(0xFF176D77), Color(0xFF101E45)))),
    Light("浅色", SolidColor(Color(0xFFECF0F5))),
    Dark("深色", SolidColor(Color(0xFF141820))),
}

@Composable
private fun rememberSampleKeys(state: ToastAppState): List<String?> {
    val localSample = remember(state.choices) {
        state.choices.values.firstOrNull { it.startsWith("u/") }
    }
    return remember(state.library, localSample) {
        val preferred = listOf("iconbe3df197", "iconc0cc5517", "icon9b94ba82", "cn_red", "cn_meituan", "icon98e57426", "icon23c27238", "icon2613de68")
        val fallback = state.sampleToastKeys(8)
        var fb = 0
        preferred.mapIndexed { i, id ->
            when {
                i == 6 -> {
                    val defOrig = "s_7c5bef4db09e4f29884bbba9eb28469c"
                    if (state.hasOriginalAsset(defOrig)) "s/$defOrig" else state.sampleOriginalKey()
                }
                i == 7 && localSample != null -> localSample
                state.hasIcon(id) -> "t/$id"
                fallback.isNotEmpty() -> fallback[(fb++) % fallback.size]
                else -> null
            }
        }
    }
}

@Composable
internal fun IconBackdropSheet(state: ToastAppState) {
    if (!state.showBackdropSheet) return
    val colors = OrangeTheme.colors
    val initial = state.toneProfile.backdrop
    var style by remember(initial) { mutableIntStateOf(initial.style) }
    var corner by remember(initial) { mutableIntStateOf(initial.corner) }
    var iconScale by remember(initial) { mutableIntStateOf(initial.iconScale) }
    var outerInset by remember(initial) { mutableIntStateOf(initial.outerInset) }
    var official by remember(initial) { mutableStateOf(initial.official) }
    var local by remember(initial) { mutableStateOf(initial.local) }
    var fgStyle by remember(initial) { mutableIntStateOf(initial.fgStyle) }
    var rim by remember(initial) { mutableIntStateOf(initial.rim) }
    var squircle by remember(initial) { mutableStateOf(initial.squircle) }
    var previewBackground by remember { mutableStateOf(BackdropPreviewBackground.Ocean) }

    fun selectPreset(preset: IconBackdrop) {
        style = preset.style
        corner = preset.corner
        iconScale = preset.iconScale
        outerInset = preset.outerInset
        fgStyle = preset.fgStyle
        rim = preset.rim
        squircle = preset.squircle
    }

    val previewBackdrop = remember(style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle) {
        IconBackdrop(style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle)
    }
    val keys = rememberSampleKeys(state)

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showBackdropSheet = false },
        title = "图标底板",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
            ) {
                BackdropPreviewBackground.entries.forEach { option ->
                    OrangeChip(
                        label = option.label,
                        selected = previewBackground == option,
                        onClick = { previewBackground = option },
                        minHeight = 30.dp,
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(16.dp))
                    .background(previewBackground.brush)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (rowIdx in 0..1) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (colIdx in 0..3) {
                            val k = keys[rowIdx * 4 + colIdx]
                            ToastIconImage(
                                loader = state.iconLoader,
                                key = k,
                                tone = state.toneProfile.resolve(k),
                                size = 48.dp,
                                backdrop = if (previewBackdrop.applies(k)) previewBackdrop else null,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BACKDROP_PRESETS.forEach { (label, preset) ->
                    OrangeChip(
                        label = label,
                        selected = style == preset.style,
                        onClick = { selectPreset(preset) },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                COMPATIBLE_BACKDROPS.forEach { preset ->
                    OrangeChip(
                        label = preset.styleName(),
                        selected = style == preset.style,
                        onClick = {
                            style = preset.style
                            fgStyle = preset.fgStyle
                            rim = preset.rim
                        },
                        minHeight = 30.dp,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            if (style != IconBackdrop.STYLE_NONE) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CORNER_PRESETS.forEach { shape ->
                        OrangeChip(
                            label = shape.label,
                            selected = if (shape.corner >= 48) corner >= 48 else corner == shape.corner && squircle == shape.squircle,
                            onClick = {
                                corner = shape.corner
                                squircle = shape.squircle
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                OrangeText("前景材质", fontSize = 12.sp, color = colors.textSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FOREGROUND_MATERIALS.forEach { (label, material) ->
                        OrangeChip(
                            label = label,
                            selected = fgStyle == material,
                            onClick = { fgStyle = material },
                            modifier = Modifier.weight(1f),
                            minHeight = 30.dp,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                }

                ToneSliderRow(
                    label = "圆角",
                    valueText = if (corner >= 48) "正圆" else "$corner%",
                    value = corner.toFloat(),
                    range = IconBackdrop.MIN_CORNER.toFloat()..IconBackdrop.MAX_CORNER.toFloat(),
                    defaultValue = IconBackdrop.DEFAULT_CORNER.toFloat(),
                ) { corner = it.roundToInt() }
                ToneSliderRow(
                    label = "高光棱边",
                    valueText = "$rim%",
                    value = rim.toFloat(),
                    range = 0f..100f,
                    defaultValue = IconBackdrop.defaultRim(style).toFloat(),
                ) { rim = it.roundToInt() }
                ToneSliderRow(
                    label = "图标大小",
                    valueText = "$iconScale%",
                    value = iconScale.toFloat(),
                    range = IconBackdrop.MIN_ICON_SCALE.toFloat()..IconBackdrop.MAX_ICON_SCALE.toFloat(),
                    defaultValue = IconBackdrop.DEFAULT_ICON_SCALE.toFloat(),
                ) { iconScale = it.roundToInt() }
                ToneSliderRow(
                    label = "底板边距",
                    valueText = "$outerInset%",
                    value = outerInset.toFloat(),
                    range = IconBackdrop.MIN_INSET.toFloat()..IconBackdrop.MAX_INSET.toFloat(),
                    defaultValue = IconBackdrop.DEFAULT_INSET.toFloat(),
                ) { outerInset = it.roundToInt() }

                if (corner < 48) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { squircle = !squircle }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OrangeCheckbox(checked = squircle, onCheckedChange = { squircle = it })
                        Spacer(Modifier.width(8.dp))
                        OrangeText("连续曲率（超椭圆）", fontSize = 13.sp, color = colors.textPrimary)
                    }
                }

                Spacer(Modifier.height(6.dp))
                OrangeText("适用来源", fontSize = 12.sp, color = colors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f).clickable { official = !official }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OrangeCheckbox(checked = official, onCheckedChange = { official = it })
                        Spacer(Modifier.width(8.dp))
                        OrangeText("锤子原版", fontSize = 13.sp, color = colors.textPrimary)
                    }
                    Row(
                        modifier = Modifier.weight(1f).clickable { local = !local }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OrangeCheckbox(checked = local, onCheckedChange = { local = it })
                        Spacer(Modifier.width(8.dp))
                        OrangeText("本地图标", fontSize = 13.sp, color = colors.textPrimary)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { state.showBackdropSheet = false },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        state.showBackdropSheet = false
                        state.saveBackdrop(previewBackdrop)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("保存底板", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun GlobalToneSheet(state: ToastAppState) {
    if (!state.showGlobalToneSheet) return
    val colors = OrangeTheme.colors
    val initial = state.toneProfile.global
    var scale by remember(initial) { mutableIntStateOf(initial.scale) }
    var brightness by remember(initial) { mutableIntStateOf(initial.brightness) }
    var warmth by remember(initial) { mutableIntStateOf(initial.warmth) }
    var saturation by remember(initial) { mutableIntStateOf(initial.saturation) }
    var contrast by remember(initial) { mutableIntStateOf(initial.contrast) }
    var official by remember(initial) { mutableStateOf(initial.official) }
    var local by remember(initial) { mutableStateOf(initial.local) }
    var darkBg by remember { mutableStateOf(true) }

    val previewTone = remember(scale, brightness, warmth, saturation, contrast, official, local) {
        IconTone(brightness, warmth, saturation, contrast, scale, official, local)
    }
    val keys = rememberSampleKeys(state)

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showGlobalToneSheet = false },
        title = "全局图标微调",
        headerTrailing = {
            OrangeChip(
                label = if (darkBg) "浅色底" else "深色底",
                onClick = { darkBg = !darkBg },
                minHeight = 30.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(16.dp))
                    .background(if (darkBg) Color(0xFF292C34) else Color(0xFFE6E9ED))
                    .padding(vertical = 10.dp, horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (rowIdx in 0..1) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (colIdx in 0..3) {
                            val k = keys[rowIdx * 4 + colIdx]
                            ToastIconImage(
                                loader = state.iconLoader,
                                key = k,
                                tone = if (previewTone.applies(k)) previewTone else null,
                                size = 44.dp,
                                backdrop = state.toneProfile.resolveBackdrop(k),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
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
            ToneSliderRow("大小", "$scale%", scale.toFloat(), 70f..150f, 100f) { scale = it.roundToInt() }
            ToneSliderRow("亮度", "${if (brightness > 0) "+" else ""}$brightness", brightness.toFloat(), -30f..30f, 0f) { brightness = it.roundToInt() }
            ToneSliderRow("冷暖", if (warmth == 0) "0" else if (warmth < 0) "冷 ${-warmth}" else "暖 $warmth", warmth.toFloat(), -40f..40f, 0f) { warmth = it.roundToInt() }
            ToneSliderRow("饱和度", "$saturation%", saturation.toFloat(), 0f..160f, 100f) { saturation = it.roundToInt() }
            ToneSliderRow("对比度", "${if (contrast > 0) "+" else ""}$contrast", contrast.toFloat(), -30f..30f, 0f) { contrast = it.roundToInt() }

            Spacer(Modifier.height(6.dp))
            OrangeText("同时应用于其他来源（默认仅吐司原创）", fontSize = 12.sp, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f).clickable { official = !official }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = official, onCheckedChange = { official = it })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("锤子原版", fontSize = 13.sp, color = colors.textPrimary)
                }
                Row(
                    modifier = Modifier.weight(1f).clickable { local = !local }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = local, onCheckedChange = { local = it })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("本地图标", fontSize = 13.sp, color = colors.textPrimary)
                }
            }

            if (state.toneProfile.overrideCount() > 0) {
                Spacer(Modifier.height(6.dp))
                OrangeCard(
                    containerColor = colors.primary.copy(alpha = 0.08f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    onClick = {
                        state.showGlobalToneSheet = false
                        state.showOverrideListSheet = true
                    },
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OrangeText(
                            "另有 ${state.toneProfile.overrideCount()} 枚单枚微调优先于全局",
                            fontSize = 12.sp,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        OrangeText("管理", fontSize = 12.sp, color = colors.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { state.showGlobalToneSheet = false },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        state.showGlobalToneSheet = false
                        state.saveGlobalTone(previewTone)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("保存全局", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun SingleToneSheet(state: ToastAppState) {
    val target = state.singleToneTarget ?: return
    val colors = OrangeTheme.colors
    val existing = state.toneProfile.overrides[target.key]
    val fallback = if (state.toneProfile.global.applies(target.key)) state.toneProfile.global else IconTone.DEFAULT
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
    val refKey = remember(state.library, target.key) {
        state.sampleToastKeys(4).firstOrNull { it != target.key } ?: target.key
    }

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(18.dp))
                    .background(if (darkBg) Color(0xFF292C34) else Color(0xFFE6E9ED))
                    .padding(vertical = 14.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(
                        state.iconLoader,
                        refKey,
                        state.toneProfile.resolve(refKey),
                        68.dp,
                        backdrop = state.toneProfile.resolveBackdrop(refKey),
                    )
                    Spacer(Modifier.height(6.dp))
                    OrangeText("参考（全局）", fontSize = 11.sp, color = if (darkBg) Color(0xFFD7D9DF) else colors.textSecondary)
                }
                Box(modifier = Modifier.width(1.dp).height(68.dp).background(if (darkBg) Color(0x33FFFFFF) else Color(0x22000000)))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(
                        state.iconLoader,
                        target.key,
                        previewTone,
                        68.dp,
                        backdrop = state.toneProfile.resolveBackdrop(target.key),
                    )
                    Spacer(Modifier.height(6.dp))
                    OrangeText("当前（实时）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (darkBg) Color.White else colors.textPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))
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
            ToneSliderRow("大小", "$scale%", scale.toFloat(), 70f..150f, 100f) { scale = it.roundToInt() }
            ToneSliderRow("亮度", "${if (brightness > 0) "+" else ""}$brightness", brightness.toFloat(), -30f..30f, 0f) { brightness = it.roundToInt() }
            ToneSliderRow("冷暖", if (warmth == 0) "0" else if (warmth < 0) "冷 ${-warmth}" else "暖 $warmth", warmth.toFloat(), -40f..40f, 0f) { warmth = it.roundToInt() }
            ToneSliderRow("饱和度", "$saturation%", saturation.toFloat(), 0f..160f, 100f) { saturation = it.roundToInt() }
            ToneSliderRow("对比度", "${if (contrast > 0) "+" else ""}$contrast", contrast.toFloat(), -30f..30f, 0f) { contrast = it.roundToInt() }

            Spacer(Modifier.height(14.dp))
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
}

@Composable
private fun ToneSliderRow(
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
        OrangeText(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, modifier = Modifier.width(56.dp))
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
            modifier = Modifier.width(48.dp),
        )
    }
}

@Composable
internal fun OverrideListSheet(state: ToastAppState) {
    if (!state.showOverrideListSheet) return
    val colors = OrangeTheme.colors
    val overrides = state.toneProfile.overrides.entries.toList()

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showOverrideListSheet = false },
        title = "单枚微调列表（${overrides.size}）",
        headerTrailing = if (overrides.isNotEmpty()) {
            {
                OrangeChip(
                    label = "全部恢复",
                    onClick = {
                        state.showOverrideListSheet = false
                        state.clearAllSingleTones()
                    },
                    minHeight = 30.dp,
                )
            }
        } else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp)) {
            if (overrides.isEmpty()) {
                OrangeText(
                    "还没有单独微调的图标。\n在「图库」或「本机」点开任意图标即可单独调整。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(overrides, key = { it.key }) { (key, tone) ->
                        val name = state.labelForKey(key)
                        OrangeCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                ToastIconImage(
                                    state.iconLoader,
                                    key,
                                    tone,
                                    42.dp,
                                    backdrop = state.toneProfile.resolveBackdrop(key),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    OrangeText(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                    OrangeText(tone.summary(), fontSize = 11.sp, color = colors.textSecondary)
                                }
                                OrangeButton(
                                    onClick = {
                                        state.showOverrideListSheet = false
                                        state.singleToneTarget = SingleToneTarget(key, name)
                                    },
                                    style = OrangeButtonStyle.Secondary,
                                    minHeight = 32.dp,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                ) {
                                    OrangeText("编辑", fontSize = 12.sp, color = colors.buttonGrayText)
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(G2RoundedCornerShape(10.dp))
                                        .background(colors.destructive.copy(alpha = 0.12f))
                                        .clickable { state.clearSingleTone(key) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ToastTrashIcon(size = 16.dp, tint = colors.destructive)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RedrawSheet(state: ToastAppState) {
    val target = state.redrawTarget ?: return
    val colors = OrangeTheme.colors
    val existing = remember(target.iconId, target.component) {
        state.redrawStore.find(target.iconId, target.component)
    }
    val chosen = remember(target.iconId, target.component) {
        mutableStateListOf<String>().apply { existing?.reasons?.let(::addAll) }
    }
    var note by remember(target.iconId, target.component) { mutableStateOf(existing?.note.orEmpty()) }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.redrawTarget = null },
        title = "不满意 · 建议重绘",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            OrangeText(
                (if (target.appLabel.isEmpty()) "" else "${target.appLabel} · ") + "${target.iconName}（${Product.NAME}）",
                fontSize = 12.sp,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(16.dp))
                    .background(colors.buttonGrayFill)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (target.component.isNotEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LauncherDrawableImage(target.component, 60.dp, loader = state.iconLoader)
                        Spacer(Modifier.height(6.dp))
                        OrangeText("本机原图标", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    OrangeText("→", fontSize = 16.sp, color = colors.textTertiary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(state.iconLoader, "t/${target.iconId}", null, 60.dp, fullRes = true)
                    Spacer(Modifier.height(6.dp))
                    OrangeText("当前吐司图", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }
            }

            Spacer(Modifier.height(14.dp))
            OrangeText("选择原因（可多选）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RedrawStore.REASONS.forEach { reason ->
                    val active = reason in chosen
                    OrangeFilterChip(
                        label = reason,
                        selected = active,
                        onSelectedChange = { if (it) chosen.add(reason) else chosen.remove(reason) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            OrangeTextArea(
                value = note,
                onValueChange = { if (it.length <= 120) note = it },
                label = "补充说明（选填）",
                placeholder = "例如哪里不像、希望怎么重绘",
                minLines = 2,
                maxLines = 4,
                maxLength = 120,
            )

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = {
                        if (state.saveRedraw(target.iconId, target.iconName, target.component, target.appLabel, chosen.toList(), note)) {
                            state.redrawTarget = null
                            state.toast("已加入「反馈」的重绘建议清单")
                        }
                    },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText(if (existing != null) "更新标记" else "加入待反馈", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        if (state.saveRedraw(target.iconId, target.iconName, target.component, target.appLabel, chosen.toList(), note)) {
                            state.redrawTarget = null
                            state.feedbackSession = FeedbackSession(redrawOnly = true)
                        }
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.1f),
                ) {
                    OrangeText("直接发邮件", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            if (existing != null) {
                Spacer(Modifier.height(8.dp))
                OrangeButton(
                    onClick = {
                        state.removeRedraw(existing.key())
                        state.redrawTarget = null
                        state.toast("已移除重绘标记")
                    },
                    style = OrangeButtonStyle.Destructive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("取消这条重绘标记", color = colors.destructive, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun FeedbackSheet(
    state: ToastAppState,
    onRequestSaveZip: (File) -> Unit,
) {
    val session = state.feedbackSession ?: return
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(session) { state.ensureAppsLoaded() }

    val allApps = remember(state.apps) {
        state.apps?.entries?.filter { !state.apps!!.stale.contains(it.id) }.orEmpty()
    }
    val allRedraws = state.redrawItems

    val selectedApps = remember(session, allApps) {
        mutableStateListOf<String>().apply {
            val focused = session.focusedAppId
            if (focused != null) {
                if (allApps.any { it.id == focused }) add(focused)
            } else if (!session.redrawOnly) {
                allApps.forEach { if (it.auto || it.toast == null) add(it.id) }
            }
        }
    }
    val selectedRedraws = remember(session, allRedraws) {
        mutableStateListOf<String>().apply { allRedraws.forEach { add(it.key()) } }
    }
    var filter by remember(session) {
        val focusedApp = session.focusedAppId?.let { id -> allApps.firstOrNull { it.id == id } }
        mutableIntStateOf(
            when {
                session.redrawOnly -> 2
                focusedApp != null -> when {
                    focusedApp.toast == null -> 0
                    focusedApp.auto -> 1
                    else -> 3
                }
                allApps.any { it.toast == null } -> 0
                allRedraws.isNotEmpty() -> 2
                else -> 3
            },
        )
    }
    var query by remember { mutableStateOf("") }
    var previewDisplay by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val missingCount = remember(allApps) { allApps.count { it.toast == null } }
    val autoCount = remember(allApps) { allApps.count { it.auto } }
    val q = query.trim().lowercase(Locale.ROOT)
    val tabs = listOf("待适配 $missingCount", "按包名 $autoCount", "重绘 ${allRedraws.size}", "全部 ${allApps.size}")
    val totalSelected = selectedApps.size + selectedRedraws.size

    fun sendFeedback(asZip: Boolean) {
        if (totalSelected == 0 || busy) return
        busy = true
        val appsSnap = allApps.filter { it.id in selectedApps }
        val redrawSnap = allRedraws.filter { it.key() in selectedRedraws }
        val choicesSnap = state.choices.toMap()
        val preferSnap = state.preferOriginals
        scope.launch {
            try {
                val packed = withContext(Dispatchers.IO) {
                    val report = Feedback.buildReportJson(ctx, appsSnap, redrawSnap, choicesSnap, preferSnap)
                    Feedback.packZip(ctx, report)
                }
                busy = false
                if (packed.missingIcons > 0) state.toast("${packed.missingIcons} 个入口的原图标读取失败")
                if (asZip) {
                    onRequestSaveZip(packed.file)
                } else {
                    val intent = Feedback.buildMailIntent(ctx, packed.file, appsSnap.size, redrawSnap.size)
                    try { ctx.startActivity(intent) }
                    catch (_: Exception) {
                        state.toast("无法打开邮箱，改为导出 ZIP 文件")
                        onRequestSaveZip(packed.file)
                    }
                }
            } catch (_: Exception) {
                busy = false
                state.toast("反馈打包失败，请检查存储空间")
            }
        }
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { if (!busy) state.feedbackSession = null },
        title = if (previewDisplay != null) "发送内容预览" else if (session.redrawOnly) "重绘建议" else "反馈中心",
        headerTrailing = {
            OrangeChip(
                label = if (previewDisplay != null) "返回" else "预览",
                enabled = !busy && (previewDisplay != null || totalSelected > 0),
                minHeight = 30.dp,
                onClick = {
                    if (previewDisplay != null) {
                        previewDisplay = null
                    } else {
                        busy = true
                        val appsSnap = allApps.filter { it.id in selectedApps }
                        val redrawSnap = allRedraws.filter { it.key() in selectedRedraws }
                        val choicesSnap = state.choices.toMap()
                        val preferSnap = state.preferOriginals
                        scope.launch {
                            try {
                                previewDisplay = withContext(Dispatchers.IO) {
                                    val report = Feedback.buildReportJson(ctx, appsSnap, redrawSnap, choicesSnap, preferSnap)
                                    Feedback.buildPreviewText(report)
                                }
                            } catch (_: Exception) {
                                state.toast("生成预览失败，请重试")
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
            val activePreview = previewDisplay
            if (activePreview != null) {
                OrangeText(
                    "离线 ZIP，仅含所选入口、重绘原因与对应原图标，不含账号或设备标识。",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 140.dp, max = 340.dp)
                        .clip(G2RoundedCornerShape(14.dp))
                        .background(colors.buttonGrayFill)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    OrangeText(activePreview, fontSize = 11.sp, color = colors.textPrimary)
                }
            } else {
                OrangeSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "搜索应用、包名或图标名",
                    useGlass = false,
                )
                Spacer(Modifier.height(8.dp))
                OrangeScrollableTabRow(
                    tabs = tabs,
                    selectedIndex = filter,
                    onTabSelected = { filter = it },
                    contentPadding = PaddingValues(0.dp),
                )
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 120.dp, max = 330.dp).orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (filter == 2) {
                        val shown = allRedraws.filter {
                            ("${it.iconName} ${it.appLabel} ${it.iconId} ${it.component} ${it.summaryText()}").lowercase(Locale.ROOT).contains(q)
                        }
                        items(shown, key = { it.key() }) { item ->
                            val checked = item.key() in selectedRedraws
                            OrangeCard(
                                containerColor = if (checked) colors.primary.copy(alpha = 0.08f) else colors.cardSurface,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { if (checked) selectedRedraws.remove(item.key()) else selectedRedraws.add(item.key()) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ToastIconImage(state.iconLoader, "t/${item.iconId}", null, 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OrangeText(item.iconName + if (item.appLabel.isEmpty()) "" else " · ${item.appLabel}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        OrangeText(item.summaryText(), fontSize = 11.sp, color = colors.primary)
                                    }
                                    OrangeCheckbox(checked = checked, onCheckedChange = {
                                        if (it) selectedRedraws.add(item.key()) else selectedRedraws.remove(item.key())
                                    })
                                }
                            }
                        }
                    } else {
                        val shown = allApps.filter {
                            val match = filter == 3 || (if (filter == 1) it.auto else it.toast == null)
                            match && it.keywords.contains(q)
                        }
                        items(shown, key = { it.id }) { app ->
                            val checked = app.id in selectedApps
                            OrangeCard(
                                containerColor = if (checked) colors.primary.copy(alpha = 0.08f) else colors.cardSurface,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { if (checked) selectedApps.remove(app.id) else selectedApps.add(app.id) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val iconKey = state.choices[app.id] ?: app.key(state.preferOriginals)
                                    if (iconKey != null) {
                                        ToastIconImage(state.iconLoader, iconKey, null, 36.dp)
                                    } else {
                                        LauncherDrawableImage(app.id, 36.dp, loader = state.iconLoader)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OrangeText(app.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        OrangeText(
                                            "${Feedback.entryStatus(app)} · ${app.id}",
                                            fontSize = 11.sp,
                                            color = if (app.toast == null) colors.destructive else colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    OrangeCheckbox(checked = checked, onCheckedChange = {
                                        if (it) selectedApps.add(app.id) else selectedApps.remove(app.id)
                                    })
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { sendFeedback(asZip = true) },
                    enabled = totalSelected > 0 && !busy,
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("导出 ZIP", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { sendFeedback(asZip = false) },
                    enabled = totalSelected > 0 && !busy,
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText(
                        when {
                            busy -> "打包中…"
                            totalSelected == 0 -> "请先勾选条目"
                            else -> "邮件反馈 ($totalSelected)"
                        },
                        color = colors.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickExportSheet(
    state: ToastAppState,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    if (!state.showQuickExportSheet) return
    val colors = OrangeTheme.colors
    val rec = ExportDialog.recommendedForDevice()
    var selected by remember(rec) { mutableStateOf(rec) }
    var compat192 by remember { mutableStateOf(false) }
    val resolved = if (selected == ExportDialog.VIVO && compat192) ExportDialog.COMPAT else selected

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showQuickExportSheet = false },
        title = "导出本机图标",
        headerTrailing = {
            OrangeChip(
                label = "全部格式",
                minHeight = 30.dp,
                onClick = {
                    state.showQuickExportSheet = false
                    state.selectedTab = 2
                },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
            if (rec != ExportDialog.APK) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrangeFilterChip(
                        label = "${rec.label}（推荐）",
                        selected = selected == rec,
                        onSelectedChange = { if (it) selected = rec },
                    )
                    OrangeFilterChip(
                        label = "个性版 APK",
                        selected = selected == ExportDialog.APK,
                        onSelectedChange = { if (it) selected = ExportDialog.APK },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OrangeText(selected.formatNote(), fontSize = 13.sp, color = colors.textPrimary)
            if (selected == ExportDialog.VIVO) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { compat192 = !compat192 }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { compat192 = it })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("兼容模式 · 192 px（无额外留边）", fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (selected == ExportDialog.APK) {
                OrangeButton(
                    onClick = {
                        state.showQuickExportSheet = false
                        onRequestCreateFile(ExportDialog.APK, false)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("导出 APK", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrangeButton(
                        onClick = {
                            state.showQuickExportSheet = false
                            onRequestCreateFile(resolved, false)
                        },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText("完整图库", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                    }
                    OrangeButton(
                        onClick = {
                            state.showQuickExportSheet = false
                            onRequestCreateFile(resolved, true)
                        },
                        style = OrangeButtonStyle.Primary,
                        modifier = Modifier.weight(1.3f),
                    ) {
                        OrangeText("仅本机应用", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExportConfirmSheet(
    state: ToastAppState,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    val confirm = state.exportConfirm ?: return
    val target = confirm.format
    val colors = OrangeTheme.colors
    var compat192 by remember(target) { mutableStateOf(false) }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.exportConfirm = null },
        title = target.label,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
            Spacer(Modifier.height(10.dp))
            OrangeText(target.formatNote(), fontSize = 13.sp, color = colors.textPrimary)
            if (target == ExportDialog.VIVO) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { compat192 = !compat192 }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { compat192 = it })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("兼容模式 · 192 px（无额外留边）", fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            OrangeText(target.scopeHint(), fontSize = 12.sp, color = colors.textSecondary)
            Spacer(Modifier.height(16.dp))
            val resolved = if (target == ExportDialog.VIVO && compat192) ExportDialog.COMPAT else target
            if (target == ExportDialog.APK) {
                OrangeButton(
                    onClick = {
                        state.exportConfirm = null
                        onRequestCreateFile(resolved, false)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("选择保存位置", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrangeButton(
                        onClick = {
                            state.exportConfirm = null
                            onRequestCreateFile(resolved, false)
                        },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText("完整图库", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                    }
                    OrangeButton(
                        onClick = {
                            state.exportConfirm = null
                            onRequestCreateFile(resolved, true)
                        },
                        style = OrangeButtonStyle.Primary,
                        modifier = Modifier.weight(1.3f),
                    ) {
                        OrangeText("仅本机应用", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun InstalledPackPickerSheet(state: ToastAppState) {
    val targetApp = state.installedPacksForTarget ?: return
    val browsing = state.browsingPackIcons
    val colors = OrangeTheme.colors
    var search by remember(browsing?.first) { mutableStateOf("") }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = {
            state.browsingPackIcons = null
            state.installedPacksForTarget = null
        },
        title = browsing?.first ?: "已安装的图标包",
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
            if (browsing == null) {
                val sorted = remember(state.installedPacksMap) {
                    state.installedPacksMap.entries.sortedBy { it.value }
                }
                if (sorted.isEmpty()) {
                    OrangeText("正在读取已安装的图标包…", fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(sorted, key = { it.key }) { (pkg, title) ->
                            OrangeCard(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                onClick = { state.openPackIcons(pkg, title, targetApp) },
                            ) {
                                OrangeText(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                OrangeText(pkg, fontSize = 11.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }
            } else {
                val (_, pack) = browsing
                val names = remember(pack, search) {
                    val q = search.trim().lowercase(Locale.ROOT)
                    pack.names.filter { it.lowercase(Locale.ROOT).contains(q) }
                }
                OrangeSearchBar(query = search, onQueryChange = { search = it }, placeholder = "搜索图标资源名", useGlass = false)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 340.dp).orangeOverScroll(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(names, key = { it }) { name ->
                        Column(
                            modifier = Modifier
                                .clip(G2RoundedCornerShape(10.dp))
                                .clickable {
                                    state.pickPackIcon(pack, name, targetApp)
                                }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PackPreviewImage(state.iconLoader, pack, name, 48.dp)
                            OrangeText(name, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalIconConfirmSheet(state: ToastAppState) {
    val confirm = state.localConfirm ?: return
    val colors = OrangeTheme.colors
    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.localConfirm = null },
        title = "设为「${confirm.entryLabel}」的图标",
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(G2RoundedCornerShape(20.dp))
                    .background(colors.buttonGrayFill),
                contentAlignment = Alignment.Center,
            ) {
                val tone = if (state.toneProfile.global.applies("u/")) state.toneProfile.global else null
                androidx.compose.foundation.Image(
                    bitmap = confirm.bitmap.asImageBitmap(),
                    contentDescription = null,
                    colorFilter = toastColorFilter(tone),
                    modifier = Modifier.size(104.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { state.localConfirm = null },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { state.commitLocalBitmap(confirm) },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("保存图标", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun AppDialogs(state: ToastAppState) {
    val ctx = LocalContext.current
    val exportRes = state.exportResult
    OrangeDialog(
        visible = exportRes != null,
        onDismissRequest = { state.exportResult = null },
        title = if (exportRes?.failed == true) "导出已停止" else "导出完成",
        confirmText = "知道了",
        onConfirm = { state.exportResult = null },
        scrollable = true,
    ) {
        OrangeText(exportRes?.message.orEmpty(), fontSize = 14.sp, color = OrangeTheme.colors.textPrimary)
    }

    val updateData = state.updateDialogData
    val sizeMb = remember(updateData) {
        val bytes = updateData?.optLong("apkSize") ?: 0L
        (bytes + 1048575L) / 1048576L
    }
    OrangeDialog(
        visible = updateData != null,
        onDismissRequest = { state.updateDialogData = null },
        title = "发现新版本 ${updateData?.optString("version").orEmpty()}",
        confirmText = "下载更新 · $sizeMb MB",
        onConfirm = {
            val d = updateData
            state.updateDialogData = null
            if (d != null) state.launchUpdateDownload(d, ctx)
        },
        dismissText = "稍后",
        onDismiss = { state.updateDialogData = null },
        scrollable = true,
    ) {
        OrangeText(updateData?.optString("releaseNotes", "").orEmpty(), fontSize = 14.sp, color = OrangeTheme.colors.textPrimary)
    }
}
