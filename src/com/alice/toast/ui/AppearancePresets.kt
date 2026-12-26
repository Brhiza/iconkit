package com.alice.toast

import kotlin.random.Random

internal data class TonePreset(val name: String, val tone: IconTone)

internal val TONE_PRESETS = listOf(
    TonePreset("默认", IconTone.DEFAULT),
    TonePreset("明亮", IconTone(8, -7, 108, 3)),
    TonePreset("冷白", IconTone(4, -18, 100, 2)),
    TonePreset("暖调", IconTone(3, 14, 95, 0)),
    TonePreset("黑白", IconTone(2, 0, 0, 8)),
)

internal enum class ToneLookCategory(val label: String) {
    ALL("全部"),
    SIGNATURE("专属"),
    FILTER("滤镜"),
    CRAFT("质感"),
    MONO("单色"),
    WIREFRAME("线框"),
}

internal fun activeToneCategories(): List<ToneLookCategory> = when (Product.STYLE) {
    "mac84", "blackgold", "braun", "sticker", "dotmatrix" -> ToneLookCategory.entries
    else -> ToneLookCategory.entries.filter { it != ToneLookCategory.SIGNATURE }
}

internal data class ToneLookPreset(
    val id: String,
    val name: String,
    val category: ToneLookCategory,
    val tone: IconTone,
    val darkCardStage: Boolean = false,
) {
    fun matches(curTone: IconTone): Boolean {
        val expectedFg = if (tone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else tone.fgStyle
        val actualFg = if (curTone.fgStyle == IconTone.FG_AUTO) IconTone.FG_ORIGINAL else curTone.fgStyle
        if (actualFg != expectedFg) return false
        val colorMatch = when (expectedFg) {
            IconTone.FG_MONO_CUSTOM, IconTone.FG_OUTLINE_CUSTOM ->
                curTone.fgCustomColor == tone.fgCustomColor && curTone.fgTint == tone.fgTint
            IconTone.FG_DUOTONE, IconTone.FG_METAL_RELIEF,
            IconTone.FG_DUOTONE_REMAP, IconTone.FG_METAL_REMAP, IconTone.FG_ACCENT_REMAP,
            IconTone.FG_STICKER_BORDER, IconTone.FG_DOT_MATRIX ->
                curTone.fgCustomColor == tone.fgCustomColor &&
                    curTone.fgSecondaryColor == tone.fgSecondaryColor &&
                    curTone.fgTint == tone.fgTint
            IconTone.FG_OUTLINE_BRAND, IconTone.FG_OUTLINE_WHITE,
            IconTone.FG_INK_OUTLINE, IconTone.FG_DEBOSSED, IconTone.FG_PHOSPHOR, IconTone.FG_LINE_NEON ->
                curTone.fgTint == tone.fgTint &&
                    (expectedFg != IconTone.FG_LINE_NEON || tone.colorHarmony != IconTone.HARMONY_WALLPAPER ||
                        (curTone.fgCustomColor == tone.fgCustomColor && curTone.fgSecondaryColor == tone.fgSecondaryColor))
            else -> true
        }
        val harmonyMatch = curTone.colorHarmony == tone.colorHarmony &&
            (tone.colorHarmony == IconTone.HARMONY_NONE || curTone.colorHarmonyStrength == tone.colorHarmonyStrength)
        return curTone.brightness == tone.brightness &&
            curTone.warmth == tone.warmth &&
            curTone.saturation == tone.saturation &&
            curTone.contrast == tone.contrast &&
            curTone.fgOpacity == tone.fgOpacity &&
            curTone.fgEmboss == tone.fgEmboss &&
            curTone.fgGlow == tone.fgGlow &&
            curTone.fgShadow == tone.fgShadow &&
            colorMatch && harmonyMatch
    }

    fun applyTo(curTone: IconTone): IconTone = tone.copy(
        scale = curTone.scale,
        official = curTone.official,
        local = curTone.local,
    )
}

private fun universalTone(
    brightness: Int = 0,
    warmth: Int = 0,
    saturation: Int = 100,
    contrast: Int = 0,
    fgStyle: Int = IconTone.FG_ORIGINAL,
    fgOpacity: Int = IconTone.DEFAULT_FG_OPACITY,
    fgTint: Int = IconTone.DEFAULT_FG_TINT,
    fgCustomColor: Int = IconBackdrop.DEFAULT_CUSTOM_COLOR,
    fgSecondaryColor: Int = IconTone.DEFAULT_FG_SECONDARY_COLOR,
    fgEmboss: Int = 0,
    fgGlow: Int = 0,
    fgShadow: Int = IconTone.FG_SHADOW_AUTO,
    colorHarmony: Int = IconTone.HARMONY_NONE,
    colorHarmonyStrength: Int = 0,
): IconTone = IconTone(
    brightness, warmth, saturation, contrast, IconTone.DEFAULT_SCALE, false, false,
    fgStyle, fgCustomColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow,
    IconTone.DEFAULT_FG_LIGHT_ANGLE, fgSecondaryColor, colorHarmony, colorHarmonyStrength,
)

internal val UNIVERSAL_TONE_PRESETS = listOf(
    // 滤镜 (9)
    ToneLookPreset("tone_default", "原味默认", ToneLookCategory.FILTER, IconTone.DEFAULT, darkCardStage = false),
    ToneLookPreset("tone_bright", "明亮通透", ToneLookCategory.FILTER, universalTone(brightness = 8, warmth = -6, saturation = 108, contrast = 4), darkCardStage = false),
    ToneLookPreset("tone_cool", "冷白清冽", ToneLookCategory.FILTER, universalTone(brightness = 4, warmth = -18, saturation = 98, contrast = 2), darkCardStage = false),
    ToneLookPreset("tone_film", "暖阳胶片", ToneLookCategory.FILTER, universalTone(warmth = 6, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 72), darkCardStage = false),
    ToneLookPreset("tone_morandi", "莫兰迪雾", ToneLookCategory.FILTER, universalTone(colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 76), darkCardStage = false),
    ToneLookPreset("tone_autumn", "暖秋焦糖", ToneLookCategory.FILTER, universalTone(colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 72), darkCardStage = false),
    ToneLookPreset("tone_cyber", "赛博冷青", ToneLookCategory.FILTER, universalTone(colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 70), darkCardStage = true),
    ToneLookPreset("tone_soft_warm", "护眼柔光", ToneLookCategory.FILTER, universalTone(brightness = -6, warmth = 12, saturation = 84, contrast = -6), darkCardStage = false),
    ToneLookPreset("tone_bw", "高反差黑白", ToneLookCategory.FILTER, universalTone(brightness = 2, saturation = 0, contrast = 12), darkCardStage = false),
    // 质感 (6)
    ToneLookPreset("tone_emboss", "立体浮雕", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_ORIGINAL, fgEmboss = 44, fgShadow = 30), darkCardStage = false),
    ToneLookPreset("tone_ink", "漫画描边", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_INK_OUTLINE, fgTint = 52), darkCardStage = false),
    ToneLookPreset("tone_deboss", "热升华柔印", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_DEBOSSED, fgTint = 56, fgShadow = 20), darkCardStage = false),
    ToneLookPreset("tone_neon", "霓虹辉光", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_ORIGINAL, fgEmboss = 28, fgGlow = 68), darkCardStage = true),
    ToneLookPreset("tone_ghost", "半透极简", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_ORIGINAL, fgOpacity = 74), darkCardStage = false),
    ToneLookPreset("tone_phosphor", "荧光扫描", ToneLookCategory.CRAFT, universalTone(fgStyle = IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 38), darkCardStage = true),
    // 单色 (5)
    ToneLookPreset("tone_monet", "莫奈纯色", ToneLookCategory.MONO, universalTone(fgStyle = IconTone.FG_MONO_CUSTOM, fgCustomColor = 0xFF5B8DEF.toInt(), fgTint = 56, fgEmboss = 48, fgShadow = 26), darkCardStage = false),
    ToneLookPreset("tone_chrome", "液态铬银", ToneLookCategory.MONO, universalTone(fgStyle = IconTone.FG_DUOTONE, fgCustomColor = 0xFFF1F5F9.toInt(), fgSecondaryColor = 0xFF64748B.toInt(), fgTint = 52, fgEmboss = 48, fgShadow = 32), darkCardStage = true),
    ToneLookPreset("tone_gold", "香槟鎏金", ToneLookCategory.MONO, universalTone(fgStyle = IconTone.FG_METAL_RELIEF, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgTint = 58, fgShadow = 38), darkCardStage = true),
    ToneLookPreset("tone_white", "纯白浮雕", ToneLookCategory.MONO, universalTone(fgStyle = IconTone.FG_MONO_WHITE, fgEmboss = 48, fgShadow = 34), darkCardStage = true),
    ToneLookPreset("tone_charcoal", "深炭浮雕", ToneLookCategory.MONO, universalTone(fgStyle = IconTone.FG_MONO_CHARCOAL, fgEmboss = 32, fgShadow = 18), darkCardStage = false),
    // 线框 (3)
    ToneLookPreset("tone_wire_brand", "原彩霓线", ToneLookCategory.WIREFRAME, universalTone(fgStyle = IconTone.FG_OUTLINE_BRAND, fgTint = 48, fgGlow = 64), darkCardStage = true),
    ToneLookPreset("tone_wire_white", "纯白细线", ToneLookCategory.WIREFRAME, universalTone(fgStyle = IconTone.FG_OUTLINE_WHITE, fgTint = 44, fgGlow = 24), darkCardStage = true),
    ToneLookPreset("tone_wire_custom", "自选线框", ToneLookCategory.WIREFRAME, universalTone(fgStyle = IconTone.FG_OUTLINE_CUSTOM, fgCustomColor = 0xFF38BDF8.toInt(), fgTint = 48, fgGlow = 52), darkCardStage = true),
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
    "霓虹彩线" to IconTone.FG_LINE_NEON,
    "双色重映" to IconTone.FG_DUOTONE_REMAP,
    "金属换色" to IconTone.FG_METAL_REMAP,
    "点睛换色" to IconTone.FG_ACCENT_REMAP,
    "贴纸边框" to IconTone.FG_STICKER_BORDER,
    "点阵灯珠" to IconTone.FG_DOT_MATRIX,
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

internal fun signatureFgStyleForPack(): Int? = when (Product.STYLE) {
    "line" -> IconTone.FG_LINE_NEON
    "mac84" -> IconTone.FG_DUOTONE_REMAP
    "blackgold" -> IconTone.FG_METAL_REMAP
    "braun" -> IconTone.FG_ACCENT_REMAP
    "sticker" -> IconTone.FG_STICKER_BORDER
    "dotmatrix" -> IconTone.FG_DOT_MATRIX
    else -> null
}

internal fun foregroundMaterialsForPack(hasPlate: Boolean): List<Pair<String, Int>> {
    val sig = signatureFgStyleForPack()
    val signatureCodes = setOf(
        IconTone.FG_LINE_NEON,
        IconTone.FG_DUOTONE_REMAP,
        IconTone.FG_METAL_REMAP,
        IconTone.FG_ACCENT_REMAP,
        IconTone.FG_STICKER_BORDER,
        IconTone.FG_DOT_MATRIX,
    )
    return FOREGROUND_MATERIALS.filter { (_, code) ->
        (hasPlate || code != IconTone.FG_AUTO) && (code !in signatureCodes || code == sig)
    }
}

internal val MAC84_PALETTES = listOf(
    DuotonePalette("经典米白", 0xFF1A1A1A.toInt(), 0xFFF4EFE6.toInt()),
    DuotonePalette("反白暗夜", 0xFFE8EEF5.toInt(), 0xFF141820.toInt()),
    DuotonePalette("绿磷终端", 0xFF4ADE80.toInt(), 0xFF0B1A10.toInt()),
    DuotonePalette("琥珀CRT", 0xFFFFB020.toInt(), 0xFF18120B.toInt()),
    DuotonePalette("掌机青灰", 0xFF0F380F.toInt(), 0xFF9BBC0F.toInt()),
    DuotonePalette("工程蓝图", 0xFFE0F2FE.toInt(), 0xFF0F2E5C.toInt()),
    DuotonePalette("樱花墨印", 0xFF4A1942.toInt(), 0xFFFDE8F1.toInt()),
    DuotonePalette("冰蓝电子", 0xFF102A43.toInt(), 0xFFD9F2FF.toInt()),
)

