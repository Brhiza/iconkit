package com.alice.toast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.theme.OrangeTheme
import com.orange.preference.OrangeNavigationPreference
import com.orange.preference.OrangePreferenceCategory
import com.orange.preference.OrangePreferenceDivider
import com.orange.preference.OrangeSwitchPreference
import com.orange.preference.OrangeTextPreference
import com.orange.ui.OrangeCard
import com.orange.ui.OrangeTag
import com.orange.ui.OrangeTagTone
import com.orange.ui.OrangeText

private const val AUTHOR_SITE_HOST = "lk.sydf.cc"
private const val AUTHOR_SITE_URL = "https://lk.sydf.cc"

/** Full-screen About page: product intro, usage guide, feedback email, author site (with donation QR), and updates. */
@Composable
internal fun AboutPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    fun copyText(label: String, value: String, toastMessage: String) {
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value))
        }
        state.toast(toastMessage)
    }

    val appearanceHint = if (Product.BACKDROP) "底板、大小、调色与系列" else "大小、调色与系列"
    val footerText = buildString {
        append("自有代码采用 MIT 开源许可，各应用名称、商标与原图标归各自权利人所有。")
        if (Product.SMARTISAN) {
            append('\n')
            append(TOAST_COPYRIGHT)
        }
    }

    SubPageScaffold(
        title = "关于",
        contentPadding = contentPadding,
        onBack = onBack,
        maxWidth = 640.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .orangeOverScroll()
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OrangeCard(
                containerColor = colors.cardSurface,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    ToastIconImage(
                        loader = state.iconLoader,
                        key = "t/toast_self",
                        tone = null,
                        size = 52.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OrangeText(
                                text = Product.NAME,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                            )
                            OrangeTag(text = "v${state.versionName}", tone = OrangeTagTone.Primary)
                        }
                        OrangeText(
                            text = "离线桌面图标包与自选打包工具，支持单枚换图、外观微调及厂商主题导出。仅在检查更新时联网，不收集账号或设备标识。",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            OrangePreferenceCategory(title = "使用教程") {
                TutorialStepRow(
                    title = "1. 桌面直接应用",
                    detail = "在支持第三方图标包的桌面设置中选择「${Product.NAME}」即可直接生效。",
                )
                OrangePreferenceDivider()
                TutorialStepRow(
                    title = "2. 自定义与自选包",
                    detail = "在「本机应用」可单枚换图或微调，顶部快捷栏可调$appearanceHint；修改后点底部「导出并安装」，桌面选用「${Product.CUSTOM}」。",
                )
                OrangePreferenceDivider()
                TutorialStepRow(
                    title = "3. 厂商主题与模块",
                    detail = "点底部导出条可切换 vivo ITZ、小米 MTZ、华为 HWT、荣耀 HNT、ColorOS 主题或 Magisk 模块；导入后在系统主题「混搭 → 图标」仅选图标。",
                )
                OrangePreferenceDivider()
                TutorialStepRow(
                    title = "4. 反馈与冲突处理",
                    detail = "缺图或想重绘可点顶栏反馈按钮发至 ${Feedback.EMAIL}；覆盖安装旧自选包若提示冲突，在导出页点「卸载冲突自选包」后再装即可。",
                )
            }

            OrangePreferenceCategory(title = "反馈与支持") {
                OrangeNavigationPreference(
                    title = "反馈邮箱",
                    summary = Feedback.EMAIL,
                    value = "复制",
                    leading = { ToastFeedbackIcon(size = 18.dp, tint = colors.primary) },
                    onClick = { copyText("反馈邮箱", Feedback.EMAIL, "已复制邮箱 ${Feedback.EMAIL}") },
                )
                OrangePreferenceDivider()
                OrangeNavigationPreference(
                    title = "打开反馈中心",
                    summary = "勾选待适配应用或重绘建议",
                    value = if (state.redrawItems.isNotEmpty()) "重绘 ${state.redrawItems.size}" else null,
                    onClick = { state.openFeedback(redrawOnly = false) },
                )
                OrangePreferenceDivider()
                OrangeNavigationPreference(
                    title = "作者主页与收款码",
                    summary = "访问 $AUTHOR_SITE_HOST（含收款码与项目信息）",
                    value = "打开",
                    leading = { ToastHeartIcon(filled = false, size = 18.dp, tint = colors.primary) },
                    onClick = {
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AUTHOR_SITE_URL)))
                        } catch (_: Exception) {
                            copyText("作者主页", AUTHOR_SITE_URL, "无法打开浏览器，已复制 $AUTHOR_SITE_URL")
                        }
                    },
                )
                OrangePreferenceDivider()
                OrangeTextPreference(
                    title = "复制网址",
                    summary = AUTHOR_SITE_URL,
                    value = "复制",
                    onClick = { copyText("作者主页", AUTHOR_SITE_URL, "已复制 $AUTHOR_SITE_URL") },
                )
            }

            OrangePreferenceCategory(
                title = "版本与维护",
                footer = footerText,
            ) {
                OrangeTextPreference(
                    title = "检查新版本",
                    summary = "当前版本 ${state.versionName}",
                    value = if (state.checkingUpdate) "检查中…" else "检查",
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
                OrangePreferenceDivider()
                OrangeNavigationPreference(
                    title = "重新扫描本机应用",
                    summary = if (state.appsLoading) "正在扫描…" else "刷新桌面启动入口与匹配状态",
                    leading = { ToastRefreshIcon(size = 18.dp, tint = colors.primary) },
                    enabled = !state.appsLoading,
                    onClick = {
                        onBack()
                        state.ensureAppsLoaded(force = true)
                    },
                )
            }
        }
    }
}

@Composable
private fun TutorialStepRow(title: String, detail: String) {
    val colors = OrangeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        OrangeText(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary,
        )
        OrangeText(
            text = detail,
            fontSize = 12.sp,
            color = colors.textSecondary,
        )
    }
}
