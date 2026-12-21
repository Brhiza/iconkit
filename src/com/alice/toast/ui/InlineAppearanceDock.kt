package com.alice.toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

/** Compact floating bottom dock that adjusts the live library grid above without blocking it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InlineAppearanceDock(
    state: ToastAppState,
    bottomInset: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val activeTab = state.inlineAppearanceTab ?: return
    val colors = OrangeTheme.colors
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val backdropPreset = IconBackdrop.defaultPresetFor(backdrop.style)

    OrangeCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = bottomInset.calculateBottomPadding() + 10.dp),
        containerColor = colors.cardSurface,
        contentPadding = PaddingValues(12.dp),
    ) {
        OrangeSegmentedTabRow(
            tabs = AppearanceTab.entries.map { it.label },
            selectedIndex = activeTab.ordinal,
            onTabSelected = { state.inlineAppearanceTab = AppearanceTab.entries[it] },
            accentSelected = true,
        )

        Spacer(Modifier.height(10.dp))

        if (activeTab == AppearanceTab.BACKDROP) {
            BackdropChoiceRow(BACKDROP_PRESETS, backdrop.style) { style ->
                val next = IconBackdrop.defaultPresetFor(style).copy(
                    official = backdrop.official,
                    local = backdrop.local,
                )
                state.updateBackdropDraft(next)
            }
            if (backdrop.style == IconBackdrop.STYLE_BRAND) {
                Spacer(Modifier.height(6.dp))
                BackdropChoiceRow(BRAND_MODES, backdrop.brandMode) { mode ->
                    state.updateBackdropDraft(backdrop.copy(brandMode = mode))
                }
            } else if (backdrop.isGlass()) {
                Spacer(Modifier.height(6.dp))
                BackdropChoiceRow(GLASS_TINTS, backdrop.glassTint) { tint ->
                    state.updateBackdropDraft(backdrop.copy(glassTint = tint))
                }
            }
            if (backdrop.isEnabled) {
                Spacer(Modifier.height(4.dp))
                ToneSliderRow(
                    label = "圆角",
                    valueText = "${backdrop.corner}%",
                    value = backdrop.corner.toFloat(),
                    range = IconBackdrop.MIN_CORNER.toFloat()..IconBackdrop.MAX_CORNER.toFloat(),
                    defaultValue = backdropPreset.corner.toFloat(),
                ) { state.updateBackdropDraft(backdrop.copy(corner = it.roundToInt())) }
                ToneSliderRow(
                    label = "图标大小",
                    valueText = "${backdrop.iconScale}%",
                    value = backdrop.iconScale.toFloat(),
                    range = IconBackdrop.MIN_ICON_SCALE.toFloat()..IconBackdrop.MAX_ICON_SCALE.toFloat(),
                    defaultValue = backdropPreset.iconScale.toFloat(),
                ) { state.updateBackdropDraft(backdrop.copy(iconScale = it.roundToInt())) }
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TONE_PRESETS.forEachIndexed { idx, preset ->
                    val selected = if (idx == 0) tone.isDefault
                    else tone.brightness == preset.tone.brightness && tone.warmth == preset.tone.warmth &&
                        tone.saturation == preset.tone.saturation && tone.contrast == preset.tone.contrast
                    OrangeChip(
                        label = preset.name,
                        selected = selected,
                        minHeight = 30.dp,
                        onClick = {
                            val nextScale = if (idx == 0) IconTone.DEFAULT_SCALE else tone.scale
                            state.updateToneDraft(
                                IconTone(
                                    preset.tone.brightness,
                                    preset.tone.warmth,
                                    preset.tone.saturation,
                                    preset.tone.contrast,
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
            ToneSliderRow(
                label = "大小",
                valueText = "${tone.scale}%",
                value = tone.scale.toFloat(),
                range = 70f..150f,
                defaultValue = 100f,
            ) {
                state.updateToneDraft(
                    IconTone(tone.brightness, tone.warmth, tone.saturation, tone.contrast, it.roundToInt(), tone.official, tone.local),
                )
            }
            ToneSliderRow(
                label = "亮度",
                valueText = "${if (tone.brightness > 0) "+" else ""}${tone.brightness}",
                value = tone.brightness.toFloat(),
                range = -30f..30f,
                defaultValue = 0f,
            ) {
                state.updateToneDraft(
                    IconTone(it.roundToInt(), tone.warmth, tone.saturation, tone.contrast, tone.scale, tone.official, tone.local),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrangeButton(
                onClick = { state.promoteInlineToFineSheet() },
                style = OrangeButtonStyle.Secondary,
                minHeight = 36.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                OrangeText("精调", fontSize = 13.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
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