internal val BLACKGOLD_PALETTES = listOf(
    DuotonePalette("黑曜鎏金", 0xFFE6C173.toInt(), 0xFF14161B.toInt()),
    DuotonePalette("冷钛黑曜", 0xFFD8E2EE.toInt(), 0xFF11151C.toInt()),
    DuotonePalette("玫瑰黑金", 0xFFEBB5A4.toInt(), 0xFF171214.toInt()),
    DuotonePalette("翡翠古铜", 0xFFD9B675.toInt(), 0xFF0F2A22.toInt()),
    DuotonePalette("午夜钴银", 0xFFDCE7F5.toInt(), 0xFF14233F.toInt()),
    DuotonePalette("朱漆鎏金", 0xFFF2CF78.toInt(), 0xFF5E1418.toInt()),
    DuotonePalette("白玉玫金", 0xFFC68674.toInt(), 0xFFF3EFE8.toInt()),
    DuotonePalette("青花蓝瓷", 0xFF1E40AF.toInt(), 0xFFF1F5F9.toInt()),
    DuotonePalette("暖米黄铜", 0xFFB07D32.toInt(), 0xFFEDE6D8.toInt()),
)

internal val BRAUN_PALETTES = listOf(
    DuotonePalette("经典信号橙", 0xFFE85B20.toInt(), 0xFFEAE7E0.toInt()),
    DuotonePalette("暗夜潜行橙", 0xFFF97316.toInt(), 0xFF1E2229.toInt()),
    DuotonePalette("青苔工业绿", 0xFF22C55E.toInt(), 0xFF262B28.toInt()),
    DuotonePalette("徕卡赤红", 0xFFDC2626.toInt(), 0xFF25272C.toInt()),
    DuotonePalette("工业银橙", 0xFFF97316.toInt(), 0xFFD8DCE2.toInt()),
    DuotonePalette("博朗黑金", 0xFFEAB308.toInt(), 0xFF1C1F26.toInt()),
    DuotonePalette("海盐薄荷蓝", 0xFF0EA5E9.toInt(), 0xFFE4EFF5.toInt()),
    DuotonePalette("柠檬工装黄", 0xFFEAB308.toInt(), 0xFFE9E7DF.toInt()),
    DuotonePalette("电光钴蓝", 0xFF2563EB.toInt(), 0xFFE5E7EB.toInt()),
    DuotonePalette("樱莓紫红", 0xFFDB2777.toInt(), 0xFFEDE8EB.toInt()),
)

internal val MAC84_TONE_PRESETS = listOf(
    ToneLookPreset("mac_cream", "经典米白", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFF4EFE6.toInt(), fgTint = 0, fgEmboss = 28), darkCardStage = false),
    ToneLookPreset("mac_dark", "反白暗夜", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFE8EEF5.toInt(), fgSecondaryColor = 0xFF141820.toInt(), fgTint = 0, fgEmboss = 38), darkCardStage = true),
    ToneLookPreset("mac_green_crt", "绿磷CRT", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4ADE80.toInt(), fgSecondaryColor = 0xFF0B1A10.toInt(), fgTint = 56, fgEmboss = 52, fgGlow = 42), darkCardStage = true),
    ToneLookPreset("mac_amber_crt", "琥珀终端", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFFFB020.toInt(), fgSecondaryColor = 0xFF18120B.toInt(), fgTint = 56, fgEmboss = 50, fgGlow = 38), darkCardStage = true),
    ToneLookPreset("mac_gameboy", "掌机青灰", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF0F380F.toInt(), fgSecondaryColor = 0xFF9BBC0F.toInt(), fgTint = 32, fgEmboss = 55), darkCardStage = false),
    ToneLookPreset("mac_blueprint", "工程蓝图", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFE0F2FE.toInt(), fgSecondaryColor = 0xFF0F2E5C.toInt(), fgTint = 0, fgEmboss = 46), darkCardStage = true),
    ToneLookPreset("mac_sakura", "樱花墨印", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4A1942.toInt(), fgSecondaryColor = 0xFFFDE8F1.toInt(), fgTint = 0, fgEmboss = 24), darkCardStage = false),
    ToneLookPreset("mac_ink", "水墨宣纸", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1F2937.toInt(), fgSecondaryColor = 0xFFF3ECDC.toInt(), fgTint = 0, fgEmboss = 18), darkCardStage = false),
    ToneLookPreset("mac_ice", "冰蓝电子", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF102A43.toInt(), fgSecondaryColor = 0xFFD9F2FF.toInt(), fgTint = 24, fgEmboss = 38), darkCardStage = false),
    ToneLookPreset("mac_cyber", "霓虹赛博", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFF472B6.toInt(), fgSecondaryColor = 0xFF13112B.toInt(), fgTint = 48, fgEmboss = 48, fgGlow = 48), darkCardStage = true),
    ToneLookPreset("mac_red_alert", "炭红警报", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFF87171.toInt(), fgSecondaryColor = 0xFF1A1114.toInt(), fgTint = 44, fgEmboss = 48, fgGlow = 32), darkCardStage = true),
    ToneLookPreset("mac_sepia", "柔雾暖棕", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4B3621.toInt(), fgSecondaryColor = 0xFFEFE6D5.toInt(), fgTint = 0, fgEmboss = 16), darkCardStage = false),
)

internal val BLACKGOLD_TONE_PRESETS = listOf(
    ToneLookPreset("bg_titanium", "冷钛黑曜", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFD8E2EE.toInt(), fgSecondaryColor = 0xFF11151C.toInt(), fgTint = 56, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_rose", "曜黑玫瑰金", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFEBB5A4.toInt(), fgSecondaryColor = 0xFF171214.toInt(), fgTint = 56, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_emerald", "翡翠古铜", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFD9B675.toInt(), fgSecondaryColor = 0xFF0F2A22.toInt(), fgTint = 54, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_cobalt", "午夜钴银", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFDCE7F5.toInt(), fgSecondaryColor = 0xFF14233F.toInt(), fgTint = 58, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_cinnabar", "朱漆鎏金", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFF2CF78.toInt(), fgSecondaryColor = 0xFF5E1418.toInt(), fgTint = 60, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_plum", "紫檀香槟", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFF0CA7E.toInt(), fgSecondaryColor = 0xFF2A141F.toInt(), fgTint = 56, fgEmboss = 32), darkCardStage = true),
    ToneLookPreset("bg_ice", "曜石冰蓝", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFF93C5FD.toInt(), fgSecondaryColor = 0xFF0F172A.toInt(), fgTint = 60, fgEmboss = 34, fgGlow = 20), darkCardStage = true),
    ToneLookPreset("bg_copper", "暗铜赤金", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFE69B66.toInt(), fgSecondaryColor = 0xFF181311.toInt(), fgTint = 54, fgEmboss = 36), darkCardStage = true),
    ToneLookPreset("bg_ivory_rose", "白玉玫金", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFC68674.toInt(), fgSecondaryColor = 0xFFF3EFE8.toInt(), fgTint = 56, fgEmboss = 18), darkCardStage = false),
    ToneLookPreset("bg_porcelain", "青花蓝瓷", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFF1E40AF.toInt(), fgSecondaryColor = 0xFFF1F5F9.toInt(), fgTint = 54, fgEmboss = 18), darkCardStage = false),
    ToneLookPreset("bg_cream_brass", "暖米黄铜", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFB07D32.toInt(), fgSecondaryColor = 0xFFEDE6D8.toInt(), fgTint = 54, fgEmboss = 18), darkCardStage = false),
    ToneLookPreset("bg_platinum", "极简铂灰", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_METAL_REMAP, fgCustomColor = 0xFFCBD5E1.toInt(), fgSecondaryColor = 0xFF1E242E.toInt(), fgTint = 48, fgEmboss = 34), darkCardStage = true),
)

internal val BRAUN_TONE_PRESETS = listOf(
    ToneLookPreset("br_stealth", "暗夜潜行橙", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFF97316.toInt(), fgSecondaryColor = 0xFF1E2229.toInt(), fgTint = 68, fgEmboss = 42), darkCardStage = true),
    ToneLookPreset("br_moss", "青苔工业绿", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFF22C55E.toInt(), fgSecondaryColor = 0xFF262B28.toInt(), fgTint = 64, fgEmboss = 40), darkCardStage = true),
    ToneLookPreset("br_leica", "徕卡赤红", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFDC2626.toInt(), fgSecondaryColor = 0xFF25272C.toInt(), fgTint = 68, fgEmboss = 44), darkCardStage = true),
    ToneLookPreset("br_silver_orange", "工业银橙", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFF97316.toInt(), fgSecondaryColor = 0xFFD8DCE2.toInt(), fgTint = 66, fgEmboss = 48), darkCardStage = false),
    ToneLookPreset("br_black_gold", "博朗黑金", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFEAB308.toInt(), fgSecondaryColor = 0xFF1C1F26.toInt(), fgTint = 66, fgEmboss = 44), darkCardStage = true),
    ToneLookPreset("br_sky_dot", "经典冰蓝点", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFF0EA5E9.toInt(), fgSecondaryColor = 0xFFEAE7E0.toInt(), fgTint = 62, fgEmboss = 34), darkCardStage = false),
    ToneLookPreset("br_salt", "海盐薄荷壳", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFF0EA5E9.toInt(), fgSecondaryColor = 0xFFE4EFF5.toInt(), fgTint = 60, fgEmboss = 32), darkCardStage = false),
    ToneLookPreset("br_lemon", "柠檬工装黄", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFEAB308.toInt(), fgSecondaryColor = 0xFFE9E7DF.toInt(), fgTint = 66, fgEmboss = 36), darkCardStage = false),
    ToneLookPreset("br_cobalt", "电光钴蓝点", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFF2563EB.toInt(), fgSecondaryColor = 0xFFE5E7EB.toInt(), fgTint = 64, fgEmboss = 36), darkCardStage = false),
    ToneLookPreset("br_berry", "樱莓紫红点", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFDB2777.toInt(), fgSecondaryColor = 0xFFEDE8EB.toInt(), fgTint = 62, fgEmboss = 34), darkCardStage = false),
    ToneLookPreset("br_sand_mint", "砂岩翡翠点", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFF10B981.toInt(), fgSecondaryColor = 0xFFE8E1D5.toInt(), fgTint = 60, fgEmboss = 34), darkCardStage = false),
    ToneLookPreset("br_tactical", "军绿战术橙", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_ACCENT_REMAP, fgCustomColor = 0xFFF97316.toInt(), fgSecondaryColor = 0xFF2A332A.toInt(), fgTint = 66, fgEmboss = 42), darkCardStage = true),
)

internal val STICKER_PALETTES = listOf(
    DuotonePalette("暗夜黑边", 0xFF141820.toInt(), 0xFF141820.toInt()),
    DuotonePalette("鎏金箔边", 0xFFFCE6A2.toInt(), 0xFFB67E26.toInt()),
    DuotonePalette("玫瑰金边", 0xFFFAD6CB.toInt(), 0xFFB46A5D.toInt()),
    DuotonePalette("霓虹青边", 0xFF22D3EE.toInt(), 0xFF3B82F6.toInt()),
    DuotonePalette("赛博粉边", 0xFFF472B6.toInt(), 0xFFA855F7.toInt()),
    DuotonePalette("复古牛皮", 0xFFDFC8A2.toInt(), 0xFFC9AC7E.toInt()),
    DuotonePalette("奶油暖边", 0xFFFAF3E3.toInt(), 0xFFFAF3E3.toInt()),
    DuotonePalette("薄荷糖边", 0xFFA7F3D0.toInt(), 0xFF6EE7B7.toInt()),
)

