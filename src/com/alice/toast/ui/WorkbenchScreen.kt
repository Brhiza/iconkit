package com.alice.toast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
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
import androidx.compose.ui.graphics.Brush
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
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeEmptyState
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import java.util.Locale

/** Main single-canvas workbench: switches smoothly between My Apps (default) and full Library with live appearance preview. */
@Composable
internal fun WorkbenchScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickImageFile: (CustomUiApps.Entry) -> Unit,
    onPickWallpaper: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val isExpanded = OrangeTheme.windowInfo.useTwoPaneLayout
    val hasActiveDetail = isExpanded && (
        (state.workbenchView == WorkbenchView.MY_APPS && state.selectedApp != null) ||
            (state.workbenchView == WorkbenchView.LIBRARY && state.selectedIcon != null)
        )

    val masterSlot = remember(state, isExpanded, onPickWallpaper) {
        movableContentOf { showSide: Boolean, pad: PaddingValues ->
            WorkbenchMasterPane(
                state = state,
                contentPadding = pad,
                isExpanded = isExpanded,
                showSideDetail = showSide,
                onPickWallpaper = onPickWallpaper,
            )
        }
    }

    if (!hasActiveDetail) {
        masterSlot(false, contentPadding)
    } else {
        OrangeTwoPaneLayout(
            showDetailOnCompact = false,
            maxMasterWidth = 520.dp,
            masterPane = {
                masterSlot(true, contentPadding)
            },
            detailPane = {
                val layoutDir = LocalLayoutDirection.current
                val activeApp = state.selectedApp
                val activeIcon = state.selectedIcon
                val detailKey = "${state.workbenchView.name}:${activeApp?.id.orEmpty()}:${activeIcon?.id.orEmpty()}"
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (state.liveSystemWallpaperActive) Modifier.background(colors.pageBackground.copy(alpha = 0.90f))
                            else Modifier,
                        )
                        .padding(
                            top = contentPadding.calculateTopPadding(),
                            end = contentPadding.calculateEndPadding(layoutDir) + 16.dp,
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                ) {
                    key(detailKey) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .orangeOverScroll()
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            if (state.workbenchView == WorkbenchView.MY_APPS && activeApp != null) {
                                AppDetailPanel(
                                    state = state,
                                    app = activeApp,
                                    onPickImageFile = onPickImageFile,
                                    onDismiss = null,
                                    onCloseDetail = { state.selectedApp = null },
                                )
                            } else if (state.workbenchView == WorkbenchView.LIBRARY && activeIcon != null) {
                                IconDetailPanel(
                                    state = state,
                                    icon = activeIcon,
                                    onDismiss = null,
                                    onCloseDetail = { state.selectedIcon = null },
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun WorkbenchMasterPane(
    state: ToastAppState,
    contentPadding: PaddingValues,
    isExpanded: Boolean,
    showSideDetail: Boolean,
    onPickWallpaper: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    var searchOpen by remember { mutableStateOf(false) }

    val loadedApps = state.apps
    val prefer = Product.SMARTISAN && state.preferOriginals
    val choices = state.choices
    val pendingCount = remember(loadedApps, prefer, choices) {
        loadedApps?.entries?.count { it.needsAdaptation(it.id in choices, prefer) } ?: 0
    }
    val feedbackBadge = pendingCount + state.redrawItems.size

    BackHandler(enabled = searchOpen) {
        if (state.workbenchView == WorkbenchView.MY_APPS) state.appsQuery = "" else state.libraryQuery = ""
        searchOpen = false
    }

    LaunchedEffect(state.workbenchView, state.appsQuery, state.libraryQuery) {
        val activeQuery = if (state.workbenchView == WorkbenchView.MY_APPS) state.appsQuery else state.libraryQuery
        if (activeQuery.isNotEmpty()) searchOpen = true
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val innerContentPadding = PaddingValues(
        start = contentPadding.calculateStartPadding(layoutDir),
        top = contentPadding.calculateTopPadding(),
        end = contentPadding.calculateEndPadding(layoutDir),
        bottom = (contentPadding.calculateBottomPadding() - navBottom).coerceAtLeast(0.dp),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(layoutDir) + 16.dp,
                end = if (showSideDetail) 12.dp else contentPadding.calculateEndPadding(layoutDir) + 16.dp,
                bottom = navBottom,
            ),
    ) {
        val headerContent: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Slim 48dp single-row header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    ToastIconImage(
                        loader = state.iconLoader,
                        key = "t/toast_self",
                        tone = null,
                        size = 28.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        OrangeText(
                            text = Product.NAME,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 19.sp,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier
                                .clip(G2RoundedCornerShape(6.dp))
                                .clickable { state.openAbout() }
                                .padding(end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OrangeText(
                                text = "v${state.versionName}",
                                fontSize = 10.5.sp,
                                lineHeight = 12.sp,
                                color = colors.textTertiary,
                                maxLines = 1,
                            )
                            if (state.hasPendingUpdateReminder) {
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

                    OrangeButton(
                        onClick = { state.showSponsorSheet = true },
                        style = OrangeButtonStyle.Secondary,
                        minHeight = 32.dp,
                        cornerRadius = 10.dp,
                        containerColor = colors.primary.copy(alpha = 0.12f),
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        ToastHeartIcon(filled = true, size = 13.dp, tint = colors.primary)
                        Spacer(Modifier.width(3.dp))
                        OrangeText(
                            text = "赞赏",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                            maxLines = 1,
                        )
                    }

                    OrangeButton(
                        onClick = { state.openFeedback(redrawOnly = false) },
                        enabled = !state.exportBusy,
                        style = OrangeButtonStyle.Secondary,
                        minHeight = 32.dp,
                        cornerRadius = 10.dp,
                        containerColor = if (feedbackBadge > 0) colors.primary.copy(alpha = 0.12f) else colors.buttonGrayFill,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        ToastFeedbackIcon(
                            size = 15.dp,
                            tint = if (feedbackBadge > 0) colors.primary else colors.textPrimary,
                        )
                        if (feedbackBadge > 0) {
                            Spacer(Modifier.width(4.dp))
                            OrangeText(
                                text = "$feedbackBadge",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.primary,
                                maxLines = 1,
                            )
                        }
                    }

                    OrangeIconButton(
                        onClick = {
                            if (searchOpen) {
                                if (state.workbenchView == WorkbenchView.MY_APPS) state.appsQuery = "" else state.libraryQuery = ""
                                searchOpen = false
                            } else {
                                searchOpen = true
                            }
                        },
                        size = 32.dp,
                        selected = searchOpen,
                        useGlass = false,
                    ) {
                        if (searchOpen) {
                            ToastCloseIcon(size = 15.dp, tint = colors.primary)
                        } else {
                            ToastSearchIcon(size = 16.dp, tint = colors.textPrimary)
                        }
                    }

                    OrangeIconButton(
                        onClick = { state.openAbout() },
                        size = 32.dp,
                        useGlass = false,
                    ) {
                        ToastInfoIcon(size = 16.dp, tint = colors.textPrimary)
                    }
                }

                Spacer(Modifier.height(4.dp))

                // Locked-height view switch
                OrangeSegmentedTabRow(
                    tabs = WorkbenchView.entries.map { it.label },
                    selectedIndex = state.workbenchView.ordinal,
                    onTabSelected = { state.workbenchView = WorkbenchView.entries[it] },
                    height = 38.dp,
                )

                if (searchOpen) {
                    Spacer(Modifier.height(8.dp))
                    OrangeSearchBar(
                        query = if (state.workbenchView == WorkbenchView.MY_APPS) state.appsQuery else state.libraryQuery,
                        onQueryChange = {
                            if (state.workbenchView == WorkbenchView.MY_APPS) state.appsQuery = it else state.libraryQuery = it
                        },
                        placeholder = if (state.workbenchView == WorkbenchView.MY_APPS) "搜索应用名、包名或启动类" else "搜索应用、分类或包名",
                        useGlass = true,
                    )
                }

                Spacer(Modifier.height(8.dp))

                StyleQuickBar(state = state, onPickWallpaper = onPickWallpaper)
            }
        }
        if (state.liveSystemWallpaperActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(G2RoundedCornerShape(18.dp))
                    .background(colors.pageBackground.copy(alpha = 0.88f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                headerContent()
            }
        } else {
            headerContent()
        }

        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (state.workbenchView == WorkbenchView.MY_APPS) {
                MyAppsContent(
                    state = state,
                    contentPadding = innerContentPadding,
                    isExpanded = isExpanded,
                    onSelectApp = { app ->
                        if (state.exportBusy) {
                            state.toast("正在导出中，请先等待完成或取消")
                        } else {
                            state.selectedApp = app
                            if (!isExpanded) state.showAppDetailSheet = true
                        }
                    },
                )
            } else {
                LibraryContent(
                    state = state,
                    contentPadding = innerContentPadding,
                    isExpanded = isExpanded,
                    onIconClick = { icon ->
                        state.selectedIcon = icon
                        if (!isExpanded) state.showIconDetailSheet = true
                    },
                )
            }
        }
    }
}

@Composable
private fun StyleQuickBar(
    state: ToastAppState,
    onPickWallpaper: () -> Unit,
) {
    val backdrop = state.effectiveBackdrop()
    val global = state.effectiveGlobalTone()
    val overrideCount = state.toneProfile.overrideCount()

    val colors = OrangeTheme.colors
    Box(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp),
            contentPadding = PaddingValues(end = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
    if (state.isGlassPack) {
        item(key = "glass_style") {
            val styleLabel = shortGlassStyleLabel(backdrop, global)
            val active = backdrop.isEnabled || global.hasColorOrFx() ||
                (state.inlineAppearanceTab != null && state.inlineAppearanceTab != AppearanceTab.SIZE)
            OrangeChip(
                label = "风格 · $styleLabel",
                selected = active,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = {
                    state.selectedApp = null
                    state.selectedIcon = null
                    state.openInlineAppearance(AppearanceTab.BACKDROP)
                },
            )
        }
        item(key = "size") {
            val scaleChanged = global.scale != IconTone.DEFAULT_SCALE
            val active = scaleChanged || state.inlineAppearanceTab == AppearanceTab.SIZE
            OrangeChip(
                label = if (scaleChanged) "大小 · ${global.scale}%" else "大小",
                selected = active,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = {
                    state.selectedApp = null
                    state.selectedIcon = null
                    state.openInlineAppearance(AppearanceTab.SIZE)
                },
            )
        }
        item(key = "wallpaper") {
            val shortMode = when (state.previewBackdropMode) {
                PreviewBackdropMode.SYSTEM -> "系统"
                PreviewBackdropMode.CUSTOM -> "相册"
                PreviewBackdropMode.PRESET -> "深蓝"
                PreviewBackdropMode.LIGHT -> "浅雾"
            }
            OrangeChip(
                label = "壁纸 · $shortMode",
                selected = state.previewBackdropMode != PreviewBackdropMode.PRESET,
                minHeight = 32.dp,
                onClick = {
                    when (state.previewBackdropMode) {
                        PreviewBackdropMode.SYSTEM -> {
                            if (state.customWallpaperBitmap != null) {
                                state.setPreviewBackdropModeValue(PreviewBackdropMode.CUSTOM)
                            } else {
                                state.setPreviewBackdropModeValue(PreviewBackdropMode.PRESET)
                            }
                        }
                        PreviewBackdropMode.CUSTOM -> state.setPreviewBackdropModeValue(PreviewBackdropMode.PRESET)
                        PreviewBackdropMode.PRESET -> state.setPreviewBackdropModeValue(PreviewBackdropMode.LIGHT)
                        PreviewBackdropMode.LIGHT -> state.setPreviewBackdropModeValue(PreviewBackdropMode.SYSTEM)
                    }
                },
            )
        }
    } else {
        if (Product.BACKDROP) {
            item(key = "backdrop") {
                val active = backdrop.isEnabled || state.inlineAppearanceTab == AppearanceTab.BACKDROP
                OrangeChip(
                    label = if (backdrop.isEnabled) "底板 · ${backdrop.styleName()}" else "底板",
                    selected = active,
                    enabled = !state.exportBusy,
                    minHeight = 32.dp,
                    onClick = {
                        state.selectedApp = null
                        state.selectedIcon = null
                        state.openInlineAppearance(AppearanceTab.BACKDROP)
                    },
                )
            }
        }
        item(key = "size") {
            val scaleChanged = global.scale != IconTone.DEFAULT_SCALE
            val active = scaleChanged || state.inlineAppearanceTab == AppearanceTab.SIZE
            OrangeChip(
                label = if (scaleChanged) "大小 · ${global.scale}%" else "大小",
                selected = active,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = {
                    state.selectedApp = null
                    state.selectedIcon = null
                    state.openInlineAppearance(AppearanceTab.SIZE)
                },
            )
        }
        item(key = "tone") {
            val toneChanged = global.hasColorOrFx()
            val active = toneChanged || state.inlineAppearanceTab == AppearanceTab.TONE
            OrangeChip(
                label = if (!toneChanged) "调色" else "调色 · ${shortToneLabel(global)}",
                selected = active,
                enabled = !state.exportBusy,
                minHeight = 32.dp,
                onClick = {
                    state.selectedApp = null
                    state.selectedIcon = null
                    state.openInlineAppearance(AppearanceTab.TONE)
                },
            )
        }
        if (state.effectiveNeedsDarkPreview()) {
            item(key = "wallpaper") {
                val shortMode = state.previewBackdropMode.label.removeSuffix("壁纸")
                OrangeChip(
                    label = "壁纸 · $shortMode",
                    selected = state.previewBackdropMode != PreviewBackdropMode.PRESET,
                    minHeight = 32.dp,
                    onClick = {
                        when (state.previewBackdropMode) {
                            PreviewBackdropMode.SYSTEM -> {
                                if (state.customWallpaperBitmap != null) {
                                    state.setPreviewBackdropModeValue(PreviewBackdropMode.CUSTOM)
                                } else {
                                    onPickWallpaper()
                                }
                            }
                            PreviewBackdropMode.CUSTOM -> state.setPreviewBackdropModeValue(PreviewBackdropMode.PRESET)
                            PreviewBackdropMode.PRESET -> state.setPreviewBackdropModeValue(PreviewBackdropMode.LIGHT)
                            PreviewBackdropMode.LIGHT -> state.setPreviewBackdropModeValue(PreviewBackdropMode.SYSTEM)
                        }
                    },
                )
            }
        }
    }
        if (!state.seriesIcons.isEmpty()) {
            item(key = "series") {
                OrangeChip(
                    label = if (state.enabledSeries.isEmpty()) "系列" else "系列 · ${state.enabledSeries.size}类",
                    selected = state.enabledSeries.isNotEmpty(),
                    enabled = !state.exportBusy,
                    minHeight = 32.dp,
                    onClick = { state.showSeriesSheet = true },
                )
            }
        }
        if (Product.SMARTISAN) {
            item(key = "smartisan") {
                OrangeChip(
                    label = if (state.preferOriginals) "${Product.ORIGINALS_LABEL} · 开" else Product.ORIGINALS_LABEL,
                    selected = state.preferOriginals,
                    enabled = !state.exportBusy,
                    minHeight = 32.dp,
                    onClick = { state.setPreferOriginalsValue(!state.preferOriginals) },
                )
            }
        }
        if (overrideCount > 0) {
            item(key = "overrides") {
                OrangeChip(
                    label = "单调 $overrideCount",
                    selected = true,
                    enabled = !state.exportBusy,
                    minHeight = 32.dp,
                    onClick = { state.showOverridesSheet = true },
                )
            }
        }
        if (state.workbenchView == WorkbenchView.MY_APPS) {
            item(key = "sys_pkgs") {
                OrangeChip(
                    label = "系统包",
                    enabled = !state.exportBusy,
                    minHeight = 32.dp,
                    onClick = { state.openSystemPackages() },
                )
            }
        }
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(18.dp)
                .height(34.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, colors.pageBackground.copy(alpha = 0.88f)))),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MyAppsContent(
    state: ToastAppState,
    contentPadding: PaddingValues,
    isExpanded: Boolean,
    onSelectApp: (CustomUiApps.Entry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val loaded = state.apps
    val prefer = Product.SMARTISAN && state.preferOriginals
    val choices = state.choices
    val debouncedAppsQuery by produceState(initialValue = state.appsQuery, key1 = state.appsQuery) {
        if (state.appsQuery.isNotEmpty()) delay(120L)
        value = state.appsQuery
    }
    val q = debouncedAppsQuery.trim().lowercase(Locale.ROOT)
    var multiSelect by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    BackHandler(enabled = multiSelect) {
        multiSelect = false
        selectedIds = emptySet()
    }

    val filterResult by produceState(
        initialValue = Triple(emptyList<CustomUiApps.Entry>(), emptySet<String>(), intArrayOf(0, 0, choices.size, 0)),
        loaded,
        prefer,
        choices,
        state.appsFilter,
        q,
    ) {
        if (loaded == null) {
            value = Triple(emptyList(), emptySet(), intArrayOf(0, 0, choices.size, 0))
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            var pending = 0
            var automatic = 0
            val pIds = HashSet<String>()
            val out = ArrayList<CustomUiApps.Entry>()
            for (app in loaded.entries) {
                val saved = app.id in choices
                val needs = app.needsAdaptation(saved, prefer)
                if (needs) {
                    pending++
                    pIds.add(app.id)
                }
                val byPkg = app.byPackage(prefer) && !saved
                if (byPkg) automatic++
                val pass = when (state.appsFilter) {
                    AppsFilter.ALL -> true
                    AppsFilter.PENDING -> needs
                    AppsFilter.CUSTOM -> saved
                    AppsFilter.BY_PACKAGE -> byPkg
                }
                if (pass && (q.isEmpty() || app.keywords.contains(q))) out.add(app)
            }
            Triple(out, pIds, intArrayOf(loaded.entries.size, pending, choices.size, automatic))
        }
    }
    val (visible, pendingIds, counts) = filterResult

    val tabs = listOf(
        "全部 ${counts[0]}",
        "待适配 ${counts[1]}",
        "已自选 ${counts[2]}",
        "按包名 ${counts[3]}",
    )

    Column(modifier = Modifier.fillMaxSize()) {
        val appsTabRow: @Composable () -> Unit = {
            OrangeScrollableTabRow(
                tabs = tabs,
                selectedIndex = state.appsFilter.ordinal,
                onTabSelected = { state.appsFilter = AppsFilter.entries[it] },
                contentPadding = PaddingValues(horizontal = 0.dp),
            )
        }
        if (state.liveSystemWallpaperActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(14.dp))
                    .background(colors.pageBackground.copy(alpha = 0.88f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            ) { appsTabRow() }
        } else {
            appsTabRow()
        }
        Spacer(Modifier.height(6.dp))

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
                val useGlassWall = state.effectiveShowcaseActive()
                val showcaseShape = G2RoundedCornerShape(22.dp)
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    val listBody: @Composable () -> Unit = {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 310.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .orangeOverScroll(),
                            contentPadding = PaddingValues(
                                start = if (useGlassWall) 8.dp else 0.dp,
                                end = if (useGlassWall) 8.dp else 0.dp,
                                top = if (useGlassWall) 8.dp else 2.dp,
                                bottom = contentPadding.calculateBottomPadding() + (if (multiSelect) 72.dp else 12.dp),
                            ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                        if (state.appsFilter == AppsFilter.PENDING && pendingIds.isNotEmpty() && !multiSelect) {
                            item(key = "pending_batch_cta", span = { GridItemSpan(maxLineSpan) }, contentType = "cta") {
                                OrangeCard(
                                    containerColor = colors.primary.copy(alpha = 0.08f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OrangeText(
                                            text = "发现 ${pendingIds.size} 款待适配应用",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OrangeButton(
                                            onClick = { state.openFeedback(redrawOnly = false, preselectedAppIds = pendingIds) },
                                            enabled = !state.exportBusy,
                                            style = OrangeButtonStyle.Primary,
                                            minHeight = 32.dp,
                                            cornerRadius = 10.dp,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            OrangeText("一键申请适配", fontSize = 12.sp, color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (state.appsFilter == AppsFilter.CUSTOM && choices.isNotEmpty() && !multiSelect) {
                            item(key = "custom_clear_cta", span = { GridItemSpan(maxLineSpan) }, contentType = "cta") {
                                OrangeCard(
                                    containerColor = colors.destructive.copy(alpha = 0.08f),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OrangeText(
                                            text = "已自定义 ${choices.size} 款应用图标",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        OrangeButton(
                                            onClick = { state.showClearAllChoicesConfirm = true },
                                            enabled = !state.exportBusy,
                                            style = OrangeButtonStyle.Destructive,
                                            minHeight = 32.dp,
                                            cornerRadius = 10.dp,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        ) {
                                            OrangeText("全部恢复默认", fontSize = 12.sp, color = colors.destructive, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        items(visible, key = { it.id }, contentType = { "app_row" }) { app ->
                            val saved = app.id in choices
                            val seriesHit = !saved && app.isSeriesReplaced(state.enabledSeries)
                            val key = if (saved) choices[app.id] else app.key(prefer, state.enabledSeries)
                            val tone = state.effectiveToneFor(key)
                            val hasOverride = state.toneProfile.hasOverride(key)
                            val markedRedraw = key != null && key.startsWith("t/") && state.hasRedraw(key.substring(2))
                            val isSelected = state.selectedApp?.id == app.id && isExpanded
                            val isChecked = app.id in selectedIds
                            val rowBackdrop = state.effectiveBackdropFor(key)
                            val rowGlass = useGlassWall && key != null && (
                                useDarkShowcase(rowBackdrop, tone) ||
                                    (state.isGlassPack && state.inlineAppearanceTab != null && state.inlineAppearanceTab != AppearanceTab.SIZE)
                                )
                            val clickMod = Modifier.combinedClickable(
                                onClick = {
                                    if (multiSelect) {
                                        selectedIds = if (isChecked) selectedIds - app.id else selectedIds + app.id
                                    } else {
                                        onSelectApp(app)
                                    }
                                },
                                onLongClick = {
                                    if (!multiSelect) {
                                        multiSelect = true
                                        selectedIds = setOf(app.id)
                                    }
                                },
                            )

                            if (rowGlass) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(G2RoundedCornerShape(16.dp))
                                        .then(clickMod)
                                        .padding(horizontal = 2.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                                        ToastIconImage(
                                            loader = state.iconLoader,
                                            key = key,
                                            tone = tone,
                                            size = 52.dp,
                                            backdrop = rowBackdrop,
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    OrangeCard(
                                        modifier = Modifier.weight(1f),
                                        containerColor = when {
                                            multiSelect && isChecked -> colors.primary.copy(alpha = 0.18f)
                                            isSelected -> colors.primary.copy(alpha = 0.16f)
                                            else -> colors.cardSurface.copy(alpha = 0.84f)
                                        },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                OrangeText(
                                                    text = app.label,
                                                    fontSize = 15.sp,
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
                                                Spacer(Modifier.height(5.dp))
                                                AppStatusTags(
                                                    app = app,
                                                    key = key,
                                                    saved = saved,
                                                    seriesHit = seriesHit,
                                                    prefer = prefer,
                                                    hasOverride = hasOverride,
                                                    markedRedraw = markedRedraw,
                                                )
                                            }
                                            if (multiSelect) {
                                                Spacer(Modifier.width(8.dp))
                                                OrangeCheckbox(
                                                    checked = isChecked,
                                                    onCheckedChange = { checked ->
                                                        selectedIds = if (checked) selectedIds + app.id else selectedIds - app.id
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                OrangeCard(
                                    containerColor = when {
                                        multiSelect && isChecked -> colors.primary.copy(alpha = 0.09f)
                                        isSelected -> colors.primary.copy(alpha = 0.08f)
                                        else -> colors.cardSurface
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = clickMod,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        AppEntryIcon(
                                            state = state,
                                            app = app,
                                            key = key,
                                            tone = tone,
                                            plainSize = 46.dp,
                                            showcaseSize = 50.dp,
                                            showcaseCorner = 14.dp,
                                            showcaseIconSize = 42.dp,
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            OrangeText(
                                                text = app.label,
                                                fontSize = 15.sp,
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
                                            Spacer(Modifier.height(5.dp))
                                            AppStatusTags(
                                                app = app,
                                                key = key,
                                                saved = saved,
                                                seriesHit = seriesHit,
                                                prefer = prefer,
                                                hasOverride = hasOverride,
                                                markedRedraw = markedRedraw,
                                            )
                                        }
                                        if (multiSelect) {
                                            Spacer(Modifier.width(8.dp))
                                            OrangeCheckbox(
                                                checked = isChecked,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + app.id else selectedIds - app.id
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    if (useGlassWall) {
                        GlassShowcaseSurface(
                            state = state,
                            allowLiveWindow = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(showcaseShape)
                                .border(1.dp, Color.White.copy(alpha = 0.14f), showcaseShape),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            listBody()
                        }
                    } else {
                        listBody()
                    }

                    if (multiSelect) {
                        OrangeCard(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .padding(bottom = contentPadding.calculateBottomPadding() + 8.dp),
                            containerColor = colors.cardSurface,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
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
                                        multiSelect = false
                                        selectedIds = emptySet()
                                    },
                                    style = OrangeButtonStyle.Secondary,
                                    minHeight = 34.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    OrangeText("取消", fontSize = 12.sp, color = colors.buttonGrayText)
                                }
                                OrangeButton(
                                    onClick = {
                                        val snap = selectedIds
                                        multiSelect = false
                                        selectedIds = emptySet()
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
private fun LibraryContent(
    state: ToastAppState,
    contentPadding: PaddingValues,
    isExpanded: Boolean,
    onIconClick: (ToastIconEntry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val origCategories = state.libraryCategories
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
    val debouncedQuery by produceState(initialValue = state.libraryQuery, key1 = state.libraryQuery) {
        if (state.libraryQuery.isNotEmpty()) delay(150L)
        value = state.libraryQuery
    }
    val items by produceState<List<ToastIconEntry>>(
        initialValue = emptyList(),
        state.library,
        state.libraryMode,
        effectiveSection,
        debouncedQuery,
        state.favVersion,
    ) {
        value = withContext(Dispatchers.Default) {
            state.filteredLibrary(effectiveSection, debouncedQuery)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (tabLabels.size > 1) {
            val libTabRow: @Composable () -> Unit = {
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
            if (state.liveSystemWallpaperActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(G2RoundedCornerShape(14.dp))
                        .background(colors.pageBackground.copy(alpha = 0.88f))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) { libTabRow() }
            } else {
                libTabRow()
            }
        }
        if (Product.SMARTISAN && state.libraryMode == LibraryMode.SMARTISAN) {
            Spacer(Modifier.height(6.dp))
            OrangeBannerTip(message = TOAST_COPYRIGHT, tone = OrangeBannerTone.Info)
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
                val activeBackdrop = state.effectiveBackdrop()
                val useGlassWall = state.effectiveShowcaseActive() &&
                    !(state.libraryMode == LibraryMode.SMARTISAN && !activeBackdrop.official && !state.effectiveGlobalTone().official)
                val lightText = state.showcaseUsesLightText()
                val showcaseShape = G2RoundedCornerShape(22.dp)
                val gridBody: @Composable () -> Unit = {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 78.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .orangeOverScroll(),
                        contentPadding = PaddingValues(
                            start = if (useGlassWall) 8.dp else 0.dp,
                            end = if (useGlassWall) 8.dp else 0.dp,
                            top = if (useGlassWall) 10.dp else 2.dp,
                            bottom = contentPadding.calculateBottomPadding() + 12.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(
                            items,
                            key = { "${state.libraryMode}:${it.officialOnly}:${it.id}:${it.original}" },
                            contentType = { "icon_cell" },
                        ) { icon ->
                            val isOrig = state.isOriginal(icon)
                            val key = state.libraryPreviewKey(icon)
                            val tone = state.effectiveToneFor(key)
                            val hasOverride = state.toneProfile.hasOverride(key)
                            val markedRedraw = !isOrig && state.hasRedraw(icon.id)
                            val isSelected = state.selectedIcon?.id == icon.id && isExpanded

                            Column(
                                modifier = Modifier
                                    .clip(G2RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) {
                                            if (useGlassWall) Color.White.copy(alpha = 0.16f) else colors.primary.copy(alpha = 0.12f)
                                        } else Color.Transparent,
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
                                    color = if (useGlassWall && lightText) Color.White else colors.textPrimary,
                                    style = if (useGlassWall && lightText) GlassWallpaperLabelStyle else androidx.compose.ui.text.TextStyle.Default,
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
                        allowLiveWindow = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(showcaseShape)
                            .border(
                                1.dp,
                                if (lightText) Color.White.copy(alpha = 0.14f) else colors.divider,
                                showcaseShape,
                            ),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        gridBody()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                        gridBody()
                    }
                }
            }
        }
    }
}

/** Minimal pure library picker screen used when launched from a third-party launcher's icon picker intent. */
@Composable
internal fun LauncherPickerScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onPickForLauncher: (ToastIconEntry) -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.pageBackground)
            .padding(
                start = contentPadding.calculateStartPadding(layoutDir) + 16.dp,
                top = contentPadding.calculateTopPadding() + 4.dp,
                end = contentPadding.calculateEndPadding(layoutDir) + 16.dp,
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(46.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToastIconImage(state.iconLoader, "t/toast_self", null, 28.dp)
            OrangeText(
                text = "选择图标",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            val origCount = remember(state.library) { state.library.count { !it.officialOnly } }
            OrangeTag(text = "$origCount", tone = OrangeTagTone.Neutral)
        }
        OrangeSearchBar(
            query = state.libraryQuery,
            onQueryChange = { state.libraryQuery = it },
            placeholder = "搜索图标、分类或包名",
            useGlass = true,
        )
        Spacer(Modifier.height(6.dp))
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            LibraryContent(
                state = state,
                contentPadding = contentPadding,
                isExpanded = false,
                onIconClick = onPickForLauncher,
            )
        }
    }
}
