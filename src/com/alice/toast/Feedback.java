package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.alice.toast.CustomUiApps.Entry;
import static com.alice.toast.ToastUi.*;

/** User-selected launcher entries and redraw suggestions. Offline ZIP only, no auto upload. */
final class Feedback {
    private static final int SAVE = 362;
    private static final int PREVIEW_TEXT_LIMIT = 60000;
    private static final int PREVIEW_ITEM_LIMIT = 20;
    private static final String EMAIL = "tusiicon@163.com";
    private static final String[] FILTER_NAMES = {"待适配", "按包名", "重绘建议", "全部应用"};

    private final MainActivity a;
    private final Map<String, String> choices;
    private final RedrawStore redrawStore;
    private final Set<String> selected = new HashSet<>();
    private final Set<String> selectedRedraws = new HashSet<>();
    private final List<Entry> all = new ArrayList<>();
    private final List<RedrawStore.Item> redrawAll = new ArrayList<>();
    private final List<Object> rows = new ArrayList<>();
    private final Rows adapter = new Rows();
    private final TextView[] tabs = new TextView[FILTER_NAMES.length];
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable pendingSearch = this::refresh;

    private TextView count, toggle, empty;
    private EditText search;
    private ListView list;
    private int filter;
    private String pending;
    private boolean prefer, preparingPreview, packing;

    Feedback(MainActivity a, Map<String, String> choices, RedrawStore redrawStore, Bundle state) {
        this.a = a;
        this.choices = choices;
        this.redrawStore = redrawStore;
        if (state != null) pending = state.getString("feedbackFile");
    }

    void saveState(Bundle state) { state.putString("feedbackFile", pending); }

