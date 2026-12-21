package com.alice.toast

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.preference.OrangePreferenceCategory
import com.orange.preference.OrangeSwitchPreference
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeSlider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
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
    "无底板" to IconBackdrop.STYLE_NONE,
    "曜石暗" to IconBackdrop.STYLE_DARK,
    "浅色" to IconBackdrop.STYLE_BRAND,
    "液态玻璃" to IconBackdrop.STYLE_LIQUID_GLASS,
)

private val GLASS_TINTS = listOf(
    "清透" to IconBackdrop.GLASS_TINT_CLEAR,
    "冰蓝" to IconBackdrop.GLASS_TINT_ICE,
    "烟熏" to IconBackdrop.GLASS_TINT_SMOKE,
    "微染" to IconBackdrop.GLASS_TINT_BRAND,
)

private val BRAND_MODES = listOf(
    "混搭" to IconBackdrop.BRAND_MODE_MIX,
    "纯白" to IconBackdrop.BRAND_MODE_WHITE,
    "柔彩" to IconBackdrop.BRAND_MODE_TINT,
    "全彩" to IconBackdrop.BRAND_MODE_ALL,
    "自选色" to IconBackdrop.BRAND_MODE_CUSTOM,
)

private val BRAND_COLORS = listOf(
    "群青蓝" to IconBackdrop.DEFAULT_CUSTOM_COLOR,
    "曜石黑" to 0xFF1C2029.toInt(),
    "陶瓷白" to 0xFFF2F5FA.toInt(),
    "翡翠绿" to 0xFF14B864.toInt(),
    "绯红" to 0xFFE83D4F.toInt(),
    "琥珀橙" to 0xFFF5821F.toInt(),
    "香芋紫" to 0xFF7C5CE6.toInt(),
    "暮光灰" to 0xFF687385.toInt(),
)

private val FOREGROUND_MATERIALS = listOf(
    "自动" to IconBackdrop.FG_AUTO,
    "原彩" to IconBackdrop.FG_ORIGINAL,
    "霜白" to IconBackdrop.FG_FROSTED_WHITE,
    "淡彩" to IconBackdrop.FG_TINTED_GLASS,
    "纯白" to IconBackdrop.FG_MONO_WHITE,
)

private data class BackdropShape(val label: String, val corner: Int, val squircle: Boolean = false)

private val CORNER_PRESETS = listOf(
    BackdropShape("直角", 0),
    BackdropShape("小圆角", 14),
    BackdropShape("超椭圆", 25, squircle = true),
    BackdropShape("正圆", 50),
)

private enum class BackdropPreviewBackground(val label: String, val brush: Brush) {
    Ocean("深海", Brush.linearGradient(listOf(Color(0xFF111C49), Color(0xFF164463), Color(0xFF176D77), Color(0xFF101E45)))),
    Light("浅色", SolidColor(Color(0xFFECF0F5))),
    Dark("深色", SolidColor(Color(0xFF141820))),
}

