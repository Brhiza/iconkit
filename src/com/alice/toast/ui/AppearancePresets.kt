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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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

internal data class BackdropQuickPreset(val name: String, val backdrop: IconBackdrop)

internal val BACKDROP_QUICK_PRESETS = listOf(
    BackdropQuickPreset("无底板", IconBackdrop.NONE),
    BackdropQuickPreset("液态玻璃", IconBackdrop.HYPER_GLASS),
    BackdropQuickPreset("水晶焦散", IconBackdrop.CRYSTAL_CAUSTICS),
    BackdropQuickPreset("清透原彩", IconBackdrop.CLEAR_GLASS),
    BackdropQuickPreset("烟熏暗玻", IconBackdrop.SMOKE_GLASS),
    BackdropQuickPreset("极简细框", IconBackdrop.MINIMAL_FRAME),
    BackdropQuickPreset("无底霓虹", IconBackdrop.NEON_NO_PLATE),
    BackdropQuickPreset("纯色浮雕", IconBackdrop.MONET_MONO),
    BackdropQuickPreset("黑曜超椭圆", IconBackdrop.OBSIDIAN_SQUIRCLE),
    BackdropQuickPreset("曜石暗圆", IconBackdrop.OBSIDIAN_ROUND),
    BackdropQuickPreset("暗夜纯白", IconBackdrop.OBSIDIAN_MONO),
    BackdropQuickPreset("纯白陶瓷", IconBackdrop.CERAMIC_SQUIRCLE),
    BackdropQuickPreset("浅色混搭", IconBackdrop.LIGHT_ADAPTIVE),
    BackdropQuickPreset("柔彩淡雅", IconBackdrop.PASTEL_SQUIRCLE),
)

internal val GLASS_TINTS = listOf(
    "清透" to IconBackdrop.GLASS_TINT_CLEAR,
    "冰蓝" to IconBackdrop.GLASS_TINT_ICE,
    "烟熏" to IconBackdrop.GLASS_TINT_SMOKE,
    "微染" to IconBackdrop.GLASS_TINT_BRAND,
    "自选色" to IconBackdrop.GLASS_TINT_CUSTOM,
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
    "自动" to IconBackdrop.FG_AUTO,
    "原彩" to IconBackdrop.FG_ORIGINAL,
    "霜白" to IconBackdrop.FG_FROSTED_WHITE,
    "淡彩" to IconBackdrop.FG_TINTED_GLASS,
    "纯白" to IconBackdrop.FG_MONO_WHITE,
    "深炭" to IconBackdrop.FG_MONO_CHARCOAL,
    "自选纯色" to IconBackdrop.FG_MONO_CUSTOM,
)

internal val NO_PLATE_FOREGROUND_MATERIALS = FOREGROUND_MATERIALS.filter { it.second != IconBackdrop.FG_AUTO }

internal data class BackdropShape(val label: String, val corner: Int, val squircle: Boolean = false)

internal val CORNER_PRESETS = listOf(
    BackdropShape("直角", 0),
    BackdropShape("小圆角", 14),
    BackdropShape("超椭圆", 25, squircle = true),
    BackdropShape("正圆", 50),
)

internal fun shortToneLabel(tone: IconTone): String = when {
    tone.isDefault -> "默认"
    tone.isColorDefault -> "${tone.scale}%"
    tone.scale != IconTone.DEFAULT_SCALE -> "${tone.scale}%·已调"
    else -> "已调色"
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

internal fun IconBackdrop.copy(
    style: Int = this.style,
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
    lightAngle: Int = this.lightAngle,
    rimWidth: Int = this.rimWidth,
    fgOpacity: Int = this.fgOpacity,
    fgTint: Int = this.fgTint,
    fgShadow: Int = this.fgShadow,
    ambientGlow: Int = this.ambientGlow,
    fgCustomColor: Int = this.fgCustomColor,
    fgEmboss: Int = this.fgEmboss,
    fgGlow: Int = this.fgGlow,
    caustics: Int = this.caustics,
    specularSweep: Int = this.specularSweep,
): IconBackdrop = IconBackdrop(
    style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
    glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
    lightAngle, rimWidth, fgOpacity, fgTint, fgShadow, ambientGlow,
    fgCustomColor, fgEmboss, fgGlow, caustics, specularSweep,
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
    onSelect: (Int) -> Unit,
) {
    val colors = OrangeTheme.colors
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(selected, hsv)
    val defHsv = FloatArray(3)
    android.graphics.Color.colorToHSV(defaultColor, defHsv)
    var savedHue by remember { mutableFloatStateOf(hsv[0]) }
    if (hsv[1] > 0.02f) savedHue = hsv[0]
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
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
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
                String.format("#%06X", selected and 0xFFFFFF),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
            )
        }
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
