package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeSlider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

internal data class TonePreset(val name: String, val tone: IconTone)

internal val TONE_PRESETS = listOf(
    TonePreset("默认", IconTone.DEFAULT),
    TonePreset("明亮", IconTone(8, -7, 108, 3)),
    TonePreset("冷白", IconTone(4, -18, 100, 2)),
    TonePreset("暖调", IconTone(3, 14, 95, 0)),
    TonePreset("黑白", IconTone(2, 0, 0, 8)),
)

internal data class ToneFxPreset(val name: String, val apply: (IconTone) -> IconTone, val matches: (IconTone) -> Boolean)

internal val TONE_FX_PRESETS = listOf(
    ToneFxPreset(
        name = "莫奈纯色",
        apply = { it.copy(fgStyle = IconTone.FG_MONO_CUSTOM, fgCustomColor = 0xFF5B8DEF.toInt(), fgTint = 56, fgOpacity = 100, fgEmboss = 50, fgGlow = 0, fgShadow = 28) },
        matches = { it.fgStyle == IconTone.FG_MONO_CUSTOM && it.fgEmboss == 50 && it.fgGlow == 0 },
    ),
    ToneFxPreset(
        name = "纯白浮雕",
        apply = { it.copy(fgStyle = IconTone.FG_MONO_WHITE, fgOpacity = 100, fgEmboss = 48, fgGlow = 0, fgShadow = 35) },
        matches = { it.fgStyle == IconTone.FG_MONO_WHITE && it.fgEmboss == 48 && it.fgGlow == 0 },
    ),
    ToneFxPreset(
        name = "深炭浮雕",
        apply = { it.copy(fgStyle = IconTone.FG_MONO_CHARCOAL, fgOpacity = 100, fgEmboss = 30, fgGlow = 0, fgShadow = 18) },
        matches = { it.fgStyle == IconTone.FG_MONO_CHARCOAL && it.fgEmboss == 30 && it.fgGlow == 0 },
    ),
    ToneFxPreset(
        name = "霓虹辉光",
        apply = { it.copy(fgStyle = IconTone.FG_ORIGINAL, fgOpacity = 100, fgEmboss = 28, fgGlow = 72, fgShadow = 0) },
        matches = { it.fgStyle == IconTone.FG_ORIGINAL && it.fgGlow == 72 },
    ),
    ToneFxPreset(
        name = "半透极简",
        apply = { it.copy(fgStyle = IconTone.FG_ORIGINAL, fgOpacity = 72, fgEmboss = 0, fgGlow = 0, fgShadow = 0) },
        matches = { it.fgStyle == IconTone.FG_ORIGINAL && it.fgOpacity == 72 && it.fgGlow == 0 && it.fgEmboss == 0 },
    ),
)

internal data class BackdropQuickPreset(
    val name: String,
    val backdrop: IconBackdrop,
    val applyFg: ((IconTone) -> IconTone)? = null,
)

private fun resetFgForPlate(fgStyle: Int, fgOpacity: Int = 100, fgEmboss: Int = 0, fgShadow: Int = IconTone.FG_SHADOW_AUTO): (IconTone) -> IconTone = { t ->
    t.copy(fgStyle = fgStyle, fgOpacity = fgOpacity, fgEmboss = fgEmboss, fgGlow = 0, fgShadow = fgShadow)
}

internal val BACKDROP_QUICK_PRESETS = listOf(
    BackdropQuickPreset("无底板", IconBackdrop.NONE),
    BackdropQuickPreset("液态玻璃", IconBackdrop.HYPER_GLASS, resetFgForPlate(IconTone.FG_FROSTED_WHITE)),
    BackdropQuickPreset("水晶焦散", IconBackdrop.CRYSTAL_CAUSTICS, resetFgForPlate(IconTone.FG_FROSTED_WHITE, fgEmboss = 58, fgShadow = 58)),
    BackdropQuickPreset("清透原彩", IconBackdrop.CLEAR_GLASS, resetFgForPlate(IconTone.FG_ORIGINAL)),
    BackdropQuickPreset("烟熏暗玻", IconBackdrop.SMOKE_GLASS, resetFgForPlate(IconTone.FG_FROSTED_WHITE)),
    BackdropQuickPreset("极简细框", IconBackdrop.MINIMAL_FRAME, resetFgForPlate(IconTone.FG_ORIGINAL)),
    BackdropQuickPreset("黑曜超椭圆", IconBackdrop.OBSIDIAN_SQUIRCLE, resetFgForPlate(IconTone.FG_ORIGINAL, fgShadow = 58)),
    BackdropQuickPreset("曜石暗圆", IconBackdrop.OBSIDIAN_ROUND, resetFgForPlate(IconTone.FG_ORIGINAL)),
    BackdropQuickPreset("暗夜纯白", IconBackdrop.OBSIDIAN_MONO, resetFgForPlate(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgShadow = 45)),
    BackdropQuickPreset("纯白陶瓷", IconBackdrop.CERAMIC_SQUIRCLE, resetFgForPlate(IconTone.FG_ORIGINAL, fgShadow = 18)),
    BackdropQuickPreset("浅色混搭", IconBackdrop.LIGHT_ADAPTIVE, resetFgForPlate(IconTone.FG_AUTO)),
    BackdropQuickPreset("柔彩淡雅", IconBackdrop.PASTEL_SQUIRCLE, resetFgForPlate(IconTone.FG_ORIGINAL, fgShadow = 18)),
)