internal val STICKER_TONE_PRESETS = listOf(
    ToneLookPreset("stk_holo", "幻彩镭射", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF7DD3FC.toInt(), fgSecondaryColor = 0xFFFF7CE5.toInt(), fgTint = 100, fgEmboss = 72, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("stk_obsidian", "暗夜黑边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF141820.toInt(), fgSecondaryColor = 0xFF141820.toInt(), fgTint = 100, fgEmboss = 24), darkCardStage = true),
    ToneLookPreset("stk_gold", "鎏金箔边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFCE6A2.toInt(), fgSecondaryColor = 0xFFB67E26.toInt(), fgTint = 100, fgEmboss = 64), darkCardStage = true),
    ToneLookPreset("stk_rose_gold", "玫瑰金边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFAD6CB.toInt(), fgSecondaryColor = 0xFFB46A5D.toInt(), fgTint = 100, fgEmboss = 58), darkCardStage = false),
    ToneLookPreset("stk_cyan", "霓虹青边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF22D3EE.toInt(), fgSecondaryColor = 0xFF3B82F6.toInt(), fgTint = 100, fgEmboss = 44, fgGlow = 54), darkCardStage = true),
    ToneLookPreset("stk_pink", "赛博粉边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFF472B6.toInt(), fgSecondaryColor = 0xFFA855F7.toInt(), fgTint = 100, fgEmboss = 44, fgGlow = 52), darkCardStage = true),
    ToneLookPreset("stk_kraft", "复古牛皮", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFDFC8A2.toInt(), fgSecondaryColor = 0xFFC9AC7E.toInt(), fgTint = 100, fgEmboss = 12), darkCardStage = false),
    ToneLookPreset("stk_cream", "奶油暖边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFAF3E3.toInt(), fgSecondaryColor = 0xFFFAF3E3.toInt(), fgTint = 100, fgEmboss = 14), darkCardStage = false),
    ToneLookPreset("stk_jelly", "冰透果冻", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFD8EEFF.toInt(), fgSecondaryColor = 0xFFE9D5FF.toInt(), fgTint = 46, fgEmboss = 48), darkCardStage = true),
    ToneLookPreset("stk_dark_gold", "暗金描边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFD9B05B.toInt(), fgSecondaryColor = 0xFF1E232E.toInt(), fgTint = 100, fgEmboss = 46), darkCardStage = true),
    ToneLookPreset("stk_mint", "薄荷糖边", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFA7F3D0.toInt(), fgSecondaryColor = 0xFF6EE7B7.toInt(), fgTint = 100, fgEmboss = 20), darkCardStage = false),
    ToneLookPreset("stk_diecut_off", "无边透明", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFFFFFF.toInt(), fgSecondaryColor = 0xFFFFFFFF.toInt(), fgTint = 0, fgEmboss = 18), darkCardStage = false),
)

internal val DOTMATRIX_PALETTES = listOf(
    DuotonePalette("Nothing白灯", 0xFFF8FAFC.toInt(), 0xFF0D1016.toInt()),
    DuotonePalette("经典琥珀灯", 0xFFFFB020.toInt(), 0xFF140F0A.toInt()),
    DuotonePalette("绿磷雷达", 0xFF22C55E.toInt(), 0xFF09140D.toInt()),
    DuotonePalette("赤红警报", 0xFFF43F5E.toInt(), 0xFF160C10.toInt()),
    DuotonePalette("赛博冰蓝", 0xFF38BDF8.toInt(), 0xFF0B1324.toInt()),
    DuotonePalette("紫电矩阵", 0xFFC084FC.toInt(), 0xFF130D1F.toInt()),
    DuotonePalette("掌机灰壳", 0xFF1E3A2F.toInt(), 0xFFD6DDD2.toInt()),
    DuotonePalette("极简炭灰", 0xFFCBD5E1.toInt(), 0xFF1C2028.toInt()),
)

internal val DOTMATRIX_TONE_PRESETS = listOf(
    ToneLookPreset("dm_neon_rgb", "霓虹彩灯", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF38BDF8.toInt(), fgSecondaryColor = 0xFF0B0E14.toInt(), fgTint = 78, fgEmboss = 52, fgGlow = 46), darkCardStage = true),
    ToneLookPreset("dm_nothing", "Nothing白灯", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFFF8FAFC.toInt(), fgSecondaryColor = 0xFF0D1016.toInt(), fgTint = 72, fgEmboss = 58, fgGlow = 28, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_amber", "经典琥珀灯", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFFFFB020.toInt(), fgSecondaryColor = 0xFF140F0A.toInt(), fgTint = 76, fgEmboss = 54, fgGlow = 44, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_green", "绿磷雷达", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF22C55E.toInt(), fgSecondaryColor = 0xFF09140D.toInt(), fgTint = 76, fgEmboss = 54, fgGlow = 46, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_red", "赤红警报", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFFF43F5E.toInt(), fgSecondaryColor = 0xFF160C10.toInt(), fgTint = 78, fgEmboss = 54, fgGlow = 44, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_ice", "赛博冰蓝", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF38BDF8.toInt(), fgSecondaryColor = 0xFF0B1324.toInt(), fgTint = 76, fgEmboss = 52, fgGlow = 48, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_violet", "紫电矩阵", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFFC084FC.toInt(), fgSecondaryColor = 0xFF130D1F.toInt(), fgTint = 76, fgEmboss = 52, fgGlow = 46, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    ToneLookPreset("dm_retro_rgb", "复古彩屏", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF38BDF8.toInt(), fgSecondaryColor = 0xFF22262E.toInt(), fgTint = 64, fgEmboss = 38, fgGlow = 18), darkCardStage = true),
    ToneLookPreset("dm_navy_rgb", "午夜深蓝板", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF60A5FA.toInt(), fgSecondaryColor = 0xFF0F1D36.toInt(), fgTint = 74, fgEmboss = 46, fgGlow = 34), darkCardStage = true),
    ToneLookPreset("dm_cream_rgb", "暖白瓷板", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF334155.toInt(), fgSecondaryColor = 0xFFEDEAE2.toInt(), fgTint = 60, fgEmboss = 44, fgGlow = 0), darkCardStage = false),
    ToneLookPreset("dm_gameboy", "掌机灰壳", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFF1E3A2F.toInt(), fgSecondaryColor = 0xFFD6DDD2.toInt(), fgTint = 58, fgEmboss = 56, fgGlow = 0, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = false),
    ToneLookPreset("dm_slate", "极简炭灰", ToneLookCategory.SIGNATURE, universalTone(fgStyle = IconTone.FG_DOT_MATRIX, fgCustomColor = 0xFFCBD5E1.toInt(), fgSecondaryColor = 0xFF1C2028.toInt(), fgTint = 62, fgEmboss = 48, fgGlow = 14, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
)

internal fun activeUniversalTonePresets(): List<ToneLookPreset> = when (Product.STYLE) {
    "mac84" -> MAC84_TONE_PRESETS + UNIVERSAL_TONE_PRESETS
    "blackgold" -> BLACKGOLD_TONE_PRESETS + UNIVERSAL_TONE_PRESETS
    "braun" -> BRAUN_TONE_PRESETS + UNIVERSAL_TONE_PRESETS
    "sticker" -> STICKER_TONE_PRESETS + UNIVERSAL_TONE_PRESETS
    "dotmatrix" -> DOTMATRIX_TONE_PRESETS + UNIVERSAL_TONE_PRESETS
    else -> UNIVERSAL_TONE_PRESETS
}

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

internal val IMAGE_PLATE_BUILTIN_OPTIONS = listOf(
    "羊毛毡" to 0,
    "冰种白玉" to 1,
    "干花滴胶" to 2,
    "手作软陶" to 3,
    "缝线真皮" to 4,
    "锻造碳纤" to 5,
    "复古黑胶" to 6,
    "黑胡桃木" to 7,
    "朱漆鎏金" to 8,
    "红锦刺绣" to 9,
    "红玛瑙玉" to 10,
    "洒金红宣" to 11,
    "螺钿黑漆" to 12,
    "青花瓷釉" to 13,
    "帝王翡翠" to 14,
    "金星青金" to 15,
    "丹宁牛仔" to 16,
    "冰晶霜砖" to 17,
    "锤纹古铜" to 18,
    "粉晶玉石" to 19,
    "火漆蜡封" to 20,
    "八角玉牌" to 21,
    "云朵软胶" to 22,
    "复古票根" to 23,
    "透明拆机" to 24,
    "光学镜头" to 25,
    "阳极铝牌" to 26,
    "积木方砖" to 27,
    "黄油曲奇" to 28,
    "意式水磨" to 29,
    "和风竹编" to 30,
    "猫耳果冻" to 31,
    "工程蓝图" to 32,
    "霓虹暗砖" to 33,
    "复古黑板" to 34,
    "示波器屏" to 35,
    "手账方格" to 36,
    "软木公告" to 37,
    "牛皮手账" to 38,
    "铝箱凹凸" to 39,
    "3.5寸软盘" to 40,
    "1984机壳" to 41,
    "打孔连纸" to 42,
    "经典窗口" to 43,
)

internal fun activeImagePlateOptions(): List<Pair<String, Int>> {
    val lead = when (Product.STYLE) {
        "line" -> listOf(32, 33, 34, 35)
        "sticker" -> listOf(36, 37, 38, 39)
        "mac84" -> listOf(40, 41, 42, 43)
        else -> return IMAGE_PLATE_BUILTIN_OPTIONS
    }
    val leadSet = lead.toSet()
    val byId = IMAGE_PLATE_BUILTIN_OPTIONS.associateBy { it.second }
    return lead.mapNotNull { byId[it] } + IMAGE_PLATE_BUILTIN_OPTIONS.filter { it.second !in leadSet }
}

internal val PLATE_OVERLAY_OPTIONS = listOf(
    "无" to IconBackdrop.OVERLAY_NONE,
    "微距雨滴" to IconBackdrop.OVERLAY_RAINDROPS,
    "滴胶金箔" to IconBackdrop.OVERLAY_GOLD_FLAKES,
    "冬日冰霜" to IconBackdrop.OVERLAY_FROST_RIM,
    "复古噪点" to IconBackdrop.OVERLAY_VINTAGE_FILM,
    "凸面滴胶" to IconBackdrop.OVERLAY_RESIN_DOME,
    "非遗金框" to IconBackdrop.OVERLAY_GOLD_FRAME,
    "邮戳暗印" to IconBackdrop.OVERLAY_POSTMARK,
    "幻彩镭射" to IconBackdrop.OVERLAY_HOLO_FOIL,
)

internal val IMAGE_PLATE_TINT_MODES = listOf(
    "原图色彩" to IconBackdrop.GLASS_TINT_CLEAR,
    "随品牌色" to IconBackdrop.GLASS_TINT_BRAND,
    "自选色调" to IconBackdrop.GLASS_TINT_CUSTOM,
)

internal fun applyImagePlateVariantDefaults(
    curBackdrop: IconBackdrop,
    variant: Int,
    curTone: IconTone,
): Pair<IconBackdrop, IconTone> {
    val preset = when (variant) {
        0 -> IconBackdrop.PLATE_WOOL_FELT
        1 -> IconBackdrop.PLATE_JADE_WHITE
        2 -> IconBackdrop.PLATE_RESIN_FLOWER
        3 -> IconBackdrop.PLATE_STONEWARE
        4 -> IconBackdrop.PLATE_LEATHER_GOLD
        5 -> IconBackdrop.PLATE_CARBON_TITANIUM
        6 -> IconBackdrop.PLATE_VINYL_RECORD
        7 -> IconBackdrop.PLATE_WALNUT_BRASS
        8 -> IconBackdrop.PLATE_CINNABAR_GOLD
        9 -> IconBackdrop.PLATE_BROCADE_GOLD
        10 -> IconBackdrop.PLATE_AGATE_GOLD
        11 -> IconBackdrop.PLATE_XUAN_GOLD
        12 -> IconBackdrop.PLATE_MOTHER_OF_PEARL_SILVER
        13 -> IconBackdrop.PLATE_PORCELAIN_BLUE
        14 -> IconBackdrop.PLATE_EMERALD_GOLD
        15 -> IconBackdrop.PLATE_LAPIS_GOLD
        16 -> IconBackdrop.PLATE_DENIM_WHITE
        17 -> IconBackdrop.PLATE_FROSTED_ICE
        18 -> IconBackdrop.PLATE_HAMMERED_COPPER
        19 -> IconBackdrop.PLATE_ROSE_QUARTZ_GOLD
        20 -> IconBackdrop.PLATE_WAX_SEAL_GOLD
        21 -> IconBackdrop.PLATE_OCTAGON_JADE
        22 -> IconBackdrop.PLATE_CLOUD_SILICONE
        23 -> IconBackdrop.PLATE_VINTAGE_TICKET
        24 -> IconBackdrop.PLATE_PCB_CYBER
        25 -> IconBackdrop.PLATE_CAMERA_LENS
        26 -> IconBackdrop.PLATE_ANODIZED_ALU
        27 -> IconBackdrop.PLATE_BRICK_TINTED
        28 -> IconBackdrop.PLATE_BISCUIT_COCOA
        29 -> IconBackdrop.PLATE_TERRAZZO
        30 -> IconBackdrop.PLATE_BAMBOO_WEAVE
        31 -> IconBackdrop.PLATE_CAT_EAR_PINK
        32 -> IconBackdrop.PLATE_BLUEPRINT_GRID
        33 -> IconBackdrop.PLATE_NEON_BRICK
        34 -> IconBackdrop.PLATE_CHALK_SLATE
        35 -> IconBackdrop.PLATE_OSCILLOSCOPE_CRT
        36 -> IconBackdrop.PLATE_GRID_NOTEBOOK
        37 -> IconBackdrop.PLATE_CORK_BOARD
        38 -> IconBackdrop.PLATE_KRAFT_JOURNAL
        39 -> IconBackdrop.PLATE_SUITCASE_RIBBED
        40 -> IconBackdrop.PLATE_FLOPPY_DISK
        41 -> IconBackdrop.PLATE_MAC_BEZEL
        42 -> IconBackdrop.PLATE_TRACTOR_PAPER
        43 -> IconBackdrop.PLATE_CLASSIC_WINDOW
        else -> IconBackdrop.PLATE_WOOL_FELT
    }.copy(official = curBackdrop.official, local = curBackdrop.local, plateImageKey = "")
    val nextTone = when (Product.STYLE) {
        "mac84" -> {
            // Never apply solid mono/metal/debossed fills to opaque 1-bit pixel mac84 artwork.
            when (variant) {
                32 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 18, fgCustomColor = 0xFFF2F8FF.toInt(), fgSecondaryColor = 0xFF133464.toInt(), fgEmboss = 30)
                35 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 48, fgCustomColor = 0xFF39FF88.toInt(), fgSecondaryColor = 0xFF0A1A12.toInt(), fgEmboss = 36, fgGlow = 36)
                40 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 0, fgCustomColor = 0xFF1C2330.toInt(), fgSecondaryColor = 0xFFF4F0E6.toInt(), fgEmboss = 24)
                41 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 0, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFE8E5DC.toInt(), fgEmboss = 28)
                42 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 14, fgCustomColor = 0xFF1D2C24.toInt(), fgSecondaryColor = 0xFFEFF4EC.toInt(), fgEmboss = 24)
                43 -> glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 0, fgCustomColor = 0xFF141414.toInt(), fgSecondaryColor = 0xFFF4F2EC.toInt(), fgEmboss = 26)
                else -> if (BackdropImageStore.builtinSpec(variant).defaultDark) {
                    glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 0, fgCustomColor = 0xFFE8EEF5.toInt(), fgSecondaryColor = 0xFF141820.toInt(), fgEmboss = 36)
                } else {
                    glassTone(IconTone.FG_DUOTONE_REMAP, fgTint = 0, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFF4EFE6.toInt(), fgEmboss = 24)
                }
            }
        }
        "sticker" -> {
            if (curTone.fgStyle == IconTone.FG_STICKER_BORDER) {
                curTone.copy(fgShadow = if (BackdropImageStore.builtinSpec(variant).defaultDark) 40 else 34)
            } else {
                glassTone(IconTone.FG_ORIGINAL, fgShadow = if (BackdropImageStore.builtinSpec(variant).defaultDark) 42 else 34)
            }
        }
        "line" -> {
            if (BackdropImageStore.builtinSpec(variant).defaultDark) {
                when (variant) {
                    32 -> glassTone(IconTone.FG_LINE_NEON, fgTint = 48, fgCustomColor = 0xFFDDF4FF.toInt(), fgSecondaryColor = 0xFF38BDF8.toInt(), fgEmboss = 46, fgGlow = 44, fgShadow = 22, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100)
                    33 -> glassTone(IconTone.FG_LINE_NEON, fgTint = 60, fgEmboss = 76, fgGlow = 84, fgShadow = 26)
                    34 -> glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgGlow = 12, fgShadow = 22)
                    35 -> glassTone(IconTone.FG_LINE_NEON, fgTint = 46, fgCustomColor = 0xFF34F5A8.toInt(), fgSecondaryColor = 0xFF10B981.toInt(), fgEmboss = 64, fgGlow = 76, fgShadow = 16, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100)
                    else -> glassTone(IconTone.FG_LINE_NEON, fgTint = 54, fgEmboss = 58, fgGlow = 68, fgShadow = 24)
                }
            } else {
                glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgEmboss = 0, fgGlow = 0, fgShadow = 16)
            }
        }
        else -> when (variant) {
        0 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 56, fgShadow = 28, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 56)
        1 -> glassTone(IconTone.FG_TINTED_GLASS, fgOpacity = 92, fgShadow = 22, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 28)
        2 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 45)
        3 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 58, fgShadow = 26, colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 58)
        4 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgShadow = 68)
        5 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE4ECF5.toInt(), fgSecondaryColor = 0xFF525D70.toInt(), fgGlow = 22, fgShadow = 64)
        6 -> glassTone(IconTone.FG_ORIGINAL, fgEmboss = 26, fgGlow = 30, fgShadow = 58)
        7 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFEBC982.toInt(), fgSecondaryColor = 0xFF7A501E.toInt(), fgShadow = 64)
        8 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF7DF9A.toInt(), fgSecondaryColor = 0xFF94631D.toInt(), fgShadow = 66)
        9 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 54, fgCustomColor = 0xFFF5D88B.toInt(), fgSecondaryColor = 0xFF8E5B1A.toInt(), fgShadow = 58)
        10 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFBE8A6.toInt(), fgSecondaryColor = 0xFF9A661C.toInt(), fgShadow = 54)
        11 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFCE9A8.toInt(), fgSecondaryColor = 0xFF9A681D.toInt(), fgShadow = 48)
        12 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE2EAF5.toInt(), fgSecondaryColor = 0xFF6E7B91.toInt(), fgShadow = 64)
        13 -> glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 74, fgCustomColor = 0xFF1E40AF.toInt(), fgEmboss = 26, fgShadow = 32)
        14 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFF7DF9A.toInt(), fgSecondaryColor = 0xFF8E5F1B.toInt(), fgShadow = 56)
        15 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFAE49C.toInt(), fgSecondaryColor = 0xFF96651A.toInt(), fgShadow = 60)
        16 -> glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 30, fgShadow = 52)
        17 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 48, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 34)
        18 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFCE6B2.toInt(), fgSecondaryColor = 0xFF8B5720.toInt(), fgShadow = 64)
        19 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFFB86F6E.toInt(), fgSecondaryColor = 0xFF4D1E22.toInt(), fgShadow = 60)
        20 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF5DA8D.toInt(), fgSecondaryColor = 0xFF8D5C19.toInt(), fgShadow = 64)
        21 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFFD4AB54.toInt(), fgSecondaryColor = 0xFF6B4412.toInt(), fgShadow = 52)
        22 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 48, fgShadow = 38, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 44)
        23 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 38, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 48)
        24 -> glassTone(IconTone.FG_ORIGINAL, fgEmboss = 36, fgGlow = 58, fgShadow = 58)
        25 -> glassTone(IconTone.FG_ORIGINAL, fgEmboss = 32, fgGlow = 28, fgShadow = 60)
        26 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 34, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 24)
        27 -> glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 98, fgEmboss = 38, fgShadow = 60)
        28 -> glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFF8C5030.toInt(), fgSecondaryColor = 0xFF240E05.toInt(), fgShadow = 46)
        29 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 38, fgShadow = 42, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 36)
        30 -> glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 74, fgCustomColor = 0xFF2A231E.toInt(), fgEmboss = 22, fgShadow = 32)
        31 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 30)
        32 -> glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 26, fgGlow = 24, fgShadow = 44)
        33 -> glassTone(IconTone.FG_ORIGINAL, fgEmboss = 36, fgGlow = 60, fgShadow = 56)
        34 -> glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 20, fgShadow = 40)
        35 -> glassTone(IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 44, fgShadow = 0)
        36 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 34, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 28)
        37 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 40)
        38 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 38, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 42)
        39 -> glassTone(IconTone.FG_DEBOSSED, fgTint = 34, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 24)
        40 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 34)
        41 -> glassTone(IconTone.FG_MONO_CHARCOAL, fgEmboss = 22, fgShadow = 32)
        42 -> glassTone(IconTone.FG_ORIGINAL, fgShadow = 30, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 36)
        43 -> glassTone(IconTone.FG_MONO_CHARCOAL, fgEmboss = 20, fgShadow = 26)
        else -> curTone
    }
    }.copy(
        brightness = curTone.brightness,
        warmth = curTone.warmth,
        saturation = curTone.saturation,
        contrast = curTone.contrast,
        scale = curTone.scale,
        official = curTone.official,
        local = curTone.local,
    )
    return preset to nextTone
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
    SHAPED("异形"),
    FESTIVE("喜庆"),
    JEWEL("玉瓷"),
    MATERIAL("材质"),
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
            IconTone.FG_DUOTONE, IconTone.FG_METAL_RELIEF,
            IconTone.FG_DUOTONE_REMAP, IconTone.FG_METAL_REMAP, IconTone.FG_ACCENT_REMAP,
            IconTone.FG_STICKER_BORDER, IconTone.FG_DOT_MATRIX ->
                curTone.fgCustomColor == tone.fgCustomColor && curTone.fgSecondaryColor == tone.fgSecondaryColor && curTone.fgTint == tone.fgTint
            IconTone.FG_OUTLINE_BRAND, IconTone.FG_OUTLINE_WHITE,
            IconTone.FG_INK_OUTLINE, IconTone.FG_DEBOSSED, IconTone.FG_PHOSPHOR, IconTone.FG_LINE_NEON ->
                curTone.fgTint == tone.fgTint &&
                    (expectedFg != IconTone.FG_LINE_NEON || tone.colorHarmony != IconTone.HARMONY_WALLPAPER ||
                        (curTone.fgCustomColor == tone.fgCustomColor && curTone.fgSecondaryColor == tone.fgSecondaryColor))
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
    // 异形 (6 - 非方形轮廓高定底板)
    GlassLookPreset("plate_wax_seal_gold", "火漆金印", GlassLookCategory.SHAPED, IconBackdrop.PLATE_WAX_SEAL_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF5DA8D.toInt(), fgSecondaryColor = 0xFF8D5C19.toInt(), fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_wax_seal_ivory", "火漆压纹", GlassLookCategory.SHAPED, IconBackdrop.PLATE_WAX_SEAL_IVORY, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 32, fgShadow = 60), darkCardStage = true),
    GlassLookPreset("plate_octagon_jade", "八角玉雕", GlassLookCategory.SHAPED, IconBackdrop.PLATE_OCTAGON_JADE, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFFD4AB54.toInt(), fgSecondaryColor = 0xFF6B4412.toInt(), fgShadow = 52), darkCardStage = false),
    GlassLookPreset("plate_cloud_silicone", "云朵软胶", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CLOUD_SILICONE, glassTone(IconTone.FG_DEBOSSED, fgTint = 48, fgShadow = 38, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 44), darkCardStage = false),
    GlassLookPreset("plate_cloud_tinted", "云朵随色", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CLOUD_TINTED, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 30, fgShadow = 38), darkCardStage = true),
    GlassLookPreset("plate_vintage_ticket", "复古票根", GlassLookCategory.SHAPED, IconBackdrop.PLATE_VINTAGE_TICKET, glassTone(IconTone.FG_ORIGINAL, fgShadow = 38, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 48), darkCardStage = false),
    GlassLookPreset("plate_camera_lens", "莱卡镜头", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CAMERA_LENS, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 32, fgGlow = 28, fgShadow = 60), darkCardStage = true),
    GlassLookPreset("plate_camera_silver", "镜头银标", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CAMERA_SILVER, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE2EAF5.toInt(), fgSecondaryColor = 0xFF6E7B91.toInt(), fgShadow = 62), darkCardStage = true),
    GlassLookPreset("plate_biscuit_cocoa", "黄油曲奇", GlassLookCategory.SHAPED, IconBackdrop.PLATE_BISCUIT_COCOA, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFF8C5030.toInt(), fgSecondaryColor = 0xFF240E05.toInt(), fgShadow = 46), darkCardStage = false),
    GlassLookPreset("plate_biscuit_icing", "糖霜曲奇", GlassLookCategory.SHAPED, IconBackdrop.PLATE_BISCUIT_ICING, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 98, fgEmboss = 44, fgShadow = 68), darkCardStage = false),
    GlassLookPreset("plate_cat_ear_pink", "猫耳甜粉", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CAT_EAR_PINK, glassTone(IconTone.FG_ORIGINAL, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 30), darkCardStage = false),
    GlassLookPreset("plate_cat_ear_tinted", "猫耳随色", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CAT_EAR_TINTED, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 98, fgEmboss = 36, fgShadow = 58), darkCardStage = true),
    // 喜庆 (6 - 中国红高定特调)
    GlassLookPreset("plate_cinnabar_gold", "朱漆鎏金", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_CINNABAR_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF7DF9A.toInt(), fgSecondaryColor = 0xFF94631D.toInt(), fgShadow = 66), darkCardStage = true),
    GlassLookPreset("plate_cinnabar_ivory", "朱漆玉白", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_CINNABAR_IVORY, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 36, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_brocade_gold", "红锦绣金", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_BROCADE_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 54, fgCustomColor = 0xFFF5D88B.toInt(), fgSecondaryColor = 0xFF8E5B1A.toInt(), fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_agate_gold", "红玛瑙金", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_AGATE_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFBE8A6.toInt(), fgSecondaryColor = 0xFF9A661C.toInt(), fgShadow = 54), darkCardStage = true),
    GlassLookPreset("plate_xuan_gold", "洒金金印", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_XUAN_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFCE9A8.toInt(), fgSecondaryColor = 0xFF9A681D.toInt(), fgShadow = 48), darkCardStage = true),
    GlassLookPreset("plate_xuan_papercut", "红宣剪纸", GlassLookCategory.FESTIVE, IconBackdrop.PLATE_XUAN_PAPERCUT, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 98, fgEmboss = 18, fgShadow = 36), darkCardStage = true),
    // 玉瓷 (10 - 螺钿、青花、玉石与珠宝特调)
    GlassLookPreset("plate_mop_silver", "螺钿银光", GlassLookCategory.JEWEL, IconBackdrop.PLATE_MOTHER_OF_PEARL_SILVER, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE2EAF5.toInt(), fgSecondaryColor = 0xFF6E7B91.toInt(), fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_mop_neon", "螺钿霓虹", GlassLookCategory.JEWEL, IconBackdrop.PLATE_MOTHER_OF_PEARL_NEON, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 38, fgGlow = 68, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_porcelain_blue", "青花瓷韵", GlassLookCategory.JEWEL, IconBackdrop.PLATE_PORCELAIN_BLUE, glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 74, fgCustomColor = 0xFF1E40AF.toInt(), fgEmboss = 26, fgShadow = 32), darkCardStage = false),
    GlassLookPreset("plate_porcelain_color", "青花原彩", GlassLookCategory.JEWEL, IconBackdrop.PLATE_PORCELAIN_COLOR, glassTone(IconTone.FG_ORIGINAL, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 38), darkCardStage = false),
    GlassLookPreset("plate_jade_white", "冰种白玉", GlassLookCategory.JEWEL, IconBackdrop.PLATE_JADE_WHITE, glassTone(IconTone.FG_TINTED_GLASS, fgOpacity = 92, fgShadow = 22, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 28), darkCardStage = false),
    GlassLookPreset("plate_jade_gold", "白玉鎏金", GlassLookCategory.JEWEL, IconBackdrop.PLATE_JADE_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFE0BC6B.toInt(), fgSecondaryColor = 0xFF7A4F16.toInt(), fgShadow = 54), darkCardStage = false),
    GlassLookPreset("plate_emerald_gold", "帝王翡翠", GlassLookCategory.JEWEL, IconBackdrop.PLATE_EMERALD_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFF7DF9A.toInt(), fgSecondaryColor = 0xFF8E5F1B.toInt(), fgShadow = 56), darkCardStage = true),
    GlassLookPreset("plate_lapis_gold", "青金星辉", GlassLookCategory.JEWEL, IconBackdrop.PLATE_LAPIS_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFAE49C.toInt(), fgSecondaryColor = 0xFF96651A.toInt(), fgShadow = 60), darkCardStage = true),
    GlassLookPreset("plate_lapis_frost", "霜边青金", GlassLookCategory.JEWEL, IconBackdrop.PLATE_LAPIS_FROST, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFAE49C.toInt(), fgSecondaryColor = 0xFF96651A.toInt(), fgShadow = 60), darkCardStage = true),
    GlassLookPreset("plate_mop_gold_flakes", "金箔黑漆", GlassLookCategory.JEWEL, IconBackdrop.PLATE_MOP_GOLD_FLAKES, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE2EAF5.toInt(), fgSecondaryColor = 0xFF6E7B91.toInt(), fgShadow = 62), darkCardStage = true),
    GlassLookPreset("plate_rose_quartz_gold", "粉晶玫金", GlassLookCategory.JEWEL, IconBackdrop.PLATE_ROSE_QUARTZ_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 62, fgCustomColor = 0xFFB86F6E.toInt(), fgSecondaryColor = 0xFF4D1E22.toInt(), fgShadow = 60), darkCardStage = false),
    GlassLookPreset("plate_rose_quartz_color", "粉晶甜彩", GlassLookCategory.JEWEL, IconBackdrop.PLATE_ROSE_QUARTZ_COLOR, glassTone(IconTone.FG_ORIGINAL, fgShadow = 46, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 34), darkCardStage = false),
    // 材质 (14 - AI 实拍触感底板)
    GlassLookPreset("plate_wool_felt", "羊毛毡贴布", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_WOOL_FELT, glassTone(IconTone.FG_DEBOSSED, fgTint = 56, fgShadow = 28, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 56), darkCardStage = false),
    GlassLookPreset("plate_wool_tinted", "毛绒随色", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_WOOL_TINTED, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 28, fgShadow = 34), darkCardStage = true),
    GlassLookPreset("plate_resin_flower", "干花滴胶", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_RESIN_FLOWER, glassTone(IconTone.FG_ORIGINAL, fgShadow = 28, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 45), darkCardStage = false),
    GlassLookPreset("plate_stoneware", "釉下软陶", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_STONEWARE, glassTone(IconTone.FG_DEBOSSED, fgTint = 58, fgShadow = 26, colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 58), darkCardStage = false),
    GlassLookPreset("plate_leather_gold", "真皮烫金", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_LEATHER_GOLD, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFF8C6122.toInt(), fgShadow = 68), darkCardStage = true),
    GlassLookPreset("plate_leather_emboss", "真皮压印", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_LEATHER_EMBOSS, glassTone(IconTone.FG_DEBOSSED, fgTint = 62, fgShadow = 62, colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 52), darkCardStage = true),
    GlassLookPreset("plate_carbon_titanium", "锻碳冷钛", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CARBON_TITANIUM, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFE4ECF5.toInt(), fgSecondaryColor = 0xFF525D70.toInt(), fgGlow = 22, fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_carbon_neon", "锻碳霓虹", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CARBON_NEON, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 38, fgGlow = 62, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_carbon_raindrops", "雨滴锻碳", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CARBON_RAINDROPS, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 34, fgGlow = 48, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_carbon_holo", "幻彩黑曜", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CARBON_HOLO, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF4F8FD.toInt(), fgSecondaryColor = 0xFF606D82.toInt(), fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_vinyl_record", "复古黑胶", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_VINYL_RECORD, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 26, fgGlow = 30, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_walnut_brass", "胡桃镶铜", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_WALNUT_BRASS, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFEBC982.toInt(), fgSecondaryColor = 0xFF7A501E.toInt(), fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_denim_white", "丹宁白绣", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_DENIM_WHITE, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 30, fgShadow = 52), darkCardStage = true),
    GlassLookPreset("plate_denim_color", "丹宁原彩", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_DENIM_COLOR, glassTone(IconTone.FG_DEBOSSED, fgTint = 48, fgShadow = 50, colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 40), darkCardStage = true),
    GlassLookPreset("plate_frosted_ice", "冰晶霜雕", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_FROSTED_ICE, glassTone(IconTone.FG_ORIGINAL, fgShadow = 48, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 34), darkCardStage = false),
    GlassLookPreset("plate_hammered_copper", "锤纹古铜", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_HAMMERED_COPPER, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 56, fgCustomColor = 0xFFFCE6B2.toInt(), fgSecondaryColor = 0xFF8B5720.toInt(), fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_terrazzo", "意式水磨", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_TERRAZZO, glassTone(IconTone.FG_DEBOSSED, fgTint = 38, fgShadow = 42, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 36), darkCardStage = false),
    GlassLookPreset("plate_bamboo_weave", "和风竹编", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_BAMBOO_WEAVE, glassTone(IconTone.FG_MONO_CUSTOM, fgTint = 74, fgCustomColor = 0xFF2A231E.toInt(), fgEmboss = 22, fgShadow = 32), darkCardStage = false),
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
    GlassLookPreset("plate_pcb_cyber", "拆机赛博", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_PCB_CYBER, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 36, fgGlow = 58, fgShadow = 58), darkCardStage = true),
    GlassLookPreset("plate_pcb_titanium", "拆机冷钛", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_PCB_TITANIUM, glassTone(IconTone.FG_METAL_RELIEF, fgTint = 58, fgCustomColor = 0xFFF4F8FD.toInt(), fgSecondaryColor = 0xFF606D82.toInt(), fgGlow = 18, fgShadow = 64), darkCardStage = true),
    GlassLookPreset("plate_anodized_alu", "精工铝牌", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_ANODIZED_ALU, glassTone(IconTone.FG_DEBOSSED, fgTint = 34, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 24), darkCardStage = false),
    GlassLookPreset("plate_brick_tinted", "积木随色", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_BRICK_TINTED, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 98, fgEmboss = 38, fgShadow = 60), darkCardStage = true),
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
    // 第 4 批跨包复用 (12)
    GlassLookPreset("plate_blueprint_grid", "工程蓝图", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_BLUEPRINT_GRID, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 26, fgGlow = 24, fgShadow = 44), darkCardStage = true),
    GlassLookPreset("plate_neon_brick", "霓虹暗砖", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_NEON_BRICK, glassTone(IconTone.FG_ORIGINAL, fgEmboss = 36, fgGlow = 60, fgShadow = 56), darkCardStage = true),
    GlassLookPreset("plate_chalk_slate", "复古黑板", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CHALK_SLATE, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgEmboss = 20, fgShadow = 40), darkCardStage = true),
    GlassLookPreset("plate_oscilloscope_crt", "示波器屏", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_OSCILLOSCOPE_CRT, glassTone(IconTone.FG_PHOSPHOR, fgTint = 48, fgGlow = 44, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("plate_grid_notebook", "手账方格", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_GRID_NOTEBOOK, glassTone(IconTone.FG_ORIGINAL, fgShadow = 34, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 28), darkCardStage = false),
    GlassLookPreset("plate_cork_board", "软木公告", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CORK_BOARD, glassTone(IconTone.FG_ORIGINAL, fgShadow = 40), darkCardStage = false),
    GlassLookPreset("plate_kraft_journal", "牛皮手账", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_KRAFT_JOURNAL, glassTone(IconTone.FG_ORIGINAL, fgShadow = 38, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 42), darkCardStage = false),
    GlassLookPreset("plate_suitcase_ribbed", "铝箱凹凸", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_SUITCASE_RIBBED, glassTone(IconTone.FG_DEBOSSED, fgTint = 34, fgShadow = 44, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 24), darkCardStage = false),
    GlassLookPreset("plate_floppy_disk", "3.5寸软盘", GlassLookCategory.SHAPED, IconBackdrop.PLATE_FLOPPY_DISK, glassTone(IconTone.FG_ORIGINAL, fgShadow = 34), darkCardStage = false),
    GlassLookPreset("plate_mac_bezel", "1984机壳", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_MAC_BEZEL, glassTone(IconTone.FG_MONO_CHARCOAL, fgEmboss = 22, fgShadow = 32), darkCardStage = false),
    GlassLookPreset("plate_tractor_paper", "打孔连纸", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_TRACTOR_PAPER, glassTone(IconTone.FG_ORIGINAL, fgShadow = 30, colorHarmony = IconTone.HARMONY_FILM, colorHarmonyStrength = 36), darkCardStage = false),
    GlassLookPreset("plate_classic_window", "经典窗口", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CLASSIC_WINDOW, glassTone(IconTone.FG_MONO_CHARCOAL, fgEmboss = 20, fgShadow = 26), darkCardStage = false),
)

internal val LINE_LOOK_PRESETS = listOf(
    // 无底 (7)
    GlassLookPreset("line_neon_bare", "霓虹原彩", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 50, fgEmboss = 55, fgGlow = 68, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("line_thin_bare", "极细彩线", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 26, fgEmboss = 20, fgGlow = 46, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("line_tube_bare", "加粗灯管", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 78, fgEmboss = 82, fgGlow = 82, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("line_cyber_flow", "赛博流光", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 54, fgEmboss = 60, fgGlow = 74, fgShadow = 0, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 82), darkCardStage = true),
    GlassLookPreset("line_autumn_tube", "暖秋灯管", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 58, fgEmboss = 66, fgGlow = 68, fgShadow = 0, colorHarmony = IconTone.HARMONY_WARM_AUTUMN, colorHarmonyStrength = 78), darkCardStage = true),
    GlassLookPreset("line_white_bare", "无底纯白", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_MONO_WHITE, fgGlow = 18, fgShadow = 18), darkCardStage = true),
    GlassLookPreset("line_cyan_bare", "赛博青线", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 52, fgCustomColor = 0xFF22D3EE.toInt(), fgSecondaryColor = 0xFF22D3EE.toInt(), fgEmboss = 56, fgGlow = 68, fgShadow = 0, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_pink_cyan", "粉青灯管", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgCustomColor = 0xFF22D3EE.toInt(), fgSecondaryColor = 0xFFF472B6.toInt(), fgEmboss = 60, fgGlow = 74, fgShadow = 0, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_sunset_neon", "日落霓虹", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_LINE_NEON, fgTint = 58, fgCustomColor = 0xFFFACC15.toInt(), fgSecondaryColor = 0xFFF43F5E.toInt(), fgEmboss = 62, fgGlow = 76, fgShadow = 0, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    // 暗夜 (9)
    GlassLookPreset("line_obsidian_neon", "黑曜霓虹", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 52, fgEmboss = 60, fgGlow = 72, fgShadow = 24), darkCardStage = true),
    GlassLookPreset("line_obsidian_tube", "暗夜灯管", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 72, fgEmboss = 84, fgGlow = 80, fgShadow = 28), darkCardStage = true),
    GlassLookPreset("line_aurora_tube", "极光灯管", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 58, fgEmboss = 68, fgGlow = 76, fgShadow = 24, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 85), darkCardStage = true),
    GlassLookPreset("line_night_aurora", "暗夜极光", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 58, fgCustomColor = 0xFF34D399.toInt(), fgSecondaryColor = 0xFF6366F1.toInt(), fgEmboss = 62, fgGlow = 72, fgShadow = 24, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_violet_bolt", "紫电灯管", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgCustomColor = 0xFFA855F7.toInt(), fgSecondaryColor = 0xFF38BDF8.toInt(), fgEmboss = 64, fgGlow = 74, fgShadow = 24, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_obsidian_white", "黑曜白线", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgShadow = 32), darkCardStage = true),
    GlassLookPreset("line_obsidian_gold", "黑曜鎏金", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_GOLD, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgCustomColor = 0xFFE9C46A.toInt(), fgSecondaryColor = 0xFFE9C46A.toInt(), fgEmboss = 52, fgGlow = 42, fgShadow = 32, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_carbon_neon", "碳纤霓虹", GlassLookCategory.DARK, IconBackdrop.CARBON_DARK, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgEmboss = 50, fgGlow = 66, fgShadow = 28), darkCardStage = true),
    GlassLookPreset("line_neon_frame", "霓虹细框", GlassLookCategory.DARK, IconBackdrop.NEON_FRAME, glassTone(IconTone.FG_LINE_NEON, fgTint = 50, fgEmboss = 58, fgGlow = 64, fgShadow = 22), darkCardStage = true),
    // 通透 (5)
    GlassLookPreset("line_smoke_neon", "烟熏彩线", GlassLookCategory.GLASS, IconBackdrop.SMOKE_GLASS, glassTone(IconTone.FG_LINE_NEON, fgTint = 54, fgEmboss = 52, fgGlow = 62, fgShadow = 26), darkCardStage = true),
    GlassLookPreset("line_hyper_white", "冰蓝液玻", GlassLookCategory.GLASS, IconBackdrop.HYPER_GLASS, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 40), darkCardStage = true),
    GlassLookPreset("line_tinted_brand", "微染品牌玻", GlassLookCategory.GLASS, IconBackdrop.TINTED_BRAND_GLASS, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 42), darkCardStage = true),
    GlassLookPreset("line_aurora", "极光琉璃", GlassLookCategory.GLASS, IconBackdrop.AURORA_GLASS, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 38), darkCardStage = true),
    GlassLookPreset("line_frost_charcoal", "乳霜深炭", GlassLookCategory.GLASS, IconBackdrop.FROST_GLASS, glassTone(IconTone.FG_MONO_CHARCOAL, fgShadow = 16), darkCardStage = false),
    // 纯彩 (5)
    GlassLookPreset("line_vivid_white", "全彩白线", GlassLookCategory.SOLID, IconBackdrop.VIVID_BRAND, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 18), darkCardStage = false),
    GlassLookPreset("line_ceramic_color", "陶瓷彩线", GlassLookCategory.SOLID, IconBackdrop.CERAMIC_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgEmboss = 0, fgGlow = 0, fgShadow = 16), darkCardStage = false),
    GlassLookPreset("line_morandi_soft", "莫兰迪柔线", GlassLookCategory.SOLID, IconBackdrop.CERAMIC_SQUIRCLE, glassTone(IconTone.FG_LINE_NEON, fgTint = 54, fgEmboss = 0, fgGlow = 0, fgShadow = 14, colorHarmony = IconTone.HARMONY_MORANDI, colorHarmonyStrength = 72), darkCardStage = false),
    GlassLookPreset("line_monet_blue", "莫奈雾蓝", GlassLookCategory.SOLID, IconBackdrop.MONET_PLATE, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 24), darkCardStage = false),
    GlassLookPreset("line_sage", "鼠尾草瓷", GlassLookCategory.SOLID, IconBackdrop.SAGE_PLATE, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 24), darkCardStage = false),
    // 器物 (4)
    GlassLookPreset("line_keycap_neon", "暗黑键帽", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_DARK, glassTone(IconTone.FG_LINE_NEON, fgTint = 54, fgEmboss = 48, fgGlow = 54, fgShadow = 30), darkCardStage = true),
    GlassLookPreset("line_crt_neon", "荧光机匣", GlassLookCategory.HARDWARE, IconBackdrop.CRT_DISPLAY, glassTone(IconTone.FG_LINE_NEON, fgTint = 52, fgEmboss = 58, fgGlow = 64, fgShadow = 0), darkCardStage = true),
    GlassLookPreset("line_pcb_neon", "拆机霓虹", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_PCB_CYBER, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgEmboss = 62, fgGlow = 72, fgShadow = 34), darkCardStage = true),
    GlassLookPreset("line_bezel_gold", "精工黑金", GlassLookCategory.HARDWARE, IconBackdrop.BEZEL_GOLD, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgCustomColor = 0xFFF4D88C.toInt(), fgSecondaryColor = 0xFFF4D88C.toInt(), fgEmboss = 50, fgGlow = 36, fgShadow = 36, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    // 材质 (2)
    GlassLookPreset("line_carbon_plate", "锻碳冷钛", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CARBON_TITANIUM, glassTone(IconTone.FG_LINE_NEON, fgTint = 50, fgEmboss = 42, fgGlow = 52, fgShadow = 32), darkCardStage = true),
    GlassLookPreset("line_walnut_white", "胡桃白线", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_WALNUT_BRASS, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 42), darkCardStage = true),
    // 异形 (2)
    GlassLookPreset("line_cloud_white", "云朵白线", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CLOUD_TINTED, glassTone(IconTone.FG_MONO_WHITE, fgShadow = 28), darkCardStage = true),
    GlassLookPreset("line_wax_gold", "火漆金印", GlassLookCategory.SHAPED, IconBackdrop.PLATE_WAX_SEAL_GOLD, glassTone(IconTone.FG_LINE_NEON, fgTint = 56, fgCustomColor = 0xFFF5DA8D.toInt(), fgSecondaryColor = 0xFFF5DA8D.toInt(), fgEmboss = 48, fgGlow = 26, fgShadow = 40, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    // 专属背板第 4 批 (4)
    GlassLookPreset("line_blueprint", "工程蓝图", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_BLUEPRINT_GRID, glassTone(IconTone.FG_LINE_NEON, fgTint = 48, fgCustomColor = 0xFFDDF4FF.toInt(), fgSecondaryColor = 0xFF38BDF8.toInt(), fgEmboss = 46, fgGlow = 44, fgShadow = 22, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("line_neon_brick", "霓虹暗砖", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_NEON_BRICK, glassTone(IconTone.FG_LINE_NEON, fgTint = 60, fgEmboss = 76, fgGlow = 84, fgShadow = 26), darkCardStage = true),
    GlassLookPreset("line_chalk_slate", "复古黑板", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CHALK_SLATE, glassTone(IconTone.FG_MONO_WHITE, fgOpacity = 96, fgGlow = 12, fgShadow = 22), darkCardStage = true),
    GlassLookPreset("line_oscilloscope", "示波器屏", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_OSCILLOSCOPE_CRT, glassTone(IconTone.FG_LINE_NEON, fgTint = 46, fgCustomColor = 0xFF34F5A8.toInt(), fgSecondaryColor = 0xFF10B981.toInt(), fgEmboss = 64, fgGlow = 76, fgShadow = 16, colorHarmony = IconTone.HARMONY_WALLPAPER, colorHarmonyStrength = 100), darkCardStage = true),
)

internal val STICKER_LOOK_PRESETS = listOf(
    // 无底 (12)
    GlassLookPreset("stk_orig_bare", "原版白边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_ORIGINAL), darkCardStage = false),
    GlassLookPreset("stk_holo_bare", "幻彩镭射", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF7DD3FC.toInt(), fgSecondaryColor = 0xFFFF7CE5.toInt(), fgTint = 100, fgEmboss = 72, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 100), darkCardStage = true),
    GlassLookPreset("stk_obsidian_bare", "暗夜黑边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF141820.toInt(), fgSecondaryColor = 0xFF141820.toInt(), fgTint = 100, fgEmboss = 24), darkCardStage = true),
    GlassLookPreset("stk_gold_bare", "鎏金烫边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFCE6A2.toInt(), fgSecondaryColor = 0xFFB67E26.toInt(), fgTint = 100, fgEmboss = 64), darkCardStage = true),
    GlassLookPreset("stk_rose_bare", "玫瑰金边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFAD6CB.toInt(), fgSecondaryColor = 0xFFB46A5D.toInt(), fgTint = 100, fgEmboss = 58), darkCardStage = false),
    GlassLookPreset("stk_cyan_bare", "赛博电光边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF22D3EE.toInt(), fgSecondaryColor = 0xFF3B82F6.toInt(), fgTint = 100, fgEmboss = 44, fgGlow = 54), darkCardStage = true),
    GlassLookPreset("stk_pink_bare", "樱花糖果边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFF472B6.toInt(), fgSecondaryColor = 0xFFA855F7.toInt(), fgTint = 100, fgEmboss = 44, fgGlow = 52), darkCardStage = true),
    GlassLookPreset("stk_jelly_bare", "冰晶半透边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFD8EEFF.toInt(), fgSecondaryColor = 0xFFE9D5FF.toInt(), fgTint = 46, fgEmboss = 48), darkCardStage = true),
    GlassLookPreset("stk_kraft_bare", "复古牛皮边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFDFC8A2.toInt(), fgSecondaryColor = 0xFFC9AC7E.toInt(), fgTint = 100, fgEmboss = 12), darkCardStage = false),
    GlassLookPreset("stk_cream_bare", "奶油复古贴", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFAF3E3.toInt(), fgSecondaryColor = 0xFFFAF3E3.toInt(), fgTint = 100, fgEmboss = 14), darkCardStage = false),
    GlassLookPreset("stk_mint_bare", "薄荷糖边", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFA7F3D0.toInt(), fgSecondaryColor = 0xFF6EE7B7.toInt(), fgTint = 100, fgEmboss = 20), darkCardStage = false),
    GlassLookPreset("stk_peel_bare", "去白边裸贴", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFFFFFFFF.toInt(), fgSecondaryColor = 0xFFFFFFFF.toInt(), fgTint = 0, fgEmboss = 18), darkCardStage = false),
    // 材质 / 器物 / 异形 (10)
    GlassLookPreset("sticker_grid_notebook", "手账方格", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_GRID_NOTEBOOK.copy(iconScale = 68), glassTone(IconTone.FG_ORIGINAL, fgShadow = 32), darkCardStage = false),
    GlassLookPreset("sticker_cork_board", "软木公告", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CORK_BOARD.copy(iconScale = 66), glassTone(IconTone.FG_ORIGINAL, fgShadow = 40), darkCardStage = false),
    GlassLookPreset("sticker_kraft_journal", "牛皮手账", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_KRAFT_JOURNAL.copy(iconScale = 66), glassTone(IconTone.FG_ORIGINAL, fgShadow = 36), darkCardStage = false),
    GlassLookPreset("sticker_suitcase_travel", "铝箱旅行贴", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_SUITCASE_RIBBED.copy(iconScale = 66), glassTone(IconTone.FG_ORIGINAL, fgShadow = 42), darkCardStage = false),
    GlassLookPreset("sticker_suitcase_holo", "镭射铝箱贴", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_SUITCASE_RIBBED.copy(iconScale = 66), glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF7DD3FC.toInt(), fgSecondaryColor = 0xFFFF7CE5.toInt(), fgTint = 100, fgEmboss = 78, fgShadow = 42, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 100), darkCardStage = false),
    GlassLookPreset("sticker_chalk_board", "黑板贴纸", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_CHALK_SLATE.copy(iconScale = 66), glassTone(IconTone.FG_ORIGINAL, fgShadow = 38), darkCardStage = true),
    GlassLookPreset("sticker_wool_felt", "羊毛毡贴", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_WOOL_FELT.copy(iconScale = 68), glassTone(IconTone.FG_ORIGINAL, fgShadow = 34), darkCardStage = false),
    GlassLookPreset("sticker_polaroid", "拍立得贴纸", GlassLookCategory.CRAFT, IconBackdrop.POLAROID_FRAME.copy(iconScale = 66), glassTone(IconTone.FG_ORIGINAL, fgShadow = 28), darkCardStage = false),
    GlassLookPreset("sticker_vintage_ticket", "票根贴纸", GlassLookCategory.SHAPED, IconBackdrop.PLATE_VINTAGE_TICKET.copy(iconScale = 58), glassTone(IconTone.FG_ORIGINAL, fgShadow = 26), darkCardStage = false),
    GlassLookPreset("sticker_obsidian_holo", "黑曜镭射贴", GlassLookCategory.DARK, IconBackdrop.OBSIDIAN_SQUIRCLE.copy(iconScale = 70), glassTone(IconTone.FG_STICKER_BORDER, fgCustomColor = 0xFF7DD3FC.toInt(), fgSecondaryColor = 0xFFFF7CE5.toInt(), fgTint = 100, fgEmboss = 84, fgGlow = 32, fgShadow = 38, colorHarmony = IconTone.HARMONY_CYBER_COOL, colorHarmonyStrength = 100), darkCardStage = true),
)

internal val MAC84_LOOK_PRESETS = listOf(
    // 无底 (12)
    GlassLookPreset("mac_orig_bare", "原版像素", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_ORIGINAL), darkCardStage = false),
    GlassLookPreset("mac_cream_bare", "经典米白", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFF4EFE6.toInt(), fgTint = 0, fgEmboss = 28), darkCardStage = false),
    GlassLookPreset("mac_dark_bare", "反白暗夜", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFE8EEF5.toInt(), fgSecondaryColor = 0xFF141820.toInt(), fgTint = 0, fgEmboss = 38), darkCardStage = true),
    GlassLookPreset("mac_green_bare", "绿磷终端", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4ADE80.toInt(), fgSecondaryColor = 0xFF0B1A10.toInt(), fgTint = 56, fgEmboss = 52, fgGlow = 42), darkCardStage = true),
    GlassLookPreset("mac_amber_bare", "琥珀终端", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFFFB020.toInt(), fgSecondaryColor = 0xFF18120B.toInt(), fgTint = 56, fgEmboss = 50, fgGlow = 38), darkCardStage = true),
    GlassLookPreset("mac_gameboy_bare", "掌机绿屏", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF0F380F.toInt(), fgSecondaryColor = 0xFF9BBC0F.toInt(), fgTint = 32, fgEmboss = 55), darkCardStage = false),
    GlassLookPreset("mac_bp_bare", "蓝图制图", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFE0F2FE.toInt(), fgSecondaryColor = 0xFF0F2E5C.toInt(), fgTint = 0, fgEmboss = 46), darkCardStage = true),
    GlassLookPreset("mac_sakura_bare", "樱花像素", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4A1942.toInt(), fgSecondaryColor = 0xFFFDE8F1.toInt(), fgTint = 0, fgEmboss = 24), darkCardStage = false),
    GlassLookPreset("mac_ink_bare", "墨水宣纸", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1F2937.toInt(), fgSecondaryColor = 0xFFF3ECDC.toInt(), fgTint = 0, fgEmboss = 18), darkCardStage = false),
    GlassLookPreset("mac_ice_bare", "冰蓝电子", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF102A43.toInt(), fgSecondaryColor = 0xFFD9F2FF.toInt(), fgTint = 24, fgEmboss = 38), darkCardStage = false),
    GlassLookPreset("mac_cyber_bare", "赛博紫屏", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFF472B6.toInt(), fgSecondaryColor = 0xFF13112B.toInt(), fgTint = 48, fgEmboss = 48, fgGlow = 48), darkCardStage = true),
    GlassLookPreset("mac_sepia_bare", "牛皮纸印", GlassLookCategory.FRAMELESS, IconBackdrop.NONE, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF4B3621.toInt(), fgSecondaryColor = 0xFFEFE6D5.toInt(), fgTint = 0, fgEmboss = 16), darkCardStage = false),
    // 专属硬件 / 材质 / 异形 (8)
    GlassLookPreset("mac84_floppy_disk", "3.5寸软盘", GlassLookCategory.SHAPED, IconBackdrop.PLATE_FLOPPY_DISK, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1C2330.toInt(), fgSecondaryColor = 0xFFF4F0E6.toInt(), fgTint = 0, fgEmboss = 24), darkCardStage = false),
    GlassLookPreset("mac84_mac_bezel", "1984机壳", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_MAC_BEZEL, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1A1A1A.toInt(), fgSecondaryColor = 0xFFE8E5DC.toInt(), fgTint = 0, fgEmboss = 28), darkCardStage = false),
    GlassLookPreset("mac84_tractor_paper", "打孔连纸", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_TRACTOR_PAPER, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF1D2C24.toInt(), fgSecondaryColor = 0xFFEFF4EC.toInt(), fgTint = 14, fgEmboss = 24), darkCardStage = false),
    GlassLookPreset("mac84_classic_window", "经典窗口", GlassLookCategory.SHAPED, IconBackdrop.PLATE_CLASSIC_WINDOW, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF141414.toInt(), fgSecondaryColor = 0xFFF4F2EC.toInt(), fgTint = 0, fgEmboss = 26), darkCardStage = false),
    GlassLookPreset("mac84_oscilloscope", "绿磷示波器", GlassLookCategory.HARDWARE, IconBackdrop.PLATE_OSCILLOSCOPE_CRT, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFF39FF88.toInt(), fgSecondaryColor = 0xFF0A1A12.toInt(), fgTint = 48, fgEmboss = 36, fgGlow = 36), darkCardStage = true),
    GlassLookPreset("mac84_blueprint", "蓝图像素", GlassLookCategory.MATERIAL, IconBackdrop.PLATE_BLUEPRINT_GRID, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFF2F8FF.toInt(), fgSecondaryColor = 0xFF133464.toInt(), fgTint = 18, fgEmboss = 30), darkCardStage = true),
    GlassLookPreset("mac84_crt_amber", "琥珀机匣", GlassLookCategory.HARDWARE, IconBackdrop.CRT_DISPLAY.copy(plateVariant = 2), glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFFFB536.toInt(), fgSecondaryColor = 0xFF1E1306.toInt(), fgTint = 52, fgEmboss = 32, fgGlow = 32), darkCardStage = true),
    GlassLookPreset("mac84_keycap_dark", "暗夜键帽", GlassLookCategory.HARDWARE, IconBackdrop.KEYCAP_DARK, glassTone(IconTone.FG_DUOTONE_REMAP, fgCustomColor = 0xFFE8EEF5.toInt(), fgSecondaryColor = 0xFF171A21.toInt(), fgTint = 0, fgEmboss = 36), darkCardStage = true),
)

