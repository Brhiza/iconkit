package com.alice.toast;

import android.app.Dialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.alice.toast.ToastUi.*;

/** Local persistent queue for dissatisfied Toast icons pending redraw feedback via email. */
final class RedrawStore {
    static final String[] REASONS = {
        "和原标不像", "画得粗糙/模糊", "风格不统一",
        "有文字/角标残留", "原版换新标了", "构图不好看"
    };
    private static final String PREFS = "redraw_feedback";
    private static final String KEY_ITEMS = "items";
    private static final int MAX_ITEMS = 200;

    static final class Item {
        final String iconId;
        final String iconName;
        final List<String> reasons;
        final String note;
        final String component;
        final String appLabel;
        final long createdAt;

        Item(String iconId, String iconName, List<String> reasons, String note,
             String component, String appLabel, long createdAt) {
            this.iconId = iconId == null ? "" : iconId.trim();
            this.iconName = iconName == null ? "" : iconName.trim();
            this.reasons = new ArrayList<>(reasons);
            this.note = note == null ? "" : note.trim();
            this.component = component == null ? "" : component.trim();
            this.appLabel = appLabel == null ? "" : appLabel.trim();
            this.createdAt = createdAt;
        }

        String key() { return iconId + "|" + component; }

        String summaryText() {
            StringBuilder sb = new StringBuilder();
            if (!reasons.isEmpty()) sb.append(String.join("、", reasons));
            if (!note.isEmpty()) {
                if (sb.length() > 0) sb.append(" · ");
                sb.append(note);
            }
            return sb.length() == 0 ? "建议重绘" : sb.toString();
        }

        JSONObject toJson() throws JSONException {
            JSONArray rs = new JSONArray();
            for (String r : reasons) rs.put(r);
            return new JSONObject()
                .put("iconId", iconId)
                .put("iconName", iconName)
                .put("reasons", rs)
                .put("note", note)
                .put("component", component)
                .put("appLabel", appLabel)
                .put("createdAt", createdAt);
        }