internal val GLASS_TINTS = listOf(
    "清透" to IconBackdrop.GLASS_TINT_CLEAR,
    "冰蓝" to IconBackdrop.GLASS_TINT_ICE,
    "极光" to IconBackdrop.GLASS_TINT_AURORA,
    "暖珀" to IconBackdrop.GLASS_TINT_ROSE_GOLD,
    "乳霜" to IconBackdrop.GLASS_TINT_FROST,
    "烟熏" to IconBackdrop.GLASS_TINT_SMOKE,
    "微染" to IconBackdrop.GLASS_TINT_BRAND,
    "自选色" to IconBackdrop.GLASS_TINT_CUSTOM,
)

internal val MONET_QUICK_COLORS = listOf(
    "雾蓝" to 0xFF5B8DEF.toInt(),
    "鼠尾草" to 0xFF6B9080.toInt(),
    "烟粉" to 0xFFD98A9C.toInt(),
    "香芋" to 0xFF8B7AD9.toInt(),
    "琥珀" to 0xFFE09F5A.toInt(),
    "鎏金" to 0xFFE9C46A.toInt(),
    "冰青" to 0xFF5BB5D5.toInt(),
    "暮灰" to 0xFF6E7B8B.toInt(),
)

internal val OUTLINE_TINTS = listOf(
    "霜白" to IconBackdrop.GLASS_TINT_CLEAR,
    "品牌色" to IconBackdrop.GLASS_TINT_BRAND,
    "自选色" to IconBackdrop.GLASS_TINT_CUSTOM,
)

internal val BRAND_MODES = listOf(
    "混搭" to IconBackdrop.BRAND_MODE_MIX,
    "纯白" to IconBackdrop.BRAND_MODE_WHITE,
    "柔彩" to IconBackdrop.BRAND_MODE_TINT,
    "全彩" to IconBackdrop.BRAND_MODE_ALL,
    "自选色" to IconBackdrop.BRAND_MODE_CUSTOM,
)

internal val BRAND_COLORS = listOf(
    "群青蓝" to IconBackdrop.DEFAULT_CUSTOM_COLOR,
    "冰晶青" to 0xFF38BDF8.toInt(),
    "薄荷绿" to 0xFF2DD4BF.toInt(),
    "翡翠绿" to 0xFF14B864.toInt(),
    "流金黄" to 0xFFFACC15.toInt(),
    "琥珀橙" to 0xFFF5821F.toInt(),
    "绯红" to 0xFFE83D4F.toInt(),
    "樱花粉" to 0xFFF472B6.toInt(),
    "香芋紫" to 0xFF7C5CE6.toInt(),
    "曜石黑" to 0xFF1C2029.toInt(),
    "暮光灰" to 0xFF687385.toInt(),
    "陶瓷白" to 0xFFF2F5FA.toInt(),
)

internal val FOREGROUND_MATERIALS = listOf(
    "自动" to IconTone.FG_AUTO,
    "原彩" to IconTone.FG_ORIGINAL,
    "霜白" to IconTone.FG_FROSTED_WHITE,
    "淡彩" to IconTone.FG_TINTED_GLASS,
    "纯白" to IconTone.FG_MONO_WHITE,
    "深炭" to IconTone.FG_MONO_CHARCOAL,
    "自选纯色" to IconTone.FG_MONO_CUSTOM,
    "双色渐变" to IconTone.FG_DUOTONE,
    "原彩线框" to IconTone.FG_OUTLINE_BRAND,
    "纯白线框" to IconTone.FG_OUTLINE_WHITE,
    "自选线框" to IconTone.FG_OUTLINE_CUSTOM,
    "漫画描边" to IconTone.FG_INK_OUTLINE,
    "金属浮雕" to IconTone.FG_METAL_RELIEF,
    "热升华凹印" to IconTone.FG_DEBOSSED,
    "荧光扫描" to IconTone.FG_PHOSPHOR,
)

internal val PLATE_TEXTURES = listOf(
    "无纹" to IconBackdrop.TEXTURE_NONE,
    "AG磨砂" to IconBackdrop.TEXTURE_FROST_GRAIN,
    "金属拉丝" to IconBackdrop.TEXTURE_BRUSHED_METAL,
    "碳纤微格" to IconBackdrop.TEXTURE_MICRO_GRID,
    "PBT颗粒" to IconBackdrop.TEXTURE_PBT_GRAIN,
    "棉纸纤维" to IconBackdrop.TEXTURE_PAPER_FIBER,
    "半调网点" to IconBackdrop.TEXTURE_HALFTONE,
    "扫描线" to IconBackdrop.TEXTURE_SCANLINES,
    "太阳纹" to IconBackdrop.TEXTURE_SUNBURST,
)

internal val COLOR_HARMONIES = listOf(
    "关闭" to IconTone.HARMONY_NONE,
    "日系胶片" to IconTone.HARMONY_FILM,
    "莫兰迪" to IconTone.HARMONY_MORANDI,
    "暖秋焦糖" to IconTone.HARMONY_WARM_AUTUMN,
    "赛博冷青" to IconTone.HARMONY_CYBER_COOL,
    "随壁纸" to IconTone.HARMONY_WALLPAPER,
)

