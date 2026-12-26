package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeTwoPaneLayout
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTopAppBar
import kotlin.random.Random

private val GLASS_STYLE_TABS = listOf("预设", "定制", "精调")

/**
 * Dedicated full-screen style gallery & studio for all backdrop-enabled packs (`Product.BACKDROP`: `glass` / `line`).
 * Adapts cleanly between a phone vertical preset gallery and a foldable/wide two-pane studio.
 */
@Composable
internal fun GlassStylesPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickWallpaper: () -> Unit,
    onPickBackdropImage: () -> Unit,
    onCancel: () -> Unit,
    onApply: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val useTwoPane = OrangeTheme.windowInfo.useTwoPaneLayout

    var activeTabIndex by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf(GlassLookCategory.ALL) }
    var sampleIndex by remember { mutableIntStateOf(0) }

    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val canReset = canResetBackdropStudio(backdrop, tone)
    val fadeColor = colors.pageBackground

    val sampleOptions = remember(state.library) { studioSampleIconOptions(state) }
    val safeSampleIndex = sampleIndex.coerceIn(0, sampleOptions.lastIndex)
    val (sampleKey, sampleLabel) = sampleOptions[safeSampleIndex]
    val previewRowIcons = remember(sampleOptions) { sampleOptions.take(5) }
    val previewGridIcons = remember(sampleOptions) { sampleOptions.take(9) }

    val allPresets = remember { activeBackdropPresets() }
    val activeCategories = remember(allPresets) {
        listOf(GlassLookCategory.ALL) + GlassLookCategory.entries.filter { cat ->
            cat != GlassLookCategory.ALL && allPresets.any { it.category == cat }
        }
    }
    val filteredPresets = remember(selectedCategory, allPresets) {
        if (selectedCategory == GlassLookCategory.ALL) allPresets
        else allPresets.filter { it.category == selectedCategory }
    }

    fun updateBackdrop(next: IconBackdrop) {
        state.comparingOriginalAppearance = false
        state.ensureAppearanceDraftInitialized()
        state.updateBackdropDraft(next)
    }

    fun updateTone(next: IconTone) {
        state.comparingOriginalAppearance = false
        state.ensureAppearanceDraftInitialized()
        state.updateToneDraft(next)
    }

    fun applyPair(nextBd: IconBackdrop, nextTone: IconTone) {
        state.comparingOriginalAppearance = false
        state.ensureAppearanceDraftInitialized()
        state.updateBackdropDraft(nextBd)
        state.updateToneDraft(nextTone)
    }

    val controlsPane: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxSize()) {
            OrangeSegmentedTabRow(
                tabs = GLASS_STYLE_TABS,
                selectedIndex = activeTabIndex,
                onTabSelected = { activeTabIndex = it },
                accentSelected = true,
                height = 36.dp,
            )
            Spacer(Modifier.height(8.dp))

            when (activeTabIndex) {
                0 -> GlassGalleryPresetsPane(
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
                    backdrop = backdrop,
                    tone = tone,
                    fadeColor = fadeColor,
                    onUpdateBackdrop = ::updateBackdrop,
                    onUpdateTone = ::updateTone,
                    onApplyPair = ::applyPair,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                1 -> Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .orangeOverScroll()
                        .padding(bottom = 12.dp),
                ) {
                    GlassCustomTab(
                        state = state,
                        backdrop = backdrop,
                        tone = tone,
                        fadeColor = fadeColor,
                        onUpdateBackdrop = ::updateBackdrop,
                        onUpdateTone = ::updateTone,
                        onApplyPair = ::applyPair,
                        onPickBackdropImage = onPickBackdropImage,
                    )
                }
                else -> Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .orangeOverScroll()
                        .padding(bottom = 12.dp),
                ) {
                    GlassAdvancedTab(
                        state = state,
                        backdrop = backdrop,
                        tone = tone,
                        onUpdateBackdrop = ::updateBackdrop,
                        onUpdateTone = ::updateTone,
                        onOpenOverrides = { state.showOverridesSheet = true },
                    )
                }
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
            title = "样式工坊",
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
                Spacer(Modifier.width(6.dp))
                OrangeChip(
                    label = "上传",
                    minHeight = 30.dp,
                    onClick = onPickBackdropImage,
                )
            },
        )

        val activeTag = shortGlassStyleLabel(backdrop, tone)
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
                            onApplyWallpaperHarmony = { state.applyGlassWallpaperHarmony() },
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
                                state.resetBackdropStudioDraft()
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
                    onApplyWallpaperHarmony = { state.applyGlassWallpaperHarmony() },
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
                        state.resetBackdropStudioDraft()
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
private fun GlassGalleryPresetsPane(
    state: ToastAppState,
    allPresets: List<GlassLookPreset>,
    categories: List<GlassLookCategory>,
    filteredPresets: List<GlassLookPreset>,
    selectedCategory: GlassLookCategory,
    onSelectCategory: (GlassLookCategory) -> Unit,
    sampleKey: String,
    sampleLabel: String,
    showSampleSwitch: Boolean,
    onCycleSample: () -> Unit,
    backdrop: IconBackdrop,
    tone: IconTone,
    fadeColor: Color,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onApplyPair: (IconBackdrop, IconTone) -> Unit,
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
                            val candidates = filteredPresets.filterNot { it.matches(backdrop, tone) }.ifEmpty { allPresets }
                            val pick = candidates[Random.nextInt(candidates.size)]
                            val (nb, nt) = pick.applyTo(backdrop, tone)
                            onApplyPair(nb, nt)
                        },
                    )
                }
                item(key = "remix") {
                    OrangeChip(
                        label = "混搭",
                        minHeight = 30.dp,
                        onClick = {
                            val (nb, nt) = remixBackdropStyle(backdrop, tone)
                            onApplyPair(nb, nt)
                        },
                    )
                }
                if (tone.fgStyle == IconTone.FG_STICKER_BORDER) {
                    item(key = "sticker_holo_toggle") {
                        val holoOn = tone.colorHarmony == IconTone.HARMONY_CYBER_COOL
                        OrangeChip(
                            label = "幻彩",
                            selected = holoOn,
                            minHeight = 30.dp,
                            onClick = {
                                onUpdateTone(
                                    if (holoOn) {
                                        tone.copy(colorHarmony = IconTone.HARMONY_NONE, colorHarmonyStrength = 0)
                                    } else {
                                        tone.copy(
                                            fgTint = 100,
                                            fgEmboss = 76,
                                            colorHarmony = IconTone.HARMONY_CYBER_COOL,
                                            colorHarmonyStrength = 100,
                                        )
                                    },
                                )
                            },
                        )
                    }
                }
                if (tone.fgStyle == IconTone.FG_DUOTONE_REMAP) {
                    item(key = "mac84_invert_toggle") {
                        OrangeChip(
                            label = "反色",
                            minHeight = 30.dp,
                            onClick = {
                                onUpdateTone(
                                    tone.copy(
                                        fgCustomColor = tone.fgSecondaryColor,
                                        fgSecondaryColor = tone.fgCustomColor,
                                    ),
                                )
                            },
                        )
                    }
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

        // Contextual quick color / metal palette bar when active preset exposes one.
        val plateUsesCustomColor = backdrop.hasPlate() && (
            ((backdrop.isGlass() || backdrop.isOutline()) && backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) ||
                (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM)
            )
        val fgUsesDual = tone.fgStyle == IconTone.FG_DUOTONE ||
            (tone.fgStyle == IconTone.FG_LINE_NEON && tone.colorHarmony == IconTone.HARMONY_WALLPAPER)
        val fgUsesMetal = tone.fgStyle == IconTone.FG_METAL_RELIEF
        val fgUsesSticker = tone.fgStyle == IconTone.FG_STICKER_BORDER
        val fgUsesMac84 = tone.fgStyle == IconTone.FG_DUOTONE_REMAP
        val plateUsesDual = plateUsesCustomColor && backdrop.dualColorPlate
        val fgUsesCustomColor = tone.fgStyle == IconTone.FG_MONO_CUSTOM || tone.fgStyle == IconTone.FG_OUTLINE_CUSTOM
        if (fgUsesDual || fgUsesMetal || fgUsesSticker || fgUsesMac84 || plateUsesDual) {
            Spacer(Modifier.height(6.dp))
            val stripPalettes = when {
                fgUsesMetal -> METAL_RELIEF_PALETTES
                fgUsesSticker -> STICKER_PALETTES
                fgUsesMac84 -> MAC84_PALETTES
                else -> DUOTONE_PALETTES
            }
            DuotonePaletteStrip(
                selectedStart = if (fgUsesDual || fgUsesMetal || fgUsesSticker || fgUsesMac84) tone.fgCustomColor else backdrop.customColor,
                selectedEnd = if (fgUsesDual || fgUsesMetal || fgUsesSticker || fgUsesMac84) tone.fgSecondaryColor else backdrop.secondaryColor,
                fadeColor = fadeColor,
                palettes = stripPalettes,
                onSelect = { pal ->
                    when {
                        fgUsesSticker -> onUpdateTone(
                            tone.copy(
                                fgCustomColor = pal.startColor,
                                fgSecondaryColor = pal.endColor,
                                fgTint = if (tone.fgTint == 0) 100 else tone.fgTint,
                                colorHarmony = IconTone.HARMONY_NONE,
                                colorHarmonyStrength = 0,
                            ),
                        )
                        fgUsesDual || fgUsesMetal || fgUsesMac84 ->
                            onUpdateTone(tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor))
                        else -> {
                            val nextBd = backdrop.copy(customColor = pal.startColor, secondaryColor = pal.endColor)
                            if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                                val lum = 0.5 * (IconBackdrop.relativeLuminance(pal.startColor) + IconBackdrop.relativeLuminance(pal.endColor))
                                onApplyPair(nextBd, tone.copy(fgStyle = if (lum > 0.56) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE))
                            } else {
                                onUpdateBackdrop(nextBd)
                            }
                        }
                    }
                },
            )
        } else if (plateUsesCustomColor || fgUsesCustomColor) {
            val activeColor = if (plateUsesCustomColor) backdrop.customColor else tone.fgCustomColor
            Spacer(Modifier.height(6.dp))
            MonetQuickColorStrip(
                selected = activeColor,
                wallpaperColors = state.wallpaperPaletteColors,
                fadeColor = fadeColor,
                onSelect = { color ->
                    if (plateUsesCustomColor) {
                        val nextBd = backdrop.copy(customColor = color)
                        if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                            val bright = ColorContrastPolicy.isBright(color)
                            onApplyPair(nextBd, tone.copy(fgStyle = if (bright) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE))
                        } else {
                            onUpdateBackdrop(nextBd)
                        }
                    } else {
                        onUpdateTone(tone.copy(fgCustomColor = color))
                    }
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
            if (selectedCategory == GlassLookCategory.ALL && state.savedAppearancePresets.isNotEmpty()) {
                items(state.savedAppearancePresets, key = { "saved_${it.id}" }) { saved ->
                    StudioPresetGridCard(
                        loader = state.iconLoader,
                        sampleKey = sampleKey,
                        label = saved.name,
                        backdrop = saved.backdrop,
                        tone = saved.tone,
                        tuning = state.glassIconTuning,
                        brandColors = state.brandColors,
                        darkStage = IconBackdrop.needsDarkPreview(saved.backdrop, saved.tone),
                        selected = saved.matches(backdrop, tone),
                        onClick = {
                            onApplyPair(
                                saved.backdrop.copy(official = backdrop.official, local = backdrop.local),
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
                    backdrop = preset.backdrop,
                    tone = preset.tone,
                    tuning = state.glassIconTuning,
                    brandColors = state.brandColors,
                    darkStage = preset.darkCardStage,
                    selected = preset.matches(backdrop, tone),
                    onClick = {
                        val (nb, nt) = preset.applyTo(backdrop, tone)
                        onApplyPair(nb, nt)
                    },
                )
            }
        }
    }
}
