package com.alice.toast;

import android.content.ClipData;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.util.DisplayMetrics;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import static com.alice.toast.CustomUiApps.Entry;

/** Pure offline feedback report builder, ZIP packer, and mail intent helper. */
final class Feedback {
    static final String EMAIL = "tusiicon@163.com";
    private static final String DOWNLOAD_BASE = "https://tusi.cc/download/";
    private static final int PREVIEW_TEXT_LIMIT = 60000;
    private static final int PREVIEW_ITEM_LIMIT = 20;

    static String downloadUrl() {
        return DOWNLOAD_BASE + Product.UPDATES;
    }

    static final class PackResult {
        final File file;
        final int missingIcons;
        PackResult(File file, int missingIcons) {
            this.file = file;
            this.missingIcons = missingIcons;
        }
    }

    private Feedback() {}

    static String entryStatus(Entry e) {
        return e.auto ? "按包名" : e.toast == null ? "待适配" : "已匹配启动类";
    }

    private static String version(Context ctx, String pkg) {
        try {
            PackageInfo info = ctx.getPackageManager().getPackageInfo(pkg, 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            return info.versionName == null ? "版本码 " + code : info.versionName;
        } catch (PackageManager.NameNotFoundException | SecurityException e) {
            return "未知";
        }
    }

    private static JSONArray signerDigests(Context ctx, String pkg) {
        JSONArray result = new JSONArray();
        try {
            PackageManager pm = ctx.getPackageManager();
            PackageInfo info = pm.getPackageInfo(pkg, Build.VERSION.SDK_INT >= 28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES);
            Signature[] signatures = Build.VERSION.SDK_INT >= 28
                    ? (info.signingInfo == null ? null : info.signingInfo.getApkContentsSigners()) : info.signatures;
            if (signatures == null) return result;
            ArrayList<String> hashes = new ArrayList<>();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Signature signature : signatures) {
                md.reset();
                byte[] digest = md.digest(signature.toByteArray());
                StringBuilder hex = new StringBuilder(64);
                for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
                hashes.add(hex.toString());
            }
            Collections.sort(hashes);
            for (String hash : hashes) result.put(hash);
        } catch (PackageManager.NameNotFoundException | RuntimeException | NoSuchAlgorithmException e) {
            return new JSONArray();
        }
        return result;
    }