internal data class DuotonePalette(val name: String, val startColor: Int, val endColor: Int)

internal val DUOTONE_PALETTES = listOf(
    DuotonePalette("液态铬银", 0xFFF1F5F9.toInt(), 0xFF64748B.toInt()),
    DuotonePalette("香槟鎏金", 0xFFFEF3C7.toInt(), 0xFFD97706.toInt()),
    DuotonePalette("赛博青紫", 0xFF22D3EE.toInt(), 0xFFA855F7.toInt()),
    DuotonePalette("日落蜜桃", 0xFFFDA4AF.toInt(), 0xFFF59E0B.toInt()),
    DuotonePalette("翡翠极光", 0xFF34D399.toInt(), 0xFF38BDF8.toInt()),
    DuotonePalette("深海冰蓝", 0xFF93C5FD.toInt(), 0xFF1D4ED8.toInt()),
)

internal val METAL_RELIEF_PALETTES = listOf(
    DuotonePalette("香槟鎏金", 0xFFF4D88C.toInt(), 0xFF8C6122.toInt()),
    DuotonePalette("精工银", 0xFFEFF4FA.toInt(), 0xFF7D889B.toInt()),
    DuotonePalette("玫瑰金", 0xFFFAD9CE.toInt(), 0xFF9E5E52.toInt()),
    DuotonePalette("冷钛银", 0xFFDCE4EE.toInt(), 0xFF5A6373.toInt()),
)

internal fun stylizedVariantOptions(style: Int): List<Pair<String, Int>> = when (style) {
    IconBackdrop.STYLE_KEYCAP -> listOf("暗黑 PBT" to 0, "奶白瓷" to 1, "冰透亚克力" to 2, "撞色顶面" to 3)
    IconBackdrop.STYLE_BEZEL -> listOf("香槟鎏金" to 0, "冷钛银" to 1, "玫瑰金" to 2, "精钢原彩" to 3)
    IconBackdrop.STYLE_POP -> listOf("智能撞色" to 0, "复古报刊" to 1, "自选底色" to 2)
    IconBackdrop.STYLE_FRAME -> listOf("暖白卡纸" to 0, "宽边画廊" to 1, "暗夜相框" to 2)
    IconBackdrop.STYLE_ACRYLIC -> listOf("底部灯条" to 0, "四周霓虹" to 1, "自选导光" to 2)
    IconBackdrop.STYLE_CARTRIDGE -> listOf("掌机灰" to 0, "暗炭黑" to 1, "彩壳版" to 2)
    IconBackdrop.STYLE_SCULPT -> listOf("暖白瓷" to 0, "暗曜瓷" to 1, "自选彩瓷" to 2)
    IconBackdrop.STYLE_COIN -> listOf("滚边银徽" to 0, "鎏金徽章" to 1, "暗黑徽章" to 2)
    IconBackdrop.STYLE_CRT -> listOf("暗磷屏" to 0, "经典绿磷" to 1, "暖琥珀屏" to 2)
    IconBackdrop.STYLE_STAMP -> listOf("暖棉纸" to 0, "素白纸" to 1, "暗夜藏品" to 2)
    IconBackdrop.STYLE_PRISM -> listOf("冰蓝水晶" to 0, "玫瑰水晶" to 1, "翡翠水晶" to 2)
    else -> emptyList()
}

internal fun applyStylizedVariantDefaults(
    curBackdrop: IconBackdrop,
    variant: Int,
    curTone: IconTone,
): Pair<IconBackdrop, IconTone> {
    val nextBd = curBackdrop.copy(plateVariant = variant)
    val nextTone = when (curBackdrop.style) {
        IconBackdrop.STYLE_KEYCAP -> when (variant) {
            1 -> curTone.copy(fgStyle = IconTone.FG_DEBOSSED, fgTint = 62, fgGlow = 0, fgShadow = 26)
            2 -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 36)
            3 -> curTone.copy(fgStyle = IconTone.FG_MONO_WHITE, fgGlow = 0, fgShadow = 32)
            else -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 48)
        }
        IconBackdrop.STYLE_BEZEL -> when (variant) {
            1 -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFDCE4EE.toInt(), fgSecondaryColor = 0xFF5A6373.toInt(), fgTint = 56, fgGlow = 0, fgShadow = 68)
            2 -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFFAD9CE.toInt(), fgSecondaryColor = 0xFF9E5E52.toInt(), fgTint = 56, fgGlow = 0, fgShadow = 68)
            3 -> curTone.copy(fgStyle = IconTone.FG_ORIGINAL, fgGlow = 0, fgShadow = 64)
            else -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgTint = 56, fgGlow = 0, fgShadow = 68)
        }
        IconBackdrop.STYLE_POP -> when (variant) {
            1 -> curTone.copy(fgStyle = IconTone.FG_MONO_CHARCOAL, fgEmboss = 0, fgGlow = 0, fgShadow = 0)
            else -> curTone.copy(fgStyle = IconTone.FG_INK_OUTLINE, fgTint = 56, fgGlow = 0, fgShadow = 0)
        }
        IconBackdrop.STYLE_COIN -> when (variant) {
            1 -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgTint = 58, fgGlow = 0, fgShadow = 68)
            else -> curTone.copy(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFEFF4FA.toInt(), fgSecondaryColor = 0xFF7D889B.toInt(), fgTint = 58, fgGlow = 0, fgShadow = 68)
        }
        IconBackdrop.STYLE_CRT -> curTone.copy(fgStyle = IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 42, fgShadow = 0)
        IconBackdrop.STYLE_SCULPT -> curTone.copy(
            fgStyle = if (variant == 1) IconTone.FG_ORIGINAL else IconTone.FG_DEBOSSED,
            fgTint = 56, fgGlow = 0, fgShadow = 32,
        )
        else -> curTone
    }
    return nextBd to nextTone
}

