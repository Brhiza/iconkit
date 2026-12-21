package com.alice.toast

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.navigation.OrangeCenteredContent
import com.orange.preference.OrangeNavigationPreference
import com.orange.preference.OrangePreferenceCategory
import com.orange.preference.OrangePreferenceDivider
import com.orange.preference.OrangeSwitchPreference
import com.orange.preference.OrangeTextPreference
import com.orange.ui.OrangeButton
import com.orange.ui.OrangeButtonStyle
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeLinearProgressIndicator
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

@Composable
internal fun ExportScreen(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onRequestCreateFile: (ExportDialog, Boolean) -> Unit,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    val rec = ExportDialog.recommendedForDevice()
    val profile = state.toneProfile

    Column(
        modifier = Modifier
            .fillMaxSize()
            .orangeOverScroll()
            .verticalScroll(rememberScrollState())
            .padding(
                start = contentPadding.calculateStartPadding(layoutDir),
                top = contentPadding.calculateTopPadding() + 8.dp,
                end = contentPadding.calculateEndPadding(layoutDir),
                bottom = contentPadding.calculateBottomPadding() + 24.dp,
            ),
    ) {
        OrangeCenteredContent(maxWidth = 680.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrangeText(
                        text = "导出",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    OrangeTag(text = state.exportSummary(), tone = OrangeTagTone.Primary)
                }

                if (state.exportBusy) {
                    ExportProgressCard(state)
                    Spacer(Modifier.height(12.dp))
                }

                OrangePreferenceCategory(title = "外观与微调") {
                    if (Product.SMARTISAN) {
                        OrangeSwitchPreference(
                            title = "优先使用锤子原版",
                            summary = "按已核对的官方原图匹配，缺图保留吐司原创",
                            checked = state.preferOriginals,
                            enabled = !state.exportBusy,
                            onCheckedChange = { state.setPreferOriginalsValue(it) },
                        )
                        OrangePreferenceDivider()
                    }
                    val activeSeriesCount = state.enabledSeries.size
                    val deviceSeriesHits = state.apps?.entries?.count {
                        it.id !in state.choices && it.isSeriesReplaced(state.enabledSeries)
                    }
                    OrangeNavigationPreference(
                        title = "优先使用系列图标",
                        summary = "银行、网盘、影视、音乐等同类统一外形，点击勾选并预览替换",
                        value = when {
                            activeSeriesCount == 0 -> "关闭"
                            deviceSeriesHits != null -> "已选 $activeSeriesCount 类 · $deviceSeriesHits 款"
                            else -> "已选 $activeSeriesCount 类"
                        },
                        enabled = !state.exportBusy,
                        leading = { ToastGridIcon(size = 20.dp, tint = colors.primary) },
                        onClick = { state.showSeriesSheet = true },
                    )
                    OrangePreferenceDivider()
                    OrangeNavigationPreference(
                        title = "图标底板",
                        summary = "自由启用液态玻璃、曜石暗、浅混搭等底板与微调",
                        value = profile.backdrop.summary(),
                        enabled = !state.exportBusy,
                        leading = { ToastBackdropIcon(size = 20.dp, tint = colors.primary) },
                        onClick = { state.showBackdropSheet = true },
                    )
                    OrangePreferenceDivider()
                    OrangeNavigationPreference(
                        title = "全局图标微调",
                        summary = "调整整套吐司原创大小、亮度与冷暖",
                        value = if (profile.global.isDefault) "默认" else profile.global.summary(),
                        enabled = !state.exportBusy,
                        leading = { ToastTuneIcon(size = 20.dp, tint = colors.primary) },
                        onClick = { state.showGlobalToneSheet = true },
                    )
                    OrangePreferenceDivider()
                    OrangeNavigationPreference(
                        title = "单枚图标微调",
                        summary = "单枚参数优先于全局",
                        value = if (profile.overrideCount() == 0) "0 枚" else "${profile.overrideCount()} 枚",
                        enabled = !state.exportBusy,
                        leading = { ToastRedrawIcon(size = 20.dp, tint = colors.primary) },
                        onClick = { state.showOverrideListSheet = true },
                    )
                }

                Spacer(Modifier.height(14.dp))

                OrangePreferenceCategory(title = "桌面图标包") {
                    ExportFormatRow(
                        target = ExportDialog.APK,
                        subtitle = "安装后在桌面选用，无试用限制",
                        recommended = rec == ExportDialog.APK,
                        enabled = !state.exportBusy,
                        onClick = { onRequestCreateFile(ExportDialog.APK, false) },
                    )
                }

                Spacer(Modifier.height(14.dp))

                OrangePreferenceCategory(title = "厂商主题") {
                    val themes = listOf(
                        Triple(ExportDialog.VIVO, "320 px（可选 192 px 兼容），≤2000 图", rec == ExportDialog.VIVO),
                        Triple(ExportDialog.HUAWEI, "完整主题壳，混搭只选「图标」", rec == ExportDialog.HUAWEI),
                        Triple(ExportDialog.HONOR, "完整主题壳，自动控容 ≤96 MB", rec == ExportDialog.HONOR),
                        Triple(ExportDialog.XIAOMI, "完整主题壳，需设计师或工具导入", rec == ExportDialog.XIAOMI),
                        Triple(ExportDialog.OPPO, "ColorOS 12+ 建议直接用 APK", rec == ExportDialog.OPPO),
                    )
                    themes.forEachIndexed { idx, (fmt, sub, isRec) ->
                        if (idx > 0) OrangePreferenceDivider()
                        ExportFormatRow(
                            target = fmt,
                            subtitle = sub,
                            recommended = isRec,
                            enabled = !state.exportBusy,
                            onClick = { state.exportConfirm = ExportConfirmState(fmt) },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OrangePreferenceCategory(title = "其他导出") {
                    ExportFormatRow(
                        target = ExportDialog.MAGISK,
                        subtitle = "KernelSU / APatch / Magisk 通用",
                        recommended = false,
                        enabled = !state.exportBusy,
                        onClick = { state.exportConfirm = ExportConfirmState(ExportDialog.MAGISK) },
                    )
                    OrangePreferenceDivider()
                    ExportFormatRow(
                        target = ExportDialog.PNG,
                        subtitle = "192 px 透明 PNG 压缩包",
                        recommended = false,
                        enabled = !state.exportBusy,
                        onClick = { state.exportConfirm = ExportConfirmState(ExportDialog.PNG) },
                    )
                }

                if (state.redrawItems.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    OrangePreferenceCategory(title = "反馈") {
                        OrangeNavigationPreference(
                            title = "待发重绘建议",
                            value = "${state.redrawItems.size} 枚",
                            leading = { ToastRedrawIcon(size = 20.dp, tint = colors.destructive) },
                            onClick = { state.feedbackSession = FeedbackSession(redrawOnly = true) },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                OrangePreferenceCategory(
                    title = "版本与更新",
                    footer = if (Product.SMARTISAN) TOAST_COPYRIGHT else null,
                ) {
                    OrangeTextPreference(
                        title = Product.NAME,
                        summary = "当前版本 ${state.versionName}",
                        value = if (state.checkingUpdate) "检查中…" else "检查更新",
                        enabled = !state.checkingUpdate,
                        onClick = { state.checkUpdates(manual = true) },
                    )
                    OrangePreferenceDivider()
                    OrangeSwitchPreference(
                        title = "打开时自动检查更新",
                        summary = "每 24 小时最多联网检查一次",
                        checked = state.autoUpdate,
                        onCheckedChange = { state.setAutoUpdateEnabled(it) },
                    )
                    if (state.hasPendingUpdateReminder) {
                        OrangePreferenceDivider()
                        OrangeSwitchPreference(
                            title = "反馈后提醒新版一次",
                            checked = true,
                            onCheckedChange = { state.setPendingReminderEnabled(it) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ExportProgressCard(
    state: ToastAppState,
    horizontalPadding: Dp = 16.dp,
) {
    val colors = OrangeTheme.colors
    OrangeCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        containerColor = colors.primary.copy(alpha = 0.08f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            OrangeText(
                text = state.exportStatus,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            OrangeButton(
                onClick = { state.cancelExport() },
                style = OrangeButtonStyle.Destructive,
                minHeight = 36.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            ) {
                OrangeText("取消", color = colors.destructive, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        OrangeLinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun ExportFormatRow(
    target: ExportDialog,
    subtitle: String,
    recommended: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = OrangeTheme.colors
    OrangeNavigationPreference(
        title = target.label,
        summary = subtitle,
        value = if (recommended) "推荐" else null,
        enabled = enabled,
        leading = { ToastExportIcon(size = 20.dp, tint = colors.primary) },
        onClick = onClick,
    )
}