    private static JSONObject describe(Context ctx, ComponentName component, String label) throws JSONException {
        String pkg = component.getPackageName();
        JSONObject item = new JSONObject()
                .put("应用", label)
                .put("包名", pkg)
                .put("启动类", component.getClassName())
                .put("版本", "未知");
        PackageManager pm = ctx.getPackageManager();
        try {
            PackageInfo info = pm.getPackageInfo(pkg, 0);
            long code = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
            item.put("版本码", code).put("版本", info.versionName == null ? "版本码 " + code : info.versionName);
            if (info.applicationInfo != null) {
                item.put("应用名称", String.valueOf(info.applicationInfo.loadLabel(pm)));
            }
            ActivityInfo activity = pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS);
            if (activity.targetActivity != null) item.put("别名目标", activity.targetActivity);
        } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
        return item;
    }

    private static Drawable launcherIcon(PackageManager pm, ComponentName component, JSONObject item)
            throws PackageManager.NameNotFoundException, JSONException {
        try {
            ActivityInfo info = pm.getActivityInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS);
            int id = info.getIconResource();
            if (id != 0) {
                try {
                    Drawable icon = pm.getResourcesForApplication(info.applicationInfo)
                            .getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null);
                    if (icon != null) {
                        item.put("图标来源", info.icon != 0 ? "启动组件资源" : "应用资源");
                        return icon;
                    }
                } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {}
            }
            item.put("图标来源", "系统加载，可能受主题影响");
            return info.loadIcon(pm);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            item.put("图标来源", "应用图标（非标准入口）");
            return pm.getApplicationIcon(component.getPackageName());
        }
    }

    private static byte[] readComponentIcon(PackageManager pm, ComponentName component, JSONObject item) {
        try {
            Drawable icon = launcherIcon(pm, component, item);
            if (icon == null) throw new IOException("图标为空");
            Bitmap bitmap = LocalIcons.render(icon, 256);
            try {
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

    static String buildReportJson(Context ctx, List<Entry> apps, List<RedrawStore.Item> redraws,
                                  Map<String, String> choices, boolean prefer) throws JSONException {
        return buildReportJson(ctx, apps, redraws, choices, prefer, Collections.emptySet());
    }

    static String buildReportJson(Context ctx, List<Entry> apps, List<RedrawStore.Item> redraws,
                                  Map<String, String> choices, boolean prefer,
                                  java.util.Set<String> enabledSeries) throws JSONException {
        JSONArray entries = new JSONArray();
        for (Entry e : apps) {
            ComponentName c = ComponentName.unflattenFromString(e.id);
            if (c == null) continue;
            entries.put(describe(ctx, c, e.label)
                    .put("签名证书SHA256", signerDigests(ctx, c.getPackageName()))
                    .put("主包匹配", entryStatus(e))
                    .put("主包图标", e.toast)
                    .put("自选方案图标", choices.getOrDefault(e.id, e.key(prefer, enabledSeries)))
                    .put("手动指定", choices.containsKey(e.id)));
        }
        JSONArray redrawArr = new JSONArray();
        for (RedrawStore.Item item : redraws) {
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
                    JSONObject desc = describe(ctx, c, item.appLabel.isEmpty() ? item.iconName : item.appLabel);
                    obj.put("包名", desc.optString("包名"));
                    obj.put("启动类", desc.optString("启动类"));
                    obj.put("版本", desc.optString("版本"));
                    obj.put("签名证书SHA256", signerDigests(ctx, c.getPackageName()));
                }
            }
            redrawArr.put(obj);
        }
        JSONObject doc = new JSONObject()
                .put("吐司版本", version(ctx, ctx.getPackageName()))
                .put("风格", Product.NAME)
                .put("风格键", Product.PREFIX)
                .put("更新标识", Product.UPDATES)
                .put("下载页", downloadUrl())
                .put("Android", Build.VERSION.RELEASE)
                .put("品牌", Build.BRAND)
                .put("入口", entries);
        if (redrawArr.length() > 0) doc.put("重绘建议", redrawArr);
        return doc.toString(2);
    }

    static String buildPreviewText(String fullReport) {
        if (fullReport.length() <= PREVIEW_TEXT_LIMIT) return fullReport;
        try {
            JSONObject doc = new JSONObject(fullReport);
            JSONArray entries = doc.optJSONArray("入口");
            if (entries == null || entries.length() <= PREVIEW_ITEM_LIMIT) return fullReport;
            JSONArray head = new JSONArray();
            for (int i = 0; i < PREVIEW_ITEM_LIMIT; i++) head.put(entries.get(i));
            JSONObject slim = new JSONObject()
                    .put("吐司版本", doc.optString("吐司版本"))
                    .put("风格", doc.optString("风格"))
                    .put("Android", doc.optString("Android"))
                    .put("品牌", doc.optString("品牌"))
                    .put("入口总数", entries.length())
                    .put("预览前项", head);
            if (doc.has("更新标识")) slim.put("更新标识", doc.optString("更新标识"));
            if (doc.has("下载页")) slim.put("下载页", doc.optString("下载页"));
            JSONArray redraws = doc.optJSONArray("重绘建议");
            if (redraws != null && redraws.length() > 0) slim.put("重绘建议", redraws);
            return slim.toString(2) + "\n\n（共 " + entries.length() + " 个入口，仅预览前 "
                    + PREVIEW_ITEM_LIMIT + " 项，完整内容将写入 ZIP。）";
        } catch (JSONException e) {
            return fullReport;
        }
    }

    static PackResult packZip(Context ctx, String report) throws Exception {
        return packZip(ctx, report, null);
    }

    static PackResult packZip(Context ctx, String report, AtomicBoolean cancelled) throws Exception {
        File dir = FeedbackProvider.directory(ctx);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建缓存目录");
        File[] old = dir.listFiles();
        if (old != null) {
            long cutoff = System.currentTimeMillis() - 86400000L;
            for (File f : old) {
                if (f.lastModified() < cutoff) f.delete();
            }
        }
        File file = File.createTempFile("feedback-", ".zip", dir);
        try {
            JSONObject data = new JSONObject(report);
            JSONArray items = data.getJSONArray("入口");
            JSONArray redraws = data.optJSONArray("重绘建议");
            int missing = 0;
            int iconIndex = 0;
            PackageManager pm = ctx.getPackageManager();
            try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
                for (int i = 0; i < items.length(); i++) {
                    if ((cancelled != null && cancelled.get()) || Thread.currentThread().isInterrupted()) {
                        throw new InterruptedIOException("已取消打包反馈");
                    }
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
                        if ((cancelled != null && cancelled.get()) || Thread.currentThread().isInterrupted()) {
                            throw new InterruptedIOException("已取消打包反馈");
                        }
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
            return new PackResult(file, missing);
        } catch (Exception e) {
            file.delete();
            throw e;
        }
    }

    static String subjectText(int appCount, int redrawCount) {
        if (appCount > 0 && redrawCount > 0) {
            return Product.NAME + "图标反馈（" + appCount + " 个入口 · " + redrawCount + " 枚重绘建议）";
        }
        if (redrawCount > 0) {
            return Product.NAME + "图标重绘建议（" + redrawCount + " 枚）";
        }
        return Product.NAME + "图标适配反馈（" + appCount + " 个入口）";
    }

    static Intent buildMailIntent(Context ctx, File file, int appCount, int redrawCount) {
        Uri uri = new Uri.Builder().scheme("content").authority(ctx.getPackageName() + ".feedback")
                .appendPath(file.getName()).build();
        String body = ((appCount > 0 && redrawCount > 0)
                ? "适配反馈、重绘建议及对应原图标见附件。"
                : redrawCount > 0 ? "图标重绘建议及对应原图标见附件。"
                : "适配反馈及所选应用的原图标见附件。")
                + "\n所属图标包：" + Product.NAME + "（" + downloadUrl() + "）";
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip")
                .putExtra(Intent.EXTRA_EMAIL, new String[]{EMAIL})
                .putExtra(Intent.EXTRA_SUBJECT, subjectText(appCount, redrawCount))
                .putExtra(Intent.EXTRA_TEXT, body)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("反馈附件", uri));
        return Intent.createChooser(send, "选择邮箱发送反馈", Updates.chosen(ctx));
    }

    static Intent buildShareZipIntent(Context ctx, Uri zipUri) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("application/zip")
                .putExtra(Intent.EXTRA_EMAIL, new String[]{EMAIL})
                .putExtra(Intent.EXTRA_SUBJECT, Product.NAME + "图标反馈")
                .putExtra(Intent.EXTRA_TEXT, "反馈 ZIP 附件，收件邮箱：" + EMAIL + "\n所属图标包：" + Product.NAME + "（" + downloadUrl() + "）")
                .putExtra(Intent.EXTRA_STREAM, zipUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("反馈附件", zipUri));
        return Intent.createChooser(send, "选择邮箱发送反馈");
    }

    static void copyZipToUri(Context ctx, File file, Uri dest) throws IOException {
        try (InputStream in = new FileInputStream(file);
             OutputStream out = ctx.getContentResolver().openOutputStream(dest, "wt")) {
            if (out == null) throw new IOException("保存位置无效");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
        file.delete();
        Updates.requested(ctx);
    }
}
