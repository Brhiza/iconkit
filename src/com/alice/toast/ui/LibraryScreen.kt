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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeTwoPaneLayout
import com.orange.ui.OrangeBannerTip
import com.orange.ui.OrangeBannerTone
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeEmptyState
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun LibraryScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickForLauncher: (ToastIconEntry) -> Unit,
) {
    val windowInfo = OrangeTheme.windowInfo
    val isExpanded = windowInfo.useTwoPaneLayout && !state.picking && state.choosingTarget == null

    OrangeTwoPaneLayout(
        showDetailOnCompact = false,
        maxMasterWidth = 480.dp,
        masterPane = {
            LibraryMasterPane(
                state = state,
                contentPadding = contentPadding,
                onIconClick = { icon ->
                    if (state.picking) {
                        onPickForLauncher(icon)
                    } else {
                        state.selectedIcon = icon
                        if (!isExpanded) state.showIconDetailSheet = true
                    }
                },
            )
        },
        detailPane = {
            val selected = state.selectedIcon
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
                if (selected != null && !state.picking && state.choosingTarget == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        IconDetailPanel(
                            state = state,
                            icon = selected,
                            onDismiss = null,
                        )
                    }
                } else if (!state.picking && state.choosingTarget == null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        AppearanceQuickPane(state)
                    }
                } else {
                    OrangeEmptyState(
                        title = "选择一枚图标查看详情",
                        description = "可在右侧直接确认选图。",
                        icon = { ToastGridIcon(size = 32.dp, tint = OrangeTheme.colors.textTertiary) },
                    )
                }
            }
        },
    )
}

