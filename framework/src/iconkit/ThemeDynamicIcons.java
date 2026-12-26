package iconkit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;

/** Optional cross-vendor dynamic icon writers (calendar, clock, weather). */
final class ThemeDynamicIcons {
    static final int MIUI_SIZE = 182;
    static final int HW_SIZE = 192;
    static final int HW_CLOCK_HAND_W = 18;
    static final int COLOR_SIZE = 192;
    static final int COLOR_CLOCK_SIZE = 190;

    static final String CALENDAR_BG = "dynamic/calendar_bg.png";
    static final String CALENDAR_BG_DARK = "dynamic/calendar_bg_dark.png";
    static final String DIGITS_FONT = "dynamic/digits.ttf";
    static final String CLOCK_BG = "dynamic/clock_bg.png";
    static final String CLOCK_DIAL = "dynamic/clock_dial.png";
    static final String CLOCK_HOUR = "dynamic/clock_hour.png";
    static final String CLOCK_MINUTE = "dynamic/clock_minute.png";
    static final String CLOCK_SECOND = "dynamic/clock_second.png";
    static final String WEATHER_BG = "dynamic/weather_bg.png";

    static final String[] WEATHER_KEYS = new String[]{
            "dynamic/weather_sunny.png",
            "dynamic/weather_cloudy.png",
            "dynamic/weather_overcast.png",
            "dynamic/weather_fog.png",
            "dynamic/weather_rain.png",
            "dynamic/weather_heavy_rain.png",
            "dynamic/weather_thunder.png",
            "dynamic/weather_snow.png",
            "dynamic/weather_night_clear.png",
            "dynamic/weather_night_cloudy.png",
    };

    static final String[] WEATHER_HW_NAMES = new String[]{
            "sunny.png",
            "cloudy.png",
            "mostlycloudy.png",
            "most-cloudy-night.png",
            "rain.png",
            "showers.png",
            "snow.png",
            "fog.png",
            "haze.png",
            "thundershowers.png",
            "windy.png",
            "cold.png",
            "hot.png",
            "duststorm.png",
            "unknown.png",
    };

    private static final String[][] WEATHER_HW_MAP = new String[][]{
            {"dynamic/weather_sunny.png", "sunny.png"},
            {"dynamic/weather_cloudy.png", "cloudy.png"},
            {"dynamic/weather_overcast.png", "mostlycloudy.png"},
            {"dynamic/weather_night_cloudy.png", "most-cloudy-night.png"},
            {"dynamic/weather_rain.png", "rain.png"},
            {"dynamic/weather_heavy_rain.png", "showers.png"},
            {"dynamic/weather_snow.png", "snow.png"},
            {"dynamic/weather_fog.png", "fog.png"},
            {"dynamic/weather_fog.png", "haze.png"},
            {"dynamic/weather_thunder.png", "thundershowers.png"},
            {"dynamic/weather_cloudy.png", "windy.png"},
            {"dynamic/weather_snow.png", "cold.png"},
            {"dynamic/weather_sunny.png", "hot.png"},
            {"dynamic/weather_overcast.png", "duststorm.png"},
            {"dynamic/weather_sunny.png", "unknown.png"},
    };

    private static final String[][] VIVO_WEATHER_MAP = new String[][]{
            {"dynamic/weather_sunny.png", "dynamic_weather_sun.png"},
            {"dynamic/weather_cloudy.png", "dynamic_weather_cloudy.png"},
            {"dynamic/weather_overcast.png", "dynamic_weather_overcast.png"},
            {"dynamic/weather_fog.png", "dynamic_weather_fog.png"},
            {"dynamic/weather_fog.png", "dynamic_weather_haze.png"},
            {"dynamic/weather_rain.png", "dynamic_weather_rain.png"},
            {"dynamic/weather_thunder.png", "dynamic_weather_thunder.png"},
            {"dynamic/weather_snow.png", "dynamic_weather_snow.png"},
    };

    private static final String MIUI_EXTRA_RES =
            "extraResources=\"sw720-den320::0.7407,sw1080-den440::0.9259,sw1440-den640::1.2346\" "
            + "extraScales=\"sw720-den320:0.7473,sw1080-den440:0.9231,sw1440-den640:1.2307\"";

    private static final String MAML_WEATHER_EXPR =
            "ifelse(eq(#weather_type,0),ifelse(lt(#hour24,6)+ge(#hour24,19),8,0),"
            + "ifelse(eq(#weather_type,1),ifelse(lt(#hour24,6)+ge(#hour24,19),9,1),"
            + "ifelse(eq(#weather_type,2),2,"
            + "ifelse(eq(#weather_type,3)+ge(#weather_type,18)*le(#weather_type,21)"
            + "+eq(#weather_type,23)+eq(#weather_type,24),3,"
            + "ifelse(ge(#weather_type,4)*le(#weather_type,6),5,"
            + "ifelse(eq(#weather_type,7)+eq(#weather_type,22),6,"
            + "ifelse(ge(#weather_type,8)*le(#weather_type,11),4,"
            + "ifelse(ge(#weather_type,12)*le(#weather_type,17),7,0))))))))";

    private static final String DEFAULT_CAL_DATE = "#FF222222";
    private static final String DEFAULT_CAL_WEEK = "#FFD93829";
    private static final String DEFAULT_CAL_SHADOW = "#00000000";
    private static final String DEFAULT_WEATHER_TEXT = "#FFFFFFFF";

    // Deterministic 24x24 transparent white degree (°) and minus (-) PNGs (byte-identical to theme_dynamic.py).
    static final byte[] VIVO_WEATHER_DEGREE_PNG = new byte[]{
            -119, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82,
            0, 0, 0, 24, 0, 0, 0, 24, 8, 6, 0, 0, 0, -32, 119, 61,
            -8, 0, 0, 0, 126, 73, 68, 65, 84, 120, -38, 99, -8, -1, -1, 63,
            3, 45, 49, -61, -120, -77, 64, 17, -118, -87, 106, 1, -56, -64, -39, 64,
            -4, -23, 63, 2, 124, -126, -118, 41, 82, 106, -127, 39, -102, -63, -24, -32,
            19, 84, 13, 89, 22, 40, -94, 25, 126, 27, -120, -89, 66, -15, 109, 52,
            75, 20, -55, -79, 96, 54, -110, 33, 83, -79, -56, 79, 69, -110, -97, 77,
            -114, 5, -97, -112, 92, -114, 75, -51, 109, 36, 95, -112, 100, -127, 34, 1,
            -41, 99, -13, -123, -30, -96, -78, -128, -26, 65, 68, -105, 72, -90, 121, 50,
            -91, 121, 70, -93, 75, 81, 65, -105, -62, 110, -76, -62, 25, -75, 96, -128,
            45, 0, 0, -29, -1, 10, 126, -14, -104, -8, 12, 0, 0, 0, 0, 73,
            69, 78, 68, -82, 66, 96, -126
    };
    static final byte[] VIVO_WEATHER_MINUS_PNG = new byte[]{
            -119, 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 13, 73, 72, 68, 82,
            0, 0, 0, 24, 0, 0, 0, 24, 8, 6, 0, 0, 0, -32, 119, 61,
            -8, 0, 0, 0, 55, 73, 68, 65, 84, 120, -38, 99, -8, -1, -1, 63,
            3, 45, 49, -61, -88, 5, -93, 22, -116, 90, 48, 48, 22, -92, 2, -15,
            38, 50, 113, 42, 33, 11, -108, -1, 83, 14, -108, 7, -44, 2, -102, 7,
            -47, 104, 50, 29, -75, 96, -44, -126, -95, 104, 1, 0, 91, 58, -17, 19,
            2, -105, -50, 113, 0, 0, 0, 0, 73, 69, 78, 68, -82, 66, 96, -126
    };

