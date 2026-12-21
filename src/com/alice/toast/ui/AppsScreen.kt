package com.alice.toast

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeTwoPaneLayout
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeEmptyState
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import java.util.Locale

@Composable
internal fun AppsScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onRequestExportApk: () -> Unit,
    onPickImageFile: (CustomUiApps.Entry) -> Unit,
) {
    val isExpanded = OrangeTheme.windowInfo.useTwoPaneLayout

    OrangeTwoPaneLayout(
        showDetailOnCompact = false,
        maxMasterWidth = 420.dp,
        masterPane = {
            AppsMasterPane(
                state = state,
                contentPadding = contentPadding,
                onRequestExportApk = onRequestExportApk,
                onSelectApp = { app ->
                    if (state.exportBusy) {
                        state.toast("正在导出中，请先等待完成或取消")
                    } else {
                        state.selectedApp = app
                        if (!isExpanded) state.showAppDetailSheet = true
                    }
                },
            )
        },
        detailPane = {
            val selected = state.selectedApp
            val layoutDir = LocalLayoutDirection.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = contentPadding.calculateTopPadding(),
                        end = contentPadding.calculateEndPadding(layoutDir) + 16.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        AppDetailPanel(
                            state = state,
                            app = selected,
                            onPickImageFile = onPickImageFile,
                            onDismiss = null,
                        )
                    }
                } else {
                    OrangeEmptyState(
                        title = "选择一个本机应用",
                        description = "查看当前图标、替换为图库或导入图片、单枚微调及提交重绘建议。",
                        icon = { ToastAppsIcon(size = 32.dp, tint = OrangeTheme.colors.textTertiary) },
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppsMasterPane(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onRequestExportApk: () -> Unit,
    onSelectApp: (CustomUiApps.Entry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val loaded = state.apps
    val prefer = Product.SMARTISAN && state.preferOriginals
    val choices = state.choices
    val q = state.appsQuery.trim().lowercase(Locale.ROOT)
    var multiSelect by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val (visible, counts) = remember(loaded, prefer, choices, state.appsFilter, q) {
        if (loaded == null) return@remember emptyList<CustomUiApps.Entry>() to intArrayOf(0, 0, 0, choices.size)
        var pending = 0
        var automatic = 0
        val out = ArrayList<CustomUiApps.Entry>()
        for (app in loaded.entries) {
            val saved = app.id in choices
            val needs = !saved && app.toast == null && !(prefer && app.original != null)
            if (needs) pending++
            val byPkg = app.byPackage(prefer) && !saved
            if (byPkg) automatic++
            val pass = when (state.appsFilter) {
                1 -> needs
                2 -> byPkg
                3 -> saved
                else -> true
            }
            if (pass && app.keywords.contains(q)) out.add(app)
        }
        out to intArrayOf(loaded.entries.size, pending, automatic, choices.size)
    }

    val tabs = listOf(
        "全部 ${counts[0]}",
        "待适配 ${counts[1]}",
        "按包名 ${counts[2]}",
        "已自选 ${counts[3]}",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDir) + 16.dp,
                end = if (OrangeTheme.windowInfo.useTwoPaneLayout) 12.dp else contentPadding.calculateEndPadding(layoutDir) + 16.dp,
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                OrangeText(
                    "本机应用",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OrangeText(
                    text = when {
                        state.appsLoading -> "正在核对桌面启动入口…"
                        loaded != null -> "共 ${counts[0]} 个入口 · 待适配 ${counts[1]}"
                        else -> "打开后自动扫描"
                    },
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val highlightFeedback = counts[1] > 0 || counts[2] > 0 || state.redrawItems.isNotEmpty()
            val highlightExport = state.hasPendingChanges || choices.isNotEmpty()
            if (multiSelect) {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(G2RoundedCornerShape(10.dp))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .clickable {
                            multiSelect = false
                            selectedIds.clear()
                        }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrangeText(
                        text = "取消",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                        maxLines = 1,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(G2RoundedCornerShape(10.dp))
                        .background(if (highlightFeedback) colors.primary.copy(alpha = 0.12f) else colors.buttonGrayFill)
                        .clickable(enabled = !state.exportBusy) {
                            state.openFeedback(redrawOnly = false)
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrangeText(
                        text = "反馈",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (highlightFeedback) colors.primary else colors.textPrimary,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(G2RoundedCornerShape(10.dp))
                        .background(if (highlightExport) colors.primary else colors.buttonGrayFill)
                        .clickable(enabled = !state.exportBusy, onClick = onRequestExportApk)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrangeText(
                        text = if (state.exportBusy) "导出中" else "导出",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (highlightExport) colors.onPrimary else colors.textPrimary,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(G2RoundedCornerShape(10.dp))
                        .background(colors.buttonGrayFill)
                        .clickable(enabled = !state.appsLoading) { state.ensureAppsLoaded(force = true) },
                    contentAlignment = Alignment.Center,
                ) {
                    ToastRefreshIcon(size = 17.dp, tint = colors.textPrimary)
                }
            }
        }

        if (state.exportBusy) {
            ExportProgressCard(state, horizontalPadding = 0.dp)
            Spacer(Modifier.height(8.dp))
        }

        OrangeSearchBar(
            query = state.appsQuery,
            onQueryChange = { state.appsQuery = it },
            placeholder = "搜索应用名、包名或启动类",
            useGlass = true,
        )

        Spacer(Modifier.height(8.dp))

        OrangeScrollableTabRow(
            tabs = tabs,
            selectedIndex = state.appsFilter,
            onTabSelected = { state.appsFilter = it },
            contentPadding = PaddingValues(horizontal = 0.dp),
        )

        Spacer(Modifier.height(8.dp))

        when {
            state.appsLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeText("正在读取手机应用…", fontSize = 14.sp, color = colors.textSecondary)
                }
            }
            state.appsError != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = "应用列表读取失败",
                        description = state.appsError,
                        actionText = "重新扫描",
                        onAction = { state.ensureAppsLoaded(force = true) },
                    )
                }
            }
            visible.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = "没有符合条件的应用",
                        description = if (q.isNotEmpty()) "试试其他关键词。" else "切换筛选标签查看全部应用。",
                        icon = { ToastAppsIcon(size = 28.dp, tint = colors.textTertiary) },
                    )
                }
            }
            else -> {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .orangeOverScroll(),
                        contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + (if (multiSelect) 76.dp else 18.dp)),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visible, key = { it.id }) { app ->
                            val saved = app.id in choices
                            val seriesHit = !saved && app.isSeriesReplaced(state.enabledSeries)
                            val key = if (saved) choices[app.id] else app.key(prefer, state.enabledSeries)
                            val tone = state.toneProfile.resolve(key)
                            val hasOverride = state.toneProfile.hasOverride(key)
                            val markedRedraw = key != null && key.startsWith("t/") && state.hasRedraw(key.substring(2))
                            val isSelected = state.selectedApp?.id == app.id && OrangeTheme.windowInfo.useTwoPaneLayout
                            val isChecked = app.id in selectedIds

                            OrangeCard(
                                containerColor = when {
                                    multiSelect && isChecked -> colors.primary.copy(alpha = 0.09f)
                                    isSelected -> colors.primary.copy(alpha = 0.08f)
                                    else -> colors.cardSurface
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.combinedClickable(
                                    onClick = {
                                        if (multiSelect) {
                                            if (isChecked) selectedIds.remove(app.id) else selectedIds.add(app.id)
                                        } else {
                                            onSelectApp(app)
                                        }
                                    },
                                    onLongClick = {
                                        if (!multiSelect) {
                                            multiSelect = true
                                            selectedIds.clear()
                                            selectedIds.add(app.id)
                                        }
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (key != null) {
                                        val appBackdrop = state.toneProfile.resolveBackdrop(key)
                                        if (appBackdrop.useGlassShowcase()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(50.dp)
                                                    .clip(G2RoundedCornerShape(14.dp))
                                                    .background(GlassShowcaseBrush),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                ToastIconImage(
                                                    loader = state.iconLoader,
                                                    key = key,
                                                    tone = tone,
                                                    size = 42.dp,
                                                    backdrop = appBackdrop,
                                                )
                                            }
                                        } else {
                                            ToastIconImage(
                                                loader = state.iconLoader,
                                                key = key,
                                                tone = tone,
                                                size = 46.dp,
                                                backdrop = appBackdrop,
                                            )
                                        }
                                    } else {
                                        LauncherDrawableImage(
                                            component = app.id,
                                            size = 46.dp,
                                            loader = state.iconLoader,
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        OrangeText(
                                            text = app.label,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                        )
                                        OrangeText(
                                            text = app.id,
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(Modifier.height(5.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            when {
                                                key == null -> OrangeTag("待适配", tone = OrangeTagTone.Destructive)
                                                saved -> OrangeTag(
                                                    if (key.startsWith("u/")) "导入图标" else if (key.startsWith("s/")) "自选 · 原版" else "已自选",
                                                    tone = OrangeTagTone.Primary,
                                                )
                                                seriesHit -> OrangeTag("系列 · ${app.seriesName}", tone = OrangeTagTone.Primary)
                                                app.byPackage(prefer) -> OrangeTag("按包名", tone = OrangeTagTone.Neutral)
                                                key.startsWith("s/") -> OrangeTag("锤子原版", tone = OrangeTagTone.Neutral)
                                                else -> OrangeTag("吐司原创", tone = OrangeTagTone.Success)
                                            }
                                            if (hasOverride) OrangeTag("已微调", tone = OrangeTagTone.Primary)
                                            if (markedRedraw) OrangeTag("待重绘", tone = OrangeTagTone.Destructive)
                                        }
                                    }
                                    if (multiSelect) {
                                        Spacer(Modifier.width(8.dp))
                                        OrangeCheckbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked && app.id !in selectedIds) selectedIds.add(app.id)
                                                else if (!checked) selectedIds.remove(app.id)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (multiSelect) {
                        OrangeCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(bottom = contentPadding.calculateBottomPadding() + 10.dp),
                            containerColor = colors.cardSurface,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OrangeText(
                                    text = "已选 ${selectedIds.size} 款",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                                OrangeButton(
                                    onClick = {
                                        selectedIds.clear()
                                        visible.forEach { if (it.toast == null) selectedIds.add(it.id) }
                                    },
                                    style = OrangeButtonStyle.Secondary,
                                    minHeight = 34.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    OrangeText("全选待适配", fontSize = 12.sp, color = colors.buttonGrayText)
                                }
                                OrangeButton(
                                    onClick = {
                                        val snap = selectedIds.toSet()
                                        multiSelect = false
                                        selectedIds.clear()
                                        state.openFeedback(redrawOnly = false, preselectedAppIds = snap)
                                    },
                                    enabled = selectedIds.isNotEmpty(),
                                    style = OrangeButtonStyle.Primary,
                                    minHeight = 34.dp,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                ) {
                                    OrangeText("申请适配", fontSize = 12.sp, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppDetailPanel(
    state: ToastAppState,
    app: CustomUiApps.Entry,
    onPickImageFile: (CustomUiApps.Entry) -> Unit,
    onDismiss: (() -> Unit)?,
) {
    val colors = OrangeTheme.colors
    val saved = app.id in state.choices
    val isStale = state.apps?.stale?.contains(app.id) == true
    val seriesHit = !saved && app.isSeriesReplaced(state.enabledSeries)
    val key = if (saved) state.choices[app.id] else app.key(Product.SMARTISAN && state.preferOriginals, state.enabledSeries)
    val tone = state.toneProfile.resolve(key)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (key != null) {
                val appDetailBackdrop = state.toneProfile.resolveBackdrop(key)
                if (appDetailBackdrop.useGlassShowcase()) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(G2RoundedCornerShape(16.dp))
                            .background(GlassShowcaseBrush),
                        contentAlignment = Alignment.Center,
                    ) {
                        ToastIconImage(
                            loader = state.iconLoader,
                            key = key,
                            tone = tone,
                            size = 52.dp,
                            backdrop = appDetailBackdrop,
                        )
                    }
                } else {
                    ToastIconImage(
                        loader = state.iconLoader,
                        key = key,
                        tone = tone,
                        size = 56.dp,
                        backdrop = appDetailBackdrop,
                    )
                }
            } else {
                LauncherDrawableImage(
                    component = app.id,
                    size = 56.dp,
                    loader = state.iconLoader,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (onDismiss == null) {
                    OrangeText(app.label, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
                OrangeText(
                    app.id,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(5.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    when {
                        key == null -> OrangeTag("待适配", tone = OrangeTagTone.Destructive)
                        saved -> OrangeTag(
                            if (key.startsWith("u/")) "导入图标" else if (key.startsWith("s/")) "自选 · 原版" else "已自选",
                            tone = OrangeTagTone.Primary,
                        )
                        seriesHit -> OrangeTag("系列 · ${app.seriesName}", tone = OrangeTagTone.Primary)
                        app.byPackage(Product.SMARTISAN && state.preferOriginals) -> OrangeTag("按包名", tone = OrangeTagTone.Neutral)
                        key.startsWith("s/") -> OrangeTag("锤子原版", tone = OrangeTagTone.Neutral)
                        else -> OrangeTag("吐司原创", tone = OrangeTagTone.Success)
                    }
                    if (key != null && state.toneProfile.hasOverride(key)) OrangeTag("已微调", tone = OrangeTagTone.Primary)
                    if (key != null && key.startsWith("t/") && state.hasRedraw(key.substring(2))) {
                        OrangeTag("待重绘", tone = OrangeTagTone.Destructive)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        if (isStale) {
            OrangeCard(contentPadding = PaddingValues(16.dp)) {
                OrangeText(
                    text = "此应用已卸载或入口已变更，可移除保存的旧自选。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                )
                if (saved) {
                    Spacer(Modifier.height(10.dp))
                    OrangeButton(
                        onClick = {
                            onDismiss?.invoke()
                            state.removeChoice(app)
                        },
                        style = OrangeButtonStyle.Destructive,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OrangeText("移除旧自选", color = colors.destructive, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else {
            OrangeText("更换图标", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(bottom = 8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReplaceSourceTile("图库", Modifier.weight(1f), { ToastGridIcon(size = 20.dp, tint = colors.primary) }) {
                    onDismiss?.invoke()
                    state.startChoosingForApp(app)
                }
                ReplaceSourceTile("原图", Modifier.weight(1f), { ToastRestoreIcon(size = 20.dp, tint = colors.primary) }) {
                    onDismiss?.invoke()
                    state.readAppIconForChoice(app)
                }
                ReplaceSourceTile("相册", Modifier.weight(1f), { ToastImageIcon(size = 20.dp, tint = colors.primary) }) {
                    onDismiss?.invoke()
                    onPickImageFile(app)
                }
                ReplaceSourceTile("图标包", Modifier.weight(1f), { ToastAppsIcon(size = 20.dp, tint = colors.primary) }) {
                    onDismiss?.invoke()
                    state.loadInstalledPacks(app)
                }
            }

            Spacer(Modifier.height(12.dp))
            OrangeCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                var needsDivider = false
                if (key != null) {
                    needsDivider = true
                    val singleTuned = state.toneProfile.hasOverride(key)
                    OrangeListItem(
                        title = if (singleTuned) "微调此图标 · 已单独调整" else "微调此图标",
                        leading = { ToastTuneIcon(size = 20.dp, tint = colors.primary) },
                        showChevron = true,
                        onClick = {
                            onDismiss?.invoke()
                            state.singleToneTarget = SingleToneTarget(key, app.label)
                        },
                    )
                }
                if (key != null && key.startsWith("t/")) {
                    if (needsDivider) OrangeDivider(startIndent = 52.dp)
                    needsDivider = true
                    val toastId = key.substring(2)
                    val marked = state.hasRedraw(toastId)
                    OrangeListItem(
                        title = if (marked) "不满意 · 已标记重绘" else "不满意 · 建议重绘",
                        leading = { ToastRedrawIcon(size = 20.dp, tint = colors.destructive) },
                        showChevron = true,
                        onClick = {
                            onDismiss?.invoke()
                            state.redrawTarget = RedrawTarget(toastId, state.labelForKey(key), app.id, app.label)
                        },
                    )
                }
                if (app.toast == null || app.auto) {
                    if (needsDivider) OrangeDivider(startIndent = 52.dp)
                    needsDivider = true
                    OrangeListItem(
                        title = "提交适配反馈",
                        subtitle = if (app.toast == null) null else "仅按包名匹配，可补充精确入口",
                        leading = { ToastFeedbackIcon(size = 20.dp, tint = colors.primary) },
                        showChevron = true,
                        onClick = {
                            onDismiss?.invoke()
                            state.openFeedback(redrawOnly = false, focusedAppId = app.id)
                        },
                    )
                }
                if (saved) {
                    if (needsDivider) OrangeDivider(startIndent = 52.dp)
                    OrangeListItem(
                        title = "恢复默认图标",
                        leading = { ToastTrashIcon(size = 20.dp, tint = colors.destructive) },
                        showChevron = true,
                        onClick = {
                            onDismiss?.invoke()
                            state.removeChoice(app)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplaceSourceTile(
    label: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    Column(
        modifier = modifier
            .clip(G2RoundedCornerShape(14.dp))
            .background(colors.buttonGrayFill)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        Spacer(Modifier.height(4.dp))
        OrangeText(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
            maxLines = 1,
        )
    }
}
