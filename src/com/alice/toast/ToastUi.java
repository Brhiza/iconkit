package com.alice.toast;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Warm-toast visual tokens, lightweight components, FlowLayout, and custom bottom sheet. */
final class ToastUi {
    static final int INK = 0xff3e2618;
    static final int MUTED = 0xff7f6550;
    static final int ACCENT = 0xffb04518;
    static final int ACCENT_SOFT = 0xfffbe9dd;
    static final int MILK = 0xfffff9f1;
    static final int SURFACE = 0xffffffff;
    static final int CREAM = 0xfff6e8d9;
    static final int BORDER = 0xffeadcd0;
    static final int DANGER = 0xffc63b2b;
    static final int DANGER_SOFT = 0xfffdebe8;
    static final int SUCCESS = 0xff2f7a4b;
    static final int SUCCESS_SOFT = 0xffe8f5ec;

    private ToastUi() {}

    static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable round(Context c, int fill, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(c, radiusDp));
        return bg;
    }

    static GradientDrawable roundStroke(Context c, int fill, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable bg = round(c, fill, radiusDp);
        bg.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        return bg;
    }

    static Drawable ripple(Context c, int fill, int radiusDp, int strokeColor) {
        GradientDrawable content = strokeColor == 0
                ? round(c, fill, radiusDp)
                : roundStroke(c, fill, radiusDp, strokeColor, 1);
        GradientDrawable mask = round(c, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(0x1f3e2618), content, mask);
    }

    static LinearLayout layout(Context c, boolean vertical) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) box.setGravity(Gravity.CENTER_VERTICAL);
        return box;
    }

    static TextView text(Context c, String value, int sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    static TextView multiline(Context c, String value, int sp, int color) {
        TextView t = new TextView(c);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(dp(c, 2), 1.1f);
        return t;
    }

    static TextView primaryButton(Context c, String label) {
        TextView b = text(c, label, 15, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(c, ACCENT, 14, 0));
        b.setPadding(dp(c, 16), 0, dp(c, 16), 0);
        b.setMinHeight(dp(c, 46));
        b.setFocusable(true);
        return b;
    }

    static TextView secondaryButton(Context c, String label) {
        TextView b = text(c, label, 14, INK, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(c, CREAM, 14, 0));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setMinHeight(dp(c, 44));
        b.setFocusable(true);
        return b;
    }

    static TextView dangerButton(Context c, String label) {
        TextView b = text(c, label, 14, DANGER, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(ripple(c, DANGER_SOFT, 14, 0));
        b.setPadding(dp(c, 14), 0, dp(c, 14), 0);
        b.setMinHeight(dp(c, 44));
        b.setFocusable(true);
        return b;
    }

    static TextView pill(Context c, String label, boolean active) {
        TextView b = text(c, label, 13, active ? Color.WHITE : MUTED, active);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 13), 0, dp(c, 13), 0);
        b.setBackground(ripple(c, active ? INK : CREAM, 18, 0));
        b.setFocusable(true);
        return b;
    }

    static void stylePill(Context c, TextView b, boolean active) {
        b.setTextColor(active ? Color.WHITE : MUTED);
        b.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        b.setBackground(ripple(c, active ? INK : CREAM, 18, 0));
    }

    static TextView badge(Context c, String label, int bg, int fg) {
        TextView t = text(c, label, 11, fg, true);
        t.setBackground(round(c, bg, 8));
        t.setPadding(dp(c, 7), dp(c, 2), dp(c, 7), dp(c, 2));
        return t;
    }

    static LinearLayout card(Context c) {
        LinearLayout box = layout(c, true);
        box.setBackground(roundStroke(c, SURFACE, 18, BORDER, 1));
        int p = dp(c, 14);
        box.setPadding(p, p, p, p);
        return box;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, 1);
        v.setLayoutParams(lp);
        return v;
    }

    static LinearLayout actionRow(Context c, Drawable icon, String title, String subtitle, Runnable onClick) {
        return actionRow(c, icon, title, subtitle, INK, onClick);
    }

    static LinearLayout actionRow(Context c, Drawable icon, String title, String subtitle, int titleColor, Runnable onClick) {
        LinearLayout row = layout(c, false);
        row.setBackground(ripple(c, Color.TRANSPARENT, 12, 0));
        row.setPadding(dp(c, 6), dp(c, 11), dp(c, 6), dp(c, 11));
        if (icon != null) {
            icon.setTint(titleColor == DANGER ? DANGER : ACCENT);
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(icon);
            iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(c, 36), dp(c, 36));
            iconLp.rightMargin = dp(c, 10);
            iv.setBackground(round(c, titleColor == DANGER ? DANGER_SOFT : ACCENT_SOFT, 10));
            int pad = dp(c, 8);
            iv.setPadding(pad, pad, pad, pad);
            row.addView(iv, iconLp);
        }
        LinearLayout copy = layout(c, true);
        copy.addView(text(c, title, 15, titleColor, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = text(c, subtitle, 12, MUTED, false);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(-1, -2);
            subLp.topMargin = dp(c, 2);
            copy.addView(sub, subLp);
        }
        row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        if (onClick != null) {
            Drawable arrow = ToastIcons.chevron(c, 18);
            arrow.setTint(MUTED);
            ImageView chev = new ImageView(c);
            chev.setImageDrawable(arrow);
            row.addView(chev, dp(c, 18), dp(c, 18));
            row.setOnClickListener(v -> onClick.run());
        }
        return row;
    }

    static LinearLayout.LayoutParams gapTop(Context c, int heightPx, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, heightPx);
        lp.topMargin = dp(c, topDp);
        return lp;
    }

    static Dialog showSheet(Activity a, View content) {
        Dialog dialog = new Dialog(a, R.style.AppTheme);
        dialog.setCanceledOnTouchOutside(true);
        dialog.setCancelable(true);

        FrameLayout backdrop = new FrameLayout(a);
        backdrop.setBackgroundColor(Color.TRANSPARENT);
        backdrop.setOnClickListener(v -> dialog.dismiss());

        LinearLayout sheet = layout(a, true);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(MILK);
        float topR = dp(a, 24);
        sheetBg.setCornerRadii(new float[]{topR, topR, topR, topR, 0, 0, 0, 0});
        sheet.setBackground(sheetBg);
        sheet.setClickable(true);
        sheet.setFocusable(true);
        sheet.setElevation(dp(a, 12));

        View handle = new View(a);
        handle.setBackground(round(a, 0xffd5c5b6, 3));
        LinearLayout.LayoutParams handleLp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 4));
        handleLp.gravity = Gravity.CENTER_HORIZONTAL;
        handleLp.topMargin = dp(a, 10);
        handleLp.bottomMargin = dp(a, 8);
        sheet.addView(handle, handleLp);

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        if (content.getParent() instanceof ViewGroup) {
            ((ViewGroup) content.getParent()).removeView(content);
        }
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        sheet.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));

        int screenW = a.getResources().getDisplayMetrics().widthPixels;
        int maxW = dp(a, 560);
        FrameLayout.LayoutParams sheetLp = new FrameLayout.LayoutParams(
                Math.min(screenW, maxW), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        backdrop.addView(sheet, sheetLp);

        backdrop.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, r, b, t;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                l = bars.left;
                t = bars.top;
                r = bars.right;
                b = Math.max(bars.bottom, ime.bottom);
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            sheet.setPadding(dp(a, 16), 0, dp(a, 16), b + dp(a, 14));
            backdrop.setPadding(l, t + dp(a, 24), r, 0);
            int curW = a.getResources().getDisplayMetrics().widthPixels - l - r;
            FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) sheet.getLayoutParams();
            lp.width = Math.max(dp(a, 280), Math.min(curW, maxW));
            sheet.setLayoutParams(lp);
            return insets;
        });

        dialog.setContentView(backdrop);
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setDimAmount(0.42f);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
            if (Build.VERSION.SDK_INT >= 30) {
                w.setDecorFitsSystemWindows(false);
            }
        }
        dialog.show();
        return dialog;
    }

    /** Wrapping horizontal chip container for multi-select reason pills. */
    static final class FlowLayout extends ViewGroup {
        private final int hGap;
        private final int vGap;

        FlowLayout(Context context, int hGapDp, int vGapDp) {
            super(context);
            hGap = dp(context, hGapDp);
            vGap = dp(context, vGapDp);
        }

        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxWidth = MeasureSpec.getSize(widthMeasureSpec);
            int widthMode = MeasureSpec.getMode(widthMeasureSpec);
            int x = getPaddingLeft();
            int y = getPaddingTop();
            int rowH = 0;
            int maxRight = x;
            int limit = widthMode == MeasureSpec.UNSPECIFIED ? Integer.MAX_VALUE : maxWidth - getPaddingRight();

            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                measureChild(child, widthMeasureSpec, heightMeasureSpec);
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                if (x > getPaddingLeft() && x + cw > limit) {
                    x = getPaddingLeft();
                    y += rowH + vGap;
                    rowH = 0;
                }
                x += cw + hGap;
                maxRight = Math.max(maxRight, x - hGap);
                rowH = Math.max(rowH, ch);
            }
            int totalW = widthMode == MeasureSpec.EXACTLY ? maxWidth : Math.min(maxWidth, maxRight + getPaddingRight());
            int totalH = y + rowH + getPaddingBottom();
            setMeasuredDimension(resolveSize(totalW, widthMeasureSpec), resolveSize(totalH, heightMeasureSpec));
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int x = getPaddingLeft();
            int y = getPaddingTop();
            int rowH = 0;
            int limit = (r - l) - getPaddingRight();
            int count = getChildCount();
            for (int i = 0; i < count; i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                int cw = child.getMeasuredWidth();
                int ch = child.getMeasuredHeight();
                if (x > getPaddingLeft() && x + cw > limit) {
                    x = getPaddingLeft();
                    y += rowH + vGap;
                    rowH = 0;
                }
                child.layout(x, y, x + cw, y + ch);
                x += cw + hGap;
                rowH = Math.max(rowH, ch);
            }
        }
    }
}
