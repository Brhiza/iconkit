package com.alice.toast

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

internal enum class GlassBaseFamily(val label: String) {
    NONE("无底板"),
    LIQUID("液态玻璃"),
    IMAGE_PLATE("实拍材质"),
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
    backdrop.isImagePlate() -> GlassBaseFamily.IMAGE_PLATE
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
        GlassBaseFamily.IMAGE_PLATE -> IconBackdrop.PLATE_WOOL_FELT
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
        GlassBaseFamily.IMAGE_PLATE -> curTone.copy(fgStyle = IconTone.FG_DEBOSSED, fgTint = 56, fgGlow = 0, fgShadow = 28, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 56)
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

internal fun defaultBackdropForProduct(): IconBackdrop = when (Product.STYLE) {
    "glass" -> IconBackdrop.HYPER_GLASS
    "line" -> IconBackdrop.OBSIDIAN_SQUIRCLE
    else -> IconBackdrop.NONE
}

internal fun defaultToneForBackdropProduct(scale: Int = IconTone.DEFAULT_SCALE): IconTone =
    IconTone.DEFAULT.copy(
        scale = scale,
        fgStyle = if ("glass" == Product.STYLE) IconTone.FG_FROSTED_WHITE else IconTone.FG_ORIGINAL,
    )

internal fun canResetBackdropStudio(backdrop: IconBackdrop, tone: IconTone): Boolean {
    val defaultBd = defaultBackdropForProduct()
    val defaultFg = if ("glass" == Product.STYLE) IconTone.FG_FROSTED_WHITE else IconTone.FG_ORIGINAL
    val fgChanged = if ("glass" == Product.STYLE) {
        tone.fgStyle != IconTone.FG_AUTO && tone.fgStyle != defaultFg
    } else {
        tone.fgStyle != IconTone.FG_AUTO && tone.fgStyle != defaultFg
    }
    return !defaultBd.matchesPreset(backdrop) ||
        fgChanged ||
        tone.brightness != 0 || tone.warmth != 0 || tone.saturation != 100 || tone.contrast != 0 ||
        tone.fgOpacity != IconTone.DEFAULT_FG_OPACITY || tone.fgEmboss != 0 || tone.fgGlow != 0 ||
        tone.fgShadow != IconTone.FG_SHADOW_AUTO ||
        tone.colorHarmony != IconTone.HARMONY_NONE || tone.colorHarmonyStrength != 0 ||
        backdrop.plateTexture != IconBackdrop.TEXTURE_NONE || backdrop.dualColorPlate ||
        backdrop.plateVariant != IconBackdrop.DEFAULT_PLATE_VARIANT ||
        backdrop.plateDepth != IconBackdrop.DEFAULT_PLATE_DEPTH ||
        backdrop.plateImageKey.isNotEmpty() ||
        backdrop.plateOverlay != IconBackdrop.OVERLAY_NONE ||
        backdrop.official || tone.official ||
        backdrop.local || tone.local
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
internal fun GlassCustomTab(
    state: ToastAppState,
    backdrop: IconBackdrop,
    tone: IconTone,
    fadeColor: Color = OrangeTheme.colors.pageBackground,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onApplyPair: (IconBackdrop, IconTone) -> Unit,
    onPickBackdropImage: () -> Unit = {},
) {
    val colors = OrangeTheme.colors
    val family = currentBaseFamily(backdrop)

    StudioSectionTitle("底板基底")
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
    if (backdrop.isImagePlate()) {
        StudioSectionTitle("实拍底板")
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val plateOptions = remember { activeImagePlateOptions() }
            plateOptions.forEach { (label, variant) ->
                OrangeChip(
                    label = label,
                    selected = backdrop.plateImageKey.isEmpty() && backdrop.plateVariant == variant,
                    minHeight = 30.dp,
                    onClick = {
                        val (nb, nt) = applyImagePlateVariantDefaults(backdrop, variant, tone)
                        onApplyPair(nb, nt)
                    },
                )
            }
            state.customBackdropPlates.forEach { item ->
                OrangeChip(
                    label = item.label,
                    selected = backdrop.plateImageKey == item.key,
                    minHeight = 30.dp,
                    onClick = {
                        onApplyPair(
                            backdrop.copy(
                                plateImageKey = item.key,
                                squircle = !item.hasNativeAlpha,
                                glassTint = IconBackdrop.GLASS_TINT_CLEAR,
                                fillOpacity = 0,
                            ),
                            tone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = if (item.isDark) 54 else 28),
                        )
                    },
                )
            }
            OrangeChip(
                label = "上传底板",
                selected = false,
                minHeight = 30.dp,
                onClick = onPickBackdropImage,
            )
            if (backdrop.plateImageKey.startsWith(BackdropImageStore.CUSTOM_KEY_PREFIX)) {
                val selectedId = backdrop.plateImageKey.removePrefix(BackdropImageStore.CUSTOM_KEY_PREFIX)
                OrangeChip(
                    label = "删除当前",
                    selected = false,
                    minHeight = 30.dp,
                    onClick = { state.deleteCustomBackdrop(selectedId) },
                )
            }
        }
        StudioSectionTitle("底板染色")
        BackdropChoiceRow(IMAGE_PLATE_TINT_MODES, backdrop.glassTint.let {
            if (it == IconBackdrop.GLASS_TINT_BRAND || it == IconBackdrop.GLASS_TINT_CUSTOM) it else IconBackdrop.GLASS_TINT_CLEAR
        }) { tint ->
            onUpdateBackdrop(
                backdrop.copy(
                    glassTint = tint,
                    fillOpacity = if (tint == IconBackdrop.GLASS_TINT_CLEAR) 0
                    else if (backdrop.fillOpacity < 20) 78 else backdrop.fillOpacity,
                ),
            )
        }
        if (backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
            BackdropColorPicker(
                selected = backdrop.customColor,
                wallpaperColors = state.wallpaperPaletteColors,
                compact = true,
            ) { color ->
                onUpdateBackdrop(backdrop.copy(customColor = color))
            }
        }
        StudioSectionTitle("轮廓裁切")
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OrangeChip(
                label = "原图轮廓",
                selected = !backdrop.squircle,
                minHeight = 30.dp,
                onClick = { onUpdateBackdrop(backdrop.copy(squircle = false)) },
            )
            OrangeChip(
                label = "形状裁切",
                selected = backdrop.squircle,
                minHeight = 30.dp,
                onClick = {
                    val c = if (backdrop.corner == 0 || backdrop.corner >= 48) 25 else backdrop.corner
                    onUpdateBackdrop(backdrop.copy(squircle = true, corner = c))
                },
            )
        }
        if (backdrop.squircle) {
            Spacer(Modifier.height(4.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CORNER_PRESETS.forEach { shape ->
                    val selected = if (shape.corner >= 48) backdrop.corner >= 48 else backdrop.corner == shape.corner
                    OrangeChip(
                        label = shape.label,
                        selected = selected,
                        minHeight = 30.dp,
                        onClick = { onUpdateBackdrop(backdrop.copy(corner = shape.corner, squircle = true)) },
                    )
                }
            }
        }
    } else if (backdrop.isStylized() && variantOptions.isNotEmpty()) {
        StudioSectionTitle("材质变体")
        BackdropChoiceRow(variantOptions, backdrop.plateVariant) { variant ->
            val (nb, nt) = applyStylizedVariantDefaults(backdrop, variant, tone)
            onApplyPair(nb, nt)
        }
    }

