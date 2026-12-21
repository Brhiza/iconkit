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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun SeriesIconsSheet(state: ToastAppState) {
    if (!state.showSeriesSheet) return
    val colors = OrangeTheme.colors
    val groups = state.seriesIcons.groups()
    val enabled = state.enabledSeries
    val allSelected = groups.isNotEmpty() && groups.all { it.id in enabled }
    var previewTab by remember { mutableIntStateOf(0) }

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
        }
        map
    }

    val devicePreview = remember(loadedApps, enabled, choices, prefer) {
        loadedApps?.entries
            ?.filter { it.isSeriesReplaced(enabled) }
            ?: emptyList()
    }
    val deviceReplacedCount = remember(devicePreview, choices) {
        devicePreview.count { it.id !in choices }
    }
    val catalogPreview = remember(state.seriesIcons, enabled) {
        state.seriesIcons.entriesFor(enabled)
    }

    OrangeBottomSheet(
        visible = true,
        onDismissRequest = { state.showSeriesSheet = false },
        title = "优先使用系列图标",
        headerTrailing = if (groups.isNotEmpty()) {
            {
                OrangeChip(
                    label = if (allSelected) "全关" else "全选",
                    onClick = { state.toggleAllSeries(!allSelected) },
                    minHeight = 30.dp,
                )
            }
        } else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            if (groups.isEmpty()) {
                OrangeText(
                    text = "当前版本暂未配置系列映射。",
                    fontSize = 13.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                )
                return@Column
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(12.dp))
                    .background(colors.primary.copy(alpha = 0.08f))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                OrangeText(
                    text = if (loadedApps != null) {
                        "将替换本机 $deviceReplacedCount 款 · 图库 ${catalogPreview.size} 枚"
                    } else {
                        "已选 ${enabled.size} 类 · 将替换图库 ${catalogPreview.size} 枚"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OrangeText(
                    text = "手选优先",
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f, fill = false).orangeOverScroll(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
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
                                            backdrop = state.toneProfile.resolveBackdrop("r/$targetId"),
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

                item(key = "preview_header") {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        OrangeText(
                            text = "将替换的图标预览",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        OrangeScrollableTabRow(
                            tabs = listOf(
                                "本机应用 ${devicePreview.size}",
                                "全部图库 ${catalogPreview.size}",
                            ),
                            selectedIndex = previewTab,
                            onTabSelected = { previewTab = it },
                            contentPadding = PaddingValues(horizontal = 0.dp),
                        )
                    }
                }

                if (previewTab == 0) {
                    if (state.appsLoading) {
                        item(key = "dev_loading") {
                            OrangeText(
                                text = "正在读取本机应用…",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else if (devicePreview.isEmpty()) {
                        item(key = "dev_empty") {
                            OrangeText(
                                text = if (enabled.isEmpty()) "开启上方任一系列即可预览本机将替换的图标。" else "当前所选系列未命中本机应用。",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
                        items(devicePreview, key = { "dp_${it.id}" }) { app ->
                            val isManual = app.id in choices
                            val origKey = app.key(prefer)
                            val targetKey = "r/${app.seriesTarget}"
                            SeriesPreviewRow(
                                state = state,
                                title = app.label,
                                subtitle = app.id,
                                seriesName = app.seriesName ?: "",
                                beforeKey = origKey,
                                afterKey = targetKey,
                                manualKept = isManual,
                            )
                        }
                    }
                } else {
                    if (catalogPreview.isEmpty()) {
                        item(key = "cat_empty") {
                            OrangeText(
                                text = "开启上方任一系列即可预览图库将替换的图标。",
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(vertical = 12.dp),
                            )
                        }
                    } else {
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
                tone = state.toneProfile.resolve(beforeKey),
                size = 38.dp,
                backdrop = state.toneProfile.resolveBackdrop(beforeKey),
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
                tone = state.toneProfile.resolve(afterKey),
                size = 38.dp,
                backdrop = state.toneProfile.resolveBackdrop(afterKey),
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