internal val NO_PLATE_FOREGROUND_MATERIALS = FOREGROUND_MATERIALS.filter { it.second != IconTone.FG_AUTO }

internal data class BackdropShape(val label: String, val corner: Int, val squircle: Boolean = false)

internal val CORNER_PRESETS = listOf(
    BackdropShape("直角", 0),
    BackdropShape("小圆角", 14),
    BackdropShape("超椭圆", 25, squircle = true),
    BackdropShape("正圆", 50),
)

internal val SIZE_QUICK_PRESETS = listOf(80, 90, 100, 110, 120)

internal enum class GlassLookCategory(val label: String) {
    ALL("全部"),
    HARDWARE("器物"),
    CRAFT("艺韵"),
    GLASS("通透"),
    DARK("暗夜"),
    SOLID("纯彩"),
    WIREFRAME("线框"),
    FRAMELESS("无底"),
}

internal data class GlassLookPreset(
    val id: String,
    val name: String,
    val category: GlassLookCategory,
    val backdrop: IconBackdrop,
    val tone: IconTone,
    val darkCardStage: Boolean = true,
) {
    fun matches(curBackdrop: IconBackdrop, curTone: IconTone): Boolean {
        if (!backdrop.matchesPreset(curBackdrop)) return false
        val expectedFg = tone.fgStyle
        val actualFg = if (curBackdrop.isGlass() && expectedFg == IconTone.FG_FROSTED_WHITE &&
            curTone.fgStyle == IconTone.FG_AUTO
        ) {
            IconTone.FG_FROSTED_WHITE
        } else {
            curTone.fgStyle
        }
        val colorMatch = when (expectedFg) {
            IconTone.FG_MONO_CUSTOM, IconTone.FG_OUTLINE_CUSTOM ->
                curTone.fgCustomColor == tone.fgCustomColor && curTone.fgTint == tone.fgTint
            IconTone.FG_DUOTONE, IconTone.FG_METAL_RELIEF ->
                curTone.fgCustomColor == tone.fgCustomColor && curTone.fgSecondaryColor == tone.fgSecondaryColor && curTone.fgTint == tone.fgTint
            IconTone.FG_OUTLINE_BRAND, IconTone.FG_OUTLINE_WHITE,
            IconTone.FG_INK_OUTLINE, IconTone.FG_DEBOSSED, IconTone.FG_PHOSPHOR ->
                curTone.fgTint == tone.fgTint
            else -> true
        }
        val harmonyMatch = curTone.colorHarmony == tone.colorHarmony &&
            (tone.colorHarmony == IconTone.HARMONY_NONE || curTone.colorHarmonyStrength == tone.colorHarmonyStrength)
        return actualFg == expectedFg &&
            curTone.fgOpacity == tone.fgOpacity &&
            curTone.fgEmboss == tone.fgEmboss &&
            curTone.fgGlow == tone.fgGlow &&
            curTone.fgShadow == tone.fgShadow &&
            colorMatch && harmonyMatch
    }

    fun applyTo(curBackdrop: IconBackdrop, curTone: IconTone): Pair<IconBackdrop, IconTone> {
        val nextBd = backdrop.copy(official = curBackdrop.official, local = curBackdrop.local)
        val nextTone = tone.copy(
            brightness = curTone.brightness,
            warmth = curTone.warmth,
            saturation = curTone.saturation,
            contrast = curTone.contrast,
            scale = curTone.scale,
            official = curTone.official,
            local = curTone.local,
        )
        return nextBd to nextTone
    }
}

private fun glassTone(
    fgStyle: Int,
    fgOpacity: Int = 100,
    fgTint: Int = IconTone.DEFAULT_FG_TINT,
    fgCustomColor: Int = IconBackdrop.DEFAULT_CUSTOM_COLOR,
    fgSecondaryColor: Int = IconTone.DEFAULT_FG_SECONDARY_COLOR,
    fgEmboss: Int = 0,
    fgGlow: Int = 0,
    fgShadow: Int = IconTone.FG_SHADOW_AUTO,
    colorHarmony: Int = IconTone.HARMONY_NONE,
    colorHarmonyStrength: Int = 0,
): IconTone = IconTone.DEFAULT.copy(
    fgStyle = fgStyle,
    fgOpacity = fgOpacity,
    fgTint = fgTint,
    fgCustomColor = fgCustomColor,
    fgSecondaryColor = fgSecondaryColor,
    fgEmboss = fgEmboss,
    fgGlow = fgGlow,
    fgShadow = fgShadow,
    colorHarmony = colorHarmony,
    colorHarmonyStrength = colorHarmonyStrength,
)

