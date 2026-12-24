package com.alice.toast;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Local persistent queue for dissatisfied Toast icons pending redraw feedback via email. */
final class RedrawStore {
    static final String[] REASONS = {
        "和原标不像", "画得粗糙/模糊", "风格不统一",
        "有文字/角标残留", "原版换新标了", "构图不好看"
    };
    private static final String PREFS = "redraw_feedback";
    private static final String KEY_ITEMS = "items";
    private static final String KEY_ITEMS_BACKUP = "items_corrupt_backup";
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
    private final Object lock = new Object();
    private final Map<String, Item> items = new LinkedHashMap<>();

    RedrawStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
    }

    private void load() {
        synchronized (lock) {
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
                if (raw != null && !raw.isEmpty()) {
                    prefs.edit().putString(KEY_ITEMS_BACKUP, raw).apply();
                }
                items.clear();
            }
        }
    }

    private void persistLocked() {
        JSONArray arr = new JSONArray();
        for (Item item : items.values()) {
            try { arr.put(item.toJson()); }
            catch (JSONException ignored) {}
        }
        prefs.edit().putString(KEY_ITEMS, arr.toString()).apply();
    }

    List<Item> list() {
        synchronized (lock) {
            return new ArrayList<>(items.values());
        }
    }

    Item find(String iconId, String component) {
        String comp = component == null ? "" : component.trim();
        synchronized (lock) {
            return items.get(iconId + "|" + comp);
        }
    }

    void put(Item item) {
        if (item == null || item.iconId.isEmpty()) return;
        synchronized (lock) {
            String k = item.key();
            if (!items.containsKey(k) && items.size() >= MAX_ITEMS) {
                String first = items.keySet().iterator().next();
                items.remove(first);
            }
            items.put(k, item);
            persistLocked();
        }
    }

    void remove(String key) {
        synchronized (lock) {
            if (items.remove(key) != null) persistLocked();
        }
    }

    void removeAll(java.util.Collection<String> keys) {
        if (keys == null || keys.isEmpty()) return;
        synchronized (lock) {
            boolean changed = false;
            for (String key : keys) {
                if (items.remove(key) != null) changed = true;
            }
            if (changed) persistLocked();
        }
    }

    static Drawable loadLauncherDrawable(Context context, String component) {
        ComponentName cn = ComponentName.unflattenFromString(component);
        if (cn == null) return null;
        try {
            return context.getPackageManager().getActivityIcon(cn);
        } catch (Exception ignored) {
            try {
                return context.getPackageManager().getApplicationIcon(cn.getPackageName());
            } catch (Exception ignored2) {
                return null;
            }
        }
    }
}
