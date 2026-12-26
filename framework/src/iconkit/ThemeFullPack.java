package iconkit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;

/** Full-style cross-vendor theme module writers (wallpapers, lockscreen, launcher, systemui, settings, dialer, contacts, mms, framework). */
final class ThemeFullPack {
    static final String META_PATH = "theme/theme.json";
    static final String WALL_HOME_LIGHT = "theme/wallpaper_home_light.webp";
    static final String WALL_HOME_DARK = "theme/wallpaper_home_dark.webp";
    static final String WALL_LOCK = "theme/wallpaper_lock.webp";
    static final String WALL_LAND = "theme/wallpaper_land.webp";
    static final String GALLERY_CARD_ART = "theme/gallery_card_art.webp";
    static final String UI_BG_LIGHT = "theme/ui_window_bg_light.webp";
    static final String UI_BG_DARK = "theme/ui_window_bg_dark.webp";

    static final String[] SETTINGS_KINDS = new String[]{
            "wifi", "bt", "display", "sound", "battery", "storage", "security", "about"
    };

    static final String[] COLOR_PACKAGES = new String[]{
            "icons", "wallpaper", "lockscreen", "com.android.systemui", "com.oppo.launcher",
            "com.android.settings", "com.android.contacts", "com.android.mms", "framework-res"
    };

    private static final String[] VIVO_BACKDROP_SLOTS = new String[]{
            "launcher/icon_bg_default.png",
            "launcher/icon_bg_one.png",
            "launcher/icon_bg_two.png",
            "launcher/icon_bg_three.png",
            "launcher/icon_bg_four.png",
            "launcher/icon_bg_five.png",
            "launcher/icon_bg_six.png",
            "launcher/icon_bg_seven.png",
            "launcher/icon_border.png",
            "launcher/icon_border_two.png",
            "launcher/icon_cover.png",
    };

    private static final String[] VIVO_QS_SWITCHERS = new String[]{
            "wifi", "bt", "apn", "flashlight", "offline", "gps", "nfc", "silent_mode",
            "vibrate", "portrait", "low_power_mode", "nightmode", "eye_protection",
            "wifi_ap", "vivoshare", "zen_mode", "drivermode", "floating_ball"
    };

    private static final String[] SUPERCARD_OBF_CAM_LG_576 = new String[]{"2W.webp", "Uf.webp", "7R.webp", "yX.webp", "LT.webp", "WN.webp", "1X.webp", "3-.webp"};
    private static final String[] SUPERCARD_OBF_CAM_LG_864 = new String[]{"lm.webp", "Rl.webp", "sQ1.webp", "73.webp", "qr.webp", "8a.webp", "4-.webp", "ym.webp", "ts.webp"};
    private static final String[] SUPERCARD_OBF_CAM_LG_1152 = new String[]{"eM.webp", "rH.webp", "HE.webp", "bR.webp", "yw1.webp", "81.webp", "yI.webp"};
    private static final String[] SUPERCARD_OBF_CAM_SM_108 = new String[]{"9e.webp", "4y.webp", "kA.webp", "8B.webp", "5k.webp", "qg1.webp", "xn.webp", "EN.webp"};
    private static final String[] SUPERCARD_OBF_CAM_SM_162 = new String[]{"B5.webp", "h3.webp", "tH.webp", "hl1.webp", "ZY1.webp", "bv.webp", "F4.webp", "IK.webp"};
    private static final String[] SUPERCARD_OBF_CAM_SM_216 = new String[]{"8U.webp", "pa.webp", "-a.webp", "sM.webp", "Z7.webp", "T9.webp", "AJ.webp", "x5.webp"};
    private static final String[] SUPERCARD_OBF_PAY_LG_576 = new String[]{"0e.webp", "u_.webp", "v3.webp", "pT.webp", "PL.webp", "tG.webp", "El.webp", "TI.webp", "_D.webp", "yJ1.webp", "80.webp", "g_.webp", "RE.webp", "CA.webp", "lO.webp"};
    private static final String[] SUPERCARD_OBF_PAY_LG_864 = new String[]{"-9.webp", "Z1.webp", "G4.webp", "eh.webp", "LV.webp", "KQ.webp", "xB.webp", "1M.webp", "94.webp", "Qf.webp", "-X.webp", "d8.webp", "BJ.webp", "t7.webp", "zU.webp"};
    private static final String[] SUPERCARD_OBF_PAY_LG_1152 = new String[]{"Kh.webp", "qs1.webp", "x8.webp", "Rk.webp", "9m.webp", "ZJ.webp", "iB.webp", "qO.webp", "w1.webp", "89.webp", "U41.webp", "Mf.webp", "cz.webp", "wq.webp", "pU.webp"};
    private static final String[] SUPERCARD_OBF_PAY_SM_108_WEBP = new String[]{"3V.webp", "Y4.webp", "MT.webp", "sX.webp", "w3.webp", "E0.webp", "qv.webp", "pj.webp", "gy.webp", "uC.webp", "_K.webp", "Ib.webp", "Ex.webp"};
    private static final String[] SUPERCARD_OBF_PAY_SM_162_WEBP = new String[]{"u2.webp", "Ni.webp", "LZ.webp", "6m.webp", "yY.webp", "Rh.webp", "0V.webp", "2G.webp", "2A.webp", "Mq.webp", "ey.webp", "nT.webp", "xa.webp"};
    private static final String[] SUPERCARD_OBF_PAY_SM_216_WEBP = new String[]{"Wh.webp", "5T.webp", "eq.webp", "Ns.webp", "AV.webp", "uR.webp", "xY.webp", "6j1.webp", "ZR.webp", "0T.webp", "A5.webp", "yJ.webp", "fG.webp"};
    private static final String[] SUPERCARD_OBF_PAY_SM_108_PNG = new String[]{"K7.png", "QT.png"};
    private static final String[] SUPERCARD_OBF_PAY_SM_162_PNG = new String[]{"nZ.png", "rp.png"};
    private static final String[] SUPERCARD_OBF_PAY_SM_216_PNG = new String[]{"Nu.png", "uW.png"};
    private static final String[] SUPERCARD_OBF_MEM_576 = new String[]{"bN.webp", "Jh.webp"};
    private static final String[] SUPERCARD_OBF_STG_864 = new String[]{"jK.webp"};

    private static final String[][] POWER_MENU_MAP = new String[][]{
            {"reboot", "vivo_reboot_image.png"},
            {"shutdown", "vivo_shutdown_image.png"},
            {"sos", "vivo_shutdown_sos_button.png"},
            {"update", "vivo_shutdown_dialog_update.png"}
    };

    private static void putQsBatteryColors(LinkedHashMap<String, String> dst, ThemeArchive.FullThemeMeta m) {
        String styleKey = m.style == null ? "" : m.style.trim().toLowerCase(Locale.ROOT);
        if ("toast".equals(styleKey)) {
            dst.put("vivo_qs_battery_default_color", "#FF8C4E2B");
            dst.put("vivo_qs_battery_click_color", "#FFFFFDF9");
            dst.put("vivo_qs_battery_default_theme_bg_color", "#38C85A2B");
            dst.put("vivo_qs_battery_default_theme_fill_color", "#FF8C4E2B");
            dst.put("vivo_qs_battery_default_theme_bg_active_color", "#40FFFDF9");
            dst.put("vivo_qs_battery_default_theme_fill_active_color", "#FFC85A2B");
            dst.put("vivo_qs_battery_black_theme_bg_color", "#40F5EFE6");
            dst.put("vivo_qs_battery_black_thme_fill_color", "#FFE0B999");
            dst.put("vivo_qs_battery_black_theme_bg_active_color", "#40FFFDF9");
            dst.put("vivo_qs_battery_black_thme_fill_active_color", "#FFC85A2B");
            dst.put("vivo_qs_battery_spring_theme_bg_color", "#38C85A2B");
            dst.put("vivo_qs_battery_spring_thme_fill_color", "#FF8C4E2B");
            dst.put("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFDF9");
            dst.put("vivo_qs_battery_spring_thme_fill_active_color", "#FFC85A2B");
            dst.put("vivo_qs_battery_merge_normal_bg_color", "#38C85A2B");
            dst.put("vivo_qs_battery_merge_normal_fill_color", "#FF8C4E2B");
            dst.put("vivo_qs_battery_merge_dark_bg_color", "#40F5EFE6");
            dst.put("vivo_qs_battery_merge_dark_fill_color", "#FFE8C6A8");
            dst.put("vivo_qs_battery_merge_bg_active_color", "#40FFFDF9");
            dst.put("vivo_qs_battery_merge_fill_active_color", "#FFC85A2B");
            return;
        }
        else if ("sugar".equals(styleKey)) {
            dst.put("vivo_qs_battery_default_color", "#FFD4668C");
            dst.put("vivo_qs_battery_click_color", "#FFFFFFFF");
            dst.put("vivo_qs_battery_default_theme_bg_color", "#38E85D88");
            dst.put("vivo_qs_battery_default_theme_fill_color", "#FFD4668C");
            dst.put("vivo_qs_battery_default_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_default_theme_fill_active_color", "#FFE85D88");
            dst.put("vivo_qs_battery_black_theme_bg_color", "#40FDECF2");
            dst.put("vivo_qs_battery_black_thme_fill_color", "#FFF4B6CB");
            dst.put("vivo_qs_battery_black_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_black_thme_fill_active_color", "#FFE85D88");
            dst.put("vivo_qs_battery_spring_theme_bg_color", "#38E85D88");
            dst.put("vivo_qs_battery_spring_thme_fill_color", "#FFD4668C");
            dst.put("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_spring_thme_fill_active_color", "#FFE85D88");
            dst.put("vivo_qs_battery_merge_normal_bg_color", "#38E85D88");
            dst.put("vivo_qs_battery_merge_normal_fill_color", "#FFD4668C");
            dst.put("vivo_qs_battery_merge_dark_bg_color", "#40FDECF2");
            dst.put("vivo_qs_battery_merge_dark_fill_color", "#FFF8C4D6");
            dst.put("vivo_qs_battery_merge_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_merge_fill_active_color", "#FFE85D88");
            return;
        }
        else if ("voxel".equals(styleKey)) {
            dst.put("vivo_qs_battery_default_color", "#FF3B82F6");
            dst.put("vivo_qs_battery_click_color", "#FFFFFFFF");
            dst.put("vivo_qs_battery_default_theme_bg_color", "#382563EB");
            dst.put("vivo_qs_battery_default_theme_fill_color", "#FF3B82F6");
            dst.put("vivo_qs_battery_default_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_default_theme_fill_active_color", "#FFEA580C");
            dst.put("vivo_qs_battery_black_theme_bg_color", "#40EEF3F8");
            dst.put("vivo_qs_battery_black_thme_fill_color", "#FF93C5FD");
            dst.put("vivo_qs_battery_black_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_black_thme_fill_active_color", "#FFEA580C");
            dst.put("vivo_qs_battery_spring_theme_bg_color", "#382563EB");
            dst.put("vivo_qs_battery_spring_thme_fill_color", "#FF3B82F6");
            dst.put("vivo_qs_battery_spring_theme_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_spring_thme_fill_active_color", "#FFEA580C");
            dst.put("vivo_qs_battery_merge_normal_bg_color", "#382563EB");
            dst.put("vivo_qs_battery_merge_normal_fill_color", "#FF3B82F6");
            dst.put("vivo_qs_battery_merge_dark_bg_color", "#40EEF3F8");
            dst.put("vivo_qs_battery_merge_dark_fill_color", "#FF93C5FD");
            dst.put("vivo_qs_battery_merge_bg_active_color", "#40FFFFFF");
            dst.put("vivo_qs_battery_merge_fill_active_color", "#FFEA580C");
            return;
        }
        String offCol = m.accentSecondary;
        String offBg = withAlphaHex(m.accent, "38");
        String activeBg = withAlphaHex(m.surfaceCardLight, "40");
        String darkBg = withAlphaHex(m.surfaceLight, "40");
        String darkFill = blendHex(m.textPrimaryDark, m.accent, 0.35);
        String mergeDarkFill = blendHex(m.textPrimaryDark, m.accent, 0.28);
        dst.put("vivo_qs_battery_default_color", offCol);
        dst.put("vivo_qs_battery_click_color", m.surfaceCardLight);
        dst.put("vivo_qs_battery_default_theme_bg_color", offBg);
        dst.put("vivo_qs_battery_default_theme_fill_color", offCol);
        dst.put("vivo_qs_battery_default_theme_bg_active_color", activeBg);
        dst.put("vivo_qs_battery_default_theme_fill_active_color", m.accent);
        dst.put("vivo_qs_battery_black_theme_bg_color", darkBg);
        dst.put("vivo_qs_battery_black_thme_fill_color", darkFill);
        dst.put("vivo_qs_battery_black_theme_bg_active_color", activeBg);
        dst.put("vivo_qs_battery_black_thme_fill_active_color", m.accent);
        dst.put("vivo_qs_battery_spring_theme_bg_color", offBg);
        dst.put("vivo_qs_battery_spring_thme_fill_color", offCol);
        dst.put("vivo_qs_battery_spring_theme_bg_active_color", activeBg);
        dst.put("vivo_qs_battery_spring_thme_fill_active_color", m.accent);
        dst.put("vivo_qs_battery_merge_normal_bg_color", offBg);
        dst.put("vivo_qs_battery_merge_normal_fill_color", offCol);
        dst.put("vivo_qs_battery_merge_dark_bg_color", darkBg);
        dst.put("vivo_qs_battery_merge_dark_fill_color", mergeDarkFill);
        dst.put("vivo_qs_battery_merge_bg_active_color", activeBg);
        dst.put("vivo_qs_battery_merge_fill_active_color", m.accent);
    }

    private static byte[] readRawIfPresent(ThemeArchive.Renderer r, String relPath) throws IOException {
        return r.hasFullThemeAsset(relPath) ? r.readFullThemeAssetBytes(relPath) : null;
    }

    private static final byte[] TRANSPARENT_168_PNG = buildTransparentPng168();
    private static final byte[] FALLBACK_MASK_168_PNG = buildFallbackMaskPng168();

    private ThemeFullPack() {}

    static ThemeArchive.FullThemeMeta parseMeta(byte[] raw) {
        String text = (raw == null || raw.length == 0) ? "" : new String(raw, StandardCharsets.UTF_8);
        return new ThemeArchive.FullThemeMeta(
                readString(text, "style", "toast"),
                readString(text, "displayName", "吐司主题"),
                readColor(text, "accent", "#FFC86432"),
                readColor(text, "accentSecondary", "#FF8C5A3C"),
                readColor(text, "accentPressed", "#FFA84E24"),
                readColor(text, "surfaceLight", "#FFFAF5EE"),
                readColor(text, "surfaceDark", "#FF1E1B18"),
                readColor(text, "surfaceCardLight", "#FFFFFBF5"),
                readColor(text, "surfaceCardDark", "#FF2A2521"),
                readColor(text, "textPrimaryLight", "#FF262320"),
                readColor(text, "textPrimaryDark", "#FFF5EFE6"),
                readColor(text, "textSecondaryLight", "#FF6E655D"),
                readColor(text, "textSecondaryDark", "#FFB8ADA0"),
                readColor(text, "folderBgLight", "#CCFAF3E8"),
                readColor(text, "folderBgDark", "#CC2B2520"),
                readColor(text, "folderTextLight", "#FF2B241E"),
                readColor(text, "folderTextDark", "#FFF5EFE6"),
                readColor(text, "qsActiveBg", "#FFC86432"),
                readColor(text, "qsInactiveBgLight", "#B3E8DED0"),
                readColor(text, "qsInactiveBgDark", "#B33B342E"),
                readColor(text, "qsIconActive", "#FFFFFBF5"),
                readColor(text, "qsIconInactiveLight", "#FF4A4037"),
                readColor(text, "qsIconInactiveDark", "#FFE6DCD0"),
                readColor(text, "statusBarTintLight", "#FF262320"),
                readColor(text, "statusBarTintDark", "#FFF5EFE6"),
                readColor(text, "dialerBgLight", "#FFF6F0E6"),
                readColor(text, "dialerBgDark", "#FF1E1B18"),
                readColor(text, "dialerKeyBgLight", "#FFFFFDF9"),
                readColor(text, "dialerKeyBgDark", "#FF2D2723"),
                readColor(text, "dialerCallBtn", "#FF3E8E5A"),
                readColor(text, "mmsBubbleOut", "#FFC86432"),
                readColor(text, "mmsBubbleOutText", "#FFFFFBF5"),
                readColor(text, "mmsBubbleInLight", "#FFEDE4D7"),
                readColor(text, "mmsBubbleInDark", "#FF332C26"),
                readColor(text, "settingsBgLight", "#FFF5EFE6"),
                readColor(text, "settingsBgDark", "#FF1B1815"),
                readColor(text, "settingsCardLight", "#FFFFFDF9"),
                readColor(text, "settingsCardDark", "#FF28231F"),
                readColor(text, "clockColor", "#FFFFF8EE"),
                readColor(text, "dateColor", "#FFE8D9C5"),
                readColor(text, "hintColor", "#CCF5EDE2"),
                readColor(text, "pillFill", "#B82A221C"),
                readColor(text, "pillBorder", "#80E6D7C3"),
                readInt(text, "pillRadius", 22),
                readFloat(text, "clockYRatio", 0.19f),
                readInt(text, "clockSize", 138),
                readInt(text, "dateSize", 34),
                readBool(text, "antiAlias", true),
                readString(text, "unlockHint", "上滑解锁"),
                readString(text, "styleVariant", "skeuo"),
                readInt(text, "folderCornerRadius", 22),
                readColor(text, "indicatorActive", "#FFC86432"),
                readColor(text, "indicatorInactive", "#80C7B9A8")
        );
    }