internal val GLASS_LOOK_PRESETS = listOf(
    // 器物 (11)
    GlassLookPreset("keycap_dark", "暗黑黑键", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_DARK, glassTone(IconTone.FG_ORIGINAL, fgShadow = 48), darkCardStage = true),
    GlassLookPreset("keycap_cream", "复古奶键", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_CREAM, glassTone(IconTone.FG_DEBOSSED, fgTint = 62, fgShadow = 26), darkCardStage = false),
    GlassLookPreset("keycap_ice", "冰透键帽", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_ICE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 36), darkCardStage = false),
    GlassLookPreset("keycap_twotone", "撞色键帽", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_TWOTONE, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 32), darkCardStage = true),
    GlassLookPreset("bezel_gold", "精工黑金", GlassLookCategory.HARDWARE, IconBackdrop.BEZEL_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgShadow = 68), darkCardStage = true),
    GlassLookPreset("bezel_titanium", "冷钛表圈", GlassLookCategory.HARDWARE, IconBackdrop.BEZEL_TITANIUM, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFDCE4EE.toInt(), fgSecondaryColor = 0xFF5A6373.toInt(), fgShadow = 68), darkCardStage = true),
    GlassLookPreset("bezel_rose_gold", "玫瑰金瓷", GlassLookCategory.HARDWARE, IconBackdrop.BEZEL_ROSE_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFAD9CE.toInt(), fgSecondaryColor = 0xFF9E5E52.toInt(), fgShadow = 68), darkCardStage = true),
    GlassLookPreset("bezel_steel", "精钢原彩", GlassLookCategory.HARDWARE, IconBackdrop.BEZEL_STEEL, glassTone(IconTone.FG_ORIGINAL, fgShadow = 64), darkCardStage = true),
    GlassLookPreset("coin_medallion", "滚边银徽", GlassLookCategory.HARDWARE, IconBackdrop.COIN_MEDALLION, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFEFF4FA.toInt(), fgSecondaryColor = 0xFF7D889B.toInt(), fgShadow = 68), darkCardStage = true),
    GlassLookPreset("retro_cartridge", "复古卡带", GlassLookCategory.HARDWARE, IconBackdrop.RETRO_CARTRIDGE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 44), darkCardStage = false),
    GlassLookPreset("crt_display", "荧光机匣", GlassLookCategory.HARDWARE, IconBackdrop.CRT_DISPLAY, glassTone(IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 42, fgShadow = 0), darkCardStage = true),
    // 艺韵 (5)
    GlassLookPreset("pop_comic", "波普漫卡", GlassLookCategory.CRAFT, IconBackdrop.POP_COMIC, glassTone(IconTone.FG_INK_OUTLINE, fgTint = 56, fgShadow = 0), darkCardStage = false),
    GlassLookPreset("pop_newspaper", "复古报刊", GlassLookCategory.CRAFT, IconBackdrop.POP_NEWSPAPER, glassTone(IconTone.FG_MONO_CHARCOAL, fgShadow = 0), darkCardStage = false),
    GlassLookPreset("polaroid_frame", "胶片画框", GlassLookCategory.CRAFT, IconBackdrop.POLAROID_FRAME, glassTone(IconTone.FG_ORIGINAL, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 72), darkCardStage = false),
    GlassLookPreset("postage_stamp", "齿孔邮票", GlassLookCategory.CRAFT, IconBackdrop.POSTAGE_STAMP, glassTone(IconTone.FG_ORIGINAL, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 64), darkCardStage = false),
    GlassLookPreset("soft_sculpt", "陶瓷软雕", GlassLookCategory.CRAFT, IconBackdrop.SOFT_SCULPT, glassTone(IconTone.FG_DEBOSSED, fgTint = 56, fgShadow = 32), darkCardStage = false),
    // 通透 (13)
    GlassLookPreset("acrylic_neon", "导光灯牌", GlassLookCategory.GLASS, IconBackdrop.ACRYLIC_NEON, glassTone(IconTone.FG_ORIGINAL, fgGlow = 32, fgShadow = 46), darkCardStage = true),
    GlassLookPreset("acrylic_full_rim", "霓虹灯框", GlassLookCategory.GLASS, IconBackdrop.ACRYLIC_FULL_RIM, glassTone(IconTone.FG_ORIGINAL, fgGlow = 36, fgShadow = 44), darkCardStage = true),
    GlassLookPreset("ice_prism", "棱镜冰砖", GlassLookCategory.GLASS, IconBackdrop.ICE_PRISM, glassTone(IconTone.FG_ORIGINAL, fgShadow = 48), darkCardStage = true),
    GlassLookPreset("liquid_ice", "液态冰晶", GlassLookCategory.GLASS, IconBackdrop.HYPER_GLASS, glassTone(IconTone.FG_FROSTED_WHITE), darkCardStage = true),
    GlassLookPreset("crystal_caustics", "水晶焦散", GlassLookCategory.GLASS, IconBackdrop.CRYSTAL_CAUSTICS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 58, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("aurora_glass", "极光琉璃", GlassLookCategory.GLASS, IconBackdrop.AURORA_GLASS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 36, fgShadow = 52), darkCardStage = true),
    GlassLookPreset("dual_peach_cyan", "桃青流光", GlassLookCategory.GLASS, IconBackdrop.DUAL_PEACH_CYAN_GLASS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 36, fgShadow = 50), darkCardStage = true),
    GlassLookPreset("ag_frost_glass", "AG 雾面玻", GlassLookCategory.GLASS, IconBackdrop.AG_FROST_GLASS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 28, fgShadow = 46), darkCardStage = true),
    GlassLookPreset("tinted_brand", "霓彩琉璃", GlassLookCategory.GLASS, IconBackdrop.TINTED_BRAND_GLASS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 28, fgShadow = 48), darkCardStage = true),
    GlassLookPreset("amber_glass", "暖珀流金", GlassLookCategory.GLASS, IconBackdrop.AMBER_GLASS, glassTone(IconTone.FG_FROSTED_WHITE, fgEmboss = 32, fgShadow = 50), darkCardStage = true),
    GlassLookPreset("clear_original", "清透原彩", GlassLookCategory.GLASS, IconBackdrop.CLEAR_GLASS, glassTone(IconTone.FG_ORIGINAL), darkCardStage = true),
    GlassLookPreset("frost_glass", "乳霜磨砂", GlassLookCategory.GLASS, IconBackdrop.FROST_GLASS, glassTone(IconTone.FG_ORIGINAL, fgShadow = 22), darkCardStage = false),
    GlassLookPreset("film_frost", "日系胶片", GlassLookCategory.GLASS, IconBackdrop.FILM_FROST_GLASS, glassTone(IconTone.FG_ORIGINAL, fgShadow = 22, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 78), darkCardStage = false),
    // 暗夜 (9)
    GlassLookPreset("smoke_glass", "烟熏暗玻", GlassLookCategory.DARK, IconBackdrop.SMOKE_GLASS, glassTone(IconTone.FG_FROSTED_WHITE), darkCardStage = true),
    GlassLookPreset("obsidian_glow", "黑曜流光", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("obsidian_gold", "黑曜鎏金", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_GOLD, glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 68, fgCustomColor = 0xFFE9C46A.toInt(), fgEmboss = 42, fgGlow = 24, fgShadow = 44), darkCardStage = true),
    GlassLookPreset("brushed_titanium", "拉丝钛金", GlassLookCategory.DARK, IconBackdrop.BRUSHED_TITANIUM, glassTone(IconTone.FG_DUOTONE, fgTint = 52, fgCustomColor = 0xFFF1F5F9.toInt(), fgSecondaryColor = 0xFF64748B.toInt(), fgEmboss = 48, fgShadow = 42), darkCardStage = true),
    GlassLookPreset("liquid_chrome", "液态铬银", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_MONO, glassTone(IconTone.FG_DUOTONE, fgTint = 48, fgCustomColor = 0xFFFFFFFF.toInt(), fgSecondaryColor = 0xFF94A3B8.toInt(), fgEmboss = 56, fgGlow = 18, fgShadow = 44), darkCardStage = true),
    GlassLookPreset("carbon_neon", "碳纤霓虹", GlassLookCategory.DARK, IconBackdrop.CARBON_DARK, glassTone(IconTone.FG_ORIGINAL, fgGlow = 56, fgShadow = 34), darkCardStage = true),
    GlassLookPreset("neon_frame", "霓虹细框", GlassLookCategory.DARK, IconBackdrop.NEON_FRAME, glassTone(IconTone.FG_ORIGINAL, fgGlow = 32, fgShadow = 28), darkCardStage = true),
    GlassLookPreset("minimal_frame", "极简霜框", GlassLookCategory.DARK, IconBackdrop.MINIMAL_FRAME, glassTone(IconTone.FG_FROSTED_WHITE, fgShadow = 26), darkCardStage = true),
    GlassLookPreset("obsidian_white", "暗夜纯白", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_MONO, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgShadow = 45), darkCardStage = true),
    // 纯彩 (7)
    GlassLookPreset("ceramic_white", "纯白陶瓷", GlassLookCategory.SOLID, IconBackdrop.CERAMIC_SQUIRCLE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 18), darkCardStage = false),
    GlassLookPreset("morandi_ceramic", "莫兰迪瓷", GlassLookCategory.SOLID, IconBackdrop.MORANDI_CERAMIC, glassTone(IconTone.FG_ORIGINAL, fgShadow = 20, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 76), darkCardStage = false),
    GlassLookPreset("pastel_soft", "柔彩淡雅", GlassLookCategory.SOLID, IconBackdrop.PASTEL_SQUIRCLE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 18), darkCardStage = false),
    GlassLookPreset("vivid_brand", "全彩渐变", GlassLookCategory.SOLID, IconBackdrop.VIVID_BRAND, glassTone(IconTone.FG_AUTO), darkCardStage = false),
    GlassLookPreset("light_mix", "浅色混搭", GlassLookCategory.SOLID, IconBackdrop.LIGHT_ADAPTIVE, glassTone(IconTone.FG_AUTO), darkCardStage = false),
    GlassLookPreset("monet_plate", "莫奈雾蓝", GlassLookCategory.SOLID, IconBackdrop.MONET_PLATE, glassTone(IconTone.FG_MONO_WHITE, fgEmboss = 28, fgShadow = 26), darkCardStage = false),
    GlassLookPreset("sage_plate", "莫奈鼠尾草", GlassLookCategory.SOLID, IconBackdrop.SAGE_PLATE, glassTone(IconTone.FG_MONO_WHITE, fgEmboss = 28, fgShadow = 26), darkCardStage = false),
    // 线框 (3)
    GlassLookPreset("wire_cyber", "赛博线框", GlassLookCategory.WIREFRAME, IconBackdrop.WIRE_CYBER_FRAME, glassTone(IconTone.FG_OUTLINE_BRAND, fgTint = 48, fgGlow = 64, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("wire_glass_white", "冰晶白线", GlassLookCategory.WIREFRAME, IconBackdrop.WIRE_GLASS_SHELL, glassTone(IconTone.FG_OUTLINE_WHITE, fgTint = 44, fgGlow = 26, fgShadow = 22), darkCardStage = true),
    GlassLookPreset("bare_neon_wire", "无底霓线", GlassLookCategory.WIREFRAME, IconBackdrop.NONE, glassTone(IconTone.FG_OUTLINE_BRAND, fgTint = 52, fgGlow = 76, fgShadow = 0), darkCardStage = true),
    // 无底 (6)
    GlassLookPreset("bare_original", "无底原彩", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_ORIGINAL), darkCardStage = false),
    GlassLookPreset("bare_frosted", "无底霜白", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_FROSTED_WHITE, fgOpacity = 100, fgEmboss = 36, fgShadow = 32), darkCardStage = true),
    GlassLookPreset("bare_white", "无底纯白", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 100, fgEmboss = 48, fgShadow = 35), darkCardStage = true),
    GlassLookPreset("bare_charcoal", "无底深炭", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_MONO_CHARCOAL, fgOpacity = 100, fgEmboss = 30, fgShadow = 18), darkCardStage = false),
    GlassLookPreset("bare_neon", "无底霓虹", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_ORIGINAL, fgOpacity = 100, fgEmboss = 28, fgGlow = 72, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("bare_monet", "无底莫奈", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 56, fgCustomColor = 0xFF5B8DEF.toInt(), fgOpacity = 100, fgEmboss = 50, fgGlow = 0, fgShadow = 28), darkCardStage = false),
)