@Composable
private fun LibraryMasterPane(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onIconClick: (ToastIconEntry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val categories = remember(state.library, state.libraryMode, state.favVersion) {
        state.availableCategories()
    }
    val safeCatIndex = categories.indexOf(state.librarySection).coerceAtLeast(0)
    val effectiveSection = categories.getOrElse(safeCatIndex) { TOAST_ALL }
    LaunchedEffect(effectiveSection, state.librarySection) {
        if (effectiveSection != state.librarySection) {
            state.librarySection = effectiveSection
        }
    }
    val items = remember(state.library, state.libraryMode, effectiveSection, state.libraryQuery, state.favVersion) {
        state.filteredLibrary(effectiveSection)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDir) + 16.dp,
                end = if (OrangeTheme.windowInfo.useTwoPaneLayout) 12.dp else contentPadding.calculateEndPadding(layoutDir) + 16.dp,
            ),
    ) {
        if (state.choosingTarget != null) {
            Spacer(Modifier.height(6.dp))
            OrangeBannerTip(
                message = "正在为「${state.choosingLabel.orEmpty()}」选图",
                tone = OrangeBannerTone.Warning,
                actionText = "取消",
                onAction = { state.cancelChoosing() },
            )
            Spacer(Modifier.height(6.dp))
        }

        // Compact header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToastIconImage(
                loader = state.iconLoader,
                key = "t/toast_self",
                tone = null,
                size = 34.dp,
            )
            Spacer(Modifier.width(10.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrangeText(
                    text = Product.NAME,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(6.dp))
                Row(
                    modifier = Modifier
                        .clip(G2RoundedCornerShape(8.dp))
                        .then(
                            if (!state.picking) {
                                Modifier.clickable(enabled = !state.checkingUpdate) {
                                    state.checkUpdates(manual = true)
                                }
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeText(
                        text = if (state.checkingUpdate) "检查中…" else "v${state.versionName}",
                        fontSize = 12.sp,
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                    if (state.hasPendingUpdateReminder && !state.picking) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.primary),
                        )
                    }
                }
            }
            if (state.redrawItems.isNotEmpty() && !state.picking && state.choosingTarget == null) {
                Box(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(G2RoundedCornerShape(10.dp))
                        .background(colors.destructive.copy(alpha = 0.12f))
                        .clickable { state.feedbackSession = FeedbackSession(redrawOnly = true) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    OrangeText(
                        text = "重绘 ${state.redrawItems.size}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.destructive,
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            OrangeTag(
                text = if (state.libraryLoading) "读取中" else "${items.size} 枚",
                tone = OrangeTagTone.Neutral,
            )
        }

        if (state.exportBusy) {
            ExportProgressCard(state, horizontalPadding = 0.dp)
            Spacer(Modifier.height(8.dp))
        }

        val modes = state.availableLibraryModes
        val selectedModeIdx = modes.indexOf(state.libraryMode).coerceAtLeast(0)
        OrangeSegmentedTabRow(
            tabs = modes.map { it.label },
            selectedIndex = selectedModeIdx,
            onTabSelected = { next ->
                state.libraryMode = modes[next]
                state.librarySection = TOAST_ALL
            },
            accentSelected = true,
        )

        Spacer(Modifier.height(10.dp))

        OrangeSearchBar(
            query = state.libraryQuery,
            onQueryChange = { state.libraryQuery = it },
            placeholder = "搜索应用、分类或包名",
            useGlass = true,
        )

        if (categories.size > 1) {
            Spacer(Modifier.height(8.dp))
            OrangeScrollableTabRow(
                tabs = categories,
                selectedIndex = safeCatIndex,
                onTabSelected = { idx -> state.librarySection = categories[idx] },
                contentPadding = PaddingValues(horizontal = 0.dp),
            )
        }

        if (Product.SMARTISAN && state.libraryMode == LibraryMode.SMARTISAN) {
            Spacer(Modifier.height(8.dp))
            OrangeBannerTip(
                message = TOAST_COPYRIGHT,
                tone = OrangeBannerTone.Info,
            )
        }

        Spacer(Modifier.height(6.dp))

        when {
            state.libraryLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeText("正在读取图标…", color = colors.textSecondary, fontSize = 14.sp)
                }
            }
            state.libraryError != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = "图标读取失败",
                        description = state.libraryError,
                        actionText = "重试",
                        onAction = { state.loadLibraryAsync() },
                    )
                }
            }
            items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = if (state.libraryMode == LibraryMode.FAVORITES) "还没有收藏图标" else "没有找到图标",
                        description = if (state.libraryMode == LibraryMode.FAVORITES) "点开任意图标即可收藏到这里。" else "试试切换分类或更换关键词。",
                        icon = { ToastGridIcon(size = 28.dp, tint = colors.textTertiary) },
                    )
                }
            }
            else -> {
                val showOverview = !state.picking &&
                    state.choosingTarget == null &&
                    state.libraryMode == LibraryMode.ORIGINAL &&
                    effectiveSection == TOAST_ALL &&
                    state.libraryQuery.isBlank()
                val useGlassWall = state.toneProfile.backdrop.useGlassShowcase() &&
                    !(state.libraryMode == LibraryMode.SMARTISAN && !state.toneProfile.backdrop.official)

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 78.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (useGlassWall) {
                                Modifier
                                    .clip(G2RoundedCornerShape(22.dp))
                                    .background(GlassShowcaseBrush)
                            } else {
                                Modifier
                            },
                        )
                        .orangeOverScroll(),
                    contentPadding = PaddingValues(
                        start = if (useGlassWall) 8.dp else 0.dp,
                        end = if (useGlassWall) 8.dp else 0.dp,
                        top = if (useGlassWall) 10.dp else 6.dp,
                        bottom = contentPadding.calculateBottomPadding() + 18.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (showOverview) {
                        item(key = "home_overview", span = { GridItemSpan(maxLineSpan) }) {
                            HomeOverviewCard(state)
                        }
                    }
                    if (!state.picking && state.choosingTarget == null) {
                        item(key = "appearance_quick_bar", span = { GridItemSpan(maxLineSpan) }) {
                            AppearanceQuickBar(state)
                        }
                    }
                    items(items, key = { "${state.libraryMode}:${it.officialOnly}:${it.id}:${it.original}" }) { icon ->
                        val isOrig = state.isOriginal(icon)
                        val key = state.libraryPreviewKey(icon)
                        val tone = state.toneProfile.resolve(key)
                        val hasOverride = state.toneProfile.hasOverride(key)
                        val markedRedraw = !isOrig && state.hasRedraw(icon.id)
                        val isSelected = state.selectedIcon?.id == icon.id && OrangeTheme.windowInfo.useTwoPaneLayout

                        Column(
                            modifier = Modifier
                                .clip(G2RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) {
                                        if (useGlassWall) Color.White.copy(alpha = 0.16f) else colors.primary.copy(alpha = 0.12f)
                                    } else {
                                        Color.Transparent
                                    },
                                )
                                .clickable { onIconClick(icon) }
                                .padding(horizontal = 4.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                                ToastIconImage(
                                    loader = state.iconLoader,
                                    key = key,
                                    tone = tone,
                                    size = 54.dp,
                                    backdrop = state.toneProfile.resolveBackdrop(key),
                                )
                                if (markedRedraw || hasOverride) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (markedRedraw) colors.destructive else colors.primary),
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            OrangeText(
                                text = icon.shortLabel,
                                fontSize = 11.sp,
                                color = if (useGlassWall) Color.White else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeOverviewCard(state: ToastAppState) {
    val colors = OrangeTheme.colors
    val totalIcons = remember(state.library) { state.library.count { !it.officialOnly } }
    val preferOriginals = Product.SMARTISAN && state.preferOriginals
    val pendingCount = remember(state.apps, state.choices, preferOriginals) {
        state.apps?.entries?.count {
            it.id !in state.choices && it.toast == null && !(preferOriginals && it.original != null)
        }
    }
    val hasRedraws = state.redrawItems.isNotEmpty()

    OrangeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OverviewStatCell(
                value = totalIcons.toString(),
                label = "图标总计",
                valueColor = colors.textPrimary,
                modifier = Modifier.weight(1f),
                onClick = null,
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(colors.textTertiary.copy(alpha = 0.2f)),
            )
            OverviewStatCell(
                value = pendingCount?.toString() ?: "…",
                label = "本机待适配",
                valueColor = if ((pendingCount ?: 0) > 0) colors.destructive else colors.textPrimary,
                modifier = Modifier.weight(1f),
                onClick = { state.openAppsFiltered(1) },
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(24.dp)
                    .background(colors.textTertiary.copy(alpha = 0.2f)),
            )
            if (hasRedraws) {
                OverviewStatCell(
                    value = state.redrawItems.size.toString(),
                    label = "待重绘",
                    valueColor = colors.destructive,
                    modifier = Modifier.weight(1f),
                    onClick = { state.feedbackSession = FeedbackSession(redrawOnly = true) },
                )
            } else {
                OverviewStatCell(
                    value = state.choices.size.toString(),
                    label = "已自选",
                    valueColor = if (state.choices.isNotEmpty()) colors.primary else colors.textPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { state.openAppsFiltered(3) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OverviewActionButton(
                label = "申请适配",
                highlighted = true,
                enabled = !state.exportBusy,
                modifier = Modifier.weight(1f),
                icon = { ToastFeedbackIcon(size = 14.dp, tint = colors.primary) },
                onClick = { state.feedbackSession = FeedbackSession(redrawOnly = false) },
            )
            OverviewActionButton(
                label = if (state.exportBusy) "导出中" else "快速导出",
                highlighted = false,
                enabled = !state.exportBusy,
                modifier = Modifier.weight(1f),
                icon = { ToastExportIcon(size = 14.dp, tint = colors.textPrimary) },
                onClick = { state.showQuickExportSheet = true },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceQuickBar(state: ToastAppState) {
    val backdrop = state.toneProfile.backdrop
    val global = state.toneProfile.global
    val overrideCount = state.toneProfile.overrideCount()
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OrangeChip(
            label = if (backdrop.isEnabled) "底板 · ${backdrop.styleName()}" else "底板",
            selected = backdrop.isEnabled,
            enabled = !state.exportBusy,
            minHeight = 32.dp,
            onClick = { state.openAppearance(AppearanceTab.BACKDROP) },
        )
        OrangeChip(
            label = if (global.isDefault) "调色" else "调色 · ${shortToneLabel(global)}",
            selected = !global.isDefault,
            enabled = !state.exportBusy,
            minHeight = 32.dp,
            onClick = { state.openAppearance(AppearanceTab.TONE) },
        )
        if (!state.seriesIcons.isEmpty()) {
            OrangeChip(
                label = if (state.enabledSeries.isEmpty()) "系列" else "系列 · ${state.enabledSeries.size}类",
                selected = state.enabledSeries.isNotEmpty(),
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = { state.showSeriesSheet = true },
            )
        }
        if (Product.SMARTISAN) {
            OrangeChip(
                label = if (state.preferOriginals) "锤子原版 · 开" else "锤子原版",
                selected = state.preferOriginals,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = { state.setPreferOriginalsValue(!state.preferOriginals) },
            )
        }
        if (overrideCount > 0) {
            OrangeChip(
                label = "单调 $overrideCount",
                selected = true,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = { state.showOverrideListSheet = true },
            )
        }
    }
}

@Composable
private fun OverviewStatCell(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    Column(
        modifier = modifier
            .clip(G2RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrangeText(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
        )
        Spacer(Modifier.height(1.dp))
        OrangeText(
            text = label,
            fontSize = 11.sp,
            color = OrangeTheme.colors.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun OverviewActionButton(
    label: String,
    highlighted: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(G2RoundedCornerShape(10.dp))
            .background(if (highlighted) colors.primary.copy(alpha = 0.12f) else colors.buttonGrayFill)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        icon()
        Spacer(Modifier.width(4.dp))
        OrangeText(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) colors.primary else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun IconDetailPanel(
    state: ToastAppState,
    icon: ToastIconEntry,
    onDismiss: (() -> Unit)?,
) {
    val colors = OrangeTheme.colors
    val isOrig = state.isOriginal(icon)
    val seriesHit = state.librarySeriesEntry(icon)
    val key = state.libraryPreviewKey(icon)
    val tone = state.toneProfile.resolve(key)
    val hasOverride = state.toneProfile.hasOverride(key)
    val markedRedraw = !isOrig && state.hasRedraw(icon.id)
    val savedFav = state.isFavorite(icon.id)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val detailBackdrop = state.toneProfile.resolveBackdrop(key)
        val detailGlass = detailBackdrop.useGlassShowcase()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(G2RoundedCornerShape(20.dp))
                .then(
                    if (detailGlass) Modifier.background(GlassShowcaseBrush)
                    else Modifier.background(colors.buttonGrayFill),
                ),
            contentAlignment = Alignment.Center,
        ) {
            ToastIconImage(
                loader = state.iconLoader,
                key = key,
                tone = tone,
                size = 112.dp,
                fullRes = true,
                backdrop = detailBackdrop,
            )
        }

        if (onDismiss == null) {
            Spacer(Modifier.height(12.dp))
            OrangeText(
                text = icon.name,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrangeTag(text = icon.section, tone = OrangeTagTone.Neutral)
            OrangeTag(
                text = when {
                    isOrig -> "锤子原版"
                    seriesHit != null -> "系列 · ${seriesHit.seriesName}"
                    else -> "吐司原创"
                },
                tone = when {
                    isOrig -> OrangeTagTone.Neutral
                    seriesHit != null -> OrangeTagTone.Primary
                    else -> OrangeTagTone.Success
                },
            )
            if (hasOverride) OrangeTag(text = "已微调", tone = OrangeTagTone.Primary)
            if (markedRedraw) OrangeTag(text = "待重绘", tone = OrangeTagTone.Destructive)
        }

        if (icon.launcherNote.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            OrangeText(
                text = "以下版本无独立桌面入口\n${icon.launcherNote}",
                fontSize = 12.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(16.dp))

        if (state.choosingTarget != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OrangeButton(
                    onClick = { onDismiss?.invoke() },
                    style = OrangeButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                ) {
                    OrangeText("再看看", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                }
                OrangeButton(
                    onClick = {
                        onDismiss?.invoke()
                        state.saveChoice(key)
                    },
                    style = OrangeButtonStyle.Primary,
                    modifier = Modifier.weight(1.3f),
                ) {
                    OrangeText("设为图标", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            OrangeCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                OrangeListItem(
                    title = if (savedFav) "取消收藏" else "收藏图标",
                    leading = {
                        ToastHeartIcon(
                            filled = savedFav,
                            size = 20.dp,
                            tint = if (savedFav) colors.destructive else colors.primary,
                        )
                    },
                    showChevron = true,
                    onClick = {
                        state.toggleFavorite(icon)
                        if (state.libraryMode == LibraryMode.FAVORITES) onDismiss?.invoke()
                    },
                )
                OrangeDivider(startIndent = 52.dp)
                OrangeListItem(
                    title = if (hasOverride) "微调此图标 · 已单独调整" else "微调此图标",
                    leading = { ToastTuneIcon(size = 20.dp, tint = colors.primary) },
                    showChevron = true,
                    onClick = {
                        onDismiss?.invoke()
                        state.singleToneTarget = SingleToneTarget(key, icon.name)
                    },
                )
                if (!isOrig && !icon.officialOnly) {
                    OrangeDivider(startIndent = 52.dp)
                    OrangeListItem(
                        title = if (markedRedraw) "不满意 · 已标记重绘" else "不满意 · 建议重绘",
                        leading = { ToastRedrawIcon(size = 20.dp, tint = colors.destructive) },
                        showChevron = true,
                        onClick = {
                            onDismiss?.invoke()
                            state.redrawTarget = RedrawTarget(icon.id, icon.name, "", "")
                        },
                    )
                }
            }
        }
    }
}
