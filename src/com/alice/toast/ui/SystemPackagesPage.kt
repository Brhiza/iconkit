package com.alice.toast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
import com.orange.core.theme.OrangeTheme
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeChip
import com.orange.ui.OrangeDialog
import com.orange.ui.OrangeDivider
import com.orange.ui.OrangeEmptyState
import com.orange.ui.OrangeScrollableTabRow
import com.orange.ui.OrangeSearchBar
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText
import com.orange.ui.OrangeTextField
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Full-screen system package inspector and manual launcher-entry builder. */
@Composable
internal fun SystemPackagesPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    LaunchedEffect(Unit) { state.ensureSystemPackagesLoaded() }

    var query by remember { mutableStateOf("") }
    var tabIndex by remember { mutableIntStateOf(0) }
    var expandedPkg by remember { mutableStateOf<String?>(null) }

    var showManualDialog by remember { mutableStateOf(false) }
    var manualPkg by remember { mutableStateOf("") }
    var manualCls by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }

    fun openManual(prefillPkg: String = "", prefillCls: String = "") {
        manualPkg = prefillPkg
        manualCls = prefillCls
        manualError = null
        showManualDialog = true
    }

    fun copyComponent(id: String) {
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("组件入口", id))
            state.toast("已复制 $id")
        } else {
            state.toast("无法访问系统剪贴板")
        }
    }

    fun buildValidatedEntry(): CustomUiApps.Entry? {
        val rawPkg = manualPkg.trim()
        val rawCls = manualCls.trim()
        if (rawPkg.isEmpty() || rawCls.isEmpty()) {
            manualError = "请填写完整包名和启动类"
            return null
        }
        if (rawPkg.any(Char::isWhitespace) || rawCls.any(Char::isWhitespace)) {
            manualError = "包名和启动类中不能包含空格"
            return null
        }
        val fullCls = if (rawCls.startsWith(".")) rawPkg + rawCls else rawCls
        val cn = ComponentName(rawPkg, fullCls)
        val id = cn.flattenToString()
        manualError = null
        return CustomUiApps.adHocEntry(ctx, id, "")
    }

    val allPackages = state.systemPackages.orEmpty()
    val launcherIds = remember(state.apps) { state.apps?.entries?.mapTo(HashSet()) { it.id }.orEmpty() }
    val actsCache = remember { mutableStateMapOf<String, List<CustomUiApps.ActivityEntry>>() }
    val q = query.trim().lowercase(Locale.ROOT)
    val hiddenCount = remember(allPackages) {
        allPackages.count { it.isSystem && !it.hasLauncherEntry }
    }
    val sysCount = remember(allPackages) { allPackages.count { it.isSystem } }
    val tabs = listOf("隐藏 $hiddenCount", "系统 $sysCount", "全部 ${allPackages.size}")

    val shownPackages = remember(allPackages, tabIndex, q) {
        allPackages.filter { pkg ->
            val tabMatch = when (tabIndex) {
                0 -> pkg.isSystem && !pkg.hasLauncherEntry
                1 -> pkg.isSystem
                else -> true
            }
            tabMatch && (q.isEmpty() || pkg.keywords.contains(q))
        }
    }

    SubPageScaffold(
        title = "系统包与手动入口",
        contentPadding = contentPadding,
        onBack = onBack,
        maxWidth = 760.dp,
        trailing = {
            OrangeChip(
                label = "手动创建",
                minHeight = 32.dp,
                onClick = { openManual() },
            )
        },
    ) {
        OrangeSearchBar(
            query = query,
            onQueryChange = { query = it },
            placeholder = "搜索应用名、包名或 Activity 类名",
            useGlass = false,
        )
        Spacer(Modifier.height(8.dp))
        OrangeScrollableTabRow(
            tabs = tabs,
            selectedIndex = tabIndex,
            onTabSelected = { tabIndex = it },
            contentPadding = PaddingValues(0.dp),
        )
        Spacer(Modifier.height(8.dp))

        when {
            state.systemPackagesLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeText("正在扫描本机系统包与组件…", fontSize = 14.sp, color = colors.textSecondary)
                }
            }
            state.systemPackagesError != null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = "系统包扫描失败",
                        description = state.systemPackagesError,
                        actionText = "重试",
                        onAction = { state.ensureSystemPackagesLoaded(force = true) },
                    )
                }
            }
            shownPackages.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OrangeEmptyState(
                        title = "没有匹配的系统包",
                        description = "可切换页签，或点右上角「手动创建」输入包名/启动类。",
                        actionText = "手动创建入口",
                        onAction = { openManual() },
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .orangeOverScroll(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(shownPackages, key = { it.packageName }) { pkg ->
                        val isExpanded = expandedPkg == pkg.packageName
                        OrangeCard(
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            expandedPkg = if (isExpanded) null else pkg.packageName
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PackageIconImage(state.iconLoader, pkg.packageName, 40.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        OrangeText(
                                            text = pkg.label,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        OrangeText(
                                            text = "${pkg.packageName} · v${pkg.version}",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                            when {
                                                pkg.isSystem && !pkg.hasLauncherEntry -> OrangeTag("隐藏系统", tone = OrangeTagTone.Primary)
                                                pkg.isSystem -> OrangeTag("系统", tone = OrangeTagTone.Neutral)
                                                pkg.hasLauncherEntry -> OrangeTag("已有桌面入口", tone = OrangeTagTone.Success)
                                            }
                                            val loadedActs = actsCache[pkg.packageName] ?: pkg.activities
                                            OrangeTag(
                                                if (loadedActs != null) "${loadedActs.size} 入口" else "展开查看入口",
                                                tone = OrangeTagTone.Neutral,
                                            )
                                        }
                                    }
                                    if (isExpanded) {
                                        ToastChevronUpIcon(size = 16.dp, tint = colors.textSecondary)
                                    } else {
                                        ToastChevronDownIcon(size = 16.dp, tint = colors.textSecondary)
                                    }
                                }

                                AnimatedVisibility(
                                    visible = isExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    LaunchedEffect(pkg.packageName) {
                                        if (actsCache[pkg.packageName] == null) {
                                            val loaded = withContext(Dispatchers.IO) {
                                                CustomUiApps.loadPackageActivities(ctx, pkg.packageName, pkg.label, launcherIds)
                                            }
                                            pkg.activities = loaded
                                            actsCache[pkg.packageName] = loaded
                                        }
                                    }
                                    val acts = actsCache[pkg.packageName] ?: pkg.activities
                                    val filteredActs = remember(acts, q) {
                                        val base = acts.orEmpty()
                                        val list = if (q.isEmpty() || pkg.label.lowercase(Locale.ROOT).contains(q) || pkg.packageName.lowercase(Locale.ROOT).contains(q)) {
                                            base
                                        } else {
                                            base.filter {
                                                it.className.lowercase(Locale.ROOT).contains(q) || it.label.lowercase(Locale.ROOT).contains(q)
                                            }
                                        }
                                        list.take(60)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OrangeDivider()
                                        if (acts == null) {
                                            OrangeText(
                                                text = "正在读取应用组件入口…",
                                                fontSize = 12.sp,
                                                color = colors.textSecondary,
                                            )
                                        } else if (filteredActs.isEmpty()) {
                                            OrangeText(
                                                text = "未声明可见 Activity，可点击下方手动输入启动类。",
                                                fontSize = 12.sp,
                                                color = colors.textSecondary,
                                            )
                                        } else {
                                            filteredActs.forEach { act ->
                                                val chosen = act.id in state.choices
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(G2RoundedCornerShape(10.dp))
                                                        .background(colors.pageBackground)
                                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    OrangeText(
                                                        text = act.shortName,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = colors.textPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    OrangeText(
                                                        text = act.className,
                                                        fontSize = 10.sp,
                                                        color = colors.textSecondary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        if (chosen) OrangeTag("已自选", tone = OrangeTagTone.Primary)
                                                        if (act.inLauncher) OrangeTag("桌面", tone = OrangeTagTone.Success)
                                                        if (!act.exported) OrangeTag("非导出", tone = OrangeTagTone.Neutral)
                                                        if (!act.enabled) OrangeTag("禁用", tone = OrangeTagTone.Destructive)
                                                        Spacer(Modifier.weight(1f))
                                                        OrangeChip(
                                                            label = "换图",
                                                            minHeight = 28.dp,
                                                            onClick = {
                                                                state.quickPickerTarget = CustomUiApps.adHocEntry(ctx, act.id, pkg.label)
                                                            },
                                                        )
                                                        OrangeChip(
                                                            label = "反馈",
                                                            minHeight = 28.dp,
                                                            onClick = {
                                                                val entry = CustomUiApps.adHocEntry(ctx, act.id, pkg.label)
                                                                state.openFeedback(
                                                                    redrawOnly = false,
                                                                    preselectedAppIds = setOf(entry.id),
                                                                    extraApps = listOf(entry),
                                                                )
                                                            },
                                                        )
                                                        OrangeChip(
                                                            label = "复制",
                                                            minHeight = 28.dp,
                                                            onClick = { copyComponent(act.id) },
                                                        )
                                                    }
                                                }
                                            }
                                            if ((acts?.size ?: 0) > 60) {
                                                OrangeText(
                                                    text = "仅显示前 60 个入口，可输入类名关键词过滤。",
                                                    fontSize = 11.sp,
                                                    color = colors.textTertiary,
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End,
                                        ) {
                                            OrangeChip(
                                                label = "手动指定此包入口",
                                                minHeight = 28.dp,
                                                onClick = { openManual(prefillPkg = pkg.packageName) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    OrangeDialog(
        visible = showManualDialog,
        onDismissRequest = { showManualDialog = false },
        title = "手动创建组件入口",
        confirmText = "选图加入自选",
        onConfirm = {
            val entry = buildValidatedEntry() ?: return@OrangeDialog
            showManualDialog = false
            state.quickPickerTarget = entry
        },
        dismissText = "取消",
        onDismiss = { showManualDialog = false },
        scrollable = true,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OrangeTextField(
                value = manualPkg,
                onValueChange = { raw ->
                    manualError = null
                    val slash = raw.indexOf('/')
                    if (slash > 0 && slash < raw.length - 1) {
                        manualPkg = raw.substring(0, slash).trim()
                        manualCls = raw.substring(slash + 1).trim()
                    } else {
                        manualPkg = raw
                    }
                },
                label = "包名（可直接粘贴 包名/启动类）",
                placeholder = "例如 com.vivo.moodcube",
            )
            OrangeTextField(
                value = manualCls,
                onValueChange = {
                    manualError = null
                    manualCls = it
                },
                label = "启动类 Activity（支持 .MainActivity 简写）",
                placeholder = "例如 .MainEmptyActivity",
                isError = manualError != null,
                errorText = manualError,
            )
            OrangeButton(
                onClick = {
                    val entry = buildValidatedEntry() ?: return@OrangeButton
                    showManualDialog = false
                    state.openFeedback(
                        redrawOnly = false,
                        preselectedAppIds = setOf(entry.id),
                        extraApps = listOf(entry),
                    )
                },
                style = OrangeButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                OrangeText("加入邮件反馈", color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PackageIconImage(loader: IconLoader, packageName: String, size: Dp) {
    val ctx = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = loader.getCachedLauncherIcon("pkg:$packageName", 96), packageName) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                loader.loadPackageIconSync(ctx, packageName, 96)
            }
        }
    }
    val img = bmp
    if (img != null && !img.isRecycled) {
        Image(
            bitmap = img.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .clip(G2RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(G2RoundedCornerShape(10.dp))
                .background(OrangeTheme.colors.buttonGrayFill),
            contentAlignment = Alignment.Center,
        ) {
            ToastAppsIcon(size = size * 0.55f, tint = OrangeTheme.colors.textTertiary)
        }
    }
}
