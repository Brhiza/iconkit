package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Space;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

import static com.alice.toast.CustomUiApps.Entry;
import static com.alice.toast.ToastUi.*;

/** Shared state holder (choices, tone profile, export job, feedback) plus Tab 2 ("本机") UI. */
final class CustomUi {
    private static final String SMART = "prefer_original";
    private static final String[] FILTERS = {"全部", "待适配", "按包名", "已自选"};
    private static final int IMPORT_IMAGE = 7314;
    private static final ExportJob job = new ExportJob();

    private final MainActivity a;
    private final RedrawStore redrawStore;
    private final Feedback feedback;
    private final SharedPreferences prefs;
    private final IconSources sources;
    private final Map<String, String> choices = new TreeMap<>();
    private final LinearLayout page, filters;
    private final TextView empty, caption;
    private final EditText search;
    private final ListView list;
    private final Rows adapter = new Rows();
    private final List<Entry> visible = new ArrayList<>();
    private final Handler searchHandler = new Handler(Looper.getMainLooper());
    private final Runnable pendingSearch = () -> { refresh(); listTop(); };

    private IconTone.Profile toneProfile;
    private CustomUiApps apps;
    private String target, targetLabel;
    private int filter;
    private boolean loading;
    private Runnable onStateChanged;

    CustomUi(MainActivity activity, RedrawStore redrawStore, Bundle state) {
        a = activity;
        this.redrawStore = redrawStore;
        sources = new IconSources(a);
        feedback = new Feedback(a, choices, redrawStore, state);
        prefs = a.getSharedPreferences("personal_pack", Context.MODE_PRIVATE);
        prefs.getAll().forEach((key, value) -> {
            if (value instanceof String && key.contains("/")) choices.put(key, (String) value);
        });
        toneProfile = IconTone.Profile.load(prefs);

        page = layout(a, true);
        page.setFocusableInTouchMode(true);
        page.setBackgroundColor(MILK);

        LinearLayout header = layout(a, false);
        LinearLayout heading = layout(a, true);
        heading.addView(text(a, "本机应用", 22, INK, true));
        caption = text(a, "打开后自动核对桌面入口", 12, MUTED, false);
        heading.addView(caption, gapTop(a, -2, 2));
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));

        ImageView refreshBtn = new ImageView(a);
        Drawable rf = ToastIcons.refresh(a, 18);
        rf.setTint(INK);
        refreshBtn.setImageDrawable(rf);
        refreshBtn.setBackground(ripple(a, CREAM, 12, 0));
        int rp = dp(a, 10);
        refreshBtn.setPadding(rp, rp, rp, rp);
        refreshBtn.setContentDescription("重新扫描本机应用");
        refreshBtn.setOnClickListener(v -> reloadApps(null));
        header.addView(refreshBtn, dp(a, 40), dp(a, 40));
        page.addView(header, -1, dp(a, 54));

        LinearLayout searchBar = layout(a, false);
        searchBar.setBackground(roundStroke(a, SURFACE, 14, BORDER, 1));
        searchBar.setPadding(dp(a, 12), 0, dp(a, 4), 0);
        Drawable sIcon = ToastIcons.search(a, 18);
        sIcon.setTint(MUTED);
        ImageView sIv = new ImageView(a);
        sIv.setImageDrawable(sIcon);
        searchBar.addView(sIv, dp(a, 18), dp(a, 18));
        search = a.search("搜索应用名、包名或启动类");
        searchBar.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        ImageView clear = new ImageView(a);
        Drawable cIcon = ToastIcons.close(a, 16);
        cIcon.setTint(MUTED);
        clear.setImageDrawable(cIcon);
        clear.setPadding(dp(a, 10), dp(a, 10), dp(a, 10), dp(a, 10));
        clear.setVisibility(View.INVISIBLE);
        clear.setOnClickListener(v -> search.setText(""));
        a.watch(search, () -> {
            clear.setVisibility(search.length() > 0 ? View.VISIBLE : View.INVISIBLE);
            searchHandler.removeCallbacks(pendingSearch);
            searchHandler.postDelayed(pendingSearch, 120);
        });
        searchBar.addView(clear, dp(a, 38), dp(a, 38));
        page.addView(searchBar, gapTop(a, dp(a, 42), 6));

        filters = layout(a, false);
        for (int i = 0; i < FILTERS.length; i++) {
            int index = i;
            TextView b = pill(a, FILTERS[i], i == filter);
            b.setTextSize(12);
            b.setPadding(dp(a, 4), 0, dp(a, 4), 0);
            b.setOnClickListener(v -> {
                hideKeyboard();
                filter = index;
                refresh();
                listTop();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(a, 36), 1);
            if (i > 0) lp.leftMargin = dp(a, 5);
            filters.addView(b, lp);
        }
        page.addView(filters, gapTop(a, dp(a, 36), 8));

        list = new ListView(a);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setDividerHeight(dp(a, 6));
        list.setPadding(0, dp(a, 8), 0, dp(a, 12));
        list.setClipToPadding(false);
        list.setVerticalScrollBarEnabled(false);
        list.setOnItemClickListener((parent, v, pos, id) -> {
            if (job.busy) { a.message("正在导出中，请先等待完成或取消"); return; }
            Entry app = visible.get(pos);
            hideKeyboard();
            showAppSheet(app);
        });

        empty = multiline(a, "正在读取本机应用…", 13, MUTED);
        empty.setGravity(Gravity.CENTER);
        page.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        page.addView(empty, new LinearLayout.LayoutParams(-1, 0, 1));
        list.setEmptyView(empty);

        if (state != null) {
            filter = state.getInt("filter", 0);
            search.setText(state.getString("app_search", ""));
            target = state.getString("target");
            targetLabel = state.getString("targetLabel");
        }
        job.listener = this;
    }

    void setStateChangedListener(Runnable listener) { onStateChanged = listener; }
    private void notifyChanged() { if (onStateChanged != null) onStateChanged.run(); }

    View rootView() { return page; }

    void applyInsets(int left, int top, int right, int bottom) {
        int h = a.horizontalPadding(16);
        page.setPadding(left + h, top + dp(a, 6), right + h, bottom);
    }

    void onTabSelected() {
        job.listener = this;
        updateProgress();
        ensureAppsLoaded(null);
        refresh();
    }

    void ensureAppsLoaded(Runnable onReady) {
        if (apps != null) {
            if (onReady != null) onReady.run();
            return;
        }
        if (loading) return;
        reloadApps(onReady);
    }

    private void reloadApps(Runnable onReady) {
        if (loading) return;
        loading = true;
        empty.setText("正在核对本机启动入口…");
        caption.setText("正在扫描本机应用…");
        Context ctx = a.getApplicationContext();
        Set<String> ids = new HashSet<>(choices.keySet());
        new Thread(() -> {
            try {
                CustomUiApps result = new CustomUiApps(ctx, ids);
                a.runOnUiThread(() -> {
                    if (a.isFinishing() || a.isDestroyed()) return;
                    loading = false;
                    apps = result;
                    refresh();
                    if (onReady != null) onReady.run();
                });
            } catch (Exception ex) {
                a.runOnUiThread(() -> {
                    if (a.isFinishing() || a.isDestroyed()) return;
                    loading = false;
                    caption.setText("读取失败，点击右上角重试");
                    empty.setText("应用列表读取失败，请点击刷新重试");
                });
            }
        }, "toast-launchers").start();
    }

    boolean preferOriginals() { return prefs.getBoolean(SMART, false); }

    void setPreferOriginals(boolean checked) {
        prefs.edit().putBoolean(SMART, checked).apply();
        refresh();
        notifyChanged();
    }

    IconTone.Profile toneProfile() { return toneProfile; }

    void saveGlobalTone(IconTone next) {
        next.save(prefs);
        toneProfile = IconTone.Profile.load(prefs);
        refresh();
        notifyChanged();
        a.message("全局微调已保存");
    }

    void saveSingleTone(String key, IconTone next) {
        IconTone.Profile.saveOverride(prefs, key, next);
        toneProfile = IconTone.Profile.load(prefs);
        refresh();
        notifyChanged();
        a.message("已保存此图标的单独微调");
    }

    void clearSingleTone(String key) {
        IconTone.Profile.saveOverride(prefs, key, null);
        toneProfile = IconTone.Profile.load(prefs);
        refresh();
        notifyChanged();
        a.message("已恢复跟随全局");
    }

    void clearAllSingleTones() {
        IconTone.Profile.clearAllOverrides(prefs);
        toneProfile = IconTone.Profile.load(prefs);
        refresh();
        notifyChanged();
        a.message("已全部恢复跟随全局");
    }

    void openGlobalTone() {
        String localSample = choices.values().stream().filter(k -> k.startsWith("u/")).findFirst().orElse(null);
        ToneDialog.showGlobal(a, toneProfile, localSample, this::saveGlobalTone, this::openOverrideList);
    }

    void openSingleTone(String key, String label) {
        ToneDialog.showSingle(a, key, label, toneProfile,
                next -> saveSingleTone(key, next),
                () -> clearSingleTone(key));
    }

    void openOverrideList() {
        ToneDialog.showOverrideList(a, toneProfile, this::labelForIconKey,
                this::openSingleTone, this::clearSingleTone, this::clearAllSingleTones);
    }

    String labelForIconKey(String key) {
        if (key == null) return "未知图标";
        if (key.startsWith("u/")) {
            if (apps != null) {
                for (Entry e : apps.entries) {
                    if (key.equals(choices.get(e.id))) return e.label + "（本地）";
                }
            }
            return "本地图标";
        }
        String byLib = a.labelForKey(key);
        return byLib != null ? byLib : key.substring(Math.min(2, key.length()));
    }

    int choiceCount() { return choices.size(); }
    boolean isExportBusy() { return job.busy; }
    String exportStatus() { return job.status == null ? "正在导出…" : job.status; }
    void cancelExport() { job.cancel(); }
    CustomUiApps loadedApps() { return apps; }

    String exportSummary() {
        int overrides = toneProfile.overrideCount();
        String base = preferOriginals() ? "锤子原版优先" : "吐司原创";
        StringBuilder sb = new StringBuilder(base);
        if (!choices.isEmpty()) sb.append(" · 自选 ").append(choices.size());
        if (!toneProfile.global.isDefault()) sb.append(" · 已调色");
        if (overrides > 0) sb.append(" · 单调 ").append(overrides);
        return sb.toString();
    }

    void openFeedback(boolean redrawOnly) {
        hideKeyboard();
        if (redrawOnly) {
            feedback.showRedrawOnly(apps, preferOriginals());
        } else {
            feedback.show(apps, preferOriginals());
        }
    }

    private void showAppSheet(Entry app) {
        boolean saved = choices.containsKey(app.id);
        boolean isStale = apps != null && apps.stale.contains(app.id);
        String key = saved ? choices.get(app.id) : app.key(preferOriginals());

        LinearLayout body = layout(a, true);
        LinearLayout head = layout(a, false);
        ImageView preview = new ImageView(a);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (key != null) {
            a.bindImage(preview, key);
            applyPreviewTone(preview, key);
        } else {
            Drawable p = ToastIcons.apps(a, 24);
            p.setTint(MUTED);
            preview.setImageDrawable(p);
            preview.setBackground(round(a, CREAM, 14));
            int pad = dp(a, 12);
            preview.setPadding(pad, pad, pad, pad);
        }
        head.addView(preview, dp(a, 54), dp(a, 54));
        LinearLayout copy = layout(a, true);
        copy.setPadding(dp(a, 12), 0, 0, 0);
        copy.addView(text(a, app.label, 18, INK, true));
        TextView idText = text(a, app.id, 11, MUTED, false);
        idText.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
        copy.addView(idText, gapTop(a, -2, 3));
        head.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        body.addView(head, -1, -2);

        Dialog[] ref = new Dialog[1];
        LinearLayout listCard = card(a);
        listCard.setPadding(dp(a, 10), dp(a, 4), dp(a, 10), dp(a, 4));
        int rowsAdded = 0;

        if (isStale) {
            TextView staleHint = multiline(a, "此应用已卸载或变更，可移除保存的旧自选。", 13, MUTED);
            staleHint.setPadding(dp(a, 6), dp(a, 10), dp(a, 6), dp(a, 10));
            listCard.addView(staleHint, -1, -2);
            rowsAdded++;
        } else {
            listCard.addView(actionRow(a, ToastIcons.grid(a, 18), "从吐司图标库选图", "挑选任意原创或锤子原版图标", () -> {
                if (ref[0] != null) ref[0].dismiss();
                select(app);
                a.enterPickingForApp(targetLabel);
            }));
            listCard.addView(divider(a));
            listCard.addView(actionRow(a, ToastIcons.apps(a, 18), "从已安装图标包选图", "借用手机上的其他图标包", () -> {
                if (ref[0] != null) ref[0].dismiss();
                select(app);
                sources.pickInstalledPack(app.id, bitmap -> confirmLocal(bitmap, app.id));
            }));
            listCard.addView(divider(a));
            listCard.addView(actionRow(a, ToastIcons.restore(a, 18), "使用应用原图", "保留系统桌面原本的图标", () -> {
                if (ref[0] != null) ref[0].dismiss();
                select(app);
                sources.readAppIcon(app.id, bitmap -> confirmLocal(bitmap, app.id));
            }));
            listCard.addView(divider(a));
            listCard.addView(actionRow(a, ToastIcons.export(a, 18), "从相册导入图片", "支持 PNG、JPEG 或 WebP", () -> {
                if (ref[0] != null) ref[0].dismiss();
                pickImage(app);
            }));
            rowsAdded += 4;
        }

        if (key != null && !isStale) {
            if (rowsAdded > 0) listCard.addView(divider(a));
            boolean singleTuned = toneProfile.hasOverride(key);
            listCard.addView(actionRow(a, ToastIcons.tune(a, 18),
                    singleTuned ? "微调此图标（已单独调整）" : "微调此图标",
                    "独立调节大小、亮度、冷暖，优先于全局", () -> {
                        if (ref[0] != null) ref[0].dismiss();
                        openSingleTone(key, app.label);
                    }));
            rowsAdded++;
        }

        if (key != null && key.startsWith("t/") && !isStale) {
            String toastId = key.substring(2);
            boolean marked = redrawStore.hasIcon(toastId);
            if (rowsAdded > 0) listCard.addView(divider(a));
            listCard.addView(actionRow(a, ToastIcons.redraw(a, 18),
                    marked ? "不满意 · 已标记重绘" : "不满意 · 建议重绘",
                    "附带本机原图标对比发送到邮箱", () -> {
                        if (ref[0] != null) ref[0].dismiss();
                        String iconName = labelForIconKey(key);
                        redrawStore.showSheet(a, toastId, iconName, app.id, app.label,
                                () -> { refresh(); notifyChanged(); },
                                () -> openFeedback(true));
                    }));
            rowsAdded++;
        }

        if (saved) {
            if (rowsAdded > 0) listCard.addView(divider(a));
            listCard.addView(actionRow(a, ToastIcons.trash(a, 18), "恢复默认图标", "移除此入口的自定义替换", DANGER, () -> {
                if (ref[0] != null) ref[0].dismiss();
                removeChoice(app);
            }));
        }

        body.addView(listCard, gapTop(a, -2, 14));
        TextView close = secondaryButton(a, "关闭");
        body.addView(close, gapTop(a, dp(a, 44), 10));
        Dialog dialog = ref[0] = showSheet(a, body);
        close.setOnClickListener(v -> dialog.dismiss());
    }

    private void removeChoice(Entry app) {
        if (job.busy) return;
        String oldKey = choices.get(app.id);
        Context ctx = a.getApplicationContext();
        new Thread(() -> {
            boolean ok = prefs.edit().remove(app.id).commit();
            if (ok) LocalIcons.remove(ctx, oldKey);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (!ok) { a.message("移除失败，请检查存储空间"); return; }
                choices.remove(app.id);
                if (apps != null && apps.stale.remove(app.id)) apps.entries.remove(app);
                refresh();
                notifyChanged();
            });
        }, "toast-remove-choice").start();
    }

    void refresh() {
        if (apps == null) return;
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        int pending = 0, automatic = 0;
        boolean prefer = preferOriginals();
        for (Entry app : apps.entries) {
            boolean saved = choices.containsKey(app.id);
            boolean needs = !saved && app.toast == null && !(prefer && app.original != null);
            if (needs) pending++;
            boolean byPackage = app.byPackage(prefer) && !saved;
            if (byPackage) automatic++;
            if (filter == 1 && !needs || filter == 2 && !byPackage || filter == 3 && !saved) continue;
            if (app.keywords.contains(q)) visible.add(app);
        }
        int[] counts = {apps.entries.size(), pending, automatic, choices.size()};
        for (int i = 0; i < FILTERS.length; i++) {
            TextView b = (TextView) filters.getChildAt(i);
            b.setText(FILTERS[i] + " " + counts[i]);
            stylePill(a, b, i == filter);
        }
        caption.setText("共 " + apps.entries.size() + " 个入口 · 待适配 " + pending
                + (choices.isEmpty() ? "" : " · 已自选 " + choices.size()));
        empty.setText(!q.isEmpty() ? "没有找到匹配应用，试试其他关键词"
                : filter == 1 ? "当前可见应用均已匹配图标"
                : filter == 2 ? "没有需要按包名补齐的入口"
                : filter == 3 ? "还没有自选图标，点选任意应用即可更换"
                : "没有可见的应用入口");
        adapter.notifyDataSetChanged();
    }

    void applyPreviewTone(ImageView image, String key) {
        IconTone active = toneProfile.resolve(key);
        image.setColorFilter(active == null ? null : active.filter);
        float factor = active == null ? 1f : active.scaleFactor();
        image.setScaleX(factor);
        image.setScaleY(factor);
    }

    boolean choosing() { return target != null; }

    void cancelChoosing() {
        target = targetLabel = null;
    }

    void save(String key) {
        if (target == null || job.busy) return;
        String entry = target;
        String previous = choices.get(entry);
        Context ctx = a.getApplicationContext();
        new Thread(() -> {
            boolean ok = prefs.edit().putString(entry, key).commit();
            if (!ok) LocalIcons.remove(ctx, key);
            else if (!key.equals(previous)) LocalIcons.remove(ctx, previous);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (!ok) {
                    a.message("无法保存自选图标，请检查存储空间");
                    return;
                }
                choices.put(entry, key);
                target = targetLabel = null;
                a.finishPickingForApp();
                refresh();
                notifyChanged();
                a.message("已保存，前往「导出」生成新图标包或主题即可生效");
            });
        }, "toast-save-choice").start();
    }

    private void select(Entry app) {
        target = app.id;
        targetLabel = app.label;
    }

    private void pickImage(Entry app) {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try {
            a.startActivityForResult(picker, IMPORT_IMAGE);
            select(app);
        } catch (ActivityNotFoundException e) {
            a.message("未找到系统文件选择器");
        }
    }

    private void confirmLocal(Bitmap bitmap, String entry) {
        if (job.busy || !entry.equals(target)) return;
        LinearLayout body = layout(a, true);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.addView(text(a, "设为「" + targetLabel + "」的图标", 18, INK, true));
        ImageView preview = new ImageView(a);
        preview.setImageBitmap(bitmap);
        applyPreviewTone(preview, "u/");
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setBackground(round(a, CREAM, 18));
        int p = dp(a, 18);
        preview.setPadding(p, p, p, p);
        body.addView(preview, gapTop(a, dp(a, 152), 14));
        LinearLayout actions = layout(a, false);
        TextView cancel = secondaryButton(a, "取消");
        TextView saveBtn = primaryButton(a, "保存图标");
        actions.addView(cancel, new LinearLayout.LayoutParams(0, dp(a, 46), 1));
        actions.addView(new Space(a), dp(a, 10), 1);
        actions.addView(saveBtn, new LinearLayout.LayoutParams(0, dp(a, 46), 1.3f));
        body.addView(actions, gapTop(a, dp(a, 46), 14));

        Dialog dialog = showSheet(a, body);
        boolean[] saving = {false};
        cancel.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            if (!saving[0] && entry.equals(target)) target = targetLabel = null;
        });
        saveBtn.setOnClickListener(v -> {
            if (!entry.equals(target) || job.busy) return;
            long count = choices.values().stream().filter(k -> k.startsWith("u/")).count();
            String current = choices.get(entry);
            if (count >= PackWriter.LOCAL_ICON_LIMIT && (current == null || !current.startsWith("u/"))) {
                a.message("个性版最多使用 " + PackWriter.LOCAL_ICON_LIMIT + " 枚本地图标，请先移除一枚");
                return;
            }
            saving[0] = true;
            dialog.dismiss();
            Context ctx = a.getApplicationContext();
            new Thread(() -> {
                try {
                    String storedKey = LocalIcons.store(ctx, bitmap);
                    a.runOnUiThread(() -> {
                        if (!a.isFinishing() && !a.isDestroyed()) save(storedKey);
                    });
                } catch (java.io.IOException e) {
                    a.runOnUiThread(() -> {
                        if (!a.isFinishing() && !a.isDestroyed()) {
                            target = targetLabel = null;
                            a.message("保存图标失败，请检查存储空间");
                        }
                    });
                }
            }, "toast-store-local").start();
        });
    }

    private void listTop() { list.setSelection(0); }

    private void hideKeyboard() {
        InputMethodManager imm = a.getSystemService(InputMethodManager.class);
        if (imm != null && page.getWindowToken() != null) {
            imm.hideSoftInputFromWindow(page.getWindowToken(), 0);
        }
        page.requestFocus();
    }

    void saveState(Bundle out) {
        feedback.saveState(out);
        out.putString("target", target);
        out.putString("targetLabel", targetLabel);
        out.putString("app_search", search.getText().toString());
        out.putInt("filter", filter);
    }

    void detach() {
        searchHandler.removeCallbacks(pendingSearch);
        if (job.listener == this) job.listener = null;
    }

    void onResult(int request, int result, Intent data) {
        if (request == IMPORT_IMAGE) {
            Uri uri = data == null ? null : data.getData();
            String entry = target;
            if (result == Activity.RESULT_OK && uri != null && "content".equals(uri.getScheme()) && entry != null) {
                sources.load(() -> {
                    try { return LocalIcons.read(a, uri); }
                    catch (Exception e) { return null; }
                }, bitmap -> {
                    if (!entry.equals(target)) return;
                    if (bitmap == null) {
                        target = targetLabel = null;
                        a.message("无法读取图片，请选择 PNG、JPEG 或 WebP 文件");
                    } else {
                        confirmLocal(bitmap, entry);
                    }
                }, "无法读取图片");
            } else if (entry != null) {
                target = targetLabel = null;
            }
            return;
        }
        if (feedback.result(request, result, data)) return;
        ExportDialog output = ExportDialog.from(request);
        if (output == null || result != Activity.RESULT_OK || job.busy) return;
        Uri file = data == null ? null : data.getData();
        if (file == null || !"content".equals(file.getScheme())) {
            a.message("保存位置无效，请重新选择本机文件夹");
            return;
        }
        job.start(a.getApplicationContext(), file, output, ExportDialog.deviceOnly(request),
                preferOriginals(), new TreeMap<>(choices), toneProfile);
    }

    private void updateProgress() {
        notifyChanged();
        if (job.result != null && !a.isFinishing() && !a.isDestroyed()) {
            new AlertDialog.Builder(a).setTitle(job.failed ? "导出已停止" : "导出完成")
                    .setMessage(job.result).setPositiveButton("知道了", null).show();
            job.result = null;
        }
    }

    private static final class RowHolder {
        final ImageView image;
        final TextView title, id;
        final LinearLayout badges;
        RowHolder(ImageView image, TextView title, TextView id, LinearLayout badges) {
            this.image = image; this.title = title; this.id = id; this.badges = badges;
        }
    }

    private final class Rows extends BaseAdapter {
        public int getCount() { return visible.size(); }
        public Entry getItem(int position) { return visible.get(position); }
        public long getItemId(int position) { return position; }

        public View getView(int position, View recycled, ViewGroup parent) {
            LinearLayout row = (LinearLayout) recycled;
            RowHolder h;
            if (row == null) {
                row = layout(a, false);
                row.setBackground(roundStroke(a, SURFACE, 16, BORDER, 1));
                row.setPadding(dp(a, 12), dp(a, 10), dp(a, 12), dp(a, 10));
                ImageView iv = new ImageView(a);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                row.addView(iv, dp(a, 46), dp(a, 46));
                LinearLayout copy = layout(a, true);
                copy.setPadding(dp(a, 12), 0, dp(a, 8), 0);
                TextView title = text(a, "", 15, INK, true);
                TextView id = text(a, "", 11, MUTED, false);
                id.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                LinearLayout badges = layout(a, false);
                copy.addView(title);
                copy.addView(id, gapTop(a, -2, 2));
                copy.addView(badges, gapTop(a, -2, 5));
                row.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
                Drawable chev = ToastIcons.chevron(a, 16);
                chev.setTint(MUTED);
                ImageView arrow = new ImageView(a);
                arrow.setImageDrawable(chev);
                row.addView(arrow, dp(a, 16), dp(a, 16));
                h = new RowHolder(iv, title, id, badges);
                row.setTag(h);
            } else {
                h = (RowHolder) row.getTag();
            }

            Entry app = getItem(position);
            boolean saved = choices.containsKey(app.id);
            boolean prefer = preferOriginals();
            String key = saved ? choices.get(app.id) : app.key(prefer);
            if (key != null) {
                h.image.setBackground(null);
                h.image.setPadding(0, 0, 0, 0);
                a.bindImage(h.image, key);
                applyPreviewTone(h.image, key);
            } else {
                h.image.setTag(null);
                Drawable p = ToastIcons.apps(a, 22);
                p.setTint(MUTED);
                h.image.setImageDrawable(p);
                h.image.setColorFilter(null);
                h.image.setScaleX(1f);
                h.image.setScaleY(1f);
                h.image.setBackground(round(a, CREAM, 12));
                int pad = dp(a, 10);
                h.image.setPadding(pad, pad, pad, pad);
            }
            h.title.setText(app.label);
            h.id.setText(app.id);
            h.badges.removeAllViews();

            if (key == null) {
                addBadge(h.badges, "待适配", DANGER_SOFT, DANGER);
            } else if (saved) {
                addBadge(h.badges, key.startsWith("u/") ? "本地自选" : key.startsWith("s/") ? "自选 · 原版" : "已自选",
                        ACCENT_SOFT, ACCENT);
            } else if (app.byPackage(prefer)) {
                addBadge(h.badges, "按包名", CREAM, MUTED);
            } else if (key.startsWith("s/")) {
                addBadge(h.badges, "锤子原版", CREAM, INK);
            } else {
                addBadge(h.badges, "吐司原创", SUCCESS_SOFT, SUCCESS);
            }

            if (key != null && toneProfile.hasOverride(key)) {
                addBadge(h.badges, "已微调", ACCENT_SOFT, ACCENT);
            }
            if (key != null && key.startsWith("t/") && redrawStore.hasIcon(key.substring(2))) {
                addBadge(h.badges, "待重绘", DANGER_SOFT, DANGER);
            }
            return row;
        }

        private void addBadge(LinearLayout container, String label, int bg, int fg) {
            TextView b = badge(a, label, bg, fg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (container.getChildCount() > 0) lp.leftMargin = dp(a, 5);
            container.addView(b, lp);
        }
    }

    private static final class ExportJob {
        volatile CustomUi listener;
        volatile boolean busy, failed;
        volatile String status, result;
        private volatile AtomicBoolean cancelled = new AtomicBoolean();
        final Handler main = new Handler(Looper.getMainLooper());

        synchronized void start(Context app, Uri uri, ExportDialog output, boolean deviceOnly,
                                boolean smartisan, Map<String, String> choices, IconTone.Profile tone) {
            if (busy) return;
            busy = true;
            AtomicBoolean token = new AtomicBoolean();
            cancelled = token;
            status = "正在准备图标…";
            notifyUi();
            new Thread(() -> {
                try {
                    Consumer<String> progress = text -> main.post(() -> {
                        if (busy) { status = text; notifyUi(); }
                    });
                    if (output != ExportDialog.APK) {
                        String msg = ThemeExport.save(app, uri, output.format, deviceOnly, smartisan, choices, tone, progress, token);
                        main.post(() -> finish(false, msg));
                        return;
                    }
                    CustomPack.export(app, uri, smartisan, choices, tone, progress, token);
                    main.post(() -> finish(false,
                            "请在文件管理中打开刚保存的 APK，安装后在桌面图标包设置中选择「" + Product.CUSTOM + "」。下次更改请重新导出并覆盖安装。"));
                } catch (Exception e) {
                    String detail = e.getMessage();
                    String msg = token.get() ? "已取消导出，未完成的临时文件已清理。"
                            : (detail != null && detail.matches("(?s).*[一-鿿].*")) ? detail
                            : "导出失败，请确认本机存储空间充足，重新选择可写入的文件夹。";
                    main.post(() -> finish(true, msg));
                }
            }, "toast-export").start();
        }

        void cancel() {
            cancelled.set(true);
            status = "正在取消…";
            notifyUi();
        }

        void notifyUi() {
            CustomUi ui = listener;
            if (ui != null) ui.updateProgress();
        }

        void finish(boolean error, String message) {
            busy = false;
            result = message;
            failed = error;
            notifyUi();
        }
    }
}
