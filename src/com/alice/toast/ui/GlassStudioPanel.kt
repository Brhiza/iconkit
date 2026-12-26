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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeText
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class GlassStudioTab(val label: String) {
    PRESETS("预设"),
    CUSTOM("定制"),
    ADVANCED("精调"),
}

internal enum class GlassBaseFamily(val label: String) {
    NONE("无底板"),
    LIQUID("液态玻璃"),
    KEYCAP("立体键帽"),
    BEZEL("精工表圈"),
    COIN("滚边银币"),
    ACRYLIC("导光灯牌"),
    PRISM("棱镜冰砖"),
    POP("波普漫卡"),
    FRAME("胶片画框"),
    STAMP("齿孔邮票"),
    CARTRIDGE("复古卡带"),
    CRT("荧光机匣"),
    SCULPT("陶瓷软雕"),
    OUTLINE("细框"),
    DARK("暗夜黑曜"),
    SOLID("陶瓷纯彩"),
}

internal fun currentBaseFamily(backdrop: IconBackdrop): GlassBaseFamily = when {
    !backdrop.hasPlate() -> GlassBaseFamily.NONE
    backdrop.isGlass() -> GlassBaseFamily.LIQUID
    backdrop.style == IconBackdrop.STYLE_KEYCAP -> GlassBaseFamily.KEYCAP
    backdrop.style == IconBackdrop.STYLE_BEZEL -> GlassBaseFamily.BEZEL
    backdrop.style == IconBackdrop.STYLE_COIN -> GlassBaseFamily.COIN
    backdrop.style == IconBackdrop.STYLE_ACRYLIC -> GlassBaseFamily.ACRYLIC
    backdrop.style == IconBackdrop.STYLE_PRISM -> GlassBaseFamily.PRISM
    backdrop.style == IconBackdrop.STYLE_POP -> GlassBaseFamily.POP
    backdrop.style == IconBackdrop.STYLE_FRAME -> GlassBaseFamily.FRAME
    backdrop.style == IconBackdrop.STYLE_STAMP -> GlassBaseFamily.STAMP
    backdrop.style == IconBackdrop.STYLE_CARTRIDGE -> GlassBaseFamily.CARTRIDGE
    backdrop.style == IconBackdrop.STYLE_CRT -> GlassBaseFamily.CRT
    backdrop.style == IconBackdrop.STYLE_SCULPT -> GlassBaseFamily.SCULPT
    backdrop.isOutline() -> GlassBaseFamily.OUTLINE
    backdrop.style == IconBackdrop.STYLE_DARK -> GlassBaseFamily.DARK
    else -> GlassBaseFamily.SOLID
}

internal fun switchBaseFamily(
    family: GlassBaseFamily,
    curBackdrop: IconBackdrop,
    curTone: IconTone,
): Pair<IconBackdrop, IconTone> {
    val keepShape = curBackdrop.hasPlate()
    val corner = if (keepShape) curBackdrop.corner else 25
    val squircle = if (keepShape) curBackdrop.squircle else true
    val base = when (family) {
        GlassBaseFamily.NONE -> IconBackdrop.NONE
        GlassBaseFamily.LIQUID -> IconBackdrop.HYPER_GLASS.copy(corner = corner, squircle = squircle)
        GlassBaseFamily.KEYCAP -> IconBackdrop.KEYCAP_DARK
        GlassBaseFamily.BEZEL -> IconBackdrop.BEZEL_GOLD
        GlassBaseFamily.COIN -> IconBackdrop.COIN_MEDALLION
        GlassBaseFamily.ACRYLIC -> IconBackdrop.ACRYLIC_NEON
        GlassBaseFamily.PRISM -> IconBackdrop.ICE_PRISM
        GlassBaseFamily.POP -> IconBackdrop.POP_COMIC
        GlassBaseFamily.FRAME -> IconBackdrop.POLAROID_FRAME
        GlassBaseFamily.STAMP -> IconBackdrop.POSTAGE_STAMP
        GlassBaseFamily.CARTRIDGE -> IconBackdrop.RETRO_CARTRIDGE
        GlassBaseFamily.CRT -> IconBackdrop.CRT_DISPLAY
        GlassBaseFamily.SCULPT -> IconBackdrop.SOFT_SCULPT
        GlassBaseFamily.OUTLINE -> IconBackdrop.NEON_FRAME.copy(corner = corner, squircle = squircle)
        GlassBaseFamily.DARK -> IconBackdrop.OBSIDIAN_SQUIRCLE.copy(corner = corner, squircle = squircle)
        GlassBaseFamily.SOLID -> IconBackdrop.CERAMIC_SQUIRCLE.copy(corner = corner, squircle = squircle)
    }.copy(official = curBackdrop.official, local = curBackdrop.local)

    val nextTone = when (family) {
        GlassBaseFamily.NONE -> curTone.copy(fgStyle = if (curTone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else curTone.fgStyle, fgGlow = 0, fgShadow = IconTone.FG_SHADOW_AUTO)
        GlassBaseFamily.LIQUID -> curTone.copy(fgStyle = IconTone.FG_FROSTED_WHITE, fgGlow = 0, fgShadow = IconTone.FG_SHADOW_AUTO)
        GlassBaseFamily.KEYCAP -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 48)
        GlassBaseFamily.BEZEL -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgTint = 56, fgGlow = 0, fgShadow = 68)
        GlassBaseFamily.COIN -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFEFF4FA.toInt(), fgSecondaryColor = 0xFF7D889B.toInt(), fgTint = 58, fgGlow = 0, fgShadow = 68)
        GlassBaseFamily.ACRYLIC -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 32, fgShadow = 46)
        GlassBaseFamily.PRISM -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 48)
        GlassBaseFamily.POP -> curTone.copy(fgStyle = IconTone.FG_INK_OUTLINE, fgTint = 56, fgGlow = 0, fgShadow = 0)
        GlassBaseFamily.FRAME -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 72)
        GlassBaseFamily.STAMP -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 64)
        GlassBaseFamily.CARTRIDGE -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 44)
        GlassBaseFamily.CRT -> curTone.copy(fgStyle = IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 42, fgShadow = 0)
        GlassBaseFamily.SCULPT -> curTone.copy(fgStyle = IconTone.FG_DEBOSSED, fgTint = 56, fgGlow = 0, fgShadow = 32)
        GlassBaseFamily.OUTLINE -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = curTone.fgGlow.coerceAtLeast(24), fgShadow = 28)
        GlassBaseFamily.DARK -> curTone.copy(fgStyle = if (curTone.fgStyle == IconTone.FG_MONO_CHARCOAL) IconTone.FG_FROSTED_WHITE else IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 48)
        GlassBaseFamily.SOLID -> curTone.copy(fgStyle = if (curTone.fgStyle == IconTone.FG_MONO_WHITE || curTone.fgStyle == IconTone.FG_FROSTED_WHITE) IconTone.FG_ORIGINAL else curTone.fgStyle, fgGlow = 0, fgShadow = 18)
    }
    return base to nextTone
}

