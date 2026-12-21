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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
    nestedScrollConnection: NestedScrollConnection? = null,
) {
    val colors = OrangeTheme.colors
    val layoutDir = LocalLayoutDirection.current
    var showAllFormats by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(if (nestedScrollConnection != null) Modifier.nestedScroll(nestedScrollConnection) else Modifier)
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

                OrangeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            OrangeText(
                                text = "个性版 APK（推荐）",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            Spacer(Modifier.height(2.dp))
                            OrangeText(
                                text = state.exportSummary(),
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        OrangeButton(
                            onClick = { state.openAppearance(AppearanceTab.BACKDROP) },
                            enabled = !state.exportBusy,
                            style = OrangeButtonStyle.Secondary,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            OrangeText("微调", fontSize = 12.sp, color = colors.buttonGrayText, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OrangeText(
                        text = "安装后在桌面图标包设置中选择「${Product.CUSTOM}」，无试用限制。",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                    )

                    Spacer(Modifier.height(12.dp))
                    OrangeButton(
                        onClick = { onRequestCreateFile(ExportDialog.APK, false) },
                        enabled = !state.exportBusy,
                        style = OrangeButtonStyle.Primary,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OrangeText("导出个性版 APK", color = colors.onPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(12.dp))

                OrangeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = { showAllFormats = !showAllFormats },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        OrangeText(
                            text = "更多导出格式（厂商主题 / Magisk / PNG）",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OrangeText(
                            text = if (showAllFormats) "收起" else "展开",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                    }
                }

                if (showAllFormats) {
                    Spacer(Modifier.height(10.dp))
                    OrangePreferenceCategory(title = "厂商主题") {
                        val themes = listOf(
                            ExportDialog.VIVO to "320 px（可选 192 px 兼容），≤2000 图",
                            ExportDialog.HUAWEI to "完整主题壳，混搭只选「图标」",
                            ExportDialog.HONOR to "完整主题壳，自动控容 ≤96 MB",
                            ExportDialog.XIAOMI to "完整主题壳，需设计师或工具导入",
                            ExportDialog.OPPO to "ColorOS 12+ 建议直接用 APK",
                        )
                        themes.forEachIndexed { idx, (fmt, sub) ->
                            if (idx > 0) OrangePreferenceDivider()
                            ExportFormatRow(
                                target = fmt,
                                subtitle = sub,
                                recommended = false,
                                enabled = !state.exportBusy,
                                onClick = { state.exportConfirm = ExportConfirmState(fmt) },
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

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
                }

                if (state.redrawItems.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    OrangePreferenceCategory(title = "反馈") {
                        OrangeNavigationPreference(
                            title = "待发重绘建议",
                            value = "${state.redrawItems.size} 枚",
                            leading = { ToastRedrawIcon(size = 20.dp, tint = colors.destructive) },
                            onClick = { state.openFeedback(redrawOnly = true) },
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
