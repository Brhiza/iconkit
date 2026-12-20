package com.alice.toast;

import android.os.Build;
import iconkit.ThemeArchive.Format;
import java.util.Locale;

/** Export format metadata and request-code encoding for SAF document creation. */
enum ExportDialog {
    APK("个性版 APK · 桌面图标包", null),
    COMPAT("vivo / iQOO · ITZ 兼容", Format.ITZ_COMPAT),
    XIAOMI("小米 / Redmi · MTZ", Format.MTZ),
    HUAWEI("华为 EMUI / 鸿蒙 · HWT", Format.HWT),
    HONOR("荣耀 MagicOS · HNT", Format.HNT),
    OPPO("ColorOS · THEME", Format.COLOR),
    PNG("透明 PNG · ZIP", Format.ZIP),
    VIVO("vivo / iQOO · ITZ", Format.ITZ),
    MAGISK("Magisk 模块 · ZIP", Format.MAGISK);

    private static final int BASE = 8100;
    final String label;
    final Format format;

    ExportDialog(String label, Format format) {
        this.label = label;
        this.format = format;
    }

    static ExportDialog from(int request) {
        int i = request - BASE;
        return i >= 0 && i < values().length * 2 ? values()[i / 2] : null;
    }

    static boolean deviceOnly(int request) { return (request - BASE) % 2 == 1; }

    int requestCode(boolean deviceOnly) {
        return BASE + ordinal() * 2 + (deviceOnly ? 1 : 0);
    }

    static ExportDialog recommendedForDevice() {
        String id = ((Build.BRAND == null ? "" : Build.BRAND) + " "
                + (Build.MANUFACTURER == null ? "" : Build.MANUFACTURER)).toLowerCase(Locale.ROOT);
        if (id.contains("vivo") || id.contains("iqoo")) return VIVO;
        if (id.contains("honor")) return HONOR;
        if (id.contains("huawei")) return HUAWEI;
        if (id.contains("xiaomi") || id.contains("redmi") || id.contains("poco")) return XIAOMI;
        return APK;
    }

    String formatNote() {
        switch (this) {
            case APK:
                return "包含自动补齐和自选的包名、启动类。保存到本机后手动安装，在桌面图标包设置中选用「" + Product.CUSTOM + "」。";
            case PNG:
                return "192 × 192 透明 PNG，按包名命名，适合自行导入或混搭。";
            case MAGISK:
                return "适用于 Magisk / KernelSU / APatch，自动适配 MIUI / HyperOS、OriginOS。";
            case HUAWEI:
                return "完整主题壳（兼容 Activity 级多图应用）。放入 Huawei/Themes/ 后在「主题 → 我的」应用或混搭只选「图标」。";
            case HONOR:
                return "完整主题壳并自动控容 ≤96 MB。放入 Honor/Themes/（新版 MagicOS 可放 Download/Honor/Themes/）后在混搭中只选「图标」。";
            case XIAOMI:
                return "完整主题壳。大陆稳定版需通过设计师账号或第三方工具导入后，在「混搭 → 图标」中应用。";
            case OPPO:
                return "ColorOS 12+ 桌面可直接套用吐司 APK（无试用限制，优先推荐）。.theme 文件在部分版本有 5 分钟试用限制。";
            case VIVO:
            case COMPAT:
            default:
                return "完整主题壳（兼容 VFont / zTheme，自动控容 ≤2000 图）。新版 i主题需配合 VFont（Shizuku）等工具导入。";
        }
    }

    String scopeHint() {
        if (this == APK) return "导出期间请保持应用打开。";
        if (this == PNG || this == MAGISK) return "「仅本机应用」只打包已安装应用，体积更小；导出期间请保持应用打开。";
        return "推荐「仅本机应用」，体积更小、导入成功率更高；超出厂商上限时自动优先保留本机应用。";
    }

    String mimeType() {
        return this == APK ? "application/vnd.android.package-archive"
                : (this == PNG || this == MAGISK) ? "application/zip" : "application/octet-stream";
    }

    String suggestedFileName() {
        return Product.PREFIX
                + (this == VIVO ? "-320." : this == COMPAT ? "-192." : this == MAGISK ? "-magisk." : "-custom.")
                + (this == APK ? "apk" : format.suffix);
    }
}
