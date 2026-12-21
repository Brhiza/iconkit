package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeText
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
@Composable
internal fun FeedbackPage(
    state: ToastAppState,
    session: FeedbackSession,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onRequestSaveZip: (File) -> Unit,
) {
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
            val preselected = session.preselectedAppIds
            val focused = session.focusedAppId
            when {
                preselected.isNotEmpty() -> allApps.forEach { if (it.id in preselected) add(it.id) }
                focused != null -> if (allApps.any { it.id == focused }) add(focused)
                !session.redrawOnly -> allApps.forEach { if (it.auto || it.toast == null) add(it.id) }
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
                session.preselectedAppIds.isNotEmpty() -> 3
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

    SubPageScaffold(
        title = if (previewDisplay != null) "发送内容预览" else if (session.redrawOnly) "重绘建议" else "反馈中心",
        contentPadding = contentPadding,
        onBack = {
            if (previewDisplay != null) previewDisplay = null
            else if (!busy) onBack()
        },
        trailing = {
            OrangeChip(
                label = if (previewDisplay != null) "返回编辑" else "预览",
                enabled = !busy && (previewDisplay != null || totalSelected > 0),
                minHeight = 32.dp,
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
                    .weight(1f)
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
                modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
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
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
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

@Composable
internal fun InstalledPackPickerPage(
    state: ToastAppState,
    targetApp: CustomUiApps.Entry,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val browsing = state.browsingPackIcons
    val colors = OrangeTheme.colors
    var search by remember(browsing?.first) { mutableStateOf("") }

    SubPageScaffold(
        title = browsing?.first ?: "已安装的图标包",
        contentPadding = contentPadding,
        onBack = {
            if (browsing != null) state.browsingPackIcons = null
            else onBack()
        },
    ) {
        if (browsing == null) {
            val sorted = remember(state.installedPacksMap) {
                state.installedPacksMap.entries.sortedBy { it.value }
            }
            if (sorted.isEmpty()) {
                OrangeText("正在读取已安装的图标包…", fontSize = 13.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 24.dp))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
                ) {
                    items(sorted, key = { it.key }) { (pkg, title) ->
                        OrangeCard(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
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
                modifier = Modifier.fillMaxWidth().weight(1f).orangeOverScroll(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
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