internal fun activeBackdropPresets(): List<GlassLookPreset> = when (Product.STYLE) {
    "line" -> LINE_LOOK_PRESETS
    "sticker" -> STICKER_LOOK_PRESETS
    "mac84" -> MAC84_LOOK_PRESETS
    else -> GLASS_LOOK_PRESETS
}

/** Contrast-checked procedural remix generator for backdrop-enabled packs (`line` / `sticker` / `mac84` / `glass`). */
internal fun remixBackdropStyle(curBackdrop: IconBackdrop, curTone: IconTone): Pair<IconBackdrop, IconTone> {
    if ("line" == Product.STYLE) {
        val plates = listOf(
            IconBackdrop.NONE,
            IconBackdrop.OBSIDIAN_SQUIRCLE,
            IconBackdrop.CARBON_DARK,
            IconBackdrop.SMOKE_GLASS,
            IconBackdrop.NEON_FRAME,
            IconBackdrop.KEYCAP_DARK,
            IconBackdrop.PLATE_PCB_CYBER,
            IconBackdrop.PLATE_BLUEPRINT_GRID,
            IconBackdrop.PLATE_NEON_BRICK,
            IconBackdrop.PLATE_CHALK_SLATE,
            IconBackdrop.PLATE_OSCILLOSCOPE_CRT,
        )
        val plate = plates[Random.nextInt(plates.size)].copy(official = curBackdrop.official, local = curBackdrop.local)
        val useDual = Random.nextBoolean()
        val weight = 36 + Random.nextInt(44)
        val emboss = 35 + Random.nextInt(50)
        val glow = 48 + Random.nextInt(38)
        val shadow = if (plate.hasPlate()) 24 else 0
        val nextTone = if (useDual) {
            val pal = DUOTONE_PALETTES[Random.nextInt(DUOTONE_PALETTES.size)]
            curTone.copy(
                fgStyle = IconTone.FG_LINE_NEON,
                fgCustomColor = pal.startColor,
                fgSecondaryColor = pal.endColor,
                fgTint = weight,
                fgEmboss = emboss,
                fgGlow = glow,
                fgShadow = shadow,
                fgLightAngle = listOf(0, 45, 135, 225, 315)[Random.nextInt(5)],
                colorHarmony = IconTone.HARMONY_WALLPAPER,
                colorHarmonyStrength = 100,
            )
        } else {
            val harmonies = listOf(
                IconTone.HARMONY_NONE,
                IconTone.HARMONY_CYBER_COOL,
                IconTone.HARMONY_WARM_AUTUMN,
                IconTone.HARMONY_FILM,
            )
            val h = harmonies[Random.nextInt(harmonies.size)]
            curTone.copy(
                fgStyle = IconTone.FG_LINE_NEON,
                fgTint = weight,
                fgEmboss = emboss,
                fgGlow = glow,
                fgShadow = shadow,
                colorHarmony = h,
                colorHarmonyStrength = if (h == IconTone.HARMONY_NONE) 0 else 65 + Random.nextInt(28),
            )
        }
        return plate to nextTone
    }
    if ("sticker" == Product.STYLE) {
        val plates = listOf(
            IconBackdrop.NONE,
            IconBackdrop.PLATE_GRID_NOTEBOOK.copy(iconScale = 68),
            IconBackdrop.PLATE_CORK_BOARD.copy(iconScale = 66),
            IconBackdrop.PLATE_KRAFT_JOURNAL.copy(iconScale = 66),
            IconBackdrop.PLATE_SUITCASE_RIBBED.copy(iconScale = 66),
            IconBackdrop.PLATE_CHALK_SLATE.copy(iconScale = 66),
            IconBackdrop.PLATE_VINTAGE_TICKET.copy(iconScale = 58),
            IconBackdrop.PLATE_WOOL_FELT.copy(iconScale = 68),
            IconBackdrop.OBSIDIAN_SQUIRCLE.copy(iconScale = 70),
        )
        val plate = plates[Random.nextInt(plates.size)].copy(official = curBackdrop.official, local = curBackdrop.local)
        val holo = Random.nextInt(3) == 0
        val useBorder = holo || Random.nextBoolean()
        val darkPlate = plate.hasPlate() && (plate.isDarkImagePlate() || plate.style == IconBackdrop.STYLE_DARK)
        val nextTone = if (useBorder) {
            val pal = STICKER_PALETTES[Random.nextInt(STICKER_PALETTES.size)]
            curTone.copy(
                fgStyle = IconTone.FG_STICKER_BORDER,
                fgCustomColor = if (holo) 0xFF7DD3FC.toInt() else pal.startColor,
                fgSecondaryColor = if (holo) 0xFFFF7CE5.toInt() else pal.endColor,
                fgTint = if (!holo && Random.nextInt(5) == 0) 48 + Random.nextInt(28) else 100,
                fgEmboss = if (holo) 72 + Random.nextInt(16) else 18 + Random.nextInt(48),
                fgGlow = if (holo && darkPlate) 28 + Random.nextInt(24) else 0,
                fgShadow = if (plate.hasPlate()) 36 else 0,
                colorHarmony = if (holo) IconTone.HARMONY_CYBER_COOL else IconTone.HARMONY_NONE,
                colorHarmonyStrength = if (holo) 100 else 0,
            )
        } else {
            curTone.copy(
                fgStyle = IconTone.FG_ORIGINAL,
                fgGlow = 0,
                fgShadow = if (plate.hasPlate()) 34 else 0,
                colorHarmony = IconTone.HARMONY_NONE,
                colorHarmonyStrength = 0,
            )
        }
        return plate to nextTone
    }
    if ("mac84" == Product.STYLE) {
        val pairs = listOf(
            IconBackdrop.PLATE_FLOPPY_DISK to Pair(0xFF1C2330.toInt(), 0xFFF4F0E6.toInt()),
            IconBackdrop.PLATE_MAC_BEZEL to Pair(0xFF1A1A1A.toInt(), 0xFFE8E5DC.toInt()),
            IconBackdrop.PLATE_TRACTOR_PAPER to Pair(0xFF1D2C24.toInt(), 0xFFEFF4EC.toInt()),
            IconBackdrop.PLATE_CLASSIC_WINDOW to Pair(0xFF141414.toInt(), 0xFFF4F2EC.toInt()),
            IconBackdrop.PLATE_OSCILLOSCOPE_CRT to Pair(0xFF39FF88.toInt(), 0xFF0A1A12.toInt()),
            IconBackdrop.PLATE_BLUEPRINT_GRID to Pair(0xFFF2F8FF.toInt(), 0xFF133464.toInt()),
            IconBackdrop.CRT_DISPLAY to Pair(0xFF4ADE80.toInt(), 0xFF0B1A10.toInt()),
            IconBackdrop.KEYCAP_DARK to Pair(0xFFE8EEF5.toInt(), 0xFF171A21.toInt()),
            IconBackdrop.NONE to Pair(
                MAC84_PALETTES[Random.nextInt(MAC84_PALETTES.size)].let { it.startColor },
                MAC84_PALETTES[Random.nextInt(MAC84_PALETTES.size)].let { it.endColor },
            ),
        )
        val (rawPlate, fixedColors) = pairs[Random.nextInt(pairs.size)]
        val plate = rawPlate.copy(official = curBackdrop.official, local = curBackdrop.local)
        val (ink, bg) = if (!plate.hasPlate()) {
            val pal = MAC84_PALETTES[Random.nextInt(MAC84_PALETTES.size)]
            val flip = Random.nextInt(4) == 0
            (if (flip) pal.endColor else pal.startColor) to (if (flip) pal.startColor else pal.endColor)
        } else fixedColors
        val darkCard = IconBackdrop.relativeLuminance(bg) < 0.30
        val nextTone = curTone.copy(
            fgStyle = IconTone.FG_DUOTONE_REMAP,
            fgCustomColor = ink,
            fgSecondaryColor = bg,
            fgTint = if (darkCard) 24 + Random.nextInt(36) else 0,
            fgEmboss = 20 + Random.nextInt(28),
            fgGlow = if (darkCard && Random.nextBoolean()) 24 + Random.nextInt(20) else 0,
            fgShadow = 0,
        )
        return plate to nextTone
    }
    repeat(6) {
        val pick = GLASS_LOOK_PRESETS[Random.nextInt(GLASS_LOOK_PRESETS.size)]
        val (baseBd, baseTn) = pick.applyTo(curBackdrop, curTone)
        val overlays = listOf(
            IconBackdrop.OVERLAY_NONE,
            IconBackdrop.OVERLAY_NONE,
            IconBackdrop.OVERLAY_RAINDROPS,
            IconBackdrop.OVERLAY_GOLD_FLAKES,
            IconBackdrop.OVERLAY_FROST_RIM,
            IconBackdrop.OVERLAY_RESIN_DOME,
            IconBackdrop.OVERLAY_HOLO_FOIL,
        )
        val nextOv = if (baseBd.hasPlate() && baseBd.plateOverlay == IconBackdrop.OVERLAY_NONE && Random.nextInt(3) == 0) {
            overlays[Random.nextInt(overlays.size)]
        } else baseBd.plateOverlay
        val nextBd = baseBd.copy(
            plateOverlay = nextOv,
            plateOverlayStrength = if (nextOv == IconBackdrop.OVERLAY_NONE) 0 else 45 + Random.nextInt(35),
        )
        val nextTn = baseTn.copy(
            fgEmboss = (baseTn.fgEmboss + Random.nextInt(-12, 16)).coerceIn(0, 100),
            fgGlow = if (baseTn.fgGlow > 0) (baseTn.fgGlow + Random.nextInt(-12, 16)).coerceIn(10, 95) else 0,
        )
        if (detectGlassContrastWarning(nextBd, nextTn) == null) return nextBd to nextTn
    }
    return GLASS_LOOK_PRESETS[Random.nextInt(GLASS_LOOK_PRESETS.size)].applyTo(curBackdrop, curTone)
}

