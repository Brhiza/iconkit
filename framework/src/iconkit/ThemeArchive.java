package iconkit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.CheckedOutputStream;

/** Lightweight complete vendor theme shells containing static icons for reliable local import and mix-match. */
public final class ThemeArchive {
    public static final String DEFAULT_COLOR_EDITOR_VERSION = ThemeVendorRules.DEFAULT_COLOR_EDITOR_VERSION;
    private static final Pattern VALID_NAME = Pattern.compile("[a-zA-Z0-9_$]+(\\.[a-zA-Z0-9_$]+)*");
    private static final Pattern EDITOR_VERSION = Pattern.compile("[0-9]{4,6}");
    private static final String ENGINE_VERSION = ThemeVendorRules.ENGINE_VERSION;
    private static final byte[] EMPTY_ZIP = new byte[]{
            0x50, 0x4B, 0x05, 0x06,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00
    };
    private static final String HUAWEI_UNLOCK =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<HWTheme>\n"
            + "  <item style=\"magazine\"/>\n"
            + "  <item wallpaper=\"unlock_wallpaper_0.jpg\"/>\n"
            + "</HWTheme>\n";
    private static final String HONOR_UNLOCK =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<HnTheme>\n"
            + "  <item style=\"magazine\"/>\n"
            + "  <item wallpaper=\"unlock_wallpaper_0.jpg\"/>\n"
            + "</HnTheme>\n";
    private static final String VIVO_ICONSIZE =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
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
            + "  <defaultvariableiconradius>48</defaultvariableiconradius>\n"
            + "  <variableiconminradius>12</variableiconminradius>\n"
            + "  <variableiconmaxradius>99</variableiconmaxradius>\n"
            + "  <roundiconradius>99</roundiconradius>\n"
            + "  <folder_color>#80f7f7f7</folder_color>\n"
            + "  <originostheme>1</originostheme>\n"
            + "</ICONSIZE>\n";
    private static final String VIVO_ICONSIZE_XXXHDPI =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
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
            + "  <defaultvariableiconradius>66</defaultvariableiconradius>\n"
            + "  <variableiconminradius>12</variableiconminradius>\n"
            + "  <variableiconmaxradius>132</variableiconmaxradius>\n"
            + "  <roundiconradius>132</roundiconradius>\n"
            + "  <shape>1</shape>\n"
            + "  <folder_color>#80f7f7f7</folder_color>\n"
            + "  <originostheme>1</originostheme>\n"
            + "</ICONSIZE>\n";

    private static final long MIB = 1024L * 1024L;

    public enum Format {
        ITZ("itz", "icons/"),
        ITZ_COMPAT("itz", "icons/"),
        MTZ("mtz", "res/drawable-xxhdpi/"),
        HWT("hwt", ""),
        HNT("hnt", ""),
        COLOR("theme", "res/drawable-xxhdpi/"),
        ZIP("zip", ""),
        MAGISK("zip", "res/drawable-xxhdpi/"),
        MAGISK_VIVO("zip", "res/drawable-xxhdpi/");

        public final String suffix;
        final String prefix;

        Format(String suffix, String prefix) {
            this.suffix = suffix;
            this.prefix = prefix;
        }

        public boolean vivo() { return this == ITZ || this == ITZ_COMPAT; }
        public boolean magisk() { return this == MAGISK || this == MAGISK_VIVO; }
        public int canvas() { return ThemeVendorRules.canvas(this); }
        public int inset() { return ThemeVendorRules.inset(this); }
        public boolean supportsActivityNames() { return this == HWT || this == HNT || vivo() || this == MTZ || magisk(); }
        boolean nested() { return !vivo() && this != ZIP; }

        public long maxBytes() {
            return ThemeVendorRules.maxBytes(this);
        }

        public int maxIcons() {
            return ThemeVendorRules.maxIcons(this);
        }
    }

    public interface Renderer {
        void icon(String key, OutputStream out) throws IOException;
        void preview(int offset, int cols, int rows, int w, int h, boolean png, OutputStream out) throws IOException;
        default void wallpaper(int w, int h, boolean lock, boolean png, OutputStream out) throws IOException {
            preview(lock ? 1 : 0, 3, 6, w, h, png, out);
        }
        default void prepareBatch(List<String> keys) throws IOException {}
        default boolean hasDynamicAsset(String relPath) { return false; }
        default byte[] readDynamicMeta() throws IOException { return null; }
        default boolean hasDynamicFont() { return hasDynamicAsset("dynamic/digits.ttf"); }
        default byte[] readDynamicFont() throws IOException { return null; }
        default boolean renderStyledCalendarDay(int day, int targetSize, int targetInset, OutputStream out) throws IOException {
            return false;
        }
        default boolean renderVivoWeatherSprite(String relPath, int targetSize, int targetInset, OutputStream out) throws IOException {
            return false;
        }
        default void dynamicAsset(String relPath, int size, int inset, OutputStream out) throws IOException {
            throw new IOException("不支持动态图标资源：" + relPath);
        }
        default void dynamicAsset(String relPath, int size, int inset, int rotateDegrees, OutputStream out) throws IOException {
            dynamicAsset(relPath, size, inset, out);
        }
        default boolean hasFullThemeAsset(String relPath) { return false; }
        default byte[] readFullThemeMeta() throws IOException { return null; }
        default byte[] readFullThemeAssetBytes(String relPath) throws IOException { return null; }
        default void themeImage(String relPath, int w, int h, boolean png, OutputStream out) throws IOException {
            throw new IOException("不支持完整主题素材：" + relPath);
        }
        default byte[] themeImageNinePatch(String relPath, int w, int h) throws IOException {
            return null;
        }
        default byte[] themeImageCompiledNinePatch(String relPath, int w, int h) throws IOException {
            return null;
        }
        default void renderFullPreview(String kind, int w, int h, boolean png, OutputStream out) throws IOException {
            if ("lock".equals(kind)) {
                wallpaper(w, h, true, png, out);
            } else {
                int cols = "land".equals(kind) ? 6 : 4;
                int rows = "land".equals(kind) ? 4 : 6;
                int offset = "icons2".equals(kind) ? 32 : 0;
                preview(offset, cols, rows, w, h, png, out);
            }
        }
    }

    public static final class FullThemeMeta {
        public final String style, displayName;
        public final String accent, accentSecondary, accentPressed;
        public final String surfaceLight, surfaceDark, surfaceCardLight, surfaceCardDark;
        public final String textPrimaryLight, textPrimaryDark, textSecondaryLight, textSecondaryDark;
        public final String folderBgLight, folderBgDark, folderTextLight, folderTextDark;
        public final String qsActiveBg, qsInactiveBgLight, qsInactiveBgDark, qsIconActive, qsIconInactiveLight, qsIconInactiveDark;
        public final String statusBarTintLight, statusBarTintDark;
        public final String dialerBgLight, dialerBgDark, dialerKeyBgLight, dialerKeyBgDark, dialerCallBtn;
        public final String mmsBubbleOut, mmsBubbleOutText, mmsBubbleInLight, mmsBubbleInDark;
        public final String settingsBgLight, settingsBgDark, settingsCardLight, settingsCardDark;
        public final String clockColor, dateColor, hintColor, pillFill, pillBorder, unlockHint, styleVariant;
        public final int pillRadius, clockSize, dateSize, folderCornerRadius;
        public final float clockYRatio;
        public final boolean antiAlias;
        public final String indicatorActive, indicatorInactive;