@Composable
internal fun GlassStudioContent(
    state: ToastAppState,
    onOpenOverrides: () -> Unit,
    onPickWallpaper: () -> Unit,
    fadeColor: Color = OrangeTheme.colors.pageBackground.copy(alpha = 0.90f),
    scrollableModifier: Modifier,
) {
    var activeTabIndex by remember { mutableIntStateOf(0) }
    val activeTab = GlassStudioTab.entries[activeTabIndex.coerceIn(0, GlassStudioTab.entries.lastIndex)]
    var selectedCategory by remember { mutableStateOf(GlassLookCategory.ALL) }
    var sampleIndex by remember { mutableIntStateOf(0) }

    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val sampleOptions = remember(state.library) {
        val preferredSpecs = listOf(
            "iconbe3df197" to "微信",
            "cn_red" to "小红书",
            "icone350847b" to "高德",
            "iconb800c572" to "Chrome",
        )
        val found = ArrayList<Pair<String, String>>(4)
        for ((id, label) in preferredSpecs) {
            if (state.hasIcon(id)) {
                found.add("t/$id" to label)
            }
        }
        if (found.isEmpty()) {
            state.library.asSequence().filter { !it.officialOnly }.take(4).forEach {
                found.add("t/${it.id}" to it.shortLabel)
            }
        }
        if (found.isEmpty()) {
            found.add("t/toast_self" to "自身")
        }
        found.toList()
    }
    val safeSampleIndex = sampleIndex.coerceIn(0, sampleOptions.lastIndex)
    val (sampleKey, sampleLabel) = sampleOptions[safeSampleIndex]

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

    Column(modifier = Modifier.fillMaxWidth()) {
        OrangeSegmentedTabRow(
            tabs = GlassStudioTab.entries.map { it.label },
            selectedIndex = activeTabIndex,
            onTabSelected = { activeTabIndex = it },
            accentSelected = true,
            height = 36.dp,
        )
        Spacer(Modifier.height(8.dp))

        GlassStudioQuickRow(state = state, fadeColor = fadeColor, onPickWallpaper = onPickWallpaper)
        Spacer(Modifier.height(8.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = scrollableModifier) {
                when (activeTab) {
                    GlassStudioTab.PRESETS -> GlassPresetsTab(
                        state = state,
                        sampleKey = sampleKey,
                        sampleLabel = sampleLabel,
                        showSampleSwitch = sampleOptions.size > 1,
                        onCycleSample = { sampleIndex = (safeSampleIndex + 1) % sampleOptions.size },
                        backdrop = backdrop,
                        tone = tone,
                        fadeColor = fadeColor,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { selectedCategory = it },
                        onUpdateBackdrop = ::updateBackdrop,
                        onUpdateTone = ::updateTone,
                        onApplyPair = ::applyPair,
                    )
                    GlassStudioTab.CUSTOM -> GlassCustomTab(
                        state = state,
                        backdrop = backdrop,
                        tone = tone,
                        onUpdateBackdrop = ::updateBackdrop,
                        onUpdateTone = ::updateTone,
                        onApplyPair = ::applyPair,
                    )
                    GlassStudioTab.ADVANCED -> GlassAdvancedTab(
                        state = state,
                        backdrop = backdrop,
                        tone = tone,
                        onUpdateBackdrop = ::updateBackdrop,
                        onUpdateTone = ::updateTone,
                        onOpenOverrides = onOpenOverrides,
                    )
                }
                if (activeTab != GlassStudioTab.PRESETS) {
                    Spacer(Modifier.height(10.dp))
                }
            }
            if (activeTab != GlassStudioTab.PRESETS) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, fadeColor))),
                )
            }
        }
    }
}