internal fun shortGlassStyleLabel(backdrop: IconBackdrop, tone: IconTone): String {
    GLASS_LOOK_PRESETS.firstOrNull { it.matches(backdrop, tone) }?.let { return it.name }
    if (!backdrop.hasPlate()) {
        val fgTag = tone.foregroundTag()
        return if (fgTag.isNotEmpty()) "无底·$fgTag" else "无底原彩"
    }
    val bd = backdrop.styleName()
    val fg = tone.foregroundTag()
    return if (fg.isNotEmpty() && (bd.length + fg.length <= 6)) "$bd·$fg" else bd
}

internal data class GlassContrastFix(
    val message: String,
    val actionLabel: String,
    val fixTone: (IconTone) -> IconTone,
)

internal fun detectGlassContrastWarning(backdrop: IconBackdrop, tone: IconTone): GlassContrastFix? {
    if (!backdrop.hasPlate()) return null
    val fgStyle = tone.resolvedFgStyle(backdrop)
    val customPlateLum = if (backdrop.dualColorPlate) {
        0.5 * (IconBackdrop.relativeLuminance(backdrop.customColor) + IconBackdrop.relativeLuminance(backdrop.secondaryColor))
    } else {
        IconBackdrop.relativeLuminance(backdrop.customColor)
    }
    val plateIsLight = when {
        backdrop.isLightStylizedPlate() -> true
        backdrop.style == IconBackdrop.STYLE_POP && backdrop.plateVariant == 1 -> true
        backdrop.isGlass() && backdrop.glassTint == IconBackdrop.GLASS_TINT_FROST && backdrop.fillOpacity >= 40 -> true
        backdrop.style == IconBackdrop.STYLE_BRAND &&
            (backdrop.brandMode == IconBackdrop.BRAND_MODE_WHITE || backdrop.brandMode == IconBackdrop.BRAND_MODE_TINT) -> true
        backdrop.style == IconBackdrop.STYLE_BRAND &&
            backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM &&
            customPlateLum > 0.62 -> true
        else -> false
    }
    val plateIsDark = when {
        backdrop.isDarkStylizedPlate() -> true
        backdrop.style == IconBackdrop.STYLE_DARK -> true
        backdrop.isGlass() && backdrop.glassTint == IconBackdrop.GLASS_TINT_SMOKE && backdrop.fillOpacity >= 38 -> true
        backdrop.isGlass() && backdrop.glassTint == IconBackdrop.GLASS_TINT_CUSTOM &&
            backdrop.fillOpacity >= 38 && customPlateLum < 0.14 -> true
        backdrop.style == IconBackdrop.STYLE_BRAND &&
            backdrop.brandMode == IconBackdrop.BRAND_MODE_CUSTOM &&
            customPlateLum < 0.14 -> true
        backdrop.isOutline() && backdrop.fillOpacity >= 40 -> true
        else -> false
    }
    val fgIsLight = fgStyle == IconTone.FG_MONO_WHITE || fgStyle == IconTone.FG_FROSTED_WHITE ||
        fgStyle == IconTone.FG_OUTLINE_WHITE ||
        (fgStyle == IconTone.FG_MONO_CUSTOM && IconBackdrop.relativeLuminance(tone.fgCustomColor) > 0.72) ||
        (fgStyle == IconTone.FG_OUTLINE_CUSTOM && IconBackdrop.relativeLuminance(tone.fgCustomColor) > 0.72) ||
        (fgStyle == IconTone.FG_DUOTONE &&
            0.5 * (IconBackdrop.relativeLuminance(tone.fgCustomColor) + IconBackdrop.relativeLuminance(tone.fgSecondaryColor)) > 0.74)
    val fgIsDark = fgStyle == IconTone.FG_MONO_CHARCOAL ||
        (fgStyle == IconTone.FG_MONO_CUSTOM && IconBackdrop.relativeLuminance(tone.fgCustomColor) < 0.10) ||
        (fgStyle == IconTone.FG_OUTLINE_CUSTOM && IconBackdrop.relativeLuminance(tone.fgCustomColor) < 0.10) ||
        (fgStyle == IconTone.FG_DUOTONE &&
            0.5 * (IconBackdrop.relativeLuminance(tone.fgCustomColor) + IconBackdrop.relativeLuminance(tone.fgSecondaryColor)) < 0.10)
    return when {
        plateIsLight && fgIsLight -> GlassContrastFix(
            message = "浅色底板配浅色前景易隐身",
            actionLabel = "切深炭",
            fixTone = { it.copy(fgStyle = IconTone.FG_MONO_CHARCOAL, fgOpacity = 100) },
        )
        plateIsDark && fgIsDark -> GlassContrastFix(
            message = "深色底板配深色前景易隐身",
            actionLabel = "切霜白",
            fixTone = { it.copy(fgStyle = IconTone.FG_FROSTED_WHITE, fgOpacity = 100) },
        )
        else -> null
    }
}

