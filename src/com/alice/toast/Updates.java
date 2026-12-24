package com.alice.toast;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.function.Consumer;
import org.json.JSONObject;

public final class Updates extends BroadcastReceiver {
    static final class CheckResult {
        final JSONObject updateData;
        final String message;
        final boolean manual;

        CheckResult(JSONObject updateData, String message, boolean manual) {
            this.updateData = updateData;
            this.message = message;
            this.manual = manual;
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("updates", Context.MODE_PRIVATE);
    }

    static IntentSender chosen(Context context) {
        Intent intent = new Intent(context, Updates.class);
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE).getIntentSender();
    }

    @Override public void onReceive(Context context, Intent intent) {
        requested(context);
    }

    private static int versionCode(PackageInfo info) {
        return (int) (Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode);
    }

    static void requested(Context context) {
        prefs(context).edit().putInt("pending", versionCode(installed(context))).apply();
    }

    private static PackageInfo installed(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static String versionName(Context context) {
        PackageInfo local = installed(context);
        return local.versionName == null ? String.valueOf(versionCode(local)) : local.versionName;
    }

    static boolean isAutomatic(Context context) {
        return prefs(context).getBoolean("auto", false);
    }

    static void setAutomatic(Context context, boolean on) {
        prefs(context).edit().putBoolean("auto", on).apply();
    }

    static boolean hasPending(Context context) {
        SharedPreferences p = prefs(context);
        int localCode = versionCode(installed(context));
        int pending = p.getInt("pending", 0);
        if (pending > 0 && pending < localCode) {
            p.edit().remove("pending").apply();
            return false;
        }
        return pending > 0;
    }

    static void setPending(Context context, boolean on) {
        prefs(context).edit().putInt("pending", on ? versionCode(installed(context)) : 0).apply();
    }

    static boolean shouldAutoCheck(Context context) {
        SharedPreferences p = prefs(context);
        int localCode = versionCode(installed(context));
        int pending = p.getInt("pending", 0);
        if (pending > 0 && pending < localCode) {
            p.edit().remove("pending").apply();
            pending = 0;
        }
        return UpdatePolicy.due(isAutomatic(context), pending, localCode,
                p.getLong("last", 0), System.currentTimeMillis());
    }

    static void checkAsync(Context context, String appId, boolean manual, Consumer<CheckResult> callback) {
        Context app = context.getApplicationContext();
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            JSONObject data;
            try { data = fetch(appId, app.getPackageName()); }
            catch (Exception e) { data = null; }
            final JSONObject response = data;
            main.post(() -> {
                SharedPreferences p = prefs(app);
                PackageInfo local = installed(app);
                if (response == null) {
                    callback.accept(new CheckResult(null, manual ? "检查失败，请检查网络或稍后重试" : null, manual));
                    return;
                }
                p.edit().putLong("last", System.currentTimeMillis()).apply();
                int code = response.optInt("versionCode", 0);
                int installedCode = versionCode(local);
                if (code <= installedCode) {
                    String msg = manual ? (code == 0 ? "暂无正式版" : "暂无更新，当前版本 " + versionName(app)) : null;
                    callback.accept(new CheckResult(null, msg, manual));
                    return;
                }
                if (!manual && !UpdatePolicy.notify(installedCode, code, isAutomatic(app),
                        p.getInt("pending", 0), p.getInt("shown", 0))) {
                    callback.accept(new CheckResult(null, null, false));
                    return;
                }
                p.edit().putInt("shown", code).remove("pending").apply();
                callback.accept(new CheckResult(response, null, manual));
            });
        }, "toast-updates").start();
    }

    private static boolean localPreview() { return Product.DEVELOPMENT; }

    static JSONObject fetch(String id, String pkg) throws Exception {
        java.util.List<String> endpoints = UpdatePolicy.manifestEndpoints(id);
        Exception lastError = null;
        long deadlineMs = System.currentTimeMillis() + 15_000L;
        boolean saw404 = false;
        boolean sawNon404Failure = false;
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < endpoints.size(); i++) {
                long remaining = deadlineMs - System.currentTimeMillis();
                if (remaining <= 0) {
                    break;
                }
                String url = endpoints.get(i);
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setInstanceFollowRedirects(false);
                c.setUseCaches(false);
                c.setConnectTimeout((int) Math.min(5000L, remaining));
                c.setReadTimeout((int) Math.min(7000L, remaining));
                c.setRequestProperty("Accept", "application/json");
                try {
                    int status = c.getResponseCode();
                    if (status == 404 && localPreview()) {
                        saw404 = true;
                        lastError = new IOException("HTTP 404");
                        continue;
                    }
                    String ct = c.getContentType();
                    if (status != 200 || ct == null || !ct.toLowerCase(Locale.ROOT).startsWith("application/json")) {
                        sawNon404Failure = true;
                        lastError = new IOException("HTTP " + status);
                        continue;
                    }
                    try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                        byte[] block = new byte[4096];
                        for (int n; (n = in.read(block)) != -1; ) {
                            if (System.currentTimeMillis() > deadlineMs) throw new IOException("timeout");
                            if (out.size() + n > 65536) throw new IOException();
                            out.write(block, 0, n);
                        }
                        JSONObject d = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
                        Object rawSize = d.get("apkSize");
                        boolean validSize = rawSize instanceof Integer || rawSize instanceof Long;
                        if (!Integer.valueOf(1).equals(d.get("schemaVersion")) || !"latest".equals(d.getString("channel"))
                                || !"android".equals(d.getString("platform")) || !(d.get("versionCode") instanceof Integer)
                                || !validSize
                                || !UpdateFile.metadata(d.getLong("apkSize"), d.getString("sha256"))
                                || !UpdatePolicy.valid(id, pkg, d.getString("appId"), d.getString("packageName"),
                                d.getString("version"), d.getString("fileName"), d.getString("apkUrl"), d.getInt("versionCode")))
                            throw new IOException();
                        return d;
                    }
                } catch (Exception e) {
                    sawNon404Failure = true;
                    lastError = e;
                } finally {
                    c.disconnect();
                }
            }
            if (System.currentTimeMillis() >= deadlineMs) break;
        }
        if (localPreview() && saw404 && !sawNon404Failure) return new JSONObject();
        throw lastError != null ? lastError : new IOException();
    }
}
