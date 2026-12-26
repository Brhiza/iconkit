package com.alice.toast

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.orange.ui.OrangeDialog
import com.orange.ui.OrangeFilterChip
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
                    OrangeText("去一键反馈", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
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
internal fun LocalIconConfirmSheet(state: ToastAppState) {
    val confirm = state.localConfirm ?: return
    val colors = OrangeTheme.colors
    val tone = remember(state.toneProfile) {
        state.toneProfile.global.resolveFor("u/")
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
                    .then(if (useDarkShowcase(backdrop, tone)) Modifier else Modifier.background(colors.buttonGrayFill)),
                contentAlignment = Alignment.Center,
            ) {
                val contentBlock: @Composable () -> Unit = {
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
                if (useDarkShowcase(backdrop, tone)) {
                    GlassShowcaseSurface(
                        state = state,
                        allowLiveWindow = false,
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.Center,
                    ) { contentBlock() }
                } else {
                    contentBlock()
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

private const val ASSISTANT_PACKAGE = "com.alice.toast.assistant"
private const val ASSISTANT_IMPORT_ACTION = "com.alice.toast.assistant.ACTION_IMPORT_THEME"

private fun isAssistantInstalled(ctx: Context): Boolean =
    runCatching {
        ctx.packageManager.getPackageInfo(ASSISTANT_PACKAGE, 0)
        true
    }.getOrDefault(false)

@Composable
internal fun AppDialogs(state: ToastAppState) {
    val ctx = LocalContext.current
    val exportRes = state.exportResult
    val canUninstallConflict = exportRes != null && exportRes.needsUninstallConflict
    val canOpenPermission = exportRes != null && exportRes.needsInstallPermission
    val isFeedbackZip = exportRes != null && !exportRes.failed && exportRes.isFeedbackZip
    val canInstallNow = exportRes != null && !exportRes.failed && !exportRes.needsUninstallConflict && !exportRes.needsInstallPermission && !exportRes.isFeedbackZip && exportRes.installApkFile != null
    val canOpenSaved = exportRes != null && !exportRes.failed && !exportRes.isFeedbackZip && exportRes.savedUri != null
    val canOpenWithAssistant = canOpenSaved && exportRes?.isVivoItz == true && remember(exportRes) { isAssistantInstalled(ctx) }
    val confirmLabel = when {
        canUninstallConflict -> "卸载旧自选包"
        canOpenPermission -> "去开启权限"
        isFeedbackZip -> "复制邮箱"
        canInstallNow -> "立即安装"
        canOpenWithAssistant -> "用吐司主题助手应用"
        else -> "知道了"
    }
    val dismissLabel = when {
        canUninstallConflict -> "稍后"
        canOpenPermission -> "稍后"
        isFeedbackZip -> "分享附件"
        canInstallNow -> "知道了"
        canOpenWithAssistant -> "知道了"
        canOpenSaved -> if (exportRes?.savedMime == UpdateProvider.TYPE) "立即安装" else "用其他应用打开"
        else -> null
    }
    OrangeDialog(
        visible = exportRes != null,
        onDismissRequest = {
            if (state.exportResult?.needsUninstallConflict == true) {
                state.pendingInstallApk = null
                state.pendingConflictUninstall = false
            }
            state.exportResult = null
        },
        title = when {
            exportRes?.failed == true -> "导出已停止"
            canUninstallConflict -> "检测到旧自选包冲突"
            isFeedbackZip -> "反馈包已保存"
            else -> "导出完成"
        },
        confirmText = confirmLabel,
        onConfirm = {
            val res = exportRes
            when {
                res?.needsUninstallConflict == true -> {
                    state.exportResult = null
                    try {
                        ctx.startActivity(CustomPack.appDetailsIntent(ctx))
                    } catch (_: Exception) {
                        state.pendingInstallApk = null
                        state.pendingConflictUninstall = false
                        state.toast("无法打开系统卸载界面，请在系统应用管理中搜索「自选」卸载")
                    }
                }
                res?.needsInstallPermission == true -> {
                    state.exportResult = null
                    try {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:${ctx.packageName}"),
                            ),
                        )
                    } catch (_: Exception) {
                        state.toast("请在系统设置中为本应用开启「安装未知应用」后返回")
                    }
                }
                res?.isFeedbackZip == true && !res.failed -> {
                    state.exportResult = null
                    copyFeedbackEmail(ctx, state)
                }
                res?.installApkFile != null -> {
                    state.exportResult = null
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW)
                                .setDataAndType(UpdateProvider.uri(ctx, res.installApkFile), UpdateProvider.TYPE)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        )
                    } catch (_: Exception) {
                        state.toast("无法打开系统安装器，请检查系统安装程序是否可用")
                    }
                }
                canOpenWithAssistant && res?.savedUri != null -> {
                    state.exportResult = null
                    val uri = res.savedUri
                    val mime = res.savedMime ?: "application/octet-stream"
                    val primary = Intent(ASSISTANT_IMPORT_ACTION)
                        .setPackage(ASSISTANT_PACKAGE)
                        .setDataAndType(uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        .apply { clipData = ClipData.newRawUri(null, uri) }
                    try {
                        ctx.startActivity(primary)
                    } catch (_: Exception) {
                        try {
                            ctx.startActivity(
                                Intent(Intent.ACTION_VIEW)
                                    .setPackage(ASSISTANT_PACKAGE)
                                    .setDataAndType(uri, mime)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    .apply { clipData = ClipData.newRawUri(null, uri) },
                            )
                        } catch (_: Exception) {
                            state.toast("无法打开吐司主题助手，请确认已安装最新版本")
                        }
                    }
                }
                else -> state.exportResult = null
            }
        },
        dismissText = dismissLabel,
        onDismiss = if (dismissLabel != null) {
            {
                val res = exportRes
                if (res?.needsUninstallConflict == true) {
                    state.pendingInstallApk = null
                    state.pendingConflictUninstall = false
                }
                state.exportResult = null
                if (isFeedbackZip && res?.savedUri != null) {
                    copyFeedbackEmail(ctx, state, notify = false)
                    try {
                        ctx.startActivity(Feedback.buildShareZipIntent(ctx, res.savedUri))
                    } catch (_: Exception) {
                        state.toast("请手动打开邮箱，将刚保存的 ZIP 作为附件发往 ${Feedback.EMAIL}")
                    }
                } else if (canOpenSaved && !canOpenWithAssistant && res?.savedUri != null) {
                    val mime = res.savedMime ?: "application/octet-stream"
                    try {
                        ctx.startActivity(
                            Intent(Intent.ACTION_VIEW)
                                .setDataAndType(res.savedUri, mime)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        )
                    } catch (_: Exception) {
                        try {
                            val share = Intent(Intent.ACTION_SEND)
                                .setType(mime)
                                .putExtra(Intent.EXTRA_STREAM, res.savedUri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            ctx.startActivity(Intent.createChooser(share, "选择应用打开"))
                        } catch (_: Exception) {
                            state.toast("没有找到可打开此文件的应用，请在文件管理中查看")
                        }
                    }
                }
            }
        } else null,
        scrollable = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OrangeText(exportRes?.message.orEmpty(), fontSize = 14.sp, color = OrangeTheme.colors.textPrimary)
            val redrawKeys = exportRes?.sentRedrawKeys.orEmpty()
            if (isFeedbackZip && redrawKeys.isNotEmpty()) {
                val remainingKeys = redrawKeys.filter { k -> state.redrawItems.any { it.key() == k } }
                if (remainingKeys.isNotEmpty()) {
                    OrangeButton(
                        onClick = {
                            state.removeRedraws(remainingKeys)
                            state.toast("已清空 ${remainingKeys.size} 条重绘记录")
                        },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OrangeText(
                            text = "清空本次已导出的 ${remainingKeys.size} 条重绘记录",
                            color = OrangeTheme.colors.buttonGrayText,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    OrangeDialog(
        visible = state.showClearAllChoicesConfirm && state.choices.isNotEmpty(),
        onDismissRequest = { state.showClearAllChoicesConfirm = false },
        title = "恢复全部自选图标？",
        confirmText = "全部恢复默认",
        onConfirm = {
            state.showClearAllChoicesConfirm = false
            state.clearAllChoices()
        },
        dismissText = "取消",
        onDismiss = { state.showClearAllChoicesConfirm = false },
    ) {
        OrangeText(
            text = "将清除全部 ${state.choices.size} 项手动替换（含本地导入图标），恢复为默认匹配图标。\n\n全局外观、底板、大小、单枚调色和配方不会受到影响。",
            fontSize = 14.sp,
            color = OrangeTheme.colors.textPrimary,
        )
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
