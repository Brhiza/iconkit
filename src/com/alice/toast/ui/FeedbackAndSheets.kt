package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDialog
import com.orange.ui.OrangeFilterChip
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import com.orange.ui.OrangeTextArea
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
                            state.feedbackSession = FeedbackSession(redrawOnly = true)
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
internal fun FeedbackSheet(
    state: ToastAppState,
    onRequestSaveZip: (File) -> Unit,
) {
    val session = state.feedbackSession ?: return
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(session) { state.ensureAppsLoaded() }

    val allApps = remember(state.apps) {
        state.apps?.entries?.filter { !state.apps!!.stale.contains(it.id) }.orEmpty()
    }
    val allRedraws = state.redrawItems

    val selectedApps = remember(session, allApps) {
        mutableStateListOf<String>().apply {
            val focused = session.focusedAppId
            if (focused != null) {
                if (allApps.any { it.id == focused }) add(focused)
            } else if (!session.redrawOnly) {
                allApps.forEach { if (it.auto || it.toast == null) add(it.id) }
            }
        }
    }
    val selectedRedraws = remember(session, allRedraws) {
        mutableStateListOf<String>().apply { allRedraws.forEach { add(it.key()) } }
    }
    var filter by remember(session) {
        val focusedApp = session.focusedAppId?.let { id -> allApps.firstOrNull { it.id == id } }
        mutableIntStateOf(
            when {
                session.redrawOnly -> 2
                focusedApp != null -> when {
                    focusedApp.toast == null -> 0
                    focusedApp.auto -> 1
                    else -> 3
                }
                allApps.any { it.toast == null } -> 0
                allRedraws.isNotEmpty() -> 2
                else -> 3
            },
        )
    }
    var query by remember { mutableStateOf("") }
    var previewDisplay by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val missingCount = remember(allApps) { allApps.count { it.toast == null } }
    val autoCount = remember(allApps) { allApps.count { it.auto } }
    val q = query.trim().lowercase(Locale.ROOT)
    val tabs = listOf("待适配 $missingCount", "按包名 $autoCount", "重绘 ${allRedraws.size}", "全部 ${allApps.size}")
    val totalSelected = selectedApps.size + selectedRedraws.size

    fun sendFeedback(asZip: Boolean) {
        if (totalSelected == 0 || busy) return
        busy = true
        val appsSnap = allApps.filter { it.id in selectedApps }
        val redrawSnap = allRedraws.filter { it.key() in selectedRedraws }
        val choicesSnap = state.choices.toMap()
        val preferSnap = Product.SMARTISAN && state.preferOriginals
        scope.launch {
            try {
                val packed = withContext(Dispatchers.IO) {
                    val report = Feedback.buildReportJson(ctx, appsSnap, redrawSnap, choicesSnap, preferSnap)
                    Feedback.packZip(ctx, report)
                }
                busy = false
                if (packed.missingIcons > 0) state.toast("${packed.missingIcons} 个入口的原图标读取失败")
                if (asZip) {
                    onRequestSaveZip(packed.file)
                } else {
                    val intent = Feedback.buildMailIntent(ctx, packed.file, appsSnap.size, redrawSnap.size)
                    try { ctx.startActivity(intent) }
                    catch (_: Exception) {
                        state.toast("无法打开邮箱，改为导出 ZIP 文件")
                        onRequestSaveZip(packed.file)
                    }
                }
            } catch (_: Exception) {
                busy = false
                state.toast("反馈打包失败，请检查存储空间")
            }
        }
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { if (!busy) state.feedbackSession = null },
        title = if (previewDisplay != null) "发送内容预览" else if (session.redrawOnly) "重绘建议" else "反馈中心",
        headerTrailing = {
            OrangeChip(
                label = if (previewDisplay != null) "返回" else "预览",
                enabled = !busy && (previewDisplay != null || totalSelected > 0),
                minHeight = 30.dp,
                onClick = {
                    if (previewDisplay != null) {
                        previewDisplay = null
                    } else {
                        busy = true
                        val appsSnap = allApps.filter { it.id in selectedApps }
                        val redrawSnap = allRedraws.filter { it.key() in selectedRedraws }
                        val choicesSnap = state.choices.toMap()
                        val preferSnap = Product.SMARTISAN && state.preferOriginals
                        scope.launch {
                            try {
                                previewDisplay = withContext(Dispatchers.IO) {
                                    val report = Feedback.buildReportJson(ctx, appsSnap, redrawSnap, choicesSnap, preferSnap)
                                    Feedback.buildPreviewText(report)
                                }
                            } catch (_: Exception) {
                                state.toast("生成预览失败，请重试")
                            } finally {
                                busy = false
                            }
                        }
                    }
                },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp)) {
            val activePreview = previewDisplay
            if (activePreview != null) {
                OrangeText(
                    "离线 ZIP，仅含所选入口、重绘原因与对应原图标，不含账号或设备标识。",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 140.dp, max = 340.dp)
                        .clip(G2RoundedCornerShape(14.dp))
                        .background(colors.buttonGrayFill)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    OrangeText(activePreview, fontSize = 11.sp, color = colors.textPrimary)
                }
            } else {
                OrangeSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "搜索应用、包名或图标名",
                    useGlass = false,
                )
                Spacer(Modifier.height(8.dp))
                OrangeScrollableTabRow(
                    tabs = tabs,
                    selectedIndex = filter,
                    onTabSelected = { filter = it },
                    contentPadding = PaddingValues(0.dp),
                )
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 120.dp, max = 330.dp).orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (filter == 2) {
                        val shown = allRedraws.filter {
                            ("${it.iconName} ${it.appLabel} ${it.iconId} ${it.component} ${it.summaryText()}").lowercase(Locale.ROOT).contains(q)
                        }
                        items(shown, key = { it.key() }) { item ->
                            val checked = item.key() in selectedRedraws
                            OrangeCard(
                                containerColor = if (checked) colors.primary.copy(alpha = 0.08f) else colors.cardSurface,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { if (checked) selectedRedraws.remove(item.key()) else selectedRedraws.add(item.key()) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ToastIconImage(state.iconLoader, "t/${item.iconId}", null, 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OrangeText(item.iconName + if (item.appLabel.isEmpty()) "" else " · ${item.appLabel}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        OrangeText(item.summaryText(), fontSize = 11.sp, color = colors.primary)
                                    }
                                    OrangeCheckbox(checked = checked, onCheckedChange = {
                                        if (it) selectedRedraws.add(item.key()) else selectedRedraws.remove(item.key())
                                    })
                                }
                            }
                        }
                    } else {
                        val shown = allApps.filter {
                            val match = filter == 3 || (if (filter == 1) it.auto else it.toast == null)
                            match && it.keywords.contains(q)
                        }
                        items(shown, key = { it.id }) { app ->
                            val checked = app.id in selectedApps
                            OrangeCard(
                                containerColor = if (checked) colors.primary.copy(alpha = 0.08f) else colors.cardSurface,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                onClick = { if (checked) selectedApps.remove(app.id) else selectedApps.add(app.id) },
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val iconKey = state.choices[app.id] ?: app.key(Product.SMARTISAN && state.preferOriginals)
                                    if (iconKey != null) {
                                        ToastIconImage(state.iconLoader, iconKey, null, 36.dp)
                                    } else {
                                        LauncherDrawableImage(app.id, 36.dp, loader = state.iconLoader)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OrangeText(app.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                        OrangeText(
                                            "${Feedback.entryStatus(app)} · ${app.id}",
                                            fontSize = 11.sp,
                                            color = if (app.toast == null) colors.destructive else colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    OrangeCheckbox(checked = checked, onCheckedChange = {
                                        if (it) selectedApps.add(app.id) else selectedApps.remove(app.id)
                                    })
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { sendFeedback(asZip = true) },
                    enabled = totalSelected > 0 && !busy,
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("导出 ZIP", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = { sendFeedback(asZip = false) },
                    enabled = totalSelected > 0 && !busy,
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText(
                        when {
                            busy -> "打包中…"
                            totalSelected == 0 -> "请先勾选条目"
                            else -> "邮件反馈 ($totalSelected)"
                        },
                        color = colors.onPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
internal fun QuickExportSheet(
    state: ToastAppState,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    if (!state.showQuickExportSheet) return
    val colors = OrangeTheme.colors
    val rec = ExportDialog.recommendedForDevice()
    var selected by remember(rec) { mutableStateOf(rec) }
    var compat192 by remember { mutableStateOf(false) }
    val resolved = if (selected == ExportDialog.VIVO && compat192) ExportDialog.COMPAT else selected

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showQuickExportSheet = false },
        title = "导出本机图标",
        headerTrailing = {
            OrangeChip(
                label = "全部格式",
                minHeight = 30.dp,
                onClick = {
                    state.showQuickExportSheet = false
                    state.selectedTab = 2
                },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
            if (rec != ExportDialog.APK) {
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrangeFilterChip(
                        label = "${rec.label}（推荐）",
                        selected = selected == rec,
                        onSelectedChange = { if (it) selected = rec },
                    )
                    OrangeFilterChip(
                        label = "个性版 APK",
                        selected = selected == ExportDialog.APK,
                        onSelectedChange = { if (it) selected = ExportDialog.APK },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OrangeText(selected.formatNote(), fontSize = 13.sp, color = colors.textPrimary)
            if (selected == ExportDialog.VIVO) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { compat192 = !compat192 }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { compat192 = it })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("兼容模式 · 192 px（无额外留边）", fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            Spacer(Modifier.height(14.dp))
            if (selected == ExportDialog.APK) {
                OrangeButton(
                    onClick = {
                        state.showQuickExportSheet = false
                        onRequestCreateFile(ExportDialog.APK, false)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    OrangeText("导出 APK", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OrangeButton(
                        onClick = {
                            state.showQuickExportSheet = false
                            onRequestCreateFile(resolved, false)
                        },
                        style = OrangeButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                    ) {
                        OrangeText("完整图库", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                    }
                    OrangeButton(
                        onClick = {
                            state.showQuickExportSheet = false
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
internal fun ExportConfirmSheet(
    state: ToastAppState,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    val confirm = state.exportConfirm ?: return
    val target = confirm.format
    val colors = OrangeTheme.colors
    var compat192 by remember(target) { mutableStateOf(false) }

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
                    modifier = Modifier.fillMaxWidth().clickable { compat192 = !compat192 }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { compat192 = it })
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
internal fun InstalledPackPickerSheet(state: ToastAppState) {
    val targetApp = state.installedPacksForTarget ?: return
    val browsing = state.browsingPackIcons
    val colors = OrangeTheme.colors
    var search by remember(browsing?.first) { mutableStateOf("") }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = {
            state.browsingPackIcons = null
            state.installedPacksForTarget = null
        },
        title = browsing?.first ?: "已安装的图标包",
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 480.dp)) {
            if (browsing == null) {
                val sorted = remember(state.installedPacksMap) {
                    state.installedPacksMap.entries.sortedBy { it.value }
                }
                if (sorted.isEmpty()) {
                    OrangeText("正在读取已安装的图标包…", fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 24.dp))
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(sorted, key = { it.key }) { (pkg, title) ->
                            OrangeCard(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                onClick = { state.openPackIcons(pkg, title, targetApp) },
                            ) {
                                OrangeText(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                OrangeText(pkg, fontSize = 11.sp, color = colors.textSecondary)
                            }
                        }
                    }
                }
            } else {
                val (_, pack) = browsing
                val names = remember(pack, search) {
                    val q = search.trim().lowercase(Locale.ROOT)
                    pack.names.filter { it.lowercase(Locale.ROOT).contains(q) }
                }
                OrangeSearchBar(query = search, onQueryChange = { search = it }, placeholder = "搜索图标资源名", useGlass = false)
                Spacer(Modifier.height(8.dp))
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 340.dp).orangeOverScroll(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(names, key = { it }) { name ->
                        Column(
                            modifier = Modifier
                                .clip(G2RoundedCornerShape(10.dp))
                                .clickable {
                                    state.pickPackIcon(pack, name, targetApp)
                                }
                                .padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PackPreviewImage(state.iconLoader, pack, name, 48.dp)
                            OrangeText(name, fontSize = 10.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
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
                    .background(colors.buttonGrayFill),
                contentAlignment = Alignment.Center,
            ) {
                val tone = if (state.toneProfile.global.applies("u/")) state.toneProfile.global else null
                androidx.compose.foundation.Image(
                    bitmap = confirm.bitmap.asImageBitmap(),
                    contentDescription = null,
                    colorFilter = toastColorFilter(tone),
                    modifier = Modifier.size(104.dp),
                )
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
