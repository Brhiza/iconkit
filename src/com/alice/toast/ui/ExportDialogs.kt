package com.alice.toast

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeDialog
import com.orange.ui.OrangeFilterChip
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import com.orange.ui.OrangeTextArea
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RedrawSheet(state: ToastAppState) {
    val target = state.redrawTarget ?: return
    val colors = OrangeTheme.colors
    val existing = remember(target.iconId, target.component) {
        state.redrawStore.find(target.iconId, target.component)
    }
    val chosen = remember(target.iconId, target.component) {
        mutableStateListOf<String>().apply { existing?.reasons?.let(::addAll) }
    }
    var note by remember(target.iconId, target.component) { mutableStateOf(existing?.note.orEmpty()) }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.redrawTarget = null },
        title = "不满意 · 建议重绘",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            OrangeText(
                (if (target.appLabel.isEmpty()) "" else "${target.appLabel} · ") + "${target.iconName}（${Product.NAME}）",
                fontSize = 12.sp,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(16.dp))
                    .background(colors.buttonGrayFill)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (target.component.isNotEmpty()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        LauncherDrawableImage(target.component, 60.dp, loader = state.iconLoader)
                        Spacer(Modifier.height(6.dp))
                        OrangeText("本机原图标", fontSize = 11.sp, color = colors.textSecondary)
                    }
                    OrangeText("→", fontSize = 16.sp, color = colors.textTertiary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ToastIconImage(state.iconLoader, "t/${target.iconId}", null, 60.dp, fullRes = true)
                    Spacer(Modifier.height(6.dp))
                    OrangeText("当前吐司图", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                }
            }

            Spacer(Modifier.height(14.dp))
            OrangeText("选择原因（可多选）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RedrawStore.REASONS.forEach { reason ->
                    val active = reason in chosen
                    OrangeFilterChip(
                        label = reason,
                        selected = active,
                        onSelectedChange = { if (it) chosen.add(reason) else chosen.remove(reason) },
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            OrangeTextArea(
                value = note,
                onValueChange = { if (it.length <= 120) note = it },
                label = "补充说明（选填）",
                placeholder = "例如哪里不像、希望怎么重绘",
                minLines = 2,
                maxLines = 4,
                maxLength = 120,
            )

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = {
                        if (state.saveRedraw(target.iconId, target.iconName, target.component, target.appLabel, chosen.toList(), note)) {
                            state.redrawTarget = null
                            state.toast("已加入「反馈」的重绘建议清单")
                        }
                    },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText(if (existing != null) "更新标记" else "加入待反馈", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        if (state.saveRedraw(target.iconId, target.iconName, target.component, target.appLabel, chosen.toList(), note)) {
                            state.redrawTarget = null
                            state.openFeedback(redrawOnly = true)
                        }
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.1f),
                ) {
                    OrangeText("直接发邮件", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }

            if (existing != null) {
                Spacer(Modifier.height(8.dp))
                OrangeButton(
                    onClick = {
                        state.removeRedraw(existing.key())
                        state.redrawTarget = null
                        state.toast("已移除重绘标记")
                    },
                    style = OrangeButtonStyle.Destructive,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("取消这条重绘标记", color = colors.destructive, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun ExportConfirmSheet(
    state: ToastAppState,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    val confirm = state.exportConfirm ?: return
    val target = confirm.format
    val colors = OrangeTheme.colors
    val compat192 = state.vivoCompat192

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.exportConfirm = null },
        title = target.label,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
            Spacer(Modifier.height(10.dp))
            OrangeText(target.formatNote(), fontSize = 13.sp, color = colors.textPrimary)
            if (target == ExportDialog.VIVO) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { state.setVivoCompat192Value(!compat192) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { state.setVivoCompat192Value(it) })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("兼容模式 · 192 px（无额外留边）", fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            Spacer(Modifier.height(8.dp))
            OrangeText(target.scopeHint(), fontSize = 12.sp, color = colors.textSecondary)
            Spacer(Modifier.height(16.dp))
            val resolved = if (target == ExportDialog.VIVO && compat192) ExportDialog.COMPAT else target
            if (target == ExportDialog.APK) {
                OrangeButton(
                    onClick = {
                        state.exportConfirm = null
                        onRequestCreateFile(resolved, false)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("选择保存位置", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrangeButton(
                        onClick = {
                            state.exportConfirm = null
                            onRequestCreateFile(resolved, false)
                        },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText("完整图库", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                    }
                    OrangeButton(
                        onClick = {
                            state.exportConfirm = null
                            onRequestCreateFile(resolved, true)
                        },
                        style = OrangeButtonStyle.Primary,
                        modifier = Modifier.weight(1.3f),
                    ) {
                        OrangeText("仅本机应用", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LocalIconConfirmSheet(state: ToastAppState) {
    val confirm = state.localConfirm ?: return
    val colors = OrangeTheme.colors
    val tone = remember(state.toneProfile) {
        if (state.toneProfile.global.applies("u/")) state.toneProfile.global else null
    }
    val backdrop = remember(state.toneProfile) {
        state.toneProfile.resolveBackdrop("u/")
    }
    val preview by produceState<android.graphics.Bitmap?>(
        initialValue = if (tone == null && backdrop == null) confirm.bitmap else null,
        confirm.bitmap,
        tone?.encode(),
        backdrop?.cacheKey(),
    ) {
        value = if (tone == null && backdrop == null) {
            confirm.bitmap
        } else {
            withContext(Dispatchers.Default) {
                IconTone.applyBitmap(confirm.bitmap, tone, backdrop)
            }
        }
    }
    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.localConfirm = null },
        title = "设为「${confirm.entryLabel}」的图标",
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(G2RoundedCornerShape(20.dp))
                    .then(
                        if (backdrop.useGlassShowcase()) Modifier.background(GlassShowcaseBrush)
                        else Modifier.background(colors.buttonGrayFill),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val bmp = preview
                if (bmp != null && !bmp.isRecycled) {
                    androidx.compose.foundation.Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(104.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { state.localConfirm = null },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("取消", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { state.commitLocalBitmap(confirm) },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("保存图标", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun AppDialogs(state: ToastAppState) {
    val ctx = LocalContext.current
    val exportRes = state.exportResult
    OrangeDialog(
        visible = exportRes != null,
        onDismissRequest = { state.exportResult = null },
        title = if (exportRes?.failed == true) "导出已停止" else "导出完成",
        confirmText = "知道了",
        onConfirm = { state.exportResult = null },
        scrollable = true,
    ) {
        OrangeText(exportRes?.message.orEmpty(), fontSize = 14.sp, color = OrangeTheme.colors.textPrimary)
    }

    val updateData = state.updateDialogData
    val sizeMb = remember(updateData) {
        val bytes = updateData?.optLong("apkSize") ?: 0L
        (bytes + 1048575L) / 1048576L
    }
    OrangeDialog(
        visible = updateData != null,
        onDismissRequest = { state.updateDialogData = null },
        title = "发现新版本 ${updateData?.optString("version").orEmpty()}",
        confirmText = "下载更新 · $sizeMb MB",
        onConfirm = {
            val d = updateData
            state.updateDialogData = null
            if (d != null) state.launchUpdateDownload(d, ctx)
        },
        dismissText = "稍后",
        onDismiss = { state.updateDialogData = null },
        scrollable = true,
    ) {
        OrangeText(updateData?.optString("releaseNotes", "").orEmpty(), fontSize = 14.sp, color = OrangeTheme.colors.textPrimary)
    }
}