    static ThemeArchive.DynamicMeta parseMeta(byte[] raw) {
        String text = (raw == null || raw.length == 0) ? "" : new String(raw, StandardCharsets.UTF_8);
        return new ThemeArchive.DynamicMeta(
                readColor(text, "calendarDateColor", DEFAULT_CAL_DATE),
                readColor(text, "calendarWeekdayColor", DEFAULT_CAL_WEEK),
                readColor(text, "calendarShadowColor", DEFAULT_CAL_SHADOW),
                readColor(text, "weatherTextColor", DEFAULT_WEATHER_TEXT),
                readBool(text, "calendarUseBg", false),
                readFloat(text, "calendarDateX", 0.50f),
                readFloat(text, "calendarDateY", 0.585f),
                readFloat(text, "calendarDateSize", 0.33f),
                readFloat(text, "calendarDateRotate", 0.0f),
                readColor(text, "calendarDateStrokeColor", "#00000000"),
                readFloat(text, "calendarDateStrokeWidth", 0.0f),
                readColor(text, "calendarDateShadowColor", "#00000000"),
                readFloat(text, "calendarDateShadowDy", 0.0f),
                readBool(text, "calendarAntiAlias", true),
                readFloat(text, "weatherTextSize", 0.14f),
                readFloat(text, "weatherPillY", 0.815f),
                readColor(text, "weatherPillFill", ""),
                readColor(text, "weatherPillBorder", "#00000000"),
                readFloat(text, "weatherPillBorderWidth", 1.5f),
                readFloat(text, "weatherPillRadius", 16.0f)
        );
    }

