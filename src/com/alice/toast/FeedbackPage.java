package com.alice.toast;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import java.util.List;

import static com.alice.toast.ToastUi.*;

/** Tab 4: Feedback center (missing apps + redraw queue), updates, and concise usage guide. */
final class FeedbackPage {
    private final MainActivity a;
    private final CustomUi custom;
    private final RedrawStore redrawStore;
    private final Updates.Screen updates;
    private final ScrollView root;
    private final TextView redrawBadge, redrawEmpty, sendRedrawBtn, versionSub;
    private final LinearLayout redrawList;
    private final Switch autoSwitch, pendingSwitch;
    private final View pendingDivider;
    private boolean updatingSwitches;

    FeedbackPage(MainActivity a, CustomUi custom, RedrawStore redrawStore, Updates.Screen updates) {
        this.a = a;
        this.custom = custom;
        this.redrawStore = redrawStore;
        this.updates = updates;

        root = new ScrollView(a);
        root.setBackgroundColor(MILK);
        root.setVerticalScrollBarEnabled(false);

        LinearLayout content = layout(a, true);
        content.setPadding(dp(a, 16), dp(a, 12), dp(a, 16), dp(a, 24));

        LinearLayout header = layout(a, false);
        header.addView(text(a, "反馈与关于", 22, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        root.setTag("feedback_page");
        content.addView(header, -1, dp(a, 44));

        // Feedback actions card.
        content.addView(text(a, "反馈中心", 13, MUTED, true), gapTop(a, -2, 12));
        LinearLayout fbCard = card(a);
        fbCard.setPadding(dp(a, 14), dp(a, 4), dp(a, 14), dp(a, 4));
        fbCard.addView(actionRow(a, ToastIcons.feedback(a, 18), "提交适配反馈",
                "勾选未适配或按包名匹配的应用，打包发给维护者", () -> custom.openFeedback(false)));
        content.addView(fbCard, gapTop(a, -2, 8));

        // Redraw queue card.
        LinearLayout redrawHead = layout(a, false);
        redrawHead.addView(text(a, "图标重绘建议", 13, MUTED, true), new LinearLayout.LayoutParams(0, -2, 1));
        redrawBadge = badge(a, "", ACCENT_SOFT, ACCENT);
        redrawHead.addView(redrawBadge, -2, -2);
        content.addView(redrawHead, gapTop(a, -2, 18));

        LinearLayout redrawCard = card(a);
        redrawCard.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 12));
        redrawEmpty = multiline(a, "在「图库」或「本机」点开任意吐司原创图标，选择「不满意 · 建议重绘」即可加入。", 13, MUTED);
        redrawCard.addView(redrawEmpty, -1, -2);
        redrawList = layout(a, true);
        redrawCard.addView(redrawList, -1, -2);
        sendRedrawBtn = primaryButton(a, "查看并发送重绘建议");
        sendRedrawBtn.setOnClickListener(v -> custom.openFeedback(true));
        redrawCard.addView(sendRedrawBtn, gapTop(a, dp(a, 44), 10));
        content.addView(redrawCard, gapTop(a, -2, 8));

        // Updates card.
        content.addView(text(a, "版本更新", 13, MUTED, true), gapTop(a, -2, 18));
        LinearLayout upCard = card(a);
        upCard.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 8));
        LinearLayout vRow = layout(a, false);
        LinearLayout vCopy = layout(a, true);
        vCopy.addView(text(a, Product.NAME, 16, INK, true));
        versionSub = text(a, updates == null ? "" : "当前版本 " + updates.versionName(), 12, MUTED, false);
        vCopy.addView(versionSub, gapTop(a, -2, 2));
        vRow.addView(vCopy, new LinearLayout.LayoutParams(0, -2, 1));
        TextView checkBtn = secondaryButton(a, "检查更新");
        checkBtn.setTextSize(13);
        checkBtn.setMinHeight(dp(a, 38));
        checkBtn.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        checkBtn.setOnClickListener(v -> { if (updates != null) updates.checkManual(); });
        vRow.addView(checkBtn, -2, dp(a, 38));
        upCard.addView(vRow, -1, -2);

        upCard.addView(divider(a), gapTop(a, 1, 10));
        autoSwitch = new Switch(a);
        autoSwitch.setText("打开时自动检查更新（每 24 小时最多一次）");
        autoSwitch.setTextSize(13);
        autoSwitch.setTextColor(INK);
        autoSwitch.setMinHeight(dp(a, 44));
        autoSwitch.setThumbTintList(ColorStateList.valueOf(ACCENT));
        autoSwitch.setOnCheckedChangeListener((v, on) -> {
            if (!updatingSwitches && updates != null) updates.setAutomatic(on);
        });
        upCard.addView(autoSwitch, -1, -2);

        pendingDivider = divider(a);
        upCard.addView(pendingDivider);
        pendingSwitch = new Switch(a);
        pendingSwitch.setText("反馈后下次打开提醒新版");
        pendingSwitch.setTextSize(13);
        pendingSwitch.setTextColor(INK);
        pendingSwitch.setMinHeight(dp(a, 44));
        pendingSwitch.setThumbTintList(ColorStateList.valueOf(ACCENT));
        pendingSwitch.setOnCheckedChangeListener((v, on) -> {
            if (!updatingSwitches && updates != null) updates.setPending(on);
            refresh();
        });
        upCard.addView(pendingSwitch, -1, -2);
        content.addView(upCard, gapTop(a, -2, 8));

        // Concise guide card.
        content.addView(text(a, "使用说明", 13, MUTED, true), gapTop(a, -2, 18));
        LinearLayout guideCard = card(a);
        addBullet(guideCard, "整套应用", "在支持第三方图标包的桌面设置里选择「" + Product.NAME + "」。");
        addBullet(guideCard, "单枚替换", "长按桌面图标选择编辑，直接从吐司图库挑选（微调会同步生效）。");
        addBullet(guideCard, "批量自选与主题", "在「本机」替换图标，再去「导出」生成个性版 APK、厂商主题或 Magisk 模块。");
        TextView copyRight = text(a, MainActivity.COPYRIGHT, 11, MUTED, false);
        copyRight.setGravity(Gravity.CENTER);
        guideCard.addView(copyRight, gapTop(a, -2, 8));
        content.addView(guideCard, gapTop(a, -2, 8));

        root.addView(content, new ScrollView.LayoutParams(-1, -2));
        refresh();
    }

    private void addBullet(LinearLayout parent, String title, String body) {
        LinearLayout block = layout(a, true);
        block.addView(text(a, title, 14, INK, true));
        block.addView(multiline(a, body, 12, MUTED), gapTop(a, -2, 2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(a, 8);
        parent.addView(block, lp);
    }

    View rootView() { return root; }

    void applyInsets(int left, int top, int right, int bottom) {
        int h = a.horizontalPadding(0);
        root.setPadding(left + h, top, right + h, bottom);
    }

    void refresh() {
        List<RedrawStore.Item> items = redrawStore.list();
        int n = items.size();
        redrawBadge.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        redrawBadge.setText("已标记 " + n + " 枚");
        redrawEmpty.setVisibility(n == 0 ? View.VISIBLE : View.GONE);
        redrawList.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        sendRedrawBtn.setVisibility(n > 0 ? View.VISIBLE : View.GONE);
        redrawList.removeAllViews();

        int shown = Math.min(5, n);
        for (int i = 0; i < shown; i++) {
            if (i > 0) redrawList.addView(divider(a));
            RedrawStore.Item item = items.get(i);
            LinearLayout row = layout(a, false);
            row.setPadding(0, dp(a, 8), 0, dp(a, 8));
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            a.bindImage(iv, "t/" + item.iconId);
            row.addView(iv, dp(a, 40), dp(a, 40));

            LinearLayout copy = layout(a, true);
            copy.setPadding(dp(a, 10), 0, dp(a, 6), 0);
            copy.addView(text(a, item.iconName + (item.appLabel.isEmpty() ? "" : " · " + item.appLabel), 14, INK, true));
            copy.addView(text(a, item.summaryText(), 11, ACCENT, false), gapTop(a, -2, 2));
            row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

            ImageView del = new ImageView(a);
            Drawable trash = ToastIcons.trash(a, 16);
            trash.setTint(DANGER);
            del.setImageDrawable(trash);
            del.setBackground(ripple(a, DANGER_SOFT, 10, 0));
            int pad = dp(a, 8);
            del.setPadding(pad, pad, pad, pad);
            del.setContentDescription("移除重绘标记");
            del.setOnClickListener(v -> {
                redrawStore.remove(item.key());
                refresh();
                a.syncNavBadges();
            });
            row.addView(del, dp(a, 34), dp(a, 34));
            redrawList.addView(row, -1, -2);
        }
        if (n > shown) {
            TextView more = text(a, "还有 " + (n - shown) + " 枚未展开，点击下方查看全部", 11, MUTED, false);
            more.setGravity(Gravity.CENTER);
            redrawList.addView(more, gapTop(a, -2, 6));
        }

        if (updates != null) {
            updatingSwitches = true;
            versionSub.setText("当前版本 " + updates.versionName());
            autoSwitch.setChecked(updates.isAutomatic());
            boolean hasPending = updates.hasPending();
            pendingDivider.setVisibility(hasPending ? View.VISIBLE : View.GONE);
            pendingSwitch.setVisibility(hasPending ? View.VISIBLE : View.GONE);
            pendingSwitch.setChecked(hasPending);
            updatingSwitches = false;
        }
    }
}
