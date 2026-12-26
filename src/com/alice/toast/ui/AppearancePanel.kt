package com.alice.toast

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.glass.OrangeGlassLevel
import com.orange.glass.orangeGlass
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeText
import kotlin.math.roundToInt

/**
 * Slim floating glass dock for live icon size & plate proportion adjustments on the main canvas.
 * Full style/tone editing lives in GlassStylesPage (backdrop packs) or ToneStudioPage (universal packs).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppearanceLiveDock(
    state: ToastAppState,
    startSafePadding: Dp,
    endSafePadding: Dp,
    bottomSafePadding: Dp,
    modifier: Modifier = Modifier,
) {
    if (!state.showSizeDock) return
    val colors = OrangeTheme.colors
    val backdrop = state.effectiveBackdrop()
    val tone = state.effectiveGlobalTone()
    val preset = IconBackdrop.defaultPresetFor(backdrop.style)
    val canReset = tone.scale != IconTone.DEFAULT_SCALE || (
        Product.BACKDROP && backdrop.hasPlate() && (
            backdrop.iconScale != preset.iconScale || backdrop.outerInset != preset.outerInset
            )
        )
    val shape = G2RoundedCornerShape(22.dp)

    fun updateBackdrop(next: IconBackdrop) {
        state.ensureAppearanceDraftInitialized()
        state.updateBackdropDraft(next)
    }

    fun updateTone(next: IconTone) {
        state.ensureAppearanceDraftInitialized()
        state.updateToneDraft(next)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = startSafePadding + 12.dp,
                end = endSafePadding + 12.dp,
                bottom = bottomSafePadding + 10.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .orangeGlass(
                    level = OrangeGlassLevel.L3,
                    shape = shape,
                    cornerRadius = 22.dp,
                )
                .background(colors.pageBackground.copy(alpha = 0.90f), shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrangeText(
                    text = "大小微调",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                OrangeChip(
                    label = if (state.hasBackdropStudio) "样式工坊" else "调色工坊",
                    minHeight = 30.dp,
                    onClick = {
                        if (state.hasBackdropStudio) state.openGlassStyles(keepDraft = true)
                        else state.openToneStudio(keepDraft = true)
                    },
                )
            }

            Spacer(Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SIZE_QUICK_PRESETS.forEach { pct ->
                    OrangeChip(
                        label = "$pct%",
                        selected = tone.scale == pct,
                        minHeight = 32.dp,
                        onClick = { updateTone(tone.copy(scale = pct)) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            ToneSliderRow(
                "图标大小",
                "${tone.scale}%",
                tone.scale.toFloat(),
                IconTone.MIN_SCALE.toFloat()..IconTone.MAX_SCALE.toFloat(),
                IconTone.DEFAULT_SCALE.toFloat(),
            ) {
                updateTone(tone.copy(scale = it.roundToInt()))
            }
            if (Product.BACKDROP && backdrop.hasPlate()) {
                BackdropSlider(
                    "底板占比",
                    backdrop.iconScale,
                    preset.iconScale,
                    IconBackdrop.MIN_ICON_SCALE..IconBackdrop.MAX_ICON_SCALE,
                ) {
                    updateBackdrop(backdrop.copy(iconScale = it))
                }
                BackdropSlider(
                    "底板边距",
                    backdrop.outerInset,
                    preset.outerInset,
                    IconBackdrop.MIN_INSET..IconBackdrop.MAX_INSET,
                ) {
                    updateBackdrop(backdrop.copy(outerInset = it))
                }
            }

            Spacer(Modifier.height(8.dp))
            OrangeDivider()
            Spacer(Modifier.height(8.dp))

            StudioActionBar(
                canReset = canReset,
                hasDraftChanges = state.hasAppearanceDraftChanges(),
                comparingOriginal = state.comparingOriginalAppearance,
                onReset = {
                    state.comparingOriginalAppearance = false
                    state.resetSizeDraft()
                },
                onToggleCompare = { state.comparingOriginalAppearance = !state.comparingOriginalAppearance },
                onCancel = { state.cancelInlineAppearance() },
                onApply = { state.commitInlineAppearance() },
                applyLabel = "完成",
            )
        }
    }
}
