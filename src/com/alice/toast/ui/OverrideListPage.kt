package com.alice.toast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeText

@Composable
internal fun OverrideListPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val overrides = state.toneProfile.overrides.entries.filter { Product.SMARTISAN || !it.key.startsWith("s/") }

    SubPageScaffold(
        title = "单枚微调（${overrides.size}）",
        contentPadding = contentPadding,
        onBack = onBack,
        trailing = if (overrides.isNotEmpty()) {
            {
                OrangeChip(
                    label = "全部恢复",
                    onClick = { state.clearAllSingleTones() },
                    minHeight = 32.dp,
                )
            }
        } else null,
    ) {
        if (overrides.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                OrangeText(
                    "还没有单独微调的图标。\n在「图库」或「本机」点开任意图标即可单独调整。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
            ) {
                items(overrides, key = { it.key }) { (key, tone) ->
                    val name = state.labelForKey(key)
                    OrangeCard(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            ToastIconImage(
                                state.iconLoader,
                                key,
                                tone,
                                44.dp,
                                backdrop = state.toneProfile.resolveBackdrop(key),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                OrangeText(name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                OrangeText(tone.summary(), fontSize = 11.sp, color = colors.textSecondary)
                            }
                            OrangeButton(
                                onClick = { state.singleToneTarget = SingleToneTarget(key, name) },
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