/** Contrast-checked procedural remix generator for universal and signature packs. */
internal fun remixToneStyle(curTone: IconTone): IconTone = when (Product.STYLE) {
    "mac84" -> {
        val pal = MAC84_PALETTES[Random.nextInt(MAC84_PALETTES.size)]
        val flip = Random.nextInt(4) == 0
        val start = if (flip) pal.endColor else pal.startColor
        val end = if (flip) pal.startColor else pal.endColor
        val darkCard = IconBackdrop.relativeLuminance(end) < 0.30
        curTone.copy(
            fgStyle = IconTone.FG_DUOTONE_REMAP,
            fgCustomColor = start,
            fgSecondaryColor = end,
            fgTint = if (darkCard && Random.nextBoolean()) 32 + Random.nextInt(34) else 0,
            fgEmboss = 22 + Random.nextInt(40),
            fgGlow = if (darkCard && Random.nextBoolean()) 24 + Random.nextInt(28) else 0,
            colorHarmony = IconTone.HARMONY_NONE,
            colorHarmonyStrength = 0,
        )
    }
    "blackgold" -> {
        val pal = BLACKGOLD_PALETTES[Random.nextInt(BLACKGOLD_PALETTES.size)]
        val lightBase = IconBackdrop.relativeLuminance(pal.endColor) >= 0.42
        curTone.copy(
            fgStyle = IconTone.FG_METAL_REMAP,
            fgCustomColor = pal.startColor,
            fgSecondaryColor = pal.endColor,
            fgTint = 48 + Random.nextInt(24),
            fgEmboss = if (lightBase) 12 + Random.nextInt(16) else 24 + Random.nextInt(26),
            fgGlow = if (!lightBase && Random.nextInt(3) == 0) 14 + Random.nextInt(20) else 0,
            fgLightAngle = listOf(0, 45, 270, 315)[Random.nextInt(4)],
            colorHarmony = IconTone.HARMONY_NONE,
            colorHarmonyStrength = 0,
        )
    }
    "braun" -> {
        val pal = BRAUN_PALETTES[Random.nextInt(BRAUN_PALETTES.size)]
        curTone.copy(
            fgStyle = IconTone.FG_ACCENT_REMAP,
            fgCustomColor = pal.startColor,
            fgSecondaryColor = pal.endColor,
            fgTint = 52 + Random.nextInt(28),
            fgEmboss = 28 + Random.nextInt(28),
            fgGlow = 0,
            colorHarmony = IconTone.HARMONY_NONE,
            colorHarmonyStrength = 0,
        )
    }
    "sticker" -> {
        val holo = Random.nextInt(4) == 0
        val pal = STICKER_PALETTES[Random.nextInt(STICKER_PALETTES.size)]
        val darkRim = !holo && IconBackdrop.relativeLuminance(pal.startColor) < 0.25
        curTone.copy(
            fgStyle = IconTone.FG_STICKER_BORDER,
            fgCustomColor = pal.startColor,
            fgSecondaryColor = pal.endColor,
            fgTint = if (Random.nextInt(5) == 0) 42 + Random.nextInt(30) else 100,
            fgEmboss = 20 + Random.nextInt(60),
            fgGlow = if ((holo || darkRim) && Random.nextBoolean()) 28 + Random.nextInt(32) else 0,
            fgLightAngle = listOf(45, 135, 225, 315)[Random.nextInt(4)],
            colorHarmony = if (holo) IconTone.HARMONY_CYBER_COOL else IconTone.HARMONY_NONE,
            colorHarmonyStrength = if (holo) 100 else 0,
        )
    }
    "dotmatrix" -> {
        val pal = DOTMATRIX_PALETTES[Random.nextInt(DOTMATRIX_PALETTES.size)]
        val mono = Random.nextBoolean()
        val lightPanel = IconBackdrop.relativeLuminance(pal.endColor) >= 0.42
        curTone.copy(
            fgStyle = IconTone.FG_DOT_MATRIX,
            fgCustomColor = pal.startColor,
            fgSecondaryColor = pal.endColor,
            fgTint = 58 + Random.nextInt(28),
            fgEmboss = 36 + Random.nextInt(30),
            fgGlow = if (!lightPanel) 18 + Random.nextInt(36) else 0,
            colorHarmony = if (mono) IconTone.HARMONY_WALLPAPER else IconTone.HARMONY_NONE,
            colorHarmonyStrength = if (mono) 100 else 0,
        )
    }
    else -> {
        val pick = UNIVERSAL_TONE_PRESETS[Random.nextInt(UNIVERSAL_TONE_PRESETS.size)]
        pick.applyTo(curTone).copy(
            fgEmboss = if (pick.tone.fgEmboss > 0) (pick.tone.fgEmboss + Random.nextInt(-10, 14)).coerceIn(8, 85) else 0,
            colorHarmonyStrength = if (pick.tone.colorHarmony != IconTone.HARMONY_NONE) {
                (pick.tone.colorHarmonyStrength + Random.nextInt(-14, 14)).coerceIn(32, 92)
            } else 0,
        )
    }
}