        FullThemeMeta(String style, String displayName,
                      String accent, String accentSecondary, String accentPressed,
                      String surfaceLight, String surfaceDark, String surfaceCardLight, String surfaceCardDark,
                      String textPrimaryLight, String textPrimaryDark, String textSecondaryLight, String textSecondaryDark,
                      String folderBgLight, String folderBgDark, String folderTextLight, String folderTextDark,
                      String qsActiveBg, String qsInactiveBgLight, String qsInactiveBgDark,
                      String qsIconActive, String qsIconInactiveLight, String qsIconInactiveDark,
                      String statusBarTintLight, String statusBarTintDark,
                      String dialerBgLight, String dialerBgDark, String dialerKeyBgLight, String dialerKeyBgDark, String dialerCallBtn,
                      String mmsBubbleOut, String mmsBubbleOutText, String mmsBubbleInLight, String mmsBubbleInDark,
                      String settingsBgLight, String settingsBgDark, String settingsCardLight, String settingsCardDark,
                      String clockColor, String dateColor, String hintColor, String pillFill, String pillBorder,
                      int pillRadius, float clockYRatio, int clockSize, int dateSize, boolean antiAlias,
                      String unlockHint, String styleVariant,
                      int folderCornerRadius, String indicatorActive, String indicatorInactive) {
            this.style = style;
            this.displayName = displayName;
            this.accent = accent;
            this.accentSecondary = accentSecondary;
            this.accentPressed = accentPressed;
            this.surfaceLight = surfaceLight;
            this.surfaceDark = surfaceDark;
            this.surfaceCardLight = surfaceCardLight;
            this.surfaceCardDark = surfaceCardDark;
            this.textPrimaryLight = textPrimaryLight;
            this.textPrimaryDark = textPrimaryDark;
            this.textSecondaryLight = textSecondaryLight;
            this.textSecondaryDark = textSecondaryDark;
            this.folderBgLight = folderBgLight;
            this.folderBgDark = folderBgDark;
            this.folderTextLight = folderTextLight;
            this.folderTextDark = folderTextDark;
            this.qsActiveBg = qsActiveBg;
            this.qsInactiveBgLight = qsInactiveBgLight;
            this.qsInactiveBgDark = qsInactiveBgDark;
            this.qsIconActive = qsIconActive;
            this.qsIconInactiveLight = qsIconInactiveLight;
            this.qsIconInactiveDark = qsIconInactiveDark;
            this.statusBarTintLight = statusBarTintLight;
            this.statusBarTintDark = statusBarTintDark;
            this.dialerBgLight = dialerBgLight;
            this.dialerBgDark = dialerBgDark;
            this.dialerKeyBgLight = dialerKeyBgLight;
            this.dialerKeyBgDark = dialerKeyBgDark;
            this.dialerCallBtn = dialerCallBtn;
            this.mmsBubbleOut = mmsBubbleOut;
            this.mmsBubbleOutText = mmsBubbleOutText;
            this.mmsBubbleInLight = mmsBubbleInLight;
            this.mmsBubbleInDark = mmsBubbleInDark;
            this.settingsBgLight = settingsBgLight;
            this.settingsBgDark = settingsBgDark;
            this.settingsCardLight = settingsCardLight;
            this.settingsCardDark = settingsCardDark;
            this.clockColor = clockColor;
            this.dateColor = dateColor;
            this.hintColor = hintColor;
            this.pillFill = pillFill;
            this.pillBorder = pillBorder;
            this.pillRadius = pillRadius;
            this.clockYRatio = clockYRatio;
            this.clockSize = clockSize;
            this.dateSize = dateSize;
            this.antiAlias = antiAlias;
            this.unlockHint = unlockHint;
            this.styleVariant = styleVariant;
            this.folderCornerRadius = folderCornerRadius;
            this.indicatorActive = indicatorActive;
            this.indicatorInactive = indicatorInactive;
        }

        public static FullThemeMeta parse(byte[] raw) {
            return ThemeFullPack.parseMeta(raw);
        }
    }

    public static final class DynamicMeta {
        public final String calendarDateColor;
        public final String calendarWeekdayColor;
        public final String calendarShadowColor;
        public final String weatherTextColor;
        public final boolean calendarUseBg;
        public final float calendarDateX;
        public final float calendarDateY;
        public final float calendarDateSize;
        public final float calendarDateRotate;
        public final String calendarDateStrokeColor;
        public final float calendarDateStrokeWidth;
        public final String calendarDateShadowColor;
        public final float calendarDateShadowDy;
        public final boolean calendarAntiAlias;
        public final float weatherTextSize;
        public final float weatherPillY;
        public final String weatherPillFill;
        public final String weatherPillBorder;
        public final float weatherPillBorderWidth;
        public final float weatherPillRadius;

        DynamicMeta(String calDate, String calWeek, String calShadow, String weatherText,
                    boolean calendarUseBg, float calendarDateX, float calendarDateY, float calendarDateSize,
                    float calendarDateRotate, String calendarDateStrokeColor, float calendarDateStrokeWidth,
                    String calendarDateShadowColor, float calendarDateShadowDy, boolean calendarAntiAlias,
                    float weatherTextSize, float weatherPillY, String weatherPillFill,
                    String weatherPillBorder, float weatherPillBorderWidth, float weatherPillRadius) {
            this.calendarDateColor = calDate;
            this.calendarWeekdayColor = calWeek;
            this.calendarShadowColor = calShadow;
            this.weatherTextColor = weatherText;
            this.calendarUseBg = calendarUseBg;
            this.calendarDateX = calendarDateX;
            this.calendarDateY = calendarDateY;
            this.calendarDateSize = calendarDateSize;
            this.calendarDateRotate = calendarDateRotate;
            this.calendarDateStrokeColor = calendarDateStrokeColor;
            this.calendarDateStrokeWidth = calendarDateStrokeWidth;
            this.calendarDateShadowColor = calendarDateShadowColor;
            this.calendarDateShadowDy = calendarDateShadowDy;
            this.calendarAntiAlias = calendarAntiAlias;
            this.weatherTextSize = weatherTextSize;
            this.weatherPillY = weatherPillY;
            this.weatherPillFill = weatherPillFill;
            this.weatherPillBorder = weatherPillBorder;
            this.weatherPillBorderWidth = weatherPillBorderWidth;
            this.weatherPillRadius = weatherPillRadius;
        }

        public static DynamicMeta parse(byte[] raw) {
            return ThemeDynamicIcons.parseMeta(raw);
        }
    }

    public static final class Result {
        public final int written;
        public final int caseSkipped;
        public final int limitSkipped;
        public final long bytes;
        public final int dynamicWritten;
        public final int fullThemeModules;

        Result(int written, int caseSkipped, int limitSkipped, long bytes) {
            this(written, caseSkipped, limitSkipped, bytes, 0, 0);
        }

        Result(int written, int caseSkipped, int limitSkipped, long bytes, int dynamicWritten) {
            this(written, caseSkipped, limitSkipped, bytes, dynamicWritten, 0);
        }

        Result(int written, int caseSkipped, int limitSkipped, long bytes, int dynamicWritten, int fullThemeModules) {
            this.written = written;
            this.caseSkipped = caseSkipped;
            this.limitSkipped = limitSkipped;
            this.bytes = bytes;
            this.dynamicWritten = dynamicWritten;
            this.fullThemeModules = fullThemeModules;
        }
    }

    private static String xml(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x20 && c != '\t' && c != '\n' && c != '\r') continue;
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

