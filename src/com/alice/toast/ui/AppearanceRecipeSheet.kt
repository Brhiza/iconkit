package com.alice.toast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeText
import com.orange.ui.OrangeTextArea

@Composable
internal fun AppearanceRecipeSheet(state: ToastAppState) {
    if (!state.showAppearanceRecipeSheet) return
    val ctx = LocalContext.current
    val colors = OrangeTheme.colors
    val currentBackdrop = state.effectiveBackdrop()
    val currentTone = state.effectiveGlobalTone()
    val currentCode = remember(currentBackdrop.cacheKey(), currentTone.cacheKey()) {
        AppearanceRecipe.encode(currentBackdrop, currentTone)
    }
    var presetName by remember { mutableStateOf("") }
    var importInput by remember { mutableStateOf("") }
    val saved = state.savedAppearancePresets

    fun copyText(label: String, value: String) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value))
            state.toast("已复制$label")
        } else {
            state.toast("无法访问系统剪贴板")
        }
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showAppearanceRecipeSheet = false },
        title = "我的配方",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OrangeTextArea(
                value = presetName,
                onValueChange = { if (it.length <= AppearanceRecipe.MAX_NAME_LEN) presetName = it },
                label = "保存当前外观（${saved.size}/${AppearanceRecipe.MAX_SAVED}）",
                placeholder = "预设名称（留空自动编号）",
                minLines = 1,
                maxLines = 1,
                maxLength = AppearanceRecipe.MAX_NAME_LEN,
            )
            OrangeButton(
                onClick = {
                    if (state.saveCurrentAppearancePreset(presetName)) {
                        presetName = ""
                    }
                },
                enabled = saved.size < AppearanceRecipe.MAX_SAVED,
                style = OrangeButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OrangeText(
                    if (saved.size < AppearanceRecipe.MAX_SAVED) "保存为预设" else "已满 ${AppearanceRecipe.MAX_SAVED} 组，请先删除旧预设",
                    color = colors.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (saved.isNotEmpty()) {
                val sampleKey = remember(state.library) { studioSampleIconOptions(state).first().first }
                val miniShape = G2RoundedCornerShape(12.dp)
                OrangeDivider()
                saved.forEach { item ->
                    val darkStage = IconBackdrop.needsDarkPreview(item.backdrop, item.tone)
                    val brandHint = remember(sampleKey, state.brandColors) {
                        if (!state.brandColors.isEmpty()) state.brandColors.colorForKey(sampleKey) else 0
                    }
                    val itemBackdrop = if (Product.BACKDROP) {
                        item.backdrop.takeIf { it.isEnabled }?.let { bd ->
                            if (bd.tintOverride == 0 && brandHint != 0) bd.withTintOverride(brandHint) else bd
                        }
                    } else null
                    val itemTone = item.tone.copy(scale = IconTone.DEFAULT_SCALE).let { tn ->
                        if (tn.brandHint == 0 && brandHint != 0) tn.withBrandHint(brandHint) else tn
                    }
                    OrangeCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(miniShape)
                                    .background(if (darkStage) GlassShowcaseBrush else GlassLightShowcaseBrush)
                                    .border(1.dp, colors.divider, miniShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                ToastIconImage(
                                    loader = state.iconLoader,
                                    key = sampleKey,
                                    tone = itemTone,
                                    size = 34.dp,
                                    backdrop = itemBackdrop,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                OrangeText(
                                    item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                OrangeText(
                                    item.summary(),
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OrangeChip(
                                label = "应用",
                                selected = item.matches(currentBackdrop, currentTone),
                                minHeight = 30.dp,
                                onClick = {
                                    state.ensureAppearanceDraftInitialized()
                                    if (Product.BACKDROP) {
                                        state.updateBackdropDraft(
                                            item.backdrop.copy(
                                                official = currentBackdrop.official,
                                                local = currentBackdrop.local,
                                            ),
                                        )
                                    }
                                    state.updateToneDraft(
                                        item.tone.copy(
                                            official = currentTone.official,
                                            local = currentTone.local,
                                        ),
                                    )
                                    state.showAppearanceRecipeSheet = false
                                    state.toast("已应用「${item.name}」")
                                },
                            )
                            OrangeChip(
                                label = "复制",
                                minHeight = 30.dp,
                                onClick = { copyText("配方码", item.code) },
                            )
                            OrangeChip(
                                label = "删除",
                                minHeight = 30.dp,
                                onClick = { state.deleteSavedAppearancePreset(item.id) },
                            )
                        }
                    }
                }
            }

            OrangeDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrangeText(
                    text = currentCode,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OrangeChip(
                    label = "复制当前配方码",
                    minHeight = 32.dp,
                    onClick = { copyText("当前配方码", currentCode) },
                )
            }

            OrangeTextArea(
                value = importInput,
                onValueChange = { if (it.length <= 240) importInput = it },
                label = "导入配方码",
                placeholder = "粘贴 TR1- 配方码或整段分享文案",
                minLines = 2,
                maxLines = 3,
                maxLength = 240,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OrangeButton(
                    onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                        if (clip.isBlank()) {
                            state.toast("剪贴板为空")
                        } else {
                            importInput = clip.take(240)
                        }
                    },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("粘贴", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        if (state.importAppearanceRecipeCode(importInput)) {
                            importInput = ""
                            state.showAppearanceRecipeSheet = false
                        }
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("导入预览", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