    private void applyDialogInsets(View page, int baseHPadDp, int topDp, int bottomDp) {
        page.setOnApplyWindowInsetsListener((v, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                l = bars.left; t = bars.top; r = bars.right; b = Math.max(bars.bottom, ime.bottom);
            } else {
                l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
            }
            int h = a.horizontalPadding(baseHPadDp);
            v.setPadding(l + h, t + dp(a, topDp), r + h, b + dp(a, bottomDp));
            return insets;
        });
    }

    void show(CustomUiApps apps, boolean original) {
        open(apps, original, false);
    }

    void showRedrawOnly(CustomUiApps apps, boolean original) {
        open(apps, original, true);
    }

    private void open(CustomUiApps apps, boolean original, boolean redrawOnly) {
        prefer = original;
        all.clear();
        selected.clear();
        if (apps != null) {
            for (Entry e : apps.entries) {
                if (!apps.stale.contains(e.id)) {
                    all.add(e);
                    if (!redrawOnly && (e.auto || e.toast == null)) selected.add(e.id);
                }
            }
        }
        redrawAll.clear();
        selectedRedraws.clear();
        redrawAll.addAll(redrawStore.list());
        for (RedrawStore.Item item : redrawAll) selectedRedraws.add(item.key());

        if (redrawOnly) {
            filter = 2;
        } else if (apps == null && !redrawAll.isEmpty()) {
            filter = 2;
        } else {
            boolean hasMissing = false;
            for (Entry e : all) if (e.toast == null) { hasMissing = true; break; }
            filter = hasMissing ? 0 : (!redrawAll.isEmpty() ? 2 : 3);
        }

        Dialog dialog = new Dialog(a, R.style.AppTheme);
        LinearLayout page = layout(a, true);
        page.setBackgroundColor(MILK);
        applyDialogInsets(page, 16, 8, 10);

        LinearLayout header = layout(a, false);
        TextView back = secondaryButton(a, "返回");
        back.setMinHeight(dp(a, 40));
        back.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        back.setOnClickListener(v -> dialog.dismiss());
        header.addView(back, -2, dp(a, 40));
        TextView title = text(a, redrawOnly ? "重绘建议" : "反馈中心", 18, INK, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        toggle = secondaryButton(a, "全选");
        toggle.setMinHeight(dp(a, 40));
        toggle.setPadding(dp(a, 12), 0, dp(a, 12), 0);
        toggle.setOnClickListener(v -> {
            boolean remove = allChecked();
            for (Object row : rows) {
                if (row instanceof Entry) {
                    String key = ((Entry) row).id;
                    if (remove) selected.remove(key); else selected.add(key);
                } else if (row instanceof RedrawStore.Item) {
                    String key = ((RedrawStore.Item) row).key();
                    if (remove) selectedRedraws.remove(key); else selectedRedraws.add(key);
                }
            }
            update();
        });
        header.addView(toggle, -2, dp(a, 40));
        page.addView(header, -1, dp(a, 48));

        TextView tip = multiline(a, "缺图入口与不满意图标可合并在一封邮件中提交，仅打包勾选项。", 12, MUTED);
        page.addView(tip, gapTop(a, -2, 6));

        LinearLayout searchBar = layout(a, false);
        searchBar.setBackground(roundStroke(a, SURFACE, 14, BORDER, 1));
        searchBar.setPadding(dp(a, 12), 0, dp(a, 6), 0);
        Drawable sIcon = ToastIcons.search(a, 18);
        sIcon.setTint(MUTED);
        ImageView sIv = new ImageView(a);
        sIv.setImageDrawable(sIcon);
        searchBar.addView(sIv, dp(a, 18), dp(a, 18));
        search = a.search("搜索应用、包名或图标名");
        searchBar.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        page.addView(searchBar, gapTop(a, dp(a, 42), 8));

        LinearLayout bar = layout(a, false);
        for (int i = 0; i < tabs.length; i++) {
            final int f = i;
            tabs[i] = pill(a, FILTER_NAMES[i], false);
            tabs[i].setTextSize(12);
            tabs[i].setPadding(dp(a, 4), 0, dp(a, 4), 0);
            tabs[i].setOnClickListener(v -> { filter = f; refresh(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 36), 1);
            if (i > 0) lp.leftMargin = dp(a, 5);
            bar.addView(tabs[i], lp);
        }
        page.addView(bar, gapTop(a, dp(a, 36), 8));

        list = new ListView(a);
        list.setDivider(null);
        list.setDividerHeight(dp(a, 6));
        list.setPadding(0, dp(a, 8), 0, dp(a, 8));
        list.setClipToPadding(false);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, v, i, id) -> {
            Object row = rows.get(i);
            if (row instanceof Entry) {
                String key = ((Entry) row).id;
                if (!selected.add(key)) selected.remove(key);
            } else if (row instanceof RedrawStore.Item) {
                String key = ((RedrawStore.Item) row).key();
                if (!selectedRedraws.add(key)) selectedRedraws.remove(key);
            }
            update();
        });
        page.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));

        empty = multiline(a, "没有符合条件的条目", 13, MUTED);
        empty.setGravity(Gravity.CENTER);
        page.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));
        list.setEmptyView(empty);

        count = primaryButton(a, "");
        count.setOnClickListener(v -> preview());
        page.addView(count, gapTop(a, dp(a, 48), 6));

        a.watch(search, () -> {
            searchHandler.removeCallbacks(pendingSearch);
            searchHandler.postDelayed(pendingSearch, 120);
        });
        dialog.setOnDismissListener(d -> searchHandler.removeCallbacks(pendingSearch));
        refresh();
        dialog.setContentView(page);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        dialog.show();
    }

    private boolean allChecked() {
        if (rows.isEmpty()) return false;
        for (Object row : rows) {
            if (row instanceof Entry && !selected.contains(((Entry) row).id)) return false;
            if (row instanceof RedrawStore.Item && !selectedRedraws.contains(((RedrawStore.Item) row).key())) return false;
        }
        return true;
    }

    private void refresh() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        rows.clear();
        int missingCount = 0, autoCount = 0;
        for (Entry e : all) {
            if (e.toast == null) missingCount++;
            if (e.auto) autoCount++;
        }
        int[] counts = {missingCount, autoCount, redrawAll.size(), all.size()};
        for (int i = 0; i < tabs.length; i++) {
            tabs[i].setText(FILTER_NAMES[i] + " " + counts[i]);
            stylePill(a, tabs[i], i == filter);
        }
        if (filter == 2) {
            for (RedrawStore.Item item : redrawAll) {
                String kw = (item.iconName + " " + item.appLabel + " " + item.iconId + " "
                        + item.component + " " + item.summaryText()).toLowerCase(Locale.ROOT);
                if (kw.contains(q)) rows.add(item);
            }
            empty.setText(redrawAll.isEmpty() ? "暂无重绘建议，在「图库」或「本机」点开吐司图标即可标记不满意" : "没有匹配的重绘建议");
        } else {
            for (Entry e : all) {
                boolean match = filter == 3 || (filter == 1 ? e.auto : e.toast == null);
                if (match && e.keywords.contains(q)) rows.add(e);
            }
            empty.setText(all.isEmpty() ? "本机应用尚未加载完成，稍后重试；重绘建议可切换「重绘建议」直接提交" : "没有符合条件的应用入口");
        }
        update();
        list.setSelection(0);
    }

    private void update() {
        toggle.setEnabled(!rows.isEmpty());
        toggle.setAlpha(rows.isEmpty() ? 0.5f : 1f);
        toggle.setText(allChecked() ? "取消" : "全选");
        int totalSelected = selected.size() + selectedRedraws.size();
        count.setEnabled(totalSelected > 0 && !preparingPreview);
        count.setAlpha(count.isEnabled() ? 1f : 0.5f);
        if (preparingPreview) {
            count.setText("正在整理反馈…");
        } else if (totalSelected == 0) {
            count.setText("请先勾选要反馈的条目");
        } else if (!selected.isEmpty() && !selectedRedraws.isEmpty()) {
            count.setText("预览并发送 · " + selected.size() + " 入口 + " + selectedRedraws.size() + " 重绘");
        } else if (!selectedRedraws.isEmpty()) {
            count.setText("预览并发送 · " + selectedRedraws.size() + " 枚重绘建议");
        } else {
            count.setText("预览并发送 · " + selected.size() + " 个入口");
        }
        adapter.notifyDataSetChanged();
    }

    private String status(Entry e) {
        return e.auto ? "按包名" : e.toast == null ? "待适配" : "已匹配启动类";
    }

    private static final class RowHolder {
        final ImageView icon;
        final TextView title, sub, meta;
        final CheckBox check;
        RowHolder(ImageView icon, TextView title, TextView sub, TextView meta, CheckBox check) {
            this.icon = icon; this.title = title; this.sub = sub; this.meta = meta; this.check = check;
        }
    }

    private final class Rows extends BaseAdapter {
        public int getCount() { return rows.size(); }
        public Object getItem(int i) { return rows.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int i, View view, ViewGroup parent) {
            LinearLayout row = (LinearLayout) view;
            RowHolder h;
            if (row == null) {
                row = layout(a, false);
                row.setPadding(dp(a, 12), dp(a, 10), dp(a, 10), dp(a, 10));
                ImageView iv = new ImageView(a);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(iv, dp(a, 38), dp(a, 38));
                LinearLayout copy = layout(a, true);
                copy.setPadding(dp(a, 10), 0, dp(a, 8), 0);
                TextView t = text(a, "", 14, INK, true);
                TextView sub = text(a, "", 11, MUTED, false);
                sub.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                TextView meta = text(a, "", 11, ACCENT, false);
                copy.addView(t);
                copy.addView(sub, gapTop(a, -2, 2));
                copy.addView(meta, gapTop(a, -2, 2));
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                CheckBox cb = new CheckBox(a);
                cb.setClickable(false);
                cb.setFocusable(false);
                cb.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));
                row.addView(cb, -2, -2);
                h = new RowHolder(iv, t, sub, meta, cb);
                row.setTag(h);
            } else {
                h = (RowHolder) row.getTag();
            }

            Object obj = getItem(i);
            if (obj instanceof Entry) {
                Entry e = (Entry) obj;
                boolean checked = selected.contains(e.id);
                h.check.setChecked(checked);
                row.setBackground(roundStroke(a, checked ? ACCENT_SOFT : SURFACE, 14, checked ? ACCENT : BORDER, 1));
                String key = e.key(prefer);
                if (key != null) {
                    h.icon.setVisibility(View.VISIBLE);
                    a.bindImage(h.icon, key);
                } else {
                    h.icon.setTag(null);
                    Drawable placeholder = ToastIcons.apps(a, 22);
                    placeholder.setTint(MUTED);
                    h.icon.setImageDrawable(placeholder);
                    h.icon.setVisibility(View.VISIBLE);
                }
                h.title.setText(e.label);
                h.sub.setText(e.id);
                h.meta.setText(status(e) + (choices.containsKey(e.id) ? " · 已自选" : ""));
                h.meta.setTextColor(e.toast == null ? DANGER : ACCENT);
            } else {
                RedrawStore.Item item = (RedrawStore.Item) obj;
                boolean checked = selectedRedraws.contains(item.key());
                h.check.setChecked(checked);
                row.setBackground(roundStroke(a, checked ? ACCENT_SOFT : SURFACE, 14, checked ? ACCENT : BORDER, 1));
                a.bindImage(h.icon, "t/" + item.iconId);
                h.title.setText(item.iconName + (item.appLabel.isEmpty() ? "" : " · " + item.appLabel));
                h.sub.setText(item.component.isEmpty() ? "图库图标 · " + item.iconId : item.component);
                h.meta.setText(item.summaryText());
                h.meta.setTextColor(ACCENT);
            }
            return row;
        }
    }

    private String version(String pkg) {
        try {
            android.content.pm.PackageInfo info = a.getPackageManager().getPackageInfo(pkg, 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            return info.versionName == null ? "版本码 " + code : info.versionName;
        } catch (PackageManager.NameNotFoundException | SecurityException e) { return "未知"; }
    }

    private JSONArray signerDigests(String pkg) {
        JSONArray result = new JSONArray();
        try {
            PackageManager pm = a.getPackageManager();
            android.content.pm.PackageInfo info = pm.getPackageInfo(pkg, Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES);
            android.content.pm.Signature[] signatures = Build.VERSION.SDK_INT >= 28
                    ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
            if (signatures == null) return result;
            ArrayList<String> hashes = new ArrayList<>();
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            for (android.content.pm.Signature signature : signatures) {
                md.reset();
                byte[] digest = md.digest(signature.toByteArray());
                StringBuilder hex = new StringBuilder(64);
                for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
                hashes.add(hex.toString());
            }
            Collections.sort(hashes);
            for (String hash : hashes) result.put(hash);
        } catch (PackageManager.NameNotFoundException | RuntimeException | java.security.NoSuchAlgorithmException e) {
            return new JSONArray();
        }
        return result;
    }

    private JSONObject describe(ComponentName component, String label) throws JSONException {
        String pkg = component.getPackageName();
        JSONObject item = new JSONObject().put("应用", label).put("包名", pkg)
                .put("启动类", component.getClassName()).put("版本", "未知");
        PackageManager pm = a.getPackageManager();
        try {
            android.content.pm.PackageInfo info = pm.getPackageInfo(pkg, 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            item.put("版本码", code).put("版本", info.versionName == null ? "版本码 " + code : info.versionName);
            if (info.applicationInfo != null) {
                item.put("应用名称", String.valueOf(info.applicationInfo.loadLabel(pm)));
            }
            android.content.pm.ActivityInfo activity = pm.getActivityInfo(component, 0);
            if (activity.targetActivity != null) item.put("别名目标", activity.targetActivity);
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
        return item;
    }

    private static Drawable launcherIcon(PackageManager pm, ComponentName component, JSONObject item)
            throws PackageManager.NameNotFoundException, JSONException {
        android.content.pm.ActivityInfo info = pm.getActivityInfo(component, 0);
        int id = info.getIconResource();
        if (id != 0) {
            try {
                Drawable icon = pm.getResourcesForApplication(info.applicationInfo)
                        .getDrawableForDensity(id, android.util.DisplayMetrics.DENSITY_XXXHIGH, null);
                if (icon != null) {
                    item.put("图标来源", info.icon != 0 ? "启动组件资源" : "应用资源");
                    return icon;
                }
            } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
        }
        item.put("图标来源", "系统加载，可能受主题影响");
        return info.loadIcon(pm);
    }

    private void preview() {
        int totalSelected = selected.size() + selectedRedraws.size();
        if (preparingPreview || totalSelected == 0) return;
        preparingPreview = true;
        update();
        List<Entry> appSnap = new ArrayList<>();
        for (Entry e : all) if (selected.contains(e.id)) appSnap.add(e);
        List<RedrawStore.Item> redrawSnap = new ArrayList<>();
        for (RedrawStore.Item item : redrawAll) if (selectedRedraws.contains(item.key())) redrawSnap.add(item);
        Map<String, String> choiceSnap = new HashMap<>(choices);
        boolean preferSnap = prefer;

        new Thread(() -> {
            try {
                JSONArray entries = new JSONArray();
                for (Entry e : appSnap) {
                    ComponentName c = ComponentName.unflattenFromString(e.id);
                    if (c == null) continue;
                    entries.put(describe(c, e.label)
                            .put("签名证书SHA256", signerDigests(c.getPackageName()))
                            .put("主包匹配", status(e))
                            .put("主包图标", e.toast)
                            .put("自选方案图标", choiceSnap.getOrDefault(e.id, e.key(preferSnap)))
                            .put("手动指定", choiceSnap.containsKey(e.id)));
                }
                JSONArray redrawArr = new JSONArray();
                for (RedrawStore.Item item : redrawSnap) {
                    JSONArray rs = new JSONArray();
                    for (String r : item.reasons) rs.put(r);
                    JSONObject obj = new JSONObject()
                            .put("图标ID", item.iconId)
                            .put("图标名称", item.iconName)
                            .put("原因", rs)
                            .put("说明", item.note);
                    if (!item.component.isEmpty()) {
                        ComponentName c = ComponentName.unflattenFromString(item.component);
                        if (c != null) {
                            JSONObject desc = describe(c, item.appLabel.isEmpty() ? item.iconName : item.appLabel);
                            obj.put("包名", desc.optString("包名"));
                            obj.put("启动类", desc.optString("启动类"));
                            obj.put("版本", desc.optString("版本"));
                            obj.put("签名证书SHA256", signerDigests(c.getPackageName()));
                        }
                    }
                    redrawArr.put(obj);
                }
                JSONObject doc = new JSONObject()
                        .put("吐司版本", version(a.getPackageName()))
                        .put("风格", Product.NAME)
                        .put("风格键", Product.PREFIX)
                        .put("Android", Build.VERSION.RELEASE)
                        .put("品牌", Build.BRAND)
                        .put("入口", entries);
                if (redrawArr.length() > 0) doc.put("重绘建议", redrawArr);

                String report = doc.toString(2);
                String displayText = report;
                if (report.length() > PREVIEW_TEXT_LIMIT && entries.length() > PREVIEW_ITEM_LIMIT) {
                    JSONArray head = new JSONArray();
                    for (int i = 0; i < PREVIEW_ITEM_LIMIT; i++) head.put(entries.get(i));
                    JSONObject slim = new JSONObject()
                            .put("吐司版本", doc.getString("吐司版本"))
                            .put("风格", Product.NAME)
                            .put("Android", doc.getString("Android"))
                            .put("品牌", doc.getString("品牌"))
                            .put("入口总数", entries.length())
                            .put("预览前项", head);
                    if (redrawArr.length() > 0) slim.put("重绘建议", redrawArr);
                    displayText = slim.toString(2) + "\n\n（共 " + entries.length() + " 个入口，仅预览前 "
                            + PREVIEW_ITEM_LIMIT + " 项，完整内容将写入 ZIP。）";
                }
                String shownBody = displayText;
                int appCount = entries.length();
                int redrawCount = redrawArr.length();
                a.runOnUiThread(() -> {
                    preparingPreview = false;
                    if (a.isFinishing() || a.isDestroyed()) return;
                    update();
                    showPreviewDialog(report, shownBody, appCount, redrawCount);
                });
            } catch (JSONException e) {
                a.runOnUiThread(() -> {
                    preparingPreview = false;
                    if (a.isFinishing() || a.isDestroyed()) return;
                    update();
                    a.message("生成反馈失败，请返回重试");
                });
            }
        }, "toast-feedback-preview").start();
    }

    private void showPreviewDialog(String report, String displayText, int appCount, int redrawCount) {
        Dialog preview = new Dialog(a, R.style.AppTheme);
        LinearLayout page = layout(a, true);
        page.setBackgroundColor(MILK);
        applyDialogInsets(page, 16, 8, 10);

        LinearLayout header = layout(a, false);
        TextView back = secondaryButton(a, "返回");
        back.setMinHeight(dp(a, 40));
        back.setPadding(dp(a, 14), 0, dp(a, 14), 0);
        back.setOnClickListener(v -> preview.dismiss());
        header.addView(back, -2, dp(a, 40));
        String titleStr = appCount > 0 && redrawCount > 0
                ? "预览 · " + appCount + " 入口 + " + redrawCount + " 重绘"
                : redrawCount > 0 ? "预览 · " + redrawCount + " 枚重绘" : "预览 · " + appCount + " 个入口";
        TextView title = text(a, titleStr, 18, INK, true);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(new Space(a), dp(a, 54), 1);
        page.addView(header, -1, dp(a, 48));

        TextView note = multiline(a,
                "打包为离线 ZIP，仅包含你勾选的应用入口、重绘原因及对应原图标，不含账号或设备标识。邮件发送前可核对附件。",
                12, MUTED);
        page.addView(note, gapTop(a, -2, 6));

        TextView body = multiline(a, displayText, 12, INK);
        body.setTextIsSelectable(true);
        body.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
        ScrollView scroll = new ScrollView(a);
        scroll.setBackground(roundStroke(a, SURFACE, 14, BORDER, 1));
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        ((LinearLayout.LayoutParams) scroll.getLayoutParams()).topMargin = dp(a, 10);

        LinearLayout actions = layout(a, false);
        TextView fileBtn = secondaryButton(a, "导出 ZIP");
        TextView emailBtn = primaryButton(a, "邮件反馈");
        fileBtn.setOnClickListener(v -> prepare(report, false, appCount, redrawCount, fileBtn, emailBtn));
        emailBtn.setOnClickListener(v -> prepare(report, true, appCount, redrawCount, fileBtn, emailBtn));
        actions.addView(fileBtn, new LinearLayout.LayoutParams(0, dp(a, 48), 1));
        actions.addView(new Space(a), dp(a, 10), 1);
        actions.addView(emailBtn, new LinearLayout.LayoutParams(0, dp(a, 48), 1.3f));
        page.addView(actions, gapTop(a, dp(a, 48), 10));

        preview.setContentView(page);
        preview.show();
    }

    private byte[] readComponentIcon(PackageManager pm, ComponentName component, JSONObject item) {
        try {
            Drawable icon = launcherIcon(pm, component, item);
            if (icon == null) throw new IOException("图标为空");
            Bitmap bitmap = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888);
            try {
                icon.setBounds(0, 0, 256, 256);
                icon.draw(new Canvas(bitmap));
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, bytes)) throw new IOException("无法编码图标");
                return bytes.toByteArray();
            } finally {
                bitmap.recycle();
            }
        } catch (PackageManager.NameNotFoundException | JSONException | IOException | RuntimeException e) {
            return null;
        }
    }

    private void prepare(String report, boolean email, int appCount, int redrawCount,
                         TextView fileBtn, TextView emailBtn) {
        if (packing) return;
        packing = true;
        fileBtn.setEnabled(false);
        emailBtn.setEnabled(false);
        (email ? emailBtn : fileBtn).setText("正在打包…");
        Context ctx = a.getApplicationContext();
        new Thread(() -> {
            File file = null;
            try {
                File dir = FeedbackProvider.directory(ctx);
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建缓存目录");
                File[] old = dir.listFiles();
                if (old != null) {
                    for (File f : old) {
                        if (f.lastModified() < System.currentTimeMillis() - 7L * 86400000L) f.delete();
                    }
                }
                file = File.createTempFile("feedback-", ".zip", dir);
                JSONObject data = new JSONObject(report);
                JSONArray items = data.getJSONArray("入口");
                JSONArray redraws = data.optJSONArray("重绘建议");
                int missing = 0;
                int iconIndex = 0;
                PackageManager pm = ctx.getPackageManager();
                try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.getJSONObject(i);
                        ComponentName component = new ComponentName(item.getString("包名"), item.getString("启动类"));
                        byte[] png = readComponentIcon(pm, component, item);
                        if (png != null) {
                            String name = "icons/" + String.format(Locale.ROOT, "%04d", ++iconIndex) + ".png";
                            zip.putNextEntry(new ZipEntry(name));
                            zip.write(png);
                            zip.closeEntry();
                            item.put("原图标", name);
                        } else {
                            item.put("原图标", JSONObject.NULL);
                            item.put("原图标状态", "读取失败");
                            missing++;
                        }
                    }
                    if (redraws != null) {
                        for (int i = 0; i < redraws.length(); i++) {
                            JSONObject r = redraws.getJSONObject(i);
                            String pkg = r.optString("包名", "");
                            String cls = r.optString("启动类", "");
                            if (pkg.isEmpty() || cls.isEmpty()) continue;
                            byte[] png = readComponentIcon(pm, new ComponentName(pkg, cls), r);
                            if (png != null) {
                                String name = "icons/" + String.format(Locale.ROOT, "%04d", ++iconIndex) + ".png";
                                zip.putNextEntry(new ZipEntry(name));
                                zip.write(png);
                                zip.closeEntry();
                                r.put("原图标", name);
                            } else {
                                r.put("原图标", JSONObject.NULL);
                                r.put("原图标状态", "读取失败");
                                missing++;
                            }
                        }
                    }
                    zip.putNextEntry(new ZipEntry("toast-feedback.json"));
                    zip.write(data.toString(2).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
                File ready = file;
                int failures = missing;
                a.runOnUiThread(() -> {
                    packing = false;
                    if (a.isFinishing() || a.isDestroyed()) return;
                    fileBtn.setEnabled(true);
                    emailBtn.setEnabled(true);
                    fileBtn.setText("导出 ZIP");
                    emailBtn.setText("邮件反馈");
                    if (failures > 0) a.message(failures + " 个入口的原图标读取失败，已在报告中标明");
                    if (email) mail(ready, appCount, redrawCount);
                    else save(ready);
                });
            } catch (Exception e) {
                if (file != null) file.delete();
                a.runOnUiThread(() -> {
                    packing = false;
                    if (a.isFinishing() || a.isDestroyed()) return;
                    fileBtn.setEnabled(true);
                    emailBtn.setEnabled(true);
                    fileBtn.setText("导出 ZIP");
                    emailBtn.setText("邮件反馈");
                    a.message("反馈打包失败，请检查存储空间后重试");
                });
            }
        }, "toast-feedback-zip").start();
    }

    private String subjectText(int appCount, int redrawCount) {
        if (appCount > 0 && redrawCount > 0) {
            return Product.NAME + "图标反馈（" + appCount + " 个入口 · " + redrawCount + " 枚重绘建议）";
        }
        if (redrawCount > 0) {
            return Product.NAME + "图标重绘建议（" + redrawCount + " 枚）";
        }
        return Product.NAME + "图标适配反馈（" + appCount + " 个入口）";
    }

    private void mail(File file, int appCount, int redrawCount) {
        Uri uri = new Uri.Builder().scheme("content").authority(a.getPackageName() + ".feedback")
                .appendPath(file.getName()).build();
        String body = (appCount > 0 && redrawCount > 0)
                ? "适配反馈、重绘建议及对应原图标见附件。"
                : redrawCount > 0 ? "图标重绘建议及对应原图标见附件。"
                : "适配反馈及所选应用的原图标见附件。";
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip")
                .putExtra(Intent.EXTRA_EMAIL, new String[]{EMAIL})
                .putExtra(Intent.EXTRA_SUBJECT, subjectText(appCount, redrawCount))
                .putExtra(Intent.EXTRA_TEXT, body)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("反馈附件", uri));
        try {
            a.startActivity(Intent.createChooser(send, "选择邮箱发送反馈", Updates.chosen(a)));
        } catch (ActivityNotFoundException | SecurityException e) {
            new AlertDialog.Builder(a).setTitle("无法打开分享")
                    .setMessage("请导出 ZIP 文件，再作为附件发送给 " + EMAIL + "。")
                    .setPositiveButton("导出文件", (d, i) -> save(file))
                    .setNegativeButton("取消", null).show();
        }
    }

    private void save(File file) {
        try {
            pending = file.getName();
            Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/zip").putExtra(Intent.EXTRA_TITLE, "toast-feedback.zip");
            a.startActivityForResult(save, SAVE);
        } catch (ActivityNotFoundException | SecurityException e) {
            file.delete();
            pending = null;
            a.message("无法创建反馈文件，请检查存储空间和系统文件管理");
        }
    }

    boolean result(int request, int result, Intent data) {
        if (request != SAVE) return false;
        if (pending == null) return true;
        File file = new File(FeedbackProvider.directory(a), pending);
        pending = null;
        if (result != Activity.RESULT_OK) { file.delete(); return true; }
        Uri dest = data == null ? null : data.getData();
        if (dest == null || !"content".equals(dest.getScheme())) {
            file.delete();
            a.message("保存位置无效，请重新导出");
            return true;
        }
        Context ctx = a.getApplicationContext();
        new Thread(() -> {
            try (InputStream in = new FileInputStream(file);
                 OutputStream out = ctx.getContentResolver().openOutputStream(dest, "wt")) {
                if (out == null) throw new IOException();
                byte[] buf = new byte[32768];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } catch (Exception e) {
                a.runOnUiThread(() -> {
                    if (!a.isFinishing() && !a.isDestroyed()) a.message("反馈保存失败，请检查空间或改存到本机");
                });
                return;
            } finally {
                file.delete();
            }
            Updates.requested(ctx);
            a.runOnUiThread(() -> {
                if (!a.isFinishing() && !a.isDestroyed()) a.message("反馈文件已保存，可以分享给维护者");
            });
        }, "toast-feedback").start();
        return true;
    }
}