    private static String jsonString(String s) {
        StringBuilder out = new StringBuilder(s.length() + 2);
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': out.append("\\\\"); break;
                case '"': out.append("\\\""); break;
                case '\b': out.append("\\b"); break;
                case '\f': out.append("\\f"); break;
                case '\n': out.append("\\n"); break;
                case '\r': out.append("\\r"); break;
                case '\t': out.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
            }
        }
        return out.append('"').toString();
    }

    private static final String MAGISK_UPDATER_SCRIPT = "#MAGISK\n";
    private static final String MAGISK_UPDATE_BINARY =
            "#!/sbin/sh\n"
            + "umask 022\n"
            + "ui_print() { echo \"$1\"; }\n"
            + "require_new_magisk() {\n"
            + "  ui_print \"*******************************\"\n"
            + "  ui_print \" Please install Magisk v20.4+! \"\n"
            + "  ui_print \"*******************************\"\n"
            + "  exit 1\n"
            + "}\n"
            + "OUTFD=$2\n"
            + "ZIPFILE=$3\n"
            + "mount /data 2>/dev/null\n"
            + "[ -f /data/adb/magisk/util_functions.sh ] || require_new_magisk\n"
            + ". /data/adb/magisk/util_functions.sh\n"
            + "[ \"$MAGISK_VER_CODE\" -lt 20400 ] && require_new_magisk\n"
            + "install_module\n"
            + "exit 0\n";
    private static final String MAGISK_CUSTOMIZE =
            "#!/system/bin/sh\n"
            + "SKIPUNZIP=1\n"
            + "\n"
            + "ui_print \"- 正在安装吐司图标模块...\"\n"
            + "\n"
            + "unzip -oj \"$ZIPFILE\" module.prop post-fs-data.sh service.sh uninstall.sh -d \"$MODPATH\" >/dev/null 2>&1 || abort \"! 模块解压失败\"\n"
            + "\n"
            + "clear_caches() {\n"
            + "  rm -rf /data/system/package_cache/* \\\n"
            + "         /data/system/theme_magic/customized_icons/* \\\n"
            + "         /data/system/customized_icons/* \\\n"
            + "         /data/user/0/com.xiaomi.market/files/download_icon/* \\\n"
            + "         /data/user/0/com.xiaomi.market/cache/icons/* 2>/dev/null || true\n"
            + "}\n"
            + "\n"
            + "write_empty_zip() {\n"
            + "  printf '\\120\\113\\005\\006\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000\\000' > \"$1\"\n"
            + "}\n"
            + "\n"
            + "map_mod_dir() {\n"
            + "  case \"$1\" in\n"
            + "    /system/*) echo \"$MODPATH$1\" ;;\n"
            + "    /product/*|/vendor/*|/system_ext/*|/odm/*) echo \"$MODPATH/system$1\" ;;\n"
            + "    *) echo \"\" ;;\n"
            + "  esac\n"
            + "}\n"
            + "\n"
            + "MIUI_VER=\"$(getprop ro.miui.ui.version.code 2>/dev/null)\"\n"
            + "VIVO_VER=\"$(getprop ro.vivo.os.build.display.id 2>/dev/null)\"\n"
            + "\n"
            + "if [ -n \"$MIUI_VER\" ] || [ -d /mi_ext/product/media/theme/default ] || [ -d /product/media/theme/default ] || [ -d /system/media/theme/default ] || [ -d /vendor/media/theme/default ]; then\n"
            + "  if [ -d /mi_ext/product/media/theme/default ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /mi_ext/product/media 2>/dev/null || echo /mi_ext/product/media)\"\n"
            + "  elif [ -d /product/media/theme/default ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /product/media 2>/dev/null || echo /product/media)\"\n"
            + "  elif [ -d /system/media/theme/default ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /system/media 2>/dev/null || echo /system/media)\"\n"
            + "  elif [ -d /vendor/media/theme/default ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /vendor/media 2>/dev/null || echo /vendor/media)\"\n"
            + "  elif [ -e /system/media ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /system/media 2>/dev/null || echo /system/media)\"\n"
            + "  elif [ -d /product/media ]; then\n"
            + "    REAL_MEDIA=\"$(readlink -f /product/media 2>/dev/null || echo /product/media)\"\n"
            + "  else\n"
            + "    abort \"! 未找到主题目录\"\n"
            + "  fi\n"
            + "  case \"$REAL_MEDIA\" in\n"
            + "    /system/*) MOUNT_MEDIA=\"${REAL_MEDIA#/}\" ;;\n"
            + "    /product/*|/vendor/*|/system_ext/*|/odm/*) MOUNT_MEDIA=\"system$REAL_MEDIA\" ;;\n"
            + "    *) MOUNT_MEDIA=\"\" ;;\n"
            + "  esac\n"
            + "  if [ -n \"$MOUNT_MEDIA\" ]; then\n"
            + "    THEME_BASE=\"$MODPATH/$MOUNT_MEDIA/theme\"\n"
            + "    ui_print \"- 检测到 MIUI / HyperOS（$REAL_MEDIA）\"\n"
            + "  else\n"
            + "    THEME_BASE=\"$MODPATH/payload/miui/theme\"\n"
            + "    printf '%s\\n' \"$REAL_MEDIA/theme\" > \"$MODPATH/.bind_target\"\n"
            + "    ui_print \"- 检测到 MIUI / HyperOS 独立分区（$REAL_MEDIA）\"\n"
            + "  fi\n"
            + "  mkdir -p \"$THEME_BASE/default\" \"$THEME_BASE/miui_mod_icons\"\n"
            + "  unzip -oj \"$ZIPFILE\" icons -d \"$THEME_BASE/default\" >/dev/null 2>&1 || abort \"! 写入 icons 失败\"\n"
            + "  unzip -oj \"$THEME_BASE/default/icons\" \"res/drawable-xxhdpi/*.png\" -d \"$THEME_BASE/miui_mod_icons\" >/dev/null 2>&1 || true\n"
            + "  if ! unzip -l \"$THEME_BASE/default/icons\" 2>/dev/null | grep -q 'fancy_icons/'; then\n"
            + "    [ -n \"$MOUNT_MEDIA\" ] && REPLACE=\"/$MOUNT_MEDIA/theme/miui_mod_icons/dynamic\"\n"
            + "    write_empty_zip \"$THEME_BASE/default/dynamicicons\"\n"
            + "  fi\n"
            + "  clear_caches\n"
            + "elif [ -n \"$VIVO_VER\" ] || [ -d /system/etc/theme/style/1/icons ] || [ -d /system/etc/theme/icons ]; then\n"
            + "  if [ -d /system/etc/theme/style/1/icons ]; then\n"
            + "    RAW_TARGET=/system/etc/theme/style/1/icons\n"
            + "  elif [ -d /system/etc/theme/icons ]; then\n"
            + "    RAW_TARGET=/system/etc/theme/icons\n"
            + "  else\n"
            + "    abort \"! 未找到 OriginOS 图标目录\"\n"
            + "  fi\n"
            + "  REAL_TARGET=\"$(readlink -f \"$RAW_TARGET\" 2>/dev/null || echo \"$RAW_TARGET\")\"\n"
            + "  MAPPED=\"$(map_mod_dir \"$REAL_TARGET\")\"\n"
            + "  if [ -n \"$MAPPED\" ]; then\n"
            + "    TARGET_DIR=\"$MAPPED\"\n"
            + "    ui_print \"- 检测到 OriginOS（$REAL_TARGET）\"\n"
            + "  else\n"
            + "    TARGET_DIR=\"$MODPATH/payload/vivo_icons\"\n"
            + "    printf '%s\\n' \"$REAL_TARGET\" > \"$MODPATH/.bind_dir\"\n"
            + "    ui_print \"- 检测到 OriginOS 独立分区（$REAL_TARGET）\"\n"
            + "  fi\n"
            + "  mkdir -p \"$TARGET_DIR\"\n"
            + "  TMP_ICONS=\"$MODPATH/.icons.tmp\"\n"
            + "  unzip -oj \"$ZIPFILE\" icons -d \"$MODPATH\" >/dev/null 2>&1 || abort \"! 读取 icons 失败\"\n"
            + "  mv -f \"$MODPATH/icons\" \"$TMP_ICONS\"\n"
            + "  unzip -oj \"$TMP_ICONS\" \"res/drawable-xxhdpi/*.png\" -d \"$TARGET_DIR\" >/dev/null 2>&1 || { rm -f \"$TMP_ICONS\"; abort \"! 展开图标失败\"; }\n"
            + "  rm -f \"$TMP_ICONS\"\n"
            + "else\n"
            + "  abort \"! 当前系统暂不支持面具图标挂载\"\n"
            + "fi\n"
            + "\n"
            + "set_perm_recursive \"$MODPATH\" 0 0 0755 0644\n"
            + "set_perm \"$MODPATH/post-fs-data.sh\" 0 0 0755\n"
            + "set_perm \"$MODPATH/service.sh\" 0 0 0755\n"
            + "set_perm \"$MODPATH/uninstall.sh\" 0 0 0755\n"
            + "ui_print \"- 完成，重启设备生效\"\n";
    private static final String MAGISK_POST_FS_DATA =
            "#!/system/bin/sh\n"
            + "MODDIR=\"${0%/*}\"\n"
            + "\n"
            + "seed_missing() {\n"
            + "  src_dir=\"$1\"\n"
            + "  dst_dir=\"$2\"\n"
            + "  [ -d \"$src_dir\" ] && [ -d \"$dst_dir\" ] || return 0\n"
            + "  for f in \"$src_dir\"/*; do\n"
            + "    [ -e \"$f\" ] || continue\n"
            + "    b=\"${f##*/}\"\n"
            + "    [ -e \"$dst_dir/$b\" ] || cp -a \"$f\" \"$dst_dir/$b\" 2>/dev/null || true\n"
            + "  done\n"
            + "}\n"
            + "\n"
            + "if [ -f \"$MODDIR/.bind_target\" ]; then\n"
            + "  TARGET=\"$(cat \"$MODDIR/.bind_target\" 2>/dev/null)\"\n"
            + "  SRC=\"$MODDIR/payload/miui/theme\"\n"
            + "  if [ -n \"$TARGET\" ] && [ -d \"$SRC\" ]; then\n"
            + "    [ -f \"$SRC/default/icons\" ] && [ -f \"$TARGET/default/icons\" ] && mount --bind \"$SRC/default/icons\" \"$TARGET/default/icons\" 2>/dev/null || true\n"
            + "    [ -f \"$SRC/default/dynamicicons\" ] && [ -f \"$TARGET/default/dynamicicons\" ] && mount --bind \"$SRC/default/dynamicicons\" \"$TARGET/default/dynamicicons\" 2>/dev/null || true\n"
            + "    if [ -d \"$SRC/miui_mod_icons\" ] && [ -d \"$TARGET/miui_mod_icons\" ]; then\n"
            + "      seed_missing \"$TARGET/miui_mod_icons\" \"$SRC/miui_mod_icons\"\n"
            + "      mount --bind \"$SRC/miui_mod_icons\" \"$TARGET/miui_mod_icons\" 2>/dev/null || true\n"
            + "    fi\n"
            + "  fi\n"
            + "fi\n"
            + "\n"
            + "if [ -f \"$MODDIR/.bind_dir\" ]; then\n"
            + "  TARGET=\"$(cat \"$MODDIR/.bind_dir\" 2>/dev/null)\"\n"
            + "  SRC=\"$MODDIR/payload/vivo_icons\"\n"
            + "  if [ -n \"$TARGET\" ] && [ -d \"$TARGET\" ] && [ -d \"$SRC\" ]; then\n"
            + "    seed_missing \"$TARGET\" \"$SRC\"\n"
            + "    mount --bind \"$SRC\" \"$TARGET\" 2>/dev/null || true\n"
            + "  fi\n"
            + "fi\n";
    private static final String MAGISK_SERVICE =
            "#!/system/bin/sh\n"
            + "while [ \"$(getprop sys.boot_completed 2>/dev/null)\" != \"1\" ]; do\n"
            + "  sleep 2\n"
            + "done\n"
            + "for d in /data/user/0/com.xiaomi.market/files/download_icon /data/user/0/com.xiaomi.market/cache/icons; do\n"
            + "  [ -d \"$d\" ] && rm -rf \"$d\"/* 2>/dev/null || true\n"
            + "done\n";
    private static final String MAGISK_UNINSTALL =
            "#!/system/bin/sh\n"
            + "rm -rf /data/system/package_cache/* \\\n"
            + "       /data/system/theme_magic/customized_icons/* \\\n"
            + "       /data/system/customized_icons/* \\\n"
            + "       /data/user/0/com.xiaomi.market/files/download_icon/* \\\n"
            + "       /data/user/0/com.xiaomi.market/cache/icons/* 2>/dev/null || true\n";

    private static String propValue(String value) {
        return value.replace('\r', ' ').replace('\n', ' ').trim();
    }

    private static String moduleId(String asciiTitle) {
        String[] raw = asciiTitle.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        StringBuilder out = new StringBuilder();
        for (String token : raw) {
            if (token.isEmpty() || token.matches("\\d+") || token.equals("custom") || token.equals("icons")) {
                continue;
            }
            if (out.length() > 0) out.append('_');
            out.append(token);
        }
        String id = out.length() == 0 ? "toast_icons" : out + "_icons";
        return id.length() > 64 ? id.substring(0, 64) : id;
    }

    private static int moduleVersionCode(String version) {
        String[] parts = version.split("[^0-9]+");
        int major = 0, minor = 0, patch = 0, idx = 0;
        for (String part : parts) {
            if (part.isEmpty()) continue;
            int n;
            try { n = Integer.parseInt(part); } catch (NumberFormatException ignored) { break; }
            if (idx == 0) major = Math.min(n, 9999);
            else if (idx == 1) minor = Math.min(n, 99);
            else if (idx == 2) { patch = Math.min(n, 99); break; }
            idx++;
        }
        int code = major * 10000 + minor * 100 + patch;
        return code > 0 ? code : 1;
    }

    private static String moduleProp(String name, String asciiTitle, String author, String version) {
        return "id=" + moduleId(asciiTitle) + "\n"
                + "name=" + propValue(name) + "\n"
                + "version=" + propValue(version) + "\n"
                + "versionCode=" + moduleVersionCode(version) + "\n"
                + "author=" + propValue(author) + "\n"
                + "description=Toast Icon Pack module (MIUI / HyperOS / OriginOS)\n";
    }

    private static String defaultAscii(String name, String version) {
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == ' ' || c == '-' || c == '_') {
                clean.append(c);
            }
        }
        String value = clean.toString().trim().replaceAll("\\s+", " ");
        if (value.isEmpty()) value = "Toast Icons " + version;
        return value;
    }

    private static String[][] vendorAliases(Format format) {
        return ThemeVendorRules.aliases(format);
    }

    private static ThemeVendorRules.SystemFallback[] vendorFallbacks(Format format) {
        return ThemeVendorRules.fallbacks(format);
    }

    public static byte[] injectFullStretchNpTc(byte[] pngBytes, int w, int h) {
        return ThemeFullPack.injectFullStretchNpTc(pngBytes, w, h);
    }

    public static boolean isVendorSystemKey(Format format, String key) {
        return ThemeVendorRules.isVendorSystemKey(format, key);
    }

    private static boolean matchesInstalledPackage(String target, Set<String> installedPackages) {
        String low = target.trim().toLowerCase(Locale.ROOT);
        if (low.isEmpty()) return false;
        if (low.indexOf('.') < 0) return true;
        if (installedPackages.contains(low) || installedPackages.contains(target)) return true;
        int us = low.indexOf('_');
        String base = us > 0 ? low.substring(0, us) : low;
        if (installedPackages.contains(base)) return true;
        String cand = base;
        int dot;
        while ((dot = cand.lastIndexOf('.')) > 0) {
            cand = cand.substring(0, dot);
            if (installedPackages.contains(cand)) return true;
        }
        return false;
    }

    public static LinkedHashMap<String, String> supplementSystemSlots(
            Format format,
            Map<String, String> icons,
            Function<String, String> resolveAvailableDrawable,
            Set<String> installedPackages) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>(icons);
        ThemeVendorRules.SystemFallback[] rules = vendorFallbacks(format);
        if (rules == null || resolveAvailableDrawable == null) {
            return out;
        }
        Set<String> existingLower = new HashSet<>();
        for (String key : out.keySet()) {
            existingLower.add(key.toLowerCase(Locale.ROOT));
        }
        Set<String> installedLower = null;
        if (installedPackages != null) {
            installedLower = new HashSet<>();
            for (String pkg : installedPackages) {
                if (pkg != null && !pkg.isEmpty()) installedLower.add(pkg.toLowerCase(Locale.ROOT));
            }
        }
        for (ThemeVendorRules.SystemFallback rule : rules) {
            String lower = rule.target.toLowerCase(Locale.ROOT);
            if (existingLower.contains(lower)) {
                continue;
            }
            if (!rule.alwaysEmit && installedLower != null && !matchesInstalledPackage(rule.target, installedLower)) {
                continue;
            }
            String effective = resolveAvailableDrawable.apply(rule.drawableId);
            if (effective != null && !effective.isEmpty() && existingLower.add(lower)) {
                out.put(rule.target, effective);
            }
        }
        return out;
    }

    public static LinkedHashMap<String, String> expandAliases(Format format, Map<String, String> icons) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>(icons);
        String[][] pairs = vendorAliases(format);
        if (pairs == null) {
            return out;
        }
        Set<String> existingLower = new HashSet<>();
        for (String key : out.keySet()) {
            existingLower.add(key.toLowerCase(Locale.ROOT));
        }
        for (String[] pair : pairs) {
            String src = pair[0];
            String alias = pair[1];
            String value = out.get(src);
            if (value != null && existingLower.add(alias.toLowerCase(Locale.ROOT))) {
                out.put(alias, value);
            }
        }
        return out;
    }

    public static String suggestedFileName(String prefix, Format format) {
        String rawPrefix = prefix == null ? "" : prefix;
        if (format == Format.HWT || format == Format.HNT) {
            String clean = rawPrefix.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("^_+|_+$", "");
            if (clean.isEmpty()) clean = "toast";
            return clean + "_custom." + format.suffix;
        }
        String suffixTag = format == Format.ITZ ? "-320."
                : format == Format.ITZ_COMPAT ? "-192."
                : format.magisk() ? "-magisk."
                : "-custom.";
        return rawPrefix + suffixTag + format.suffix;
    }

    private static String normalizeEditorVersion(String raw) {
        if (raw == null) return DEFAULT_COLOR_EDITOR_VERSION;
        String trimmed = raw.trim();
        return EDITOR_VERSION.matcher(trimmed).matches() ? trimmed : DEFAULT_COLOR_EDITOR_VERSION;
    }

    private static String metadata(Format f, String name, String asciiTitle, String author,
                                   String version, String colorEditorVersion) {
        return metadata(f, name, asciiTitle, author, version, colorEditorVersion, false);
    }

    private static String metadata(Format f, String name, String asciiTitle, String author,
                                   String version, String colorEditorVersion, boolean fullTheme) {
        String title = xml(name);
        String enTitle = xml(asciiTitle);
        String by = xml(author);
        String v = xml(version);
        long now = System.currentTimeMillis();
        String timeMs = Long.toString(now);
        String header = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";
        switch (f) {
            case ITZ_COMPAT:
            case ITZ: {
                long sec = now / 1000L;
                String id = Long.toString(100_000_000L + Math.abs(sec % 899_999_999L));
                return header + "<theme>\n"
                        + "  <id>" + id + "</id>\n"
                        + "  <id3>" + id + "</id3>\n"
                        + "  <uid>" + id + "</uid>\n"
                        + "  <edition>7</edition>\n"
                        + "  <version>" + v + "</version>\n"
                        + "  <titles>\n"
                        + "    <title locale=\"zh_CN\">" + title + "</title>\n"
                        + "    <title locale=\"en_US\">" + enTitle + "</title>\n"
                        + "  </titles>\n"
                        + "  <authors>\n"
                        + "    <author locale=\"zh_CN\">" + by + "</author>\n"
                        + "    <author locale=\"en_US\">" + by + "</author>\n"
                        + "  </authors>\n"
                        + "  <designers>\n"
                        + "    <designer locale=\"zh_CN\">" + by + "</designer>\n"
                        + "    <designer locale=\"en_US\">" + by + "</designer>\n"
                        + "  </designers>\n"
                        + "  <descriptions>\n"
                        + "    <description locale=\"zh_CN\">" + title + "</description>\n"
                        + "    <description locale=\"en_US\">" + enTitle + "</description>\n"
                        + "  </descriptions>\n"
                        + "  <tool locale=\"zh_CN\">03</tool>\n"
                        + "  <toolversion>03v4.0.0</toolversion>\n"
                        + "  <time>" + timeMs + "</time>\n"
                        + "</theme>\n";
            }
            case MTZ:
                return header + "<theme>\n"
                        + "  <version>" + v + "</version>\n"
                        + "  <uiVersion>15</uiVersion>\n"
                        + "  <miuiAdapterVersion>3.0</miuiAdapterVersion>\n"
                        + "  <author>" + by + "</author>\n"
                        + "  <designer>" + by + "</designer>\n"
                        + "  <title>" + title + "</title>\n"
                        + "  <description>" + title + "</description>\n"
                        + "  <titles>\n"
                        + "    <title locale=\"zh_CN\">" + title + "</title>\n"
                        + "    <title locale=\"en_US\">" + enTitle + "</title>\n"
                        + "  </titles>\n"
                        + "  <authors>\n"
                        + "    <author locale=\"zh_CN\">" + by + "</author>\n"
                        + "    <author locale=\"en_US\">" + by + "</author>\n"
                        + "  </authors>\n"
                        + "  <designers>\n"
                        + "    <designer locale=\"zh_CN\">" + by + "</designer>\n"
                        + "    <designer locale=\"en_US\">" + by + "</designer>\n"
                        + "  </designers>\n"
                        + "  <descriptions>\n"
                        + "    <description locale=\"zh_CN\">" + title + "</description>\n"
                        + "    <description locale=\"en_US\">" + enTitle + "</description>\n"
                        + "  </descriptions>\n"
                        + "</theme>\n";
            case HWT:
                return header + "<HwTheme>\n"
                        + "  <title>" + enTitle + "</title>\n"
                        + "  <title-cn>" + title + "</title-cn>\n"
                        + "  <author>" + by + "</author>\n"
                        + "  <designer>" + by + "</designer>\n"
                        + "  <version>" + ENGINE_VERSION + "</version>\n"
                        + "  <font>Default</font>\n"
                        + "  <font-cn>默认</font-cn>\n"
                        + "  <briefinfo>" + title + "</briefinfo>\n"
                        + "  <briefInfo>" + title + "</briefInfo>\n"
                        + "</HwTheme>\n";
            case HNT: {
                String extraJson = "{\"extraContentFlag\":\"0\","
                        + "\"zh\":{\"title\":" + jsonString(name) + ",\"briefInfo\":" + jsonString(name) + "},"
                        + "\"en\":{\"title\":" + jsonString(asciiTitle) + ",\"briefInfo\":" + jsonString(asciiTitle) + "}}";
                return header + "<HnTheme>\n"
                        + "  <title>" + title + "</title>\n"
                        + "  <designer>" + by + "</designer>\n"
                        + "  <version>" + ENGINE_VERSION + "</version>\n"
                        + "  <briefInfo>" + title + "</briefInfo>\n"
                        + "  <extra>" + xml(extraJson) + "</extra>\n"
                        + "</HnTheme>\n";
            }
            case COLOR: {
                String uuid = UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
                SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT);
                String modified = df.format(new Date(now));
                StringBuilder pkgs = new StringBuilder();
                if (fullTheme) {
                    for (String mod : ThemeFullPack.COLOR_PACKAGES) {
                        pkgs.append("    <package name=\"").append(mod).append("\" version=\"001\"/>\n");
                    }
                } else {
                    pkgs.append("    <package name=\"icons\" version=\"001\"/>\n");
                    pkgs.append("    <package name=\"wallpaper\" version=\"001\"/>\n");
                }
                return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                        + "<OplusSmartPhoneThemeInfo>\n"
                        + "  <Author>" + by + "</Author>\n"
                        + "  <Summary>" + title + "</Summary>\n"
                        + "  <Description>" + title + "</Description>\n"
                        + "  <EditorVersion>" + xml(normalizeEditorVersion(colorEditorVersion)) + "</EditorVersion>\n"
                        + "  <LastModifyTime>" + modified + "</LastModifyTime>\n"
                        + "  <IsGlobalTheme>" + (fullTheme ? "1" : "0") + "</IsGlobalTheme>\n"
                        + "  <UUID>" + uuid + "</UUID>\n"
                        + "  <PackageName>" + uuid + "</PackageName>\n"
                        + "  <StandardVersion>1</StandardVersion>\n"
                        + "  <VersionName>" + v + "</VersionName>\n"
                        + "  <VersionCode>1</VersionCode>\n"
                        + "  <disableLockPictorial>1</disableLockPictorial>\n"
                        + "  <enableLauncherApplyEffect>1</enableLauncherApplyEffect>\n"
                        + "  <packageInfo>\n"
                        + pkgs
                        + "  </packageInfo>\n"
                        + "  <resolutionInfo>\n"
                        + "    <resolution>2400*1080</resolution>\n"
                        + "    <resolution>1920*1080</resolution>\n"
                        + "  </resolutionInfo>\n"
                        + "</OplusSmartPhoneThemeInfo>\n";
            }
            default:
                throw new IllegalArgumentException();
        }
    }

    private static byte[] renderPreview(Renderer r, int offset, int cols, int rows,
                                        int w, int h, boolean png) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(png ? 262144 : 65536);
        r.preview(offset, cols, rows, w, h, png, out);
        return out.toByteArray();
    }

    private static byte[] renderWallpaper(Renderer r, int w, int h, boolean lock, boolean png) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(65536);
        r.wallpaper(w, h, lock, png, out);
        return out.toByteArray();
    }

    private static File tempZip(File tempDir, String tag) throws IOException {
        return tempDir == null
                ? File.createTempFile("toast-" + tag + "-", ".zip")
                : File.createTempFile("toast-" + tag + "-", ".zip", tempDir);
    }

    private static boolean flushIconBatch(ThemeZip z, Format format,
                                          List<Map.Entry<String, String>> pending,
                                          List<String> batchKeys, Renderer renderer,
                                          ByteArrayOutputStream buffer, StringBuilder index,
                                          Map<String, String> colorKeyToFile,
                                          long iconByteCap, BooleanSupplier cancelled,
                                          int[] counters) throws IOException {
        if (pending.isEmpty()) return false;
        if (!batchKeys.isEmpty()) {
            renderer.prepareBatch(batchKeys);
        }
        boolean hitByteLimit = false;
        for (Map.Entry<String, String> item : pending) {
            if (cancelled != null && cancelled.getAsBoolean()) {
                throw new InterruptedIOException("已取消导出");
            }
            if (hitByteLimit) {
                counters[2]++;
                continue;
            }
            String itemName = item.getKey();
            String drawableKey = item.getValue();
            if (format == Format.COLOR) {
                String sharedFile = colorKeyToFile.get(drawableKey);
                if (sharedFile != null) {
                    index.append("  <icon name=\"").append(sharedFile).append("\" package=\"").append(itemName).append("\"/>\n");
                    counters[0]++;
                    continue;
                }
            }
            String file = format == Format.COLOR ? "icon_" + (colorKeyToFile.size() + 1) + ".png" : itemName + ".png";
            String path = format.prefix + file;
            buffer.reset();
            renderer.icon(drawableKey, buffer);
            byte[] png = buffer.toByteArray();
            long projected = z.size() + png.length + 128L + path.getBytes(StandardCharsets.UTF_8).length * 2L;
            if (iconByteCap != Long.MAX_VALUE && projected > iconByteCap) {
                hitByteLimit = true;
                counters[2]++;
                continue;
            }
            if (!z.putBytes(path, png, false)) {
                hitByteLimit = true;
                counters[2]++;
                continue;
            }
            if (format == Format.COLOR) {
                colorKeyToFile.put(drawableKey, file);
                index.append("  <icon name=\"").append(file).append("\" package=\"").append(itemName).append("\"/>\n");
            }
            counters[0]++;
        }
        pending.clear();
        batchKeys.clear();
        return hitByteLimit;
    }

    private static int[] writeIcons(ThemeZip z, Format format, Map<String, String> icons,
                                    Renderer renderer, long maxArchiveBytes,
                                    BooleanSupplier cancelled, boolean useDynamicIcon) throws IOException {
        int maxIcons = format.maxIcons();
        long xmlReserve = format == Format.COLOR
                ? Math.min(2L * MIB, 65536L + icons.size() * 128L)
                : format == Format.MTZ ? 4096L : 0L;
        long iconByteCap = maxArchiveBytes == Long.MAX_VALUE
                ? Long.MAX_VALUE
                : Math.max(0L, maxArchiveBytes - xmlReserve);
        Set<String> seenLower = new HashSet<>();
        Map<String, String> colorKeyToFile = format == Format.COLOR ? new HashMap<>() : null;
        StringBuilder index = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<iconinfo>\n");
        ByteArrayOutputStream buffer = new ByteArrayOutputStream(32768);
        int[] counters = new int[3]; // written, caseSkipped, limitSkipped
        boolean hitLimit = false;
        List<Map.Entry<String, String>> pending = new ArrayList<>(12);
        List<String> batchKeys = new ArrayList<>(12);
        for (Map.Entry<String, String> entry : icons.entrySet()) {
            if (cancelled != null && cancelled.getAsBoolean()) {
                throw new InterruptedIOException("已取消导出");
            }
            String name = entry.getKey();
            if (!VALID_NAME.matcher(name).matches()) {
                throw new IOException("无法使用此包名导出主题");
            }
            if (hitLimit || counters[0] + pending.size() >= maxIcons) {
                hitLimit = true;
                counters[2]++;
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (!seenLower.add(lower)) {
                counters[1]++;
                continue;
            }
            pending.add(entry);
            if (colorKeyToFile == null || !colorKeyToFile.containsKey(entry.getValue())) {
                batchKeys.add(entry.getValue());
            }
            if (pending.size() >= 12) {
                hitLimit = flushIconBatch(z, format, pending, batchKeys, renderer, buffer, index,
                        colorKeyToFile, iconByteCap, cancelled, counters);
            }
        }
        if (!pending.isEmpty()) {
            if (hitLimit && counters[0] >= maxIcons) {
                counters[2] += pending.size();
                pending.clear();
                batchKeys.clear();
            } else {
                flushIconBatch(z, format, pending, batchKeys, renderer, buffer, index,
                        colorKeyToFile, iconByteCap, cancelled, counters);
            }
        }
        if (format == Format.COLOR) {
            requirePutBytes(z, "allApps.xml", index.append("</iconinfo>\n").toString().getBytes(StandardCharsets.UTF_8), true);
        } else if (format == Format.MTZ || format == Format.MAGISK) {
            requirePutBytes(z, "transform_config.xml",
                    ThemeDynamicIcons.transformConfig(useDynamicIcon).getBytes(StandardCharsets.UTF_8), true);
        }
        return counters;
    }

    private static void requirePutBytes(ThemeZip z, String path, byte[] data, boolean compress) throws IOException {
        if (!z.putBytes(path, data, compress)) {
            throw new IOException("主题包容量已达厂商上限，无法写入核心配置文件：" + path);
        }
    }

    public static void write(OutputStream destination, Format format, String name, String author,
                             String version, Map<String, String> icons, Renderer renderer) throws IOException {
        write(destination, format, name, defaultAscii(name, version), author, version,
                DEFAULT_COLOR_EDITOR_VERSION, icons, renderer, null);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, Map<String, String> icons,
                               Renderer renderer, File tempDir) throws IOException {
        return write(destination, format, name, asciiTitle, author, version,
                DEFAULT_COLOR_EDITOR_VERSION, icons, renderer, tempDir);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, String colorEditorVersion, Map<String, String> icons,
                               Renderer renderer, File tempDir) throws IOException {
        return write(destination, format, name, asciiTitle, author, version,
                colorEditorVersion, icons, renderer, tempDir, null);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, String colorEditorVersion, Map<String, String> icons,
                               Renderer renderer, File tempDir, BooleanSupplier cancelled) throws IOException {
        return write(destination, format, name, asciiTitle, author, version,
                colorEditorVersion, icons, renderer, tempDir, cancelled, true);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, String colorEditorVersion, Map<String, String> icons,
                               Renderer renderer, File tempDir, BooleanSupplier cancelled,
                               boolean includeDynamicIcons) throws IOException {
        return write(destination, format, name, asciiTitle, author, version,
                colorEditorVersion, icons, renderer, tempDir, cancelled, includeDynamicIcons, false);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, String colorEditorVersion, Map<String, String> icons,
                               Renderer renderer, File tempDir, BooleanSupplier cancelled,
                               boolean includeDynamicIcons, boolean fullTheme) throws IOException {
        return write(destination, format, name, asciiTitle, author, version,
                colorEditorVersion, icons, renderer, tempDir, cancelled, includeDynamicIcons, fullTheme, false);
    }

    public static Result write(OutputStream destination, Format format, String name, String asciiTitle,
                               String author, String version, String colorEditorVersion, Map<String, String> icons,
                               Renderer renderer, File tempDir, BooleanSupplier cancelled,
                               boolean includeDynamicIcons, boolean fullTheme,
                               boolean legacySw360NpTc) throws IOException {
        if (icons.isEmpty()) {
            throw new IOException("没有可导出的图标，请手选图标或切换到完整图库");
        }
        String safeAscii = (asciiTitle == null || asciiTitle.trim().isEmpty())
                ? defaultAscii(name, version) : asciiTitle.trim();
        boolean useFullTheme = fullTheme && !format.magisk() && format != Format.ZIP
                && renderer.hasFullThemeAsset(ThemeFullPack.META_PATH);
        int fullModules = 0;
        File iconsTmp = null;
        File wallTmp = null;
        ThemeZip outer = new ThemeZip(destination);
        outer.setCancelled(cancelled);
        try {
            outer.setLimits(Integer.MAX_VALUE, format.maxBytes());
            if (useFullTheme) {
                FullThemeMeta meta = FullThemeMeta.parse(renderer.readFullThemeMeta());
                if (format == Format.COLOR) {
                    requirePutBytes(outer, "themeInfo.xml",
                            metadata(format, name, safeAscii, author, version, colorEditorVersion, true).getBytes(StandardCharsets.UTF_8), true);
                } else {
                    requirePutBytes(outer, "description.xml",
                            metadata(format, name, safeAscii, author, version, colorEditorVersion, true).getBytes(StandardCharsets.UTF_8), true);
                }
                fullModules = ThemeFullPack.writeFullShell(
                        outer, format, meta, renderer, includeDynamicIcons, tempDir, cancelled, legacySw360NpTc);
            } else if (format == Format.HWT || format == Format.HNT) {
                byte[] lockWall = renderWallpaper(renderer, 1080, 2160, true, false);
                requirePutBytes(outer, "wallpaper/home_wallpaper_0.jpg", renderWallpaper(renderer, 2160, 2160, false, false), false);
                requirePutBytes(outer, "wallpaper/unlock_wallpaper_0.jpg", lockWall, false);
                requirePutBytes(outer, "unlock/theme.xml",
                        (format == Format.HNT ? HONOR_UNLOCK : HUAWEI_UNLOCK).getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "preview/cover.jpg", renderPreview(renderer, 0, 3, 5, 1080, 1920, false), false);
                requirePutBytes(outer, "preview/icon_small.jpg",
                        renderPreview(renderer, 0, 3, 2, 510, format == Format.HWT ? 340 : 345, false), false);
                requirePutBytes(outer, "preview/icon_small_1.jpg", renderPreview(renderer, 0, 2, 2, 640, 640, false), false);
                requirePutBytes(outer, "preview/preview_icons_0.jpg", renderPreview(renderer, 0, 4, 8, 1080, 2160, false), false);
                requirePutBytes(outer, "preview/preview_icons_1.jpg", renderPreview(renderer, 32, 4, 8, 1080, 2160, false), false);
                requirePutBytes(outer, "preview/preview_unlock_0.jpg", lockWall, false);
                requirePutBytes(outer, "preview/preview_widget_0.jpg", renderPreview(renderer, 0, 4, 6, 1080, 2160, false), false);
                requirePutBytes(outer, "preview/preview_widget_1.jpg", renderPreview(renderer, 24, 4, 6, 1080, 2160, false), false);
                requirePutBytes(outer, "preview/preview_land_icons_0.jpg", renderPreview(renderer, 0, 6, 4, 2560, 1600, false), false);
                requirePutBytes(outer, "preview/preview_land_unlock_0.jpg", renderWallpaper(renderer, 2560, 1600, true, false), false);
                requirePutBytes(outer, "preview/preview_land_widget_0.jpg", renderPreview(renderer, 24, 6, 4, 2560, 1600, false), false);
                requirePutBytes(outer, "description.xml",
                        metadata(format, name, safeAscii, author, version, colorEditorVersion).getBytes(StandardCharsets.UTF_8), true);
            } else if (format == Format.COLOR) {
                requirePutBytes(outer, "themeInfo.xml",
                        metadata(format, name, safeAscii, author, version, colorEditorVersion).getBytes(StandardCharsets.UTF_8), true);
                wallTmp = tempZip(tempDir, "wall");
                CRC32 wallCrc = new CRC32();
                CheckedOutputStream wallChecked = new CheckedOutputStream(
                        new BufferedOutputStream(new FileOutputStream(wallTmp), 65536), wallCrc);
                ThemeZip wz = new ThemeZip(wallChecked);
                wz.setCancelled(cancelled);
                try {
                    requirePutBytes(wz, "res/drawable-xxhdpi/oppo_default_wallpaper.jpg",
                            renderWallpaper(renderer, 1080, 2400, false, false), false);
                    requirePutBytes(wz, "res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg",
                            renderWallpaper(renderer, 1080, 2400, true, false), false);
                    wz.finish();
                } catch (Throwable t) {
                    wz.abort();
                    throw t;
                } finally {
                    wz.close();
                }
                if (!outer.putFileWithCrc("wallpaper", wallTmp, wallCrc.getValue(), wallTmp.length(), false)) {
                    throw new IOException("主题包容量已达厂商上限，无法写入核心文件：wallpaper");
                }
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/preview_lock.png",
                        renderWallpaper(renderer, 1080, 2400, true, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/preview_menu.png",
                        renderPreview(renderer, 0, 4, 8, 1080, 2400, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/preview_third.png",
                        renderPreview(renderer, 32, 4, 8, 1080, 2400, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/thumbnail.png",
                        renderPreview(renderer, 0, 3, 4, 540, 720, true), false);
            } else if (format == Format.MTZ) {
                byte[] lockWall = renderWallpaper(renderer, 1080, 2400, true, false);
                byte[] preview0 = renderPreview(renderer, 0, 4, 8, 1080, 2400, false);
                requirePutBytes(outer, "description.xml",
                        metadata(format, name, safeAscii, author, version, colorEditorVersion).getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "wallpaper/default_wallpaper.jpg",
                        renderWallpaper(renderer, 1080, 2400, false, false), false);
                requirePutBytes(outer, "wallpaper/default_lock_wallpaper.jpg", lockWall, false);
                requirePutBytes(outer, "preview/preview_icons_0.jpg", preview0, false);
                requirePutBytes(outer, "preview/preview_launcher_0.jpg", preview0, false);
                requirePutBytes(outer, "preview/en_US_icons_0.jpg", preview0, false);
                requirePutBytes(outer, "preview/en_US_launcher_0.jpg", preview0, false);
                requirePutBytes(outer, "preview/preview_lockscreen_0.jpg", lockWall, false);
                requirePutBytes(outer, "com.miui.home", EMPTY_ZIP, false);
            } else if (format.vivo()) {
                byte[] lockWall = renderWallpaper(renderer, 1080, 2376, true, false);
                requirePutBytes(outer, "description.xml",
                        metadata(format, name, safeAscii, author, version, colorEditorVersion).getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "wallpaper/default_wallpaper.jpg",
                        renderWallpaper(renderer, 1080, 2376, false, false), false);
                requirePutBytes(outer, "wallpaper/default_lock_wallpaper.jpg", lockWall, false);
                requirePutBytes(outer, "launcher/iconsize.xml",
                        VIVO_ICONSIZE.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "launcher/xxxhdpi/iconsize.xml",
                        VIVO_ICONSIZE_XXXHDPI.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "preview/preview_launcher_0.jpg",
                        renderPreview(renderer, 0, 4, 8, 1080, 2376, false), false);
                requirePutBytes(outer, "preview/preview_lockscreen_0.jpg", lockWall, false);
                byte[] fullPng = renderPreview(renderer, 0, 4, 8, 1080, 2376, true);
                requirePutBytes(outer, "preview/preview_launcher_1.png", fullPng, false);
                requirePutBytes(outer, "thumb/thumb_0.png", fullPng, false);
                requirePutBytes(outer, "thumbnail.png", renderPreview(renderer, 0, 3, 4, 540, 720, true), false);
            } else if (format.magisk()) {
                requirePutBytes(outer, "META-INF/com/google/android/updater-script",
                        MAGISK_UPDATER_SCRIPT.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "META-INF/com/google/android/update-binary",
                        MAGISK_UPDATE_BINARY.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "module.prop",
                        moduleProp(name, safeAscii, author, version).getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "customize.sh",
                        MAGISK_CUSTOMIZE.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "post-fs-data.sh",
                        MAGISK_POST_FS_DATA.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "service.sh",
                        MAGISK_SERVICE.getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "uninstall.sh",
                        MAGISK_UNINSTALL.getBytes(StandardCharsets.UTF_8), true);
            }

            Map<String, String> effectiveIcons = expandAliases(format, icons);
            int[] stats;
            int dynamicWritten = 0;
            if (format.nested()) {
                boolean launcherWritten = false;
                if (!useFullTheme && includeDynamicIcons && (format == Format.HWT || format == Format.HNT)) {
                    launcherWritten = ThemeDynamicIcons.writeOuterLauncherModule(outer, format, renderer, tempDir, cancelled);
                }
                long remaining = format.maxBytes() == Long.MAX_VALUE
                        ? Long.MAX_VALUE
                        : Math.max(0L, format.maxBytes() - outer.size() - 4096L);
                iconsTmp = tempZip(tempDir, "icons");
                CRC32 iconsCrc = new CRC32();
                CheckedOutputStream iconsChecked = new CheckedOutputStream(
                        new BufferedOutputStream(new FileOutputStream(iconsTmp), 65536), iconsCrc);
                ThemeZip inner = new ThemeZip(iconsChecked);
                inner.setCancelled(cancelled);
                boolean needDeferredLauncher = false;
                try {
                    inner.setLimits(Integer.MAX_VALUE, remaining);
                    if (includeDynamicIcons) {
                        ThemeDynamicIcons.Outcome outcome =
                                ThemeDynamicIcons.writeInnerDynamic(inner, format, renderer, cancelled);
                        dynamicWritten = outcome.groupsWritten;
                        needDeferredLauncher = outcome.needsHuaweiHonorLauncher;
                    }
                    stats = writeIcons(inner, format, effectiveIcons, renderer, remaining, cancelled, dynamicWritten > 0);
                    if (stats[0] == 0) {
                        throw new IOException("没有可导出的图标，请手选图标或切换到仅本机应用");
                    }
                    inner.finish();
                } catch (Throwable t) {
                    inner.abort();
                    throw t;
                } finally {
                    inner.close();
                }
                if (!useFullTheme && includeDynamicIcons && needDeferredLauncher && !launcherWritten
                        && (format == Format.HWT || format == Format.HNT)) {
                    ThemeDynamicIcons.writeOuterLauncherModule(outer, format, renderer, tempDir, cancelled);
                }
                if (!outer.putFileWithCrc("icons", iconsTmp, iconsCrc.getValue(), iconsTmp.length(), false)) {
                    throw new IOException("导出主题包超过厂商单包容量上限，请选择「仅本机应用」重试");
                }
            } else {
                if (includeDynamicIcons && format.vivo()) {
                    dynamicWritten = ThemeDynamicIcons.writeVivoDynamic(outer, format, renderer, cancelled);
                }
                stats = writeIcons(outer, format, effectiveIcons, renderer, format.maxBytes(), cancelled, false);
                if (stats[0] == 0) {
                    throw new IOException("没有可导出的图标，请手选图标或切换到仅本机应用");
                }
            }
            outer.finish();
            return new Result(stats[0], stats[1], stats[2], outer.size(), dynamicWritten, fullModules);
        } catch (Throwable t) {
            outer.abort();
            throw t;
        } finally {
            if (iconsTmp != null) iconsTmp.delete();
            if (wallTmp != null) wallTmp.delete();
            outer.close();
        }
    }
}
