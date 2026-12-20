package com.alice.toast;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Space;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.alice.toast.ToastUi.*;

/** Bottom-sheet fine-tuning editor for global tone, single-icon overrides, and override management. */
final class ToneDialog {
    private static final int[] MINIMA = {IconTone.MIN_SCALE, -30, -40, 0, -30};
    private static final int[] MAXIMA = {IconTone.MAX_SCALE, 30, 40, 160, 30};
    private static final String[] LABELS = {"大小", "亮度", "冷暖", "饱和度", "对比度"};
    private static final String[] PRESET_NAMES = {"默认", "明亮", "冷白", "暖调", "黑白"};
    private static final IconTone[] PRESETS = {
        IconTone.DEFAULT,
        new IconTone(8, -7, 108, 3),
        new IconTone(4, -18, 100, 2),
        new IconTone(3, 14, 95, 0),
        new IconTone(2, 0, 0, 8)
    };

    private ToneDialog() {}

    static void showGlobal(MainActivity a, IconTone.Profile profile, String localSample,
                           Consumer<IconTone> onSave, Runnable onManageOverrides) {
        IconTone initial = profile == null ? IconTone.DEFAULT : profile.global;
        LinearLayout body = layout(a, true);
        boolean[] dark = {true};
        boolean[] updating = {false};

        LinearLayout header = layout(a, false);
        header.addView(text(a, "全局图标微调", 19, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        TextView bgToggle = secondaryButton(a, "浅色预览");
        bgToggle.setTextSize(12);
        bgToggle.setMinHeight(dp(a, 34));
        bgToggle.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        header.addView(bgToggle, -2, dp(a, 34));
        body.addView(header, -1, dp(a, 40));

        LinearLayout sample = layout(a, true);
        sample.setPadding(dp(a, 6), dp(a, 8), dp(a, 6), dp(a, 8));
        sample.setBackground(round(a, 0xff292c34, 16));
        bgToggle.setOnClickListener(v -> {
            dark[0] = !dark[0];
            sample.setBackground(round(a, dark[0] ? 0xff292c34 : 0xffe6e9ed, 16));
            bgToggle.setText(dark[0] ? "浅色预览" : "深色预览");
        });

        String[] preferredIds = {"iconbe3df197", "iconc0cc5517", "icon9b94ba82", "cn_red",
                "cn_meituan", "icon98e57426", "icon23c27238", "icon2613de68"};
        List<String> fallback = a.sampleToastKeys(8);
        int fbIdx = 0;
        ImageView[] images = new ImageView[preferredIds.length];
        String[] keys = new String[preferredIds.length];
        LinearLayout row = null;
        for (int i = 0; i < preferredIds.length; i++) {
            if (i % 4 == 0) {
                row = layout(a, false);
                sample.addView(row, -1, dp(a, 58));
            }
            ImageView image = images[i] = new ImageView(a);
            int pad = dp(a, 9);
            image.setPadding(pad, pad, pad, pad);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(image, new LinearLayout.LayoutParams(0, -1, 1));
            String resolved = null;
            if (i == 6) {
                String defOrig = "s_7c5bef4db09e4f29884bbba9eb28469c";
                resolved = a.hasOriginalAsset(defOrig) ? "s/" + defOrig : a.sampleOriginalKey();
            } else if (i == 7 && localSample != null) {
                resolved = localSample;
            } else if (a.hasIcon(preferredIds[i])) {
                resolved = "t/" + preferredIds[i];
            }
            if (resolved == null && !fallback.isEmpty()) resolved = fallback.get((fbIdx++) % fallback.size());
            keys[i] = resolved;
            a.bindImage(image, keys[i]);
        }
        body.addView(sample, gapTop(a, -2, 10));

        TextView[] presetBtns = new TextView[PRESETS.length];
        SeekBar[] controls = new SeekBar[5];
        TextView[] values = new TextView[5];
        IconTone[] current = {initial};

        LinearLayout options = layout(a, false);
        body.addView(options, gapTop(a, dp(a, 36), 12));

        CheckBox official = makeCheck(a, "同时调整锤子原版", initial.official);
        CheckBox local = makeCheck(a, "同时调整本地图标", initial.local);

        Runnable applyUi = () -> {
            IconTone t = new IconTone(
                controls[1].getProgress() + MINIMA[1],
                controls[2].getProgress() + MINIMA[2],
                controls[3].getProgress() + MINIMA[3],
                controls[4].getProgress() + MINIMA[4],
                controls[0].getProgress() + MINIMA[0],
                official.isChecked(),
                local.isChecked()
            );
            current[0] = t;
            for (int i = 0; i < images.length; i++) {
                boolean applied = t.applies(keys[i]);
                images[i].setColorFilter(applied ? t.filter : null);
                float f = applied ? t.scaleFactor() : 1f;
                images[i].setScaleX(f);
                images[i].setScaleY(f);
            }
            updateSlidersText(controls, values);
            stylePresets(a, presetBtns, t);
        };

        buildPresets(a, options, presetBtns, idx -> {
            IconTone preset = PRESETS[idx];
            IconTone next = idx == 0 ? IconTone.DEFAULT
                    : new IconTone(preset.brightness, preset.warmth, preset.saturation, preset.contrast,
                    current[0].scale, official.isChecked(), local.isChecked());
            updating[0] = true;
            setControls(controls, next);
            updating[0] = false;
            applyUi.run();
        });
        buildSliders(a, body, controls, values, updating, applyUi);

        official.setOnCheckedChangeListener((v, on) -> { if (!updating[0]) applyUi.run(); });
        local.setOnCheckedChangeListener((v, on) -> { if (!updating[0]) applyUi.run(); });

        TextView scopeHint = text(a, "默认仅微调吐司原创，可按需勾选其他来源", 12, MUTED, false);
        body.addView(scopeHint, gapTop(a, -2, 8));
        LinearLayout scopeRow = layout(a, false);
        scopeRow.addView(official, new LinearLayout.LayoutParams(0, dp(a, 42), 1));
        scopeRow.addView(local, new LinearLayout.LayoutParams(0, dp(a, 42), 1));
        body.addView(scopeRow, -1, dp(a, 42));

        Dialog[] ref = new Dialog[1];
        int overrideCount = profile == null ? 0 : profile.overrideCount();
        if (overrideCount > 0 && onManageOverrides != null) {
            LinearLayout banner = layout(a, false);
            banner.setBackground(round(a, ACCENT_SOFT, 12));
            banner.setPadding(dp(a, 12), dp(a, 8), dp(a, 8), dp(a, 8));
            banner.addView(text(a, "另有 " + overrideCount + " 枚单枚微调优先于全局", 12, ACCENT, true),
                    new LinearLayout.LayoutParams(0, -2, 1));
            TextView manage = text(a, "管理", 13, ACCENT, true);
            manage.setPadding(dp(a, 10), dp(a, 4), dp(a, 10), dp(a, 4));
            manage.setBackground(ripple(a, Color.WHITE, 10, 0));
            manage.setOnClickListener(v -> {
                if (ref[0] != null) ref[0].dismiss();
                onManageOverrides.run();
            });
            banner.addView(manage, -2, -2);
            body.addView(banner, gapTop(a, -2, 8));
        }

        LinearLayout actions = layout(a, false);
        TextView cancel = secondaryButton(a, "取消");
        TextView save = primaryButton(a, "保存全局");
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(a, 46), 1));
        actions.addView(new Space(a), dp(a, 10), 1);
        actions.addView(save, new LinearLayout.LayoutParams(0, dp(a, 46), 1.4f));
        body.addView(actions, gapTop(a, dp(a, 46), 14));

        updating[0] = true;
        setControls(controls, initial);
        updating[0] = false;
        applyUi.run();

        Dialog dialog = ref[0] = showSheet(a, body);
        cancel.setOnClickListener(v -> dialog.dismiss());
        save.setOnClickListener(v -> {
            dialog.dismiss();
            onSave.accept(current[0]);
        });
    }

