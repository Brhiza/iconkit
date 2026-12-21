package com.alice.toast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun LibraryScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickForLauncher: (ToastIconEntry) -> Unit,
    onRequestExportApk: () -> Unit = {},
    nestedScrollConnection: NestedScrollConnection? = null,
) {
    if (state.picking) {
        LibraryMasterPane(
            state = state,
            contentPadding = contentPadding,
            nestedScrollConnection = nestedScrollConnection,
            onIconClick = onPickForLauncher,
            onRequestExportApk = onRequestExportApk,
        )
        return
    }

    val isExpanded = OrangeTheme.windowInfo.useTwoPaneLayout

    OrangeTwoPaneLayout(
        showDetailOnCompact = false,
        maxMasterWidth = 480.dp,
        masterPane = {
            LibraryMasterPane(
                state = state,
                contentPadding = contentPadding,
                nestedScrollConnection = nestedScrollConnection,
                onIconClick = { icon ->
                    state.selectedIcon = icon
                    if (!isExpanded) state.showIconDetailSheet = true
                },
                onRequestExportApk = onRequestExportApk,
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
                if (selected != null) {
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
                } else if (state.choosingTarget == null) {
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
    nestedScrollConnection: NestedScrollConnection?,
    onIconClick: (ToastIconEntry) -> Unit,
    onRequestExportApk: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val useTwoPane = OrangeTheme.windowInfo.useTwoPaneLayout && !state.picking
    var searchOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = searchOpen) {
        state.libraryQuery = ""
        searchOpen = false
    }
    val origCategories = remember(state.library) {
        val present = LinkedHashSet<String>()
        state.library.forEach { if (!it.officialOnly) present.add(it.section) }
        val list = present.sortedWith(java.text.Collator.getInstance(java.util.Locale.CHINA))
        if (state.library.any { !it.officialOnly && it.launcherNote.isNotEmpty() }) list + TOAST_NO_LAUNCHER else list
    }
    val combinedTabs = remember(origCategories, state.availableLibraryModes) {
        buildList<Pair<LibraryMode, String>> {
            add(LibraryMode.ORIGINAL to TOAST_ALL)
            add(LibraryMode.GENERIC to TOAST_ALL)
            if (Product.SMARTISAN) add(LibraryMode.SMARTISAN to TOAST_ALL)
            add(LibraryMode.FAVORITES to TOAST_ALL)
            origCategories.forEach { add(LibraryMode.ORIGINAL to it) }
        }
    }
    val tabLabels = remember(combinedTabs) {
        combinedTabs.map { (mode, sec) -> if (mode == LibraryMode.ORIGINAL) sec else mode.label }
    }
    val effectiveSection = if (state.libraryMode == LibraryMode.ORIGINAL) state.librarySection else TOAST_ALL
    val selectedCombinedIdx = combinedTabs.indexOfFirst { (mode, sec) ->
        mode == state.libraryMode && (mode != LibraryMode.ORIGINAL || sec == effectiveSection)
    }.coerceAtLeast(0)
    LaunchedEffect(state.libraryQuery) {
        if (state.libraryQuery.isNotEmpty()) searchOpen = true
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
                end = if (useTwoPane) 12.dp else contentPadding.calculateEndPadding(layoutDir) + 16.dp,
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

        // Slim 48dp header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToastIconImage(
                loader = state.iconLoader,
                key = "t/toast_self",
                tone = null,
                size = 30.dp,
            )
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrangeText(
                    text = Product.NAME,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(4.dp))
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
                        .padding(horizontal = 5.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeText(
                        text = if (state.checkingUpdate) "检查中…" else "v${state.versionName}",
                        fontSize = 11.sp,
                        color = colors.textTertiary,
                        maxLines = 1,
                    )
                    if (state.hasPendingUpdateReminder && !state.picking) {
                        Spacer(Modifier.width(3.dp))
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
                OrangeButton(
                    onClick = { state.openFeedback(redrawOnly = true) },
                    style = OrangeButtonStyle.Destructive,
                    minHeight = 30.dp,
                    cornerRadius = 10.dp,
                    containerColor = colors.destructive.copy(alpha = 0.12f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    OrangeText(
                        text = "重绘 ${state.redrawItems.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.destructive,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            OrangeTag(
                text = if (state.libraryLoading) "读取中" else "${items.size}",
                tone = OrangeTagTone.Neutral,
            )
            Spacer(Modifier.width(6.dp))
            OrangeIconButton(
                onClick = {
                    if (searchOpen) {
                        state.libraryQuery = ""
                        searchOpen = false
                    } else {
                        searchOpen = true
                    }
                },
                size = 34.dp,
                selected = searchOpen,
                useGlass = false,
            ) {
                if (searchOpen) {
                    ToastCloseIcon(size = 16.dp, tint = colors.primary)
                } else {
                    ToastSearchIcon(size = 17.dp, tint = colors.textPrimary)
                }
            }
        }

        if (state.exportBusy) {
            ExportProgressCard(state, horizontalPadding = 0.dp)
            Spacer(Modifier.height(6.dp))
        }

        if (searchOpen) {
            OrangeSearchBar(
                query = state.libraryQuery,
                onQueryChange = { state.libraryQuery = it },
                placeholder = "搜索应用、分类或包名",
                useGlass = true,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (tabLabels.size > 1) {
            OrangeScrollableTabRow(
                tabs = tabLabels,
                selectedIndex = selectedCombinedIdx,
                onTabSelected = { idx ->
                    val (mode, sec) = combinedTabs[idx]
                    state.libraryMode = mode
                    state.librarySection = sec
                },
                contentPadding = PaddingValues(horizontal = 0.dp),
            )
        }

        if (Product.SMARTISAN && state.libraryMode == LibraryMode.SMARTISAN) {
            Spacer(Modifier.height(6.dp))
            OrangeBannerTip(
                message = TOAST_COPYRIGHT,
                tone = OrangeBannerTone.Info,
            )
        }

        Spacer(Modifier.height(4.dp))

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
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
                    val activeBackdrop = state.effectiveBackdrop()
                    val useGlassWall = activeBackdrop.useGlassShowcase() &&
                        !(state.libraryMode == LibraryMode.SMARTISAN && !activeBackdrop.official)
                    val dockOpen = state.inlineAppearanceTab != null

                    if (useGlassWall) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            if (!state.picking && state.choosingTarget == null && state.hasPendingChanges && !dockOpen) {
                                PendingChangesBanner(
                                    state = state,
                                    onExportApk = onRequestExportApk,
                                    modifier = Modifier.padding(bottom = 6.dp),
                                )
                            }
                            if (showOverview && !dockOpen && !OrangeTheme.windowInfo.isCompactHeight) {
                                CompactOverviewStrip(state)
                                Spacer(Modifier.height(6.dp))
                            }
                            if (!state.picking && state.choosingTarget == null) {
                                AppearanceQuickBar(state, useTwoPane)
                                Spacer(Modifier.height(6.dp))
                            }
                            val showcaseShape = G2RoundedCornerShape(22.dp)
                            LibraryIconGrid(
                                state = state,
                                items = items,
                                useGlassWall = true,
                                dockOpen = dockOpen,
                                contentPadding = contentPadding,
                                nestedScrollConnection = nestedScrollConnection,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .clip(showcaseShape)
                                    .background(GlassShowcaseBrush)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), showcaseShape),
                                onIconClick = onIconClick,
                            )
                        }
                    } else {
                        LibraryIconGrid(
                            state = state,
                            items = items,
                            useGlassWall = false,
                            dockOpen = dockOpen,
                            contentPadding = contentPadding,
                            nestedScrollConnection = nestedScrollConnection,
                            modifier = Modifier.fillMaxSize(),
                            onIconClick = onIconClick,
                            leadingContent = {
                                if (!state.picking && state.choosingTarget == null && state.hasPendingChanges) {
                                    item(key = "pending_banner", span = { GridItemSpan(maxLineSpan) }) {
                                        PendingChangesBanner(
                                            state = state,
                                            onExportApk = onRequestExportApk,
                                            modifier = Modifier.padding(bottom = 4.dp),
                                        )
                                    }
                                }
                                if (showOverview) {
                                    item(key = "home_overview", span = { GridItemSpan(maxLineSpan) }) {
                                        CompactOverviewStrip(state)
                                    }
                                }
                                if (!state.picking && state.choosingTarget == null) {
                                    item(key = "appearance_quick_bar", span = { GridItemSpan(maxLineSpan) }) {
                                        AppearanceQuickBar(state, useTwoPane)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            if (state.inlineAppearanceTab != null && !state.picking && state.choosingTarget == null) {
                InlineAppearanceDock(
                    state = state,
                    bottomInset = contentPadding,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun LibraryIconGrid(
    state: ToastAppState,
    items: List<ToastIconEntry>,
    useGlassWall: Boolean,
    dockOpen: Boolean,
    contentPadding: PaddingValues,
    nestedScrollConnection: NestedScrollConnection?,
    modifier: Modifier,
    onIconClick: (ToastIconEntry) -> Unit,
    leadingContent: (LazyGridScope.() -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 78.dp),
        modifier = modifier
            .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier)
            .orangeOverScroll(),
        contentPadding = PaddingValues(
            start = if (useGlassWall) 8.dp else 0.dp,
            end = if (useGlassWall) 8.dp else 0.dp,
            top = if (useGlassWall) 10.dp else 4.dp,
            bottom = contentPadding.calculateBottomPadding() + (if (dockOpen) 270.dp else 18.dp),
        ),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        leadingContent?.invoke(this)
        items(items, key = { "${state.libraryMode}:${it.officialOnly}:${it.id}:${it.original}" }) { icon ->
            LibraryIconTile(
                state = state,
                icon = icon,
                useGlassWall = useGlassWall,
                onIconClick = onIconClick,
            )
        }
    }
}

@Composable
private fun LibraryIconTile(
    state: ToastAppState,
    icon: ToastIconEntry,
    useGlassWall: Boolean,
    onIconClick: (ToastIconEntry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val isOrig = state.isOriginal(icon)
    val key = state.libraryPreviewKey(icon)
    val tone = state.effectiveToneFor(key)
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
                backdrop = state.effectiveBackdropFor(key),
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

@Composable
private fun CompactOverviewStrip(state: ToastAppState) {
    val colors = OrangeTheme.colors
    val totalIcons = remember(state.library) { state.library.count { !it.officialOnly } }
    val preferOriginals = Product.SMARTISAN && state.preferOriginals
    val pendingCount = remember(state.apps, state.choices, preferOriginals) {
        state.apps?.entries?.count { it.needsAdaptation(it.id in state.choices, preferOriginals) }
    }

    OrangeCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrangeText(
                text = "$totalIcons 图标",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
            )
            OrangeText(" · ", fontSize = 12.sp, color = colors.textTertiary)
            OrangeText(
                text = if (pendingCount != null) "待适配 $pendingCount" else "扫描中",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if ((pendingCount ?: 0) > 0) colors.destructive else colors.textSecondary,
                maxLines = 1,
                modifier = Modifier
                    .clip(G2RoundedCornerShape(6.dp))
                    .clickable { state.openAppsFiltered(1) }
                    .padding(horizontal = 2.dp, vertical = 1.dp),
            )
            if (state.choices.isNotEmpty()) {
                OrangeText(" · ", fontSize = 12.sp, color = colors.textTertiary)
                OrangeText(
                    text = "自选 ${state.choices.size}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(G2RoundedCornerShape(6.dp))
                        .clickable { state.openAppsFiltered(3) }
                        .padding(horizontal = 2.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OrangeButton(
                onClick = { state.openAppsFiltered(0) },
                style = OrangeButtonStyle.Secondary,
                minHeight = 32.dp,
                cornerRadius = 9.dp,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f),
            ) {
                OrangeText(
                    text = "自选适配",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                )
            }
            OrangeButton(
                onClick = { state.openFeedback(redrawOnly = false) },
                enabled = !state.exportBusy,
                style = OrangeButtonStyle.Secondary,
                minHeight = 32.dp,
                cornerRadius = 9.dp,
                containerColor = colors.primary.copy(alpha = 0.12f),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.weight(1f),
            ) {
                OrangeText(
                    text = "申请适配",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppearanceQuickBar(state: ToastAppState, useTwoPane: Boolean) {
    val backdrop = state.effectiveBackdrop()
    val global = state.effectiveGlobalTone()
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
            selected = backdrop.isEnabled || state.inlineAppearanceTab == AppearanceTab.BACKDROP,
            enabled = !state.exportBusy,
            minHeight = 32.dp,
            onClick = {
                if (useTwoPane && state.choosingTarget == null) state.selectedIcon = null
                state.openInlineAppearance(AppearanceTab.BACKDROP)
            },
        )
        OrangeChip(
            label = if (global.isDefault) "调色" else "调色 · ${shortToneLabel(global)}",
            selected = !global.isDefault || state.inlineAppearanceTab == AppearanceTab.TONE,
            enabled = !state.exportBusy,
            minHeight = 32.dp,
            onClick = {
                if (useTwoPane && state.choosingTarget == null) state.selectedIcon = null
                state.openInlineAppearance(AppearanceTab.TONE)
            },
        )
        if (!state.seriesIcons.isEmpty()) {
            OrangeChip(
                label = if (state.enabledSeries.isEmpty()) "系列" else "系列 · ${state.enabledSeries.size}类",
                selected = state.enabledSeries.isNotEmpty(),
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = { state.openSeries() },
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
                onClick = { state.openOverrides() },
            )
        }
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
    val tone = state.effectiveToneFor(key)
    val hasOverride = state.toneProfile.hasOverride(key)
    val markedRedraw = !isOrig && state.hasRedraw(icon.id)
    val savedFav = state.isFavorite(icon.id)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val detailBackdrop = state.effectiveBackdropFor(key)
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
