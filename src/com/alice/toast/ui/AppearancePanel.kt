package com.alice.toast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
    val activeTab = if (Product.BACKDROP) rawTab else AppearanceTab.TONE
    val colors = OrangeTheme.colors
    var expandedAdvanced by remember { mutableStateOf(false) }
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val canReset = when (activeTab) {
        AppearanceTab.BACKDROP -> backdrop.isEnabled || backdrop.official || backdrop.local
        AppearanceTab.TONE -> !tone.isDefault || tone.official || tone.local
    }
    val shape = G2RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = startSafePadding + 12.dp,
                end = endSafePadding + 12.dp,
                bottom = bottomSafePadding + 10.dp,
            )
            .orangeGlass(
                level = OrangeGlassLevel.L3,
                shape = shape,
                cornerRadius = 22.dp,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (!Product.BACKDROP) {
            OrangeText(
                text = "图标调色",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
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
                .heightIn(max = if (expandedAdvanced) 380.dp else 240.dp)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll(),
        )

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
                        if (activeTab == AppearanceTab.BACKDROP) state.resetBackdropDraft()
                        else state.resetToneDraft()
                    },
                    style = OrangeButtonStyle.Secondary,
                    minHeight = 36.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    OrangeText("重置", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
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

/** Persistent right-hand appearance editor for foldable / tablet two-pane layouts. */
@Composable
internal fun AppearanceSidePane(
    state: ToastAppState,
    onPickWallpaper: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OrangeTheme.colors
    var expandedAdvanced by remember { mutableStateOf(false) }
    val activeTab = if (Product.BACKDROP) state.sideAppearanceTab else AppearanceTab.TONE
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val hasDraftChanges = state.hasAppearanceDraftChanges()
    val canReset = when (activeTab) {
        AppearanceTab.BACKDROP -> backdrop.isEnabled || backdrop.official || backdrop.local
        AppearanceTab.TONE -> !tone.isDefault || tone.official || tone.local
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrangeText(
                text = if (Product.BACKDROP) "外观调节" else "图标调色",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (canReset) {
                OrangeChip(
                    label = "重置",
                    minHeight = 30.dp,
                    onClick = {
                        state.ensureAppearanceDraftInitialized()
                        if (activeTab == AppearanceTab.BACKDROP) state.resetBackdropDraft()
                        else state.resetToneDraft()
                    },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        AppearanceEditorContent(
            state = state,
            activeTab = activeTab,
            onSelectTab = { state.sideAppearanceTab = it },
            expandedAdvanced = expandedAdvanced,
            onToggleAdvanced = { expandedAdvanced = !expandedAdvanced },
            onOpenOverrides = { state.showOverridesSheet = true },
            onPickWallpaper = onPickWallpaper,
            scrollableModifier = Modifier.fillMaxWidth(),
        )

        if (hasDraftChanges) {
            Spacer(Modifier.height(12.dp))
            OrangeDivider()
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OrangeButton(
                    onClick = { state.cancelInlineAppearance() },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { state.commitInlineAppearance() },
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
    val effectiveTab = if (Product.BACKDROP) activeTab else AppearanceTab.TONE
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
        if (Product.BACKDROP) {
            OrangeSegmentedTabRow(
                tabs = AppearanceTab.entries.map { it.label },
                selectedIndex = effectiveTab.ordinal,
                onTabSelected = { onSelectTab(AppearanceTab.entries[it]) },
                accentSelected = true,
                height = 38.dp,
            )
            Spacer(Modifier.height(10.dp))
        }

        Column(modifier = scrollableModifier) {
            if (effectiveTab == AppearanceTab.BACKDROP) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BACKDROP_QUICK_PRESETS.forEach { item ->
                        val isSelected = if (!item.backdrop.hasPlate() && item.backdrop.matchesPreset(IconBackdrop.NONE)) {
                            !backdrop.hasPlate() &&
                                !backdrop.matchesPreset(IconBackdrop.NEON_NO_PLATE) &&
                                !backdrop.matchesPreset(IconBackdrop.MONET_MONO)
                        } else {
                            backdrop.matchesPreset(item.backdrop)
                        }
                        OrangeChip(
                            label = item.name,
                            selected = isSelected,
                            onClick = {
                                updateBackdrop(
                                    item.backdrop.copy(
                                        official = backdrop.official,
                                        local = backdrop.local,
                                    ),
                                )
                            },
                            minHeight = 32.dp,
                        )
                    }
                    state.savedBackdropPresets.forEach { saved ->
                        OrangeChip(
                            label = saved.name,
                            selected = backdrop.matchesPreset(saved.backdrop),
                            onClick = {
                                updateBackdrop(
                                    saved.backdrop.copy(
                                        official = backdrop.official,
                                        local = backdrop.local,
                                    ),
                                )
                            },
                            minHeight = 32.dp,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (state.wallpaperPaletteColors.isNotEmpty()) {
                        OrangeChip(
                            label = "随壁纸配色",
                            minHeight = 32.dp,
                            onClick = { state.applyWallpaperPalette() },
                        )
                    }
                    OrangeChip(
                        label = if (state.savedBackdropPresets.isEmpty()) "我的配方" else "我的配方 ${state.savedBackdropPresets.size}",
                        minHeight = 32.dp,
                        onClick = { state.showBackdropRecipeSheet = true },
                    )
                }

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
                }

                BackdropSectionTitle("前景材质")
                BackdropChoiceRow(
                    if (backdrop.hasPlate()) FOREGROUND_MATERIALS else NO_PLATE_FOREGROUND_MATERIALS,
                    backdrop.fgStyle,
                ) { fg ->
                    updateBackdrop(backdrop.copy(fgStyle = fg))
                }
                if (backdrop.fgStyle == IconBackdrop.FG_MONO_CUSTOM) {
                    BackdropColorPicker(
                        selected = backdrop.fgCustomColor,
                        wallpaperColors = state.wallpaperPaletteColors,
                    ) { color ->
                        updateBackdrop(backdrop.copy(fgCustomColor = color))
                    }
                }

                if (backdrop.needsDarkPreview()) {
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

                if (backdrop.hasPlate()) {
                    Spacer(Modifier.height(4.dp))
                    BackdropSlider("圆角", backdrop.corner, preset.corner, IconBackdrop.MIN_CORNER..IconBackdrop.MAX_CORNER) {
                        updateBackdrop(backdrop.copy(corner = it))
                    }
                    BackdropSlider("图标大小", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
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
                }

                AdvancedExpandToggle(expanded = expandedAdvanced, onClick = onToggleAdvanced)

                if (expandedAdvanced) {
                    BackdropSectionTitle("前景精调")
                    BackdropSlider("前景透明", backdrop.fgOpacity, preset.fgOpacity, IconBackdrop.MIN_FG_OPACITY..IconBackdrop.MAX_FG_OPACITY) {
                        updateBackdrop(backdrop.copy(fgOpacity = it))
                    }
                    if (backdrop.fgStyle != IconBackdrop.FG_ORIGINAL) {
                        BackdropSlider("材质融合", backdrop.fgTint, preset.fgTint) {
                            updateBackdrop(backdrop.copy(fgTint = it))
                        }
                    }
                    BackdropSlider("玻璃浮雕", backdrop.fgEmboss, preset.fgEmboss) {
                        updateBackdrop(backdrop.copy(fgEmboss = it))
                    }
                    BackdropSlider("前景辉光", backdrop.fgGlow, preset.fgGlow) {
                        updateBackdrop(backdrop.copy(fgGlow = it))
                    }
                    BackdropSlider("前景投影", backdrop.fgShadow, preset.fgShadow) {
                        updateBackdrop(backdrop.copy(fgShadow = it))
                    }
                    if (!backdrop.hasPlate() && (backdrop.fgShadow > 0 || backdrop.fgEmboss > 0)) {
                        ToneSliderRow(
                            "光向角度",
                            formatAngleLabel(backdrop.lightAngle),
                            backdrop.lightAngle.toFloat(),
                            0f..360f,
                            preset.lightAngle.toFloat(),
                        ) { angle ->
                            updateBackdrop(backdrop.copy(lightAngle = (angle.roundToInt() % 360 + 360) % 360))
                        }
                    }

                    if (backdrop.hasPlate()) {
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
            } else {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TONE_PRESETS.forEachIndexed { idx, tonePreset ->
                        val selected = if (idx == 0) tone.isDefault
                        else tone.brightness == tonePreset.tone.brightness &&
                            tone.warmth == tonePreset.tone.warmth &&
                            tone.saturation == tonePreset.tone.saturation &&
                            tone.contrast == tonePreset.tone.contrast
                        OrangeChip(
                            label = tonePreset.name,
                            selected = selected,
                            minHeight = 32.dp,
                            onClick = {
                                val nextScale = if (idx == 0) IconTone.DEFAULT_SCALE else tone.scale
                                updateTone(
                                    IconTone(
                                        tonePreset.tone.brightness,
                                        tonePreset.tone.warmth,
                                        tonePreset.tone.saturation,
                                        tonePreset.tone.contrast,
                                        nextScale,
                                        tone.official,
                                        tone.local,
                                    ),
                                )
                            },
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                ToneSliderRow("大小", "${tone.scale}%", tone.scale.toFloat(), 70f..150f, 100f) {
                    updateTone(IconTone(tone.brightness, tone.warmth, tone.saturation, tone.contrast, it.roundToInt(), tone.official, tone.local))
                }
                ToneSliderRow(
                    "亮度",
                    "${if (tone.brightness > 0) "+" else ""}${tone.brightness}",
                    tone.brightness.toFloat(),
                    -30f..30f,
                    0f,
                ) {
                    updateTone(IconTone(it.roundToInt(), tone.warmth, tone.saturation, tone.contrast, tone.scale, tone.official, tone.local))
                }

                AdvancedExpandToggle(expanded = expandedAdvanced, onClick = onToggleAdvanced)

                if (expandedAdvanced) {
                    ToneSliderRow(
                        "冷暖",
                        if (tone.warmth == 0) "0" else if (tone.warmth < 0) "冷 ${-tone.warmth}" else "暖 ${tone.warmth}",
                        tone.warmth.toFloat(),
                        -40f..40f,
                        0f,
                    ) {
                        updateTone(IconTone(tone.brightness, it.roundToInt(), tone.saturation, tone.contrast, tone.scale, tone.official, tone.local))
                    }
                    ToneSliderRow("饱和度", "${tone.saturation}%", tone.saturation.toFloat(), 0f..160f, 100f) {
                        updateTone(IconTone(tone.brightness, tone.warmth, it.roundToInt(), tone.contrast, tone.scale, tone.official, tone.local))
                    }
                    ToneSliderRow(
                        "对比度",
                        "${if (tone.contrast > 0) "+" else ""}${tone.contrast}",
                        tone.contrast.toFloat(),
                        -30f..30f,
                        0f,
                    ) {
                        updateTone(IconTone(tone.brightness, tone.warmth, tone.saturation, it.roundToInt(), tone.scale, tone.official, tone.local))
                    }

                    BackdropSectionTitle("适用范围")
                    if (Product.SMARTISAN) {
                        BackdropCheckbox("${Product.ORIGINALS_LABEL}图标", tone.official, Modifier.fillMaxWidth()) {
                            updateTone(IconTone(tone.brightness, tone.warmth, tone.saturation, tone.contrast, tone.scale, it, tone.local))
                        }
                    }
                    BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", tone.local, Modifier.fillMaxWidth()) {
                        updateTone(IconTone(tone.brightness, tone.warmth, tone.saturation, tone.contrast, tone.scale, tone.official, it))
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
