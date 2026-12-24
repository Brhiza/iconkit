package com.alice.toast

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeBottomSheet
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeCheckbox
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSegmentedTabRow
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun SeriesSheet(state: ToastAppState) {
    if (!state.showSeriesSheet) return
    val colors = OrangeTheme.colors
    val groups = state.seriesIcons.groups()
    val region = state.regionSeries
    val hasRegion = !region.isEmpty()
    val enabled = state.enabledSeries
    val hasAnyGroup = groups.isNotEmpty() || hasRegion
    val allSelected = hasAnyGroup &&
        groups.all { it.id in enabled } &&
        (!hasRegion || RegionSeries.SERIES_ID in enabled)
    var sheetTab by remember { mutableIntStateOf(0) }
    var previewScope by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        state.ensureAppsLoaded()
    }

    val loadedApps = state.apps
    val choices = state.choices
    val prefer = Product.SMARTISAN && state.preferOriginals

    val deviceCounts = remember(loadedApps) {
        val map = HashMap<String, Int>()
        loadedApps?.entries?.forEach { app ->
            val sid = app.seriesId
            if (sid != null) map[sid] = (map[sid] ?: 0) + 1
            if (app.regionBadge != null && app.toast != null) {
                map[RegionSeries.SERIES_ID] = (map[RegionSeries.SERIES_ID] ?: 0) + 1
            }
        }
        map
    }

    val devicePreview = remember(loadedApps, enabled) {
        loadedApps?.entries?.filter { it.isSeriesReplaced(enabled) } ?: emptyList()
    }
    val deviceReplacedCount = remember(devicePreview, choices) {
        devicePreview.count { it.id !in choices }
    }
    val catalogPreview = remember(state.seriesIcons, region, enabled) {
        val base = state.seriesIcons.entriesFor(enabled)
        base
    }
    val regionChecked = RegionSeries.SERIES_ID in enabled
    val regionCatalogCount = if (hasRegion && regionChecked) region.entries().size else 0

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showSeriesSheet = false },
        title = "系列图标",
        headerTrailing = if (hasAnyGroup) {
            {
                OrangeChip(
                    label = if (allSelected) "全关" else "全选",
                    onClick = { state.toggleAllSeries(!allSelected) },
                    minHeight = 30.dp,
                )
            }
        } else {
            null
        },
    ) {
        if (!hasAnyGroup) {
            OrangeText(
                text = "当前版本暂未配置系列映射。",
                fontSize = 13.sp,
                color = colors.textSecondary,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            )
            return@OrangeBottomSheet
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.primary.copy(alpha = 0.08f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OrangeText(
                text = if (loadedApps != null) {
                    "将替换本机 $deviceReplacedCount 款 · 图库 ${catalogPreview.size + regionCatalogCount} 枚"
                } else {
                    "已选 ${enabled.size} 类 · 将替换图库 ${catalogPreview.size + regionCatalogCount} 枚"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            OrangeText("手选优先", fontSize = 11.sp, color = colors.textSecondary)
        }

        Spacer(Modifier.height(10.dp))

        OrangeSegmentedTabRow(
            tabs = listOf("选择系列", "替换预览"),
            selectedIndex = sheetTab,
            onTabSelected = { sheetTab = it },
            accentSelected = true,
            height = 38.dp,
        )

        Spacer(Modifier.height(10.dp))

        if (sheetTab == 0) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .orangeOverScroll(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                if (hasRegion) {
                    item(key = "g_region") {
                        val devCnt = deviceCounts[RegionSeries.SERIES_ID] ?: 0
                        val previews = remember(region) { region.previewEntries(5) }
                        OrangeCard(
                            containerColor = if (regionChecked) colors.primary.copy(alpha = 0.07f) else colors.cardSurface,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                            onClick = { state.toggleSeries(RegionSeries.SERIES_ID, !regionChecked) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OrangeText(
                                            text = RegionSeries.SERIES_NAME,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                        )
                                        OrangeText(
                                            text = if (loadedApps != null) "本机 $devCnt / 规则 ${region.entries().size}" else "规则 ${region.entries().size}",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    OrangeText(
                                        text = "同标多地区应用右下角叠加字铭牌",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        previews.forEach { entry ->
                                            val synth = RegionSeries.syntheticId(entry.iconId, entry.badge)
                                            if (synth != null) {
                                                ToastIconImage(
                                                    loader = state.iconLoader,
                                                    key = "r/$synth",
                                                    tone = null,
                                                    size = 24.dp,
                                                    backdrop = state.effectiveBackdropFor("t/${entry.iconId}"),
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                OrangeCheckbox(
                                    checked = regionChecked,
                                    onCheckedChange = { state.toggleSeries(RegionSeries.SERIES_ID, it) },
                                )
                            }
                        }
                    }
                }
                items(groups, key = { "g_${it.id}" }) { group ->
                    val checked = group.id in enabled
                    val devCnt = deviceCounts[group.id] ?: 0
                    OrangeCard(
                        containerColor = if (checked) colors.primary.copy(alpha = 0.07f) else colors.cardSurface,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
                        onClick = { state.toggleSeries(group.id, !checked) },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OrangeText(
                                        text = group.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.textPrimary,
                                    )
                                    OrangeText(
                                        text = if (loadedApps != null) "本机 $devCnt / 图库 ${group.count}" else "图库 ${group.count}",
                                        fontSize = 11.sp,
                                        color = colors.textSecondary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                    group.previewTargets.take(5).forEach { targetId ->
                                        ToastIconImage(
                                            loader = state.iconLoader,
                                            key = "r/$targetId",
                                            tone = null,
                                            size = 24.dp,
                                            backdrop = state.effectiveBackdropFor("r/$targetId"),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            OrangeCheckbox(
                                checked = checked,
                                onCheckedChange = { state.toggleSeries(group.id, it) },
                            )
                        }
                    }
                }
            }
        } else {
            OrangeScrollableTabRow(
                tabs = listOf("本机应用 ${devicePreview.size}", "全部图库 ${catalogPreview.size + regionCatalogCount}"),
                selectedIndex = previewScope,
                onTabSelected = { previewScope = it },
                contentPadding = PaddingValues(horizontal = 0.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .orangeOverScroll(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                if (previewScope == 0) {
                    if (state.appsLoading) {
                        item(key = "dev_loading") {
                            OrangeText("正在读取本机应用…", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 12.dp))
                        }
                    } else if (devicePreview.isEmpty()) {
                        item(key = "dev_empty") {
                            OrangeText(
                                text = if (enabled.isEmpty()) "开启任一系列即可预览本机替换效果。" else "当前所选系列未命中本机应用。",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        items(devicePreview, key = { "dp_${it.id}" }) { app ->
                            SeriesPreviewRow(
                                state = state,
                                title = app.label,
                                subtitle = app.id,
                                seriesName = app.effectiveSeriesLabel(enabled),
                                beforeKey = app.key(prefer),
                                afterKey = app.key(prefer, enabled) ?: "r/${app.seriesTarget}",
                                manualKept = app.id in choices,
                            )
                        }
                    }
                } else {
                    if (catalogPreview.isEmpty() && !regionChecked) {
                        item(key = "cat_empty") {
                            OrangeText("开启任一系列即可预览图库替换效果。", fontSize = 12.sp, color = colors.textSecondary, modifier = Modifier.padding(vertical = 12.dp))
                        }
                    } else {
                        if (regionChecked && hasRegion) {
                            items(region.entries(), key = { "rcp_${it.packageName}" }) { entry ->
                                val baseKey = state.seriesIcons.entryFor(entry.iconId)
                                    ?.takeIf { it.seriesId in enabled }?.targetId ?: entry.iconId
                                val synth = RegionSeries.syntheticId(baseKey, entry.badge) ?: baseKey
                                SeriesPreviewRow(
                                    state = state,
                                    title = entry.label.ifEmpty { state.labelForKey("t/${entry.iconId}") },
                                    subtitle = entry.packageName,
                                    seriesName = RegionSeries.SERIES_NAME,
                                    beforeKey = "t/${entry.iconId}",
                                    afterKey = "r/$synth",
                                    manualKept = false,
                                )
                            }
                        }
                        items(catalogPreview, key = { "cp_${it.iconId}" }) { entry ->
                            SeriesPreviewRow(
                                state = state,
                                title = state.labelForKey("t/${entry.iconId}"),
                                subtitle = entry.iconId,
                                seriesName = entry.seriesName,
                                beforeKey = "t/${entry.iconId}",
                                afterKey = "r/${entry.targetId}",
                                manualKept = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeriesPreviewRow(
    state: ToastAppState,
    title: String,
    subtitle: String,
    seriesName: String,
    beforeKey: String?,
    afterKey: String,
    manualKept: Boolean,
) {
    val colors = OrangeTheme.colors
    OrangeCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToastIconImage(
                loader = state.iconLoader,
                key = beforeKey,
                tone = state.effectiveToneFor(beforeKey),
                size = 38.dp,
                backdrop = state.effectiveBackdropFor(beforeKey),
            )
            OrangeText(
                text = "→",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            ToastIconImage(
                loader = state.iconLoader,
                key = afterKey,
                tone = state.effectiveToneFor(afterKey),
                size = 38.dp,
                backdrop = state.effectiveBackdropFor(afterKey),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                OrangeText(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                OrangeText(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            if (manualKept) {
                OrangeTag("已手选", tone = OrangeTagTone.Neutral)
            } else {
                OrangeTag(seriesName, tone = OrangeTagTone.Primary)
            }
        }
    }
}
