package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.glass.OrangeGlassLevel
import com.orange.glass.orangeGlass
import com.orange.preference.OrangeNavigationPreference
import com.orange.preference.OrangePreferenceCategory
import com.orange.preference.OrangePreferenceDivider
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeLinearProgressIndicator
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import java.util.Locale

/** Persistent floating glass export bar at the bottom of the single-canvas workbench. */
@Composable
internal fun ExportActionBar(
    state: ToastAppState,
    startSafePadding: Dp,
    endSafePadding: Dp,
    bottomSafePadding: Dp,
    onOpenSheet: () -> Unit,
    onQuickExport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OrangeTheme.colors
    val shape = G2RoundedCornerShape(22.dp)
    val preferred = state.preferredExportFormat
    val scopeLabel = if (state.preferredExportDeviceOnly) " · 仅本机" else " · 全量"
    val formatTitle = "${preferred.shortTitle(state.vivoCompat192)}$scopeLabel"
    val summary = state.exportSummary()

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
                    level = OrangeGlassLevel.L2,
                    shape = shape,
                    cornerRadius = 22.dp,
                )
                .padding(horizontal = 12.dp, vertical = 9.dp),
        ) {
            if (state.exportBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OrangeText(
                        text = state.exportStatus,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    OrangeButton(
                        onClick = { state.cancelExport() },
                        style = OrangeButtonStyle.Destructive,
                        minHeight = 34.dp,
                        cornerRadius = 12.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    ) {
                        OrangeText("取消", color = colors.destructive, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OrangeLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(G2RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSheet)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OrangeText(
                                text = formatTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(Modifier.width(4.dp))
                            ToastChevronDownIcon(size = 14.dp, tint = colors.textSecondary)
                        }
                        OrangeText(
                            text = if (state.hasPendingChanges) "有新改动 · $summary" else summary,
                            fontSize = 11.sp,
                            fontWeight = if (state.hasPendingChanges) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (state.hasPendingChanges) colors.primary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OrangeButton(
                        onClick = onQuickExport,
                        style = OrangeButtonStyle.Primary,
                        minHeight = 38.dp,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    ) {
                        OrangeText(
                            text = if (preferred == ExportDialog.APK) {
                                if (state.hasPendingChanges) "安装生效" else "导出并安装"
                            } else {
                                if (state.hasPendingChanges) "导出生效" else "一键导出"
                            },
                            color = colors.onPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** Format picker sheet: APK builds and installs directly; other formats open system SAF save. */
@Composable
internal fun ExportSheet(
    state: ToastAppState,
    onInstallApk: (Boolean) -> Unit,
    onExportFile: (ExportDialog, Boolean) -> Unit,
    onUninstallCustomPack: () -> Unit,
) {
    LaunchedEffect(state.showExportSheet) {
        if (state.showExportSheet) state.refreshInstalledCustomPack()
    }
    if (!state.showExportSheet) return
    val colors = OrangeTheme.colors
    val deviceOnly = state.preferredExportDeviceOnly
    val compat192 = state.vivoCompat192

    fun triggerFile(base: ExportDialog) {
        state.showExportSheet = false
        state.rememberExportPreference(base, deviceOnly)
        onExportFile(state.resolvedExportFormat(base), deviceOnly)
    }

    fun triggerInstallApk() {
        state.showExportSheet = false
        state.rememberExportPreference(ExportDialog.APK, deviceOnly)
        onInstallApk(deviceOnly)
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showExportSheet = false },
        title = "导出与切换格式",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .orangeOverScroll()
                .padding(bottom = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
                Spacer(Modifier.weight(1f))
                OrangeText("点选即开始", fontSize = 11.sp, color = colors.textTertiary)
            }

            Spacer(Modifier.height(12.dp))

            OrangeText(
                text = "导出范围（APK 与主题通用）",
                fontSize = 12.sp,
                color = colors.textSecondary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            OrangeSegmentedTabRow(
                tabs = listOf("仅本机应用（推荐）", "完整图库"),
                selectedIndex = if (deviceOnly) 0 else 1,
                onTabSelected = { state.setPreferredExportDeviceOnlyValue(it == 0) },
                accentSelected = true,
                height = 38.dp,
            )

            Spacer(Modifier.height(12.dp))

            OrangeCard(
                containerColor = colors.primary.copy(alpha = 0.08f),
                contentPadding = PaddingValues(14.dp),
                onClick = { triggerInstallApk() },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToastExportIcon(size = 22.dp, tint = colors.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            OrangeText(
                                text = "个性版 APK · 导出并安装",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            OrangeTag("推荐", tone = OrangeTagTone.Primary)
                        }
                        Spacer(Modifier.height(2.dp))
                        OrangeText(
                            text = if (deviceOnly) {
                                "只打包已安装应用与自选图，自动唤起系统安装"
                            } else {
                                "打包全部图库，自动唤起系统安装「${Product.CUSTOM}」"
                            },
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                state.installedCustomPack?.let { installed ->
                    val hasConflict = installed.conflict != CustomPack.Conflict.NONE
                    OrangeChip(
                        label = if (hasConflict) "卸载冲突自选包" else "卸载已装自选包",
                        selected = hasConflict,
                        minHeight = 30.dp,
                        enabled = !state.exportBusy,
                        onClick = onUninstallCustomPack,
                    )
                }
                OrangeChip(
                    label = "仅另存为 APK 文件",
                    minHeight = 30.dp,
                    enabled = !state.exportBusy,
                    onClick = { triggerFile(ExportDialog.APK) },
                )
            }

            Spacer(Modifier.height(12.dp))

            OrangePreferenceCategory(
                title = "厂商主题",
                footer = "第三方主题包可能触发各厂商系统校验、试用限制或拦截，并非图标包本身问题，请自行搜索对应机型的第三方主题导入教程解决。",
            ) {
                val isFull = state.fullThemeSupport.available && state.exportFullTheme
                if (state.fullThemeSupport.available) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        OrangeSegmentedTabRow(
                            tabs = listOf("完整风格主题", "仅图标（混搭）"),
                            selectedIndex = if (state.exportFullTheme) 0 else 1,
                            onTabSelected = { state.setExportFullThemeValue(it == 0) },
                            accentSelected = true,
                            height = 36.dp,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                                .height(26.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (isFull) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    listOf("交互锁屏", "充电动效", "桌面组件", "深浅配色").forEach { label ->
                                        OrangeTag(text = label, tone = OrangeTagTone.Primary)
                                    }
                                }
                            } else {
                                OrangeText(
                                    text = "仅打包图标资源",
                                    fontSize = 11.sp,
                                    color = colors.textTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    OrangePreferenceDivider()
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { state.setExportDynamicIconsValue(!state.exportDynamicIcons) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(
                        checked = state.exportDynamicIcons,
                        onCheckedChange = { state.setExportDynamicIconsValue(it) },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        OrangeText(
                            text = "包含动态图标（日历 / 时钟 / 天气）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                        )
                        OrangeText(
                            text = state.dynamicSupport.summary(),
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
                OrangePreferenceDivider()
                OrangeNavigationPreference(
                    title = ExportDialog.VIVO.label,
                    summary = when {
                        isFull -> "含壁纸 / 3 模交互锁屏 / 充电动效 / 系统配色 · 热替换生效"
                        compat192 -> "兼容 192 px（无额外留边）· ≤2000 图"
                        else -> "默认 320 px · 自动控容 ≤2000 图"
                    },
                    value = if (state.preferredExportFormat == ExportDialog.VIVO) "当前" else null,
                    leading = { ToastExportIcon(size = 20.dp, tint = colors.primary) },
                    enabled = !state.exportBusy,
                    onClick = { triggerFile(ExportDialog.VIVO) },
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { state.setVivoCompat192Value(!compat192) }
                        .padding(start = 52.dp, end = 14.dp, top = 2.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeCheckbox(checked = compat192, onCheckedChange = { state.setVivoCompat192Value(it) })
                    Spacer(Modifier.width(8.dp))
                    OrangeText("vivo 192 px 兼容模式", fontSize = 12.sp, color = colors.textSecondary)
                }
                val restThemes = listOf(
                    ExportDialog.HUAWEI to if (isFull) "含壁纸 / 动态锁屏 / 全局配色 · 放入 Huawei/Themes" else "完整主题壳，混搭只选「图标」",
                    ExportDialog.HONOR to if (isFull) "含壁纸 / 动态锁屏 / 时钟与记事本 · 自动控容 ≤96 MB" else "完整主题壳，自动控容 ≤96 MB",
                    ExportDialog.XIAOMI to if (isFull) "含 3 模锁屏 / 2×4 双模时钟 / 系统配色" else "完整主题壳，需设计师或工具导入",
                    ExportDialog.OPPO to if (isFull) "含多比例交互锁屏 / 系统配色（仍推荐 APK）" else "ColorOS 12+ 优先建议用 APK",
                )
                restThemes.forEach { (fmt, sub) ->
                    OrangePreferenceDivider()
                    OrangeNavigationPreference(
                        title = fmt.label,
                        summary = sub,
                        value = if (state.preferredExportFormat == fmt) "当前" else null,
                        leading = { ToastExportIcon(size = 20.dp, tint = colors.primary) },
                        enabled = !state.exportBusy,
                        onClick = { triggerFile(fmt) },
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            OrangePreferenceCategory(title = "其他导出") {
                OrangeNavigationPreference(
                    title = ExportDialog.MAGISK.label,
                    summary = "KernelSU / APatch / Magisk 通用",
                    value = if (state.preferredExportFormat == ExportDialog.MAGISK) "当前" else null,
                    leading = { ToastExportIcon(size = 20.dp, tint = colors.primary) },
                    enabled = !state.exportBusy,
                    onClick = { triggerFile(ExportDialog.MAGISK) },
                )
                OrangePreferenceDivider()
                OrangeNavigationPreference(
                    title = ExportDialog.PNG.label,
                    summary = "192 px 透明 PNG 压缩包",
                    value = if (state.preferredExportFormat == ExportDialog.PNG) "当前" else null,
                    leading = { ToastExportIcon(size = 20.dp, tint = colors.primary) },
                    enabled = !state.exportBusy,
                    onClick = { triggerFile(ExportDialog.PNG) },
                )
            }
        }
    }
}

/** Inline icon picker bottom sheet: tap any icon to apply immediately without switching tabs. */
@Composable
internal fun QuickIconPickerSheet(state: ToastAppState) {
    val target = state.quickPickerTarget ?: return
    val colors = OrangeTheme.colors
    var query by remember(target.id) { mutableStateOf("") }
    var mode by remember(target.id) { mutableStateOf(LibraryMode.ORIGINAL) }

    val availableModes = state.availableLibraryModes
    val debouncedQuery by produceState(initialValue = query, key1 = query) {
        if (query.isNotEmpty()) delay(150L)
        value = query
    }
    val q = debouncedQuery.trim().lowercase(Locale.ROOT)
    val labelLower = target.label.lowercase(Locale.ROOT)

    val icons by produceState<List<ToastIconEntry>>(
        initialValue = emptyList(),
        state.library,
        mode,
        q,
        state.favVersion,
    ) {
        value = withContext(Dispatchers.Default) {
            val raw = state.library.filter { icon ->
                state.inLibraryMode(icon, mode) && (q.isEmpty() || icon.keywords.contains(q))
            }
            val sorted = if (q.isNotEmpty()) raw.sortedBy { it.searchRank(q) } else raw
            if (mode != LibraryMode.SMARTISAN) sorted else {
                val seen = HashSet<String>()
                sorted.filter { seen.add(it.original) }
            }
        }
    }

    val suggested = remember(state.library, target.id, labelLower, mode, q) {
        if (q.isNotEmpty() || mode == LibraryMode.FAVORITES || labelLower.isEmpty()) emptyList()
        else state.library.asSequence()
            .filter { !it.officialOnly && (it.nameLower == labelLower || it.nameLower.contains(labelLower) || labelLower.contains(it.nameLower)) }
            .sortedBy { it.searchRank(labelLower) }
            .take(6)
            .toList()
    }

    fun pickIcon(icon: ToastIconEntry, forceOriginal: Boolean = false) {
        val key = if (forceOriginal && icon.original.isNotEmpty()) {
            "s/${icon.original}"
        } else {
            val series = if (mode == LibraryMode.GENERIC || state.enabledSeries.isEmpty()) null else {
                state.seriesIcons.entryFor(icon.id)?.takeIf { it.seriesId in state.enabledSeries }
            }
            if (series != null) "r/${series.targetId}" else "t/${icon.id}"
        }
        state.quickPickerTarget = null
        state.saveChoice(key, targetOverride = target.id, successMessage = "已替换为「${icon.name}」")
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.quickPickerTarget = null },
        title = "为「${target.label}」选图",
    ) {
        OrangeSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "搜索图标、分类或包名",
            useGlass = false,
        )
        Spacer(Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(availableModes, key = { it.name }) { m ->
                OrangeChip(
                    label = m.label,
                    selected = mode == m,
                    minHeight = 30.dp,
                    onClick = { mode = m },
                )
            }
        }

        if (suggested.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            OrangeText("可能匹配", fontSize = 11.sp, color = colors.textSecondary, modifier = Modifier.padding(bottom = 6.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(suggested, key = { "sug_${it.id}" }) { icon ->
                    val key = "t/${icon.id}"
                    val backdrop = state.effectiveBackdropFor(key)
                    val glass = state.needsDarkPreviewFor(key)
                    Column(
                        modifier = Modifier
                            .width(66.dp)
                            .clip(G2RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.08f))
                            .clickable { pickIcon(icon) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .then(if (glass) Modifier.clip(G2RoundedCornerShape(11.dp)) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (glass) {
                                GlassShowcaseSurface(
                                    state = state,
                                    allowLiveWindow = false,
                                    modifier = Modifier.matchParentSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ToastIconImage(
                                        loader = state.iconLoader,
                                        key = key,
                                        tone = state.effectiveToneFor(key),
                                        size = 38.dp,
                                        backdrop = backdrop,
                                    )
                                }
                            } else {
                                ToastIconImage(
                                    loader = state.iconLoader,
                                    key = key,
                                    tone = state.effectiveToneFor(key),
                                    size = 42.dp,
                                    backdrop = backdrop,
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        OrangeText(
                            text = icon.shortLabel,
                            fontSize = 10.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        val useGlassWall = state.effectiveNeedsDarkPreview() &&
            !(mode == LibraryMode.SMARTISAN && !state.effectiveBackdrop().official && !state.effectiveGlobalTone().official)
        val gridShape = G2RoundedCornerShape(16.dp)

        if (icons.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center,
            ) {
                OrangeText(
                    text = if (mode == LibraryMode.FAVORITES) "还没有收藏图标" else "没有找到匹配图标",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                )
            }
        } else {
            val gridContent: @Composable () -> Unit = {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 72.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                        .imePadding()
                        .orangeOverScroll(),
                    contentPadding = PaddingValues(horizontal = if (useGlassWall) 6.dp else 0.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(icons, key = { "pk_${mode}_${it.id}_${it.original}" }) { icon ->
                        val isOrig = state.isOriginalForMode(icon, mode)
                        val series = if (isOrig || mode == LibraryMode.GENERIC || state.enabledSeries.isEmpty()) null else {
                            state.seriesIcons.entryFor(icon.id)?.takeIf { it.seriesId in state.enabledSeries }
                        }
                        val key = when {
                            isOrig && icon.original.isNotEmpty() -> "s/${icon.original}"
                            series != null -> "r/${series.targetId}"
                            else -> "t/${icon.id}"
                        }
                        Column(
                            modifier = Modifier
                                .clip(G2RoundedCornerShape(12.dp))
                                .clickable { pickIcon(icon, forceOriginal = isOrig) }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ToastIconImage(
                                loader = state.iconLoader,
                                key = key,
                                tone = state.effectiveToneFor(key),
                                size = 46.dp,
                                backdrop = state.effectiveBackdropFor(key),
                            )
                            Spacer(Modifier.height(4.dp))
                            OrangeText(
                                text = icon.shortLabel,
                                fontSize = 10.sp,
                                color = if (useGlassWall) Color.White else colors.textPrimary,
                                style = if (useGlassWall) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            if (useGlassWall) {
                GlassShowcaseSurface(
                    state = state,
                    allowLiveWindow = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(gridShape)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), gridShape),
                ) {
                    gridContent()
                }
            } else {
                gridContent()
            }
        }
    }
}

/** Reverse picker sheet: assign any library icon directly to an installed app. */
@Composable
internal fun AssignToAppSheet(state: ToastAppState) {
    val target = state.assignIconTarget ?: return
    val colors = OrangeTheme.colors
    val prefer = Product.SMARTISAN && state.preferOriginals
    var query by remember(target.iconKey) { mutableStateOf("") }
    var pendingOnly by remember(target.iconKey) { mutableStateOf(false) }

    LaunchedEffect(target.iconKey) { state.ensureAppsLoaded() }

    val q = query.trim().lowercase(Locale.ROOT)
    val loaded = state.apps
    val apps = remember(loaded, state.choices, prefer, pendingOnly, q) {
        if (loaded == null) emptyList()
        else loaded.entries.asSequence()
            .filter { !loaded.stale.contains(it.id) }
            .filter { app ->
                val saved = app.id in state.choices
                (!pendingOnly || app.needsAdaptation(saved, prefer)) &&
                    (q.isEmpty() || app.keywords.contains(q))
            }
            .sortedBy { app ->
                val saved = app.id in state.choices
                if (app.needsAdaptation(saved, prefer)) 0 else 1
            }
            .toList()
    }
    val targetBackdrop = state.effectiveBackdropFor(target.iconKey)
    val targetTone = state.effectiveToneFor(target.iconKey)
    val targetGlass = state.needsDarkPreviewFor(target.iconKey)

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.assignIconTarget = null },
        title = "指派给本机应用",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(14.dp))
                .background(colors.pageBackground)
                .border(1.dp, colors.textPrimary.copy(alpha = 0.08f), G2RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .then(if (targetGlass) Modifier.clip(G2RoundedCornerShape(11.dp)) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (targetGlass) {
                    GlassShowcaseSurface(
                        state = state,
                        allowLiveWindow = false,
                        modifier = Modifier.matchParentSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        ToastIconImage(
                            loader = state.iconLoader,
                            key = target.iconKey,
                            tone = targetTone,
                            size = 38.dp,
                            backdrop = targetBackdrop,
                        )
                    }
                } else {
                    ToastIconImage(
                        loader = state.iconLoader,
                        key = target.iconKey,
                        tone = targetTone,
                        size = 42.dp,
                        backdrop = targetBackdrop,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                OrangeText(
                    text = target.iconLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OrangeText(
                    text = "点选下方应用即可替换图标（待适配已置顶）",
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OrangeSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "搜索应用名或包名",
            useGlass = false,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OrangeChip(
                label = "全部",
                selected = !pendingOnly,
                minHeight = 30.dp,
                onClick = { pendingOnly = false },
            )
            OrangeChip(
                label = "仅待适配",
                selected = pendingOnly,
                minHeight = 30.dp,
                onClick = { pendingOnly = true },
            )
        }
        Spacer(Modifier.height(8.dp))

        when {
            state.appsLoading -> {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    OrangeText("正在读取手机应用…", fontSize = 13.sp, color = colors.textSecondary)
                }
            }
            state.appsError != null -> {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrangeText(state.appsError.orEmpty(), fontSize = 13.sp, color = colors.textSecondary)
                        OrangeChip(label = "重新扫描", minHeight = 30.dp, onClick = { state.ensureAppsLoaded(force = true) })
                    }
                }
            }
            apps.isEmpty() -> {
                Box(modifier = Modifier.fillMaxWidth().height(180.dp), contentAlignment = Alignment.Center) {
                    OrangeText(
                        text = if (pendingOnly) "没有待适配应用" else "没有找到匹配应用",
                        fontSize = 13.sp,
                        color = colors.textSecondary,
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 380.dp).imePadding().orangeOverScroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(apps, key = { it.id }) { app ->
                        val saved = app.id in state.choices
                        val currentKey = if (saved) state.choices[app.id] else app.key(prefer, state.enabledSeries)
                        val needs = app.needsAdaptation(saved, prefer)
                        OrangeCard(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            onClick = {
                                state.assignIconTarget = null
                                state.saveChoice(
                                    key = target.iconKey,
                                    targetOverride = app.id,
                                    successMessage = "已将「${target.iconLabel}」应用到「${app.label}」",
                                )
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AppEntryIcon(
                                    state = state,
                                    app = app,
                                    key = currentKey,
                                    tone = state.effectiveToneFor(currentKey),
                                    plainSize = 38.dp,
                                    showcaseSize = 42.dp,
                                    showcaseCorner = 11.dp,
                                    showcaseIconSize = 34.dp,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    OrangeText(
                                        text = app.label,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    OrangeText(
                                        text = app.id,
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                when {
                                    currentKey == target.iconKey -> OrangeTag("当前", tone = OrangeTagTone.Primary)
                                    needs -> OrangeTag("待适配", tone = OrangeTagTone.Destructive)
                                    saved -> OrangeTag("已自选", tone = OrangeTagTone.Primary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