    var editPlateEnd by remember { mutableStateOf(false) }
    val stylizedCustomColor = (backdrop.style == IconBackdrop.STYLE_POP && backdrop.plateVariant == 2) ||
        (backdrop.style == IconBackdrop.STYLE_ACRYLIC && backdrop.plateVariant == 2) ||
        (backdrop.style == IconBackdrop.STYLE_SCULPT && backdrop.plateVariant == 2)
    val plateCustomVisible = stylizedCustomColor ||
        (backdrop.isGlass() || backdrop.isOutline()) && backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM ||
        (backdrop.style == IconBackdrop.STYLE_BRAND && backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM)

    if (backdrop.hasPlate() && !backdrop.isStylized() && !backdrop.isImagePlate()) {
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
                    fadeColor = fadeColor,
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

    val hasPlate = backdrop.hasPlate()
    if (hasPlate) {
        StudioSectionTitle("顶层封层")
        BackdropChoiceRow(PLATE_OVERLAY_OPTIONS, backdrop.plateOverlay) { ov ->
            onUpdateBackdrop(
                backdrop.copy(
                    plateOverlay = ov,
                    plateOverlayStrength = if (ov == IconBackdrop.OVERLAY_NONE) 0
                    else if (backdrop.plateOverlayStrength < 15) IconBackdrop.DEFAULT_OVERLAY_STRENGTH
                    else backdrop.plateOverlayStrength,
                ),
            )
        }
        if (backdrop.plateOverlay != IconBackdrop.OVERLAY_NONE) {
            BackdropSlider("封层强度", backdrop.plateOverlayStrength, IconBackdrop.DEFAULT_OVERLAY_STRENGTH) {
                onUpdateBackdrop(backdrop.copy(plateOverlayStrength = it))
            }
        }
    }

    ForegroundMaterialSection(
        state = state,
        tone = tone,
        hasPlate = hasPlate,
        fadeColor = fadeColor,
        onUpdateTone = onUpdateTone,
    )

    ColorHarmonySection(
        state = state,
        tone = tone,
        fadeColor = fadeColor,
        onUpdateTone = onUpdateTone,
    )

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
    if (backdrop.isImagePlate()) {
        val tintActive = backdrop.glassTint == IconBackdrop.GLASS_TINT_BRAND || backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM
        val isVinyl = backdrop.plateImageKey.isEmpty() && backdrop.plateVariant == 6
        when {
            tintActive -> BackdropSlider("染色浓度", backdrop.fillOpacity, 78) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
            isVinyl -> BackdropSlider("标心点缀", backdrop.plateDepth, 58) {
                onUpdateBackdrop(backdrop.copy(plateDepth = it))
            }
            else -> BackdropSlider("图标占比", backdrop.iconScale, defPreset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
                onUpdateBackdrop(backdrop.copy(iconScale = it))
            }
        }
        BackdropSlider("封层光泽", backdrop.specularSweep, defPreset.specularSweep) {
            onUpdateBackdrop(backdrop.copy(specularSweep = it))
        }
        BackdropSlider("底部落影", backdrop.shadow, defPreset.shadow) {
            onUpdateBackdrop(backdrop.copy(shadow = it))
        }
    } else if (backdrop.isStylized()) {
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
    } else if (tone.fgStyle == IconTone.FG_STICKER_BORDER) {
        BackdropSlider("边框浓淡", tone.fgTint, 100) {
            onUpdateTone(tone.copy(fgTint = it))
        }
        BackdropSlider("镭射光泽", tone.fgEmboss, 72) {
            onUpdateTone(tone.copy(fgEmboss = it))
        }
        BackdropSlider("贴纸辉光", tone.fgGlow, 0) {
            onUpdateTone(tone.copy(fgGlow = it))
        }
    } else if (tone.fgStyle == IconTone.FG_DUOTONE_REMAP) {
        BackdropSlider("复古扫描线", tone.fgTint, 0) {
            onUpdateTone(tone.copy(fgTint = it))
        }
        BackdropSlider("像素锐度", tone.fgEmboss, 30) {
            onUpdateTone(tone.copy(fgEmboss = it))
        }
        BackdropSlider("荧光余辉", tone.fgGlow, 0) {
            onUpdateTone(tone.copy(fgGlow = it))
        }
    } else if (tone.fgStyle == IconTone.FG_LINE_NEON) {
        BackdropSlider("线条粗细", tone.fgTint, 50) {
            onUpdateTone(tone.copy(fgTint = it))
        }
        BackdropSlider("灯管白芯", tone.fgEmboss, 55) {
            onUpdateTone(tone.copy(fgEmboss = it))
        }
        BackdropSlider("霓虹辉光", tone.fgGlow, 68) {
            onUpdateTone(tone.copy(fgGlow = it))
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
internal fun GlassAdvancedTab(
    state: ToastAppState,
    backdrop: IconBackdrop,
    tone: IconTone,
    onUpdateBackdrop: (IconBackdrop) -> Unit,
    onUpdateTone: (IconTone) -> Unit,
    onOpenOverrides: () -> Unit,
) {
    val preset = IconBackdrop.defaultPresetFor(backdrop.style)
    val hasPlate = backdrop.hasPlate()

    if (backdrop.isImagePlate()) {
        // Only expose sliders that visibly affect STYLE_IMAGE_PLATE rendering.
        BackdropSectionTitle("实拍底板精调")
        BackdropSlider("底板边距", backdrop.outerInset, preset.outerInset, IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET) {
            onUpdateBackdrop(backdrop.copy(outerInset = it))
        }
        BackdropSlider("图标占比", backdrop.iconScale, preset.iconScale, IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE) {
            onUpdateBackdrop(backdrop.copy(iconScale = it))
        }
        if (backdrop.squircle) {
            BackdropSlider("圆角", backdrop.corner, preset.corner, IconBackdrop.MIN_CORNER..IconBackdrop.MAX_CORNER) {
                onUpdateBackdrop(backdrop.copy(corner = it))
            }
        }
        if (backdrop.glassTint == IconBackdrop.GLASS_TINT_BRAND || backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM) {
            BackdropSlider("染色浓度", backdrop.fillOpacity, 78) {
                onUpdateBackdrop(backdrop.copy(fillOpacity = it))
            }
        }
        if (backdrop.plateImageKey.isEmpty() && backdrop.plateVariant == 6) {
            BackdropSlider("标心点缀", backdrop.plateDepth, 58) {
                onUpdateBackdrop(backdrop.copy(plateDepth = it))
            }
        }
        BackdropSlider("封层光泽", backdrop.specularSweep, preset.specularSweep) {
            onUpdateBackdrop(backdrop.copy(specularSweep = it))
        }
        if (backdrop.plateOverlay != IconBackdrop.OVERLAY_NONE) {
            BackdropSlider("封层强度", backdrop.plateOverlayStrength, IconBackdrop.DEFAULT_OVERLAY_STRENGTH) {
                onUpdateBackdrop(backdrop.copy(plateOverlayStrength = it))
            }
        }
        BackdropSlider("底部落影", backdrop.shadow, preset.shadow) {
            onUpdateBackdrop(backdrop.copy(shadow = it))
        }
    } else if (hasPlate) {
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
        if (backdrop.plateOverlay != IconBackdrop.OVERLAY_NONE) {
            BackdropSlider("封层强度", backdrop.plateOverlayStrength, IconBackdrop.DEFAULT_OVERLAY_STRENGTH) {
                onUpdateBackdrop(backdrop.copy(plateOverlayStrength = it))
            }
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
    if (hasPlate && !backdrop.isImagePlate() && backdrop.plateTexture != IconBackdrop.TEXTURE_NONE) {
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
    Spacer(Modifier.height(4.dp))
    ToneColorSliders(tone = tone, includeScale = false, onChange = onUpdateTone)

    BackdropSectionTitle("适用范围")
    if (Product.SMARTISAN) {
        BackdropCheckbox("${Product.ORIGINALS_LABEL}图标", backdrop.official, Modifier.fillMaxWidth()) { checked ->
            onUpdateBackdrop(backdrop.copy(official = checked))
            onUpdateTone(tone.copy(official = checked))
        }
    }
    BackdropCheckbox("自选导入图（相册 / 原图 / 其他图标包）", tone.local, Modifier.fillMaxWidth()) { checked ->
        onUpdateBackdrop(backdrop.copy(local = checked))
        onUpdateTone(tone.copy(local = checked))
    }

    StudioOverridesHintCard(
        overrideCount = state.toneProfile.overrideCount(),
        onClick = onOpenOverrides,
    )
}
