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
    private static final long MIB = 1024L * 1024L;
    public static final String DEFAULT_COLOR_EDITOR_VERSION = "16000";
    private static final Pattern VALID_NAME = Pattern.compile("[a-zA-Z0-9_$]+(\\.[a-zA-Z0-9_$]+)*");
    private static final Pattern EDITOR_VERSION = Pattern.compile("[0-9]{4,6}");
    private static final String ENGINE_VERSION = "12.0.0";
    private static final byte[] EMPTY_ZIP = new byte[]{
            0x50, 0x4B, 0x05, 0x06,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00, 0x00, 0x00,
            0x00, 0x00
    };
    private static final String[][] HYPEROS_ALIASES = new String[][]{
            {"com.android.contacts.activities.TwelveKeyDialer", "com.android.contacts.TwelveKeyDialer"},
            {"com.android.contacts.activities.TwelveKeyDialer", "com.android.phone"},
            {"com.android.contacts.activities.TwelveKeyDialer", "com.android.providers.contacts.CallLogProvider"},
            {"com.android.contacts", "com.android.providers.contacts"},
            {"com.miui.weather2", "com.miui.weather"},
            {"com.miui.gallery", "com.android.gallery"},
            {"com.android.gallery3d", "com.cooliris.media"},
            {"com.xiaomi.market", "com.miui.supermarket"},
            {"com.wali.miui.networkassistant", "com.android.monitor"},
            {"com.xiaomi.scanner", "com.miui.barcodescanner"},
            {"com.miui.calculator", "com.android.calculator2"},
            {"com.xiaomi.misettings", "com.android.settings"},
            {"com.miui.themestore", "com.android.thememanager"},
            {"com.android.thememanager", "com.miui.themestore"},
            {"com.miui.securitymanager", "com.miui.securitycenter"},
            {"com.android.browser", "com.mi.globalbrowser"},
            {"com.android.providers.downloads.ui", "com.android.providers.downloads"},
            {"com.android.calendar", "com.android.providers.calendar"},
            {"com.miui.fm", "com.miui.fmradio"},
            {"com.miui.findmy", "com.xiaomi.finddevice"},
            {"com.miui.findmy", "com.xiaomi.xmsf.FindDevice"},
            {"com.miui.cloudservice", "com.miui.micloudsync"},
            {"com.miui.cloudservice", "com.xiaomi.xmsf.account.ui.MiCloudSettingsActivity"},
            {"com.miui.password", "com.miui.passwords"}
    };
    private static final String[][] HUAWEI_HONOR_ALIASES = new String[][]{
            {"com.android.contacts", "com.huawei.contacts"},
            {"com.android.contacts", "com.hihonor.contacts"},
            {"com.huawei.contacts", "com.hihonor.contacts"},
            {"com.huawei.browser", "com.honor.browser"},
            {"com.honor.browser", "com.hihonor.android.browser"},
            {"com.honor.browser", "com.hihonor.baidu.browser"},
            {"com.huawei.browser", "com.hihonor.android.browser"},
            {"com.huawei.browser", "com.hihonor.baidu.browser"},
            {"com.hihonor.android.totemweather", "com.hihonor.android.totemweatherapp"},
            {"com.huawei.android.totemweather", "com.hihonor.android.totemweatherapp"},
            {"com.huawei.himovie", "com.hihonor.video"},
            {"com.huawei.himovie", "com.huawei.himovie.overseas"},
            {"com.huawei.music", "com.hihonor.music"},
            {"com.huawei.gamebox", "com.huawei.gamecenter"},
            {"com.huawei.hwireader", "com.huawei.hwread.dz"},
            {"com.huawei.hwireader", "com.huawei.hwread.al"},
            {"com.huawei.hwireader", "com.huawei.hwread.dznew"},
            {"com.huawei.hwireader", "com.hihonor.dz.reader"},
            {"com.huawei.hwsearch", "com.huawei.search"},
            {"com.huawei.hwsearch", "com.hihonor.search"},
            {"com.huawei.mirror", "com.android.hwmirror"},
            {"com.hihonor.mirror", "com.android.hwmirror"},
            {"com.huawei.android.findmyphone", "com.hihonor.findmydevice"},
            {"com.huawei.hiskytone", "com.hihonor.redteamobile.roaming"},
            {"com.huawei.fans", "com.honor.club"},
            {"com.huawei.ar.measure", "com.hihonor.ar.measure"}
    };
    private static final String[][] VIVO_ALIASES = new String[][]{
            {"com.android.bbkcalculator", "com.bbk.calculator"},
            {"com.vivo.calculator", "com.bbk.calculator"},
            {"com.android.notes", "com.vivo.notes"},
            {"com.android.VideoPlayer", "com.vivo.video"},
            {"com.vivo.space", "com.vivo.tips"}
    };
    private static final String[][] COLOROS_ALIASES = new String[][]{
            {"com.heytap.themestore", "com.nearme.themespace"},
            {"com.heytap.market", "com.oppo.market"},
            {"com.coloros.weather2", "com.coloros.weather"},
            {"com.coloros.weather2", "com.oneplus.weather"},
            {"com.heytap.yoli", "com.coloros.video"},
            {"com.coloros.soundrecorder", "com.oneplus.soundrecorder"},
            {"com.oplus.games", "com.coloros.gamespace"},
            {"com.oplus.games", "com.oplus.gamespace"},
            {"com.oplus.games", "com.oneplus.gamespace"},
            {"com.oplus.games", "com.coloros.gamespaceui"},
            {"com.coloros.gamespace", "com.coloros.gamespaceui"},
            {"com.android.dialer", "com.android.phone"},
            {"com.android.contacts", "com.android.providers.contacts"},
            {"com.coloros.calendar", "com.android.providers.calendar"}
    };

    private static final class SystemFallback {
        final String target;
        final String drawableId;
        final boolean alwaysEmit;

        SystemFallback(String target, String drawableId, boolean alwaysEmit) {
            this.target = target;
            this.drawableId = drawableId;
            this.alwaysEmit = alwaysEmit;
        }
    }

    private static final SystemFallback[] HYPEROS_FALLBACKS = new SystemFallback[]{
            new SystemFallback("status_bar_toggle_lock", "icon8ac90cfc", true),
            new SystemFallback("status_bar_toggle_lock_on", "icon8ac90cfc", true),
            new SystemFallback("com.android.thememanager", "icon9f79cdd9", false),
            new SystemFallback("com.miui.themestore", "icon9f79cdd9", false),
            new SystemFallback("com.miui.calculator", "icon3c302a2d", false),
            new SystemFallback("com.miui.calculator.go", "icon3c302a2d", false),
            new SystemFallback("com.miui.video", "iconb516c70f", false),
            new SystemFallback("com.miui.videoplayer", "iconb516c70f", false),
            new SystemFallback("com.mi.android.globalFileexplorer", "icon4bd10688", false),
            new SystemFallback("com.android.quicksearchbox", "iconf42174db", false),
            new SystemFallback("com.miui.voiceassist", "toast_mail_2d7da5df00", false),
            new SystemFallback("com.miui.cloudservice", "icon891a20f7", false),
            new SystemFallback("com.xiaomi.gamecenter", "iconfe909574", false)
    };
    private static final SystemFallback[] HUAWEI_HONOR_FALLBACKS = new SystemFallback[]{
            new SystemFallback("com.hihonor.email", "iconbd864817", false),
            new SystemFallback("com.huawei.hinote", "icon10af872e", false),
            new SystemFallback("com.huawei.hwsearch", "iconf42174db", false),
            new SystemFallback("com.hihonor.search", "iconf42174db", false),
            new SystemFallback("com.hihonor.wallet", "icon8af3ce61", false),
            new SystemFallback("com.huawei.health", "icon9722ce79", false),
            new SystemFallback("com.huawei.gameassistant", "iconfe909574", false),
            new SystemFallback("com.huawei.hwireader", "icon51cde75c", false),
            new SystemFallback("com.hihonor.video", "iconb516c70f", false),
            new SystemFallback("com.hihonor.music", "iconeb4af34d", false),
            new SystemFallback("com.huawei.gamebox", "iconfe909574", false),
            new SystemFallback("com.hihonor.gamecenter", "iconfe909574", false),
            new SystemFallback("com.huawei.ar.measure", "icon9c1e1240", false),
            new SystemFallback("com.hihonor.ar.measure", "icon9c1e1240", false)
    };
    private static final SystemFallback[] VIVO_FALLBACKS = new SystemFallback[]{
            new SystemFallback("com.vivo.globalsearch", "iconf42174db", false),
            new SystemFallback("com.vivo.gamespace", "iconfe909574", false),
            new SystemFallback("com.bbk.calculator", "icon3c302a2d", false),
            new SystemFallback("com.vivo.video", "iconb516c70f", false)
    };
    private static final SystemFallback[] COLOROS_FALLBACKS = new SystemFallback[]{
            new SystemFallback("com.android.contacts", "icon051c2cc1", false),
            new SystemFallback("com.android.dialer", "icon55084832", false),
            new SystemFallback("com.android.mms", "icon7eaca9fc", false),
            new SystemFallback("com.android.browser", "iconb3978f8a", false),
            new SystemFallback("com.android.email", "iconbd864817", false),
            new SystemFallback("com.android.gallery3d", "icon1755db2a", false),
            new SystemFallback("com.coloros.soundrecorder", "iconf77dd4e4", false),
            new SystemFallback("com.heytap.smarthome", "icon2ac7d03b", false),
            new SystemFallback("com.coloros.gamespace", "iconfe909574", false),
            new SystemFallback("com.oplus.gamespace", "iconfe909574", false),
            new SystemFallback("com.oneplus.gamespace", "iconfe909574", false),
            new SystemFallback("com.heytap.quicksearchbox", "iconf42174db", false),
            new SystemFallback("com.nearme.themespace", "icon9f79cdd9", false),
            new SystemFallback("com.coloros.gamespaceui", "iconfe909574", false),
            new SystemFallback("com.coloros.findmyphone", "iconb9f239d6", false),
            new SystemFallback("com.oneplus.market", "toast_app_market", false)
    };
    private static final String MIUI_TRANSFORM_CONFIG =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<IconTransform>\n"
            + "  <Config name=\"SupportLayerIcon\" value=\"false\"/>\n"
            + "  <Config name=\"UseDynamicIcon\" value=\"false\"/>\n"
            + "  <Config name=\"ConfigIconMask\" value=\"M100 63.2218C100 73.8128 100 79.1083 98.1974 84.809C95.9321 91.0327 91.0295 95.9353 84.8058 98.2006C79.7827 99.7891 75.0686 99.9776 66.7731 100H50H33.2269C24.9314 99.9776 20.2173 99.7891 15.1942 98.2006C8.97051 95.9353 4.06795 91.0327 1.80256 84.809C0 79.1083 0 73.8128 0 63.2218V50V36.7782C0 26.1872 0 20.8917 1.80256 15.191C4.06795 8.96731 8.97051 4.06474 15.1942 1.79936C20.2173 0.210897 24.9314 0.0224359 33.2269 0H50H66.7731C75.0686 0.0224359 79.7827 0.210897 84.8058 1.79936C91.0295 4.06474 95.9321 8.96731 98.1974 15.191C100 20.8917 100 26.1872 100 36.7782V50V63.2218Z\"/>\n"
            + "</IconTransform>\n";
    private static final String HUAWEI_UNLOCK =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
            + "<HWTheme>\n"
            + "  <item style=\"magazine\"/>\n"
            + "  <item wallpaper=\"unlock_wallpaper_0.jpg\"/>\n"
            + "</HWTheme>\n";
    private static final String VIVO_ICONSIZE =
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<ICONSIZE>\n"
            + "  <width>52</width>\n"
            + "  <height>52</height>\n"
            + "  <leftoffset>0</leftoffset>\n"
            + "  <topoffset>0</topoffset>\n"
            + "  <foldericonwidth>46</foldericonwidth>\n"
            + "  <foldericonheight>46</foldericonheight>\n"
            + "  <folderpreviewcolumn>3</folderpreviewcolumn>\n"
            + "  <folderpreviewrow>3</folderpreviewrow>\n"
            + "  <folderpreviewpadding>0</folderpreviewpadding>\n"
            + "  <version>1</version>\n"
            + "  <folder_color>#80f7f7f7</folder_color>\n"
            + "</ICONSIZE>\n";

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
        public int canvas() { return (this == ITZ || this == MAGISK_VIVO) ? 320 : (this == MTZ || this == MAGISK) ? 256 : 192; }
        public int inset() { return (this == ITZ || this == MAGISK_VIVO) ? 34 : this == HNT ? 10 : 0; }
        public boolean supportsActivityNames() { return this == HWT || this == HNT || vivo() || this == MTZ || magisk(); }
        boolean nested() { return !vivo() && this != ZIP; }

        public long maxBytes() {
            switch (this) {
                case HNT: return 96L * MIB;
                case HWT: return 192L * MIB;
                case ITZ:
                case ITZ_COMPAT:
                case MTZ:
                case COLOR: return 240L * MIB;
                case ZIP:
                case MAGISK:
                case MAGISK_VIVO:
                default: return Long.MAX_VALUE;
            }
        }

        public int maxIcons() {
            if (vivo()) return 2000;
            if (this == ZIP) return Integer.MAX_VALUE;
            return 18000;
        }
    }

    public interface Renderer {
        void icon(String key, OutputStream out) throws IOException;
        void preview(int offset, int cols, int rows, int w, int h, boolean png, OutputStream out) throws IOException;
        default void wallpaper(int w, int h, boolean lock, boolean png, OutputStream out) throws IOException {
            preview(lock ? 1 : 0, 3, 6, w, h, png, out);
        }
        default void prepareBatch(List<String> keys) throws IOException {}
    }

    public static final class Result {
        public final int written;
        public final int caseSkipped;
        public final int limitSkipped;
        public final long bytes;

        Result(int written, int caseSkipped, int limitSkipped, long bytes) {
            this.written = written;
            this.caseSkipped = caseSkipped;
            this.limitSkipped = limitSkipped;
            this.bytes = bytes;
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
            + "unzip -oj \"$ZIPFILE\" module.prop post-fs-data.sh uninstall.sh -d \"$MODPATH\" >/dev/null 2>&1 || abort \"! 模块解压失败\"\n"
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
            + "if [ -n \"$MIUI_VER\" ] || [ -d /system/media/theme/default ] || [ -d /product/media/theme/default ]; then\n"
            + "  if [ -e /system/media ]; then\n"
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
            + "    REPLACE=\"/$MOUNT_MEDIA/theme/miui_mod_icons/dynamic\"\n"
            + "    ui_print \"- 检测到 MIUI / HyperOS（$REAL_MEDIA）\"\n"
            + "  else\n"
            + "    THEME_BASE=\"$MODPATH/payload/miui/theme\"\n"
            + "    printf '%s\\n' \"$REAL_MEDIA/theme\" > \"$MODPATH/.bind_target\"\n"
            + "    ui_print \"- 检测到 MIUI / HyperOS 独立分区（$REAL_MEDIA）\"\n"
            + "  fi\n"
            + "  mkdir -p \"$THEME_BASE/default\" \"$THEME_BASE/miui_mod_icons\"\n"
            + "  unzip -oj \"$ZIPFILE\" icons -d \"$THEME_BASE/default\" >/dev/null 2>&1 || abort \"! 写入 icons 失败\"\n"
            + "  unzip -oj \"$THEME_BASE/default/icons\" \"res/drawable-xxhdpi/*.png\" -d \"$THEME_BASE/miui_mod_icons\" >/dev/null 2>&1 || true\n"
            + "  write_empty_zip \"$THEME_BASE/default/dynamicicons\"\n"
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
            + "set_perm \"$MODPATH/uninstall.sh\" 0 0 0755\n"
            + "ui_print \"- 完成，重启设备生效\"\n";
    private static final String MAGISK_POST_FS_DATA =
            "#!/system/bin/sh\n"
            + "MODDIR=\"${0%/*}\"\n"
            + "\n"
            + "if [ -f \"$MODDIR/.bind_target\" ]; then\n"
            + "  TARGET=\"$(cat \"$MODDIR/.bind_target\" 2>/dev/null)\"\n"
            + "  SRC=\"$MODDIR/payload/miui/theme\"\n"
            + "  if [ -n \"$TARGET\" ] && [ -d \"$SRC\" ]; then\n"
            + "    [ -f \"$SRC/default/icons\" ] && [ -f \"$TARGET/default/icons\" ] && mount --bind \"$SRC/default/icons\" \"$TARGET/default/icons\" 2>/dev/null || true\n"
            + "    [ -f \"$SRC/default/dynamicicons\" ] && [ -f \"$TARGET/default/dynamicicons\" ] && mount --bind \"$SRC/default/dynamicicons\" \"$TARGET/default/dynamicicons\" 2>/dev/null || true\n"
            + "    [ -d \"$SRC/miui_mod_icons\" ] && [ -d \"$TARGET/miui_mod_icons\" ] && mount --bind \"$SRC/miui_mod_icons\" \"$TARGET/miui_mod_icons\" 2>/dev/null || true\n"
            + "  fi\n"
            + "fi\n"
            + "\n"
            + "if [ -f \"$MODDIR/.bind_dir\" ]; then\n"
            + "  TARGET=\"$(cat \"$MODDIR/.bind_dir\" 2>/dev/null)\"\n"
            + "  SRC=\"$MODDIR/payload/vivo_icons\"\n"
            + "  if [ -n \"$TARGET\" ] && [ -d \"$TARGET\" ] && [ -d \"$SRC\" ]; then\n"
            + "    mount --bind \"$SRC\" \"$TARGET\" 2>/dev/null || true\n"
            + "  fi\n"
            + "fi\n"
            + "\n"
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
        switch (format) {
            case MTZ:
            case MAGISK:
                return HYPEROS_ALIASES;
            case HWT:
            case HNT:
                return HUAWEI_HONOR_ALIASES;
            case ITZ:
            case ITZ_COMPAT:
            case MAGISK_VIVO:
                return VIVO_ALIASES;
            case COLOR:
                return COLOROS_ALIASES;
            default:
                return null;
        }
    }

    private static SystemFallback[] vendorFallbacks(Format format) {
        switch (format) {
            case MTZ:
            case MAGISK:
                return HYPEROS_FALLBACKS;
            case HWT:
            case HNT:
                return HUAWEI_HONOR_FALLBACKS;
            case ITZ:
            case ITZ_COMPAT:
            case MAGISK_VIVO:
                return VIVO_FALLBACKS;
            case COLOR:
                return COLOROS_FALLBACKS;
            default:
                return null;
        }
    }

    public static boolean isVendorSystemKey(Format format, String key) {
        if (key == null) return false;
        switch (format) {
            case MTZ:
            case MAGISK:
                return key.startsWith("com.miui.") || key.startsWith("com.xiaomi.")
                        || key.startsWith("com.mi.") || key.startsWith("com.wali.miui.")
                        || key.startsWith("status_bar_toggle_") || key.startsWith("com.android.");
            case HWT:
            case HNT:
                return key.startsWith("com.huawei.") || key.startsWith("com.hihonor.")
                        || key.startsWith("com.honor.") || key.equals("com.example.android.notepad")
                        || key.startsWith("com.android.");
            case ITZ:
            case ITZ_COMPAT:
            case MAGISK_VIVO:
                return key.startsWith("com.vivo.") || key.startsWith("com.bbk.")
                        || key.startsWith("com.iqoo.") || key.startsWith("com.android.");
            case COLOR:
                return key.startsWith("com.coloros.") || key.startsWith("com.oplus.")
                        || key.startsWith("com.oppo.") || key.startsWith("com.oneplus.")
                        || key.startsWith("com.heytap.") || key.startsWith("com.nearme.")
                        || key.startsWith("com.realme.") || key.startsWith("com.finshell.")
                        || key.startsWith("com.android.");
            default:
                return false;
        }
    }

    public static LinkedHashMap<String, String> supplementSystemSlots(
            Format format,
            Map<String, String> icons,
            Function<String, String> resolveAvailableDrawable,
            Set<String> installedPackages) {
        LinkedHashMap<String, String> out = new LinkedHashMap<>(icons);
        SystemFallback[] rules = vendorFallbacks(format);
        if (rules == null || resolveAvailableDrawable == null) {
            return out;
        }
        Set<String> existingLower = new HashSet<>();
        for (String key : out.keySet()) {
            existingLower.add(key.toLowerCase(Locale.ROOT));
        }
        for (SystemFallback rule : rules) {
            String lower = rule.target.toLowerCase(Locale.ROOT);
            if (existingLower.contains(lower)) {
                continue;
            }
            if (!rule.alwaysEmit && installedPackages != null && !installedPackages.contains(rule.target)) {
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
                        + "  <miuiAdapterVersion>3.2</miuiAdapterVersion>\n"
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
                return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
                        + "<OplusSmartPhoneThemeInfo>\n"
                        + "  <Author>" + by + "</Author>\n"
                        + "  <Summary>" + title + "</Summary>\n"
                        + "  <Description>" + title + "</Description>\n"
                        + "  <EditorVersion>" + xml(normalizeEditorVersion(colorEditorVersion)) + "</EditorVersion>\n"
                        + "  <LastModifyTime>" + modified + "</LastModifyTime>\n"
                        + "  <IsGlobalTheme>0</IsGlobalTheme>\n"
                        + "  <UUID>" + uuid + "</UUID>\n"
                        + "  <PackageName>" + uuid + "</PackageName>\n"
                        + "  <StandardVersion>1</StandardVersion>\n"
                        + "  <VersionName>" + v + "</VersionName>\n"
                        + "  <VersionCode>1</VersionCode>\n"
                        + "  <disableLockPictorial>1</disableLockPictorial>\n"
                        + "  <enableLauncherApplyEffect>1</enableLauncherApplyEffect>\n"
                        + "  <packageInfo>\n"
                        + "    <package name=\"icons\" version=\"001\"/>\n"
                        + "    <package name=\"wallpaper\" version=\"001\"/>\n"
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
                                          long iconByteCap, BooleanSupplier cancelled,
                                          int[] counters) throws IOException {
        if (pending.isEmpty()) return false;
        renderer.prepareBatch(batchKeys);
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
            String file = format == Format.COLOR ? "icon_" + (counters[0] + 1) + ".png" : itemName + ".png";
            String path = format.prefix + file;
            buffer.reset();
            renderer.icon(item.getValue(), buffer);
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
                                    BooleanSupplier cancelled) throws IOException {
        int maxIcons = format.maxIcons();
        long xmlReserve = format == Format.COLOR
                ? Math.min(2L * MIB, 65536L + icons.size() * 128L)
                : format == Format.MTZ ? 4096L : 0L;
        long iconByteCap = maxArchiveBytes == Long.MAX_VALUE
                ? Long.MAX_VALUE
                : Math.max(0L, maxArchiveBytes - xmlReserve);
        Set<String> seenLower = new HashSet<>();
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
            batchKeys.add(entry.getValue());
            if (pending.size() >= 12) {
                hitLimit = flushIconBatch(z, format, pending, batchKeys, renderer, buffer, index,
                        iconByteCap, cancelled, counters);
            }
        }
        if (!pending.isEmpty()) {
            if (hitLimit && counters[0] >= maxIcons) {
                counters[2] += pending.size();
                pending.clear();
                batchKeys.clear();
            } else {
                flushIconBatch(z, format, pending, batchKeys, renderer, buffer, index,
                        iconByteCap, cancelled, counters);
            }
        }
        if (format == Format.COLOR) {
            requirePutBytes(z, "allApps.xml", index.append("</iconinfo>\n").toString().getBytes(StandardCharsets.UTF_8), true);
        } else if (format == Format.MTZ || format.magisk()) {
            requirePutBytes(z, "transform_config.xml", MIUI_TRANSFORM_CONFIG.getBytes(StandardCharsets.UTF_8), true);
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
        if (icons.isEmpty()) {
            throw new IOException("没有可导出的图标，请手选图标或切换到完整图库");
        }
        String safeAscii = (asciiTitle == null || asciiTitle.trim().isEmpty())
                ? defaultAscii(name, version) : asciiTitle.trim();
        File iconsTmp = null;
        File wallTmp = null;
        ThemeZip outer = new ThemeZip(destination);
        outer.setCancelled(cancelled);
        try {
            outer.setLimits(Integer.MAX_VALUE, format.maxBytes());
            if (format == Format.HWT || format == Format.HNT) {
                byte[] lockWall = renderWallpaper(renderer, 1080, 2160, true, false);
                requirePutBytes(outer, "wallpaper/home_wallpaper_0.jpg", renderWallpaper(renderer, 2160, 2160, false, false), false);
                requirePutBytes(outer, "wallpaper/unlock_wallpaper_0.jpg", lockWall, false);
                requirePutBytes(outer, "unlock/theme.xml", HUAWEI_UNLOCK.getBytes(StandardCharsets.UTF_8), true);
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
                        renderWallpaper(renderer, 1080, 2160, true, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/preview_menu.png",
                        renderPreview(renderer, 0, 4, 8, 1080, 2160, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/preview_third.png",
                        renderPreview(renderer, 32, 4, 8, 1080, 2160, true), false);
                requirePutBytes(outer, "picture/res/drawable-xxhdpi/thumbnail.png",
                        renderPreview(renderer, 0, 3, 4, 540, 720, true), false);
            } else if (format == Format.MTZ) {
                byte[] lockWall = renderWallpaper(renderer, 1080, 2160, true, false);
                byte[] preview0 = renderPreview(renderer, 0, 4, 8, 1080, 2160, false);
                requirePutBytes(outer, "description.xml",
                        metadata(format, name, safeAscii, author, version, colorEditorVersion).getBytes(StandardCharsets.UTF_8), true);
                requirePutBytes(outer, "wallpaper/default_wallpaper.jpg",
                        renderWallpaper(renderer, 1080, 2160, false, false), false);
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
                requirePutBytes(outer, "uninstall.sh",
                        MAGISK_UNINSTALL.getBytes(StandardCharsets.UTF_8), true);
            }

            Map<String, String> effectiveIcons = expandAliases(format, icons);
            int[] stats;
            if (format.nested()) {
                long remaining = format.maxBytes() == Long.MAX_VALUE
                        ? Long.MAX_VALUE
                        : Math.max(0L, format.maxBytes() - outer.size() - 4096L);
                iconsTmp = tempZip(tempDir, "icons");
                CRC32 iconsCrc = new CRC32();
                CheckedOutputStream iconsChecked = new CheckedOutputStream(
                        new BufferedOutputStream(new FileOutputStream(iconsTmp), 65536), iconsCrc);
                ThemeZip inner = new ThemeZip(iconsChecked);
                inner.setCancelled(cancelled);
                try {
                    inner.setLimits(Integer.MAX_VALUE, remaining);
                    stats = writeIcons(inner, format, effectiveIcons, renderer, remaining, cancelled);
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
                if (!outer.putFileWithCrc("icons", iconsTmp, iconsCrc.getValue(), iconsTmp.length(), false)) {
                    throw new IOException("导出主题包超过厂商单包容量上限，请选择「仅本机应用」重试");
                }
            } else {
                stats = writeIcons(outer, format, effectiveIcons, renderer, format.maxBytes(), cancelled);
                if (stats[0] == 0) {
                    throw new IOException("没有可导出的图标，请手选图标或切换到仅本机应用");
                }
            }
            outer.finish();
            return new Result(stats[0], stats[1], stats[2], outer.size());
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