    static void showSingle(MainActivity a, String key, String label, IconTone.Profile profile,
                           Consumer<IconTone> onSave, Runnable onReset) {
        IconTone existing = profile == null ? null : profile.overrides.get(key);
        IconTone baseFallback = profile != null && profile.global.applies(key) ? profile.global : IconTone.DEFAULT;
        IconTone initial = existing != null ? existing : baseFallback;

        LinearLayout body = layout(a, true);
        boolean[] dark = {true};
        boolean[] updating = {false};

        LinearLayout header = layout(a, false);
        LinearLayout titleBox = layout(a, true);
        titleBox.addView(text(a, "微调此图标", 19, INK, true));
        TextView sub = text(a, label + (existing != null ? " · 已单独微调" : " · 当前跟随全局"), 12,
                existing != null ? ACCENT : MUTED, existing != null);
        titleBox.addView(sub, gapTop(a, -2, 2));
        header.addView(titleBox, new LinearLayout.LayoutParams(0, -2, 1));
        TextView bgToggle = secondaryButton(a, "浅色预览");
        bgToggle.setTextSize(12);
        bgToggle.setMinHeight(dp(a, 34));
        bgToggle.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        header.addView(bgToggle, -2, dp(a, 34));
        body.addView(header, -1, -2);

        // Side-by-side comparison: neighbor reference (global tone) vs target icon (live tone).
        LinearLayout stage = layout(a, false);
        stage.setPadding(dp(a, 12), dp(a, 14), dp(a, 12), dp(a, 12));
        stage.setBackground(round(a, 0xff292c34, 18));

        String refKey = pickReferenceKey(a, key);
        LinearLayout refCol = layout(a, true);
        refCol.setGravity(Gravity.CENTER);
        ImageView refImg = new ImageView(a);
        refImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        a.bindImage(refImg, refKey);
        IconTone refTone = profile == null ? null : profile.resolve(refKey);
        if (refTone != null) {
            refImg.setColorFilter(refTone.filter);
            refImg.setScaleX(refTone.scaleFactor());
            refImg.setScaleY(refTone.scaleFactor());
        }
        refCol.addView(refImg, dp(a, 76), dp(a, 76));
        TextView refCap = text(a, "参考图标（全局）", 11, 0xffd7d9df, false);
        refCap.setGravity(Gravity.CENTER);
        refCol.addView(refCap, gapTop(a, -2, 8));

        LinearLayout curCol = layout(a, true);
        curCol.setGravity(Gravity.CENTER);
        ImageView curImg = new ImageView(a);
        curImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        a.bindImage(curImg, key);
        curCol.addView(curImg, dp(a, 76), dp(a, 76));
        TextView curCap = text(a, "当前图标（实时）", 11, Color.WHITE, true);
        curCap.setGravity(Gravity.CENTER);
        curCol.addView(curCap, gapTop(a, -2, 8));

        View stageDiv = new View(a);
        stageDiv.setBackgroundColor(0x33ffffff);
        stage.addView(refCol, new LinearLayout.LayoutParams(0, -2, 1));
        stage.addView(stageDiv, new LinearLayout.LayoutParams(1, dp(a, 72)));
        stage.addView(curCol, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(stage, gapTop(a, -2, 12));

        bgToggle.setOnClickListener(v -> {
            dark[0] = !dark[0];
            stage.setBackground(round(a, dark[0] ? 0xff292c34 : 0xffe6e9ed, 18));
            refCap.setTextColor(dark[0] ? 0xffd7d9df : MUTED);
            curCap.setTextColor(dark[0] ? Color.WHITE : INK);
            stageDiv.setBackgroundColor(dark[0] ? 0x33ffffff : 0x22000000);
            bgToggle.setText(dark[0] ? "浅色预览" : "深色预览");
        });

        TextView[] presetBtns = new TextView[PRESETS.length];
        SeekBar[] controls = new SeekBar[5];
        TextView[] values = new TextView[5];
        IconTone[] current = {initial};

        LinearLayout options = layout(a, false);
        body.addView(options, gapTop(a, dp(a, 36), 12));

        Runnable applyUi = () -> {
            IconTone t = new IconTone(
                controls[1].getProgress() + MINIMA[1],
                controls[2].getProgress() + MINIMA[2],
                controls[3].getProgress() + MINIMA[3],
                controls[4].getProgress() + MINIMA[4],
                controls[0].getProgress() + MINIMA[0],
                false, false
            );
            current[0] = t;
            curImg.setColorFilter(t.filter);
            float f = t.scaleFactor();
            curImg.setScaleX(f);
            curImg.setScaleY(f);
            updateSlidersText(controls, values);
            stylePresets(a, presetBtns, t);
        };

        buildPresets(a, options, presetBtns, idx -> {
            IconTone preset = PRESETS[idx];
            IconTone next = idx == 0 ? IconTone.DEFAULT
                    : new IconTone(preset.brightness, preset.warmth, preset.saturation, preset.contrast,
                    current[0].scale, false, false);
            updating[0] = true;
            setControls(controls, next);
            updating[0] = false;
            applyUi.run();
        });
        buildSliders(a, body, controls, values, updating, applyUi);

        LinearLayout actions = layout(a, false);
        TextView resetBtn = secondaryButton(a, "跟随全局");
        TextView saveBtn = primaryButton(a, "保存此图标");
        actions.addView(resetBtn, new LinearLayout.LayoutParams(0, dp(a, 46), 1));
        actions.addView(new Space(a), dp(a, 10), 1);
        actions.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(a, 46), 1.4f));
        body.addView(actions, gapTop(a, dp(a, 46), 14));

