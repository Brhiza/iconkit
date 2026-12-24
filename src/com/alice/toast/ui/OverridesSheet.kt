package com.alice.toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeText

@Composable
internal fun OverridesSheet(state: ToastAppState) {
    if (!state.showOverridesSheet) return
    val colors = OrangeTheme.colors
    val overrides = state.toneProfile.allOverrideKeys().filter { Product.SMARTISAN || !it.startsWith("s/") }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showOverridesSheet = false },
        title = "单枚微调（${overrides.size}）",
        headerTrailing = if (overrides.isNotEmpty()) {
            {
                OrangeChip(
                    label = "全部恢复",
                    onClick = { state.clearAllSingleTones() },
                    minHeight = 30.dp,
                )
            }
        } else {
            null
        },
    ) {
        if (overrides.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                OrangeText(
                    "还没有单独微调的图标。\n点开任意图标即可单独调整。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .orangeOverScroll(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
            ) {
                items(overrides, key = { it }) { key ->
                    val name = state.labelForKey(key)
                    OrangeCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ToastIconImage(
                                state.iconLoader,
                                key,
                                state.toneProfile.resolve(key),
                                44.dp,
                                backdrop = state.toneProfile.resolveBackdrop(key),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OrangeText(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                OrangeText(state.toneProfile.overrideSummary(key), fontSize = 11.sp, color = colors.textSecondary)
                            }
                            OrangeButton(
                                onClick = {
                                    state.showOverridesSheet = false
                                    state.singleToneTarget = SingleToneTarget(key, name)
                                },
                                style = OrangeButtonStyle.Secondary,
                                minHeight = 32.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                OrangeText("编辑", fontSize = 12.sp, color = colors.buttonGrayText)
                            }
                            Spacer(Modifier.width(6.dp))
                            OrangeIconButton(
                                onClick = { state.clearSingleTone(key) },
                                size = 34.dp,
                                useGlass = false,
                                containerColor = colors.destructive.copy(alpha = 0.12f),
                            ) {
                                ToastTrashIcon(size = 16.dp, tint = colors.destructive)
                            }
                        }
                    }
                }
            }
        }
    }
}