        static Item fromJson(JSONObject o) {
            String id = o.optString("iconId", "");
            if (id.isEmpty()) return null;
            List<String> rs = new ArrayList<>();
            JSONArray arr = o.optJSONArray("reasons");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "").trim();
                    if (!s.isEmpty()) rs.add(s);
                }
            }
            return new Item(id, o.optString("iconName", id), rs,
                o.optString("note", ""), o.optString("component", ""),
                o.optString("appLabel", ""), o.optLong("createdAt", 0));
        }
    }

    private final SharedPreferences prefs;
    private final Map<String, Item> items = new LinkedHashMap<>();

    RedrawStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        items.clear();
        String raw = prefs.getString(KEY_ITEMS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Item item = Item.fromJson(o);
                if (item != null) items.put(item.key(), item);
            }
        } catch (JSONException ignored) {
            items.clear();
        }
    }

    private void persist() {
        JSONArray arr = new JSONArray();
        for (Item item : items.values()) {
            try { arr.put(item.toJson()); }
            catch (JSONException ignored) {}
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply();
    }

    List<Item> list() { return new ArrayList<>(items.values()); }
    int count() { return items.size(); }

    boolean hasIcon(String iconId) {
        if (iconId == null || iconId.isEmpty()) return false;
        for (Item item : items.values()) {
            if (iconId.equals(item.iconId)) return true;
        }
        return false;
    }

    Item find(String iconId, String component) {
        String comp = component == null ? "" : component.trim();
        return items.get(iconId + "|" + comp);
    }

    void put(Item item) {
        if (item == null || item.iconId.isEmpty()) return;
        String k = item.key();
        if (!items.containsKey(k) && items.size() >= MAX_ITEMS) {
            String first = items.keySet().iterator().next();
            items.remove(first);
        }
        items.put(k, item);
        persist();
    }

    void remove(String key) {
        if (items.remove(key) != null) persist();
    }

    void removeKeys(Set<String> keys) {
        boolean changed = false;
        for (String k : keys) {
            if (items.remove(k) != null) changed = true;
        }
        if (changed) persist();
    }

    void clear() {
        if (items.isEmpty()) return;
        items.clear();
        persist();
    }

    void showSheet(MainActivity a, String iconId, String iconName, String component, String appLabel,
                   Runnable onChanged, Runnable onSendNow) {
        String comp = component == null ? "" : component.trim();
        Item existing = find(iconId, comp);

        LinearLayout body = layout(a, true);
        body.addView(text(a, "不满意 · 建议重绘", 19, INK, true));
        body.addView(text(a, (appLabel != null && !appLabel.isEmpty() ? appLabel + " · " : "")
                + iconName + "（" + Product.NAME + "）", 12, MUTED, false), gapTop(a, -2, 3));

        // Preview stage: current Toast icon alone, or original app icon vs Toast icon side-by-side.
        LinearLayout stage = layout(a, false);
        stage.setBackground(round(a, CREAM, 16));
        stage.setPadding(dp(a, 14), dp(a, 12), dp(a, 14), dp(a, 12));
        stage.setGravity(Gravity.CENTER);

        if (!comp.isEmpty()) {
            LinearLayout origCol = layout(a, true);
            origCol.setGravity(Gravity.CENTER);
            ImageView origImg = new ImageView(a);
            origImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
            origImg.setBackground(round(a, Color.WHITE, 16));
            int p = dp(a, 6);
            origImg.setPadding(p, p, p, p);
            origCol.addView(origImg, dp(a, 64), dp(a, 64));
            TextView origLbl = text(a, "本机原图标", 11, MUTED, false);
            origLbl.setGravity(Gravity.CENTER);
            origCol.addView(origLbl, gapTop(a, -2, 5));
            stage.addView(origCol, new LinearLayout.LayoutParams(0, -2, 1));

            Drawable arrow = ToastIcons.chevron(a, 18);
            arrow.setTint(MUTED);
            ImageView mid = new ImageView(a);
            mid.setImageDrawable(arrow);
            stage.addView(mid, dp(a, 20), dp(a, 20));

            Context ctx = a.getApplicationContext();
            new Thread(() -> {
                Drawable d = null;
                try {
                    ComponentName cn = ComponentName.unflattenFromString(comp);
                    if (cn != null) {
                        PackageManager pm = ctx.getPackageManager();
                        d = pm.getActivityIcon(cn);
                    }
                } catch (Exception ignored) {}
                Drawable finalD = d;
                a.runOnUiThread(() -> {
                    if (finalD != null && !a.isFinishing() && !a.isDestroyed()) {
                        origImg.setImageDrawable(finalD);
                    }
                });
            }, "toast-redraw-orig").start();
        }

        LinearLayout curCol = layout(a, true);
        curCol.setGravity(Gravity.CENTER);
        ImageView curImg = new ImageView(a);
        curImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        a.bindImage(curImg, "t/" + iconId);
        curCol.addView(curImg, dp(a, 64), dp(a, 64));
        TextView curLbl = text(a, "当前吐司图", 11, INK, true);
        curLbl.setGravity(Gravity.CENTER);
        curCol.addView(curLbl, gapTop(a, -2, 5));
        stage.addView(curCol, !comp.isEmpty()
                ? new LinearLayout.LayoutParams(0, -2, 1)
                : new LinearLayout.LayoutParams(-2, -2));
        body.addView(stage, gapTop(a, -2, 12));

        body.addView(text(a, "选择原因（可多选）", 13, INK, true), gapTop(a, -2, 14));
        Set<String> chosen = new LinkedHashSet<>();
        if (existing != null) chosen.addAll(existing.reasons);

        FlowLayout flow = new FlowLayout(a, 8, 8);
        for (String reason : REASONS) {
            boolean active = chosen.contains(reason);
            TextView chip = pill(a, reason, active);
            chip.setMinHeight(dp(a, 34));
            chip.setPadding(dp(a, 12), dp(a, 6), dp(a, 12), dp(a, 6));
            chip.setOnClickListener(v -> {
                boolean now = !chosen.remove(reason);
                if (now) chosen.add(reason);
                stylePill(a, chip, now);
            });
            flow.addView(chip);
        }
        body.addView(flow, gapTop(a, -2, 8));

        body.addView(text(a, "补充说明（选填）", 13, INK, true), gapTop(a, -2, 14));
        EditText noteInput = new EditText(a);
        noteInput.setHint("例如哪里不像、希望怎么重绘");
        noteInput.setHintTextColor(MUTED);
        noteInput.setTextColor(INK);
        noteInput.setTextSize(14);
        noteInput.setMinLines(2);
        noteInput.setMaxLines(4);
        noteInput.setGravity(Gravity.TOP | Gravity.START);
        noteInput.setBackground(roundStroke(a, SURFACE, 14, BORDER, 1));
        int np = dp(a, 12);
        noteInput.setPadding(np, dp(a, 10), np, dp(a, 10));
        noteInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        if (existing != null && !existing.note.isEmpty()) noteInput.setText(existing.note);
        body.addView(noteInput, gapTop(a, -2, 6));

        LinearLayout actions = layout(a, false);
        TextView queueBtn = secondaryButton(a, existing != null ? "更新待反馈" : "加入待反馈");
        TextView mailBtn = primaryButton(a, "直接发邮件");
        actions.addView(queueBtn, new LinearLayout.LayoutParams(0, dp(a, 46), 1));
        actions.addView(new Space(a), dp(a, 10), 1);
        actions.addView(mailBtn, new LinearLayout.LayoutParams(0, dp(a, 46), 1.15f));
        body.addView(actions, gapTop(a, dp(a, 46), 14));

        Dialog[] ref = new Dialog[1];
        if (existing != null) {
            TextView removeBtn = dangerButton(a, "取消这条重绘标记");
            removeBtn.setMinHeight(dp(a, 40));
            removeBtn.setOnClickListener(v -> {
                remove(existing.key());
                if (ref[0] != null) ref[0].dismiss();
                a.message("已移除重绘标记");
                if (onChanged != null) onChanged.run();
            });
            body.addView(removeBtn, gapTop(a, dp(a, 40), 8));
        }

        Dialog dialog = ref[0] = ToastUi.showSheet(a, body);
        View.OnClickListener handler = v -> {
            String note = noteInput.getText().toString().trim();
            if (chosen.isEmpty() && note.isEmpty()) {
                a.message("请至少选择一项原因或填写简短说明");
                return;
            }
            Item item = new Item(iconId, iconName, new ArrayList<>(chosen), note, comp,
                    appLabel == null ? "" : appLabel, System.currentTimeMillis());
            put(item);
            dialog.dismiss();
            if (onChanged != null) onChanged.run();
            if (v == mailBtn && onSendNow != null) {
                onSendNow.run();
            } else {
                a.message("已加入「反馈」的重绘建议清单");
            }
        };
        queueBtn.setOnClickListener(handler);
        mailBtn.setOnClickListener(handler);
        noteInput.clearFocus();
    }
}
