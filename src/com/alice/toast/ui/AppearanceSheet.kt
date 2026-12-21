package com.alice.toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.preference.OrangePreferenceCategory
import com.orange.preference.OrangeSwitchPreference
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceSheet(state: ToastAppState) {
    val openTab = state.appearanceSheetTab ?: return
    val colors = OrangeTheme.colors
    val initialBackdrop = state.liveBackdropDraft ?: state.toneProfile.backdrop
    val initialTone = state.liveToneDraft ?: state.toneProfile.global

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
        onDismissRequest = {
            state.appearanceSheetTab = null
            state.cancelInlineAppearance()
        },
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
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
        ) {
            BackdropPreviewBackground.entries.forEach { option ->
                OrangeChip(
                    label = option.label,
                    selected = previewBackground == option,
                    onClick = { previewBackground = option },
                    minHeight = 28.dp,
                )
            }
        }

        PreviewStageGrid(
            loader = state.iconLoader,
            keys = keys,
            brush = previewBackground.brush,
            toneFor = { k -> previewTone.takeIf { it.applies(k) } },
            backdropFor = { k -> backdrop.takeIf { it.applies(k) } },
            iconSize = 44.dp,
        )

        Spacer(Modifier.height(10.dp))
        OrangeSegmentedTabRow(
            tabs = AppearanceTab.entries.map { it.label },
            selectedIndex = activeTab.ordinal,
            onTabSelected = { activeTab = AppearanceTab.entries[it] },
            accentSelected = true,
        )

        Spacer(Modifier.height(8.dp))
        OrangeDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll()
                .padding(top = 10.dp, bottom = 12.dp),
        ) {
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

                    OrangeText("适用范围（默认作用于本套图标）", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                    if (Product.SMARTISAN) {
                        BackdropCheckbox("锤子原版图标", backdrop.official, Modifier.fillMaxWidth()) { backdrop = backdrop.copy(official = it) }
                    }
                    BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", backdrop.local, Modifier.fillMaxWidth()) { backdrop = backdrop.copy(local = it) }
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
                OrangeText("适用范围（默认作用于本套图标）", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(bottom = 2.dp))
                if (Product.SMARTISAN) {
                    BackdropCheckbox("锤子原版图标", toneOfficial, Modifier.fillMaxWidth()) { toneOfficial = it }
                }
                BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", toneLocal, Modifier.fillMaxWidth()) { toneLocal = it }

                if (state.toneProfile.overrideCount() > 0) {
                    Spacer(Modifier.height(6.dp))
                    OrangeCard(
                        containerColor = colors.primary.copy(alpha = 0.08f),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = {
                            state.appearanceSheetTab = null
                            state.cancelInlineAppearance()
                            state.openOverrides()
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
        }

        OrangeDivider()
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OrangeButton(
                onClick = {
                    state.appearanceSheetTab = null
                    state.cancelInlineAppearance()
                },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceQuickPane(state: ToastAppState) {
    val colors = OrangeTheme.colors
    val backdrop = state.effectiveBackdrop()
    val global = state.effectiveGlobalTone()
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
            toneFor = { k -> state.effectiveToneFor(k) },
            backdropFor = { k -> state.effectiveBackdropFor(k) },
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
                    onClick = { state.openSeries() },
                )
            }
            if (state.toneProfile.overrideCount() > 0) {
                OrangeDivider(startIndent = 52.dp)
                OrangeListItem(
                    title = "单枚微调管理（${state.toneProfile.overrideCount()} 枚）",
                    leading = { ToastRedrawIcon(size = 20.dp, tint = colors.primary) },
                    showChevron = true,
                    onClick = { state.openOverrides() },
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
