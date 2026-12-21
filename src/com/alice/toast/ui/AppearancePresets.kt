package com.alice.toast

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeSlider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class TonePreset(val name: String, val tone: IconTone)

internal val TONE_PRESETS = listOf(
    TonePreset("默认", IconTone.DEFAULT),
    TonePreset("明亮", IconTone(8, -7, 108, 3)),
    TonePreset("冷白", IconTone(4, -18, 100, 2)),
    TonePreset("暖调", IconTone(3, 14, 95, 0)),
    TonePreset("黑白", IconTone(2, 0, 0, 8)),
)

internal val BACKDROP_PRESETS = listOf(
    "无底板" to IconBackdrop.STYLE_NONE,
    "曜石暗" to IconBackdrop.STYLE_DARK,
    "浅色" to IconBackdrop.STYLE_BRAND,
    "液态玻璃" to IconBackdrop.STYLE_LIQUID_GLASS,
)

internal val GLASS_TINTS = listOf(
    "清透" to IconBackdrop.GLASS_TINT_CLEAR,
    "冰蓝" to IconBackdrop.GLASS_TINT_ICE,
    "烟熏" to IconBackdrop.GLASS_TINT_SMOKE,
    "微染" to IconBackdrop.GLASS_TINT_BRAND,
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
    "曜石黑" to 0xFF1C2029.toInt(),
    "陶瓷白" to 0xFFF2F5FA.toInt(),
    "翡翠绿" to 0xFF14B864.toInt(),
    "绯红" to 0xFFE83D4F.toInt(),
    "琥珀橙" to 0xFFF5821F.toInt(),
    "香芋紫" to 0xFF7C5CE6.toInt(),
    "暮光灰" to 0xFF687385.toInt(),
)

internal val FOREGROUND_MATERIALS = listOf(
    "自动" to IconBackdrop.FG_AUTO,
    "原彩" to IconBackdrop.FG_ORIGINAL,
    "霜白" to IconBackdrop.FG_FROSTED_WHITE,
    "淡彩" to IconBackdrop.FG_TINTED_GLASS,
    "纯白" to IconBackdrop.FG_MONO_WHITE,
)

internal data class BackdropShape(val label: String, val corner: Int, val squircle: Boolean = false)

internal val CORNER_PRESETS = listOf(
    BackdropShape("直角", 0),
    BackdropShape("小圆角", 14),
    BackdropShape("超椭圆", 25, squircle = true),
    BackdropShape("正圆", 50),
)

internal enum class BackdropPreviewBackground(val label: String, val brush: Brush) {
    Ocean("深海", Brush.linearGradient(listOf(Color(0xFF111C49), Color(0xFF164463), Color(0xFF176D77), Color(0xFF101E45)))),
    Light("浅色", SolidColor(Color(0xFFECF0F5))),
    Dark("深色", SolidColor(Color(0xFF141820))),
}

internal fun shortToneLabel(tone: IconTone): String = when {
    tone.isDefault -> "默认"
    tone.isColorDefault -> "${tone.scale}%"
    tone.scale != IconTone.DEFAULT_SCALE -> "${tone.scale}%·已调"
    else -> "已调色"
}

@Composable
internal fun rememberSampleKeys(state: ToastAppState): List<String?> {
    val localSample = remember(state.choices) {
        state.choices.values.firstOrNull { it.startsWith("u/") }
    }
    return remember(state.library, localSample, state.defaultOriginalReady) {
        val preferred = listOf("iconbe3df197", "iconc0cc5517", "icon9b94ba82", "cn_red", "cn_meituan", "icon98e57426", "icon23c27238", "icon2613de68")
        val fallback = state.sampleToastKeys(8)
        var fb = 0
        preferred.mapIndexed { i, id ->
            when {
                i == 6 && Product.SMARTISAN -> {
                    val defOrig = "s_7c5bef4db09e4f29884bbba9eb28469c"
                    if (state.defaultOriginalReady) "s/$defOrig" else state.sampleOriginalKey()
                }
                i == 7 && localSample != null -> localSample
                state.hasIcon(id) -> "t/$id"
                fallback.isNotEmpty() -> fallback[(fb++) % fallback.size]
                else -> null
            }
        }
    }
}

internal fun IconBackdrop.copy(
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
): IconBackdrop = IconBackdrop(
    style, corner, iconScale, outerInset, official, local, fgStyle, rim, squircle,
    glassTint, fillOpacity, chromatic, brandMode, customColor, plateLightness, plateGradient, innerGlow, shadow,
)

@Composable
internal fun PreviewStageGrid(
    loader: IconLoader,
    keys: List<String?>,
    brush: Brush,
    toneFor: (String?) -> IconTone?,
    backdropFor: (String?) -> IconBackdrop?,
    iconSize: Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(G2RoundedCornerShape(16.dp))
            .background(brush)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (rowIdx in 0..1) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                for (colIdx in 0..3) {
                    val k = keys[rowIdx * 4 + colIdx]
                    BackdropSampleIcon(
                        loader = loader,
                        key = k,
                        tone = toneFor(k),
                        backdrop = backdropFor(k),
                        size = iconSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun BackdropSampleIcon(
    loader: IconLoader,
    key: String?,
    tone: IconTone?,
    backdrop: IconBackdrop?,
    size: Dp = 48.dp,
) {
    if (key == null || backdrop == null) {
        ToastIconImage(loader = loader, key = key, tone = tone, size = size)
        return
    }
    val samplePx = 160
    val source by produceState<Bitmap?>(null, loader, key) {
        value = loader.getCachedThumbnail(key, samplePx) ?: withContext(Dispatchers.IO) {
            loader.loadThumbnailSync(key, samplePx)
        }
    }
    val original = source
    val cacheKey = remember(key, tone?.encode(), backdrop.cacheKey()) {
        "sample:$samplePx:$key|${tone?.encode().orEmpty()}|${backdrop.cacheKey()}"
    }
    val rendered by produceState<Bitmap?>(loader.getBackdropPreview(cacheKey), original, cacheKey) {
        if (original == null || original.isRecycled) return@produceState
        val hit = loader.getBackdropPreview(cacheKey)
        if (hit != null) {
            value = hit
            return@produceState
        }
        delay(32L)
        value = withContext(Dispatchers.Default) {
            if (original.isRecycled) null
            else IconTone.applyBitmap(original, tone, backdrop).also {
                loader.putBackdropPreview(cacheKey, it)
            }
        }
    }
    val image = rendered
    if (image == null) {
        Box(Modifier.size(size))
    } else {
        Image(image.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size), contentScale = ContentScale.Fit)
    }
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