internal fun shortGlassStyleLabel(backdrop: IconBackdrop, tone: IconTone): String {
    activeBackdropPresets().firstOrNull { it.matches(backdrop, tone) }?.let { return it.name }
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
        backdrop.isLightImagePlate() -> backdrop.glassTint != IconBackdrop.GLASS_TINT_BRAND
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
        backdrop.isDarkImagePlate() -> true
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
        (fgStyle == IconTone.FG_LINE_NEON && tone.colorHarmony == IconTone.HARMONY_WALLPAPER &&
            IconBackdrop.relativeLuminance(tone.fgCustomColor) > 0.72) ||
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
    activeUniversalTonePresets().firstOrNull { it.id != "tone_default" && it.matches(tone) }?.let { return it.name }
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
    plateImageKey: String = this.plateImageKey,
    plateOverlay: Int = this.plateOverlay,
    plateOverlayStrength: Int = this.plateOverlayStrength,
): IconBackdrop = IconBackdrop(
    style, corner, iconScale, outerInset, official, local, rim, squircle,
    glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
    lightAngle, rimWidth, ambientGlow, caustics, specularSweep,
    plateTexture, plateTextureStrength, secondaryColor, dualColorPlate, tintOverride,
    plateVariant, plateDepth, plateImageKey, plateOverlay, plateOverlayStrength,
)
