package com.alice.toast

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orange.core.motion.orangeOverScroll
import com.orange.core.shape.G2RoundedCornerShape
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

/** Full-screen About page: Support Author (top) -> collapsible illustrated tutorial (collapsed by default) -> feedback & updates. */
@Composable
internal fun AboutPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var tutorialExpanded by remember { mutableStateOf(false) }

    fun copyText(label: String, value: String, toastMessage: String) {
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, value))
        }
        state.toast(toastMessage)
    }

    val footerText = buildString {
        append("MIT 开源 · 各应用商标归各自权利人所有")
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 1. Top-most: Support Author
            OrangeCard(
                containerColor = colors.primary.copy(alpha = 0.10f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                onClick = {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AUTHOR_SITE_URL)))
                    } catch (_: Exception) {
                        copyText("作者主页", AUTHOR_SITE_URL, "无法打开浏览器，已复制 $AUTHOR_SITE_URL")
                    }
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        ToastHeartIcon(filled = true, size = 22.dp, tint = colors.primary)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OrangeText(
                            text = "支持作者",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        OrangeText(
                            text = "$AUTHOR_SITE_HOST · 收款码与作者主页",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OrangeTag("前往", tone = OrangeTagTone.Primary)
                }
            }

            // 2. Default-collapsed illustrated tutorial
            OrangeCard(
                containerColor = colors.cardSurface,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                onClick = { tutorialExpanded = !tutorialExpanded },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OrangeText(
                            text = "使用图文教程",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                        )
                        OrangeText(
                            text = if (tutorialExpanded) "点击收起" else "4 步看懂应用、自选导包与主题导出",
                            fontSize = 12.sp,
                            color = colors.textSecondary,
                        )
                    }
                    if (tutorialExpanded) {
                        ToastChevronUpIcon(size = 18.dp, tint = colors.textSecondary)
                    } else {
                        ToastChevronDownIcon(size = 18.dp, tint = colors.textSecondary)
                    }
                }
            }

            AnimatedVisibility(
                visible = tutorialExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TutorialDiagramCard(
                        step = "1",
                        title = "桌面直接应用",
                        detail = "在支持第三方图标包的桌面设置里，直接选中「${Product.NAME}」。",
                    ) {
                        LauncherSelectIllustration(state = state)
                    }
                    TutorialDiagramCard(
                        step = "2",
                        title = "自定义与导出自选包",
                        detail = "点应用换图或在顶部调大小/调色，再点底部「导出并安装」，桌面选「${Product.CUSTOM}」。",
                    ) {
                        CustomExportIllustration(state = state)
                    }
                    TutorialDiagramCard(
                        step = "3",
                        title = "厂商主题与模块",
                        detail = "点底部导出条切换 ITZ / MTZ / HWT / HNT / THEME / Magisk，导入后在「混搭」只勾「图标」。",
                    ) {
                        ThemeExportIllustration()
                    }
                    TutorialDiagramCard(
                        step = "4",
                        title = "缺图反馈与冲突处理",
                        detail = "顶栏反馈可一键发至 ${Feedback.EMAIL}；覆盖旧自选包报冲突时，在导出页点「卸载冲突自选包」再装。",
                    ) {
                        FeedbackConflictIllustration()
                    }
                }
            }

            // 3. Feedback & updates
            OrangePreferenceCategory(
                title = "反馈与版本",
                footer = footerText,
            ) {
                OrangeNavigationPreference(
                    title = "反馈邮箱",
                    summary = Feedback.EMAIL,
                    value = "复制",
                    leading = { ToastFeedbackIcon(size = 18.dp, tint = colors.primary) },
                    onClick = { copyText("反馈邮箱", Feedback.EMAIL, "已复制邮箱 ${Feedback.EMAIL}") },
                )
                OrangePreferenceDivider()
                OrangeTextPreference(
                    title = "检查新版本",
                    summary = "当前版本 v${state.versionName}",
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
private fun TutorialDiagramCard(
    step: String,
    title: String,
    detail: String,
    diagram: @Composable () -> Unit,
) {
    val colors = OrangeTheme.colors
    OrangeCard(
        containerColor = colors.cardSurface,
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    OrangeText(step, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary)
                }
                OrangeText(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(G2RoundedCornerShape(14.dp))
                    .background(colors.buttonGrayFill.copy(alpha = 0.72f))
                    .border(1.dp, colors.textPrimary.copy(alpha = 0.06f), G2RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 11.dp),
            ) {
                diagram()
            }
            OrangeText(detail, fontSize = 12.sp, color = colors.textSecondary)
        }
    }
}

@Composable
private fun LauncherSelectIllustration(state: ToastAppState) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MiniMockPill("桌面设置 → 图标包")
        OrangeText("→", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textTertiary)
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .border(1.5.dp, colors.primary, G2RoundedCornerShape(12.dp))
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            ToastIconImage(state.iconLoader, "t/toast_self", null, 28.dp)
            OrangeText(
                Product.NAME,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                ToastCheckIcon(size = 12.dp, tint = colors.onPrimary)
            }
        }
    }
}

@Composable
private fun CustomExportIllustration(state: ToastAppState) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ToastIconImage(state.iconLoader, "t/toast_self", null, 28.dp)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniAccentPill("大小 / 调色")
                OrangeText("或点单枚换图", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
            }
        }
        OrangeText("→", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textTertiary)
        Box(
            modifier = Modifier
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.primary)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OrangeText("导出并安装", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary, maxLines = 1)
                OrangeText(Product.CUSTOM, fontSize = 9.sp, color = colors.onPrimary.copy(alpha = 0.88f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun ThemeExportIllustration() {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniMockPill("ITZ")
                MiniMockPill("MTZ")
                MiniMockPill("HWT")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniMockPill("HNT")
                MiniMockPill("THEME")
                MiniMockPill("Magisk")
            }
        }
        OrangeText("→", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textTertiary)
        Column(
            modifier = Modifier
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .border(1.5.dp, colors.primary, G2RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            OrangeText("主题 → 混搭", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
            MiniAccentPill("仅勾「图标」")
        }
    }
}

@Composable
private fun FeedbackConflictIllustration() {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MiniAccentPill("一键反馈")
            OrangeText(
                Feedback.EMAIL,
                fontSize = 10.sp,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MiniMockPill("遇安装冲突")
            OrangeText("导出页点卸载重装", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun MiniMockPill(label: String) {
    val colors = OrangeTheme.colors
    Box(
        modifier = Modifier
            .clip(G2RoundedCornerShape(8.dp))
            .background(colors.cardSurface)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
        OrangeText(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
    }
}

@Composable
private fun MiniAccentPill(label: String) {
    val colors = OrangeTheme.colors
    Box(
        modifier = Modifier
            .clip(G2RoundedCornerShape(8.dp))
            .background(colors.primary.copy(alpha = 0.14f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        OrangeText(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.primary, maxLines = 1)
    }
}
