package com.alice.toast;

import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import static com.alice.toast.ToastUi.*;

/** Tab 3: Appearance settings (original priority, global & per-icon tone) and clean export cards. */
final class ExportPage {
    private final MainActivity a;
    private final CustomUi custom;
    private final ScrollView root;
    private final TextView summaryPill, globalToneSub, singleToneSub, progressText, cancelBtn;
    private final Switch preferSwitch;
    private final LinearLayout progressCard;
    private boolean updatingSwitch;

    ExportPage(MainActivity a, CustomUi custom) {
        this.a = a;
        this.custom = custom;

        root = new ScrollView(a);
        root.setBackgroundColor(MILK);
        root.setVerticalScrollBarEnabled(false);

        LinearLayout content = layout(a, true);
        content.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 24));

        LinearLayout header = layout(a, false);
        header.addView(text(a, "导出", 22, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        summaryPill = badge(a, "", ACCENT_SOFT, ACCENT);
        header.addView(summaryPill, -2, -2);
        content.addView(header, -1, dp(a, 44));

        // Live progress banner (visible only while exporting).
        progressCard = card(a);
        progressCard.setBackground(roundStroke(a, ACCENT_SOFT, 16, ACCENT, 1));
        LinearLayout pRow = layout(a, false);
        progressText = text(a, "正在导出…", 14, INK, true);
        pRow.addView(progressText, new LinearLayout.LayoutParams(0, -2, 1));
        cancelBtn = dangerButton(a, "取消导出");
        cancelBtn.setTextSize(13);
        cancelBtn.setMinHeight(dp(a, 34));
        cancelBtn.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        cancelBtn.setOnClickListener(v -> custom.cancelExport());
        pRow.addView(cancelBtn, -2, dp(a, 34));
        progressCard.addView(pRow, -1, -2);
        progressCard.setVisibility(View.GONE);
        content.addView(progressCard, gapTop(a, -2, 10));

        // Appearance card.
        content.addView(text(a, "外观与微调", 13, MUTED, true), gapTop(a, -2, 14));
        LinearLayout lookCard = card(a);
        lookCard.setPadding(dp(a, 14), dp(a, 6), dp(a, 14), dp(a, 6));

        preferSwitch = new Switch(a);
        preferSwitch.setText("优先使用锤子原版");
        preferSwitch.setTextSize(15);
        preferSwitch.setTextColor(INK);
        preferSwitch.setMinHeight(dp(a, 48));
        preferSwitch.setThumbTintList(ColorStateList.valueOf(ACCENT));
        preferSwitch.setOnCheckedChangeListener((v, checked) -> {
            if (!updatingSwitch) {
                custom.setPreferOriginals(checked);
                refresh();
            }
        });
        lookCard.addView(preferSwitch, -1, -2);
        lookCard.addView(divider(a));

        LinearLayout globalRow = actionRow(a, ToastIcons.tune(a, 18), "全局图标微调", "",
                () -> { if (!custom.isExportBusy()) custom.openGlobalTone(); });
        globalToneSub = findSubtitle(globalRow);
        lookCard.addView(globalRow, -1, -2);
        lookCard.addView(divider(a));

        LinearLayout singleRow = actionRow(a, ToastIcons.redraw(a, 18), "单枚图标微调", "",
                () -> { if (!custom.isExportBusy()) custom.openOverrideList(); });
        singleToneSub = findSubtitle(singleRow);
        lookCard.addView(singleRow, -1, -2);
        content.addView(lookCard, gapTop(a, -2, 8));

        // Recommended & direct APK.
        ExportDialog rec = ExportDialog.recommendedForDevice();
        content.addView(text(a, "桌面图标包", 13, MUTED, true), gapTop(a, -2, 18));
        LinearLayout apkCard = card(a);
        apkCard.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 4));
        addExportRow(apkCard, ExportDialog.APK, "安装后在桌面选用，无试用限制", rec == ExportDialog.APK);
        content.addView(apkCard, gapTop(a, -2, 8));

        // Vendor themes.
        content.addView(text(a, "厂商主题", 13, MUTED, true), gapTop(a, -2, 18));
        LinearLayout themeCard = card(a);
        themeCard.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 4));
        ExportDialog[] themes = {ExportDialog.VIVO, ExportDialog.HUAWEI, ExportDialog.HONOR, ExportDialog.XIAOMI, ExportDialog.OPPO};
        String[] themeSubs = {
            "320 px（可选 192 px 兼容），≤2000 图",
            "完整主题壳，混搭只选「图标」",
            "完整主题壳，自动控容 ≤96 MB",
            "完整主题壳，需设计师或工具导入",
            "ColorOS 12+ 建议直接用 APK"
        };
        for (int i = 0; i < themes.length; i++) {
            if (i > 0) themeCard.addView(divider(a));
            addExportRow(themeCard, themes[i], themeSubs[i], rec == themes[i]);
        }
        content.addView(themeCard, gapTop(a, -2, 8));

        // Advanced formats.
        content.addView(text(a, "其他导出", 13, MUTED, true), gapTop(a, -2, 18));
        LinearLayout otherCard = card(a);
        otherCard.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 4));
        addExportRow(otherCard, ExportDialog.MAGISK, "KernelSU / APatch / Magisk 通用", false);
        otherCard.addView(divider(a));
        addExportRow(otherCard, ExportDialog.PNG, "192 px 透明 PNG 压缩包", false);
        content.addView(otherCard, gapTop(a, -2, 8));

        root.addView(content, new ScrollView.LayoutParams(-1, -2));
        refresh();
    }

    private void addExportRow(LinearLayout parent, ExportDialog target, String sub, boolean recommended) {
        LinearLayout row = actionRow(a, ToastIcons.export(a, 18), target.label, sub, () -> {
            if (custom.isExportBusy()) {
                a.message("正在导出中，请先等待完成或取消");
                return;
            }
            target.confirmSheet(a, custom.exportSummary());
        });
        if (recommended) {
            TextView tag = badge(a, "推荐", SUCCESS_SOFT, SUCCESS);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(a, 6);
            row.addView(tag, row.getChildCount() - 1, lp);
        }
        parent.addView(row, -1, -2);
    }

    private TextView findSubtitle(LinearLayout row) {
        if (row.getChildCount() >= 2 && row.getChildAt(1) instanceof LinearLayout) {
            LinearLayout copy = (LinearLayout) row.getChildAt(1);
            if (copy.getChildCount() >= 2 && copy.getChildAt(1) instanceof TextView) {
                return (TextView) copy.getChildAt(1);
            }
        }
        TextView fallback = text(a, "", 12, MUTED, false);
        return fallback;
    }

    View rootView() { return root; }

    void applyInsets(int left, int top, int right, int bottom) {
        int h = a.horizontalPadding(0);
        root.setPadding(left + h, top, right + h, bottom);
    }

    void refresh() {
        IconTone.Profile profile = custom.toneProfile();
        updatingSwitch = true;
        preferSwitch.setChecked(custom.preferOriginals());
        updatingSwitch = false;
        preferSwitch.setEnabled(!custom.isExportBusy());
        globalToneSub.setText(profile.global.isDefault() ? "当前为默认效果" : profile.global.summary());
        int overrides = profile.overrideCount();
        singleToneSub.setText(overrides == 0 ? "点开任意图标即可单独微调" : "已单独微调 " + overrides + " 枚，优先于全局");
        summaryPill.setText(custom.exportSummary());
        boolean busy = custom.isExportBusy();
        progressCard.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (busy) progressText.setText(custom.exportStatus());
    }
}