internal fun shortToneLabel(tone: IconTone): String {
    val fgTag = tone.foregroundTag()
    return when {
        fgTag.isNotEmpty() -> fgTag
        tone.hasColorOrFx() -> "已调色"
        else -> "默认"
    }
}

internal fun ExportDialog.shortTitle(vivoCompat192: Boolean): String = when (this) {
    ExportDialog.APK -> "个性版 APK"
    ExportDialog.VIVO, ExportDialog.COMPAT -> if (vivoCompat192) "vivo ITZ (192)" else "vivo ITZ"
    ExportDialog.HUAWEI -> "华为 HWT"
    ExportDialog.HONOR -> "荣耀 HNT"
    ExportDialog.XIAOMI -> "小米 MTZ"
    ExportDialog.OPPO -> "ColorOS 主题"
    ExportDialog.MAGISK -> "Magisk 模块"
    ExportDialog.PNG -> "透明 PNG 包"
}

internal fun IconTone.copy(
    brightness: Int = this.brightness,
    warmth: Int = this.warmth,
    saturation: Int = this.saturation,
    contrast: Int = this.contrast,
    scale: Int = this.scale,
    official: Boolean = this.official,
    local: Boolean = this.local,
    fgStyle: Int = this.fgStyle,
    fgCustomColor: Int = this.fgCustomColor,
    fgOpacity: Int = this.fgOpacity,
    fgTint: Int = this.fgTint,
    fgEmboss: Int = this.fgEmboss,
    fgGlow: Int = this.fgGlow,
    fgShadow: Int = this.fgShadow,
    fgLightAngle: Int = this.fgLightAngle,
    fgSecondaryColor: Int = this.fgSecondaryColor,
    colorHarmony: Int = this.colorHarmony,
    colorHarmonyStrength: Int = this.colorHarmonyStrength,
): IconTone = IconTone(
    brightness, warmth, saturation, contrast, scale, official, local,
    fgStyle, fgCustomColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow, fgLightAngle,
    fgSecondaryColor, colorHarmony, colorHarmonyStrength,
)

internal fun IconBackdrop.copy(
    style: Int = this.style,
    corner: Int = this.corner,
    iconScale: Int = this.iconScale,
    outerInset: Int = this.outerInset,
    official: Boolean = this.official,
    local: Boolean = this.local,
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
    lightAngle: Int = this.lightAngle,
    rimWidth: Int = this.rimWidth,
    ambientGlow: Int = this.ambientGlow,
    caustics: Int = this.caustics,
    specularSweep: Int = this.specularSweep,
    plateTexture: Int = this.plateTexture,
    plateTextureStrength: Int = this.plateTextureStrength,
    secondaryColor: Int = this.secondaryColor,
    dualColorPlate: Boolean = this.dualColorPlate,
    tintOverride: Int = this.tintOverride,
    plateVariant: Int = this.plateVariant,
    plateDepth: Int = this.plateDepth,
): IconBackdrop = IconBackdrop(
    style, corner, iconScale, outerInset, official, local, rim, squircle,
    glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
    lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
    plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, tintOverride,
    plateVariant, plateDepth,
)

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
