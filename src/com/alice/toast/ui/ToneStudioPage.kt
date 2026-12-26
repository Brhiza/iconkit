package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeTwoPaneLayout
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTopAppBar
import kotlin.math.roundToInt
import kotlin.random.Random

private val TONE_STUDIO_TABS = listOf("预设", "色彩", "质感")

internal fun canResetToneStudio(tone: IconTone): Boolean =
    tone.hasColorOrFx() || tone.official || tone.local

/**
 * Dedicated full-screen tone & foreground-craft studio for universal base packs (`!Product.BACKDROP`).
 * Shares preview stage, wallpaper controls, preset cards, material pickers, and action bar with GlassStylesPage.
 */
@Composable
internal fun ToneStudioPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickWallpaper: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val useTwoPane = OrangeTheme.windowInfo.useTwoPaneLayout

    var activeTabIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(ToneLookCategory.ALL) }
    var sampleIndex by remember { mutableIntStateOf(0) }

    val tone = state.effectiveGlobalTone()
    val canReset = canResetToneStudio(tone)
    val fadeColor = colors.pageBackground

    val sampleOptions = remember(state.library) { studioSampleIconOptions(state) }
    val safeSampleIndex = sampleIndex.coerceIn(0, sampleOptions.lastIndex)
    val (sampleKey, sampleLabel) = sampleOptions[safeSampleIndex]
    val previewRowIcons = remember(sampleOptions) { sampleOptions.take(5) }
    val previewGridIcons = remember(sampleOptions) { sampleOptions.take(9) }

    val allPresets = remember { activeUniversalTonePresets() }
    val activeCategories = remember { activeToneCategories() }
    val filteredPresets = remember(selectedCategory, allPresets) {
        if (selectedCategory == ToneLookCategory.ALL) allPresets
        else allPresets.filter { it.category == selectedCategory }
    }

    fun updateTone(next: IconTone) {
        state.comparingOriginalAppearance = false
        state.ensureAppearanceDraftInitialized()
        state.updateToneDraft(next)
    }

    val controlsPane: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            OrangeSegmentedTabRow(
                tabs = TONE_STUDIO_TABS,
                selectedIndex = activeTabIndex,
                onTabSelected = { activeTabIndex = it },
                accentSelected = true,
                height = 36.dp,
            )
            Spacer(Modifier.height(8.dp))

            when (activeTabIndex) {
                0 -> ToneGalleryPresetsPane(
                    state = state,
                    allPresets = allPresets,
                    categories = activeCategories,
                    filteredPresets = filteredPresets,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    sampleKey = sampleKey,
                    sampleLabel = sampleLabel,
                    showSampleSwitch = sampleOptions.size > 1,
                    onCycleSample = { sampleIndex = (safeSampleIndex + 1) % sampleOptions.size },
                    tone = tone,
                    fadeColor = fadeColor,
                    onUpdateTone = ::updateTone,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                1 -> ToneColorTab(
                    state = state,
                    tone = tone,
                    fadeColor = fadeColor,
                    onUpdateTone = ::updateTone,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                else -> ToneCraftTab(
                    state = state,
                    tone = tone,
                    fadeColor = fadeColor,
                    onUpdateTone = ::updateTone,
                    onOpenOverrides = { state.showOverridesSheet = true },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground)
            .padding(
                start = contentPadding.calculateStartPadding(layoutDir),
                top = contentPadding.calculateTopPadding(),
                end = contentPadding.calculateEndPadding(layoutDir),
                bottom = contentPadding.calculateBottomPadding(),
            ),
    ) {
        OrangeTopAppBar(
            title = "调色工坊",
            compact = true,
            applyStatusBarsPadding = false,
            navigationIcon = {
                OrangeIconButton(onClick = onCancel, size = 36.dp) {
                    ToastBackIcon(size = 18.dp, tint = colors.textPrimary)
                }
            },
            actions = {
                OrangeChip(
                    label = if (state.savedAppearancePresets.isEmpty()) "配方" else "配方 ${state.savedAppearancePresets.size}",
                    minHeight = 30.dp,
                    onClick = { state.showAppearanceRecipeSheet = true },
                )
            },
        )

        val activeTag = shortToneLabel(tone)
        if (useTwoPane) {
            OrangeTwoPaneLayout(
                showDetailOnCompact = false,
                maxMasterWidth = 420.dp,
                masterPane = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 12.dp),
                    ) {
                        StudioLivePreviewStage(
                            state = state,
                            icons = previewGridIcons,
                            compact = false,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        )
                        Spacer(Modifier.height(10.dp))
                        StudioWallpaperQuickRow(
                            state = state,
                            activeTag = activeTag,
                            fadeColor = fadeColor,
                            onPickWallpaper = onPickWallpaper,
                            onApplyWallpaperHarmony = { state.applyUniversalWallpaperHarmony() },
                        )
                        Spacer(Modifier.height(10.dp))
                        OrangeDivider()
                        Spacer(Modifier.height(10.dp))
                        StudioActionBar(
                            canReset = canReset,
                            hasDraftChanges = state.hasAppearanceDraftChanges(),
                            comparingOriginal = state.comparingOriginalAppearance,
                            onReset = {
                                state.comparingOriginalAppearance = false
                                state.resetToneStudioDraft()
                            },
                            onToggleCompare = { state.comparingOriginalAppearance = !state.comparingOriginalAppearance },
                            onCancel = onCancel,
                            onApply = onApply,
                        )
                    }
                },
                detailPane = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
                    ) {
                        controlsPane()
                    }
                },
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                StudioLivePreviewStage(
                    state = state,
                    icons = previewRowIcons,
                    compact = true,
                    modifier = Modifier.fillMaxWidth().height(126.dp),
                )
                Spacer(Modifier.height(8.dp))
                StudioWallpaperQuickRow(
                    state = state,
                    activeTag = activeTag,
                    fadeColor = fadeColor,
                    onPickWallpaper = onPickWallpaper,
                    onApplyWallpaperHarmony = { state.applyUniversalWallpaperHarmony() },
                )
                Spacer(Modifier.height(8.dp))
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    controlsPane()
                }
            }
            OrangeDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                StudioActionBar(
                    canReset = canReset,
                    hasDraftChanges = state.hasAppearanceDraftChanges(),
                    comparingOriginal = state.comparingOriginalAppearance,
                    onReset = {
                        state.comparingOriginalAppearance = false
                        state.resetToneStudioDraft()
                    },
                    onToggleCompare = { state.comparingOriginalAppearance = !state.comparingOriginalAppearance },
                    onCancel = onCancel,
                    onApply = onApply,
                )
            }
        }
    }
}

