package com.alice.toast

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeIconButton
import com.orange.ui.OrangeListItem
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun AppDetailPanel(
    state: ToastAppState,
    app: CustomUiApps.Entry,
    onPickImageFile: (CustomUiApps.Entry) -> Unit,
    onDismiss: (() -> Unit)?,
    onCloseDetail: (() -> Unit)? = null,
) {
    val colors = OrangeTheme.colors
    val prefer = Product.SMARTISAN && state.preferOriginals
    val saved = app.id in state.choices
    val isStale = state.apps?.stale?.contains(app.id) == true
    val seriesHit = !saved && app.isSeriesReplaced(state.enabledSeries)
    val key = if (saved) state.choices[app.id] else app.key(prefer, state.enabledSeries)
    val tone = state.effectiveToneFor(key)
    val hasOverride = key != null && state.toneProfile.hasOverride(key)
    val markedRedraw = key != null && key.startsWith("t/") && state.hasRedraw(key.substring(2))
    val variants = remember(app.id, app.toast, app.original, app.seriesTarget, state.library, state.seriesIcons) {
        state.variantsForApp(app)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (onCloseDetail != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrangeText(
                    text = app.label,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OrangeIconButton(
                    onClick = onCloseDetail,
                    size = 32.dp,
                    useGlass = false,
                ) {
                    ToastCloseIcon(size = 15.dp, tint = colors.textPrimary)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppEntryIcon(
                state = state,
                app = app,
                key = key,
                tone = tone,
                plainSize = 56.dp,
                showcaseSize = 62.dp,
                showcaseCorner = 16.dp,
                showcaseIconSize = 52.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                if (onDismiss == null && onCloseDetail == null) {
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
        }

        Spacer(Modifier.height(14.dp))

        if (!isStale && variants.size > 1) {
            val activeVariantKey = if (key != null && key.startsWith("t/") && variants.none { it.key == key }) {
                "t/${state.resolveBaseId(key.substring(2))}"
            } else {
                key
            }
            IconVariantStrip(
                state = state,
                variants = variants,
                activeKey = activeVariantKey,
                onSelect = { variant ->
                    if (variant.key == activeVariantKey) return@IconVariantStrip
                    val defaultKey = app.key(prefer, state.enabledSeries)
                    val normalizedDefault = if (defaultKey != null && defaultKey.startsWith("t/") && variants.none { it.key == defaultKey }) {
                        "t/${state.resolveBaseId(defaultKey.substring(2))}"
                    } else {
                        defaultKey
                    }
                    if (saved && variant.key == normalizedDefault) {
                        state.removeChoice(app)
                    } else {
                        state.saveChoice(
                            key = variant.key,
                            targetOverride = app.id,
                            successMessage = "已切换为「${variant.label}」",
                        )
                    }
                },
            )
            Spacer(Modifier.height(14.dp))
        }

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
                    state.quickPickerTarget = app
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
internal fun IconDetailPanel(
    state: ToastAppState,
    icon: ToastIconEntry,
    onDismiss: (() -> Unit)?,
    onCloseDetail: (() -> Unit)? = null,
) {
    val colors = OrangeTheme.colors
    val variants = remember(icon.id, icon.original, state.library, state.seriesIcons) {
        state.variantsForIcon(icon)
    }
    var previewKey by remember(icon.id, icon.original, state.libraryMode, state.enabledSeries) {
        mutableStateOf(state.libraryPreviewKey(icon))
    }
    val activeVariantLabel = variants.firstOrNull { it.key == previewKey }?.label
    val isPreviewOrig = previewKey.startsWith("s/")
    val isPreviewSeries = previewKey.startsWith("r/")
    val previewToastId = previewKey.takeIf { it.startsWith("t/") }?.substring(2)
    val tone = state.effectiveToneFor(previewKey)
    val hasOverride = state.toneProfile.hasOverride(previewKey)
    val markedRedraw = previewToastId != null && state.hasRedraw(previewToastId)
    val savedFav = state.isFavorite(icon.id)
    val matchedApp = remember(icon.id, state.apps, state.library) {
        state.matchedAppForIcon(icon)
    }
    val prefer = Product.SMARTISAN && state.preferOriginals
    val matchedAppCurrentKey = matchedApp?.let { app ->
        if (app.id in state.choices) state.choices[app.id] else app.key(prefer, state.enabledSeries)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onCloseDetail != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OrangeText(
                    text = icon.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                OrangeIconButton(
                    onClick = onCloseDetail,
                    size = 32.dp,
                    useGlass = false,
                ) {
                    ToastCloseIcon(size = 15.dp, tint = colors.textPrimary)
                }
            }
        }

        val detailBackdrop = state.effectiveBackdropFor(previewKey)
        val detailGlass = useDarkShowcase(detailBackdrop, tone)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(G2RoundedCornerShape(20.dp))
                .then(if (detailGlass) Modifier else Modifier.background(colors.buttonGrayFill)),
            contentAlignment = Alignment.Center,
        ) {
            if (detailGlass) {
                GlassShowcaseSurface(
                    state = state,
                    allowLiveWindow = false,
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    ToastIconImage(
                        loader = state.iconLoader,
                        key = previewKey,
                        tone = tone,
                        size = 112.dp,
                        fullRes = true,
                        backdrop = detailBackdrop,
                    )
                }
            } else {
                ToastIconImage(
                    loader = state.iconLoader,
                    key = previewKey,
                    tone = tone,
                    size = 112.dp,
                    fullRes = true,
                    backdrop = detailBackdrop,
                )
            }
        }

        if (onDismiss == null && onCloseDetail == null) {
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
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OrangeTag(text = icon.section, tone = OrangeTagTone.Neutral)
            OrangeTag(
                text = when {
                    isPreviewOrig -> activeVariantLabel ?: Product.ORIGINALS_LABEL
                    isPreviewSeries -> activeVariantLabel ?: "系列"
                    else -> activeVariantLabel ?: "吐司原创"
                },
                tone = when {
                    isPreviewOrig -> OrangeTagTone.Neutral
                    isPreviewSeries -> OrangeTagTone.Primary
                    else -> OrangeTagTone.Success
                },
            )
            if (hasOverride) OrangeTag(text = "已微调", tone = OrangeTagTone.Primary)
            if (markedRedraw) OrangeTag(text = "待重绘", tone = OrangeTagTone.Destructive)
        }

        if (variants.size > 1) {
            Spacer(Modifier.height(14.dp))
            IconVariantStrip(
                state = state,
                variants = variants,
                activeKey = previewKey,
                onSelect = { previewKey = it.key },
            )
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

        if (matchedApp != null && matchedAppCurrentKey != previewKey) {
            Spacer(Modifier.height(14.dp))
            OrangeButton(
                onClick = {
                    val defaultKey = matchedApp.key(prefer, state.enabledSeries)
                    if (matchedApp.id in state.choices && previewKey == defaultKey) {
                        state.removeChoice(matchedApp)
                    } else {
                        state.saveChoice(
                            key = previewKey,
                            targetOverride = matchedApp.id,
                            successMessage = "已设为「${matchedApp.label}」的图标",
                        )
                    }
                    onDismiss?.invoke()
                },
                style = OrangeButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OrangeText(
                    text = "设为「${matchedApp.label}」的图标",
                    color = colors.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        OrangeCard(contentPadding = PaddingValues(vertical = 4.dp)) {
            OrangeListItem(
                title = "指派给本机应用",
                subtitle = "将当前款式设为任意已安装应用的图标",
                leading = { ToastAppsIcon(size = 20.dp, tint = colors.primary) },
                showChevron = true,
                onClick = {
                    onDismiss?.invoke()
                    state.ensureAppsLoaded()
                    state.assignIconTarget = AssignIconTarget(previewKey, state.labelForKey(previewKey))
                },
            )
            OrangeDivider(startIndent = 52.dp)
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
                    state.singleToneTarget = SingleToneTarget(previewKey, state.labelForKey(previewKey))
                },
            )
            if (previewToastId != null) {
                OrangeDivider(startIndent = 52.dp)
                OrangeListItem(
                    title = if (markedRedraw) "不满意 · 已标记重绘" else "不满意 · 建议重绘",
                    leading = { ToastRedrawIcon(size = 20.dp, tint = colors.destructive) },
                    showChevron = true,
                    onClick = {
                        onDismiss?.invoke()
                        state.redrawTarget = RedrawTarget(previewToastId, state.labelForKey(previewKey), "", "")
                    },
                )
            }
        }
    }
}

@Composable
private fun IconVariantStrip(
    state: ToastAppState,
    variants: List<IconVariantOption>,
    activeKey: String?,
    onSelect: (IconVariantOption) -> Unit,
) {
    val colors = OrangeTheme.colors
    val shape = G2RoundedCornerShape(14.dp)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrangeText(
                text = "可选款式",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
            OrangeText(
                text = "共 ${variants.size} 款",
                fontSize = 11.sp,
                color = colors.textTertiary,
            )
        }
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(variants, key = { it.key }) { variant ->
                val selected = variant.key == activeKey
                val backdrop = state.effectiveBackdropFor(variant.key)
                val glass = state.needsDarkPreviewFor(variant.key)
                Column(
                    modifier = Modifier
                        .width(76.dp)
                        .clip(shape)
                        .background(if (selected) colors.primary.copy(alpha = 0.10f) else colors.buttonGrayFill)
                        .then(
                            if (selected) Modifier.border(1.5.dp, colors.primary, shape)
                            else Modifier,
                        )
                        .clickable { onSelect(variant) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .then(if (glass) Modifier.clip(G2RoundedCornerShape(12.dp)) else Modifier),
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
                                    key = variant.key,
                                    tone = state.effectiveToneFor(variant.key),
                                    size = 42.dp,
                                    backdrop = backdrop,
                                )
                            }
                        } else {
                            ToastIconImage(
                                loader = state.iconLoader,
                                key = variant.key,
                                tone = state.effectiveToneFor(variant.key),
                                size = 46.dp,
                                backdrop = backdrop,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    OrangeText(
                        text = variant.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) colors.primary else colors.textPrimary,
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

@Composable
internal fun AppEntryIcon(
    state: ToastAppState,
    app: CustomUiApps.Entry,
    key: String?,
    tone: IconTone?,
    plainSize: Dp,
    showcaseSize: Dp,
    showcaseCorner: Dp,
    showcaseIconSize: Dp,
) {
    if (key != null) {
        val backdrop = state.effectiveBackdropFor(key)
        if (useDarkShowcase(backdrop, tone)) {
            GlassShowcaseSurface(
                state = state,
                allowLiveWindow = false,
                modifier = Modifier
                    .size(showcaseSize)
                    .clip(G2RoundedCornerShape(showcaseCorner)),
                contentAlignment = Alignment.Center,
            ) {
                ToastIconImage(
                    loader = state.iconLoader,
                    key = key,
                    tone = tone,
                    size = showcaseIconSize,
                    backdrop = backdrop,
                )
            }
        } else {
            ToastIconImage(
                loader = state.iconLoader,
                key = key,
                tone = tone,
                size = plainSize,
                backdrop = backdrop,
            )
        }
    } else {
        LauncherDrawableImage(
            component = app.id,
            size = plainSize,
            loader = state.iconLoader,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppStatusTags(
    app: CustomUiApps.Entry,
    key: String?,
    saved: Boolean,
    seriesHit: Boolean,
    prefer: Boolean,
    hasOverride: Boolean,
    markedRedraw: Boolean,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            key == null -> OrangeTag("待适配", tone = OrangeTagTone.Destructive)
            saved -> OrangeTag(
                when {
                    key.startsWith("u/") -> "导入图标"
                    key.startsWith("s/") -> "自选 · 原版"
                    key.startsWith("r/") -> "自选 · 系列"
                    else -> "已自选"
                },
                tone = OrangeTagTone.Primary,
            )
            seriesHit -> OrangeTag("系列 · ${app.seriesName}", tone = OrangeTagTone.Primary)
            app.byPackage(prefer) -> OrangeTag("按包名", tone = OrangeTagTone.Neutral)
            key.startsWith("s/") -> OrangeTag(Product.ORIGINALS_LABEL, tone = OrangeTagTone.Neutral)
            else -> OrangeTag("吐司原创", tone = OrangeTagTone.Success)
        }
        if (hasOverride) OrangeTag("已微调", tone = OrangeTagTone.Primary)
        if (markedRedraw) OrangeTag("待重绘", tone = OrangeTagTone.Destructive)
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
    OrangeCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        containerColor = colors.buttonGrayFill,
        contentPadding = PaddingValues(vertical = 10.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
}