        updating[0] = true;
        setControls(controls, initial);
        updating[0] = false;
        applyUi.run();

        Dialog dialog = showSheet(a, body);
        resetBtn.setOnClickListener(v -> {
            dialog.dismiss();
            onReset.run();
        });
        saveBtn.setOnClickListener(v -> {
            dialog.dismiss();
            onSave.accept(current[0]);
        });
    }

    static void showOverrideList(MainActivity a, IconTone.Profile profile,
                                 Function<String, String> labelResolver,
                                 BiConsumer<String, String> onEdit,
                                 Consumer<String> onRemoveOne,
                                 Runnable onClearAll) {
        LinearLayout body = layout(a, true);
        LinearLayout header = layout(a, false);
        header.addView(text(a, "单枚微调列表（" + profile.overrideCount() + "）", 19, INK, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        Dialog[] ref = new Dialog[1];
        if (profile.overrideCount() > 0) {
            TextView clearAll = dangerButton(a, "全部恢复");
            clearAll.setTextSize(12);
            clearAll.setMinHeight(dp(a, 34));
            clearAll.setPadding(dp(a, 12), 0, dp(a, 12), 0);
            clearAll.setOnClickListener(v -> {
                if (ref[0] != null) ref[0].dismiss();
                onClearAll.run();
            });
            header.addView(clearAll, -2, dp(a, 34));
        }
        body.addView(header, -1, dp(a, 40));

        if (profile.overrideCount() == 0) {
            TextView empty = multiline(a, "还没有单独微调的图标。\n在「图库」或「本机」点开任意图标即可单独调节大小、亮度和冷暖。", 13, MUTED);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(a, 12), dp(a, 24), dp(a, 12), dp(a, 24));
            body.addView(empty, -1, -2);
        } else {
            LinearLayout listBox = card(a);
            listBox.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
            List<String> keys = new ArrayList<>(profile.overrideKeys());
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) listBox.addView(divider(a));
                String key = keys.get(i);
                IconTone t = profile.overrides.get(key);
                String name = labelResolver.apply(key);
                LinearLayout row = layout(a, false);
                row.setPadding(dp(a, 4), dp(a, 10), dp(a, 4), dp(a, 10));
                ImageView iv = new ImageView(a);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                a.bindImage(iv, key);
                if (t != null) {
                    iv.setColorFilter(t.filter);
                    iv.setScaleX(t.scaleFactor());
                    iv.setScaleY(t.scaleFactor());
                }
                row.addView(iv, dp(a, 44), dp(a, 44));
                LinearLayout copy = layout(a, true);
                copy.setPadding(dp(a, 10), 0, dp(a, 6), 0);
                copy.addView(text(a, name, 14, INK, true));
                copy.addView(text(a, t == null ? "默认" : t.summary(), 11, MUTED, false), gapTop(a, -2, 2));
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                TextView editBtn = secondaryButton(a, "编辑");
                editBtn.setTextSize(12);
                editBtn.setMinHeight(dp(a, 34));
                editBtn.setPadding(dp(a, 11), 0, dp(a, 11), 0);
                editBtn.setOnClickListener(v -> {
                    if (ref[0] != null) ref[0].dismiss();
                    onEdit.accept(key, name);
                });
                row.addView(editBtn, -2, dp(a, 34));
                ImageView delBtn = new ImageView(a);
                Drawable trash = ToastIcons.trash(a, 18);
                trash.setTint(DANGER);
                delBtn.setImageDrawable(trash);
                delBtn.setBackground(ripple(a, DANGER_SOFT, 10, 0));
                int pad = dp(a, 8);
                delBtn.setPadding(pad, pad, pad, pad);
                delBtn.setContentDescription("移除单枚微调");
                LinearLayout.LayoutParams delLp = new LinearLayout.LayoutParams(dp(a, 34), dp(a, 34));
                delLp.leftMargin = dp(a, 6);
                delBtn.setOnClickListener(v -> {
                    if (ref[0] != null) ref[0].dismiss();
                    onRemoveOne.accept(key);
                });
                row.addView(delBtn, delLp);
                listBox.addView(row, -1, -2);
            }
            body.addView(listBox, gapTop(a, -2, 10));
        }

        TextView close = secondaryButton(a, "关闭");
        body.addView(close, gapTop(a, dp(a, 44), 12));
        Dialog dialog = ref[0] = showSheet(a, body);
        close.setOnClickListener(v -> dialog.dismiss());
    }

    private static String pickReferenceKey(MainActivity a, String targetKey) {
        for (String cand : a.sampleToastKeys(4)) {
            if (!cand.equals(targetKey)) return cand;
        }
        return targetKey;
    }

    private static CheckBox makeCheck(MainActivity a, String title, boolean checked) {
        CheckBox box = new CheckBox(a);
        box.setText(title);
        box.setTextSize(13);
        box.setTextColor(INK);
        box.setButtonTintList(ColorStateList.valueOf(ACCENT));
        box.setChecked(checked);
        return box;
    }

    private static void buildPresets(MainActivity a, LinearLayout row, TextView[] buttons, Consumer<Integer> onPick) {
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            int idx = i;
            TextView b = buttons[i] = pill(a, PRESET_NAMES[i], false);
            b.setPadding(0, 0, 0, 0);
            b.setTextSize(12);
            b.setOnClickListener(v -> onPick.accept(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) lp.leftMargin = dp(a, 5);
            row.addView(b, lp);
        }
    }

    private static void buildSliders(MainActivity a, LinearLayout body, SeekBar[] controls, TextView[] values,
                                     boolean[] updating, Runnable onChange) {
        for (int i = 0; i < LABELS.length; i++) {
            LinearLayout line = layout(a, false);
            line.addView(text(a, LABELS[i], 13, INK, true), dp(a, 48), -2);
            SeekBar bar = controls[i] = new SeekBar(a);
            bar.setMax(MAXIMA[i] - MINIMA[i]);
            bar.setContentDescription(LABELS[i]);
            bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
            bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
            line.addView(bar, new LinearLayout.LayoutParams(0, -1, 1));
            values[i] = text(a, "", 12, MUTED, false);
            values[i].setGravity(Gravity.END);
            line.addView(values[i], dp(a, 48), -2);
            body.addView(line, gapTop(a, dp(a, 42), i == 0 ? 8 : 0));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
                public void onProgressChanged(SeekBar s, int value, boolean user) {
                    if (!updating[0]) onChange.run();
                }
            });
        }
    }

    private static void setControls(SeekBar[] controls, IconTone t) {
        int[] settings = {t.scale, t.brightness, t.warmth, t.saturation, t.contrast};
        for (int i = 0; i < settings.length; i++) controls[i].setProgress(settings[i] - MINIMA[i]);
    }

    private static void updateSlidersText(SeekBar[] controls, TextView[] values) {
        for (int i = 0; i < values.length; i++) {
            int v = controls[i].getProgress() + MINIMA[i];
            values[i].setText((i == 0 || i == 3) ? v + "%"
                    : (i == 2 && v != 0) ? (v < 0 ? "冷 " : "暖 ") + Math.abs(v)
                    : (v > 0 ? "+" : "") + v);
        }
    }

    private static void stylePresets(MainActivity a, TextView[] buttons, IconTone t) {
        for (int i = 0; i < PRESETS.length; i++) {
            IconTone p = PRESETS[i];
            boolean chosen = i == 0 ? t.isDefault()
                    : (t.brightness == p.brightness && t.warmth == p.warmth
                    && t.saturation == p.saturation && t.contrast == p.contrast);
            stylePill(a, buttons[i], chosen);
            buttons[i].setTypeface(chosen ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }
}