internal fun shortToneLabel(tone: IconTone): String = when {
    tone.isDefault -> "默认"
    tone.isColorDefault -> "${tone.scale}%"
    tone.scale != IconTone.DEFAULT_SCALE -> "${tone.scale}%·已调"
    else -> "已调色"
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
                i == 6 && Product.SMARTISAN -> {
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

private fun IconBackdrop.copy(
    corner: Int = this.corner,
    iconScale: Int = this.iconScale,
    outerInset: Int = this.outerInset,
    official: Boolean = this.official,
    local: Boolean = this.local,
    fgStyle: Int = this.fgStyle,
    rim: Int = this.rim,
    squircle: Boolean = this.squircle,
    glassTint: Int = this.glassTint,
    fillOpacity: Int = this.fillOpacity,
    chromatic: Int = this.chromatic,
    brandMode: Int = this.brandMode,
    customColor: Int = this.customColor,
    plateLightness: Int = this.plateLightness,
    plateGradient: Int = this.plateGradient,
    innerGlow: Int = this.innerGlow,
    shadow: Int = this.shadow,
): IconBackdrop = IconBackdrop(
    style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
    glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSheet(state: ToastAppState) {
    val openTab = state.appearanceSheetTab ?: return
    val colors = OrangeTheme.colors
    val initialBackdrop = state.toneProfile.backdrop
    val initialTone = state.toneProfile.global

    var activeTab by remember(openTab) { mutableStateOf(openTab) }
    var backdrop by remember(initialBackdrop) { mutableStateOf(initialBackdrop) }
    var scale by remember(initialTone) { mutableIntStateOf(initialTone.scale) }
    var brightness by remember(initialTone) { mutableIntStateOf(initialTone.brightness) }
    var warmth by remember(initialTone) { mutableIntStateOf(initialTone.warmth) }
    var saturation by remember(initialTone) { mutableIntStateOf(initialTone.saturation) }
    var contrast by remember(initialTone) { mutableIntStateOf(initialTone.contrast) }
    var toneOfficial by remember(initialTone) { mutableStateOf(initialTone.official) }
    var toneLocal by remember(initialTone) { mutableStateOf(initialTone.local) }
    var previewBackground by remember {
        mutableStateOf(if (initialBackdrop.needsDarkPreview()) BackdropPreviewBackground.Ocean else BackdropPreviewBackground.Dark)
    }
    var showAdvanced by remember { mutableStateOf(false) }

    val preset = IconBackdrop.defaultPresetFor(backdrop.style)
    val previewTone = remember(scale, brightness, warmth, saturation, contrast, toneOfficial, toneLocal) {
        IconTone(brightness, warmth, saturation, contrast, scale, toneOfficial, toneLocal)
    }
    val keys = rememberSampleKeys(state)

    fun selectPreset(style: Int) {
        backdrop = IconBackdrop.defaultPresetFor(style).copy(official = backdrop.official, local = backdrop.local)
    }

    val canReset = when (activeTab) {
        AppearanceTab.BACKDROP -> backdrop.isEnabled
        AppearanceTab.TONE -> !previewTone.isDefault || toneOfficial || toneLocal
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.appearanceSheetTab = null },
        title = "外观微调",
        headerTrailing = if (canReset) {
            {
                OrangeChip(
                    label = "重置",
                    minHeight = 30.dp,
                    onClick = {
                        if (activeTab == AppearanceTab.BACKDROP) {
                            selectPreset(backdrop.style)
                        } else {
                            scale = IconTone.DEFAULT_SCALE
                            brightness = 0
                            warmth = 0
                            saturation = 100
                            contrast = 0
                            toneOfficial = false
                            toneLocal = false
                        }
                    },
                )
            }
        } else {
            null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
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

            PreviewStageGrid(
                loader = state.iconLoader,
                keys = keys,
                brush = previewBackground.brush,
                toneFor = { k -> previewTone.takeIf { it.applies(k) } },
                backdropFor = { k -> backdrop.takeIf { it.applies(k) } },
                iconSize = 46.dp,
            )

            Spacer(Modifier.height(12.dp))
            OrangeSegmentedTabRow(
                tabs = AppearanceTab.entries.map { it.label },
                selectedIndex = activeTab.ordinal,
                onTabSelected = { activeTab = AppearanceTab.entries[it] },
                accentSelected = true,
            )

            Spacer(Modifier.height(12.dp))
            if (activeTab == AppearanceTab.BACKDROP) {
                BackdropChoiceRow(BACKDROP_PRESETS, backdrop.style, ::selectPreset)

                if (backdrop.isEnabled) {
                    if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                        BackdropSectionTitle("底色模式")
                        BackdropChoiceRow(BRAND_MODES, backdrop.brandMode) { backdrop = backdrop.copy(brandMode = it) }
                        if (backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM) {
                            BackdropColorSwatches(backdrop.customColor) { backdrop = backdrop.copy(customColor = it) }
                        }
                    }

                    if (backdrop.isGlass()) {
                        BackdropSectionTitle("玻璃染色")
                        BackdropChoiceRow(GLASS_TINTS, backdrop.glassTint) { backdrop = backdrop.copy(glassTint = it) }
                    }

                    BackdropSectionTitle("前景图标")
                    BackdropChoiceRow(FOREGROUND_MATERIALS, backdrop.fgStyle) { backdrop = backdrop.copy(fgStyle = it) }

                    BackdropSectionTitle("形状与比例")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CORNER_PRESETS.forEach { shape ->
                            OrangeChip(
                                label = shape.label,
                                selected = if (shape.corner >= 48) {
                                    backdrop.corner >= 48
                                } else {
                                    backdrop.corner == shape.corner && backdrop.squircle == shape.squircle
                                },
                                onClick = { backdrop = backdrop.copy(corner = shape.corner, squircle = shape.squircle) },
                                minHeight = 32.dp,
                            )
                        }
                    }
                    BackdropSlider("圆角", backdrop.corner, preset.corner, IconBackdrop.MIN_CORNER..IconBackdrop.MAX_CORNER) {
                        backdrop = backdrop.copy(corner = it)
                    }
                    BackdropSlider("图标大小", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
                        backdrop = backdrop.copy(iconScale = it)
                    }
                    BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
                        backdrop = backdrop.copy(outerInset = it)
                    }

                    Spacer(Modifier.height(8.dp))
                    OrangeCard(
                        containerColor = colors.buttonGrayFill.copy(alpha = 0.72f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        onClick = { showAdvanced = !showAdvanced },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            OrangeText(
                                text = "细节微调",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                            )
                            OrangeText(
                                text = if (showAdvanced) "收起" else "展开",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                            )
                        }
                    }

                    if (showAdvanced) {
                        if (backdrop.corner in 1..47) {
                            Spacer(Modifier.height(4.dp))
                            BackdropCheckbox("连续曲率（超椭圆）", backdrop.squircle) { backdrop = backdrop.copy(squircle = it) }
                        }

                        if (backdrop.isGlass()) {
                            BackdropSectionTitle("玻璃光学")
                            BackdropSlider("染色浓度", backdrop.fillOpacity, preset.fillOpacity, IconBackdrop.MIN_FILL..IconBackdrop.MAX_FILL) {
                                backdrop = backdrop.copy(fillOpacity = it)
                            }
                            BackdropSlider("棱边色散", backdrop.chromatic, preset.chromatic) { backdrop = backdrop.copy(chromatic = it) }
                        }

                        if (!backdrop.isGlass()) {
                            BackdropSectionTitle("实体底面")
                            if (backdrop.style == IconBackdrop.STYLE_DARK ||
                                (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_WHITE)
                            ) {
                                BackdropSlider("底色明度", backdrop.plateLightness, preset.plateLightness) {
                                    backdrop = backdrop.copy(plateLightness = it)
                                }
                            }
                            BackdropSlider("渐变反差", backdrop.plateGradient, preset.plateGradient) {
                                backdrop = backdrop.copy(plateGradient = it)
                            }
                        }

                        BackdropSectionTitle("高光与立体")
                        BackdropSlider("高光棱边", backdrop.rim, preset.rim) { backdrop = backdrop.copy(rim = it) }
                        BackdropSlider("内侧柔光", backdrop.innerGlow, preset.innerGlow) { backdrop = backdrop.copy(innerGlow = it) }
                        BackdropSlider("底部落影", backdrop.shadow, preset.shadow) { backdrop = backdrop.copy(shadow = it) }

                        OrangeText("适用来源", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(top = 6.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            if (Product.SMARTISAN) {
                                BackdropCheckbox("锤子原版", backdrop.official, Modifier.weight(1f)) { backdrop = backdrop.copy(official = it) }
                            }
                            BackdropCheckbox("本地图标", backdrop.local, Modifier.weight(1f)) { backdrop = backdrop.copy(local = it) }
                        }
                    }
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TONE_PRESETS.forEachIndexed { idx, tonePreset ->
                        val chosen = if (idx == 0) previewTone.isDefault
                        else brightness == tonePreset.tone.brightness && warmth == tonePreset.tone.warmth &&
                            saturation == tonePreset.tone.saturation && contrast == tonePreset.tone.contrast
                        OrangeChip(
                            label = tonePreset.name,
                            selected = chosen,
                            onClick = {
                                if (idx == 0) scale = IconTone.DEFAULT_SCALE
                                brightness = tonePreset.tone.brightness
                                warmth = tonePreset.tone.warmth
                                saturation = tonePreset.tone.saturation
                                contrast = tonePreset.tone.contrast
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
                    if (Product.SMARTISAN) {
                        BackdropCheckbox("锤子原版", toneOfficial, Modifier.weight(1f)) { toneOfficial = it }
                    }
                    BackdropCheckbox("本地图标", toneLocal, Modifier.weight(1f)) { toneLocal = it }
                }

                if (state.toneProfile.overrideCount() > 0) {
                    Spacer(Modifier.height(6.dp))
                    OrangeCard(
                        containerColor = colors.primary.copy(alpha = 0.08f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = {
                            state.appearanceSheetTab = null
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
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { state.appearanceSheetTab = null },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        state.appearanceSheetTab = null
                        state.saveAppearance(backdrop, previewTone)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("保存外观", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceQuickPane(state: ToastAppState) {
    val colors = OrangeTheme.colors
    val backdrop = state.toneProfile.backdrop
    val global = state.toneProfile.global
    val keys = rememberSampleKeys(state)
    val previewBrush = if (backdrop.useGlassShowcase()) GlassShowcaseBrush else SolidColor(colors.buttonGrayFill)

    Column(modifier = Modifier.fillMaxWidth()) {
        OrangeText(
            text = "外观快调",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(12.dp))

        PreviewStageGrid(
            loader = state.iconLoader,
            keys = keys,
            brush = previewBrush,
            toneFor = { k -> state.toneProfile.resolve(k) },
            backdropFor = { k -> state.toneProfile.resolveBackdrop(k) },
            iconSize = 44.dp,
        )

        Spacer(Modifier.height(12.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BACKDROP_PRESETS.forEach { (label, style) ->
                OrangeChip(
                    label = label,
                    selected = backdrop.style == style,
                    onClick = {
                        if (backdrop.style != style) {
                            val next = IconBackdrop.defaultPresetFor(style).copy(
                                official = backdrop.official,
                                local = backdrop.local,
                            )
                            state.saveBackdrop(next, "已切换为${next.shortTag()}")
                        }
                    },
                    minHeight = 32.dp,
                )
            }
        }
        if (backdrop.style == IconBackdrop.STYLE_BRAND) {
            Spacer(Modifier.height(8.dp))
            BackdropChoiceRow(BRAND_MODES, backdrop.brandMode) { mode ->
                if (backdrop.brandMode != mode) {
                    val next = backdrop.copy(brandMode = mode)
                    state.saveBackdrop(next, "已切换为${next.shortTag()}")
                }
            }
        } else if (backdrop.isGlass()) {
            Spacer(Modifier.height(8.dp))
            BackdropChoiceRow(GLASS_TINTS, backdrop.glassTint) { tint ->
                if (backdrop.glassTint != tint) {
                    val next = backdrop.copy(glassTint = tint)
                    state.saveBackdrop(next, "已切换玻璃染色")
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        OrangeCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            OrangeListItem(
                title = "底板精调",
                subtitle = backdrop.summary(),
                leading = { ToastBackdropIcon(size = 20.dp, tint = colors.primary) },
                showChevron = true,
                onClick = { state.openAppearance(AppearanceTab.BACKDROP) },
            )
            OrangeDivider(startIndent = 52.dp)
            OrangeListItem(
                title = "全局调色",
                subtitle = if (global.isDefault) "默认" else global.summary(),
                leading = { ToastTuneIcon(size = 20.dp, tint = colors.primary) },
                showChevron = true,
                onClick = { state.openAppearance(AppearanceTab.TONE) },
            )
            if (!state.seriesIcons.isEmpty()) {
                OrangeDivider(startIndent = 52.dp)
                OrangeListItem(
                    title = "系列图标",
                    subtitle = if (state.enabledSeries.isEmpty()) "关闭" else "已选 ${state.enabledSeries.size} 类",
                    leading = { ToastGridIcon(size = 20.dp, tint = colors.primary) },
                    showChevron = true,
                    onClick = { state.showSeriesSheet = true },
                )
            }
            if (state.toneProfile.overrideCount() > 0) {
                OrangeDivider(startIndent = 52.dp)
                OrangeListItem(
                    title = "单枚微调管理（${state.toneProfile.overrideCount()} 枚）",
                    leading = { ToastRedrawIcon(size = 20.dp, tint = colors.primary) },
                    showChevron = true,
                    onClick = { state.showOverrideListSheet = true },
                )
            }
        }

        if (Product.SMARTISAN) {
            Spacer(Modifier.height(12.dp))
            OrangePreferenceCategory(title = "来源偏好") {
                OrangeSwitchPreference(
                    title = "优先使用锤子原版",
                    summary = "缺图时保留吐司原创",
                    checked = state.preferOriginals,
                    enabled = !state.exportBusy,
                    onCheckedChange = { state.setPreferOriginalsValue(it) },
                )
            }
        }
    }
}

@Composable
private fun PreviewStageGrid(
    loader: IconLoader,
    keys: List<String?>,
    brush: Brush,
    toneFor: (String?) -> IconTone?,
    backdropFor: (String?) -> IconBackdrop?,
    iconSize: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(G2RoundedCornerShape(16.dp))
            .background(brush)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (rowIdx in 0..1) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (colIdx in 0..3) {
                    val k = keys[rowIdx * 4 + colIdx]
                    BackdropSampleIcon(
                        loader = loader,
                        key = k,
                        tone = toneFor(k),
                        backdrop = backdropFor(k),
                        size = iconSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackdropSampleIcon(
    loader: IconLoader,
    key: String?,
    tone: IconTone?,
    backdrop: IconBackdrop?,
    size: Dp = 48.dp,
) {
    if (key == null || backdrop == null) {
        ToastIconImage(loader = loader, key = key, tone = tone, size = size)
        return
    }

    val source by produceState<Bitmap?>(null, loader, key) {
        value = withContext(Dispatchers.IO) { loader.loadFullSync(key) }
    }
    val original = source
    val rendered by produceState<Bitmap?>(null, original, tone?.encode(), backdrop.cacheKey()) {
        if (original != null && !original.isRecycled) {
            // Match the APK export raster before fitting it into the preview tile.
            value = withContext(Dispatchers.Default) { IconTone.applyBitmap(original, tone, backdrop) }
        }
    }
    val image = rendered
    if (image == null) {
        Box(Modifier.size(size))
    } else {
        Image(image.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size), contentScale = ContentScale.Fit)
    }
}

@Composable
private fun BackdropSectionTitle(label: String) {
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
private fun BackdropChoiceRow(options: List<Pair<String, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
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
private fun BackdropColorSwatches(selected: Int, onSelect: (Int) -> Unit) {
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

@Composable
private fun BackdropCheckbox(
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
private fun BackdropSlider(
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
            val singleGlassWall = !darkBg && state.toneProfile.backdrop.useGlassShowcase()
            val singleDarkText = darkBg || singleGlassWall
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(18.dp))
                    .background(
                        when {
                            darkBg -> SolidColor(Color(0xFF292C34))
                            singleGlassWall -> GlassShowcaseBrush
                            else -> SolidColor(Color(0xFFE6E9ED))
                        },
                    )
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
                    OrangeText("参考（全局）", fontSize = 11.sp, color = if (singleDarkText) Color(0xFFD7D9DF) else colors.textSecondary)
                }
                Box(modifier = Modifier.width(1.dp).height(68.dp).background(if (singleDarkText) Color(0x33FFFFFF) else Color(0x22000000)))
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(
                        state.iconLoader,
                        target.key,
                        previewTone,
                        68.dp,
                        backdrop = state.toneProfile.resolveBackdrop(target.key),
                    )
                    Spacer(Modifier.height(6.dp))
                    OrangeText("当前（实时）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (singleDarkText) Color.White else colors.textPrimary)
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
    val overrides = state.toneProfile.overrides.entries.filter { Product.SMARTISAN || !it.key.startsWith("s/") }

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