    private static String readString(String json, String key, String fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"([^\"]*)\"");
        Matcher m = p.matcher(json);
        return m.find() ? m.group(1) : fallback;
    }

    private static String readColor(String json, String key, String fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"(#[0-9A-Fa-f]{6,8})\"");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        String raw = m.group(1).toUpperCase(Locale.ROOT);
        if (raw.length() == 7) return "#FF" + raw.substring(1);
        return raw.length() == 9 ? raw : fallback;
    }

    private static int readInt(String json, String key, int fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?[0-9]+)");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        try { return Integer.parseInt(m.group(1)); } catch (NumberFormatException ignored) { return fallback; }
    }

    private static float readFloat(String json, String key, float fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        try { return Float.parseFloat(m.group(1)); } catch (NumberFormatException ignored) { return fallback; }
    }

    private static boolean readBool(String json, String key, boolean fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)");
        Matcher m = p.matcher(json);
        return m.find() ? "true".equals(m.group(1)) : fallback;
    }

    private static void checkCancel(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled != null && cancelled.getAsBoolean()) {
            throw new InterruptedIOException("已取消导出");
        }
    }

    private static String xmlEsc(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': out.append("&amp;"); break;
                case '<': out.append("&lt;"); break;
                case '>': out.append("&gt;"); break;
                case '"': out.append("&quot;"); break;
                case '\'': out.append("&apos;"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }

    private static String colorXmlDoc(String rootTag, LinkedHashMap<String, String> colors) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<").append(rootTag).append(">\n");
        for (Map.Entry<String, String> e : colors.entrySet()) {
            sb.append("  <color name=\"").append(e.getKey()).append("\">").append(e.getValue()).append("</color>\n");
        }
        sb.append("</").append(rootTag).append(">\n");
        return sb.toString();
    }

    private static byte[] renderAsset(ThemeArchive.Renderer r, String relPath, int w, int h, boolean png) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(png ? 32768 : 65536);
        r.themeImage(relPath, w, h, png, out);
        return out.toByteArray();
    }

    private static String withAlphaHex(String argbHex, String alphaHex) {
        String h = argbHex.startsWith("#") ? argbHex.substring(1) : argbHex;
        h = h.toUpperCase(Locale.ROOT);
        String rgb = h.length() == 8 ? h.substring(2) : h;
        return "#" + alphaHex.toUpperCase(Locale.ROOT) + rgb;
    }

    private static String blendHex(String baseHex, String tintHex, double ratio) {
        int[] base = parseArgb(baseHex);
        int[] tint = parseArgb(tintHex);
        int r = Math.max(0, Math.min(255, (int) Math.floor(base[0] + (tint[0] - base[0]) * ratio + 0.5)));
        int g = Math.max(0, Math.min(255, (int) Math.floor(base[1] + (tint[1] - base[1]) * ratio + 0.5)));
        int b = Math.max(0, Math.min(255, (int) Math.floor(base[2] + (tint[2] - base[2]) * ratio + 0.5)));
        return String.format(Locale.ROOT, "#%02X%02X%02X%02X", base[3], r, g, b);
    }

    private static int[] parseArgb(String hex) {
        String h = hex.startsWith("#") ? hex.substring(1) : hex;
        if (h.length() == 8) {
            return new int[]{
                    Integer.parseInt(h.substring(2, 4), 16),
                    Integer.parseInt(h.substring(4, 6), 16),
                    Integer.parseInt(h.substring(6, 8), 16),
                    Integer.parseInt(h.substring(0, 2), 16)
            };
        }
        return new int[]{
                Integer.parseInt(h.substring(0, 2), 16),
                Integer.parseInt(h.substring(2, 4), 16),
                Integer.parseInt(h.substring(4, 6), 16),
                255
        };
    }

    private static String vivoThemeValuesXml(
            LinkedHashMap<String, String> colors,
            LinkedHashMap<String, String> drawables,
            LinkedHashMap<String, String> dimens,
            LinkedHashMap<String, List<String>> arrays
    ) {
        return vivoThemeValuesXml(colors, drawables, dimens, arrays, null);
    }

    private static String vivoThemeValuesXml(
            LinkedHashMap<String, String> colors,
            LinkedHashMap<String, String> drawables,
            LinkedHashMap<String, String> dimens,
            LinkedHashMap<String, List<String>> arrays,
            LinkedHashMap<String, Boolean> bools
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<vivo_theme_values>\n");
        if (bools != null) {
            for (Map.Entry<String, Boolean> e : bools.entrySet()) {
                sb.append("  <bool name=\"").append(e.getKey()).append("\">")
                        .append(Boolean.TRUE.equals(e.getValue()) ? "true" : "false").append("</bool>\n");
            }
        }
        if (dimens != null) {
            for (Map.Entry<String, String> e : dimens.entrySet()) {
                sb.append("  <dimen name=\"").append(e.getKey()).append("\">").append(e.getValue()).append("</dimen>\n");
            }
        }
        if (drawables != null) {
            for (Map.Entry<String, String> e : drawables.entrySet()) {
                sb.append("  <drawable name=\"").append(e.getKey()).append("\">").append(e.getValue()).append("</drawable>\n");
            }
        }
        if (colors != null) {
            for (Map.Entry<String, String> e : colors.entrySet()) {
                sb.append("  <color name=\"").append(e.getKey()).append("\">").append(e.getValue()).append("</color>\n");
            }
        }
        if (arrays != null) {
            for (Map.Entry<String, List<String>> e : arrays.entrySet()) {
                sb.append("  <array name=\"").append(e.getKey()).append("\">\n");
                for (String item : e.getValue()) {
                    sb.append("    <item>").append(item).append("</item>\n");
                }
                sb.append("  </array>\n");
            }
        }
        sb.append("</vivo_theme_values>\n");
        return sb.toString();
    }

    private static byte[] buildNpTcChunk(int[] xDivs, int[] yDivs, int[] colors, int padL, int padR, int padT, int padB) {
        int len = 32 + (xDivs.length + yDivs.length + colors.length) * 4;
        byte[] out = new byte[len];
        out[0] = 0;
        out[1] = (byte) xDivs.length;
        out[2] = (byte) yDivs.length;
        out[3] = (byte) colors.length;
        putIntBe(out, 12, padL);
        putIntBe(out, 16, padR);
        putIntBe(out, 20, padT);
        putIntBe(out, 24, padB);
        int off = 32;
        for (int v : xDivs) { putIntBe(out, off, v); off += 4; }
        for (int v : yDivs) { putIntBe(out, off, v); off += 4; }
        for (int v : colors) { putIntBe(out, off, v); off += 4; }
        return out;
    }

    private static byte[] injectNpTcAfterIhdr(byte[] pngBytes, byte[] nptcData) {
        if (pngBytes == null || pngBytes.length < 33 || pngBytes[0] != (byte) 0x89 || pngBytes[1] != 0x50) {
            throw new IllegalArgumentException("无效 PNG 数据，无法注入 npTc 块");
        }
        int ihdrLen = ((pngBytes[8] & 0xFF) << 24) | ((pngBytes[9] & 0xFF) << 16)
                | ((pngBytes[10] & 0xFF) << 8) | (pngBytes[11] & 0xFF);
        int insertAt = 8 + 12 + ihdrLen;
        ByteArrayOutputStream out = new ByteArrayOutputStream(pngBytes.length + nptcData.length + 12);
        out.write(pngBytes, 0, insertAt);
        writeChunk(out, "npTc", nptcData);
        out.write(pngBytes, insertAt, pngBytes.length - insertAt);
        return out.toByteArray();
    }

    static byte[] injectFullStretchNpTc(byte[] pngBytes, int w, int h) {
        return injectNpTcAfterIhdr(pngBytes, buildNpTcChunk(new int[]{0, w}, new int[]{0, h}, new int[]{1}, 0, 0, 0, 0));
    }

    private static byte[] encodeCompiledNinePatchPng(int w, int h, byte[] rgba,
                                                     int sx0, int sx1, int sy0, int sy1,
                                                     int px0, int px1, int py0, int py1) {
        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++) {
            System.arraycopy(rgba, y * w * 4, raw, y * (1 + w * 4) + 1, w * 4);
        }
        int x0 = Math.max(0, Math.min(w - 1, sx0));
        int x1 = Math.max(x0 + 1, Math.min(w, sx1 + 1));
        int y0 = Math.max(0, Math.min(h - 1, sy0));
        int y1 = Math.max(y0 + 1, Math.min(h, sy1 + 1));
        int nx = (x0 > 0 ? 1 : 0) + 1 + (x1 < w ? 1 : 0);
        int ny = (y0 > 0 ? 1 : 0) + 1 + (y1 < h ? 1 : 0);
        int[] colors = new int[nx * ny];
        Arrays.fill(colors, 1);
        int padL = Math.max(0, px0);
        int padR = Math.max(0, w - 1 - px1);
        int padT = Math.max(0, py0);
        int padB = Math.max(0, h - 1 - py1);
        return injectNpTcAfterIhdr(encodeRgbaPng(w, h, raw),
                buildNpTcChunk(new int[]{x0, x1}, new int[]{y0, y1}, colors, padL, padR, padT, padB));
    }

    private static byte[] encodeNinePatchPng(int w, int h, byte[] rgba,
                                             int sx0, int sx1, int sy0, int sy1,
                                             int px0, int px1, int py0, int py1) {
        int nw = w + 2;
        int nh = h + 2;
        byte[] raw = new byte[nh * (1 + nw * 4)];
        for (int y = 0; y < h; y++) {
            int rowBase = (y + 1) * (1 + nw * 4) + 1;
            System.arraycopy(rgba, y * w * 4, raw, rowBase + 4, w * 4);
        }
        // Top row stretch bar
        int topRow = 1;
        for (int x = Math.max(0, sx0); x <= Math.min(w - 1, sx1); x++) {
            int off = topRow + (x + 1) * 4;
            raw[off + 3] = (byte) 255;
        }
        // Left col stretch bar
        for (int y = Math.max(0, sy0); y <= Math.min(h - 1, sy1); y++) {
            int off = (y + 1) * (1 + nw * 4) + 1;
            raw[off + 3] = (byte) 255;
        }
        // Bottom row content padding bar
        int botRow = (nh - 1) * (1 + nw * 4) + 1;
        for (int x = Math.max(0, px0); x <= Math.min(w - 1, px1); x++) {
            int off = botRow + (x + 1) * 4;
            raw[off + 3] = (byte) 255;
        }
        // Right col content padding bar
        for (int y = Math.max(0, py0); y <= Math.min(h - 1, py1); y++) {
            int off = (y + 1) * (1 + nw * 4) + 1 + (nw - 1) * 4;
            raw[off + 3] = (byte) 255;
        }
        return encodeRgbaPng(nw, nh, raw);
    }

    private static int[] lightenArgb(int[] c, double amt) {
        return new int[]{
                Math.min(255, (int) Math.round(c[0] + (255 - c[0]) * amt)),
                Math.min(255, (int) Math.round(c[1] + (255 - c[1]) * amt)),
                Math.min(255, (int) Math.round(c[2] + (255 - c[2]) * amt)),
                c[3]
        };
    }

    private static int[] darkenArgb(int[] c, double amt) {
        return new int[]{
                Math.max(0, (int) Math.round(c[0] * (1.0 - amt))),
                Math.max(0, (int) Math.round(c[1] * (1.0 - amt))),
                Math.max(0, (int) Math.round(c[2] * (1.0 - amt))),
                c[3]
        };
    }

    private static byte[] renderImageNinePatch(ThemeArchive.Renderer r, String relPath, int w, int h, String fallbackHex) throws IOException {
        if (r.hasFullThemeAsset(relPath)) {
            byte[] rendered = r.themeImageNinePatch(relPath, w, h);
            if (rendered != null && rendered.length > 0) return rendered;
        }
        return renderSolidNinePatch(Math.min(w, 64), Math.min(h, 96), fallbackHex, null, null);
    }

    private static byte[] renderImageCompiledNinePatch(ThemeArchive.Renderer r, String relPath, int w, int h, String fallbackHex) throws IOException {
        if (r.hasFullThemeAsset(relPath)) {
            byte[] rendered = r.themeImageCompiledNinePatch(relPath, w, h);
            if (rendered != null && rendered.length > 0) return rendered;
        }
        return renderSolidNinePatchPair(Math.min(w, 64), Math.min(h, 96), fallbackHex, null, null)[1];
    }

    private static byte[] encodeSolidRgbaPng(int w, int h, String fillHex) {
        int[] col = parseArgb(fillHex);
        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++) {
            int rowStart = y * (1 + w * 4) + 1;
            for (int x = 0; x < w; x++) {
                int off = rowStart + x * 4;
                raw[off] = (byte) col[0];
                raw[off + 1] = (byte) col[1];
                raw[off + 2] = (byte) col[2];
                raw[off + 3] = (byte) col[3];
            }
        }
        return encodeRgbaPng(w, h, raw);
    }

    private static byte[] encodeTransparentPng(int w, int h) {
        return encodeRgbaPng(w, h, new byte[h * (1 + w * 4)]);
    }

    private static byte[] encodeRoundedMaskPng(int w, int h, int pad, int radius) {
        byte[] raw = new byte[h * (1 + w * 4)];
        for (int y = 0; y < h; y++) {
            int rowStart = y * (1 + w * 4) + 1;
            double py = y + 0.5;
            for (int x = 0; x < w; x++) {
                double px = x + 0.5;
                int a = roundedRectAlpha(px, py, pad, pad, w - pad, h - pad, radius);
                raw[rowStart + x * 4 + 3] = (byte) a;
            }
        }
        return encodeRgbaPng(w, h, raw);
    }

    private static byte[][] renderCleanBarPair(int w, int h, String fillHex, String dividerHex, boolean bottomBar) {
        int[] fill = parseArgb(fillHex);
        int[] div = dividerHex != null ? parseArgb(dividerHex) : fill;
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            boolean useDiv = dividerHex != null && (bottomBar ? y == 0 : y == h - 1);
            int[] col = useDiv ? div : fill;
            for (int x = 0; x < w; x++) {
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        int sx0 = Math.max(0, w / 2 - 2), sx1 = Math.min(w - 1, w / 2 + 2);
        int sy0 = Math.max(0, h / 2 - 2), sy1 = Math.min(h - 1, h / 2 + 2);
        byte[] src9 = encodeNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        byte[] cmp9 = encodeCompiledNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        return new byte[][]{src9, cmp9};
    }

    private static byte[][] renderSoftPillPair(int w, int h, String fillHex, String hairlineHex, int radius) {
        int[] fill = parseArgb(fillHex);
        int[] hair = parseArgb(hairlineHex);
        double r = Math.min(radius, Math.min(w, h) / 2.0);
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            double py = y + 0.5;
            for (int x = 0; x < w; x++) {
                double px = x + 0.5;
                int a = roundedRectAlpha(px, py, 0.0, 0.0, w, h, r);
                if (a == 0) continue;
                int innerA = roundedRectAlpha(px, py, 1.5, 1.5, w - 1.5, h - 1.5, Math.max(0.0, r - 1.5));
                int[] col = innerA == 0 ? hair : fill;
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        int sx0 = Math.max(0, w / 2 - 2), sx1 = Math.min(w - 1, w / 2 + 2);
        int sy0 = Math.max(0, h / 2 - 2), sy1 = Math.min(h - 1, h / 2 + 2);
        byte[] src9 = encodeNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 20, w - 21, 10, h - 11);
        byte[] cmp9 = encodeCompiledNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 20, w - 21, 10, h - 11);
        return new byte[][]{src9, cmp9};
    }

    private static boolean pointInPoly(double px, double py, double[][] poly) {
        boolean inside = false;
        int n = poly.length;
        int j = n - 1;
        for (int i = 0; i < n; i++) {
            double xi = poly[i][0], yi = poly[i][1];
            double xj = poly[j][0], yj = poly[j][1];
            if ((yi > py) != (yj > py) && px < (xj - xi) * (py - yi) / Math.max(1e-9, yj - yi) + xi) {
                inside = !inside;
            }
            j = i;
        }
        return inside;
    }

    private static byte[] buildCraftedCardRgba(int w, int h, String fillHex, String borderHex,
                                               int[] hi, int[] sh,
                                               int radius, String variant, int borderW) {
        int[] fill = parseArgb(fillHex);
        int[] border = parseArgb(borderHex);
        double r = "voxel".equals(variant) ? 0.0 : Math.min(radius, Math.min(w, h) / 2.0);
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            double py = y + 0.5;
            for (int x = 0; x < w; x++) {
                double px = x + 0.5;
                int a;
                boolean onBorder;
                boolean onShadow;
                boolean onHi;
                if ("voxel".equals(variant) && radius >= 4) {
                    int step = Math.min(4, Math.max(2, radius));
                    boolean inCorner = (x < step || x >= w - step) && (y < step || y >= h - step);
                    a = inCorner ? 0 : 255;
                    onBorder = a > 0 && (
                            x < borderW || x >= w - borderW || y < borderW || y >= h - borderW
                                    || ((x < step + borderW || x >= w - step - borderW)
                                    && (y < step + borderW || y >= h - step - borderW))
                    );
                    onShadow = a > 0 && !onBorder && y >= h - borderW - 4;
                    onHi = a > 0 && !onBorder && y < borderW + 2;
                } else {
                    a = roundedRectAlpha(px, py, 0.0, 0.0, w, h, r);
                    int innerA = borderW > 0
                            ? roundedRectAlpha(px, py, borderW, borderW, w - borderW, h - borderW, Math.max(0.0, r - borderW))
                            : a;
                    onBorder = a > 0 && innerA == 0;
                    onShadow = a > 0 && !onBorder && y >= h - borderW - 2;
                    onHi = a > 0 && !onBorder && y < borderW + 2;
                }
                if (a == 0) continue;
                int[] col = onBorder ? border : (onShadow ? sh : (onHi ? hi : fill));
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        return rgba;
    }

    private static byte[] renderCraftedCardNinePatch(int w, int h, String fillHex, String borderHex,
                                                     int[] hi, int[] sh,
                                                     int radius, String variant, int borderW, int padX, int padY) {
        byte[] rgba = buildCraftedCardRgba(w, h, fillHex, borderHex, hi, sh, radius, variant, borderW);
        int cx = w / 2;
        int cy = h / 2;
        return encodeNinePatchPng(
                w, h, rgba,
                Math.max(0, cx - 2), Math.min(w - 1, cx + 2),
                Math.max(0, cy - 2), Math.min(h - 1, cy + 2),
                Math.min(padX, cx), Math.max(cx, w - 1 - padX),
                Math.min(padY, cy), Math.max(cy, h - 1 - padY)
        );
    }

    private static byte[] renderCardNinePatch(int w, int h, String fillHex, String borderHex,
                                              int radius, String variant, int borderW, int padX, int padY) {
        int[] fill = parseArgb(fillHex);
        int[] hi = lightenArgb(fill, 0.45);
        int[] sh = darkenArgb(fill, "voxel".equals(variant) ? 0.14 : ("sugar".equals(variant) ? 0.06 : 0.08));
        return renderCraftedCardNinePatch(w, h, fillHex, borderHex, hi, sh, radius, variant, borderW, padX, padY);
    }

    private static byte[][] renderCardNinePatchPair(int w, int h, String fillHex, String borderHex,
                                                    int radius, String variant, int borderW, int padX, int padY) {
        int[] fill = parseArgb(fillHex);
        int[] hi = lightenArgb(fill, 0.45);
        int[] sh = darkenArgb(fill, "voxel".equals(variant) ? 0.14 : ("sugar".equals(variant) ? 0.06 : 0.08));
        byte[] rgba = buildCraftedCardRgba(w, h, fillHex, borderHex, hi, sh, radius, variant, borderW);
        int cx = w / 2;
        int cy = h / 2;
        int sx0 = Math.max(0, cx - 2), sx1 = Math.min(w - 1, cx + 2);
        int sy0 = Math.max(0, cy - 2), sy1 = Math.min(h - 1, cy + 2);
        byte[] uncompiled = encodeNinePatchPng(
                w, h, rgba, sx0, sx1, sy0, sy1,
                Math.min(padX, cx), Math.max(cx, w - 1 - padX),
                Math.min(padY, cy), Math.max(cy, h - 1 - padY)
        );
        byte[] compiled = encodeCompiledNinePatchPng(
                w, h, rgba, sx0, sx1, sy0, sy1,
                Math.min(padX, cx), Math.max(cx, w - 1 - padX),
                Math.min(padY, cy), Math.max(cy, h - 1 - padY)
        );
        return new byte[][]{uncompiled, compiled};
    }

    private static byte[] buildTitlebarRgba(int w, int h, String fillHex, String accentHex,
                                            String borderHex, String variant, boolean bottomBar) {
        int[] fill = parseArgb(fillHex);
        int[] accent = parseArgb(accentHex);
        int[] border = parseArgb(borderHex);
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int[] col = fill;
                if ("voxel".equals(variant)) {
                    boolean edgeY = bottomBar ? (y < 4) : (y >= h - 4);
                    boolean subY = bottomBar ? (y >= 4 && y < 6) : (y >= h - 6 && y < h - 4);
                    if (edgeY) {
                        col = ((x / 8) % 2 == 0) ? accent : border;
                    } else if (subY) {
                        col = darkenArgb(fill, 0.10);
                    }
                } else if ("skeuo".equals(variant)) {
                    boolean edgeY = bottomBar ? (y < 2) : (y >= h - 2);
                    boolean stitchY = bottomBar ? (y >= 5 && y < 7) : (y >= h - 7 && y < h - 5);
                    if (edgeY) {
                        col = border;
                    } else if (stitchY && (x % 8) < 4) {
                        col = new int[]{accent[0], accent[1], accent[2], 145};
                    }
                } else {
                    boolean edgeY = bottomBar ? (y < 3) : (y >= h - 3);
                    if (edgeY) {
                        col = ((bottomBar && y == 0) || (!bottomBar && y == h - 1))
                                ? new int[]{accent[0], accent[1], accent[2], 96}
                                : lightenArgb(accent, 0.55);
                    }
                }
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        return rgba;
    }

    private static byte[] renderTitlebarNinePatch(int w, int h, String fillHex, String accentHex,
                                                  String borderHex, String variant, boolean bottomBar) {
        byte[] rgba = buildTitlebarRgba(w, h, fillHex, accentHex, borderHex, variant, bottomBar);
        int cx = w / 2;
        int cy = h / 2;
        return encodeNinePatchPng(
                w, h, rgba,
                Math.max(0, cx - 2), Math.min(w - 1, cx + 2),
                Math.max(0, cy - 2), Math.min(h - 1, cy + 2),
                0, w - 1, 0, h - 1
        );
    }

    private static byte[][] renderTitlebarNinePatchPair(int w, int h, String fillHex, String accentHex,
                                                        String borderHex, String variant, boolean bottomBar) {
        byte[] rgba = buildTitlebarRgba(w, h, fillHex, accentHex, borderHex, variant, bottomBar);
        int cx = w / 2;
        int cy = h / 2;
        int sx0 = Math.max(0, cx - 2), sx1 = Math.min(w - 1, cx + 2);
        int sy0 = Math.max(0, cy - 2), sy1 = Math.min(h - 1, cy + 2);
        byte[] src9 = encodeNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        byte[] cmp9 = encodeCompiledNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        return new byte[][]{src9, cmp9};
    }

    private static byte[][] renderSolidNinePatchPair(int w, int h, String fillHex, String topLineHex, String botLineHex) {
        int[] fill = parseArgb(fillHex);
        int[] topC = topLineHex != null ? parseArgb(topLineHex) : fill;
        int[] botC = botLineHex != null ? parseArgb(botLineHex) : fill;
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            int[] col = (topLineHex != null && y < 2) ? topC : ((botLineHex != null && y >= h - 2) ? botC : fill);
            for (int x = 0; x < w; x++) {
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        int cx = w / 2;
        int cy = h / 2;
        int sx0 = Math.max(0, cx - 2), sx1 = Math.min(w - 1, cx + 2);
        int sy0 = Math.max(0, cy - 2), sy1 = Math.min(h - 1, cy + 2);
        byte[] src9 = encodeNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        byte[] cmp9 = encodeCompiledNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        return new byte[][]{src9, cmp9};
    }

    private static byte[][] renderTransparentNinePatchPair(int w, int h) {
        byte[] rgba = new byte[w * h * 4];
        int cx = w / 2;
        int cy = h / 2;
        int sx0 = Math.max(0, cx - 2), sx1 = Math.min(w - 1, cx + 2);
        int sy0 = Math.max(0, cy - 2), sy1 = Math.min(h - 1, cy + 2);
        byte[] src9 = encodeNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        byte[] cmp9 = encodeCompiledNinePatchPng(w, h, rgba, sx0, sx1, sy0, sy1, 0, w - 1, 0, h - 1);
        return new byte[][]{src9, cmp9};
    }

    private static byte[] renderSolidNinePatch(int w, int h, String fillHex, String topLineHex, String botLineHex) {
        int[] fill = parseArgb(fillHex);
        int[] topC = topLineHex != null ? parseArgb(topLineHex) : fill;
        int[] botC = botLineHex != null ? parseArgb(botLineHex) : fill;
        byte[] rgba = new byte[w * h * 4];
        for (int y = 0; y < h; y++) {
            int[] col = (topLineHex != null && y < 2) ? topC : ((botLineHex != null && y >= h - 2) ? botC : fill);
            for (int x = 0; x < w; x++) {
                int off = (y * w + x) * 4;
                rgba[off] = (byte) col[0];
                rgba[off + 1] = (byte) col[1];
                rgba[off + 2] = (byte) col[2];
                rgba[off + 3] = (byte) col[3];
            }
        }
        int cx = w / 2;
        int cy = h / 2;
        return encodeNinePatchPng(
                w, h, rgba,
                Math.max(0, cx - 2), Math.min(w - 1, cx + 2),
                Math.max(0, cy - 2), Math.min(h - 1, cy + 2),
                0, w - 1, 0, h - 1
        );
    }

    private static double[][] boltPoly(double cxB, double cyB, double scB) {
        return new double[][]{
                {cxB + 2.2 * scB, cyB - 9.5 * scB},
                {cxB - 5.2 * scB, cyB + 0.8 * scB},
                {cxB - 0.3 * scB, cyB + 0.8 * scB},
                {cxB - 2.4 * scB, cyB + 9.5 * scB},
                {cxB + 5.2 * scB, cyB - 1.1 * scB},
                {cxB + 0.4 * scB, cyB - 1.1 * scB}
        };
    }

    private static byte[] renderVivoBattery(int level, boolean white, boolean charging, boolean engineCharge,
                                            String kind, ThemeArchive.FullThemeMeta m) {
        int scale = 4;
        boolean isCharge = charging || "charge".equals(kind) || "engine".equals(kind)
                || "flash".equals(kind) || "percent_in_charge".equals(kind) || "save_charge".equals(kind);
        boolean isDoubleBolt = engineCharge || "engine".equals(kind) || "flash".equals(kind);
        boolean isPercentIn = "percent_in".equals(kind) || "percent_in_charge".equals(kind);
        boolean isSave = "save".equals(kind) || "save_charge".equals(kind);
        int w, h;
        if ("flash".equals(kind)) {
            w = 112; h = 30;
        } else if (isDoubleBolt) {
            w = 108; h = 30;
        } else if ("percent_in".equals(kind)) {
            w = 72; h = 30;
        } else if (isCharge) {
            w = 96; h = 30;
        } else {
            w = 72; h = 30;
        }
        String variant = m.styleVariant;
        double bodyR = "voxel".equals(variant) ? 2.0 : 5.0;
        double fillR = "voxel".equals(variant) ? 1.0 : 2.2;
        double strokeW = 1.8;
        double bx0 = 2.5, by0 = 4.0, bx1 = 62.5, by1 = h - 4.0;
        int[] stroke = white ? new int[]{255, 255, 255, 255} : new int[]{38, 30, 24, 255};
        int[] trough = white ? new int[]{255, 255, 255, 52} : new int[]{38, 30, 24, 28};
        int[] baseFill;
        if (white) {
            baseFill = new int[]{255, 255, 255, isPercentIn ? 112 : 255};
        } else if (isSave) {
            baseFill = new int[]{212, 138, 43, 255};
        } else if ("flash".equals(kind)) {
            baseFill = new int[]{217, 107, 39, 255};
        } else if ("engine".equals(kind) || engineCharge) {
            baseFill = new int[]{212, 138, 43, 255};
        } else if (isCharge) {
            baseFill = new int[]{59, 154, 96, isPercentIn ? 124 : 255};
        } else if (level <= 3) {
            baseFill = new int[]{201, 74, 56, isPercentIn ? 124 : 255};
        } else {
            int[] txt = parseArgb(m.textPrimaryLight);
            baseFill = new int[]{txt[0], txt[1], txt[2], isPercentIn ? 108 : 255};
        }
        int[] boltCol = white ? stroke
                : ("flash".equals(kind) ? new int[]{217, 107, 39, 255}
                : (("engine".equals(kind) || engineCharge) ? new int[]{212, 138, 43, 255}
                : new int[]{59, 154, 96, 255}));
        List<double[][]> boltPolys = new ArrayList<>(2);
        if (isCharge) {
            boltPolys.add(boltPoly(82.0, h / 2.0, 1.0));
            if (isDoubleBolt) {
                boltPolys.add(boltPoly("flash".equals(kind) ? 98.0 : 96.5, h / 2.0, 0.92));
            }
        }
        double ratio = (level + 1) / 20.0;
        double ix0 = bx0 + strokeW + 1.5, iy0 = by0 + strokeW + 1.5;
        double ix1 = bx1 - strokeW - 1.5, iy1 = by1 - strokeW - 1.5;
        double fillX1 = ix0 + Math.max(2.2, (ix1 - ix0) * ratio);
        double nubX0 = bx1 + 1.5, nubY0 = h / 2.0 - 4.2, nubX1 = bx1 + 4.8, nubY1 = h / 2.0 + 4.2;

        int sw = w * scale, sh = h * scale;
        byte[] hi = new byte[sw * sh * 4];
        double invS = 1.0 / scale;
        for (int sy = 0; sy < sh; sy++) {
            double py = (sy + 0.5) * invS;
            int rowOff = sy * sw * 4;
            for (int sx = 0; sx < sw; sx++) {
                double pxF = (sx + 0.5) * invS;
                int[] col = null;
                boolean inOuter = roundedRectAlpha(pxF, py, bx0, by0, bx1, by1, bodyR) > 0;
                boolean inInner = roundedRectAlpha(pxF, py, bx0 + strokeW, by0 + strokeW, bx1 - strokeW, by1 - strokeW,
                        Math.max(0.0, bodyR - strokeW)) > 0;
                if (inOuter && !inInner) {
                    col = stroke;
                } else if (roundedRectAlpha(pxF, py, nubX0, nubY0, nubX1, nubY1, 1.8) > 0) {
                    col = stroke;
                } else if (inInner) {
                    col = trough;
                    if (pxF >= ix0 && pxF <= fillX1 && py >= iy0 && py <= iy1
                            && !("voxel".equals(variant) && (((int) (pxF - ix0)) % 7 == 6))
                            && roundedRectAlpha(pxF, py, ix0, iy0, fillX1, iy1, fillR) > 0) {
                        col = baseFill;
                    }
                } else if (!boltPolys.isEmpty()) {
                    for (double[][] poly : boltPolys) {
                        if (pointInPoly(pxF, py, poly)) {
                            col = boltCol;
                            break;
                        }
                    }
                }
                if (col != null) {
                    int i = rowOff + sx * 4;
                    hi[i] = (byte) col[0];
                    hi[i + 1] = (byte) col[1];
                    hi[i + 2] = (byte) col[2];
                    hi[i + 3] = (byte) col[3];
                }
            }
        }
        // Exact 4x4 premultiplied-alpha box downsample to avoid straight-alpha halos.
        byte[] raw = new byte[h * (1 + w * 4)];
        double invSamples = 1.0 / (scale * scale);
        for (int y = 0; y < h; y++) {
            int outRow = y * (1 + w * 4) + 1;
            for (int x = 0; x < w; x++) {
                double sr = 0.0, sg = 0.0, sb = 0.0, sa = 0.0;
                for (int dy = 0; dy < scale; dy++) {
                    int hiRow = (y * scale + dy) * sw * 4;
                    for (int dx = 0; dx < scale; dx++) {
                        int i = hiRow + (x * scale + dx) * 4;
                        double a = (hi[i + 3] & 0xFF) / 255.0;
                        sr += (hi[i] & 0xFF) * a;
                        sg += (hi[i + 1] & 0xFF) * a;
                        sb += (hi[i + 2] & 0xFF) * a;
                        sa += a;
                    }
                }
                double pa = sa * invSamples;
                int off = outRow + x * 4;
                if (pa > 1e-4) {
                    raw[off] = (byte) Math.min(255, Math.max(0, (int) Math.round((sr * invSamples) / pa)));
                    raw[off + 1] = (byte) Math.min(255, Math.max(0, (int) Math.round((sg * invSamples) / pa)));
                    raw[off + 2] = (byte) Math.min(255, Math.max(0, (int) Math.round((sb * invSamples) / pa)));
                    raw[off + 3] = (byte) Math.min(255, Math.max(0, (int) Math.round(pa * 255.0)));
                }
            }
        }
        return encodeRgbaPng(w, h, raw);
    }

    private static byte[] buildNestedZipBytes(File tempDir, LinkedHashMap<String, byte[]> files,
                                              BooleanSupplier cancelled) throws IOException {
        checkCancel(cancelled);
        File tmp = tempDir == null
                ? File.createTempFile("toast-sub-", ".zip")
                : File.createTempFile("toast-sub-", ".zip", tempDir);
        try {
            try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(tmp), 32768)) {
                ThemeZip mz = new ThemeZip(bos);
                mz.setCancelled(cancelled);
                try {
                    for (Map.Entry<String, byte[]> e : files.entrySet()) {
                        checkCancel(cancelled);
                        String path = e.getKey();
                        if (!mz.putBytes(path, e.getValue(), path.endsWith(".xml"))) {
                            throw new IOException("无法写入嵌套主题文件：" + path);
                        }
                    }
                    mz.finish();
                } catch (Throwable t) {
                    mz.abort();
                    throw t;
                } finally {
                    mz.close();
                }
            }
            return java.nio.file.Files.readAllBytes(tmp.toPath());
        } finally {
            tmp.delete();
        }
    }

    private static void putNestedZip(ThemeZip outer, String moduleName, File tempDir,
                                     LinkedHashMap<String, byte[]> files,
                                     BooleanSupplier cancelled) throws IOException {
        checkCancel(cancelled);
        File tmp = tempDir == null
                ? File.createTempFile("toast-mod-", ".zip")
                : File.createTempFile("toast-mod-", ".zip", tempDir);
        try {
            CRC32 crc = new CRC32();
            CheckedOutputStream checked = new CheckedOutputStream(
                    new BufferedOutputStream(new FileOutputStream(tmp), 32768), crc);
            ThemeZip mz = new ThemeZip(checked);
            mz.setCancelled(cancelled);
            if ("com.vivo.card".equals(moduleName)) mz.setCaseSensitive(true);
            try {
                for (Map.Entry<String, byte[]> e : files.entrySet()) {
                    checkCancel(cancelled);
                    String path = e.getKey();
                    boolean compress = path.endsWith(".xml");
                    if (!mz.putBytes(path, e.getValue(), compress)) {
                        throw new IOException("无法写入主题模块文件：" + moduleName + "/" + path);
                    }
                }
                mz.finish();
            } catch (Throwable t) {
                mz.abort();
                throw t;
            } finally {
                mz.close();
            }
            if (!outer.putFileWithCrc(moduleName, tmp, crc.getValue(), tmp.length(), false)) {
                throw new IOException("主题包容量已达厂商上限，无法写入模块：" + moduleName);
            }
        } finally {
            tmp.delete();
        }
    }

    private static void putIfPresent(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r,
                                     String srcRel, String dstPath, int w, int h, boolean png) throws IOException {
        if (r.hasFullThemeAsset(srcRel)) {
            dst.put(dstPath, renderAsset(r, srcRel, w, h, png));
        }
    }

    private static void addSystemUiAssets(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r) throws IOException {
        String p = "res/drawable-xxhdpi/";
        putIfPresent(dst, r, "theme/qs_tile_on.png", p + "qs_tile_on.png", 168, 168, true);
        putIfPresent(dst, r, "theme/qs_tile_off.png", p + "qs_tile_off.png", 168, 168, true);
        putIfPresent(dst, r, "theme/qs_tile_off_dark.png", p + "qs_tile_off_dark.png", 168, 168, true);
        for (int i = 0; i <= 4; i++) {
            putIfPresent(dst, r, "theme/status_wifi_" + i + ".png", p + "stat_sys_wifi_signal_" + i + ".png", 64, 64, true);
            putIfPresent(dst, r, "theme/status_signal_" + i + ".png", p + "stat_sys_signal_" + i + ".png", 64, 64, true);
        }
        putIfPresent(dst, r, "theme/status_battery_frame.png", p + "stat_sys_battery.png", 64, 64, true);
    }

    private static void addLauncherAssets(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r) throws IOException {
        String p = "res/drawable-xxhdpi/";
        putIfPresent(dst, r, "theme/folder_bg.png", p + "folder_bg.png", 256, 256, true);
        putIfPresent(dst, r, "theme/folder_bg_dark.png", p + "folder_bg_dark.png", 256, 256, true);
        putIfPresent(dst, r, "theme/indicator_active.png", p + "page_indicator_focused.png", 48, 48, true);
        putIfPresent(dst, r, "theme/indicator_inactive.png", p + "page_indicator_normal.png", 48, 48, true);
    }

    private static void addSettingsAssets(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r) throws IOException {
        String p = "res/drawable-xxhdpi/";
        for (String kind : SETTINGS_KINDS) {
            putIfPresent(dst, r, "theme/settings/" + kind + ".png", p + "ic_settings_" + kind + ".png", 96, 96, true);
        }
    }

    private static void addDialerAssets(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r) throws IOException {
        String p = "res/drawable-xxhdpi/";
        putIfPresent(dst, r, "theme/dial_btn.png", p + "dial_btn.png", 168, 168, true);
        putIfPresent(dst, r, "theme/dial_btn_dark.png", p + "dial_btn_dark.png", 168, 168, true);
        putIfPresent(dst, r, "theme/dial_call.png", p + "dial_call.png", 168, 168, true);
    }

    private static void addMmsAssets(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r) throws IOException {
        String p = "res/drawable-xxhdpi/";
        putIfPresent(dst, r, "theme/mms_bubble_out.png", p + "mms_bubble_out.png", 192, 96, true);
        putIfPresent(dst, r, "theme/mms_bubble_in.png", p + "mms_bubble_in.png", 192, 96, true);
    }

    private static LinkedHashMap<String, String> systemUiColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("qs_tile_active_background_color", m.qsActiveBg);
        c.put("qs_tile_inactive_background_color", dark ? m.qsInactiveBgDark : m.qsInactiveBgLight);
        c.put("qs_tile_icon_active_color", m.qsIconActive);
        c.put("qs_tile_icon_inactive_color", dark ? m.qsIconInactiveDark : m.qsIconInactiveLight);
        c.put("qs_tile_label_text_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
        c.put("status_bar_tint_color", dark ? m.statusBarTintDark : m.statusBarTintLight);
        c.put("control_center_accent_color", m.accent);
        c.put("notification_card_background_color", dark ? m.surfaceCardDark : m.surfaceCardLight);
        c.put("notification_primary_text_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
        c.put("notification_secondary_text_color", dark ? m.textSecondaryDark : m.textSecondaryLight);
        return c;
    }

    private static LinkedHashMap<String, String> frameworkColors(ThemeArchive.FullThemeMeta m, boolean dark, boolean hw) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        if (hw) {
            c.put("emui_accent", m.accent);
            c.put("emui_accent_pressed", m.accentPressed);
            c.put("emui_color_primary", m.accent);
            c.put("emui_color_bg", dark ? m.surfaceDark : m.surfaceLight);
            c.put("emui_color_card_bg", dark ? m.surfaceCardDark : m.surfaceCardLight);
            c.put("emui_text_primary", dark ? m.textPrimaryDark : m.textPrimaryLight);
            c.put("emui_text_secondary", dark ? m.textSecondaryDark : m.textSecondaryLight);
        } else {
            c.put("accent_color", m.accent);
            c.put("accent_color_pressed", m.accentPressed);
            c.put("color_accent_secondary", m.accentSecondary);
            c.put("window_background_color", dark ? m.surfaceDark : m.surfaceLight);
            c.put("card_background_color", dark ? m.surfaceCardDark : m.surfaceCardLight);
            c.put("text_primary_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
            c.put("text_secondary_color", dark ? m.textSecondaryDark : m.textSecondaryLight);
        }
        return c;
    }

    private static LinkedHashMap<String, String> launcherColors(ThemeArchive.FullThemeMeta m, boolean dark, ThemeArchive.DynamicMeta dyn) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("folder_background_color", dark ? m.folderBgDark : m.folderBgLight);
        c.put("folder_title_text_color", dark ? m.folderTextDark : m.folderTextLight);
        c.put("workspace_indicator_active_color", m.indicatorActive);
        c.put("workspace_indicator_inactive_color", m.indicatorInactive);
        if (dyn != null) {
            c.put("calendar_dynamic_date", dyn.calendarDateColor);
            c.put("calendar_dynamic", dyn.calendarWeekdayColor);
            c.put("calendar_dynamic_shadow", dyn.calendarShadowColor);
        }
        return c;
    }

    private static LinkedHashMap<String, String> settingsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("settings_background_color", dark ? m.settingsBgDark : m.settingsBgLight);
        c.put("settings_card_background_color", dark ? m.settingsCardDark : m.settingsCardLight);
        c.put("settings_accent_color", m.accent);
        c.put("settings_title_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
        c.put("settings_summary_color", dark ? m.textSecondaryDark : m.textSecondaryLight);
        return c;
    }

    private static LinkedHashMap<String, String> contactsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("dialer_background_color", dark ? m.dialerBgDark : m.dialerBgLight);
        c.put("dialer_key_background_color", dark ? m.dialerKeyBgDark : m.dialerKeyBgLight);
        c.put("dialer_call_button_color", m.dialerCallBtn);
        c.put("contacts_accent_color", m.accent);
        c.put("contacts_primary_text_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
        return c;
    }

    private static LinkedHashMap<String, String> mmsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("mms_bubble_out_color", m.mmsBubbleOut);
        c.put("mms_bubble_out_text_color", m.mmsBubbleOutText);
        c.put("mms_bubble_in_color", dark ? m.mmsBubbleInDark : m.mmsBubbleInLight);
        c.put("mms_bubble_in_text_color", dark ? m.textPrimaryDark : m.textPrimaryLight);
        c.put("mms_accent_color", m.accent);
        return c;
    }

    static String vivoIconSizeXml(ThemeArchive.FullThemeMeta m, boolean xxxhdpi) {
        int rad = m.folderCornerRadius <= 8 ? 14 : (m.folderCornerRadius >= 28 ? 66 : 48);
        String folderHex = m.folderBgLight.length() == 9 ? "#" + m.folderBgLight.substring(1).toLowerCase(Locale.ROOT) : "#80f7f7f7";
        String titleHex = m.folderTextLight.length() == 9 ? "#e6" + m.folderTextLight.substring(3).toLowerCase(Locale.ROOT) : "#e6261e18";
        if (xxxhdpi) {
            int r3 = m.folderCornerRadius <= 8 ? 20 : (m.folderCornerRadius >= 28 ? 92 : 66);
            return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<ICONSIZE>\n"
                    + "  <width>52</width>\n"
                    + "  <height>52</height>\n"
                    + "  <leftoffset>0</leftoffset>\n"
                    + "  <topoffset>0</topoffset>\n"
                    + "  <foldericonwidth>42</foldericonwidth>\n"
                    + "  <foldericonheight>42</foldericonheight>\n"
                    + "  <folderpreviewcolumn>3</folderpreviewcolumn>\n"
                    + "  <folderpreviewrow>3</folderpreviewrow>\n"
                    + "  <folderpreviewpadding>0</folderpreviewpadding>\n"
                    + "  <version>1</version>\n"
                    + "  <supporticonraduischange>1</supporticonraduischange>\n"
                    + "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
                    + "  <defaultvariableiconradius>" + r3 + "</defaultvariableiconradius>\n"
                    + "  <variableiconminradius>12</variableiconminradius>\n"
                    + "  <variableiconmaxradius>132</variableiconmaxradius>\n"
                    + "  <roundiconradius>132</roundiconradius>\n"
                    + "  <shape>1</shape>\n"
                    + "  <folder_color>" + folderHex + "</folder_color>\n"
                    + "  <folder_title_color>" + titleHex + "</folder_title_color>\n"
                    + "  <originostheme>1</originostheme>\n"
                    + "</ICONSIZE>\n";
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<ICONSIZE>\n"
                + "  <width>63</width>\n"
                + "  <height>63</height>\n"
                + "  <leftoffset>0</leftoffset>\n"
                + "  <topoffset>0</topoffset>\n"
                + "  <foldericonwidth>46</foldericonwidth>\n"
                + "  <foldericonheight>46</foldericonheight>\n"
                + "  <folderpreviewcolumn>3</folderpreviewcolumn>\n"
                + "  <folderpreviewrow>3</folderpreviewrow>\n"
                + "  <folderpreviewpadding>0</folderpreviewpadding>\n"
                + "  <version>1</version>\n"
                + "  <supporticonraduischange>1</supporticonraduischange>\n"
                + "  <variableiconradiusthemenum>1</variableiconradiusthemenum>\n"
                + "  <defaultvariableiconradius>" + rad + "</defaultvariableiconradius>\n"
                + "  <variableiconminradius>12</variableiconminradius>\n"
                + "  <variableiconmaxradius>99</variableiconmaxradius>\n"
                + "  <roundiconradius>99</roundiconradius>\n"
                + "  <folder_color>" + folderHex + "</folder_color>\n"
                + "  <folder_title_color>" + titleHex + "</folder_title_color>\n"
                + "  <originostheme>1</originostheme>\n"
                + "</ICONSIZE>\n";
    }

    private static String mamlColonNodes(int cx, int midY, int cSize, String color, String variant) {
        int dotR = Math.max(6, cSize / 16);
        int dotGap = Math.max(16, cSize / 5);
        if ("voxel".equals(variant)) {
            int side = dotR * 2;
            return "  <Rectangle x=\"" + cx + "\" y=\"" + (midY - dotGap) + "\" w=\"" + side + "\" h=\"" + side
                    + "\" align=\"center\" alignV=\"center\" fillColor=\"" + color + "\"/>\n"
                    + "  <Rectangle x=\"" + cx + "\" y=\"" + (midY + dotGap) + "\" w=\"" + side + "\" h=\"" + side
                    + "\" align=\"center\" alignV=\"center\" fillColor=\"" + color + "\"/>\n";
        }
        return "  <Circle x=\"" + cx + "\" y=\"" + (midY - dotGap) + "\" r=\"" + dotR + "\" fillColor=\"" + color + "\"/>\n"
                + "  <Circle x=\"" + cx + "\" y=\"" + (midY + dotGap) + "\" r=\"" + dotR + "\" fillColor=\"" + color + "\"/>\n";
    }

    private static String mamlLockscreenXml(ThemeArchive.FullThemeMeta m, boolean hasFont) {
        int clockY = Math.round(2340 * m.clockYRatio);
        int midY = clockY - 18;
        int dateY = clockY + 96;
        int cSize = m.clockSize;
        int numGap = Math.max(24, cSize / 4);
        String fontAttr = hasFont ? " fontPath=\"digits.ttf\"" : "";
        String colon = mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Lockscreen version=\"3\" frameRate=\"30\" screenWidth=\"1080\">\n"
                + "  <Var name=\"unlock_y\" expression=\"0\" const=\"true\"/>\n"
                + "  <Image x=\"0\" y=\"0\" w=\"1080\" h=\"2340\" src=\"lock_bg.jpg\"/>\n"
                + "  <Image x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                + "  <Image x=\"540\" y=\"" + (clockY - 178) + "\" w=\"92\" h=\"92\" align=\"center\" alignV=\"center\" src=\"lock_badge.png\"/>\n"
                + "  <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH\"/>\n"
                + colon
                + "  <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"mm\"/>\n"
                + "  <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  <Text x=\"540\" y=\"2120\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.hintColor + "\" text=\"" + xmlEsc(m.unlockHint) + "\"/>\n"
                + "  <Unlocker name=\"unlocker\" bounceInitSpeed=\"2000\">\n"
                + "    <StartPoint x=\"140\" y=\"1960\" w=\"800\" h=\"340\"/>\n"
                + "    <EndPoint x=\"140\" y=\"1520\" w=\"800\" h=\"240\"/>\n"
                + "  </Unlocker>\n"
                + "</Lockscreen>\n";
    }

    private static String mamlClock2x4Xml(ThemeArchive.FullThemeMeta m, boolean hasFont) {
        int cSize = Math.max(88, m.clockSize - 20);
        int midY = 160;
        int numGap = Math.max(24, cSize / 4);
        String fontAttr = hasFont ? " fontPath=\"digits.ttf\"" : "";
        String colon = mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Clock version=\"1\" frameRate=\"1\" screenWidth=\"1080\">\n"
                + "  <Image x=\"540\" y=\"180\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                + "  <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH\"/>\n"
                + colon
                + "  <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"mm\"/>\n"
                + "  <DateTime x=\"540\" y=\"245\" align=\"center\" alignV=\"center\" size=\"" + Math.max(24, m.dateSize - 4) + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "</Clock>\n";
    }

    private static String huaweiUnlockXml(ThemeArchive.FullThemeMeta m) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<HWTheme>\n"
                + "  <item style=\"magazine\"/>\n"
                + "  <item wallpaper=\"unlock_wallpaper_0.jpg\"/>\n"
                + "  <item clockColor=\"" + m.clockColor + "\"/>\n"
                + "  <item dateColor=\"" + m.dateColor + "\"/>\n"
                + "  <item accentColor=\"" + m.accent + "\"/>\n"
                + "</HWTheme>\n";
    }

    private static String vivoLockscreenXml(ThemeArchive.FullThemeMeta m) {
        int clockY = Math.round(2340 * m.clockYRatio);
        int midY = clockY - 18;
        int dateY = clockY + 96;
        int cSize = m.clockSize;
        int numGap = Math.max(24, cSize / 4);
        String colon = mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        int dialY = 310;
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Lockscreen version=\"1\" frameRate=\"60\" screenWidth=\"1080\" vibrate=\"false\">\n"
                + "  <Var name=\"clock_mode\" expression=\"0\"/>\n"
                + "  <Var name=\"drawer_open\" expression=\"0\"/>\n"
                + "  <Image x=\"0\" y=\"0\" w=\"1080\" h=\"2340\" src=\"lock_bg.jpg\"/>\n"
                + "  <Group visibility=\"eq(#clock_mode,0)\">\n"
                + "    <Image x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + colon
                + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"790\" y=\"" + (midY + 28) + "\" align=\"left\" alignV=\"center\" size=\"34\" color=\"" + m.dateColor + "\" format=\"ss\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,1)\">\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY - 68) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 38) + "\" w=\"180\" h=\"4\" align=\"center\" alignV=\"center\" fillColor=\"#FFD4A259\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 148) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.accent + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 282) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,2)\">\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" src=\"clock_dial_day.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"(#hour12*30)+(#minute*0.5)\" src=\"clock_hand_hour.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#minute*6\" src=\"clock_hand_minute.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#second*6\" src=\"clock_hand_second.png\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (dialY + 474) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Button x=\"220\" y=\"" + (clockY - 120) + "\" w=\"640\" h=\"460\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"clock_mode\" expression=\"(#clock_mode+1)%3\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + "  <Image x=\"540\" y=\"" + (clockY - 178) + "\" w=\"92\" h=\"92\" align=\"center\" alignV=\"center\" src=\"lock_badge.png\"/>\n"
                + "  <Button x=\"470\" y=\"" + (clockY - 248) + "\" w=\"140\" h=\"140\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"drawer_open\" expression=\"1-#drawer_open\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + "  <Group visibility=\"eq(#drawer_open,1)\">\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 390) + "\" w=\"620\" h=\"88\" cornerRadius=\"44,44\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + "    <Text x=\"540\" y=\"" + (clockY + 390) + "\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"电量 %d%%  ·  %s\" paras=\"#battery_level,@displayName\"/>\n"
                + "  </Group>\n"
                + "  <Var name=\"displayName\" expression=\"'" + xmlEsc(m.displayName) + "'\" type=\"string\"/>\n"
                + "  <Group visibility=\"eq(#battery_state,1)+eq(#battery_state,3)\">\n"
                + "    <Image x=\"468\" y=\"1852\" w=\"48\" h=\"48\" align=\"center\" alignV=\"center\" src=\"lock_charge_icon.png\"/>\n"
                + "    <Text x=\"510\" y=\"1852\" align=\"left\" alignV=\"center\" size=\"30\" color=\"#FFE8C280\" format=\"正在充电 %d%%\" paras=\"#battery_level\"/>\n"
                + "  </Group>\n"
                + "  <Text x=\"540\" y=\"2120\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.hintColor + "\" text=\"" + xmlEsc(m.unlockHint) + "\"/>\n"
                + "  <Unlocker name=\"unlocker\" bounceInitSpeed=\"2000\">\n"
                + "    <StartPoint x=\"140\" y=\"1960\" w=\"800\" h=\"340\"/>\n"
                + "    <EndPoint x=\"140\" y=\"1520\" w=\"800\" h=\"240\"/>\n"
                + "  </Unlocker>\n"
                + "</Lockscreen>\n";
    }

    private static String vivoLockscreenDescXml(ThemeArchive.FullThemeMeta m) {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<theme>\n"
                + "  <id>1720772889149</id>\n"
                + "  <version><![CDATA[3.0.0]]></version>\n"
                + "  <titles><title locale=\"zh_CN\"><![CDATA[" + xmlEsc(m.displayName) + "]]></title></titles>\n"
                + "  <authors><author locale=\"zh_CN\"><![CDATA[Brhiza]]></author></authors>\n"
                + "  <designers><designer locale=\"zh_CN\"><![CDATA[Brhiza]]></designer></designers>\n"
                + "  <descriptions><description locale=\"zh_CN\"/></descriptions>\n"
                + "</theme>\n";
    }

    static int writeFullShell(ThemeZip outer, ThemeArchive.Format format,
                              ThemeArchive.FullThemeMeta m, ThemeArchive.Renderer r,
                              boolean includeDynamicIcons, File tempDir,
                              BooleanSupplier cancelled) throws IOException {
        return writeFullShell(outer, format, m, r, includeDynamicIcons, tempDir, cancelled, false);
    }

    static int writeFullShell(ThemeZip outer, ThemeArchive.Format format,
                              ThemeArchive.FullThemeMeta m, ThemeArchive.Renderer r,
                              boolean includeDynamicIcons, File tempDir,
                              BooleanSupplier cancelled, boolean legacySw360NpTc) throws IOException {
        int modules = 0;
        byte[] homePreview = renderFullPreviewBytes(r, "home", 1080, format.vivo() ? 2376 : 2160, false);
        byte[] lockPreview = renderFullPreviewBytes(r, "lock", 1080, format.vivo() ? 2376 : 2160, false);

        if (format == ThemeArchive.Format.HWT || format == ThemeArchive.Format.HNT) {
            boolean isHonor = format == ThemeArchive.Format.HNT;
            String rootTag = isHonor ? "resources" : "hwthemes";
            String fwMod = isHonor ? "framework-res-hnext" : "framework-res-hwext";
            String launcherMod = isHonor ? "com.hihonor.android.launcher" : "com.huawei.android.launcher";
            ThemeArchive.DynamicMeta dynMeta = includeDynamicIcons && ThemeDynamicIcons.needsHuaweiHonorLauncher(format, r)
                    ? ThemeDynamicIcons.parseMeta(r.readDynamicMeta()) : null;

            requirePut(outer, "wallpaper/home_wallpaper_0.jpg", renderAsset(r, WALL_HOME_LIGHT, 2160, 2160, false), false);
            requirePut(outer, "wallpaper/unlock_wallpaper_0.jpg", renderAsset(r, WALL_LOCK, 1080, 2160, false), false);
            requirePut(outer, "unlock/theme.xml", huaweiUnlockXml(m).getBytes(StandardCharsets.UTF_8), true);
            if (r.hasFullThemeAsset("theme/lock_clock_frame.png")) {
                requirePut(outer, "unlock/lock_clock_frame.png", renderAsset(r, "theme/lock_clock_frame.png", 640, 260, true), false);
            }
            if (r.hasFullThemeAsset("theme/lock_badge.png")) {
                requirePut(outer, "unlock/lock_badge.png", renderAsset(r, "theme/lock_badge.png", 160, 160, true), false);
            }
            requirePut(outer, "preview/cover.jpg", renderFullPreviewBytes(r, "home", 1080, 1920, false), false);
            requirePut(outer, "preview/icon_small.jpg", renderFullPreviewBytes(r, "icons", 510, isHonor ? 345 : 340, false), false);
            requirePut(outer, "preview/icon_small_1.jpg", renderFullPreviewBytes(r, "icons", 640, 640, false), false);
            requirePut(outer, "preview/preview_icons_0.jpg", homePreview, false);
            requirePut(outer, "preview/preview_icons_1.jpg", renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
            requirePut(outer, "preview/preview_unlock_0.jpg", lockPreview, false);
            requirePut(outer, "preview/preview_widget_0.jpg", homePreview, false);
            requirePut(outer, "preview/preview_widget_1.jpg", renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
            byte[] landPreview = renderFullPreviewBytes(r, "land", 2560, 1600, false);
            requirePut(outer, "preview/preview_land_icons_0.jpg", landPreview, false);
            requirePut(outer, "preview/preview_land_unlock_0.jpg", renderAsset(r, WALL_LAND, 2560, 1600, false), false);
            requirePut(outer, "preview/preview_land_widget_0.jpg", landPreview, false);

            // Framework module
            LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
            fw.put("theme.xml", colorXmlDoc(rootTag, frameworkColors(m, false, true)).getBytes(StandardCharsets.UTF_8));
            fw.put("night/theme.xml", colorXmlDoc(rootTag, frameworkColors(m, true, true)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, fwMod, tempDir, fw, cancelled);
            modules++;

            // Launcher module (merged with dynamic calendar colors when needed)
            LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
            launcher.put("theme.xml", colorXmlDoc(rootTag, launcherColors(m, false, dynMeta)).getBytes(StandardCharsets.UTF_8));
            launcher.put("night/theme.xml", colorXmlDoc(rootTag, launcherColors(m, true, dynMeta)).getBytes(StandardCharsets.UTF_8));
            addLauncherAssets(launcher, r);
            putNestedZip(outer, launcherMod, tempDir, launcher, cancelled);
            modules++;

            // SystemUI
            LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
            sysui.put("theme.xml", colorXmlDoc(rootTag, systemUiColors(m, false)).getBytes(StandardCharsets.UTF_8));
            sysui.put("night/theme.xml", colorXmlDoc(rootTag, systemUiColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSystemUiAssets(sysui, r);
            putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
            modules++;

            // Settings
            LinkedHashMap<String, byte[]> settings = new LinkedHashMap<>();
            settings.put("theme.xml", colorXmlDoc(rootTag, settingsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            settings.put("night/theme.xml", colorXmlDoc(rootTag, settingsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSettingsAssets(settings, r);
            putNestedZip(outer, "com.android.settings", tempDir, settings, cancelled);
            modules++;

            // Contacts
            LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
            contacts.put("theme.xml", colorXmlDoc(rootTag, contactsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            contacts.put("night/theme.xml", colorXmlDoc(rootTag, contactsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
            modules++;

            // MMS
            LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
            mms.put("theme.xml", colorXmlDoc(rootTag, mmsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            mms.put("night/theme.xml", colorXmlDoc(rootTag, mmsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addMmsAssets(mms, r);
            putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
            modules++;

            // Phone / Dialer
            LinkedHashMap<String, byte[]> phone = new LinkedHashMap<>();
            phone.put("theme.xml", colorXmlDoc(rootTag, contactsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            phone.put("night/theme.xml", colorXmlDoc(rootTag, contactsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addDialerAssets(phone, r);
            putNestedZip(outer, "com.android.phone", tempDir, phone, cancelled);
            modules++;
            return modules;
        }

        if (format == ThemeArchive.Format.MTZ) {
            byte[] lockBg = renderAsset(r, WALL_LOCK, 1080, 2160, false);
            requirePut(outer, "wallpaper/default_wallpaper.jpg", renderAsset(r, WALL_HOME_LIGHT, 1080, 2160, false), false);
            requirePut(outer, "wallpaper/default_lock_wallpaper.jpg", lockBg, false);
            requirePut(outer, "preview/preview_icons_0.jpg", homePreview, false);
            requirePut(outer, "preview/preview_launcher_0.jpg", homePreview, false);
            requirePut(outer, "preview/en_US_icons_0.jpg", homePreview, false);
            requirePut(outer, "preview/en_US_launcher_0.jpg", homePreview, false);
            requirePut(outer, "preview/preview_lockscreen_0.jpg", lockPreview, false);

            byte[] fontBytes = r.hasDynamicFont() ? r.readDynamicFont() : null;
            boolean hasFont = fontBytes != null && fontBytes.length > 0;

            // Lockscreen MAML
            LinkedHashMap<String, byte[]> lock = new LinkedHashMap<>();
            lock.put("advance/manifest.xml", mamlLockscreenXml(m, hasFont).getBytes(StandardCharsets.UTF_8));
            lock.put("advance/lock_bg.jpg", lockBg);
            putIfPresent(lock, r, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260, true);
            putIfPresent(lock, r, "theme/lock_badge.png", "advance/lock_badge.png", 160, 160, true);
            if (hasFont) lock.put("advance/digits.ttf", fontBytes);
            putNestedZip(outer, "lockscreen", tempDir, lock, cancelled);
            modules++;

            // 2x4 clock widget
            LinkedHashMap<String, byte[]> clock = new LinkedHashMap<>();
            clock.put("advance/manifest.xml", mamlClock2x4Xml(m, hasFont).getBytes(StandardCharsets.UTF_8));
            putIfPresent(clock, r, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260, true);
            if (hasFont) clock.put("advance/digits.ttf", fontBytes);
            putNestedZip(outer, "clock_2x4", tempDir, clock, cancelled);
            modules++;

            // Home launcher
            LinkedHashMap<String, byte[]> home = new LinkedHashMap<>();
            home.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", launcherColors(m, false, null)).getBytes(StandardCharsets.UTF_8));
            home.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", launcherColors(m, true, null)).getBytes(StandardCharsets.UTF_8));
            addLauncherAssets(home, r);
            putNestedZip(outer, "com.miui.home", tempDir, home, cancelled);
            modules++;

            // SystemUI
            LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
            sysui.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", systemUiColors(m, false)).getBytes(StandardCharsets.UTF_8));
            sysui.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", systemUiColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSystemUiAssets(sysui, r);
            putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
            modules++;

            // Framework
            LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
            fw.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", frameworkColors(m, false, false)).getBytes(StandardCharsets.UTF_8));
            fw.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", frameworkColors(m, true, false)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "framework-miui-res", tempDir, fw, cancelled);
            modules++;

            // Settings
            LinkedHashMap<String, byte[]> settings = new LinkedHashMap<>();
            settings.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", settingsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            settings.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", settingsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSettingsAssets(settings, r);
            putNestedZip(outer, "com.android.settings", tempDir, settings, cancelled);
            modules++;

            // Contacts
            LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
            contacts.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", contactsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            contacts.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", contactsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
            modules++;

            // MMS
            LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
            mms.put("theme_values.xml", colorXmlDoc("MIUI_Theme_Values", mmsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            mms.put("nightmode/theme_values.xml", colorXmlDoc("MIUI_Theme_Values", mmsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addMmsAssets(mms, r);
            putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
            modules++;
            return modules;
        }

        if (format.vivo()) {
            byte[] lockBg = renderAsset(r, WALL_LOCK, 1440, 3200, false);
            String variant = m.styleVariant;
            int rad = m.folderCornerRadius;
            String accentAlpha = withAlphaHex(m.accent, "80");

            requirePut(outer, "wallpaper/default_wallpaper.jpg", renderAsset(r, WALL_HOME_LIGHT, 1440, 3200, false), false);
            requirePut(outer, "wallpaper/default_lock_wallpaper.jpg", lockBg, false);
            requirePut(outer, "wallpaper/default_wallpaper_dark.jpg", renderAsset(r, WALL_HOME_DARK, 1440, 3200, false), false);
            requirePut(outer, "wallpaper/default_wallpaper_fold.jpg", renderAsset(r, WALL_LAND, 2560, 1600, false), false);

            // Launcher assets (OriginOS 4-7 iconsize + inset black mask + framed bg + app_group_info.xml)
            requirePut(outer, "launcher/iconsize.xml", vivoIconSizeXml(m, false).getBytes(StandardCharsets.UTF_8), true);
            requirePut(outer, "launcher/xxxhdpi/iconsize.xml", vivoIconSizeXml(m, true).getBytes(StandardCharsets.UTF_8), true);
            requirePut(outer, "launcher/app_group_info.xml", (
                    "<AppGroupIcon>\n"
                            + "  <dimen name=\"app_group_display_size\">136px</dimen>\n"
                            + "  <dimen name=\"icon_display_size\">128px</dimen>\n"
                            + "  <dimen name=\"app_group_icon_display_size\">50px</dimen>\n"
                            + "  <dimen name=\"app_group_icon_back_plane_size\">78px</dimen>\n"
                            + "</AppGroupIcon>\n"
            ).getBytes(StandardCharsets.UTF_8), true);
            byte[] rawMask = readRawIfPresent(r, "theme/launcher_icon_mask.png");
            requirePut(outer, "launcher/icon_mask.png", rawMask != null ? rawMask : FALLBACK_MASK_168_PNG, false);
            byte[] trans240 = encodeTransparentPng(240, 240);
            byte[] rawBgSolid = readRawIfPresent(r, "theme/launcher_icon_bg_solid.png");
            byte[] rawBgFrost = readRawIfPresent(r, "theme/launcher_icon_bg_frost.png");
            byte[] rawFolderDark = readRawIfPresent(r, "theme/launcher_icon_folder_dark.png");
            for (String slot : VIVO_BACKDROP_SLOTS) {
                if (rawBgSolid != null && ("launcher/icon_bg_default.png".equals(slot) || "launcher/icon_bg_one.png".equals(slot))) {
                    requirePut(outer, slot, rawBgFrost != null ? rawBgFrost : rawBgSolid, false);
                } else if (rawBgSolid != null && slot.startsWith("launcher/icon_bg_")) {
                    requirePut(outer, slot, rawBgSolid, false);
                } else if (rawBgSolid != null && "launcher/icon_cover.png".equals(slot)) {
                    requirePut(outer, slot, trans240, false);
                } else {
                    requirePut(outer, slot, TRANSPARENT_168_PNG, false);
                }
            }
            if (rawBgSolid != null) requirePut(outer, "launcher/icon_pattern.png", rawBgSolid, false);
            if (rawBgFrost != null) requirePut(outer, "launcher/icon_folder_light.png", rawBgFrost, false);
            if (rawFolderDark != null) requirePut(outer, "launcher/icon_folder.png", rawFolderDark, false);
            if (r.hasFullThemeAsset("theme/folder_bg.png")) {
                requirePut(outer, "launcher/folder_bg.png", renderAsset(r, "theme/folder_bg.png", 256, 256, true), false);
                requirePut(outer, "launcher/app_folder_icon.png", renderAsset(r, "theme/folder_bg.png", 230, 230, true), false);
                requirePut(outer, "launcher/folder_icon.png", renderAsset(r, "theme/folder_bg.png", 204, 204, true), false);
            }
            if (r.hasFullThemeAsset("theme/folder_bg_dark.png")) {
                requirePut(outer, "launcher/folder_bg_dark.png", renderAsset(r, "theme/folder_bg_dark.png", 256, 256, true), false);
            }
            if (rawBgSolid != null) {
                for (int idx = 1; idx <= 6; idx++) {
                    requirePut(outer, "launcher/folder_icon_cover_0" + idx + ".png", trans240, false);
                }
            } else {
                String coverSrc = r.hasFullThemeAsset("theme/folder_icon_cover.png")
                        ? "theme/folder_icon_cover.png"
                        : (r.hasFullThemeAsset("theme/folder_bg.png") ? "theme/folder_bg.png" : null);
                if (coverSrc != null) {
                    byte[] cover204 = renderAsset(r, coverSrc, 204, 204, true);
                    for (int idx = 1; idx <= 6; idx++) {
                        requirePut(outer, "launcher/folder_icon_cover_0" + idx + ".png", cover204, false);
                    }
                }
            }
            if (r.hasFullThemeAsset("theme/dock_bar_bg.png")) {
                requirePut(outer, "launcher/launcher_bottom_bar_bg.png", renderAsset(r, "theme/dock_bar_bg.png", 1080, 240, true), false);
            }
            if (r.hasFullThemeAsset("theme/indicator_active.png")) {
                requirePut(outer, "launcher/page_indicator_focused.png", renderAsset(r, "theme/indicator_active.png", 48, 48, true), false);
            }
            if (r.hasFullThemeAsset("theme/indicator_inactive.png")) {
                requirePut(outer, "launcher/page_indicator_normal.png", renderAsset(r, "theme/indicator_inactive.png", 48, 48, true), false);
            }

            // Previews & thumbnails
            byte[] homePng = renderFullPreviewBytes(r, "home", 1080, 2376, true);
            requirePut(outer, "preview/preview_launcher_0.jpg", homePreview, false);
            requirePut(outer, "preview/preview_lockscreen_0.jpg", lockPreview, false);
            requirePut(outer, "preview/preview_launcher_1.png", homePng, false);
            requirePut(outer, "thumb/thumb_0.png", homePng, false);
            requirePut(outer, "thumbnail.png", renderFullPreviewBytes(r, "home", 540, 720, true), false);

            // Real nested lockscreen -> lockscreen.itz -> lockscreen/1720772889149.zip
            LinkedHashMap<String, byte[]> lsInner = new LinkedHashMap<>();
            lsInner.put("lockInfo.xml", "<?xml version=\"1.0\" encoding=\"utf-8\" standalone=\"yes\"?><Ibimuyu><LockName>ToastLock</LockName></Ibimuyu>".getBytes(StandardCharsets.UTF_8));
            lsInner.put("manifest.xml", vivoLockscreenXml(m).getBytes(StandardCharsets.UTF_8));
            lsInner.put("lock_bg.jpg", lockBg);
            putIfPresent(lsInner, r, "theme/lock_clock_frame.png", "lock_clock_frame.png", 640, 260, true);
            putIfPresent(lsInner, r, "theme/lock_badge.png", "lock_badge.png", 160, 160, true);
            putIfPresent(lsInner, r, "theme/clock_dial_day.png", "clock_dial_day.png", 420, 420, true);
            putIfPresent(lsInner, r, "theme/clock_hand_hour.png", "clock_hand_hour.png", 420, 420, true);
            putIfPresent(lsInner, r, "theme/clock_hand_minute.png", "clock_hand_minute.png", 420, 420, true);
            putIfPresent(lsInner, r, "theme/clock_hand_second.png", "clock_hand_second.png", 420, 420, true);
            putIfPresent(lsInner, r, "theme/lock_charge_icon.png", "lock_charge_icon.png", 80, 80, true);
            byte[] lsInnerZip = buildNestedZipBytes(tempDir, lsInner, cancelled);

            LinkedHashMap<String, byte[]> lsItz = new LinkedHashMap<>();
            lsItz.put("description.xml", vivoLockscreenDescXml(m).getBytes(StandardCharsets.UTF_8));
            lsItz.put("lockscreen/1720772889149.zip", lsInnerZip);
            lsItz.put("preview/preview_lockscreen_0.jpg", lockPreview);
            byte[] lsItzBytes = buildNestedZipBytes(tempDir, lsItz, cancelled);

            LinkedHashMap<String, byte[]> lsOuter = new LinkedHashMap<>();
            lsOuter.put("lockscreen.itz", lsItzBytes);
            lsOuter.put("bg.jpg", lockBg);
            putNestedZip(outer, "lockscreen", tempDir, lsOuter, cancelled);
            modules++;

            // SystemUI
            LinkedHashMap<String, String> sysuiColors = new LinkedHashMap<>();
            sysuiColors.put("vivo_switcher_text_light", m.accent);
            sysuiColors.put("color_internet_center_light", m.accent);
            sysuiColors.put("vivo_upslide_background", m.surfaceDark);
            sysuiColors.put("vivo_upslide_switcher_order_background", m.surfaceCardDark);
            sysuiColors.put("vivo_upslide_switcher_order_area_background", m.surfaceCardDark);
            sysuiColors.put("vivo_upslide_switcher_text_color_dark", m.textPrimaryDark);
            sysuiColors.put("vivo_statusbar_expended_text_color", m.textPrimaryLight);
            sysuiColors.put("vivo_battery_color_dark", m.textPrimaryLight);
            sysuiColors.put("vivo_battery_color_light", "#FFFFFDF9");
            sysuiColors.put("vivo_battery_icon_color_dark", m.textPrimaryLight);
            sysuiColors.put("vivo_battery_icon_color_light", "#FFFFFDF9");
            sysuiColors.put("vivo_battery_color_percent_in_dark", withAlphaHex(m.textPrimaryLight, "B3"));
            sysuiColors.put("vivo_battery_color_percent_in_light", "#B8FFFDF9");
            sysuiColors.put("vivo_battery_color_percent_in_light_full", "#FFFFFDF9");
            sysuiColors.put("vivo_battery_color_level_low", "#FFC94A38");
            sysuiColors.put("vivo_battery_color_save_mode", "#FFD48A2B");
            sysuiColors.put("vivo_battery_color_engine_charge", "#FF3B9A60");
            sysuiColors.put("vivo_battery_text_color_black", m.textPrimaryLight);
            sysuiColors.put("vivo_battery_text_color_white", "#FFFFFDF9");
            sysuiColors.put("vivo_qs_tile_active_color_default", m.accent);
            sysuiColors.put("vivo_qs_tile_color_blue", m.accent);
            sysuiColors.put("vivo_theme_default", m.accent);
            sysuiColors.put("vivo_highlight_text_color", m.accent);
            sysuiColors.put("vivo_qs_tile_label_color", "#FFFFFBF5");
            sysuiColors.put("vivo_qs_tile_text_dark_color", m.textPrimaryLight);
            sysuiColors.put("vivo_panel_floor_cover_color", withAlphaHex(m.surfaceLight, "66"));
            sysuiColors.put("vivo_panel_floor_cover_color_for_static_bg", withAlphaHex(m.surfaceLight, "85"));
            sysuiColors.put("vivo_panel_floor_cover_color_panel", withAlphaHex(m.surfaceLight, "66"));
            sysuiColors.put("vivo_panel_floor_cover_night_color", withAlphaHex(m.surfaceDark, "99"));
            sysuiColors.put("vivo_panel_floor_cover_normal_color", withAlphaHex(m.surfaceLight, "9E"));
            LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
            sysui.put("theme_values.xml", vivoThemeValuesXml(sysuiColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            for (int lvl = 0; lvl < 20; lvl++) {
                String tag = lvl < 10 ? "0" + lvl : Integer.toString(lvl);
                sysui.put("vivo_battery_20_" + tag + "_color.png", renderVivoBattery(lvl, false, false, false, "normal", m));
                sysui.put("vivo_battery_20_" + tag + "_white.png", renderVivoBattery(lvl, true, false, false, "normal", m));
                sysui.put("vivo_battery_charge_20_" + tag + "_color.png", renderVivoBattery(lvl, false, true, false, "charge", m));
                sysui.put("vivo_battery_charge_20_" + tag + "_white.png", renderVivoBattery(lvl, true, true, false, "charge", m));
                sysui.put("vivo_battery_engine_charge_20_" + tag + "_color.png", renderVivoBattery(lvl, false, true, true, "engine", m));
                sysui.put("vivo_battery_engine_charge_20_" + tag + "_white.png", renderVivoBattery(lvl, true, true, true, "engine", m));
                sysui.put("vivo_battery_flash_charge_20_" + tag + "_color.png", renderVivoBattery(lvl, false, true, false, "flash", m));
                sysui.put("vivo_battery_flash_charge_20_" + tag + "_white.png", renderVivoBattery(lvl, true, true, false, "flash", m));
                sysui.put("vivo_battery_percent_in_20_" + tag + "_color.png", renderVivoBattery(lvl, false, false, false, "percent_in", m));
                sysui.put("vivo_battery_percent_in_20_" + tag + "_white.png", renderVivoBattery(lvl, true, false, false, "percent_in", m));
                sysui.put("vivo_battery_percent_in_charge_20_" + tag + "_color.png", renderVivoBattery(lvl, false, true, false, "percent_in_charge", m));
                sysui.put("vivo_battery_percent_in_charge_20_" + tag + "_white.png", renderVivoBattery(lvl, true, true, false, "percent_in_charge", m));
                sysui.put("vivo_save_mode_battery_20_" + tag + "_color.png", renderVivoBattery(lvl, false, false, false, "save", m));
                sysui.put("vivo_save_mode_battery_20_" + tag + "_white.png", renderVivoBattery(lvl, true, false, false, "save", m));
                sysui.put("vivo_save_mode_battery_charge_20_" + tag + "_color.png", renderVivoBattery(lvl, false, true, false, "save_charge", m));
                sysui.put("vivo_save_mode_battery_charge_20_" + tag + "_white.png", renderVivoBattery(lvl, true, true, false, "save_charge", m));
            }
            if (r.hasFullThemeAsset("theme/qs_tile_on.png") && r.hasFullThemeAsset("theme/qs_tile_off.png")) {
                byte[] qsOn120 = renderAsset(r, "theme/qs_tile_on.png", 120, 120, true);
                byte[] qsOff120 = renderAsset(r, "theme/qs_tile_off.png", 120, 120, true);
                for (String sw : VIVO_QS_SWITCHERS) {
                    sysui.put("vivo_upslide_switcher_" + sw + "_on.png", qsOn120);
                    sysui.put("vivo_upslide_switcher_" + sw + "_off.png", qsOff120);
                }
            }
            byte[][] volDlg = renderCardNinePatchPair(196, 196, m.surfaceCardLight, m.indicatorInactive, Math.min(rad, 24), variant, 2, 12, 12);
            byte[][] sbBg = renderCleanBarPair(12, 65, m.surfaceLight, null, false);
            byte[][] sbTitle = renderCleanBarPair(60, 75, m.surfaceLight, null, false);
            sysui.put("vivo_brightness_layout_background.9.png", renderCardNinePatch(120, 64, m.surfaceCardLight, m.accent, Math.min(rad, 24), variant, 2, 12, 8));
            sysui.put("vivo_volume_dialog_background.9.png", volDlg[0]);
            sysui.put("vivo_volume_panel_background.9.png", renderCardNinePatch(96, 84, m.surfaceCardLight, m.indicatorInactive, Math.min(rad, 20), variant, 2, 10, 10));
            sysui.put("vivo_statusbar_background.9.png", sbBg[0]);
            sysui.put("vivo_statusbar_title_bg.9.png", sbTitle[0]);
            if (legacySw360NpTc) {
                sysui.put("res/drawable-sw360dp-xxhdpi/vivo_volume_dialog_background.9.png", volDlg[1]);
                sysui.put("res/drawable-sw360dp-xxhdpi/vivo_statusbar_background.9.png", sbBg[1]);
                sysui.put("res/drawable-sw360dp-xxhdpi/vivo_statusbar_title_bg.9.png", sbTitle[1]);
            }
            sysui.put("vivo_upslide_seekbar_progress_background.9.png", renderCardNinePatch(64, 16, m.qsInactiveBgLight, m.qsInactiveBgLight, 8, variant, 0, 4, 2));
            sysui.put("vivo_upslide_seekbar_progress_progress.9.png", renderCardNinePatch(64, 16, m.accent, m.accent, 8, variant, 0, 4, 2));
            // Status bar companion icons
            byte[] stAlarm = readRawIfPresent(r, "theme/status_alarm.png");
            if (stAlarm != null) sysui.put("stat_sys_alarm.png", stAlarm);
            byte[] stSilent = readRawIfPresent(r, "theme/status_silent.png");
            if (stSilent != null) sysui.put("stat_sys_ringer_silent.png", stSilent);
            byte[] stVibrate = readRawIfPresent(r, "theme/status_vibrate.png");
            if (stVibrate != null) sysui.put("stat_sys_ringer_vibrate.png", stVibrate);

            // v9.0: keep native vector switches; only inject theme colors, music/footer bg, vol/*, power/*, lockscreen sprites.
            LinkedHashMap<String, byte[]> pluginExtra = new LinkedHashMap<>();
            // Volume panel glyphs (OS4 & OS6/7)
            String[][] volMap = new String[][]{
                    {"media", "vivo_volume_ic_audio_vol_new", "vivo_volume_ic_audio_vol.png", "vivo_volume_ic_audio_bt.png"},
                    {"media_mute", "vivo_volume_ic_audio_vol_mute_new", "vivo_volume_ic_audio_vol_mute.png", "vivo_volume_ic_audio_bt_mute.png",
                            "vivo_volume_ic_audio_ring_notif_mute.png", "vivo_volume_ic_audio_noti_mute.png", "vivo_volume_ic_ringer_silent.png"},
                    {"ring", "vivo_volume_ic_audio_ring_notif_new", "vivo_volume_ic_audio_ring_notif.png", "vivo_volume_ic_audio_ring_notif_vibrate.png",
                            "vivo_volume_ic_ringer_nofi.png", "vivo_volume_ic_ringer_vibrate.png"},
                    {"noti", "vivo_volume_ic_audio_noti_new", "vivo_volume_ic_audio_noti.png"},
                    {"clock", "vivo_volume_ic_audio_clock_new", "vivo_volume_ic_audio_clock.png", "vivo_volume_ic_audio_clock_mute.png"}
            };
            for (String[] vm : volMap) {
                byte[] vLight = readRawIfPresent(r, "theme/vol/vol_" + vm[0] + "_light.png");
                byte[] vDark = readRawIfPresent(r, "theme/vol/vol_" + vm[0] + "_dark.png");
                if (vLight != null) {
                    for (int idx = 2; idx < vm.length; idx++) {
                        pluginExtra.put(vm[idx], vLight);
                        sysui.put(vm[idx], vLight);
                    }
                    pluginExtra.put(vm[1] + ".png", vLight);
                    sysui.put(vm[1] + ".png", vLight);
                }
                if (vDark != null) {
                    pluginExtra.put(vm[1] + "_dark.png", vDark);
                    sysui.put(vm[1] + "_dark.png", vDark);
                }
            }
            byte[] rawMusicBg = readRawIfPresent(r, "theme/qs_music_tile_bg.png");
            if (rawMusicBg != null) pluginExtra.put("control_center_music_qs_tile_bg.png", rawMusicBg);
            byte[] rawFooterVol = readRawIfPresent(r, "theme/footer_volume_bg.png");
            if (rawFooterVol != null) pluginExtra.put("vivo_footer_volume_bg.png", rawFooterVol);

            // Power Menu 4 icons (OS 4-7)
            for (String[] pm : POWER_MENU_MAP) {
                byte[] rawPw = readRawIfPresent(r, "theme/power/" + pm[0] + ".png");
                if (rawPw != null) {
                    sysui.put(pm[1], rawPw);
                    pluginExtra.put(pm[1], rawPw);
                }
            }
            byte[] lsIndDark = readRawIfPresent(r, "theme/lock_unlock_indicator_dark.png");
            if (lsIndDark != null) {
                pluginExtra.put("vivo_keyguard_nature_unlock_indicator_dark.png", lsIndDark);
                pluginExtra.put("vivo_keyguard_nature_unlock_indicator_dark_shaow.png", lsIndDark);
            }
            byte[] lsIndWhite = readRawIfPresent(r, "theme/lock_unlock_indicator_white.png");
            if (lsIndWhite != null) {
                pluginExtra.put("vivo_keyguard_nature_unlock_indicator_white.png", lsIndWhite);
                pluginExtra.put("vivo_keyguard_nature_unlock_indicator_white_shaow.png", lsIndWhite);
            }
            for (String[] lsMap : new String[][]{
                    {"theme/lock_pin_key_bg.png", "keyguard_pin_key_bg.png"},
                    {"theme/lock_pin_dot_empty.png", "keyguard_pin_dot_empty.png"},
                    {"theme/lock_pin_dot_filled.png", "keyguard_pin_dot_filled.png"},
                    {"theme/lock_quick_bg.png", "vivo_keyguard_shortcut_bg.png"},
                    {"theme/lock_charge_icon.png", "vivo_keyguard_quick_charge_background.png"}
            }) {
                byte[] rawLs = readRawIfPresent(r, lsMap[0]);
                if (rawLs != null) {
                    pluginExtra.put(lsMap[1], rawLs);
                    sysui.put(lsMap[1], rawLs);
                }
            }
            putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
            modules++;

            // OriginOS 4-7 Control Center (com.vivo.systemuiplugin — whitelisted in mSupportGlobalThemePackagesFos)
            LinkedHashMap<String, Boolean> pluginBools = new LinkedHashMap<>();
            pluginBools.put("new_style", Boolean.TRUE);
            pluginBools.put("is_color_style", Boolean.TRUE);
            LinkedHashMap<String, String> pluginColors = new LinkedHashMap<>();
            pluginColors.put("vivo_qs_tile_active_color_default", m.accent);
            pluginColors.put("vivo_qs_tile_color_blue", m.accent);
            pluginColors.put("vivo_qs_tile_color_blue_normal", m.accent);
            pluginColors.put("vivo_qs_tile_icon_color_them_default_on", m.accent);
            pluginColors.put("vivo_qs_tile_icon_color_them_default_on2", "#FFD48A2B");
            pluginColors.put("vivo_qs_tile_icon_color_them_default_on8", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_main_color", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_main_color_local", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_icon_color_active", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_icon_color_active_local", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_22_bg_color_active", m.accent);
            pluginColors.put("vivo_qs_tile_whole_theme_11_bg_color_active", withAlphaHex(m.surfaceCardLight, "E6"));
            pluginColors.put("vivo_qs_tile_whole_theme_12_bg_color_active", withAlphaHex(m.surfaceCardLight, "E6"));
            pluginColors.put("vivo_qs_tile_whole_theme_11_bg_color_inactive", withAlphaHex(m.accent, "40"));
            pluginColors.put("vivo_qs_tile_whole_theme_special_bg_color_inactive", withAlphaHex(m.accent, "40"));
            pluginColors.put("vivo_volume_default_color_blue", m.accent);
            pluginColors.put("vigour_color_track_gradient_startcolor", m.accent);
            pluginColors.put("vigour_color_track_gradient_startcolor_for_gray", m.accent);
            pluginColors.put("vivo_volume_whole_theme_progress_color_light", m.accent);
            pluginColors.put("vivo_volume_whole_theme_progress_color_dark", m.accent);
            pluginColors.put("vivo_volume_whole_theme_background_color_light", withAlphaHex(m.qsInactiveBgLight, "EB"));
            pluginColors.put("vivo_volume_whole_theme_background_color_dark", withAlphaHex(m.qsInactiveBgDark, "E6"));
            pluginColors.put("vivo_volume_whole_theme_icon_color_light", m.textPrimaryLight);
            pluginColors.put("vivo_volume_whole_theme_icon_color_dark", m.textPrimaryDark);
            pluginColors.put("vivo_volume_whole_theme_sheet_bg_color_light", withAlphaHex(m.surfaceCardLight, "F2"));
            pluginColors.put("vivo_volume_whole_theme_sheet_bg_color_dark", withAlphaHex(m.surfaceCardDark, "F2"));
            pluginColors.put("vivo_volume_whole_theme_sheet_font_color_light", withAlphaHex(m.textPrimaryLight, "CC"));
            pluginColors.put("vivo_volume_whole_theme_sheet_font_color_dark", withAlphaHex(m.textPrimaryDark, "E6"));
            pluginColors.put("vivo_volume_whole_theme_tip_bg_color_light", withAlphaHex(m.surfaceCardLight, "F5"));
            pluginColors.put("vivo_volume_whole_theme_tip_bg_color_dark", withAlphaHex(m.surfaceCardDark, "F5"));
            pluginColors.put("vivo_volume_whole_theme_tip_font_color_light", m.textPrimaryLight);
            pluginColors.put("vivo_volume_whole_theme_tip_font_color_dark", m.textPrimaryDark);
            pluginColors.put("vivo_volume_whole_theme_tip_icon_color_light", m.textPrimaryLight);
            pluginColors.put("vivo_volume_whole_theme_tip_icon_color_dark", m.accent);
            pluginColors.put("vivo_volume_seekbar_color_for_blur_new", m.accent);
            pluginColors.put("vivo_volume_seekbar_color_for_no_blur_new", m.accent);
            pluginColors.put("vivo_volume_seekbar_color_for_gray", m.accent);
            pluginColors.put("vivo_volume_seekbar_bg_color_for_brief_dialog_row_no_blur_new", withAlphaHex(m.qsInactiveBgLight, "EB"));
            pluginColors.put("vivo_volume_seekbar_bg_color_for_expand_dialog_row_blur_new", withAlphaHex(m.qsInactiveBgLight, "EB"));
            pluginColors.put("vivo_volume_seekbar_bg_color_for_expand_dialog_row_no_blur_new", withAlphaHex(m.qsInactiveBgLight, "EB"));
            pluginColors.put("vivo_volume_dialog_color_normal_new", withAlphaHex(m.surfaceCardLight, "F2"));
            pluginColors.put("vivo_volume_dialog_color_night_mode_new", withAlphaHex(m.surfaceCardDark, "F2"));
            pluginColors.put("vivo_volume_icon_color_for_light_mode_new", m.textPrimaryLight);
            pluginColors.put("vivo_volume_icon_color_for_night_mode_new", m.textPrimaryDark);
            pluginColors.put("vivo_volume_icon_color_for_theme", m.textPrimaryLight);
            pluginColors.put("vivo_footer_volume_background_color", withAlphaHex(m.qsInactiveBgLight, "EB"));
            pluginColors.put("vivo_footer_volume_progress_color", m.accent);
            pluginColors.put("vivo_qs_volume_detail_item_select_color", m.accent);
            pluginColors.put("vivo_qs_tile_disable_color_default", withAlphaHex(m.surfaceCardLight, "99"));
            pluginColors.put("vivo_qs_tile_group_bg_color_active_theme_default", withAlphaHex(m.surfaceCardLight, "F2"));
            pluginColors.put("vivo_qs_focus_mode_bg_active_color", withAlphaHex(m.accent, "E6"));
            pluginColors.put("vivo_qs_focus_mode_bg_un_active_color", withAlphaHex(m.surfaceCardLight, "CC"));
            pluginColors.put("vivo_qs_music_bg_disabled_color", withAlphaHex(m.surfaceCardLight, "E0"));
            pluginColors.put("vivo_qs_tile_tint_active", "#FFFFFBF5");
            pluginColors.put("vivo_qs_tile_tint_inactive", m.textSecondaryLight);
            pluginColors.put("vivo_qs_tile_icon_color_them_default_off", withAlphaHex(m.textPrimaryLight, "99"));
            pluginColors.put("vivo_qs_tile_text_color_active_theme_default", m.accent);
            pluginColors.put("vivo_qs_tile_text_color_theme_default", m.textPrimaryLight);
            pluginColors.put("vivo_qs_tile_label_color", "#FFFFFBF5");
            pluginColors.put("vivo_qs_tile_name_color", withAlphaHex(m.textPrimaryLight, "99"));
            pluginColors.put("vivo_qs_tile_text_dark_color", m.textPrimaryLight);
            pluginColors.put("vivo_qs_brightness_detail_bar_background_color", withAlphaHex(m.qsInactiveBgLight, "CC"));
            pluginColors.put("vivo_qs_brightness_detail_bar_progress_color", m.surfaceCardLight);
            pluginColors.put("vivo_qs_brightness_slide_mirror_bg", withAlphaHex(m.qsInactiveBgLight, "99"));
            pluginColors.put("vivo_volume_row_slide_background", withAlphaHex(m.qsInactiveBgLight, "CC"));
            pluginColors.put("vivo_volume_dialog_color_normal", m.surfaceCardLight);
            pluginColors.put("vivo_volume_dialog_icon_frame_color_normal", m.surfaceCardLight);
            pluginColors.put("vivo_panel_floor_cover_color", withAlphaHex(m.surfaceLight, "66"));
            pluginColors.put("vivo_panel_floor_cover_color_for_static_bg", withAlphaHex(m.surfaceLight, "85"));
            pluginColors.put("vivo_panel_floor_cover_color_panel", withAlphaHex(m.surfaceLight, "66"));
            pluginColors.put("vivo_panel_floor_cover_night_color", withAlphaHex(m.surfaceDark, "99"));
            pluginColors.put("vivo_panel_floor_cover_normal_color", withAlphaHex(m.surfaceLight, "9E"));
            putQsBatteryColors(pluginColors, m);
            pluginColors.put("vivo_battery_color_dark", m.textPrimaryLight);
            pluginColors.put("vivo_battery_color_light", "#FFFFFDF9");
            pluginColors.put("vivo_battery_icon_color_dark", m.textPrimaryLight);
            pluginColors.put("vivo_battery_icon_color_light", "#FFFFFDF9");
            pluginColors.put("vivo_battery_color_percent_in_dark", withAlphaHex(m.textPrimaryLight, "B3"));
            pluginColors.put("vivo_battery_color_percent_in_light", "#B8FFFDF9");
            pluginColors.put("vivo_battery_color_percent_in_light_full", "#FFFFFDF9");
            pluginColors.put("vivo_battery_color_level_low", "#FFC94A38");
            pluginColors.put("vivo_battery_color_save_mode", "#FFD48A2B");
            pluginColors.put("vivo_battery_color_engine_charge", "#FF3B9A60");
            pluginColors.put("vivo_battery_text_color_black", m.textPrimaryLight);
            pluginColors.put("vivo_battery_text_color_white", "#FFFFFDF9");
            pluginColors.put("vivo_theme_default", m.accent);
            pluginColors.put("vivo_highlight_text_color", m.accent);
            pluginColors.put("vivo_qs_music_blue_white_color", m.accent);
            pluginColors.put("vivo_qs_tile_text_color_active_theme_blue_green", "#FFFFFBF5");
            pluginColors.put("vivo_qs_focus_mode_bg_active_color_for_style_two", withAlphaHex(m.accent, "E6"));
            pluginColors.put("vivo_qs_focus_mode_bg_un_active_color_for_style_two", withAlphaHex(m.surfaceCardLight, "CC"));
            pluginColors.put("vivo_qs_focus_mode_title_active_color", m.textPrimaryLight);
            pluginColors.put("vivo_qs_focus_mode_title_un_active_color", withAlphaHex(m.textPrimaryLight, "87"));
            pluginColors.put("vivo_qs_tile_color_disabled", withAlphaHex(m.surfaceCardLight, "A6"));
            pluginColors.put("vivo_volume_row_header_text_color", m.textPrimaryLight);
            pluginColors.put("vivo_volume_icon_color_for_night_mode", m.textPrimaryDark);
            LinkedHashMap<String, byte[]> sysuiPlugin = new LinkedHashMap<>();
            sysuiPlugin.put("theme_values.xml", vivoThemeValuesXml(pluginColors, null, null, null, pluginBools).getBytes(StandardCharsets.UTF_8));
            sysuiPlugin.putAll(pluginExtra);
            putNestedZip(outer, "com.vivo.systemuiplugin", tempDir, sysuiPlugin, cancelled);
            modules++;

            String warmCard = blendHex(m.surfaceLight, m.accent, 0.04);
            String clockCard = blendHex(m.surfaceLight, m.accent, 0.05);

            // Global vivo framework
            LinkedHashMap<String, String> vDimens = new LinkedHashMap<>();
            vDimens.put("vigour_bool_btn_hand_maxwidth", "0dp");
            LinkedHashMap<String, String> vDrawables = new LinkedHashMap<>();
            vDrawables.put("preference_background_color", warmCard);
            vDrawables.put("search_resoult_bg_light", m.surfaceLight);
            vDrawables.put("search_resoult_bg_dark", m.surfaceDark);
            LinkedHashMap<String, String> vColors = new LinkedHashMap<>();
            vColors.put("originui_vclickdrawable_card_click_background_global_theme", "#00FFFFFF");
            vColors.put("vivo_window_statusbar_bg_color", m.surfaceLight);
            vColors.put("window_Title_Shadow_Color_light", "#00000000");
            vColors.put("window_Title_Shadow_Color_dark", "#00000000");
            vColors.put("windowTitleShadowColor", "#00000000");
            vColors.put("window_Title_Color_light", m.textPrimaryLight);
            vColors.put("window_Title_Color_dark", m.textPrimaryDark);
            vColors.put("windowTitleColor", m.textPrimaryLight);
            vColors.put("title_btn_text_defualt_normal_light", m.accent);
            vColors.put("title_btn_text_defualt_normal_dark", m.accent);
            vColors.put("title_btn_text_defualt_normal", m.accent);
            vColors.put("title_btn_text_defualt_pressed_light", accentAlpha);
            vColors.put("title_btn_text_defualt_pressed_dark", accentAlpha);
            vColors.put("title_btn_text_defualt_pressed", accentAlpha);
            vColors.put("color_communication_center_light", m.accent);
            vColors.put("color_communication_center_dark", m.accent);
            vColors.put("color_communication_center_normal", m.accent);
            vColors.put("color_communication_center_pressed", accentAlpha);
            vColors.put("color_communication_center_disabled", accentAlpha);
            vColors.put("color_personal_center_light", m.accent);
            vColors.put("color_personal_center_dark", m.accent);
            vColors.put("color_persional_center_normal", m.accent);
            vColors.put("color_persional_center_pressed", accentAlpha);
            vColors.put("color_persional_center_disabled", accentAlpha);
            vColors.put("color_internet_center_light", m.accent);
            vColors.put("color_internet_center_dark", m.accent);
            vColors.put("color_internet_center_normal", m.accent);
            vColors.put("color_internet_center_pressed", accentAlpha);
            vColors.put("color_internet_center_disabled", accentAlpha);
            vColors.put("color_multimedia_center_light", m.accent);
            vColors.put("color_multimedia_center_dark", m.accent);
            vColors.put("color_multimedia_center_normal", m.accent);
            vColors.put("color_multimedia_center_pressed", accentAlpha);
            vColors.put("color_multimedia_center_disabled", accentAlpha);
            vColors.put("selected_item_color_light", m.accent);
            vColors.put("selected_item_color_dark", m.accent);
            vColors.put("vivoSelectedItemColor", m.accent);
            vColors.put("contextmenu_item_textmore_normal_light", m.accent);
            vColors.put("contextmenu_item_textmore_normal_dark", m.accent);
            vColors.put("contextmenu_item_textmore_normal", m.accent);
            vColors.put("contextmenu_item_textmore_pressed_light", accentAlpha);
            vColors.put("contextmenu_item_textmore_pressed_dark", accentAlpha);
            vColors.put("contextmenu_item_textmore_pressed", accentAlpha);
            vColors.put("primary_text_normal_light", m.textPrimaryLight);
            vColors.put("primary_text_normal_dark", m.textPrimaryDark);
            vColors.put("preference_title_text_color", m.textPrimaryLight);
            vColors.put("text_normal_color", m.textPrimaryLight);
            vColors.put("secondary_text_normal_light", m.textSecondaryLight);
            vColors.put("secondary_text_normal_dark", m.textSecondaryDark);
            vColors.put("preference_summary_text_color", m.textSecondaryLight);
            vColors.put("vivoPreferenceCatetoryColor", m.accent);
            vColors.put("vivoPreferenceCatetoryColorLight", m.accent);
            vColors.put("vivoPreferenceCatetoryColorDark", m.accent);
            vColors.put("vivoPreferenceSummaryColor", m.textSecondaryLight);
            vColors.put("vivoPreferenceSummaryColorLight", m.textSecondaryLight);
            vColors.put("vivoPreferenceSummaryColorDark", m.textSecondaryDark);
            vColors.put("dialog_title_color", m.textPrimaryLight);
            vColors.put("dialog_text_color", m.textSecondaryLight);
            vColors.put("dialog_btn_text_normal_light", m.accent);
            vColors.put("dialog_btn_text_normal_dark", m.accent);
            vColors.put("dialog_btn_text_normal", m.accent);
            vColors.put("edittext_hint_color_light", m.textSecondaryLight);
            vColors.put("edittext_hint_color_dark", m.textSecondaryDark);
            vColors.put("round_edittext_color_light", m.textPrimaryLight);
            vColors.put("round_edittext_color_dark", m.textPrimaryDark);

            LinkedHashMap<String, byte[]> vivoFw = new LinkedHashMap<>();
            vivoFw.put("theme_values.xml", vivoThemeValuesXml(vColors, vDrawables, vDimens, null).getBytes(StandardCharsets.UTF_8));
            byte[] winL1600 = renderImageNinePatch(r, UI_BG_LIGHT, 720, 1600, m.surfaceLight);
            byte[] winL1600C = renderImageCompiledNinePatch(r, UI_BG_LIGHT, 720, 1600, m.surfaceLight);
            byte[] winD1600 = renderImageNinePatch(r, UI_BG_DARK, 720, 1600, m.surfaceDark);
            byte[] winD1600C = renderImageCompiledNinePatch(r, UI_BG_DARK, 720, 1600, m.surfaceDark);
            byte[] winL19x5 = renderImageNinePatch(r, UI_BG_LIGHT, 720, 1560, m.surfaceLight);
            byte[] winL20x5 = renderImageNinePatch(r, UI_BG_LIGHT, 720, 1640, m.surfaceLight);
            byte[] uiBgLPng = r.hasFullThemeAsset(UI_BG_LIGHT) ? renderAsset(r, UI_BG_LIGHT, 1080, 2400, true) : null;
            byte[] uiBgDPng = r.hasFullThemeAsset(UI_BG_DARK) ? renderAsset(r, UI_BG_DARK, 1080, 2400, true) : null;
            if (uiBgLPng != null) {
                vivoFw.put("vigour_window_bg_light.png", uiBgLPng);
                vivoFw.put("vigour_window_settting_background_light.png", uiBgLPng);
            }
            if (uiBgDPng != null) {
                vivoFw.put("vigour_window_bg_dark.png", uiBgDPng);
                vivoFw.put("vigour_window_settting_background_dark.png", uiBgDPng);
            }
            putVivoPair(vivoFw, "vigour_window_bg_light.9.png", new byte[][]{winL1600, winL1600C}, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_window_bg_dark.9.png", new byte[][]{winD1600, winD1600C}, legacySw360NpTc);
            vivoFw.put("res/drawable-19x5-9/vigour_window_bg_light.9.png", winL19x5);
            vivoFw.put("res/drawable-20x5-9/vigour_window_bg_light.9.png", winL20x5);
            putVivoPair(vivoFw, "vigour_window_settting_background_light.9.png", new byte[][]{winL1600, winL1600C}, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_window_settting_background_dark.9.png", new byte[][]{winD1600, winD1600C}, legacySw360NpTc);
            vivoFw.put("res/drawable-19x5-9/vigour_window_settting_background_light.9.png", winL19x5);
            vivoFw.put("res/drawable-20x5-9/vigour_window_settting_background_light.9.png", winL20x5);
            putVivoPair(vivoFw, "vigour_activity_title_bar_bg_light.9.png", renderCleanBarPair(176, 138, m.surfaceLight, null, false), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_activity_title_bar_bg_dark.9.png", renderCleanBarPair(176, 138, m.surfaceDark, null, false), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_bottom_bar_bg_light.9.png", renderCleanBarPair(176, 138, warmCard, "#18261E18", true), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_bottom_bar_bg_dark.9.png", renderCleanBarPair(176, 138, m.surfaceCardDark, "#20FFFFFF", true), legacySw360NpTc);
            int cardR = Math.min(rad, 28);
            byte[][] pref176T = renderTransparentNinePatchPair(176, 138);
            byte[][] pref50T = renderTransparentNinePatchPair(50, 140);
            putVivoPair(vivoFw, "vigour_preference_round_bg_light.9.png", pref176T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_round_bg_dark.9.png", pref176T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_round_bg_selected_light.9.png", renderCardNinePatchPair(176, 138, m.mmsBubbleInLight, m.mmsBubbleInLight, cardR, variant, 0, 20, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_round_bg_selected_dark.9.png", renderCardNinePatchPair(176, 138, m.mmsBubbleInDark, m.mmsBubbleInDark, cardR, variant, 0, 20, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_bottom_bg_light.9.png", pref176T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_bottom_bg_dark.9.png", pref176T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_bottom_bg_selected_light.9.png", renderCardNinePatchPair(176, 138, m.mmsBubbleInLight, m.mmsBubbleInLight, cardR, variant, 0, 20, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_bottom_bg_selected_dark.9.png", renderCardNinePatchPair(176, 138, m.mmsBubbleInDark, m.mmsBubbleInDark, cardR, variant, 0, 20, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_top_bg_normal_light.9.png", pref50T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_top_bg_normal_dark.9.png", pref50T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_top_bg_selected_light.9.png", renderCardNinePatchPair(50, 140, m.mmsBubbleInLight, m.mmsBubbleInLight, cardR, variant, 0, 12, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_top_bg_selected_dark.9.png", renderCardNinePatchPair(50, 140, m.mmsBubbleInDark, m.mmsBubbleInDark, cardR, variant, 0, 12, 12), legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_unround_bg_light.9.png", pref50T, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_preference_unround_bg_dark.9.png", pref50T, legacySw360NpTc);
            byte[][] searchLPair = renderSoftPillPair(160, 90, "#F2FAF3E8", "#288C6D53", 44);
            byte[][] searchDPair = renderSoftPillPair(160, 90, "#CC26201C", "#2EFFFFFF", 44);
            putVivoPair(vivoFw, "vigour_list_search_bg_normal_light.9.png", searchLPair, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_list_search_bg_normal_dark.9.png", searchDPair, legacySw360NpTc);
            putVivoPair(vivoFw, "vigour_list_search_bar_bg_light.9.png", searchLPair, legacySw360NpTc);
            byte[][] dlgL = renderCardNinePatchPair(160, 120, m.surfaceCardLight, m.accent, cardR, variant, 3, 20, 14);
            byte[][] dlgD = renderCardNinePatchPair(160, 120, m.surfaceCardDark, m.accent, cardR, variant, 3, 20, 14);
            byte[] dlgLSrc9 = readRawIfPresent(r, "theme/dialog_full_light.9.png");
            if (dlgLSrc9 == null) dlgLSrc9 = dlgL[0];
            byte[] dlgDSrc9 = readRawIfPresent(r, "theme/dialog_full_dark.9.png");
            if (dlgDSrc9 == null) dlgDSrc9 = dlgD[0];
            byte[][] dlgLOut = new byte[][]{dlgLSrc9, dlgL[1]};
            byte[][] dlgDOut = new byte[][]{dlgDSrc9, dlgD[1]};
            for (String part : new String[]{"full", "top", "middle", "bottom"}) {
                putVivoPair(vivoFw, "vigour_dialog_" + part + "_light.9.png", dlgLOut, legacySw360NpTc);
                putVivoPair(vivoFw, "vigour_dialog_" + part + "_dark.9.png", dlgDOut, legacySw360NpTc);
            }
            putVivoPair(vivoFw, "vigour_dialog_full_light_os2.9.png", dlgLOut, legacySw360NpTc);
            byte[] closeL = readRawIfPresent(r, "theme/dialog_close_light.png");
            if (closeL != null) vivoFw.put("vigour_dialog_close_btn_light.png", closeL);
            byte[] closeD = readRawIfPresent(r, "theme/dialog_close_dark.png");
            if (closeD != null) vivoFw.put("vigour_dialog_close_btn_dark.png", closeD);
            vivoFw.put("vigour_divider_horizontal_light.9.png", renderSolidNinePatch(24, 2, m.indicatorInactive, null, null));
            vivoFw.put("vigour_divider_horizontal_dark.9.png", renderSolidNinePatch(24, 2, m.qsInactiveBgDark, null, null));
            putControlPair(vivoFw, r, "theme/switch_track_on.png", "vigour_bool_btn_bg_on", 150, 90);
            putControlPair(vivoFw, r, "theme/switch_track_off.png", "vigour_bool_btn_bg_off", 150, 90);
            putControlPair(vivoFw, r, "theme/switch_thumb_normal.png", "vigour_bool_btn_hand_normal", 60, 60);
            putControlPair(vivoFw, r, "theme/switch_thumb_disabled.png", "vigour_bool_btn_hand_disabled", 60, 60);
            putControlPair(vivoFw, r, "theme/check_on.png", "vigour_btn_check_on_normal", 117, 116);
            putControlPair(vivoFw, r, "theme/check_off.png", "vigour_btn_check_off_normal", 117, 116);
            putControlPair(vivoFw, r, "theme/radio_on.png", "vigour_btn_radio_on_normal", 117, 116);
            putControlPair(vivoFw, r, "theme/radio_off.png", "vigour_btn_radio_off_normal", 117, 116);
            putControlPair(vivoFw, r, "theme/seek_thumb.png", "vigour_seek_thumb_normal", 88, 88);
            byte[] swOnRaw = readRawIfPresent(r, "theme/switch_track_on.png");
            byte[] swOffRaw = readRawIfPresent(r, "theme/switch_track_off.png");
            if (swOnRaw != null) {
                vivoFw.put("vigour_bool_btn_bg_press.png", swOnRaw);
                vivoFw.put("vigour_switch_btn_bg_on_light.png", swOnRaw);
            }
            if (swOffRaw != null) {
                vivoFw.put("vigour_bool_btn_bg_normal.png", swOffRaw);
                vivoFw.put("vigour_switch_btn_bg_off_light.png", swOffRaw);
            }
            byte[] thN9 = readRawIfPresent(r, "theme/switch_thumb_normal.9.png");
            if (thN9 != null) {
                vivoFw.put("vigour_bool_btn_hand_normal_light.9.png", thN9);
                vivoFw.put("vigour_bool_btn_hand_normal_dark.9.png", thN9);
                vivoFw.put("vigour_switch_btn_hand_normal_light.9.png", thN9);
            }
            byte[] thD9 = readRawIfPresent(r, "theme/switch_thumb_disabled.9.png");
            if (thD9 != null) {
                vivoFw.put("vigour_bool_btn_hand_disabled_light.9.png", thD9);
                vivoFw.put("vigour_bool_btn_hand_disabled_dark.9.png", thD9);
            }
            byte[] hlPng = encodeTransparentPng(6, 42);
            byte[] hrPng = encodeTransparentPng(31, 31);
            for (String state : new String[]{"normal", "disabled"}) {
                for (String modeTag : new String[]{"light", "dark"}) {
                    vivoFw.put("vigour_bool_btn_handleft_" + state + "_" + modeTag + ".png", hlPng);
                    vivoFw.put("vigour_bool_btn_handright_" + state + "_" + modeTag + ".png", hrPng);
                }
            }
            putNestedZip(outer, "vivo", tempDir, vivoFw, cancelled);
            modules++;

            // Launcher (real <vivo_theme_values>: dark-ink icon_title_color, badge_bg_color, dialogs & popups)
            byte[][] fbPair = renderCardNinePatchPair(220, 259, m.folderBgLight, "#73FFF6E8", 36, variant, 2, 18, 18);
            LinkedHashMap<String, String> lColors = new LinkedHashMap<>();
            lColors.put("icon_title_shadow_color", "#00FFFFFF");
            lColors.put("icon_title_color", m.folderTextLight);
            lColors.put("icon_title_color_black_style", m.folderTextLight);
            lColors.put("badge_bg_color", m.accent);
            lColors.put("internal_widget_management_primary_color", m.textPrimaryLight);
            lColors.put("internal_widget_management_secondary_color", m.textSecondaryLight);
            lColors.put("internal_widget_management_already_installed_color", m.accent);
            lColors.put("internal_widget_management_need_install_color", m.textSecondaryLight);
            LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
            launcher.put("theme_values.xml", vivoThemeValuesXml(lColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            launcher.put("folder_background.9.png", fbPair[0]);
            if (legacySw360NpTc) {
                launcher.put("res/drawable-sw360dp-xxhdpi/folder_background.9.png", fbPair[1]);
            }
            launcher.put("originui_dialog_background_rom13_5.9.png", dlgLSrc9);
            launcher.put("originui_sheet_bg_rom14_0.9.png", dlgLSrc9);
            launcher.put("vigour_dialog_full_light.9.png", dlgLSrc9);
            launcher.put("launcher_vigour_popup_background.9.png", dlgL[0]);
            launcher.put("launcher_vigour_popup_background_night.9.png", dlgD[0]);
            putNestedZip(outer, "com.bbk.launcher2", tempDir, launcher, cancelled);
            modules++;

            // Settings
            LinkedHashMap<String, String> stColors = new LinkedHashMap<>();
            stColors.put("preference_background_color", warmCard);
            stColors.put("origin_settings_bg", "#00000000");
            stColors.put("origin_settings_bg_rom13", "#00000000");
            stColors.put("origin_settings_bg_rom15", "#00000000");
            stColors.put("origin_settings_bg_rom16", "#00000000");
            stColors.put("preference_card_background_rom15_0", warmCard);
            stColors.put("preference_card_background_rom16_0", warmCard);
            stColors.put("originui_vtoolbar_aiosbg_color_light", m.surfaceLight);
            stColors.put("originui_vtoolbar_aiosbg_color_dark", m.surfaceDark);
            stColors.put("dashboard_summary_color", m.textSecondaryLight);
            LinkedHashMap<String, byte[]> settings = new LinkedHashMap<>();
            settings.put("theme_values.xml", vivoThemeValuesXml(stColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            settings.put("divider_62dip.9.png", renderSolidNinePatch(64, 2, m.indicatorInactive, null, null));
            String[][] stIconMap = new String[][]{
                    {"display", "96", "ic_settings_display_high.png", "ic_settings_display_low.png", "ic_settings_display.png",
                            "ic_settings_light_item.png", "ic_settings_theme_item.png", "com_android_systemui.png"},
                    {"sound", "96", "ic_settings_sound_high.png", "ic_settings_sound_low.png", "ic_settings_sound_item.png"},
                    {"wifi", "96", "ic_settings_network.png", "ic_settings_network_item.png", "ic_settings_wifi_bbk_item.png",
                            "ic_extra_network_connection_settings.png", "ic_settings_satellite_communication.png", "ic_settings_network_disable.png"},
                    {"bt", "96", "ic_settings_bluetooth.png", "ic_settings_bluetooth_item.png"},
                    {"battery", "96", "ic_settings_battery_white.png", "com_iqoo_powersaving.png"},
                    {"storage", "96", "ic_settings_memory.png", "ic_settings_ram_item.png"},
                    {"security", "96", "ic_settings_security.png", "ic_vivo_privacy.png", "ic_application_permission_settings.png"},
                    {"aod", "96", "ic_settings_aod.png"},
                    {"finger_face", "96", "ic_settings_finger_face.png", "ic_settings_finger.png", "ic_settings_face.png"},
                    {"game", "96", "ic_settings_game.png"},
                    {"jovi", "96", "ic_settings_jovi.png", "ic_ai_settings.png"},
                    {"accounts", "96", "ic_settings_accounts.png", "ic_settings_account_item.png", "ic_wallet_and_payment.png"},
                    {"accessibility", "96", "ic_settings_accessibility.png", "ic_shortcut_accessibility_settings.png", "ic_settings_screentime.png"},
                    {"about", "96", "ic_settings_about_device.png", "ic_about_phone.png", "ic_settings_airplane_item.png",
                            "ic_settings_backup.png", "ic_settings_date_time.png", "ic_settings_language.png",
                            "ic_settings_location.png", "ic_settings_emergency.png", "ic_settings_general_item.png"},
                    {"update", "96", "ic_system_management_settings.png", "ic_system_update.png", "ic_system_update_1.png"},
                    {"fan", "144", "ic_cooling_fan_image.png", "set_fan_light_layer0.png", "set_fan_layer1.png"}
            };
            for (String[] row : stIconMap) {
                String rel = "theme/settings/" + row[0] + ".png";
                if (r.hasFullThemeAsset(rel)) {
                    int sz = Integer.parseInt(row[1]);
                    byte[] icBytes = renderAsset(r, rel, sz, sz, true);
                    for (int i = 2; i < row.length; i++) settings.put(row[i], icBytes);
                }
            }
            byte[] trans84 = encodeTransparentPng(84, 84);
            settings.put("ic_system_update_2.png", trans84);
            settings.put("set_fan_light_layer1.png", trans84);
            settings.put("set_fan_light_layer2.png", trans84);
            if (r.hasFullThemeAsset("theme/settings/wifi.png")) {
                byte[] wifiIc = renderAsset(r, "theme/settings/wifi.png", 72, 72, true);
                for (int lvl = 1; lvl <= 4; lvl++) {
                    settings.put("ic_wifi_" + lvl + "_share.png", wifiIc);
                    settings.put("ic_wifi_" + lvl + "_wifi6.png", wifiIc);
                    settings.put("ic_wifi_" + lvl + "_wifi6_rom13.png", wifiIc);
                    settings.put("ic_wifi_lock_signal_" + lvl + "_rom13.png", wifiIc);
                }
            }
            if (r.hasFullThemeAsset("theme/settings/bt.png")) {
                byte[] btIc = renderAsset(r, "theme/settings/bt.png", 72, 72, true);
                settings.put("ic_bt_default_image.png", btIc);
                settings.put("ic_bt_headphones_a2dp.png", btIc);
                settings.put("ic_bt_headset_hfp.png", btIc);
                settings.put("ic_bt_cellphone.png", btIc);
                settings.put("ic_bt_laptop.png", btIc);
            }
            if (r.hasFullThemeAsset("theme/settings/security.png")) {
                byte[] secIc = renderAsset(r, "theme/settings/security.png", 72, 72, true);
                settings.put("lock.png", secIc);
                settings.put("key.png", secIc);
            }
            putIfPresent(settings, r, "theme/settings/about.png", "ic_scan.png", 72, 72, true);
            byte[] abOsWebp = readRawIfPresent(r, "theme/about_banner_os.webp");
            byte[] abGlowWebp = readRawIfPresent(r, "theme/about_banner_glow.webp");
            String[] aboutOsNames = new String[]{"about_phone_origin_os_rom14", "about_phone_origin_os_rom15", "about_phone_origin_os_rom16", "about_phone_origin_os_rom16_bg", "about_phone_origin_os_rom17", "CJo", "UU2"};
            String[] aboutGlowNames = new String[]{"about_phone_origin_os_rom14_land", "about_phone_origin_os_rom15_land", "about_phone_origin_os_rom16_land", "about_phone_origin_os_rom17_land", "To8", "mkk"};
            if (abOsWebp != null) {
                for (String nm : aboutOsNames) settings.put(nm + ".webp", abOsWebp);
            }
            if (abGlowWebp != null) {
                for (String nm : aboutGlowNames) settings.put(nm + ".webp", abGlowWebp);
            }
            if (r.hasFullThemeAsset("theme/about_banner_os.png")) {
                byte[] abPng = renderAsset(r, "theme/about_banner_os.png", 1248, 824, true);
                for (String nm : aboutOsNames) settings.put(nm + ".png", abPng);
            }
            if (r.hasFullThemeAsset("theme/about_banner_glow.png")) {
                byte[] agPng = renderAsset(r, "theme/about_banner_glow.png", 1440, 995, true);
                for (String nm : aboutGlowNames) settings.put(nm + ".png", agPng);
            }
            putNestedZip(outer, "com.android.settings", tempDir, settings, cancelled);
            modules++;

            // Shared full-size Dialpad & Tab art for both Dialer & Contacts
            LinkedHashMap<String, byte[]> sharedDialImgs = new LinkedHashMap<>();
            if (r.hasFullThemeAsset("theme/dialpad_bg.png")) {
                byte[] dpFull = renderAsset(r, "theme/dialpad_bg.png", 1080, 612, true);
                sharedDialImgs.put("bbk_dialpad_background.png", dpFull);
                sharedDialImgs.put("bbk_dialpad_background_small.png", dpFull);
                sharedDialImgs.put("bbk_dialpad_background_small_down.png", dpFull);
                sharedDialImgs.put("bbk_dialpad_background_stroke.png", dpFull);
                sharedDialImgs.put("bbk_dialpad_background_small_stroke.png", dpFull);
                sharedDialImgs.put("bbk_dialpad_background_small_down_stroke.png", dpFull);
                sharedDialImgs.put("dialer_bbk_dialpad_background.png", dpFull);
                sharedDialImgs.put("dialer_bbk_dialpad_background_stroke.png", dpFull);
            }
            String keySrc = r.hasFullThemeAsset("theme/dial_key_sel.png")
                    ? "theme/dial_key_sel.png"
                    : (r.hasFullThemeAsset("theme/dial_btn.png") ? "theme/dial_btn.png" : null);
            if (keySrc != null) {
                byte[] dkBytes = renderAsset(r, keySrc, 360, 153, true);
                String[] keys = new String[]{"0", "1", "2", "3", "4", "5", "6", "7", "8", "9", "star", "pound"};
                for (String k : keys) {
                    sharedDialImgs.put("bbk_dialer_" + k + "_sel.png", dkBytes);
                    sharedDialImgs.put("dialer_bbk_dialer_" + k + "_sel.png", dkBytes);
                }
            }
            if (r.hasFullThemeAsset("theme/dial_call_pill.png")) {
                byte[] cpNor = renderAsset(r, "theme/dial_call_pill.png", 361, 132, true);
                byte[] cpSel = r.hasFullThemeAsset("theme/dial_call_pill_sel.png")
                        ? renderAsset(r, "theme/dial_call_pill_sel.png", 361, 132, true) : cpNor;
                sharedDialImgs.put("bbk_dialer_call.png", cpNor);
                sharedDialImgs.put("bbk_dialer_call_sel.png", cpSel);
                sharedDialImgs.put("bg_dialpad_call_default.png", renderAsset(r, "theme/dial_call_pill.png", 420, 186, true));
                byte[] simPill = renderAsset(r, "theme/dial_call_pill.png", 306, 186, true);
                sharedDialImgs.put("bg_dialpad_call_sim1.png", simPill);
                sharedDialImgs.put("bg_dialpad_call_sim2.png", simPill);
            } else if (r.hasFullThemeAsset("theme/dial_call.png")) {
                byte[] dcBytes = renderAsset(r, "theme/dial_call.png", 168, 168, true);
                sharedDialImgs.put("bg_dialpad_call_default.png", dcBytes);
                sharedDialImgs.put("bg_dialpad_call_sim1.png", dcBytes);
            }
            if (r.hasFullThemeAsset("theme/dial_call_fab.png")) {
                sharedDialImgs.put("ic_dialpad_call_default.png", renderAsset(r, "theme/dial_call_fab.png", 228, 228, true));
                byte[] fab198 = renderAsset(r, "theme/dial_call_fab.png", 198, 198, true);
                sharedDialImgs.put("ic_theme_os2_bbk_dialer_call.png", fab198);
                sharedDialImgs.put("ic_theme_os2_bbk_dialer_call_press.png", fab198);
            }
            if (r.hasFullThemeAsset("theme/dial_del.png")) {
                byte[] del128 = renderAsset(r, "theme/dial_del.png", 128, 128, true);
                sharedDialImgs.put("bbk_dialer_del.png", del128);
                sharedDialImgs.put("bbk_dialer_del_gray.png", del128);
                sharedDialImgs.put("bbk_dialer_del_sel.png", del128);
            }
            for (String tabName : new String[]{"dialer", "contact", "collect"}) {
                putIfPresent(sharedDialImgs, r, "theme/dial_tab_" + tabName + "_nor.png", "theme_bottom_" + tabName + "_default.png", 72, 72, true);
                putIfPresent(sharedDialImgs, r, "theme/dial_tab_" + tabName + "_sel.png", "theme_bottom_" + tabName + "_sel.png", 72, 72, true);
            }
            // Clean uniform Dialer bottom & edit bars (matched to dialer key surface for seamless transition)
            byte[] bottomBarBg = encodeSolidRgbaPng(1080, 168, m.dialerKeyBgLight);
            byte[] editBarBg = encodeSolidRgbaPng(1080, 154, m.dialerKeyBgLight);
            sharedDialImgs.put("bbk_dialer_bottom_bg.png", bottomBarBg);
            sharedDialImgs.put("bbk_dialer_edittext_bg.png", editBarBg);
            sharedDialImgs.put("dialer_bbk_dialer_bottom_bg.png", bottomBarBg);
            sharedDialImgs.put("dialer_bbk_dialer_edittext_bg.png", editBarBg);
            sharedDialImgs.put("list_section_header.9.png", renderTransparentNinePatchPair(48, 48)[0]);

            // Dialer
            LinkedHashMap<String, String> dColors = new LinkedHashMap<>();
            dColors.put("theme_brand_color", m.accent);
            dColors.put("theme_brand_color_alpha", accentAlpha);
            dColors.put("calllog_fragment_statusbar_color_withouttitle", m.dialerBgLight);
            dColors.put("calllog_fragment_statusbar_color_withtitle", m.dialerBgLight);
            dColors.put("recent_calls_mode_color_select", m.surfaceCardLight);
            dColors.put("recent_calls_mode_color_default", m.accent);
            dColors.put("dialButton_text_color", m.textPrimaryLight);
            dColors.put("dialer_text_color", m.textPrimaryLight);
            dColors.put("fab_new_icon_bg", m.accent);
            dColors.put("theme_fab_bg_color", m.accent);
            dColors.put("dialer_fab_icon_bg", m.accent);
            dColors.put("floatingbtn_stroke_color", m.accent);
            dColors.put("colorPopupBackground", m.surfaceCardLight);
            LinkedHashMap<String, byte[]> dialer = new LinkedHashMap<>();
            dialer.put("theme_values.xml", vivoThemeValuesXml(dColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            dialer.putAll(sharedDialImgs);
            putNestedZip(outer, "com.android.dialer", tempDir, dialer, cancelled);
            modules++;

            // Contacts
            LinkedHashMap<String, String> cColors = new LinkedHashMap<>();
            cColors.put("calllog_fragment_statusbar_color_withouttitle", m.dialerBgLight);
            cColors.put("calllog_fragment_statusbar_color_withtitle", m.dialerBgLight);
            cColors.put("recent_calls_mode_color_select", m.surfaceCardLight);
            cColors.put("recent_calls_mode_color_default", m.accent);
            cColors.put("tab_indicator_color", m.accent);
            cColors.put("contact_tab_pressed_rom13", m.accent);
            cColors.put("contact_tab_unpressed_rom13", m.textSecondaryLight);
            cColors.put("contact_list_title_color", m.textPrimaryLight);
            cColors.put("dialer_text_color", m.textPrimaryLight);
            cColors.put("dialer_call_bg", m.dialerBgLight);
            cColors.put("vivo_contacts_list_and_index_header_bg_color", "#00000000");
            LinkedHashMap<String, List<String>> cArrays = new LinkedHashMap<>();
            cArrays.put("letter_tile_colors", Arrays.asList(
                    m.accent, m.accentSecondary, m.dialerCallBtn, m.qsActiveBg, m.accentPressed, m.indicatorActive
            ));
            LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
            contacts.put("theme_values.xml", vivoThemeValuesXml(cColors, null, null, cArrays).getBytes(StandardCharsets.UTF_8));
            contacts.putAll(sharedDialImgs);
            if (uiBgLPng != null) contacts.put("contact_bg.png", uiBgLPng);
            if (r.hasFullThemeAsset("theme/dialpad_bg.png")) {
                contacts.put("dialpad_bg.png", renderAsset(r, "theme/dialpad_bg.png", 1080, 612, true));
            }
            putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
            modules++;

            // InCallUI
            LinkedHashMap<String, String> icColors = new LinkedHashMap<>();
            icColors.put("incoming_dividerline_color", m.surfaceCardLight);
            icColors.put("incall_primary_text", m.textPrimaryDark);
            icColors.put("incall_button_normal", m.surfaceCardDark);
            icColors.put("incall_button_pressed", m.accent);
            icColors.put("incall_button_disable", withAlphaHex(m.textSecondaryDark, "80"));
            icColors.put("end_button_text_color", "#FFFFFFFF");
            LinkedHashMap<String, byte[]> incall = new LinkedHashMap<>();
            incall.put("theme_values.xml", vivoThemeValuesXml(icColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            if (uiBgDPng != null) incall.put("incall_bg.png", uiBgDPng);
            putNestedZip(outer, "com.android.incallui", tempDir, incall, cancelled);
            modules++;

            // MMS
            LinkedHashMap<String, String> mColors = new LinkedHashMap<>();
            mColors.put("mms_title_text_color", m.accent);
            mColors.put("compose_send_text_color", m.accent);
            mColors.put("compose_send_text_color_alpha", accentAlpha);
            mColors.put("context_font_color", m.mmsBubbleOutText);
            mColors.put("from_context_font_color", m.textPrimaryLight);
            mColors.put("recent_contact_background", m.surfaceCardLight);
            mColors.put("conversation_list_item_contact_font_color", m.textPrimaryLight);
            mColors.put("rcs_progress_bar_color", m.accent);
            mColors.put("rcs_new_conversation_bg_color", m.accent);
            mColors.put("rcs_header_view_bg_color", m.accent);
            int bubbleR = Math.min(rad, 22);
            byte[][] smsL = renderCardNinePatchPair(176, 138, m.mmsBubbleInLight, m.indicatorInactive, bubbleR, variant, 2, 16, 12);
            byte[][] smsR = renderCardNinePatchPair(176, 138, m.mmsBubbleOut, m.accentPressed, bubbleR, variant, 2, 16, 12);
            byte[] smsRp = renderCardNinePatch(176, 138, m.accentPressed, m.accentPressed, bubbleR, variant, 2, 16, 12);
            byte[][] smsCard = renderCardNinePatchPair(100, 98, m.surfaceCardLight, m.indicatorInactive, bubbleR, variant, 2, 14, 12);
            byte[] smsCardSrc = readRawIfPresent(r, "theme/sms_card_bg.9.png");
            if (smsCardSrc == null) smsCardSrc = smsCard[0];
            byte[] smsCardPSrc = readRawIfPresent(r, "theme/sms_card_bg_pressed.9.png");
            if (smsCardPSrc == null) smsCardPSrc = smsCardSrc;
            LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
            mms.put("theme_values.xml", vivoThemeValuesXml(mColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            mms.put("sms_left_bg.9.png", smsL[0]);
            mms.put("sms_left_pressed_bg.9.png", smsL[0]);
            mms.put("sms_right_bg.9.png", smsR[0]);
            mms.put("sms_right_bg_night.9.png", smsR[0]);
            mms.put("sms_right_pressed_bg.9.png", smsRp);
            mms.put("mms_bg.9.png", winL1600);
            mms.put("compose_content_bg.9.png", winL1600);
            mms.put("compose_bottom_bg.9.png", renderCleanBarPair(176, 138, m.surfaceCardLight, "#18261E18", true)[0]);
            mms.put("compose_head_bg.9.png", renderCleanBarPair(176, 138, m.surfaceLight, null, false)[0]);
            mms.put("edittext_bg.9.png", renderSoftPillPair(120, 72, "#E6FFFFFF", "#246D5E52", 34)[0]);
            mms.put("sms_card_view_bg.9.png", smsCardSrc);
            mms.put("sms_card_view_bg_pressed.9.png", smsCardPSrc);
            if (legacySw360NpTc) {
                mms.put("res/drawable-sw360dp-xxhdpi/sms_left_bg.9.png", smsL[1]);
                mms.put("res/drawable-sw360dp-xxhdpi/sms_right_bg.9.png", smsR[1]);
                mms.put("res/drawable-sw360dp-xxhdpi/compose_content_bg.9.png", winL1600C);
                mms.put("res/drawable-sw360dp-xxhdpi/sms_card_view_bg.9.png", smsCard[1]);
            }
            byte[] rawVerify = readRawIfPresent(r, "theme/sms_verify_icon.png");
            if (rawVerify != null) {
                mms.put("ic_verify_core_default_mms.png", rawVerify);
                mms.put("ic_verify_core_icon.png", rawVerify);
            }
            if (r.hasFullThemeAsset("theme/mms_empty.png")) {
                byte[] mmsEmp = renderAsset(r, "theme/mms_empty.png", 285, 198, true);
                mms.put("no_item_image_big.png", mmsEmp);
                mms.put("no_item_common_icon.png", mmsEmp);
                mms.put("res/drawable-sw360dp-xxhdpi/no_item_common_icon.png", mmsEmp);
                mms.put("ic_no_item_to_show_icon.png", mmsEmp);
                mms.put("res/drawable-sw360dp-xxhdpi/ic_no_item_to_show_icon.png", mmsEmp);
            }
            putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
            modules++;

            // FileManager
            LinkedHashMap<String, String> fmColors = new LinkedHashMap<>();
            fmColors.put("global_theme_color_black", m.accent);
            fmColors.put("bottom_tab_bar_background_color", m.surfaceLight);
            fmColors.put("bottom_tab_bar_bg_shadow_color", m.surfaceLight);
            fmColors.put("bottom_tab_bar_bg_stroke", m.dialerKeyBgLight);
            fmColors.put("recent_lv_title_header_bg", m.surfaceLight);
            fmColors.put("category_button_normal", "#00FFFFFF");
            fmColors.put("app_item_bg_color", "#00FFFFFF");
            fmColors.put("category_name_color", m.textPrimaryLight);
            fmColors.put("text_color_primary", m.textPrimaryLight);
            fmColors.put("common_bottom_text_pressed", accentAlpha);
            byte[][] fmSearch = renderSoftPillPair(160, 90, "#F2FAF3E8", "#288C6D53", 44);
            LinkedHashMap<String, byte[]> fm = new LinkedHashMap<>();
            fm.put("theme_values.xml", vivoThemeValuesXml(fmColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            fm.put("file_list_search_bg_normal_light.9.png", fmSearch[0]);
            if (legacySw360NpTc) {
                fm.put("res/drawable-sw360dp-xxhdpi/file_list_search_bg_normal_light.9.png", fmSearch[1]);
            }
            putIfPresent(fm, r, "theme/fm/folder.png", "folder_svg.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/doc.png", "doc_file_svg.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/pdf.png", "pdf_file_svg.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/xls.png", "xls_file_svg.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/txt.png", "txt_file_svg.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/local.png", "item_local_file.png", 72, 72, true);
            putIfPresent(fm, r, "theme/fm/backup.png", "item_backup.png", 72, 72, true);
            putIfPresent(fm, r, "theme/fm/download.png", "category_download.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/wechat.png", "category_wechat.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/qq.png", "category_qq.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/screenshot.png", "category_smartshot.png", 90, 90, true);
            putIfPresent(fm, r, "theme/fm/recorder.png", "category_recorder.png", 90, 90, true);
            putNestedZip(outer, "com.android.filemanager", tempDir, fm, cancelled);
            modules++;

            // BBKClock
            LinkedHashMap<String, String> clkColors = new LinkedHashMap<>();
            clkColors.put("theme_color", m.accent);
            clkColors.put("switch_on_bg_end_color", m.accent);
            clkColors.put("multiDisplay_text_blue", m.accent);
            clkColors.put("clock_origin", m.textPrimaryLight);
            clkColors.put("color_stopwatch_point", m.accent);
            clkColors.put("color_timer_text_color", m.textPrimaryLight);
            clkColors.put("alarm_label_normal", m.textPrimaryLight);
            clkColors.put("alarm_repeat_select", m.accent);
            clkColors.put("text_dark", m.textPrimaryLight);
            clkColors.put("theme_color_secondary", m.indicatorInactive);
            clkColors.put("card_background", clockCard);
            clkColors.put("world_list_nomal", clockCard);
            clkColors.put("color_timer_list_item_normal_background", clockCard);
            clkColors.put("jishi_picker_bg", m.dialerKeyBgLight);
            LinkedHashMap<String, byte[]> clk = new LinkedHashMap<>();
            clk.put("theme_values.xml", vivoThemeValuesXml(clkColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            clk.put("bbk_clockstyle_bg.9.png", winL1600);
            if (legacySw360NpTc) {
                clk.put("res/drawable-sw360dp-xxhdpi/bbk_clockstyle_bg.9.png", winL1600C);
            }
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_dial_day.png", 568, 568, true);
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_dial.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_night.png", "clock_dial_night.png", 568, 568, true);
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_plate_day_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_plate_day_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_night.png", "clock_plate_night_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_night.png", "clock_plate_night_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_plate_bg_circle.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_dial_day.png", "clock_plate_normal_bg_circle.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_hour.png", "clock_hand_hour.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_hour.png", "clock_hand_hour_day_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_hour.png", "clock_hand_hour_day_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_hour.png", "clock_hand_hour_night_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_hour.png", "clock_hand_hour_night_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_minute.png", "clock_hand_minute.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_minute.png", "clock_hand_minute_day_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_minute.png", "clock_hand_minute_day_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_minute.png", "clock_hand_minute_night_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_minute.png", "clock_hand_minute_night_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_second.png", "clock_hand_second.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_second.png", "clock_hand_second_day_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_second.png", "clock_hand_second_day_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_second.png", "clock_hand_second_night_2_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_hand_second.png", "clock_hand_second_night_6_0.png", 600, 600, true);
            putIfPresent(clk, r, "theme/clock_btn_start.png", "start_button.png", 252, 252, true);
            putIfPresent(clk, r, "theme/clock_btn_end.png", "end_button.png", 252, 252, true);
            putIfPresent(clk, r, "theme/clock_btn_reset.png", "reset_button.png", 252, 252, true);
            putIfPresent(clk, r, UI_BG_LIGHT, "world_clock_bg.png", 1080, 1920, true);
            putNestedZip(outer, "com.android.BBKClock", tempDir, clk, cancelled);
            modules++;

            // puresearch sheer overlay frame & capsule rim (all 10 names across root/xxhdpi/xxxhdpi)
            int psPillR = "voxel".equals(variant) ? 4 : 72;
            int psCardR = "voxel".equals(variant) ? 4 : 56;
            int psRectR = "voxel".equals(variant) ? 4 : 32;
            String psLFill = withAlphaHex(m.surfaceCardLight, "20");
            String psLCard = withAlphaHex(m.surfaceCardLight, "18");
            String psLBorder = withAlphaHex(m.accentSecondary, "7A");
            String psLHair = withAlphaHex(m.accentSecondary, "66");
            String psDFill = withAlphaHex(m.surfaceCardDark, "1E");
            String psDCard = withAlphaHex(m.surfaceCardDark, "1A");
            String psDBorder = withAlphaHex(m.textPrimaryDark, "70");
            String psDHair = withAlphaHex(m.textPrimaryDark, "5C");
            byte[][] psBoxL = renderCardNinePatchPair(269, 158, psLFill, psLBorder, psPillR, variant, 2, 24, 16);
            byte[][] psBoxD = renderCardNinePatchPair(269, 158, psDFill, psDBorder, psPillR, variant, 2, 24, 16);
            byte[][] psR47L = renderCardNinePatchPair(269, 202, psLCard, psLHair, psCardR, variant, 2, 20, 16);
            byte[][] psR47D = renderCardNinePatchPair(269, 202, psDCard, psDHair, psCardR, variant, 2, 20, 16);
            byte[][] psR59L = renderCardNinePatchPair(269, 170, psLCard, psLHair, psCardR, variant, 2, 20, 16);
            byte[][] psR59D = renderCardNinePatchPair(269, 170, psDCard, psDHair, psCardR, variant, 2, 20, 16);
            byte[][] psBg47L = renderCardNinePatchPair(269, 202, psLCard, psLHair, psRectR, variant, 2, 20, 16);
            byte[][] psBg47D = renderCardNinePatchPair(269, 202, psDCard, psDHair, psRectR, variant, 2, 20, 16);
            byte[][] psBg59L = renderCardNinePatchPair(269, 170, psLCard, psLHair, psRectR, variant, 2, 20, 16);
            byte[][] psBg59D = renderCardNinePatchPair(269, 170, psDCard, psDHair, psRectR, variant, 2, 20, 16);
            LinkedHashMap<String, String> psColors = new LinkedHashMap<>();
            psColors.put("global_theme_font_black", m.textPrimaryLight);
            psColors.put("global_theme_font_black_os2", m.textPrimaryLight);
            psColors.put("global_theme_font_white", m.textPrimaryDark);
            psColors.put("global_theme_font_white_os2", m.textPrimaryDark);
            LinkedHashMap<String, byte[]> ps = new LinkedHashMap<>();
            ps.put("theme_values.xml", vivoThemeValuesXml(psColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            // OriginOS puresearch polarity: *_black* pairs with black text on light wallpapers; *_white* pairs with white text on dark wallpapers.
            putPureSearchPair(ps, "global_theme_search_box_bg_black.9.png", psBoxL, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_search_box_bg_white.9.png", psBoxD, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_round_black_47.9.png", psR47L, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_round_white_47.9.png", psR47D, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_round_black_59.9.png", psR59L, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_round_white_59.9.png", psR59D, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_black_47.9.png", psBg47L, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_white_47.9.png", psBg47D, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_black_59.9.png", psBg59L, legacySw360NpTc);
            putPureSearchPair(ps, "global_theme_bg_white_59.9.png", psBg59D, legacySw360NpTc);
            putNestedZip(outer, "com.vivo.puresearch", tempDir, ps, cancelled);
            modules++;

            // OriginOS atomic widget modules (timerwidget full shadow/perspective palette + gallery artwork + companion widgets)
            LinkedHashMap<String, LinkedHashMap<String, String>> widgetMods = new LinkedHashMap<>();
            LinkedHashMap<String, String> wTimer = new LinkedHashMap<>();
            String timerBgLight = blendHex(m.surfaceLight, m.accent, 0.08);
            wTimer.put("light_wallpaper_color", m.surfaceLight);
            wTimer.put("background_color", m.surfaceDark);
            wTimer.put("default_widget_bg_color", timerBgLight);
            wTimer.put("time_shadow_widget_background", timerBgLight);
            wTimer.put("time_shadow_widget_night_background", m.surfaceCardDark);
            wTimer.put("time_shadow_time_color", m.textPrimaryLight);
            wTimer.put("time_shadow_time_night_color", m.textPrimaryDark);
            wTimer.put("time_shadow_text_color", m.textSecondaryLight);
            wTimer.put("time_shadow_text_night_color", m.textSecondaryDark);
            wTimer.put("time_shadow_bg_red_color", blendHex(m.surfaceCardLight, m.accent, 0.28));
            wTimer.put("time_shadow_bg_blue_color", blendHex(m.surfaceCardLight, m.textSecondaryLight, 0.22));
            wTimer.put("time_shadow_bg_red_night_color", blendHex(m.surfaceCardDark, m.accent, 0.42));
            wTimer.put("time_shadow_bg_blue_night_color", blendHex(m.surfaceCardDark, m.textSecondaryDark, 0.24));
            wTimer.put("time_perspective_widget_background", timerBgLight);
            wTimer.put("time_perspective_widget_night_background", m.surfaceCardDark);
            wTimer.put("time_perspective_hour_color", m.textPrimaryLight);
            wTimer.put("time_perspective_hour_night_color", m.textPrimaryDark);
            wTimer.put("time_perspective_minute_color", m.accent);
            wTimer.put("time_perspective_minute_night_color", m.accent);
            wTimer.put("time_perspective_date_text_color", m.textSecondaryLight);
            wTimer.put("time_perspective_date_text_night_color", m.textSecondaryDark);
            wTimer.put("time_perspective_round_point_color", m.accent);
            wTimer.put("time_perspective_round_point_night_color", m.accent);
            wTimer.put("time_perspective_numb_color", m.accentSecondary);
            wTimer.put("time_perspective_numb_night_color", m.accentSecondary);
            widgetMods.put("com.vivo.timerwidget", wTimer);
            LinkedHashMap<String, String> wDreamClk = new LinkedHashMap<>();
            wDreamClk.put("dream_clock_date", m.textPrimaryDark);
            widgetMods.put("com.vivo.dream.clock", wDreamClk);
            LinkedHashMap<String, String> wCal = new LinkedHashMap<>();
            wCal.put("try_to_say_color_night", m.textPrimaryDark);
            wCal.put("color_white", m.surfaceCardLight);
            wCal.put("common_text_color_night", m.textPrimaryDark);
            wCal.put("create_success_mark_color", m.accent);
            widgetMods.put("com.vivo.widget.calendar", wCal);
            LinkedHashMap<String, String> wMusic = new LinkedHashMap<>();
            wMusic.put("color_lrc_normal", m.textPrimaryDark);
            wMusic.put("dream_music_song_name", m.textPrimaryDark);
            wMusic.put("dream_music_artist", m.textSecondaryDark);
            wMusic.put("color_no_lrc", withAlphaHex(m.textSecondaryDark, "80"));
            widgetMods.put("com.vivo.dream.music", wMusic);
            LinkedHashMap<String, String> wClean = new LinkedHashMap<>();
            wClean.put("clean_widget_view_background_color_global_theme", m.surfaceDark);
            wClean.put("clean_widget_view_background_color_light_global_theme", m.surfaceCardLight);
            widgetMods.put("com.vivo.widget.cleanspeed", wClean);
            LinkedHashMap<String, String> wCd = new LinkedHashMap<>();
            wCd.put("countdown_bg_color_night", m.surfaceDark);
            wCd.put("color_white", m.surfaceCardLight);
            widgetMods.put("com.vivo.countdownwidget", wCd);
            LinkedHashMap<String, String> wPow = new LinkedHashMap<>();
            wPow.put("black_blank_progress_background", withAlphaHex(m.qsInactiveBgDark, "80"));
            wPow.put("black_progress_background", m.accent);
            wPow.put("black_widget_background", m.surfaceDark);
            widgetMods.put("com.vivo.devicepower", wPow);
            for (Map.Entry<String, LinkedHashMap<String, String>> we : widgetMods.entrySet()) {
                LinkedHashMap<String, byte[]> wm = new LinkedHashMap<>();
                wm.put("theme_values.xml", vivoThemeValuesXml(we.getValue(), null, null, null).getBytes(StandardCharsets.UTF_8));
                putNestedZip(outer, we.getKey(), tempDir, wm, cancelled);
                modules++;
            }

            // Gallery atomic widget (com.vivo.widget.gallery — whitelisted in mSupportGlobalThemePackagesFos)
            LinkedHashMap<String, String> galColors = new LinkedHashMap<>();
            galColors.put("color_background", m.surfaceCardLight);
            galColors.put("default_widget_bg_color", m.surfaceCardLight);
            galColors.put("textcolor", "#FFFFFBF5");
            LinkedHashMap<String, byte[]> gal = new LinkedHashMap<>();
            gal.put("theme_values.xml", vivoThemeValuesXml(galColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            String galCoverKey = r.hasFullThemeAsset(GALLERY_CARD_ART) ? GALLERY_CARD_ART : WALL_LOCK;
            if (r.hasFullThemeAsset(galCoverKey)) {
                byte[] rawCover = r.readFullThemeAssetBytes(galCoverKey);
                if (rawCover == null) rawCover = renderAsset(r, galCoverKey, 512, 512, true);
                gal.put("sample_1.webp", rawCover);
                gal.put("sample_1_os_2_5.webp", rawCover);
                gal.put("res/raw/sample_1_os_2_5.webp", rawCover);
                gal.put("res/mipmap-hdpi/icon_preview_os_2_5_bg.webp", rawCover);
                gal.put("icon_preview.png", renderAsset(r, galCoverKey, 512, 512, true));
            }
            if (r.hasFullThemeAsset(WALL_HOME_LIGHT)) {
                byte[] rawHome = r.readFullThemeAssetBytes(WALL_HOME_LIGHT);
                if (rawHome == null) rawHome = renderAsset(r, WALL_HOME_LIGHT, 512, 512, true);
                gal.put("sample_2.webp", rawHome);
                gal.put("res/raw/sample_2.webp", rawHome);
                gal.put("icon_preview_2x3.png", renderAsset(r, WALL_HOME_LIGHT, 512, 512, true));
            }
            if (r.hasFullThemeAsset(WALL_LAND)) {
                byte[] rawLand = r.readFullThemeAssetBytes(WALL_LAND);
                if (rawLand == null) rawLand = renderAsset(r, WALL_LAND, 512, 512, true);
                gal.put("sample_3.webp", rawLand);
                gal.put("icon_preview_3x2.png", renderAsset(r, WALL_LAND, 512, 512, true));
            }
            putNestedZip(outer, "com.vivo.widget.gallery", tempDir, gal, cancelled);
            modules++;

            // Camera packet pinned shortcut multi-path module (198x198 matching VivoCamera.apk native drawable)
            if (r.hasFullThemeAsset("theme/camera_packet_icon.png")) {
                byte[] camIcon = renderAsset(r, "theme/camera_packet_icon.png", 198, 198, true);
                LinkedHashMap<String, byte[]> cam = new LinkedHashMap<>();
                cam.put("ic_launcher_camera_packet.png", camIcon);
                cam.put("res/drawable/ic_launcher_camera_packet.png", camIcon);
                cam.put("res/drawable-sw360dp-xxhdpi/ic_launcher_camera_packet.png", camIcon);
                cam.put("res/drawable-xxhdpi/ic_launcher_camera_packet.png", camIcon);
                cam.put("res/drawable-xxxhdpi/ic_launcher_camera_packet.png", camIcon);
                cam.put("ic_camera_packet_shortcut_edit.png", camIcon);
                putNestedZip(outer, "com.android.camera", tempDir, cam, cancelled);
                modules++;
            }

            // SuperCard (com.vivo.card): OS 4 readable PNG + ALL 49 groups / 141 AAPT2 obfuscated OS 6/7 slots
            byte[] cam576W = readRawIfPresent(r, "theme/supercard_camera_576.webp");
            byte[] cam864W = readRawIfPresent(r, "theme/supercard_camera_864.webp");
            if (cam864W == null) cam864W = cam576W;
            byte[] cam1152W = readRawIfPresent(r, "theme/supercard_camera_1152.webp");
            if (cam1152W == null) cam1152W = cam864W;
            byte[] camSm108W = readRawIfPresent(r, "theme/supercard_camera_small.webp");
            byte[] camSm162W = readRawIfPresent(r, "theme/supercard_camera_small_162.webp");
            if (camSm162W == null) camSm162W = camSm108W;
            byte[] camSm216W = readRawIfPresent(r, "theme/supercard_camera_small_216.webp");
            if (camSm216W == null) camSm216W = camSm162W;
            byte[] camPng = readRawIfPresent(r, "theme/supercard_camera_576.png");
            byte[] camSmPng = readRawIfPresent(r, "theme/supercard_camera_small.png");
            byte[] pay576W = readRawIfPresent(r, "theme/supercard_pay_576.webp");
            byte[] pay864W = readRawIfPresent(r, "theme/supercard_pay_864.webp");
            if (pay864W == null) pay864W = pay576W;
            byte[] pay1152W = readRawIfPresent(r, "theme/supercard_pay_1152.webp");
            if (pay1152W == null) pay1152W = pay864W;
            byte[] paySm108W = readRawIfPresent(r, "theme/supercard_pay_small.webp");
            byte[] paySm162W = readRawIfPresent(r, "theme/supercard_pay_small_162.webp");
            if (paySm162W == null) paySm162W = paySm108W;
            byte[] paySm216W = readRawIfPresent(r, "theme/supercard_pay_small_216.webp");
            if (paySm216W == null) paySm216W = paySm162W;
            byte[] payPng = readRawIfPresent(r, "theme/supercard_pay_576.png");
            byte[] paySm108P = readRawIfPresent(r, "theme/supercard_pay_small.png");
            byte[] paySm162P = readRawIfPresent(r, "theme/supercard_pay_small_162.png");
            if (paySm162P == null) paySm162P = paySm108P;
            byte[] paySm216P = readRawIfPresent(r, "theme/supercard_pay_small_216.png");
            if (paySm216P == null) paySm216P = paySm162P;
            byte[] mem576W = readRawIfPresent(r, "theme/supercard_memory_576.webp");
            if (mem576W == null) mem576W = pay576W;
            byte[] mem576P = readRawIfPresent(r, "theme/supercard_memory_576.png");
            if (mem576P == null) mem576P = payPng;
            byte[] stg864W = readRawIfPresent(r, "theme/supercard_staging_864.webp");
            if (stg864W == null) stg864W = pay864W;
            byte[] stg864P = readRawIfPresent(r, "theme/supercard_staging_864.png");
            if (stg864P == null) stg864P = payPng;
            LinkedHashMap<String, byte[]> cardFiles = new LinkedHashMap<>();
            if (camPng != null) {
                for (int i = 1; i <= 9; i++) cardFiles.put("bg_camera_card0" + i + ".png", camPng);
                cardFiles.put("bg_camera_card04_iqoo.png", camPng);
                cardFiles.put("bg_camera_card06_iqoo.png", camPng);
            }
            if (camSmPng != null) {
                for (int i = 1; i <= 7; i++) cardFiles.put("bg_camera_small_0" + i + ".png", camSmPng);
                cardFiles.put("bg_camera_small_04_iqoo.png", camSmPng);
                cardFiles.put("bg_camera_small_06_iqoo.png", camSmPng);
            }
            if (payPng != null) {
                for (int i = 0; i <= 15; i++) cardFiles.put(String.format(Locale.ROOT, "bg_paycard%02d.png", i), payPng);
                cardFiles.put("bg_paycard01_iqoo.png", payPng);
                cardFiles.put("bg_paycard06_iqoo.png", payPng);
            }
            if (paySm108P != null) {
                for (int i = 0; i <= 15; i++) cardFiles.put(String.format(Locale.ROOT, "bg_paycard_small_%02d.png", i), paySm108P);
                cardFiles.put("bg_paycard_small_01_iqoo.png", paySm108P);
                cardFiles.put("bg_paycard_small_06_iqoo.png", paySm108P);
                for (String fn : SUPERCARD_OBF_PAY_SM_108_PNG) cardFiles.put(fn, paySm108P);
                for (String fn : SUPERCARD_OBF_PAY_SM_162_PNG) cardFiles.put(fn, paySm162P);
                for (String fn : SUPERCARD_OBF_PAY_SM_216_PNG) cardFiles.put(fn, paySm216P);
            }
            if (mem576P != null) {
                cardFiles.put("bg_memory_card_holder_cn.png", mem576P);
                cardFiles.put("bg_memory_card_holder_en.png", mem576P);
            }
            if (stg864P != null) cardFiles.put("bg_staging_card_holder.png", stg864P);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_LG_576, cam576W);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_LG_864, cam864W);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_LG_1152, cam1152W);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_SM_108, camSm108W);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_SM_162, camSm162W);
            putObfBucket(cardFiles, SUPERCARD_OBF_CAM_SM_216, camSm216W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_LG_576, pay576W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_LG_864, pay864W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_LG_1152, pay1152W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_SM_108_WEBP, paySm108W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_SM_162_WEBP, paySm162W);
            putObfBucket(cardFiles, SUPERCARD_OBF_PAY_SM_216_WEBP, paySm216W);
            putObfBucket(cardFiles, SUPERCARD_OBF_MEM_576, mem576W);
            putObfBucket(cardFiles, SUPERCARD_OBF_STG_864, stg864W);
            if (!cardFiles.isEmpty()) {
                putNestedZip(outer, "com.vivo.card", tempDir, cardFiles, cancelled);
                modules++;
            }

            // OriginUI shared modules (OS 5/6/7 global dialogs & bottom sheets)
            LinkedHashMap<String, String> oiColors = new LinkedHashMap<>();
            oiColors.put("originui_vclickdrawable_card_click_background_global_theme", "#00FFFFFF");
            oiColors.put("dialog_title_color", m.textPrimaryLight);
            oiColors.put("dialog_text_color", m.textSecondaryLight);
            oiColors.put("dialog_btn_text_normal", m.accent);
            oiColors.put("originui_dialog_bg_color_light", m.surfaceCardLight);
            oiColors.put("originui_dialog_bg_color_dark", m.surfaceCardDark);
            byte[] oiXml = vivoThemeValuesXml(oiColors, null, null, null).getBytes(StandardCharsets.UTF_8);
            byte[] oiCard = readRawIfPresent(r, "theme/dialog_full_light.png");
            if (oiCard == null) oiCard = encodeSolidRgbaPng(1034, 552, m.surfaceCardLight);
            LinkedHashMap<String, byte[]> oiFiles = new LinkedHashMap<>();
            oiFiles.put("theme_values.xml", oiXml);
            oiFiles.put("originui_dialog_background_rom13_5.png", oiCard);
            oiFiles.put("originui_sheet_bg_rom14_0.png", oiCard);
            oiFiles.put("mtrl_dialog_background.png", oiCard);
            for (String oiMod : new String[]{"com.vivo.originui.aar", "com.vivo.originui", "originui"}) {
                putNestedZip(outer, oiMod, tempDir, oiFiles, cancelled);
                modules++;
            }

            // Wallet card module (com.vivo.wallet)
            byte[] wCaramel = readWalletCard(r, "caramel", m.accent);
            byte[] wWalnut = readWalletCard(r, "walnut", m.surfaceDark);
            byte[] wSage = readWalletCard(r, "sage", "#FF5C7057");
            byte[] wTerra = readWalletCard(r, "terra", m.accentPressed);
            byte[] wSlate = readWalletCard(r, "slate", "#FF556B82");
            LinkedHashMap<String, byte[]> wallet = new LinkedHashMap<>();
            wallet.put("card_bag_open_card_bg.png", wCaramel);
            wallet.put("bank_card_add_card_bg.png", wTerra);
            wallet.put("bank_card_bg_blue.png", wSlate);
            wallet.put("bank_card_bg_green.png", wSage);
            wallet.put("bank_card_bg_red.png", wTerra);
            wallet.put("bank_card_bg_yellow.png", wCaramel);
            wallet.put("bank_card_bg_gray.png", wWalnut);
            wallet.put("buscard_select_card_bg.png", wSage);
            wallet.put("buscard_custom_select_card_bg.png", wSage);
            wallet.put("ic_nfccard_bg.png", wTerra);
            wallet.put("id_card_bg.png", wWalnut);
            wallet.put("home_personal_card_bg.png", wCaramel);
            putNestedZip(outer, "com.vivo.wallet", tempDir, wallet, cancelled);
            modules++;

            // Calculator, Weather & PackageInstaller modules (OS 5/6/7)
            LinkedHashMap<String, String> calcColors = new LinkedHashMap<>();
            calcColors.put("theme_color", m.accent);
            calcColors.put("color_accent", m.accent);
            calcColors.put("window_background", m.surfaceLight);
            LinkedHashMap<String, byte[]> calcFiles = new LinkedHashMap<>();
            calcFiles.put("theme_values.xml", vivoThemeValuesXml(calcColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            if (uiBgLPng != null) calcFiles.put("calculator_bg.png", uiBgLPng);
            putNestedZip(outer, "com.android.bbkcalculator", tempDir, calcFiles, cancelled);
            modules++;

            LinkedHashMap<String, String> weatherColors = new LinkedHashMap<>();
            weatherColors.put("theme_color", m.accent);
            weatherColors.put("text_primary", m.textPrimaryLight);
            LinkedHashMap<String, byte[]> weatherFiles = new LinkedHashMap<>();
            weatherFiles.put("theme_values.xml", vivoThemeValuesXml(weatherColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            if (uiBgLPng != null) weatherFiles.put("weather_bg.png", uiBgLPng);
            putNestedZip(outer, "com.vivo.weather", tempDir, weatherFiles, cancelled);
            modules++;

            LinkedHashMap<String, String> piColors = new LinkedHashMap<>();
            piColors.put("dialog_title_color", m.textPrimaryLight);
            piColors.put("dialog_text_color", m.textSecondaryLight);
            piColors.put("dialog_btn_text_normal", m.accent);
            piColors.put("theme_color", m.accent);
            LinkedHashMap<String, byte[]> piFiles = new LinkedHashMap<>();
            piFiles.put("theme_values.xml", vivoThemeValuesXml(piColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "com.android.packageinstaller", tempDir, piFiles, cancelled);
            modules++;

            // framework-res
            LinkedHashMap<String, String> fColors = new LinkedHashMap<>();
            fColors.put("alert_dialog_title", m.textPrimaryLight);
            LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
            fw.put("theme_values.xml", vivoThemeValuesXml(fColors, null, null, null).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "framework-res", tempDir, fw, cancelled);
            modules++;
            return modules;
        }

        if (format == ThemeArchive.Format.COLOR) {
            byte[] lockBg = renderAsset(r, WALL_LOCK, 1080, 2400, false);
            LinkedHashMap<String, byte[]> wall = new LinkedHashMap<>();
            wall.put("res/drawable-xxhdpi/oppo_default_wallpaper.jpg", renderAsset(r, WALL_HOME_LIGHT, 1080, 2400, false));
            wall.put("res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg", lockBg);
            putNestedZip(outer, "wallpaper", tempDir, wall, cancelled);
            modules++;

            requirePut(outer, "picture/res/drawable-xxhdpi/preview_lock.png", renderFullPreviewBytes(r, "lock", 1080, 2160, true), false);
            requirePut(outer, "picture/res/drawable-xxhdpi/preview_menu.png", renderFullPreviewBytes(r, "home", 1080, 2160, true), false);
            requirePut(outer, "picture/res/drawable-xxhdpi/preview_third.png", renderFullPreviewBytes(r, "icons2", 1080, 2160, true), false);
            requirePut(outer, "picture/res/drawable-xxhdpi/thumbnail.png", renderFullPreviewBytes(r, "home", 540, 720, true), false);

            // Lockscreen
            LinkedHashMap<String, byte[]> lock = new LinkedHashMap<>();
            lock.put("advance/manifest.xml", mamlLockscreenXml(m, false).getBytes(StandardCharsets.UTF_8));
            lock.put("advance/lock_bg.jpg", lockBg);
            putIfPresent(lock, r, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260, true);
            putIfPresent(lock, r, "theme/lock_badge.png", "advance/lock_badge.png", 160, 160, true);
            putNestedZip(outer, "lockscreen", tempDir, lock, cancelled);
            modules++;

            // SystemUI
            LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
            sysui.put("theme_values.xml", colorXmlDoc("resources", systemUiColors(m, false)).getBytes(StandardCharsets.UTF_8));
            sysui.put("night/theme_values.xml", colorXmlDoc("resources", systemUiColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSystemUiAssets(sysui, r);
            putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
            modules++;

            // Oppo Launcher
            LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
            launcher.put("theme_values.xml", colorXmlDoc("resources", launcherColors(m, false, null)).getBytes(StandardCharsets.UTF_8));
            launcher.put("night/theme_values.xml", colorXmlDoc("resources", launcherColors(m, true, null)).getBytes(StandardCharsets.UTF_8));
            addLauncherAssets(launcher, r);
            putNestedZip(outer, "com.oppo.launcher", tempDir, launcher, cancelled);
            modules++;

            // Settings
            LinkedHashMap<String, byte[]> settings = new LinkedHashMap<>();
            settings.put("theme_values.xml", colorXmlDoc("resources", settingsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            settings.put("night/theme_values.xml", colorXmlDoc("resources", settingsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addSettingsAssets(settings, r);
            putNestedZip(outer, "com.android.settings", tempDir, settings, cancelled);
            modules++;

            // Contacts
            LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
            contacts.put("theme_values.xml", colorXmlDoc("resources", contactsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            contacts.put("night/theme_values.xml", colorXmlDoc("resources", contactsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
            modules++;

            // MMS
            LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
            mms.put("theme_values.xml", colorXmlDoc("resources", mmsColors(m, false)).getBytes(StandardCharsets.UTF_8));
            mms.put("night/theme_values.xml", colorXmlDoc("resources", mmsColors(m, true)).getBytes(StandardCharsets.UTF_8));
            addMmsAssets(mms, r);
            putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
            modules++;

            // Framework
            LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
            fw.put("theme_values.xml", colorXmlDoc("resources", frameworkColors(m, false, false)).getBytes(StandardCharsets.UTF_8));
            fw.put("night/theme_values.xml", colorXmlDoc("resources", frameworkColors(m, true, false)).getBytes(StandardCharsets.UTF_8));
            putNestedZip(outer, "framework-res", tempDir, fw, cancelled);
            modules++;
            return modules;
        }

        return 0;
    }

    private static void putVivoPair(LinkedHashMap<String, byte[]> dst, String name, byte[][] pair, boolean legacySw360NpTc) {
        dst.put(name, pair[0]);
        if (legacySw360NpTc) {
            dst.put("res/drawable-sw360dp-xxhdpi/" + name, pair[1]);
        }
    }

    private static void putPureSearchPair(LinkedHashMap<String, byte[]> dst, String name, byte[][] pair, boolean legacySw360NpTc) {
        dst.put(name, pair[0]);
        if (legacySw360NpTc) {
            dst.put("res/drawable-sw360dp-xxhdpi/" + name, pair[1]);
            dst.put("res/drawable-sw360dp-xxxhdpi/" + name, pair[1]);
        }
    }

    private static void putObfBucket(LinkedHashMap<String, byte[]> dst, String[] names, byte[] data) {
        if (data == null) return;
        for (String fn : names) dst.put(fn, data);
    }

    private static byte[] readWalletCard(ThemeArchive.Renderer r, String key, String fallbackHex) throws IOException {
        byte[] raw = readRawIfPresent(r, "theme/wallet/card_" + key + ".png");
        if (raw != null) return raw;
        return encodeSolidRgbaPng(960, 600, fallbackHex);
    }

    private static void putControlPair(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r,
                                       String srcRel, String dstBase, int w, int h) throws IOException {
        if (r.hasFullThemeAsset(srcRel)) {
            byte[] img = renderAsset(r, srcRel, w, h, true);
            dst.put(dstBase + "_light.png", img);
            dst.put(dstBase + "_dark.png", img);
        }
    }

    private static void requirePut(ThemeZip z, String path, byte[] data, boolean compress) throws IOException {
        if (!z.putBytes(path, data, compress)) {
            throw new IOException("主题包容量已达厂商上限，无法写入文件：" + path);
        }
    }

    private static byte[] renderFullPreviewBytes(ThemeArchive.Renderer r, String kind, int w, int h, boolean png) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(png ? 262144 : 98304);
        r.renderFullPreview(kind, w, h, png, out);
        return out.toByteArray();
    }

    private static byte[] buildTransparentPng168() {
        return encodeRgbaPng(168, 168, new byte[168 * (1 + 168 * 4)]);
    }

    private static byte[] buildFallbackMaskPng168() {
        int size = 168;
        byte[] raw = new byte[size * (1 + size * 4)];
        int pos = 0;
        for (int y = 0; y < size; y++) {
            raw[pos++] = 0;
            double py = y + 0.5;
            for (int x = 0; x < size; x++) {
                double px = x + 0.5;
                int a = roundedRectAlpha(px, py, 28.0, 140.0, 24.0);
                raw[pos++] = 0;
                raw[pos++] = 0;
                raw[pos++] = 0;
                raw[pos++] = (byte) a;
            }
        }
        return encodeRgbaPng(size, size, raw);
    }

    private static int roundedRectAlpha(double x, double y, double min, double max, double r) {
        return roundedRectAlpha(x, y, min, min, max, max, r);
    }

    private static int roundedRectAlpha(double x, double y, double x0, double y0, double x1, double y1, double r) {
        if (x < x0 || x > x1 || y < y0 || y > y1) return 0;
        if (r <= 0.0) return 255;
        double ix0 = x0 + r;
        double iy0 = y0 + r;
        double ix1 = x1 - r;
        double iy1 = y1 - r;
        double cx = x < ix0 ? ix0 : (x > ix1 ? ix1 : -1);
        double cy = y < iy0 ? iy0 : (y > iy1 ? iy1 : -1);
        if (cx < 0 || cy < 0) return 255;
        double dx = x - cx;
        double dy = y - cy;
        return dx * dx + dy * dy <= r * r ? 255 : 0;
    }

    private static byte[] encodeRgbaPng(int w, int h, byte[] raw) {
        java.util.zip.Deflater def = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_SPEED);
        def.setInput(raw);
        def.finish();
        ByteArrayOutputStream idat = new ByteArrayOutputStream(1024);
        byte[] buf = new byte[2048];
        while (!def.finished()) {
            int n = def.deflate(buf);
            if (n > 0) idat.write(buf, 0, n);
        }
        def.end();
        ByteArrayOutputStream png = new ByteArrayOutputStream(idat.size() + 128);
        png.write(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A}, 0, 8);
        byte[] ihdr = new byte[13];
        putIntBe(ihdr, 0, w);
        putIntBe(ihdr, 4, h);
        ihdr[8] = 8;
        ihdr[9] = 6;
        writeChunk(png, "IHDR", ihdr);
        writeChunk(png, "IDAT", idat.toByteArray());
        writeChunk(png, "IEND", new byte[0]);
        return png.toByteArray();
    }

    private static void putIntBe(byte[] b, int off, int v) {
        b[off] = (byte) ((v >>> 24) & 255);
        b[off + 1] = (byte) ((v >>> 16) & 255);
        b[off + 2] = (byte) ((v >>> 8) & 255);
        b[off + 3] = (byte) (v & 255);
    }

    private static void writeChunk(ByteArrayOutputStream out, String type, byte[] data) {
        byte[] tb = type.getBytes(StandardCharsets.US_ASCII);
        byte[] len = new byte[4];
        putIntBe(len, 0, data.length);
        CRC32 crc = new CRC32();
        crc.update(tb);
        crc.update(data);
        byte[] cb = new byte[4];
        putIntBe(cb, 0, (int) crc.getValue());
        out.write(len, 0, 4);
        out.write(tb, 0, 4);
        out.write(data, 0, data.length);
        out.write(cb, 0, 4);
    }
}
