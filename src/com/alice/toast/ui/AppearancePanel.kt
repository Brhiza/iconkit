package com.alice.toast

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.glass.OrangeGlassLevel
import com.orange.glass.orangeGlass
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

/** Compact floating glass dock on phone screens: adjusts live canvas above with inline expandable advanced controls. */
@Composable
internal fun AppearanceLiveDock(
    state: ToastAppState,
    startSafePadding: Dp,
    endSafePadding: Dp,
    bottomSafePadding: Dp,
    onPickWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rawTab = state.inlineAppearanceTab ?: return
    val activeTab = AppearanceTab.normalize(rawTab)
    val colors = OrangeTheme.colors
    var expandedAdvanced by remember { mutableStateOf(false) }
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val isGlassStudio = state.isGlassPack && activeTab != AppearanceTab.SIZE
    val canReset = when {
        isGlassStudio -> !IconBackdrop.HYPER_GLASS.matchesPreset(backdrop) ||
            (tone.fgStyle != IconTone.FG_AUTO && tone.fgStyle != IconTone.FG_FROSTED_WHITE) ||
            tone.brightness != 0 || tone.warmth != 0 || tone.saturation != 100 || tone.contrast != 0 ||
            tone.fgOpacity != IconTone.DEFAULT_FG_OPACITY || tone.fgEmboss != 0 || tone.fgGlow != 0 ||
            tone.fgShadow != IconTone.FG_SHADOW_AUTO ||
            tone.colorHarmony != IconTone.HARMONY_NONE || tone.colorHarmonyStrength != 0 ||
            backdrop.plateTexture != IconBackdrop.TEXTURE_NONE || backdrop.dualColorPlate ||
            backdrop.local || tone.local
        activeTab == AppearanceTab.BACKDROP -> backdrop.isEnabled || backdrop.official || backdrop.local
        activeTab == AppearanceTab.SIZE -> tone.scale != IconTone.DEFAULT_SCALE || (
            Product.BACKDROP && backdrop.hasPlate() && (
                backdrop.iconScale != IconBackdrop.defaultPresetFor(backdrop.style).iconScale ||
                    backdrop.outerInset != IconBackdrop.defaultPresetFor(backdrop.style).outerInset
                )
            )
        else -> tone.hasColorOrFx() || tone.official || tone.local
    }
    val shape = G2RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = startSafePadding + 12.dp,
                end = endSafePadding + 12.dp,
                bottom = bottomSafePadding + 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .orangeGlass(
                    level = OrangeGlassLevel.L3,
                    shape = shape,
                    cornerRadius = 22.dp,
                )
                .background(colors.pageBackground.copy(alpha = 0.90f), shape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            if (isGlassStudio) {
                val fadeColor = colors.pageBackground.copy(alpha = 0.90f)
                GlassStudioContent(
                    state = state,
                    onOpenOverrides = {
                        state.cancelInlineAppearance()
                        state.showOverridesSheet = true
                    },
                    onPickWallpaper = onPickWallpaper,
                    fadeColor = fadeColor,
                    scrollableModifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 236.dp)
                        .verticalScroll(rememberScrollState())
                        .orangeOverScroll()
                        .padding(vertical = 2.dp),
                )
            } else if (state.isGlassPack && activeTab == AppearanceTab.SIZE) {
                GlassSizeOnlyContent(
                    state = state,
                    backdrop = backdrop,
                    tone = tone,
                )
            } else {
                AppearanceEditorContent(
                    state = state,
                    activeTab = activeTab,
                    onSelectTab = { state.inlineAppearanceTab = it },
                    expandedAdvanced = expandedAdvanced,
                    onToggleAdvanced = { expandedAdvanced = !expandedAdvanced },
                    onOpenOverrides = {
                        state.cancelInlineAppearance()
                        state.showOverridesSheet = true
                    },
                    onPickWallpaper = onPickWallpaper,
                    scrollableModifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (expandedAdvanced) 380.dp else 250.dp)
                        .verticalScroll(rememberScrollState())
                        .orangeOverScroll(),
                )
            }

            Spacer(Modifier.height(8.dp))
            OrangeDivider()
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canReset) {
                    OrangeButton(
                        onClick = {
                            state.comparingOriginalAppearance = false
                            when {
                                isGlassStudio -> state.resetGlassStudioDraft()
                                activeTab == AppearanceTab.BACKDROP -> state.resetBackdropDraft()
                                activeTab == AppearanceTab.SIZE -> state.resetSizeDraft()
                                else -> state.resetToneDraft()
                            }
                        },
                        style = OrangeButtonStyle.Secondary,
                        minHeight = 36.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        OrangeText("重置", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (state.hasAppearanceDraftChanges()) {
                    OrangeChip(
                        label = if (state.comparingOriginalAppearance) "原样" else "对比",
                        selected = state.comparingOriginalAppearance,
                        minHeight = 36.dp,
                        onClick = { state.comparingOriginalAppearance = !state.comparingOriginalAppearance },
                    )
                }
                Spacer(Modifier.weight(1f))
                OrangeButton(
                    onClick = { state.cancelInlineAppearance() },
                    style = OrangeButtonStyle.Secondary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    OrangeText("取消", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { state.commitInlineAppearance() },
                    style = OrangeButtonStyle.Primary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                ) {
                    OrangeText("完成", fontSize = 13.sp, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassSizeOnlyContent(
    state: ToastAppState,
    backdrop: IconBackdrop,
    tone: IconTone,
) {
    val preset = IconBackdrop.defaultPresetFor(backdrop.style)
    fun updateBackdrop(next: IconBackdrop) {
        state.ensureAppearanceDraftInitialized()
        state.updateBackdropDraft(next)
    }
    fun updateTone(next: IconTone) {
        state.ensureAppearanceDraftInitialized()
        state.updateToneDraft(next)
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        OrangeSegmentedTabRow(
            tabs = listOf("风格", "大小"),
            selectedIndex = 1,
            onTabSelected = { if (it == 0) state.inlineAppearanceTab = AppearanceTab.BACKDROP },
            accentSelected = true,
            height = 36.dp,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SIZE_QUICK_PRESETS.forEach { pct ->
                OrangeChip(
                    label = "$pct%",
                    selected = tone.scale == pct,
                    minHeight = 32.dp,
                    onClick = { updateTone(tone.copy(scale = pct)) },
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        ToneSliderRow(
            "图标大小",
            "${tone.scale}%",
            tone.scale.toFloat(),
            IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
            IconTone.DEFAULT_SCALE.toFloat(),
        ) {
            updateTone(tone.copy(scale = it.roundToInt()))
        }
        if (backdrop.hasPlate()) {
            BackdropSlider("底板占比", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
                updateBackdrop(backdrop.copy(iconScale = it))
            }
            BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
                updateBackdrop(backdrop.copy(outerInset = it))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceEditorContent(
    state: ToastAppState,
    activeTab: AppearanceTab,
    onSelectTab: (AppearanceTab) -> Unit,
    expandedAdvanced: Boolean,
    onToggleAdvanced: () -> Unit,
    onOpenOverrides: () -> Unit,
    onPickWallpaper: () -> Unit,
    scrollableModifier: Modifier,
) {
    val colors = OrangeTheme.colors
    val tabs = AppearanceTab.available()
    val effectiveTab = AppearanceTab.normalize(activeTab)
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val preset = BACKDROP_QUICK_PRESETS.firstOrNull { backdrop.matchesPreset(it.backdrop) }?.backdrop
        ?: IconBackdrop.defaultPresetFor(backdrop.style)

    fun updateBackdrop(next: IconBackdrop) {
        state.ensureAppearanceDraftInitialized()
        state.updateBackdropDraft(next)
    }

    fun updateTone(next: IconTone) {
        state.ensureAppearanceDraftInitialized()
        state.updateToneDraft(next)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OrangeSegmentedTabRow(
            tabs = tabs.map { it.label },
            selectedIndex = tabs.indexOf(effectiveTab).coerceAtLeast(0),
            onTabSelected = { onSelectTab(tabs[it]) },
            accentSelected = true,
            height = 38.dp,
        )
        Spacer(Modifier.height(10.dp))

        Column(modifier = scrollableModifier) {
            when (effectiveTab) {
                AppearanceTab.BACKDROP -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BACKDROP_QUICK_PRESETS.forEach { item ->
                        OrangeChip(
                            label = item.name,
                            selected = backdrop.matchesPreset(item.backdrop),
                            onClick = {
                                updateBackdrop(
                                    item.backdrop.copy(
                                        official = backdrop.official,
                                        local = backdrop.local,
                                    ),
                                )
                                item.applyFg?.let { apply -> updateTone(apply(tone)) }
                            },
                            minHeight = 32.dp,
                        )
                    }
                    state.savedAppearancePresets.forEach { saved ->
                        OrangeChip(
                            label = saved.name,
                            selected = saved.matches(backdrop, tone),
                            onClick = {
                                updateBackdrop(saved.backdrop.copy(official = backdrop.official, local = backdrop.local))
                                updateTone(saved.tone.copy(official = tone.official, local = tone.local))
                            },
                            minHeight = 32.dp,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                AppearanceRecipeActionRow(state = state, forTone = false)

                if (backdrop.hasPlate()) {
                    if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                        Spacer(Modifier.height(6.dp))
                        BackdropChoiceRow(BRAND_MODES, backdrop.brandMode) { mode ->
                            updateBackdrop(backdrop.copy(brandMode = mode))
                        }
                        if (backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM) {
                            BackdropColorPicker(
                                selected = backdrop.customColor,
                                wallpaperColors = state.wallpaperPaletteColors,
                            ) { color ->
                                updateBackdrop(backdrop.copy(customColor = color))
                            }
                        }
                    } else if (backdrop.isGlass()) {
                        Spacer(Modifier.height(6.dp))
                        BackdropChoiceRow(GLASS_TINTS, backdrop.glassTint) { tint ->
                            updateBackdrop(backdrop.copy(glassTint = tint))
                        }
                        if (backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
                            BackdropColorPicker(
                                selected = backdrop.customColor,
                                wallpaperColors = state.wallpaperPaletteColors,
                            ) { color ->
                                updateBackdrop(backdrop.copy(customColor = color))
                            }
                        }
                    } else if (backdrop.isOutline()) {
                        Spacer(Modifier.height(6.dp))
                        BackdropChoiceRow(OUTLINE_TINTS, backdrop.glassTint) { tint ->
                            updateBackdrop(backdrop.copy(glassTint = tint))
                        }
                        if (backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
                            BackdropColorPicker(
                                selected = backdrop.customColor,
                                wallpaperColors = state.wallpaperPaletteColors,
                            ) { color ->
                                updateBackdrop(backdrop.copy(customColor = color))
                            }
                        }
                    }

                    if (backdrop.isGlass() || backdrop.isOutline()) {
                        PreviewWallpaperRow(state = state, onPickWallpaper = onPickWallpaper)
                    }

                    Spacer(Modifier.height(4.dp))
                    BackdropSlider("圆角", backdrop.corner, preset.corner, IconBackdrop.MIN_CORNER..IconBackdrop.MAX_CORNER) {
                        updateBackdrop(backdrop.copy(corner = it))
                    }
                    BackdropSlider("图标占比", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
                        updateBackdrop(backdrop.copy(iconScale = it))
                    }
                    if (backdrop.isGlass()) {
                        BackdropSlider("染色浓度", backdrop.fillOpacity, preset.fillOpacity, IconBackdrop.MIN_FILL..IconBackdrop.MAX_FILL) {
                            updateBackdrop(backdrop.copy(fillOpacity = it))
                        }
                    } else if (backdrop.isOutline()) {
                        BackdropSlider("棱边粗细", backdrop.rimWidth, preset.rimWidth, IconBackdrop.MIN_RIM_WIDTH..IconBackdrop.MAX_RIM_WIDTH) {
                            updateBackdrop(backdrop.copy(rimWidth = it))
                        }
                    }

                    AdvancedExpandToggle(expanded = expandedAdvanced, onClick = onToggleAdvanced)

                    if (expandedAdvanced) {
                        BackdropSectionTitle(
                            when {
                                backdrop.isGlass() -> "玻璃光学"
                                backdrop.isOutline() -> "细框光学"
                                else -> "实体底面"
                            },
                        )
                        ToneSliderRow(
                            "光向角度",
                            formatAngleLabel(backdrop.lightAngle),
                            backdrop.lightAngle.toFloat(),
                            0f..360f,
                            preset.lightAngle.toFloat(),
                        ) { angle ->
                            updateBackdrop(backdrop.copy(lightAngle = (angle.roundToInt() % 360 + 360) % 360))
                        }
                        if (backdrop.isGlass()) {
                            BackdropSlider("焦散光斑", backdrop.caustics, preset.caustics) {
                                updateBackdrop(backdrop.copy(caustics = it))
                            }
                            BackdropSlider("镜面扫光", backdrop.specularSweep, preset.specularSweep) {
                                updateBackdrop(backdrop.copy(specularSweep = it))
                            }
                            BackdropSlider("渐变反差", backdrop.plateGradient, preset.plateGradient) {
                                updateBackdrop(backdrop.copy(plateGradient = it))
                            }
                            BackdropSlider("棱边色散", backdrop.chromatic, preset.chromatic) {
                                updateBackdrop(backdrop.copy(chromatic = it))
                            }
                        } else if (!backdrop.isOutline()) {
                            if (backdrop.style == IconBackdrop.STYLE_DARK ||
                                (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_WHITE)
                            ) {
                                BackdropSlider("底色明度", backdrop.plateLightness, preset.plateLightness) {
                                    updateBackdrop(backdrop.copy(plateLightness = it))
                                }
                            }
                            BackdropSlider("渐变反差", backdrop.plateGradient, preset.plateGradient) {
                                updateBackdrop(backdrop.copy(plateGradient = it))
                            }
                        }

                        BackdropSectionTitle("高光与立体")
                        BackdropSlider("高光棱边", backdrop.rim, preset.rim) { updateBackdrop(backdrop.copy(rim = it)) }
                        if (!backdrop.isOutline()) {
                            BackdropSlider("棱边粗细", backdrop.rimWidth, preset.rimWidth, IconBackdrop.MIN_RIM_WIDTH..IconBackdrop.MAX_RIM_WIDTH) {
                                updateBackdrop(backdrop.copy(rimWidth = it))
                            }
                            BackdropSlider("内侧柔光", backdrop.innerGlow, preset.innerGlow) { updateBackdrop(backdrop.copy(innerGlow = it)) }
                            if (backdrop.style == IconBackdrop.STYLE_DARK) {
                                BackdropSlider("品牌微光", backdrop.ambientGlow, preset.ambientGlow) {
                                    updateBackdrop(backdrop.copy(ambientGlow = it))
                                }
                            }
                            BackdropSlider("底部落影", backdrop.shadow, preset.shadow) { updateBackdrop(backdrop.copy(shadow = it)) }
                        }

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
                                    onClick = { updateBackdrop(backdrop.copy(corner = shape.corner, squircle = shape.squircle)) },
                                    minHeight = 32.dp,
                                )
                            }
                        }
                        BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
                            updateBackdrop(backdrop.copy(outerInset = it))
                        }
                        if (backdrop.corner in 1..47) {
                            BackdropCheckbox("连续曲率（超椭圆）", backdrop.squircle) {
                                updateBackdrop(backdrop.copy(squircle = it))
                            }
                        }

                        BackdropSectionTitle("适用范围")
                        if (Product.SMARTISAN) {
                            BackdropCheckbox("${Product.ORIGINALS_LABEL}图标", backdrop.official, Modifier.fillMaxWidth()) {
                                updateBackdrop(backdrop.copy(official = it))
                            }
                        }
                        BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", backdrop.local, Modifier.fillMaxWidth()) {
                            updateBackdrop(backdrop.copy(local = it))
                        }
                    }
                }
                }
                AppearanceTab.SIZE -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SIZE_QUICK_PRESETS.forEach { pct ->
                            OrangeChip(
                                label = "$pct%",
                                selected = tone.scale == pct,
                                minHeight = 32.dp,
                                onClick = { updateTone(tone.copy(scale = pct)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    ToneSliderRow(
                        "图标大小",
                        "${tone.scale}%",
                        tone.scale.toFloat(),
                        IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
                        IconTone.DEFAULT_SCALE.toFloat(),
                    ) {
                        updateTone(tone.copy(scale = it.roundToInt()))
                    }
                    if (Product.BACKDROP && backdrop.hasPlate()) {
                        BackdropSlider("底板占比", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
                            updateBackdrop(backdrop.copy(iconScale = it))
                        }
                        BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
                            updateBackdrop(backdrop.copy(outerInset = it))
                        }
                    }
                }
                AppearanceTab.TONE -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TONE_PRESETS.forEachIndexed { idx, tonePreset ->
                        val selected = if (idx == 0) !tone.hasColorOrFx()
                        else tone.brightness == tonePreset.tone.brightness &&
                            tone.warmth == tonePreset.tone.warmth &&
                            tone.saturation == tonePreset.tone.saturation &&
                            tone.contrast == tonePreset.tone.contrast
                        OrangeChip(
                            label = tonePreset.name,
                            selected = selected,
                            minHeight = 32.dp,
                            onClick = {
                                if (idx == 0) {
                                    updateTone(IconTone.DEFAULT.copy(scale = tone.scale, official = tone.official, local = tone.local))
                                } else {
                                    updateTone(
                                        tone.copy(
                                            brightness = tonePreset.tone.brightness,
                                            warmth = tonePreset.tone.warmth,
                                            saturation = tonePreset.tone.saturation,
                                            contrast = tonePreset.tone.contrast,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    TONE_FX_PRESETS.forEach { fx ->
                        OrangeChip(
                            label = fx.name,
                            selected = fx.matches(tone),
                            minHeight = 32.dp,
                            onClick = { updateTone(fx.apply(tone)) },
                        )
                    }
                    state.savedAppearancePresets.forEach { saved ->
                        OrangeChip(
                            label = saved.name,
                            selected = saved.matches(backdrop, tone),
                            minHeight = 32.dp,
                            onClick = {
                                if (Product.BACKDROP) {
                                    updateBackdrop(saved.backdrop.copy(official = backdrop.official, local = backdrop.local))
                                }
                                updateTone(saved.tone.copy(official = tone.official, local = tone.local))
                            },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                AppearanceRecipeActionRow(state = state, forTone = true)

                BackdropSectionTitle("前景材质")
                val hasPlate = Product.BACKDROP && backdrop.hasPlate()
                val displayedFgStyle = if (!hasPlate && tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle
                BackdropChoiceRow(
                    if (hasPlate) FOREGROUND_MATERIALS else NO_PLATE_FOREGROUND_MATERIALS,
                    displayedFgStyle,
                ) { fg ->
                    updateTone(tone.copy(fgStyle = fg))
                }
                if (tone.fgStyle == IconTone.FG_MONO_CUSTOM) {
                    BackdropColorPicker(
                        selected = tone.fgCustomColor,
                        wallpaperColors = state.wallpaperPaletteColors,
                    ) { color ->
                        updateTone(tone.copy(fgCustomColor = color))
                    }
                }

                if (!hasPlate && tone.needsDarkPreviewWithoutPlate()) {
                    PreviewWallpaperRow(state = state, onPickWallpaper = onPickWallpaper)
                }

                Spacer(Modifier.height(4.dp))
                ToneSliderRow(
                    "亮度",
                    "${if (tone.brightness > 0) "+" else ""}${tone.brightness}",
                    tone.brightness.toFloat(),
                    -30f..30f,
                    0f,
                ) {
                    updateTone(tone.copy(brightness = it.roundToInt()))
                }

                AdvancedExpandToggle(expanded = expandedAdvanced, onClick = onToggleAdvanced)

                if (expandedAdvanced) {
                    BackdropSectionTitle("前景质感")
                    BackdropSlider("不透明度", tone.fgOpacity, IconTone.DEFAULT_FG_OPACITY, IconTone.MIN_FG_OPACITY..IconTone.MAX_FG_OPACITY) {
                        updateTone(tone.copy(fgOpacity = it))
                    }
                    if (displayedFgStyle != IconTone.FG_ORIGINAL) {
                        BackdropSlider("材质融合", tone.fgTint, IconTone.DEFAULT_FG_TINT) {
                            updateTone(tone.copy(fgTint = it))
                        }
                    }
                    BackdropSlider("立体浮雕", tone.fgEmboss, 0) {
                        updateTone(tone.copy(fgEmboss = it))
                    }
                    BackdropSlider("品牌辉光", tone.fgGlow, 0) {
                        updateTone(tone.copy(fgGlow = it))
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
                        updateTone(tone.copy(fgShadow = if (hasPlate && next == defaultShadow) IconTone.FG_SHADOW_AUTO else next))
                    }
                    if (!hasPlate && (resolvedShadow > 0 || tone.fgEmboss > 0)) {
                        ToneSliderRow(
                            "光向角度",
                            formatAngleLabel(tone.fgLightAngle),
                            tone.fgLightAngle.toFloat(),
                            0f..360f,
                            IconTone.DEFAULT_FG_LIGHT_ANGLE.toFloat(),
                        ) { angle ->
                            updateTone(tone.copy(fgLightAngle = (angle.roundToInt() % 360 + 360) % 360))
                        }
                    }

                    BackdropSectionTitle("色彩微调")
                    ToneSliderRow(
                        "冷暖",
                        if (tone.warmth == 0) "0" else if (tone.warmth < 0) "冷 ${-tone.warmth}" else "暖 ${tone.warmth}",
                        tone.warmth.toFloat(),
                        -40f..40f,
                        0f,
                    ) {
                        updateTone(tone.copy(warmth = it.roundToInt()))
                    }
                    ToneSliderRow("饱和度", "${tone.saturation}%", tone.saturation.toFloat(), 0f..160f, 100f) {
                        updateTone(tone.copy(saturation = it.roundToInt()))
                    }
                    ToneSliderRow(
                        "对比度",
                        "${if (tone.contrast > 0) "+" else ""}${tone.contrast}",
                        tone.contrast.toFloat(),
                        -30f..30f,
                        0f,
                    ) {
                        updateTone(tone.copy(contrast = it.roundToInt()))
                    }

                    BackdropSectionTitle("适用范围")
                    if (Product.SMARTISAN) {
                        BackdropCheckbox("${Product.ORIGINALS_LABEL}图标（仅调色与质感）", tone.official, Modifier.fillMaxWidth()) {
                            updateTone(tone.copy(official = it))
                        }
                    }
                    BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", tone.local, Modifier.fillMaxWidth()) {
                        updateTone(tone.copy(local = it))
                    }

                    if (state.toneProfile.overrideCount() > 0) {
                        Spacer(Modifier.height(6.dp))
                        OrangeCard(
                            containerColor = colors.primary.copy(alpha = 0.08f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            onClick = onOpenOverrides,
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
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceRecipeActionRow(state: ToastAppState, forTone: Boolean) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state.wallpaperPaletteColors.isNotEmpty()) {
            OrangeChip(
                label = "随壁纸配色",
                minHeight = 32.dp,
                onClick = { state.applyWallpaperPalette(forTone = forTone) },
            )
        }
        OrangeChip(
            label = if (state.savedAppearancePresets.isEmpty()) "我的配方" else "我的配方 ${state.savedAppearancePresets.size}",
            minHeight = 32.dp,
            onClick = { state.showAppearanceRecipeSheet = true },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewWallpaperRow(state: ToastAppState, onPickWallpaper: () -> Unit) {
    BackdropSectionTitle("预览壁纸")
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PreviewBackdropMode.entries.forEach { mode ->
            OrangeChip(
                label = mode.label,
                selected = state.previewBackdropMode == mode,
                minHeight = 32.dp,
                onClick = {
                    if (mode == PreviewBackdropMode.CUSTOM && state.customWallpaperBitmap == null) {
                        onPickWallpaper()
                    } else {
                        state.setPreviewBackdropModeValue(mode)
                    }
                },
            )
        }
        if (state.customWallpaperBitmap != null) {
            OrangeChip(
                label = "换图",
                minHeight = 32.dp,
                onClick = onPickWallpaper,
            )
        }
    }
}

@Composable
private fun AdvancedExpandToggle(
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(G2RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OrangeText(
            text = if (expanded) "收起精调" else "更多精调",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
        )
        Spacer(Modifier.width(4.dp))
        if (expanded) {
            ToastChevronUpIcon(size = 14.dp, tint = colors.primary)
        } else {
            ToastChevronDownIcon(size = 14.dp, tint = colors.primary)
        }
    }
}
