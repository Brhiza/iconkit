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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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

/** Full-screen About page: Support Author (top), individually collapsible illustrated tutorials, uniform feedback & updates. */
@Composable
internal fun AboutPage(
    state: ToastAppState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
) {
    val colors = OrangeTheme.colors
    val ctx = LocalContext.current
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    var expandedSteps by remember { mutableStateOf(emptySet<Int>()) }

    fun toggleStep(step: Int) {
        expandedSteps = if (step in expandedSteps) expandedSteps - step else expandedSteps + step
    }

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

            // 2. Individually collapsible illustrated tutorials (all collapsed by default)
            OrangePreferenceCategory(title = "使用图文教程") {
                CollapsibleTutorialItem(
                    step = 1,
                    title = "桌面直接应用",
                    subtitle = "适合支持第三方图标包的桌面",
                    expanded = 1 in expandedSteps,
                    onToggle = { toggleStep(1) },
                    diagram = { LauncherSelectIllustration(state = state) },
                ) {
                    TutorialBulletLine("①", "适用桌面：", "ColorOS 12+ / 一加 / 真我自带桌面，以及 Nova、Lawnchair、Smart 等第三方桌面；华为、荣耀、小米、vivo 原厂桌面请直接看第 3 步。")
                    TutorialBulletLine("②", "操作路径：", "长按桌面空白处 → 设置 / 个性化 → 图标 / 图标包 → 选中「${Product.NAME}」后点击应用。")
                    TutorialBulletLine("③", "什么时候去第 2 步：", "如果你只想换掉某几个不喜欢的图标，或者想统一调整大小、颜色、底板，直接到第 2 步导出「自选包」。")
                }

                OrangePreferenceDivider()

                CollapsibleTutorialItem(
                    step = 2,
                    title = "自定义外观与导出自选包",
                    subtitle = "换图 / 改大小 / 调色 / 底板",
                    expanded = 2 in expandedSteps,
                    onToggle = { toggleStep(2) },
                    diagram = { CustomExportIllustration(state = state) },
                ) {
                    val appearanceTip = if (Product.BACKDROP) "「底板」「大小」「调色」「系列」" else "「大小」「调色」「系列」"
                    TutorialBulletLine("①", "全局调整：", "在首页顶部快捷栏点击 $appearanceTip 即可实时预览；大小范围 70%–120%，不满意可随时点「重置」。")
                    TutorialBulletLine("②", "单枚定制：", "在「本机应用」点开任意应用，可改用本套备选图、系列图、相册/原图或其他图标包，也可单独微调这一枚的大小和色彩。")
                    TutorialBulletLine("③", "一键导出安装：", "推荐保持「仅本机应用」（只打包已装应用并自动压缩至 192px，体积很小）。点底部「导出并安装」，首次按提示开启「安装未知应用」权限。")
                    TutorialBulletLine("④", "启用新图标：", "自选包安装完成后，回到桌面图标包设置，改选「${Product.CUSTOM}」即可生效；以后改配置再点「安装生效」覆盖安装。")
                }

                OrangePreferenceDivider()

                CollapsibleTutorialItem(
                    step = 3,
                    title = "厂商主题与 Magisk 模块",
                    subtitle = "华为 / 荣耀 / 小米 / vivo / OPPO",
                    expanded = 3 in expandedSteps,
                    onToggle = { toggleStep(3) },
                    diagram = { ThemeExportIllustration() },
                ) {
                    TutorialBulletLine("①", "切换格式：", "点底部导出条左侧切换目标格式，建议开启「仅本机应用」减小体积、提高导入成功率。")
                    TutorialBulletLine("②", "华为 / 荣耀：", "导出 HWT 放入 Huawei/Themes/；导出 HNT 放入 Honor/Themes/（新版 MagicOS 若未识别放入 Android/data/com.hihonor.android.thememanager/files/Download/Honor/Themes/）。打开「主题 → 我的」应用或在混搭里只选「图标」。")
                    TutorialBulletLine("③", "vivo / iQOO：", "导出 ITZ（默认 320px，老工具可勾「192px 兼容模式」）。新版 i主题需配合 VFont（Shizuku）或 zTheme 等兼容工具导入并仅应用图标。")
                    TutorialBulletLine("④", "小米 / 澎湃：", "导出 MTZ 需通过设计师账号或第三方工具导入后在「混搭 → 图标」使用；有 Root（Magisk / KernelSU / APatch）可直接导出并刷入 Magisk 模块后重启。")
                    TutorialBulletLine("⑤", "OPPO / ColorOS：", "ColorOS 12+ 桌面可直接套用吐司 APK（无试用限制，优先推荐）；.theme 文件在部分系统版本存在 5 分钟试用限制。")
                }

                OrangePreferenceDivider()

                CollapsibleTutorialItem(
                    step = 4,
                    title = "反馈缺图、重绘与安装冲突",
                    subtitle = "邮箱兜底 / 一键卸载旧自选包",
                    expanded = 4 in expandedSteps,
                    onToggle = { toggleStep(4) },
                    diagram = { FeedbackConflictIllustration() },
                ) {
                    TutorialBulletLine("①", "反馈缺图：", "点主界面顶栏气泡按钮进入反馈中心，待适配应用已自动勾选。点底部「一键反馈」会自动复制收件邮箱并尝试唤起邮箱附件发送。")
                    TutorialBulletLine("②", "邮箱打不开怎么办：", "系统未装邮箱或被拦截时，会自动转为「导出 ZIP」。保存完会弹出「反馈包已保存」，可点「复制邮箱」或「分享附件」手动发至 ${Feedback.EMAIL}。")
                    TutorialBulletLine("③", "申请重绘图标：", "对某枚已适配图标不满意，在「本机应用」或「全部图库」点开该图标，点击「反馈重绘」写明原因，再从反馈中心一起提交。")
                    TutorialBulletLine("④", "安装报「软件包冲突」：", "卸载重装过主包、换机或装过他人导出的自选包时，本机签名密钥会不一致。新版导出页和安装前弹窗均已提供「卸载冲突自选包」，卸完返回应用会自动继续安装。")
                }
            }

            // 3. Uniform bottom Feedback & Version category (all action rows share OrangeTextPreference without leading icons)
            OrangePreferenceCategory(
                title = "反馈与版本",
                footer = footerText,
            ) {
                OrangeTextPreference(
                    title = "反馈邮箱",
                    summary = Feedback.EMAIL,
                    value = "复制",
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
                OrangeTextPreference(
                    title = "重新扫描本机应用",
                    summary = if (state.appsLoading) "正在扫描…" else "刷新桌面启动入口与匹配状态",
                    value = if (state.appsLoading) "扫描中…" else "扫描",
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
private fun CollapsibleTutorialItem(
    step: Int,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    diagram: @Composable () -> Unit,
    details: @Composable () -> Unit,
) {
    val colors = OrangeTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center,
            ) {
                OrangeText(
                    text = step.toString(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimary,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                OrangeText(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                )
                OrangeText(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (expanded) {
                ToastChevronUpIcon(size = 16.dp, tint = colors.textSecondary)
            } else {
                ToastChevronDownIcon(size = 16.dp, tint = colors.textSecondary)
            }
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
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
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    details()
                }
            }
        }
    }
}

@Composable
private fun TutorialBulletLine(marker: String, lead: String, body: String) {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        OrangeText(
            text = marker,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.primary,
        )
        OrangeText(
            text = "$lead$body",
            fontSize = 12.sp,
            color = colors.textSecondary,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DiagramArrow() {
    OrangeText("→", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = OrangeTheme.colors.primary)
}

@Composable
private fun LauncherSelectIllustration(state: ToastAppState) {
    val colors = OrangeTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MiniMockPill("桌面设置")
            DiagramArrow()
            MiniMockPill("图标包")
            DiagramArrow()
            MiniAccentPill("直接选中")
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .border(1.5.dp, colors.primary, G2RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToastIconImage(state.iconLoader, "t/toast_self", null, 30.dp)
            Column(modifier = Modifier.weight(1f)) {
                OrangeText(Product.NAME, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1)
                OrangeText("已选中并应用", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToastIconImage(state.iconLoader, "t/toast_self", null, 28.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                OrangeText("顶部快捷栏 / 点开单个应用", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (Product.BACKDROP) MiniMockPill("底板")
                    MiniAccentPill("大小")
                    MiniAccentPill("调色")
                    MiniMockPill("换图")
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(G2RoundedCornerShape(11.dp))
                    .background(colors.primary)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                OrangeText("底部：导出并安装（仅本机）", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.onPrimary, maxLines = 1)
            }
            DiagramArrow()
            Column(
                modifier = Modifier
                    .clip(G2RoundedCornerShape(11.dp))
                    .background(colors.cardSurface)
                    .border(1.5.dp, colors.primary, G2RoundedCornerShape(11.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OrangeText("桌面选", fontSize = 9.sp, color = colors.textSecondary, maxLines = 1)
                OrangeText(Product.CUSTOM, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = colors.primary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ThemeExportIllustration() {
    val colors = OrangeTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
            DiagramArrow()
            Column(
                modifier = Modifier
                    .clip(G2RoundedCornerShape(11.dp))
                    .background(colors.cardSurface)
                    .border(1.5.dp, colors.primary, G2RoundedCornerShape(11.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                OrangeText("主题 → 混搭", fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                MiniAccentPill("仅勾「图标」")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MiniMockPill("华为/荣耀：Themes/")
            MiniMockPill("vivo：VFont / zTheme")
        }
    }
}

@Composable
private fun FeedbackConflictIllustration() {
    val colors = OrangeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            OrangeText("缺图 / 重绘反馈", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1)
            MiniAccentPill("顶栏 → 一键反馈")
            OrangeText(
                "兜底：导出 ZIP 发\n${Feedback.EMAIL}",
                fontSize = 9.5.sp,
                color = colors.textSecondary,
                lineHeight = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(G2RoundedCornerShape(12.dp))
                .background(colors.cardSurface)
                .padding(horizontal = 9.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            OrangeText("安装报软件包冲突", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, maxLines = 1)
            MiniMockPill("卸载冲突自选包")
            OrangeText(
                "返回本应用后\n自动继续安装新包",
                fontSize = 9.5.sp,
                color = colors.textSecondary,
                lineHeight = 13.sp,
                maxLines = 2,
            )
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