@Composable
private fun GlassStudioQuickRow(
    state: ToastAppState,
    fadeColor: Color,
    onPickWallpaper: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
                        onClick = { state.applyGlassWallpaperHarmony() },
                    )
                }
            }
            item(key = "size_jump") {
                OrangeChip(
                    label = "大小",
                    minHeight = 28.dp,
                    onClick = { state.inlineAppearanceTab = AppearanceTab.SIZE },
                )
            }
            item(key = "recipe") {
                OrangeChip(
                    label = if (state.savedAppearancePresets.isEmpty()) "我的配方" else "配方 ${state.savedAppearancePresets.size}",
                    minHeight = 28.dp,
                    onClick = { state.showAppearanceRecipeSheet = true },
                )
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

@Composable
private fun GlassPresetsTab(
    state: ToastAppState,
    sampleKey: String,
    sampleLabel: String,
    showSampleSwitch: Boolean,
    onCycleSample: () -> Unit,
    backdrop: IconBackdrop,
    tone: IconTone,
    fadeColor: Color,
    selectedCategory: GlassLookCategory,
    onSelectCategory: (GlassLookCategory) -> Unit,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onApplyPair: (IconBackdrop, IconTone) -> Unit,
) {
    val filtered = remember(selectedCategory) {
        if (selectedCategory == GlassLookCategory.ALL) GLASS_LOOK_PRESETS
        else GLASS_LOOK_PRESETS.filter { it.category == selectedCategory }
    }
    val cardsRowState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val savedOffset = if (selectedCategory == GlassLookCategory.ALL) state.savedAppearancePresets.size else 0
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(GlassLookCategory.entries, key = { it.name }) { cat ->
                OrangeChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    minHeight = 30.dp,
                    onClick = { onSelectCategory(cat) },
                )
            }
            item(key = "shuffle") {
                OrangeChip(
                    label = "随机灵感",
                    minHeight = 30.dp,
                    onClick = {
                        val candidates = filtered.filterNot { it.matches(backdrop, tone) }.ifEmpty { GLASS_LOOK_PRESETS }
                        val pick = candidates[Random.nextInt(candidates.size)]
                        val (nb, nt) = pick.applyTo(backdrop, tone)
                        onApplyPair(nb, nt)
                    },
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
    Spacer(Modifier.height(6.dp))

    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            state = cardsRowState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (selectedCategory == GlassLookCategory.ALL && state.savedAppearancePresets.isNotEmpty()) {
                itemsIndexed(state.savedAppearancePresets, key = { _, it -> "saved_${it.id}" }) { idx, saved ->
                    GlassLookPreviewCard(
                        loader = state.iconLoader,
                        sampleKey = sampleKey,
                        label = saved.name,
                        backdrop = saved.backdrop,
                        tone = saved.tone,
                        tuning = state.glassIconTuning,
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
                            scope.launch { cardsRowState.animateScrollToItem(idx) }
                        },
                    )
                }
            }
            itemsIndexed(filtered, key = { _, it -> it.id }) { idx, preset ->
                GlassLookPreviewCard(
                    loader = state.iconLoader,
                    sampleKey = sampleKey,
                    label = preset.name,
                    backdrop = preset.backdrop,
                    tone = preset.tone,
                    tuning = state.glassIconTuning,
                    darkStage = preset.darkCardStage,
                    selected = preset.matches(backdrop, tone),
                    onClick = {
                        val (nb, nt) = preset.applyTo(backdrop, tone)
                        onApplyPair(nb, nt)
                        scope.launch { cardsRowState.animateScrollToItem(savedOffset + idx) }
                    },
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(18.dp)
                .height(82.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, fadeColor))),
        )
    }

    val plateUsesCustomColor = backdrop.hasPlate() && (
        ((backdrop.isGlass() || backdrop.isOutline()) && backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) ||
            (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM)
        )
    val fgUsesDual = tone.fgStyle == IconTone.FG_DUOTONE
    val fgUsesMetal = tone.fgStyle == IconTone.FG_METAL_RELIEF
    val plateUsesDual = plateUsesCustomColor && backdrop.dualColorPlate
    val fgUsesCustomColor = tone.fgStyle == IconTone.FG_MONO_CUSTOM || tone.fgStyle == IconTone.FG_OUTLINE_CUSTOM
    if (fgUsesDual || fgUsesMetal || plateUsesDual) {
        Spacer(Modifier.height(6.dp))
        DuotonePaletteStrip(
            selectedStart = if (fgUsesDual || fgUsesMetal) tone.fgCustomColor else backdrop.customColor,
            selectedEnd = if (fgUsesDual || fgUsesMetal) tone.fgSecondaryColor else backdrop.secondaryColor,
            fadeColor = fadeColor,
            palettes = if (fgUsesMetal) METAL_RELIEF_PALETTES else DUOTONE_PALETTES,
            onSelect = { pal ->
                if (fgUsesDual || fgUsesMetal) {
                    onUpdateTone(tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor))
                } else {
                    val nextBd = backdrop.copy(customColor = pal.startColor, secondaryColor = pal.endColor)
                    if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                        val lum = 0.5 * (IconBackdrop.relativeLuminance(pal.startColor) + IconBackdrop.relativeLuminance(pal.endColor))
                        onApplyPair(nextBd, tone.copy(fgStyle = if (lum > 0.56) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE))
                    } else {
                        onUpdateBackdrop(nextBd)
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
                        val nextFg = if (bright) IconTone.FG_MONO_CHARCOAL else IconTone.FG_MONO_WHITE
                        onApplyPair(nextBd, tone.copy(fgStyle = nextFg))
                    } else {
                        onUpdateBackdrop(nextBd)
                    }
                } else {
                    onUpdateTone(tone.copy(fgCustomColor = color))
                }
            },
        )
    }
    Spacer(Modifier.height(4.dp))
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