    private static String readColor(String json, String key, String fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"(#[0-9A-Fa-f]{6,8})\"");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        String raw = m.group(1).toUpperCase(Locale.ROOT);
        if (raw.length() == 7) return "#FF" + raw.substring(1);
        if (raw.length() == 9) return raw;
        return fallback;
    }

    private static boolean readBool(String json, String key, boolean fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(true|false)");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        return "true".equals(m.group(1));
    }

    private static float readFloat(String json, String key, float fallback) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?)");
        Matcher m = p.matcher(json);
        if (!m.find()) return fallback;
        try {
            return Float.parseFloat(m.group(1));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static String fmtFloat(float v) {
        if (Math.abs(v - Math.round(v)) < 0.001f) return Integer.toString(Math.round(v));
        return String.format(Locale.ROOT, "%.1f", v);
    }

    static final class Outcome {
        final int groupsWritten;
        final boolean needsHuaweiHonorLauncher;

        Outcome(int groupsWritten, boolean needsHuaweiHonorLauncher) {
            this.groupsWritten = groupsWritten;
            this.needsHuaweiHonorLauncher = needsHuaweiHonorLauncher;
        }
    }

    private ThemeDynamicIcons() {}

    static String calendarSpriteKey(int day) {
        return "calendar_d" + day;
    }

    static String calendarDigitKey(int digit) {
        return "dynamic/calendar_digit_" + digit + ".png";
    }

    static boolean hasFullCalendarSprites(ThemeArchive.Renderer renderer) {
        for (int day = 1; day <= 31; day++) {
            if (!renderer.hasDynamicAsset(calendarSpriteKey(day))) return false;
        }
        return true;
    }

    static boolean hasAllCalendarDigits(ThemeArchive.Renderer renderer) {
        for (int d = 0; d <= 9; d++) {
            if (!renderer.hasDynamicAsset(calendarDigitKey(d))) return false;
        }
        return true;
    }

    static boolean hasClockAssets(ThemeArchive.Renderer renderer) {
        return renderer.hasDynamicAsset(CLOCK_DIAL)
                && renderer.hasDynamicAsset(CLOCK_HOUR)
                && renderer.hasDynamicAsset(CLOCK_MINUTE);
    }

    static boolean useStyledCalendar(ThemeArchive.Renderer renderer, ThemeArchive.DynamicMeta meta) {
        if (!renderer.hasDynamicAsset(CALENDAR_BG) || !renderer.hasDynamicFont()) return false;
        return meta.calendarUseBg || !hasFullCalendarSprites(renderer);
    }

    static boolean needsHuaweiHonorLauncher(ThemeArchive.Format format, ThemeArchive.Renderer renderer) {
        if (format != ThemeArchive.Format.HWT && format != ThemeArchive.Format.HNT) return false;
        ThemeArchive.DynamicMeta meta;
        try {
            meta = parseMeta(renderer.readDynamicMeta());
        } catch (IOException ignored) {
            meta = parseMeta(null);
        }
        if (hasFullCalendarSprites(renderer) || useStyledCalendar(renderer, meta)) return false;
        return renderer.hasDynamicAsset(CALENDAR_BG);
    }

    static String transformConfig(boolean useDynamicIcon) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<IconTransform>\n"
                + "  <Config name=\"SupportLayerIcon\" value=\"false\"/>\n"
                + "  <Config name=\"UseDynamicIcon\" value=\"" + (useDynamicIcon ? "true" : "false") + "\"/>\n"
                + "  <Config name=\"ConfigIconMask\" value=\"M100 63.2218C100 73.8128 100 79.1083 98.1974 84.809C95.9321 91.0327 91.0295 95.9353 84.8058 98.2006C79.7827 99.7891 75.0686 99.9776 66.7731 100H50H33.2269C24.9314 99.9776 20.2173 99.7891 15.1942 98.2006C8.97051 95.9353 4.06795 91.0327 1.80256 84.809C0 79.1083 0 73.8128 0 63.2218V50V36.7782C0 26.1872 0 20.8917 1.80256 15.191C4.06795 8.96731 8.97051 4.06474 15.1942 1.79936C20.2173 0.210897 24.9314 0.0224359 33.2269 0H50H66.7731C75.0686 0.0224359 79.7827 0.210897 84.8058 1.79936C91.0295 4.06474 95.9321 8.96731 98.1974 15.191C100 20.8917 100 26.1872 100 36.7782V50V63.2218Z\"/>\n"
                + "  <PointsMapping>\n"
                + "    <Point fromX=\"0.0\" fromY=\"0.0\" toX=\"9.0\" toY=\"9.0\"/>\n"
                + "    <Point fromX=\"0.0\" fromY=\"90.0\" toX=\"9.0\" toY=\"81.0\"/>\n"
                + "    <Point fromX=\"90.0\" fromY=\"90.0\" toX=\"81.0\" toY=\"81.0\"/>\n"
                + "    <Point fromX=\"90.0\" fromY=\"0.0\" toX=\"81.0\" toY=\"9.0\"/>\n"
                + "  </PointsMapping>\n"
                + "  <OverridedIrregularContentWidth value=\"54dp\"/>\n"
                + "  <OverridedIrregularContentHeight value=\"54dp\"/>\n"
                + "</IconTransform>\n";
    }

    private static void checkCancel(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled != null && cancelled.getAsBoolean()) {
            throw new InterruptedIOException("已取消导出");
        }
    }

    private static byte[] render(ThemeArchive.Renderer renderer, String relPath, int size, int inset) throws IOException {
        return render(renderer, relPath, size, inset, 0);
    }

    private static byte[] render(ThemeArchive.Renderer renderer, String relPath, int size, int inset, int rotateDegrees) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
        renderer.dynamicAsset(relPath, size, inset, rotateDegrees, out);
        return out.toByteArray();
    }

    private static int hexToRgbInt(String argbHex) {
        if (argbHex != null && argbHex.length() == 9 && argbHex.charAt(0) == '#') {
            return Integer.parseInt(argbHex.substring(3), 16);
        }
        return 0x222222;
    }

    private static String calendarSpriteManifest(int size, boolean includeMiuiExtra) {
        int half = size / 2;
        String extra = includeMiuiExtra ? " " + MIUI_EXTRA_RES : "";
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Icon version=\"1\" frameRate=\"0\" width=\"" + size + "\" height=\"" + size
                + "\" useVariableUpdater=\"DateTime.Day\" resDensity=\"480\"" + extra + ">\n"
                + "  <VariableBinders>\n"
                + "    <BroadcastBinder action=\"android.intent.action.TIME_SET\"/>\n"
                + "    <BroadcastBinder action=\"android.intent.action.DATE_CHANGED\"/>\n"
                + "  </VariableBinders>\n"
                + "  <Image x=\"" + half + "\" y=\"" + half
                + "\" align=\"center\" alignV=\"center\" src=\"calendar_d.png\" srcid=\"#date\"/>\n"
                + "</Icon>\n";
    }

    private static String calendarBgManifest(int size, boolean includeMiuiExtra, boolean hasDigits, ThemeArchive.DynamicMeta meta) {
        int half = size / 2;
        String extra = includeMiuiExtra ? " " + MIUI_EXTRA_RES : "";
        String numNode = hasDigits
                ? "  <ImageNumber x=\"" + half + "\" y=\"" + (half + (size >= 192 ? 6 : 5))
                + "\" align=\"center\" alignV=\"center\" src=\"date.png\" number=\"#date\"/>\n"
                : "  <DateTime x=\"" + half + "\" y=\"" + (half + (size >= 192 ? 12 : 11))
                + "\" align=\"center\" alignV=\"center\" size=\"" + (size >= 192 ? 82 : 78)
                + "\" color=\"" + meta.calendarDateColor + "\" format=\"d\"/>\n";
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Icon version=\"1\" frameRate=\"0\" width=\"" + size + "\" height=\"" + size
                + "\" useVariableUpdater=\"DateTime.Day\" resDensity=\"480\"" + extra + ">\n"
                + "  <VariableBinders>\n"
                + "    <BroadcastBinder action=\"android.intent.action.TIME_SET\"/>\n"
                + "    <BroadcastBinder action=\"android.intent.action.DATE_CHANGED\"/>\n"
                + "  </VariableBinders>\n"
                + "  <Image x=\"" + half + "\" y=\"" + half + "\" align=\"center\" alignV=\"center\" src=\"icon_bg.png\"/>\n"
                + numNode
                + "</Icon>\n";
    }

    private static int readBeInt(byte[] b, int off) {
        return ((b[off] & 0xFF) << 24) | ((b[off + 1] & 0xFF) << 16)
                | ((b[off + 2] & 0xFF) << 8) | (b[off + 3] & 0xFF);
    }

    private static int paethPredictor(int a, int b, int c) {
        int p = a + b - c;
        int pa = Math.abs(p - a);
        int pb = Math.abs(p - b);
        int pc = Math.abs(p - c);
        if (pa <= pb && pa <= pc) return a;
        return pb <= pc ? b : c;
    }

    private static byte[] cropCenterStripPng(byte[] pngBytes, int cropW) {
        if (pngBytes == null || pngBytes.length < 33
                || pngBytes[0] != (byte) 0x89 || pngBytes[1] != 0x50
                || pngBytes[2] != 0x4E || pngBytes[3] != 0x47) {
            return pngBytes;
        }
        int pos = 8;
        int w = -1, h = -1, bitDepth = -1, colorType = -1, interlace = -1;
        ByteArrayOutputStream idat = new ByteArrayOutputStream(pngBytes.length);
        while (pos + 12 <= pngBytes.length) {
            int len = readBeInt(pngBytes, pos);
            if (len < 0 || pos + 12 + len > pngBytes.length) return pngBytes;
            String type = new String(pngBytes, pos + 4, 4, StandardCharsets.US_ASCII);
            int dataOff = pos + 8;
            if ("IHDR".equals(type) && len >= 13) {
                w = readBeInt(pngBytes, dataOff);
                h = readBeInt(pngBytes, dataOff + 4);
                bitDepth = pngBytes[dataOff + 8] & 0xFF;
                colorType = pngBytes[dataOff + 9] & 0xFF;
                interlace = pngBytes[dataOff + 12] & 0xFF;
            } else if ("IDAT".equals(type)) {
                idat.write(pngBytes, dataOff, len);
            } else if ("IEND".equals(type)) {
                break;
            }
            pos += 12 + len;
        }
        if (w <= cropW || h <= 0 || bitDepth != 8 || interlace != 0 || (colorType != 6 && colorType != 2)) {
            return pngBytes;
        }
        int bpp = colorType == 6 ? 4 : 3;
        int stride = w * bpp;
        int expected = h * (1 + stride);
        byte[] raw = new byte[expected];
        java.util.zip.Inflater inf = new java.util.zip.Inflater();
        try {
            inf.setInput(idat.toByteArray());
            int off = 0;
            while (off < expected && !inf.finished()) {
                int n = inf.inflate(raw, off, expected - off);
                if (n <= 0) break;
                off += n;
            }
            if (off < expected) return pngBytes;
        } catch (java.util.zip.DataFormatException ignored) {
            return pngBytes;
        } finally {
            inf.end();
        }
        byte[] prev = new byte[stride];
        byte[] curr = new byte[stride];
        int x0 = (w - cropW) / 2;
        byte[] outRaw = new byte[h * (1 + cropW * 4)];
        for (int y = 0; y < h; y++) {
            int inRow = y * (1 + stride);
            int filter = raw[inRow] & 0xFF;
            for (int i = 0; i < stride; i++) {
                int v = raw[inRow + 1 + i] & 0xFF;
                int a = i >= bpp ? (curr[i - bpp] & 0xFF) : 0;
                int b = prev[i] & 0xFF;
                int c = i >= bpp ? (prev[i - bpp] & 0xFF) : 0;
                int recon;
                switch (filter) {
                    case 0: recon = v; break;
                    case 1: recon = (v + a) & 0xFF; break;
                    case 2: recon = (v + b) & 0xFF; break;
                    case 3: recon = (v + ((a + b) >>> 1)) & 0xFF; break;
                    case 4: recon = (v + paethPredictor(a, b, c)) & 0xFF; break;
                    default: return pngBytes;
                }
                curr[i] = (byte) recon;
            }
            int outRow = y * (1 + cropW * 4) + 1;
            for (int x = 0; x < cropW; x++) {
                int srcOff = (x0 + x) * bpp;
                int dstOff = outRow + x * 4;
                outRaw[dstOff] = curr[srcOff];
                outRaw[dstOff + 1] = curr[srcOff + 1];
                outRaw[dstOff + 2] = curr[srcOff + 2];
                outRaw[dstOff + 3] = bpp == 4 ? curr[srcOff + 3] : (byte) 255;
            }
            byte[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return ThemeFullPack.encodeRgbaPng(cropW, h, outRaw);
    }

    private static String clockManifest(int size, boolean includeMiuiExtra, boolean hasBg, boolean hasSecond,
                                        String bgName, String hourName, String minuteName) {
        int half = size / 2;
        String extra = includeMiuiExtra ? " " + MIUI_EXTRA_RES : "";
        String updater = hasSecond ? "DateTime.Second" : "DateTime.Minute";
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n");
        sb.append("<Icon version=\"1\" frameRate=\"1\" width=\"").append(size).append("\" height=\"").append(size)
                .append("\" resDensity=\"480\"").append(extra)
                .append(" useVariableUpdater=\"").append(updater).append("\">\n");
        sb.append("  <Var name=\"hour_angle_raw\" expression=\"#hour12*30+#minute/2\"/>\n");
        sb.append("  <Var name=\"minute_angle_raw\" expression=\"#minute*6+#second/10\"/>\n");
        if (hasSecond) {
            sb.append("  <Var name=\"second_angle\" expression=\"#second*6\"/>\n");
        }
        sb.append("  <Image x=\"").append(half).append("\" y=\"").append(half)
                .append("\" align=\"center\" alignV=\"center\" src=\"").append(bgName).append("\"/>\n");
        if (hasBg) {
            sb.append("  <Image x=\"").append(half).append("\" y=\"").append(half)
                    .append("\" align=\"center\" alignV=\"center\" src=\"clock_dial.png\"/>\n");
        }
        sb.append("  <Image x=\"").append(half).append("\" y=\"").append(half)
                .append("\" align=\"center\" alignV=\"center\" pivotX=\"").append(half).append("\" pivotY=\"").append(half)
                .append("\" src=\"").append(hourName).append("\" rotation=\"#hour_angle_raw\"/>\n");
        sb.append("  <Image x=\"").append(half).append("\" y=\"").append(half)
                .append("\" align=\"center\" alignV=\"center\" pivotX=\"").append(half).append("\" pivotY=\"").append(half)
                .append("\" src=\"").append(minuteName).append("\" rotation=\"#minute_angle_raw\"/>\n");
        if (hasSecond) {
            sb.append("  <Image x=\"").append(half).append("\" y=\"").append(half)
                    .append("\" align=\"center\" alignV=\"center\" pivotX=\"").append(half).append("\" pivotY=\"").append(half)
                    .append("\" src=\"clock_second.png\" rotation=\"#second_angle\"/>\n");
        }
        sb.append("</Icon>\n");
        return sb.toString();
    }

    private static String weatherManifest(ThemeArchive.DynamicMeta meta, boolean hasFont) {
        int textSize = Math.max(16, Math.round(MIUI_SIZE * meta.weatherTextSize));
        int textY = Math.round(MIUI_SIZE * meta.weatherPillY);
        String fontAttr = hasFont ? " fontPath=\"digits.ttf\"" : "";
        StringBuilder pill = new StringBuilder();
        if (meta.weatherPillFill != null && !meta.weatherPillFill.isEmpty()) {
            int pillH = Math.max(36, textSize + 14);
            int pillW = Math.max(74, Math.round(textSize * 3.0f));
            String rad = fmtFloat(Math.max(0f, meta.weatherPillRadius));
            String border = (meta.weatherPillBorder == null || meta.weatherPillBorder.isEmpty())
                    ? "#00000000" : meta.weatherPillBorder;
            pill.append("  <Rectangle x=\"91\" y=\"").append(textY)
                    .append("\" w=\"").append(pillW).append("\" h=\"").append(pillH)
                    .append("\" align=\"center\" alignV=\"center\" cornerRadius=\"").append(rad).append(',').append(rad)
                    .append("\" fillColor=\"").append(meta.weatherPillFill)
                    .append("\" strokeColor=\"").append(border)
                    .append("\" weight=\"").append(fmtFloat(Math.max(0f, meta.weatherPillBorderWidth)))
                    .append("\" strokeAlign=\"inner\" visibility=\"#has_weather\"/>\n");
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Icon version=\"1\" frameRate=\"0\" width=\"" + MIUI_SIZE + "\" height=\"" + MIUI_SIZE
                + "\" resDensity=\"480\" " + MIUI_EXTRA_RES + " useVariableUpdater=\"DateTime.Hour\">\n"
                + "  <ExternalCommands>\n"
                + "    <Trigger action=\"init,resume\">\n"
                + "      <BinderCommand name=\"weather\" command=\"refresh\"/>\n"
                + "    </Trigger>\n"
                + "  </ExternalCommands>\n"
                + "  <VariableBinders>\n"
                + "    <ContentProviderBinder name=\"weather\" uri=\"content://weather/actualWeatherData/1\" "
                + "columns=\"city_name,description,temperature,weather_type\" countName=\"has_weather\">\n"
                + "      <Variable name=\"weather_type\" type=\"int\" column=\"weather_type\"/>\n"
                + "      <Variable name=\"weather_temp\" type=\"string\" column=\"temperature\"/>\n"
                + "    </ContentProviderBinder>\n"
                + "  </VariableBinders>\n"
                + "  <Var name=\"weather_pic\" expression=\"" + MAML_WEATHER_EXPR + "\"/>\n"
                + "  <Image x=\"91\" y=\"91\" align=\"center\" alignV=\"center\" src=\"weather.png\" srcid=\"#weather_pic\"/>\n"
                + pill
                + "  <Text x=\"91\" y=\"" + textY + "\" align=\"center\" alignV=\"center\" size=\"" + textSize
                + "\" color=\"" + meta.weatherTextColor + "\"" + fontAttr
                + " textExp=\"#weather_temp+'°'\" visibility=\"#has_weather\"/>\n"
                + "</Icon>\n";
    }

    private static boolean putAllOrStop(ThemeZip zip, List<Map.Entry<String, byte[]>> files,
                                        BooleanSupplier cancelled) throws IOException {
        for (Map.Entry<String, byte[]> entry : files) {
            checkCancel(cancelled);
            String path = entry.getKey();
            boolean deflate = path.endsWith(".xml");
            if (!zip.putBytes(path, entry.getValue(), deflate)) {
                return false;
            }
        }
        return true;
    }

    private static List<Map.Entry<String, byte[]>> renderStyledCalendarFiles(
            String prefix, String suffix, int size, int inset,
            ThemeArchive.Renderer renderer, BooleanSupplier cancelled) throws IOException {
        List<Map.Entry<String, byte[]>> files = new ArrayList<>(32);
        for (int day = 1; day <= 31; day++) {
            checkCancel(cancelled);
            ByteArrayOutputStream buf = new ByteArrayOutputStream(16384);
            if (!renderer.renderStyledCalendarDay(day, size, inset, buf) || buf.size() == 0) {
                return null;
            }
            files.add(new AbstractMap.SimpleImmutableEntry<>(prefix + day + suffix, buf.toByteArray()));
        }
        return files;
    }

    private static List<Map.Entry<String, byte[]>> renderFancyCalendarFiles(
            int size, boolean includeMiuiExtra,
            ThemeArchive.Renderer renderer, ThemeArchive.DynamicMeta meta,
            BooleanSupplier cancelled) throws IOException {
        if (useStyledCalendar(renderer, meta)) {
            List<Map.Entry<String, byte[]>> styled = renderStyledCalendarFiles(
                    "calendar_d_", ".png", size, 0, renderer, cancelled);
            if (styled != null) {
                styled.add(new AbstractMap.SimpleImmutableEntry<>(
                        "manifest.xml",
                        calendarSpriteManifest(size, includeMiuiExtra).getBytes(StandardCharsets.UTF_8)));
                return styled;
            }
        }
        List<Map.Entry<String, byte[]>> files = new ArrayList<>();
        if (hasFullCalendarSprites(renderer)) {
            for (int day = 1; day <= 31; day++) {
                checkCancel(cancelled);
                files.add(new AbstractMap.SimpleImmutableEntry<>(
                        "calendar_d_" + day + ".png",
                        render(renderer, calendarSpriteKey(day), size, 0)));
            }
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    "manifest.xml",
                    calendarSpriteManifest(size, includeMiuiExtra).getBytes(StandardCharsets.UTF_8)));
            return files;
        }
        if (renderer.hasDynamicAsset(CALENDAR_BG)) {
            checkCancel(cancelled);
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    "icon_bg.png", render(renderer, CALENDAR_BG, size, 0)));
            boolean hasDigits = hasAllCalendarDigits(renderer);
            if (hasDigits) {
                for (int d = 0; d <= 9; d++) {
                    checkCancel(cancelled);
                    files.add(new AbstractMap.SimpleImmutableEntry<>(
                            "date_" + d + ".png",
                            render(renderer, calendarDigitKey(d), size, 0)));
                }
            }
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    "manifest.xml",
                    calendarBgManifest(size, includeMiuiExtra, hasDigits, meta).getBytes(StandardCharsets.UTF_8)));
            return files;
        }
        return null;
    }

    private static boolean writeFancyCalendar(ThemeZip inner, String dir, int size, boolean includeMiuiExtra,
                                                ThemeArchive.Renderer renderer, ThemeArchive.DynamicMeta meta,
                                                BooleanSupplier cancelled) throws IOException {
        List<Map.Entry<String, byte[]>> payload = renderFancyCalendarFiles(size, includeMiuiExtra, renderer, meta, cancelled);
        if (payload == null) return false;
        List<Map.Entry<String, byte[]>> prefixed = new ArrayList<>(payload.size());
        for (Map.Entry<String, byte[]> entry : payload) {
            prefixed.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/" + entry.getKey(), entry.getValue()));
        }
        return putAllOrStop(inner, prefixed, cancelled);
    }

    private static boolean writeFancyClock(ThemeZip inner, String dir, int size, boolean includeMiuiExtra,
                                             ThemeArchive.Renderer renderer,
                                             BooleanSupplier cancelled) throws IOException {
        return writeFancyClock(inner, dir, size, includeMiuiExtra, renderer, cancelled,
                "icon_bg.png", "clock_hour.png", "clock_minute.png");
    }

    private static boolean writeFancyClock(ThemeZip inner, String dir, int size, boolean includeMiuiExtra,
                                             ThemeArchive.Renderer renderer,
                                             BooleanSupplier cancelled,
                                             String bgName, String hourName, String minuteName) throws IOException {
        if (!hasClockAssets(renderer)) return false;
        boolean hasBg = renderer.hasDynamicAsset(CLOCK_BG);
        boolean hasSecond = renderer.hasDynamicAsset(CLOCK_SECOND);
        List<Map.Entry<String, byte[]>> files = new ArrayList<>();
        checkCancel(cancelled);
        files.add(new AbstractMap.SimpleImmutableEntry<>(
                dir + "/" + bgName,
                render(renderer, hasBg ? CLOCK_BG : CLOCK_DIAL, size, 0)));
        if (hasBg) {
            checkCancel(cancelled);
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    dir + "/clock_dial.png",
                    render(renderer, CLOCK_DIAL, size, 0)));
        }
        checkCancel(cancelled);
        files.add(new AbstractMap.SimpleImmutableEntry<>(
                dir + "/" + hourName,
                render(renderer, CLOCK_HOUR, size, 0)));
        checkCancel(cancelled);
        files.add(new AbstractMap.SimpleImmutableEntry<>(
                dir + "/" + minuteName,
                render(renderer, CLOCK_MINUTE, size, 0)));
        if (hasSecond) {
            checkCancel(cancelled);
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    dir + "/clock_second.png",
                    render(renderer, CLOCK_SECOND, size, 0)));
        }
        files.add(new AbstractMap.SimpleImmutableEntry<>(
                dir + "/manifest.xml",
                clockManifest(size, includeMiuiExtra, hasBg, hasSecond, bgName, hourName, minuteName).getBytes(StandardCharsets.UTF_8)));
        return putAllOrStop(inner, files, cancelled);
    }

    private static boolean writeMiuiWeather(ThemeZip inner, ThemeArchive.Renderer renderer,
                                            ThemeArchive.DynamicMeta meta, BooleanSupplier cancelled) throws IOException {
        if (!renderer.hasDynamicAsset(WEATHER_KEYS[0])) return false;
        List<Map.Entry<String, byte[]>> files = new ArrayList<>();
        for (int i = 0; i < WEATHER_KEYS.length; i++) {
            checkCancel(cancelled);
            String key = renderer.hasDynamicAsset(WEATHER_KEYS[i]) ? WEATHER_KEYS[i] : WEATHER_KEYS[0];
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    "fancy_icons/com.miui.weather2/weather_" + i + ".png",
                    render(renderer, key, MIUI_SIZE, 0)));
        }
        byte[] fontBytes = renderer.hasDynamicFont() ? renderer.readDynamicFont() : null;
        boolean hasFont = fontBytes != null && fontBytes.length > 0;
        if (hasFont) {
            files.add(new AbstractMap.SimpleImmutableEntry<>(
                    "fancy_icons/com.miui.weather2/digits.ttf", fontBytes));
        }
        files.add(new AbstractMap.SimpleImmutableEntry<>(
                "fancy_icons/com.miui.weather2/manifest.xml",
                weatherManifest(meta, hasFont).getBytes(StandardCharsets.UTF_8)));
        return putAllOrStop(inner, files, cancelled);
    }

    static Outcome writeInnerDynamic(ThemeZip inner, ThemeArchive.Format format,
                                     ThemeArchive.Renderer renderer,
                                     BooleanSupplier cancelled) throws IOException {
        ThemeArchive.DynamicMeta meta = parseMeta(renderer.readDynamicMeta());
        int groups = 0;
        boolean needsLauncher = false;

        if (format == ThemeArchive.Format.MTZ || format == ThemeArchive.Format.MAGISK) {
            List<Map.Entry<String, byte[]>> calPayload = renderFancyCalendarFiles(MIUI_SIZE, true, renderer, meta, cancelled);
            if (calPayload != null) {
                List<Map.Entry<String, byte[]>> calFiles = new ArrayList<>(calPayload.size() * 2);
                for (String pkg : new String[]{"com.android.calendar", "com.xiaomi.calendar"}) {
                    for (Map.Entry<String, byte[]> entry : calPayload) {
                        calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                                "fancy_icons/" + pkg + "/" + entry.getKey(), entry.getValue()));
                    }
                }
                if (putAllOrStop(inner, calFiles, cancelled)) groups++;
            }
            if (writeFancyClock(inner, "fancy_icons/com.android.deskclock", MIUI_SIZE, true, renderer, cancelled)) {
                groups++;
            }
            if (writeMiuiWeather(inner, renderer, meta, cancelled)) {
                groups++;
            }
            return new Outcome(groups, false);
        }

        if (format == ThemeArchive.Format.COLOR) {
            List<Map.Entry<String, byte[]>> calPayload = renderFancyCalendarFiles(COLOR_SIZE, false, renderer, meta, cancelled);
            if (calPayload != null) {
                List<Map.Entry<String, byte[]>> calFiles = new ArrayList<>(calPayload.size() * 2);
                for (String calDir : new String[]{"ic_launcher_calender", "ic_launcher_calendar"}) {
                    for (Map.Entry<String, byte[]> entry : calPayload) {
                        calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                                "fancy_icons/" + calDir + "/" + entry.getKey(), entry.getValue()));
                    }
                }
                if (putAllOrStop(inner, calFiles, cancelled)) groups++;
            }
            if (writeFancyClock(inner, "fancy_icons/ic_launcher_clock", COLOR_CLOCK_SIZE, false, renderer, cancelled,
                    "clock_day_bg.png", "clock_day_hour.png", "clock_day_minute.png")) {
                groups++;
            }
            return new Outcome(groups, false);
        }

        if (format == ThemeArchive.Format.HWT || format == ThemeArchive.Format.HNT) {
            boolean isHonor = format == ThemeArchive.Format.HNT;
            int hwInset = isHonor ? 10 : 0;
            String calPkg = isHonor ? "com.hihonor.calendar" : "com.huawei.calendar";
            String clockPkg = isHonor ? "com.hihonor.deskclock" : "com.huawei.deskclock";
            String weatherPkg = isHonor
                    ? "com.hihonor.android.totemweather" : "com.huawei.android.totemweather";

            List<Map.Entry<String, byte[]>> calPayload = null;
            if (useStyledCalendar(renderer, meta)) {
                calPayload = renderStyledCalendarFiles("calendar", ".png", HW_SIZE, hwInset, renderer, cancelled);
            }
            if (calPayload == null && hasFullCalendarSprites(renderer)) {
                calPayload = new ArrayList<>(31);
                for (int day = 1; day <= 31; day++) {
                    checkCancel(cancelled);
                    calPayload.add(new AbstractMap.SimpleImmutableEntry<>(
                            "calendar" + day + ".png",
                            render(renderer, calendarSpriteKey(day), HW_SIZE, hwInset)));
                }
            } else if (calPayload == null && renderer.hasDynamicAsset(CALENDAR_BG)) {
                checkCancel(cancelled);
                byte[] bg = render(renderer, CALENDAR_BG, HW_SIZE, hwInset);
                calPayload = Arrays.asList(
                        new AbstractMap.SimpleImmutableEntry<>("ic_calendar_background.png", bg),
                        new AbstractMap.SimpleImmutableEntry<>("calendar_background.png", bg)
                );
                needsLauncher = true;
            }
            if (calPayload != null) {
                List<Map.Entry<String, byte[]>> calFiles = new ArrayList<>(calPayload.size() * 2);
                for (String pkg : new String[]{"com.android.calendar", calPkg}) {
                    for (Map.Entry<String, byte[]> entry : calPayload) {
                        calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                                "dynamic_icons/" + pkg + "/" + entry.getKey(), entry.getValue()));
                    }
                }
                if (putAllOrStop(inner, calFiles, cancelled)) groups++;
            }

            if (hasClockAssets(renderer)) {
                String dir = "dynamic_icons/" + clockPkg;
                List<Map.Entry<String, byte[]>> clkFiles = new ArrayList<>();
                boolean hasClkBg = renderer.hasDynamicAsset(CLOCK_BG);
                byte[] bgPng = null;
                if (hasClkBg) {
                    checkCancel(cancelled);
                    bgPng = render(renderer, CLOCK_BG, HW_SIZE, hwInset);
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/ic_deskclock_background.png", bgPng));
                }
                checkCancel(cancelled);
                byte[] dialPng = render(renderer, CLOCK_DIAL, HW_SIZE, hwInset);
                clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/ic_deskclock_dial.png", dialPng));
                checkCancel(cancelled);
                byte[] hourPng = render(renderer, CLOCK_HOUR, HW_SIZE, hwInset);
                checkCancel(cancelled);
                byte[] minPng = render(renderer, CLOCK_MINUTE, HW_SIZE, hwInset);
                if (isHonor) {
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/ic_deskclock_hour.png", hourPng));
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/ic_deskclock_minute.png", minPng));
                    if (renderer.hasDynamicAsset(CLOCK_SECOND)) {
                        checkCancel(cancelled);
                        clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                                dir + "/ic_deskclock_second.png", render(renderer, CLOCK_SECOND, HW_SIZE, hwInset)));
                    }
                } else {
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                            dir + "/ic_deskclock_hour.png", cropCenterStripPng(hourPng, HW_CLOCK_HAND_W)));
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                            dir + "/ic_deskclock_minute.png", cropCenterStripPng(minPng, HW_CLOCK_HAND_W)));
                    if (renderer.hasDynamicAsset(CLOCK_SECOND)) {
                        checkCancel(cancelled);
                        byte[] secPng = render(renderer, CLOCK_SECOND, HW_SIZE, hwInset);
                        clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                                dir + "/ic_deskclock_second.png", cropCenterStripPng(secPng, HW_CLOCK_HAND_W)));
                    }
                    clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                            "dynamic_icons/com.android.deskclock/deskclock_bg.png", bgPng != null ? bgPng : dialPng));
                }
                if (putAllOrStop(inner, clkFiles, cancelled)) groups++;
            }

            boolean hasWeatherBg = renderer.hasDynamicAsset(WEATHER_BG);
            boolean hasWeatherSunny = renderer.hasDynamicAsset(WEATHER_KEYS[0]);
            if (hasWeatherBg || hasWeatherSunny) {
                String dir = "dynamic_icons/" + weatherPkg;
                List<Map.Entry<String, byte[]>> wFiles = new ArrayList<>();
                checkCancel(cancelled);
                wFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                        dir + "/ic_weather_background.png",
                        render(renderer, hasWeatherBg ? WEATHER_BG : WEATHER_KEYS[0], HW_SIZE, hwInset)));
                if (hasWeatherSunny) {
                    Map<String, byte[]> renderedCache = new HashMap<>();
                    for (String[] pair : WEATHER_HW_MAP) {
                        String chosen = renderer.hasDynamicAsset(pair[0]) ? pair[0] : WEATHER_KEYS[0];
                        byte[] img = renderedCache.get(chosen);
                        if (img == null) {
                            checkCancel(cancelled);
                            img = render(renderer, chosen, HW_SIZE, hwInset);
                            renderedCache.put(chosen, img);
                        }
                        wFiles.add(new AbstractMap.SimpleImmutableEntry<>(dir + "/" + pair[1], img));
                    }
                }
                if (putAllOrStop(inner, wFiles, cancelled)) groups++;
            }
            return new Outcome(groups, needsLauncher);
        }

        return new Outcome(0, false);
    }

    static boolean writeOuterLauncherModule(ThemeZip outer, ThemeArchive.Format format,
                                            ThemeArchive.Renderer renderer, File tempDir,
                                            BooleanSupplier cancelled) throws IOException {
        if (!needsHuaweiHonorLauncher(format, renderer)) return false;
        ThemeArchive.DynamicMeta meta = parseMeta(renderer.readDynamicMeta());
        boolean isHonor = format == ThemeArchive.Format.HNT;
        String moduleName = isHonor ? "com.hihonor.android.launcher" : "com.huawei.android.launcher";
        String rootTag = "resources";
        byte[] xmlBytes = ("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<" + rootTag + ">\n"
                + "  <color name=\"calendar_dynamic_date\">" + meta.calendarDateColor + "</color>\n"
                + "  <color name=\"calendar_dynamic\">" + meta.calendarWeekdayColor + "</color>\n"
                + "  <color name=\"calendar_dynamic_shadow\">" + meta.calendarShadowColor + "</color>\n"
                + "</" + rootTag + ">\n").getBytes(StandardCharsets.UTF_8);
        File tmp = tempDir == null
                ? File.createTempFile("toast-launcher-", ".zip")
                : File.createTempFile("toast-launcher-", ".zip", tempDir);
        try {
            CRC32 crc = new CRC32();
            CheckedOutputStream checked = new CheckedOutputStream(
                    new BufferedOutputStream(new FileOutputStream(tmp), 16384), crc);
            ThemeZip lz = new ThemeZip(checked);
            lz.setCancelled(cancelled);
            try {
                if (!lz.putBytes("theme.xml", xmlBytes, true)) {
                    throw new IOException("无法写入桌面动态日历配置");
                }
                if (isHonor && !lz.putBytes("night/theme.xml", xmlBytes, true)) {
                    throw new IOException("无法写入荣耀暗色桌面动态日历配置");
                }
                lz.finish();
            } catch (Throwable t) {
                lz.abort();
                throw t;
            } finally {
                lz.close();
            }
            if (!outer.putFileWithCrc(moduleName, tmp, crc.getValue(), tmp.length(), false)) {
                throw new IOException("主题包容量已达厂商上限，无法写入桌面模块：" + moduleName);
            }
            return true;
        } finally {
            tmp.delete();
        }
    }

    static int writeVivoDynamic(ThemeZip outer, ThemeArchive.Format format,
                                ThemeArchive.Renderer renderer,
                                BooleanSupplier cancelled) throws IOException {
        if (!format.vivo()) return 0;
        int size = format.canvas();
        int inset = format.inset();
        // OriginOS DynamicCalendarIcon / DynamicWeatherIcon draw assets directly onto the cell without
        // static icon_mask scaling; use zero extra inset so dynamic icons match static icon dimensions.
        int dynInset = 0;
        // DynamicClockIcon scales manifest offsets by 4/3 (320/240) and draws full 320x320 hand bitmaps
        // starting from the dial center, so shift left/top by -(size * 3 / 8) = -120 (-> -160 px).
        int clockOffset = size >= 300 ? -(size * 3 / 8) : -(size / 2);
        ThemeArchive.DynamicMeta meta = parseMeta(renderer.readDynamicMeta());
        int groups = 0;

        // 1. Live calendar: styled dynamic sprites or 31-day sprites take precedence over background mode.
        String calDir = "icons/dynamic_icon/com.bbk.calendar/";
        boolean vivoCalDone = false;
        if (useStyledCalendar(renderer, meta)) {
            List<Map.Entry<String, byte[]>> calFiles = renderStyledCalendarFiles(
                    calDir, ".png", size, dynInset, renderer, cancelled);
            if (calFiles != null) {
                String manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                        + "<ICON Version=\"3\">\n"
                        + "  <calendar>false</calendar>\n"
                        + "  <vivodefault>false</vivodefault>\n"
                        + "  <dateimage>true</dateimage>\n"
                        + "  <calendartweek>false</calendartweek>\n"
                        + "  <weektextsize>0</weektextsize>\n"
                        + "  <weektopoffset>-300</weektopoffset>\n"
                        + "  <calendardate>false</calendardate>\n"
                        + "</ICON>\n";
                calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                        calDir + "manifest.xml", manifest.getBytes(StandardCharsets.UTF_8)));
                if (putAllOrStop(outer, calFiles, cancelled)) {
                    groups++;
                    vivoCalDone = true;
                }
            }
        }
        if (!vivoCalDone && hasFullCalendarSprites(renderer)) {
            List<Map.Entry<String, byte[]>> calFiles = new ArrayList<>();
            for (int day = 1; day <= 31; day++) {
                checkCancel(cancelled);
                calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                        calDir + day + ".png",
                        render(renderer, calendarSpriteKey(day), size, dynInset)));
            }
            String manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<ICON Version=\"3\">\n"
                    + "  <calendar>false</calendar>\n"
                    + "  <vivodefault>false</vivodefault>\n"
                    + "  <dateimage>true</dateimage>\n"
                    + "  <calendartweek>false</calendartweek>\n"
                    + "  <weektextsize>0</weektextsize>\n"
                    + "  <weektopoffset>-300</weektopoffset>\n"
                    + "  <calendardate>false</calendardate>\n"
                    + "</ICON>\n";
            calFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    calDir + "manifest.xml", manifest.getBytes(StandardCharsets.UTF_8)));
            if (putAllOrStop(outer, calFiles, cancelled)) groups++;
        } else if (!vivoCalDone && renderer.hasDynamicAsset(CALENDAR_BG)) {
            checkCancel(cancelled);
            byte[] light = render(renderer, CALENDAR_BG, size, dynInset);
            byte[] dark = renderer.hasDynamicAsset(CALENDAR_BG_DARK)
                    ? render(renderer, CALENDAR_BG_DARK, size, dynInset) : light;
            int weekRgb = hexToRgbInt(meta.calendarWeekdayColor);
            int dateRgb = hexToRgbInt(meta.calendarDateColor);
            String manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<ICON Version=\"3\">\n"
                    + "  <calendar>false</calendar>\n"
                    + "  <vivodefault>false</vivodefault>\n"
                    + "  <dateimage>false</dateimage>\n"
                    + "  <calendartweek>true</calendartweek>\n"
                    + "  <weektextcolor>" + weekRgb + "</weektextcolor>\n"
                    + "  <calendardate>true</calendardate>\n"
                    + "  <datetextcolor>" + dateRgb + "</datetextcolor>\n"
                    + "</ICON>\n";
            List<Map.Entry<String, byte[]>> calFiles = Arrays.asList(
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "calendar_bg.png", light),
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "calendar_bg_1x1_0.png", light),
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "calendar_bg_1x1_1.png", light),
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "dark/calendar_bg_1x1_0.png", dark),
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "dark/calendar_bg_1x1_1.png", dark),
                    new AbstractMap.SimpleImmutableEntry<>(calDir + "manifest.xml", manifest.getBytes(StandardCharsets.UTF_8))
            );
            if (putAllOrStop(outer, calFiles, cancelled)) groups++;
        }

        // 2. Live clock: OriginOS hands point to 6 o'clock, so rotate 12 o'clock hands by 180°.
        if (hasClockAssets(renderer)) {
            String clkDir = "icons/dynamic_icon/com.android.BBKClock/";
            boolean hasSecond = renderer.hasDynamicAsset(CLOCK_SECOND);
            List<Map.Entry<String, byte[]>> clkFiles = new ArrayList<>();
            checkCancel(cancelled);
            clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    clkDir + "clock_dial.png", render(renderer, CLOCK_DIAL, size, dynInset, 0)));
            checkCancel(cancelled);
            clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    clkDir + "clock_hour.png", render(renderer, CLOCK_HOUR, size, dynInset, 180)));
            checkCancel(cancelled);
            clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    clkDir + "clock_minute.png", render(renderer, CLOCK_MINUTE, size, dynInset, 180)));
            if (hasSecond) {
                checkCancel(cancelled);
                clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                        clkDir + "clock_dial_center.png", render(renderer, CLOCK_SECOND, size, dynInset, 180)));
            }
            String manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<ICON Version=\"3\">\n"
                    + "  <enableClock>false</enableClock>\n"
                    + "  <enableSecond>" + (hasSecond ? "true" : "false") + "</enableSecond>\n"
                    + "  <hourleftoffset>" + clockOffset + "</hourleftoffset>\n"
                    + "  <hourtopoffset>" + clockOffset + "</hourtopoffset>\n"
                    + "  <minleftoffset>" + clockOffset + "</minleftoffset>\n"
                    + "  <mintopoffset>" + clockOffset + "</mintopoffset>\n"
                    + "  <centerleftoffset>" + clockOffset + "</centerleftoffset>\n"
                    + "  <centertopoffset>" + clockOffset + "</centertopoffset>\n"
                    + "</ICON>\n";
            clkFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    clkDir + "manifest.xml", manifest.getBytes(StandardCharsets.UTF_8)));
            if (putAllOrStop(outer, clkFiles, cancelled)) groups++;
        }

        // 3. Live weather: Vivo OriginOS v3 spec aligned with BBKLauncher2 j0(3) defaults (white #FFFFFF, offset 0, size 48/44)
        //    plus centered high-contrast capsule rendered by renderVivoWeatherSprite (dynamic_weather_bg.png stays clean).
        if (renderer.hasDynamicAsset(WEATHER_KEYS[0])) {
            String wDir = "icons/dynamic_icon/com.vivo.weather/";
            List<Map.Entry<String, byte[]>> wFiles = new ArrayList<>();
            for (String[] pair : VIVO_WEATHER_MAP) {
                if (!renderer.hasDynamicAsset(pair[0])) continue;
                checkCancel(cancelled);
                ByteArrayOutputStream spriteBuf = new ByteArrayOutputStream(16384);
                byte[] spriteBytes = (renderer.renderVivoWeatherSprite(pair[0], size, dynInset, spriteBuf) && spriteBuf.size() > 0)
                        ? spriteBuf.toByteArray()
                        : render(renderer, pair[0], size, dynInset, 0);
                wFiles.add(new AbstractMap.SimpleImmutableEntry<>(wDir + pair[1], spriteBytes));
            }
            checkCancel(cancelled);
            String bgKey = renderer.hasDynamicAsset(WEATHER_BG) ? WEATHER_BG : WEATHER_KEYS[0];
            wFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    wDir + "dynamic_weather_bg.png", render(renderer, bgKey, size, dynInset, 0)));
            wFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    wDir + "dynamic_weather_degree.png", VIVO_WEATHER_DEGREE_PNG));
            wFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    wDir + "dynamic_weather_minus.png", VIVO_WEATHER_MINUS_PNG));
            String manifest = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                    + "<ICON Version=\"3\">\n"
                    + "  <weatherEnabled>true</weatherEnabled>\n"
                    + "  <version>3</version>\n"
                    + "  <degreetextsize>64</degreetextsize>\n"
                    + "  <degreetextcolor>16777215</degreetextcolor>\n"
                    + "  <degreetextcolorcloudy>16777215</degreetextcolorcloudy>\n"
                    + "  <degreetextcolorfog>16777215</degreetextcolorfog>\n"
                    + "  <degreetextcolorhaze>16777215</degreetextcolorhaze>\n"
                    + "  <degreetextcolorovercast>16777215</degreetextcolorovercast>\n"
                    + "  <degreetextcolorrain>16777215</degreetextcolorrain>\n"
                    + "  <degreetextcolorsnow>16777215</degreetextcolorsnow>\n"
                    + "  <degreetextcolorsun>16777215</degreetextcolorsun>\n"
                    + "  <degreetextcolorthunder>16777215</degreetextcolorthunder>\n"
                    + "  <weatherleftoffset>0</weatherleftoffset>\n"
                    + "  <weathertopoffset>0</weathertopoffset>\n"
                    + "  <degreeleftoffset>4</degreeleftoffset>\n"
                    + "  <degreetopoffset>2</degreetopoffset>\n"
                    + "  <temperatureleftoffset>0</temperatureleftoffset>\n"
                    + "  <temperaturetopoffset>0</temperaturetopoffset>\n"
                    + "  <tempnumtextsize>48</tempnumtextsize>\n"
                    + "  <tempoctextsize>44</tempoctextsize>\n"
                    + "  <tempnumfontweight>60</tempnumfontweight>\n"
                    + "  <tempocfontweight>50</tempocfontweight>\n"
                    + "  <tempnumandcoffset>2</tempnumandcoffset>\n"
                    + "  <tempctopoffset>4</tempctopoffset>\n"
                    + "  <tempoctopdelta>0</tempoctopdelta>\n"
                    + "  <temperatureleftoffset_46>0</temperatureleftoffset_46>\n"
                    + "  <temperaturetopoffset_46>0</temperaturetopoffset_46>\n"
                    + "  <tempnumtextsize_46>48</tempnumtextsize_46>\n"
                    + "  <tempoctextsize_46>44</tempoctextsize_46>\n"
                    + "  <tempctopoffset_46>4</tempctopoffset_46>\n"
                    + "  <tempoctopdelta_46>0</tempoctopdelta_46>\n"
                    + "  <tempnumandcoffset_46>2</tempnumandcoffset_46>\n"
                    + "  <background>dynamic_weather_bg.png</background>\n"
                    + "</ICON>\n";
            wFiles.add(new AbstractMap.SimpleImmutableEntry<>(
                    wDir + "manifest.xml", manifest.getBytes(StandardCharsets.UTF_8)));
            if (putAllOrStop(outer, wFiles, cancelled)) groups++;
        }

        return groups;
    }
}