@Composable
private fun ToneGalleryPresetsPane(
    state: ToastAppState,
    allPresets: List<ToneLookPreset>,
    categories: List<ToneLookCategory>,
    filteredPresets: List<ToneLookPreset>,
    selectedCategory: ToneLookCategory,
    onSelectCategory: (ToneLookCategory) -> Unit,
    sampleKey: String,
    sampleLabel: String,
    showSampleSwitch: Boolean,
    onCycleSample: () -> Unit,
    tone: IconTone,
    fadeColor: Color,
    onUpdateTone: (IconTone) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Box(modifier = Modifier.fillMaxWidth()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(end = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(categories, key = { it.name }) { cat ->
                    OrangeChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        minHeight = 30.dp,
                        onClick = { onSelectCategory(cat) },
                    )
                }
                item(key = "shuffle") {
                    OrangeChip(
                        label = "随机",
                        minHeight = 30.dp,
                        onClick = {
                            val candidates = filteredPresets.filterNot { it.matches(tone) }.ifEmpty { allPresets }
                            val pick = candidates[Random.nextInt(candidates.size)]
                            onUpdateTone(pick.applyTo(tone))
                        },
                    )
                }
                item(key = "remix") {
                    OrangeChip(
                        label = "混搭",
                        minHeight = 30.dp,
                        onClick = { onUpdateTone(remixToneStyle(tone)) },
                    )
                }
                if (showSampleSwitch) {
                    item(key = "sample_switch") {
                        OrangeChip(
                            label = "样板 · $sampleLabel",
                            minHeight = 30.dp,
                            onClick = onCycleSample,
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

        // Contextual quick color / duotone / metal palette strip matching current tone.
        val fgUsesDual = tone.fgStyle == IconTone.FG_DUOTONE ||
            tone.fgStyle == IconTone.FG_DUOTONE_REMAP ||
            tone.fgStyle == IconTone.FG_ACCENT_REMAP ||
            tone.fgStyle == IconTone.FG_STICKER_BORDER ||
            tone.fgStyle == IconTone.FG_DOT_MATRIX
        val fgUsesMetal = tone.fgStyle == IconTone.FG_METAL_RELIEF ||
            tone.fgStyle == IconTone.FG_METAL_REMAP
        val fgUsesCustom = tone.fgStyle == IconTone.FG_MONO_CUSTOM ||
            tone.fgStyle == IconTone.FG_OUTLINE_CUSTOM ||
            tone.colorHarmony == IconTone.HARMONY_WALLPAPER
        if (fgUsesDual || fgUsesMetal) {
            val palettes = when (tone.fgStyle) {
                IconTone.FG_METAL_RELIEF -> METAL_RELIEF_PALETTES
                IconTone.FG_DUOTONE_REMAP -> MAC84_PALETTES
                IconTone.FG_METAL_REMAP -> BLACKGOLD_PALETTES
                IconTone.FG_ACCENT_REMAP -> BRAUN_PALETTES
                IconTone.FG_STICKER_BORDER -> STICKER_PALETTES
                IconTone.FG_DOT_MATRIX -> DOTMATRIX_PALETTES
                else -> DUOTONE_PALETTES
            }
            Spacer(Modifier.height(6.dp))
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    DuotonePaletteStrip(
                        selectedStart = tone.fgCustomColor,
                        selectedEnd = tone.fgSecondaryColor,
                        fadeColor = fadeColor,
                        palettes = palettes,
                        onSelect = { pal ->
                            val next = when (tone.fgStyle) {
                                IconTone.FG_STICKER_BORDER ->
                                    tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor, colorHarmony = IconTone.HARMONY_NONE, colorHarmonyStrength = 0)
                                IconTone.FG_DOT_MATRIX ->
                                    tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100)
                                else ->
                                    tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor)
                            }
                            onUpdateTone(next)
                        },
                    )
                }
                if (tone.fgStyle == IconTone.FG_DUOTONE_REMAP) {
                    OrangeChip(
                        label = "反色",
                        selected = false,
                        minHeight = 28.dp,
                        onClick = {
                            onUpdateTone(tone.copy(fgCustomColor = tone.fgSecondaryColor, fgSecondaryColor = tone.fgCustomColor))
                        },
                    )
                } else if (tone.fgStyle == IconTone.FG_STICKER_BORDER) {
                    val holo = tone.colorHarmony == IconTone.HARMONY_CYBER_COOL
                    OrangeChip(
                        label = "幻彩",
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
                } else if (tone.fgStyle == IconTone.FG_DOT_MATRIX) {
                    val mono = tone.colorHarmony == IconTone.HARMONY_WALLPAPER
                    OrangeChip(
                        label = if (mono) "单色" else "原彩",
                        selected = mono,
                        minHeight = 28.dp,
                        onClick = {
                            onUpdateTone(
                                tone.copy(
                                    colorHarmony = if (mono) IconTone.HARMONY_NONE else IconTone.HARMONY_WALLPAPER,
                                    colorHarmonyStrength = if (mono) 0 else 100,
                                ),
                            )
                        },
                    )
                }
            }
        } else if (fgUsesCustom) {
            Spacer(Modifier.height(6.dp))
            MonetQuickColorStrip(
                selected = tone.fgCustomColor,
                wallpaperColors = state.wallpaperPaletteColors,
                fadeColor = fadeColor,
                onSelect = { color ->
                    onUpdateTone(tone.copy(fgCustomColor = color))
                },
            )
        }

        Spacer(Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 104.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().orangeOverScroll(),
            contentPadding = PaddingValues(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (selectedCategory == ToneLookCategory.ALL && state.savedAppearancePresets.isNotEmpty()) {
                items(state.savedAppearancePresets, key = { "saved_${it.id}" }) { saved ->
                    StudioPresetGridCard(
                        loader = state.iconLoader,
                        sampleKey = sampleKey,
                        label = saved.name,
                        backdrop = null,
                        tone = saved.tone,
                        darkStage = IconBackdrop.needsDarkPreview(IconBackdrop.NONE, saved.tone),
                        selected = saved.matches(IconBackdrop.NONE, tone),
                        onClick = {
                            onUpdateTone(
                                saved.tone.copy(
                                    scale = tone.scale,
                                    official = tone.official,
                                    local = tone.local,
                                ),
                            )
                        },
                    )
                }
            }
            items(filteredPresets, key = { it.id }) { preset ->
                StudioPresetGridCard(
                    loader = state.iconLoader,
                    sampleKey = sampleKey,
                    label = preset.name,
                    backdrop = null,
                    tone = preset.tone,
                    darkStage = preset.darkCardStage,
                    selected = preset.matches(tone),
                    onClick = { onUpdateTone(preset.applyTo(tone)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToneColorTab(
    state: ToastAppState,
    tone: IconTone,
    fadeColor: Color,
    onUpdateTone: (IconTone) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .orangeOverScroll()
            .padding(bottom = 12.dp),
    ) {
        ColorHarmonySection(
            state = state,
            tone = tone,
            fadeColor = fadeColor,
            onUpdateTone = onUpdateTone,
        )

        BackdropSectionTitle("快捷色彩")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TONE_PRESETS.forEachIndexed { idx, tonePreset ->
                val selected = if (idx == 0) {
                    tone.isColorDefault
                } else {
                    tone.brightness == tonePreset.tone.brightness &&
                        tone.warmth == tonePreset.tone.warmth &&
                        tone.saturation == tonePreset.tone.saturation &&
                        tone.contrast == tonePreset.tone.contrast
                }
                OrangeChip(
                    label = tonePreset.name,
                    selected = selected,
                    minHeight = 30.dp,
                    onClick = {
                        if (idx == 0) {
                            onUpdateTone(tone.copy(brightness = 0, warmth = 0, saturation = 100, contrast = 0))
                        } else {
                            onUpdateTone(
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
        }
        Spacer(Modifier.height(6.dp))
        ToneColorSliders(tone = tone, includeScale = true, onChange = onUpdateTone)
    }
}

@Composable
private fun ToneCraftTab(
    state: ToastAppState,
    tone: IconTone,
    fadeColor: Color,
    onUpdateTone: (IconTone) -> Unit,
    onOpenOverrides: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .orangeOverScroll()
            .padding(bottom = 12.dp),
    ) {
        ForegroundMaterialSection(
            state = state,
            tone = tone,
            hasPlate = false,
            fadeColor = fadeColor,
            onUpdateTone = onUpdateTone,
        )

        BackdropSectionTitle("质感参数")
        ForegroundFxSliders(
            tone = tone,
            backdrop = IconBackdrop.NONE,
            hasPlate = false,
            showOpacity = true,
            tintLabel = if (tone.isOutlineStyle()) "线条粗细" else "材质融合",
            onChange = onUpdateTone,
        )
        val resolvedShadow = tone.resolvedFgShadow(IconBackdrop.NONE)
        if (resolvedShadow > 0 || tone.fgEmboss > 0) {
            ToneSliderRow(
                "光向角度",
                formatAngleLabel(tone.fgLightAngle),
                tone.fgLightAngle.toFloat(),
                0f..360f,
                IconTone.DEFAULT_FG_LIGHT_ANGLE.toFloat(),
            ) { angle ->
                onUpdateTone(tone.copy(fgLightAngle = (angle.roundToInt() % 360 + 360) % 360))
            }
        }

        BackdropSectionTitle("适用范围")
        if (Product.SMARTISAN) {
            BackdropCheckbox("${Product.ORIGINALS_LABEL}图标（仅调色与质感）", tone.official, Modifier.fillMaxWidth()) { checked ->
                onUpdateTone(tone.copy(official = checked))
            }
        }
        BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", tone.local, Modifier.fillMaxWidth()) { checked ->
            onUpdateTone(tone.copy(local = checked))
        }

        StudioOverridesHintCard(
            overrideCount = state.toneProfile.overrideCount(),
            onClick = onOpenOverrides,
        )
    }
}