@Composable
private fun GlassLookPreviewCard(
    loader: IconLoader,
    sampleKey: String,
    label: String,
    backdrop: IconBackdrop,
    tone: IconTone,
    tuning: GlassIconTuning = GlassIconTuning.EMPTY,
    darkStage: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val stageShape = G2RoundedCornerShape(16.dp)
    val cardShape = G2RoundedCornerShape(18.dp)
    val tuningActive = !tuning.isEmpty && (backdrop.isEnabled || !tone.isDefault)
    val tunedBackdrop = remember(sampleKey, backdrop.cacheKey(), tuning, tuningActive) {
        if (backdrop.isEnabled && tuningActive) tuning.applyBackdrop(sampleKey, backdrop)
        else backdrop.takeIf { it.isEnabled }
    }
    val previewTone = remember(sampleKey, tone.cacheKey(), tunedBackdrop?.cacheKey(), tuning, tuningActive) {
        val base = tone.copy(scale = IconTone.DEFAULT_SCALE)
        if (tuningActive) tuning.applyTone(sampleKey, base, tunedBackdrop) ?: base else base
    }
    Column(
        modifier = Modifier
            .width(78.dp)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(stageShape)
                .background(if (darkStage) GlassShowcaseBrush else GlassLightShowcaseBrush)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) colors.primary else colors.divider,
                    shape = stageShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ToastIconImage(
                loader = loader,
                key = sampleKey,
                tone = previewTone,
                size = 48.dp,
                backdrop = tunedBackdrop,
            )
        }
        Spacer(Modifier.height(5.dp))
        OrangeText(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.primary else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StudioSectionTitle(label: String) {
    OrangeText(
        label,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = OrangeTheme.colors.textSecondary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassCustomTab(
    state: ToastAppState,
    backdrop: IconBackdrop,
    tone: IconTone,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onApplyPair: (IconBackdrop, IconTone) -> Unit,
) {
    val colors = OrangeTheme.colors
    val family = currentBaseFamily(backdrop)

    StudioSectionTitle("底板基底")
    val fadeColor = colors.pageBackground.copy(alpha = 0.90f)
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(GlassBaseFamily.entries, key = { it.name }) { target ->
                OrangeChip(
                    label = target.label,
                    selected = family == target,
                    minHeight = 30.dp,
                    onClick = {
                        val (nb, nt) = switchBaseFamily(target, backdrop, tone)
                        onApplyPair(nb, nt)
                    },
                )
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

    val variantOptions = remember(backdrop.style) { stylizedVariantOptions(backdrop.style) }
    if (backdrop.isStylized() && variantOptions.isNotEmpty()) {
        StudioSectionTitle("材质变体")
        BackdropChoiceRow(variantOptions, backdrop.plateVariant) { variant ->
            val (nb, nt) = applyStylizedVariantDefaults(backdrop, variant, tone)
            onApplyPair(nb, nt)
        }
    }

    var editPlateEnd by remember { mutableStateOf(false) }
    var editFgEnd by remember { mutableStateOf(false) }
    val stylizedCustomColor = (backdrop.style == IconBackdrop.STYLE_POP && backdrop.plateVariant == 2) ||
        (backdrop.style == IconBackdrop.STYLE_ACRYLIC && backdrop.plateVariant == 2) ||
        (backdrop.style == IconBackdrop.STYLE_SCULPT && backdrop.plateVariant == 2)
    val plateCustomVisible = stylizedCustomColor ||
        (backdrop.isGlass() || backdrop.isOutline()) && backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM ||
        (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM)

    if (backdrop.hasPlate() && !backdrop.isStylized()) {
        StudioSectionTitle("着色")
        when {
            backdrop.isGlass() -> BackdropChoiceRow(GLASS_TINTS, backdrop.glassTint) { tint ->
                onUpdateBackdrop(backdrop.copy(glassTint = tint))
            }
            backdrop.isOutline() -> BackdropChoiceRow(OUTLINE_TINTS, backdrop.glassTint) { tint ->
                onUpdateBackdrop(backdrop.copy(glassTint = tint))
            }
            backdrop.style == IconBackdrop.STYLE_BRAND -> BackdropChoiceRow(BRAND_MODES, backdrop.brandMode) { mode ->
                onUpdateBackdrop(backdrop.copy(brandMode = mode))
            }
        }
        if (plateCustomVisible) {
            Spacer(Modifier.height(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OrangeChip(
                    label = if (backdrop.dualColorPlate) "双色渐变 · 开" else "双色渐变",
                    selected = backdrop.dualColorPlate,
                    minHeight = 28.dp,
                    onClick = {
                        onUpdateBackdrop(
                            backdrop.copy(
                                dualColorPlate = !backdrop.dualColorPlate,
                                secondaryColor = if (!backdrop.dualColorPlate && backdrop.secondaryColor == backdrop.customColor) 0xFFF472B6.toInt() else backdrop.secondaryColor,
                            ),
                        )
                    },
                )
                if (backdrop.dualColorPlate) {
                    OrangeChip(label = "起色", selected = !editPlateEnd, minHeight = 28.dp, onClick = { editPlateEnd = false })
                    OrangeChip(label = "终色", selected = editPlateEnd, minHeight = 28.dp, onClick = { editPlateEnd = true })
                }
            }
            if (backdrop.dualColorPlate) {
                Spacer(Modifier.height(4.dp))
                DuotonePaletteStrip(
                    selectedStart = backdrop.customColor,
                    selectedEnd = backdrop.secondaryColor,
                    fadeColor = colors.pageBackground.copy(alpha = 0.90f),
                    onSelect = { pal ->
                        onUpdateBackdrop(backdrop.copy(customColor = pal.startColor, secondaryColor = pal.endColor))
                    },
                )
            }
            BackdropColorPicker(
                selected = if (backdrop.dualColorPlate && editPlateEnd) backdrop.secondaryColor else backdrop.customColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateBackdrop(
                    if (backdrop.dualColorPlate && editPlateEnd) backdrop.copy(secondaryColor = color)
                    else backdrop.copy(customColor = color),
                )
            }
        }
        StudioSectionTitle("材质纹理")
        BackdropChoiceRow(PLATE_TEXTURES, backdrop.plateTexture) { tex ->
            onUpdateBackdrop(
                backdrop.copy(
                    plateTexture = tex,
                    plateTextureStrength = if (tex == IconBackdrop.TEXTURE_NONE) 0
                    else if (backdrop.plateTextureStrength < 20) 62 else backdrop.plateTextureStrength,
                ),
            )
        }
        if (backdrop.plateTexture != IconBackdrop.TEXTURE_NONE) {
            BackdropSlider("纹理强度", backdrop.plateTextureStrength, 62) {
                onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
            }
        }
        StudioSectionTitle("形状")
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CORNER_PRESETS.forEach { shape ->
                val selected = if (shape.corner >= 48) backdrop.corner >= 48
                else backdrop.corner == shape.corner && backdrop.squircle == shape.squircle
                OrangeChip(
                    label = shape.label,
                    selected = selected,
                    minHeight = 30.dp,
                    onClick = { onUpdateBackdrop(backdrop.copy(corner = shape.corner, squircle = shape.squircle)) },
                )
            }
        }
    }

    if (backdrop.hasPlate() && backdrop.isStylized()) {
        if (stylizedCustomColor) {
            Spacer(Modifier.height(4.dp))
            BackdropColorPicker(
                selected = backdrop.customColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateBackdrop(backdrop.copy(customColor = color))
            }
        }
        StudioSectionTitle("材质纹理")
        BackdropChoiceRow(PLATE_TEXTURES, backdrop.plateTexture) { tex ->
            onUpdateBackdrop(
                backdrop.copy(
                    plateTexture = tex,
                    plateTextureStrength = if (tex == IconBackdrop.TEXTURE_NONE) 0
                    else if (backdrop.plateTextureStrength < 20) 56 else backdrop.plateTextureStrength,
                ),
            )
        }
    }

    StudioSectionTitle("前景材质")
    val hasPlate = backdrop.hasPlate()
    val displayedFg = if (!hasPlate && tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle
    BackdropChoiceRow(
        if (hasPlate) FOREGROUND_MATERIALS else NO_PLATE_FOREGROUND_MATERIALS,
        displayedFg,
    ) { fg ->
        onUpdateTone(tone.copy(fgStyle = fg))
    }
    if (tone.fgStyle == IconTone.FG_METAL_RELIEF) {
        Spacer(Modifier.height(4.dp))
        DuotonePaletteStrip(
            selectedStart = tone.fgCustomColor,
            selectedEnd = tone.fgSecondaryColor,
            fadeColor = fadeColor,
            palettes = METAL_RELIEF_PALETTES,
            onSelect = { pal ->
                onUpdateTone(tone.copy(fgCustomColor = pal.startColor, fgSecondaryColor = pal.endColor))
            },
        )
    } else if (tone.fgStyle == IconTone.FG_MONO_CUSTOM || tone.fgStyle == IconTone.FG_OUTLINE_CUSTOM) {
        BackdropColorPicker(
            selected = tone.fgCustomColor,
            wallpaperColors = state.wallpaperPaletteColors,
            compact = true,
        ) { color ->
            onUpdateTone(tone.copy(fgCustomColor = color))
        }
    } else if (tone.fgStyle == IconTone.FG_DUOTONE) {
        Spacer(Modifier.height(4.dp))
        DuotonePaletteStrip(
            selectedStart = tone.fgCustomColor,
            selectedEnd = tone.fgSecondaryColor,
            fadeColor = colors.pageBackground.copy(alpha = 0.90f),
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
        }
        BackdropColorPicker(
            selected = if (editFgEnd) tone.fgSecondaryColor else tone.fgCustomColor,
            wallpaperColors = state.wallpaperPaletteColors,
            compact = true,
        ) { color ->
            onUpdateTone(if (editFgEnd) tone.copy(fgSecondaryColor = color) else tone.copy(fgCustomColor = color))
        }
    }
    if (displayedFg == IconTone.FG_ORIGINAL || displayedFg == IconTone.FG_AUTO || displayedFg == IconTone.FG_TINTED_GLASS) {
        StudioSectionTitle("氛围色系")
        BackdropChoiceRow(COLOR_HARMONIES, tone.colorHarmony) { mode ->
            val anchor = if (mode == IconTone.HARMONY_WALLPAPER) {
                state.wallpaperPaletteColors.firstOrNull() ?: tone.fgCustomColor
            } else tone.fgCustomColor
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
        }
    }

    val warning = detectGlassContrastWarning(backdrop, tone)
    if (warning != null) {
        Spacer(Modifier.height(8.dp))
        OrangeCard(
            containerColor = colors.primary.copy(alpha = 0.10f),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToastInfoIcon(size = 16.dp, tint = colors.primary)
                OrangeText(
                    warning.message,
                    fontSize = 12.sp,
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                OrangeChip(
                    label = warning.actionLabel,
                    selected = true,
                    minHeight = 28.dp,
                    onClick = { onUpdateTone(warning.fixTone(tone)) },
                )
            }
        }
    }

    StudioSectionTitle("快捷质感")
    val defPreset = IconBackdrop.defaultPresetFor(backdrop.style)
    if (backdrop.isStylized()) {
        when (family) {
            GlassBaseFamily.KEYCAP -> {
                BackdropSlider("键帽深浅", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("透光背光", backdrop.ambientGlow, defPreset.ambientGlow) {
                    onUpdateBackdrop(backdrop.copy(ambientGlow = it))
                }
                BackdropSlider("颗粒强度", backdrop.plateTextureStrength, defPreset.plateTextureStrength) {
                    onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
                }
            }
            GlassBaseFamily.BEZEL, GlassBaseFamily.COIN -> {
                BackdropSlider("表圈厚度", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("金属光感", backdrop.rim, defPreset.rim) {
                    onUpdateBackdrop(backdrop.copy(rim = it))
                }
                BackdropSlider("浮雕立体", tone.fgTint, 56) {
                    onUpdateTone(tone.copy(fgTint = it))
                }
            }
            GlassBaseFamily.POP -> {
                BackdropSlider("硬影线宽", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("网点强度", backdrop.plateTextureStrength, defPreset.plateTextureStrength) {
                    onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
                }
                BackdropSlider("描边粗细", tone.fgTint, 56) {
                    onUpdateTone(tone.copy(fgTint = it))
                }
            }
            GlassBaseFamily.ACRYLIC, GlassBaseFamily.PRISM -> {
                BackdropSlider("棱壁厚度", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("导光焦散", maxOf(backdrop.ambientGlow, backdrop.caustics), defPreset.ambientGlow) {
                    onUpdateBackdrop(backdrop.copy(ambientGlow = it, caustics = it))
                }
                BackdropSlider("镜面扫光", backdrop.specularSweep, defPreset.specularSweep) {
                    onUpdateBackdrop(backdrop.copy(specularSweep = it))
                }
            }
            GlassBaseFamily.CRT -> {
                BackdropSlider("屏框深浅", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("扫描线", backdrop.plateTextureStrength, defPreset.plateTextureStrength) {
                    onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
                }
                BackdropSlider("磷光余辉", tone.fgGlow, 42) {
                    onUpdateTone(tone.copy(fgGlow = it))
                    onUpdateBackdrop(backdrop.copy(ambientGlow = it))
                }
            }
            else -> {
                BackdropSlider("框体比例", backdrop.plateDepth, defPreset.plateDepth) {
                    onUpdateBackdrop(backdrop.copy(plateDepth = it))
                }
                BackdropSlider("材质质感", backdrop.plateTextureStrength, defPreset.plateTextureStrength) {
                    onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
                }
                BackdropSlider("立体阴影", backdrop.shadow, defPreset.shadow) {
                    onUpdateBackdrop(backdrop.copy(shadow = it))
                }
            }
        }
    } else if (tone.isOutlineStyle()) {
        BackdropSlider("线条粗细", tone.fgTint, 48) {
            onUpdateTone(tone.copy(fgTint = it))
        }
        BackdropSlider("霓虹辉光", tone.fgGlow, 64) {
            onUpdateTone(tone.copy(fgGlow = it))
        }
        BackdropSlider("前景立体", tone.fgEmboss, 0) {
            onUpdateTone(tone.copy(fgEmboss = it))
        }
    } else when (family) {
        GlassBaseFamily.LIQUID -> {
            BackdropSlider("通透浓淡", backdrop.fillOpacity, backdrop.fillOpacity) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
            val optics = ((backdrop.caustics + backdrop.specularSweep + backdrop.chromatic + backdrop.rim + backdrop.innerGlow) / 5f).roundToInt()
            BackdropSlider("玻璃光感", optics, optics) { v ->
                onUpdateBackdrop(
                    backdrop.copy(
                        caustics = (v * 0.9f).roundToInt().coerceIn(0, 100),
                        specularSweep = (v * 0.85f).roundToInt().coerceIn(0, 100),
                        chromatic = (v * 0.8f).roundToInt().coerceIn(0, 100),
                        rim = (40 + v * 0.58f).roundToInt().coerceIn(0, 100),
                        innerGlow = (20 + v * 0.72f).roundToInt().coerceIn(0, 100),
                    ),
                )
            }
            val depth = if (tone.fgShadow == IconTone.FG_SHADOW_AUTO) 55 else ((tone.fgEmboss + tone.fgShadow) / 2f).roundToInt()
            BackdropSlider("前景立体", depth, depth) { v ->
                onUpdateTone(tone.copy(fgEmboss = v, fgShadow = (20 + v * 0.65f).roundToInt().coerceIn(0, 100)))
            }
        }
        GlassBaseFamily.DARK -> {
            BackdropSlider("底板明暗", backdrop.plateLightness, defPreset.plateLightness) {
                onUpdateBackdrop(backdrop.copy(plateLightness = it))
            }
            val glow = maxOf(backdrop.ambientGlow, tone.fgGlow)
            BackdropSlider("霓虹微光", glow, glow) { v ->
                onUpdateBackdrop(backdrop.copy(ambientGlow = v))
                onUpdateTone(tone.copy(fgGlow = (v * 0.55f).roundToInt().coerceIn(0, 100)))
            }
            BackdropSlider("前景立体", tone.fgEmboss, 0) {
                onUpdateTone(tone.copy(fgEmboss = it))
            }
        }
        GlassBaseFamily.OUTLINE -> {
            BackdropSlider("框线粗细", backdrop.rimWidth, defPreset.rimWidth, IconBackdrop.MIN_RIM_WIDTH..IconBackdrop.MAX_RIM_WIDTH) {
                onUpdateBackdrop(backdrop.copy(rimWidth = it))
            }
            val neon = maxOf(backdrop.ambientGlow, tone.fgGlow)
            BackdropSlider("霓虹发光", neon, neon) { v ->
                onUpdateBackdrop(backdrop.copy(ambientGlow = v))
                onUpdateTone(tone.copy(fgGlow = (v * 0.5f).roundToInt().coerceIn(0, 100)))
            }
            BackdropSlider("内衬暗度", backdrop.fillOpacity, defPreset.fillOpacity) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
        }
        GlassBaseFamily.SOLID -> {
            BackdropSlider("渐变层次", backdrop.plateGradient, backdrop.plateGradient) {
                onUpdateBackdrop(backdrop.copy(plateGradient = it))
            }
            BackdropSlider("高光棱边", backdrop.rim, defPreset.rim) {
                onUpdateBackdrop(backdrop.copy(rim = it))
            }
            val depth = if (tone.fgShadow == IconTone.FG_SHADOW_AUTO) 28 else ((tone.fgEmboss + tone.fgShadow) / 2f).roundToInt()
            BackdropSlider("前景立体", depth, depth) { v ->
                onUpdateTone(tone.copy(fgEmboss = v, fgShadow = (v * 0.65f).roundToInt().coerceIn(0, 100)))
            }
        }
        GlassBaseFamily.NONE -> {
            BackdropSlider("前景通透", tone.fgOpacity, IconTone.DEFAULT_FG_OPACITY, IconTone.MIN_FG_OPACITY..IconTone.MAX_FG_OPACITY) {
                onUpdateTone(tone.copy(fgOpacity = it))
            }
            BackdropSlider("霓虹辉光", tone.fgGlow, 0) {
                onUpdateTone(tone.copy(fgGlow = it))
            }
            val depth = if (tone.fgShadow == IconTone.FG_SHADOW_AUTO) 20 else ((tone.fgEmboss + tone.fgShadow) / 2f).roundToInt()
            BackdropSlider("前景立体", depth, depth) { v ->
                onUpdateTone(tone.copy(fgEmboss = v, fgShadow = (v * 0.72f).roundToInt().coerceIn(0, 100)))
            }
        }
        else -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlassAdvancedTab(
    state: ToastAppState,
    backdrop: IconBackdrop,
    tone: IconTone,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onOpenOverrides: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val preset = IconBackdrop.defaultPresetFor(backdrop.style)
    val hasPlate = backdrop.hasPlate()
    val displayedFg = if (!hasPlate && tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle

    if (hasPlate) {
        BackdropSectionTitle("底板光学与几何")
        ToneSliderRow(
            "光向角度",
            formatAngleLabel(backdrop.lightAngle),
            backdrop.lightAngle.toFloat(),
            0f..360f,
            preset.lightAngle.toFloat(),
        ) { angle ->
            onUpdateBackdrop(backdrop.copy(lightAngle = (angle.roundToInt() % 360 + 360) % 360))
        }
        val fixedSilhouette = backdrop.style == IconBackdrop.STYLE_COIN || backdrop.style == IconBackdrop.STYLE_STAMP
        if (backdrop.isStylized()) {
            BackdropSlider("结构深度", backdrop.plateDepth, preset.plateDepth) {
                onUpdateBackdrop(backdrop.copy(plateDepth = it))
            }
        }
        if (!fixedSilhouette) {
            BackdropSlider("圆角", backdrop.corner, preset.corner, IconBackdrop.MIN_CORNER..IconBackdrop.MAX_CORNER) {
                onUpdateBackdrop(backdrop.copy(corner = it))
            }
        }
        BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
            onUpdateBackdrop(backdrop.copy(outerInset = it))
        }
        BackdropSlider("图标占比", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
            onUpdateBackdrop(backdrop.copy(iconScale = it))
        }
        if (!fixedSilhouette && backdrop.corner in 1..47) {
            BackdropCheckbox("连续曲率（超椭圆）", backdrop.squircle) {
                onUpdateBackdrop(backdrop.copy(squircle = it))
            }
        }
        if (backdrop.isGlass()) {
            BackdropSlider("染色浓度", backdrop.fillOpacity, preset.fillOpacity, IconBackdrop.MIN_FILL..IconBackdrop.MAX_FILL) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
            BackdropSlider("焦散光斑", backdrop.caustics, preset.caustics) {
                onUpdateBackdrop(backdrop.copy(caustics = it))
            }
            BackdropSlider("镜面扫光", backdrop.specularSweep, preset.specularSweep) {
                onUpdateBackdrop(backdrop.copy(specularSweep = it))
            }
            BackdropSlider("渐变反差", backdrop.plateGradient, preset.plateGradient) {
                onUpdateBackdrop(backdrop.copy(plateGradient = it))
            }
            BackdropSlider("棱边色散", backdrop.chromatic, preset.chromatic) {
                onUpdateBackdrop(backdrop.copy(chromatic = it))
            }
        } else if (backdrop.isOutline()) {
            BackdropSlider("内衬暗度", backdrop.fillOpacity, preset.fillOpacity) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
            BackdropSlider("霓虹微光", backdrop.ambientGlow, preset.ambientGlow) {
                onUpdateBackdrop(backdrop.copy(ambientGlow = it))
            }
        } else {
            if (backdrop.style == IconBackdrop.STYLE_DARK ||
                (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_WHITE)
            ) {
                BackdropSlider("底色明度", backdrop.plateLightness, preset.plateLightness) {
                    onUpdateBackdrop(backdrop.copy(plateLightness = it))
                }
            }
            BackdropSlider("渐变反差", backdrop.plateGradient, preset.plateGradient) {
                onUpdateBackdrop(backdrop.copy(plateGradient = it))
            }
            if (backdrop.style == IconBackdrop.STYLE_DARK) {
                BackdropSlider("品牌微光", backdrop.ambientGlow, preset.ambientGlow) {
                    onUpdateBackdrop(backdrop.copy(ambientGlow = it))
                }
            }
        }
        BackdropSlider("高光棱边", backdrop.rim, preset.rim) {
            onUpdateBackdrop(backdrop.copy(rim = it))
        }
        BackdropSlider("棱边粗细", backdrop.rimWidth, preset.rimWidth, IconBackdrop.MIN_RIM_WIDTH..IconBackdrop.MAX_RIM_WIDTH) {
            onUpdateBackdrop(backdrop.copy(rimWidth = it))
        }
        if (!backdrop.isOutline()) {
            BackdropSlider("内侧柔光", backdrop.innerGlow, preset.innerGlow) {
                onUpdateBackdrop(backdrop.copy(innerGlow = it))
            }
            BackdropSlider("底部落影", backdrop.shadow, preset.shadow) {
                onUpdateBackdrop(backdrop.copy(shadow = it))
            }
        }
    }

    BackdropSectionTitle("前景材质精调")
    if (hasPlate && backdrop.plateTexture != IconBackdrop.TEXTURE_NONE) {
        BackdropSlider("纹理强度", backdrop.plateTextureStrength, 62) {
            onUpdateBackdrop(backdrop.copy(plateTextureStrength = it))
        }
    }
    if (tone.colorHarmony != IconTone.HARMONY_NONE) {
        BackdropSlider("氛围浓度", tone.colorHarmonyStrength, 70) {
            onUpdateTone(tone.copy(colorHarmonyStrength = it))
        }
    }
    ForegroundFxSliders(
        tone = tone,
        backdrop = backdrop,
        hasPlate = hasPlate,
        showOpacity = true,
        tintLabel = if (tone.isOutlineStyle()) "线条粗细" else "材质融合",
        onChange = onUpdateTone,
    )
    val resolvedShadow = tone.resolvedFgShadow(backdrop)
    if (!hasPlate && (resolvedShadow > 0 || tone.fgEmboss > 0)) {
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

    BackdropSectionTitle("色彩微调")
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TONE_PRESETS.forEachIndexed { idx, tonePreset ->
            val selected = if (idx == 0) {
                tone.brightness == 0 && tone.warmth == 0 && tone.saturation == 100 && tone.contrast == 0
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
    Spacer(Modifier.height(4.dp))
    ToneColorSliders(tone = tone, onChange = onUpdateTone)

    BackdropSectionTitle("适用范围")
    BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", tone.local, Modifier.fillMaxWidth()) { checked ->
        onUpdateBackdrop(backdrop.copy(local = checked))
        onUpdateTone(tone.copy(local = checked))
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
