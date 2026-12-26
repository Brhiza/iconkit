package iconkit;

/** Compiled mirror of design/theme-vendors.json (parity verified by tests/test_theme_parity.py). */
final class ThemeVendorRules {
    private static final long MIB = 1024L * 1024L;
    static final String ENGINE_VERSION = "12.0.0";
    static final String DEFAULT_COLOR_EDITOR_VERSION = "16000";

    static final class SystemFallback {
        final String target;
        final String drawableId;
        final boolean alwaysEmit;

        SystemFallback(String target, String drawableId, boolean alwaysEmit) {
            this.target = target;
            this.drawableId = drawableId;
            this.alwaysEmit = alwaysEmit;
        }
    }

    static final String[] HYPEROS_PREFIXES = new String[]{
        "com.miui.", "com.xiaomi.", "com.mi.", "com.wali.miui.", "status_bar_toggle_", "com.android."
    };
    static final String[] HYPEROS_EXACT = new String[0];
    static final String[][] HYPEROS_ALIASES = new String[][]{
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
        {"com.android.browser", "com.miui.browser"},
        {"com.android.providers.downloads.ui", "com.android.providers.downloads"},
        {"com.android.calendar", "com.android.providers.calendar"},
        {"com.miui.fm", "com.miui.fmradio"},
        {"com.miui.findmy", "com.xiaomi.finddevice"},
        {"com.miui.findmy", "com.xiaomi.xmsf.FindDevice"},
        {"com.miui.cloudservice", "com.miui.micloudsync"},
        {"com.miui.cloudservice", "com.xiaomi.xmsf.account.ui.MiCloudSettingsActivity"},
        {"com.miui.password", "com.miui.passwords"},
        {"com.miui.securitycenter", "com.miui.securitycenter.Main"},
        {"com.miui.miservice", "com.mi.misupport"},
        {"com.android.calendar", "com.xiaomi.calendar"},
        {"com.xiaomi.calendar", "com.android.calendar"},
    };
    static final SystemFallback[] HYPEROS_FALLBACKS = new SystemFallback[]{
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
        new SystemFallback("com.xiaomi.gamecenter", "iconfe909574", false),
        new SystemFallback("com.android.updater", "toast_mail_2b18067efe", false),
        new SystemFallback("com.mi.misupport", "icon8a44bb5f", false),
        new SystemFallback("com.miui.mishare.connectivity", "icon5fe0b167", false),
        new SystemFallback("com.xiaomi.mirror", "toast_moto_connect", false),
    };

    static final String[] HUAWEI_PREFIXES = new String[]{
        "com.huawei.", "com.android."
    };
    static final String[] HUAWEI_EXACT = new String[]{
        "com.example.android.notepad"
    };
    static final String[][] HUAWEI_ALIASES = new String[][]{
        {"com.android.contacts", "com.huawei.contacts"},
        {"com.huawei.himovie", "com.huawei.himovie.overseas"},
        {"com.huawei.gamebox", "com.huawei.gamecenter"},
        {"com.huawei.hwireader", "com.huawei.hwread.dz"},
        {"com.huawei.hwireader", "com.huawei.hwread.al"},
        {"com.huawei.hwireader", "com.huawei.hwread.dznew"},
        {"com.huawei.hwsearch", "com.huawei.search"},
        {"com.huawei.mirror", "com.android.hwmirror"},
        {"com.huawei.gamebox", "com.huawei.gamebox.global"},
    };
    static final SystemFallback[] HUAWEI_FALLBACKS = new SystemFallback[]{
        new SystemFallback("com.huawei.hinote", "icon10af872e", false),
        new SystemFallback("com.huawei.hwsearch", "iconf42174db", false),
        new SystemFallback("com.huawei.health", "icon9722ce79", false),
        new SystemFallback("com.huawei.gameassistant", "iconfe909574", false),
        new SystemFallback("com.huawei.hwireader", "icon51cde75c", false),
        new SystemFallback("com.huawei.gamebox", "iconfe909574", false),
        new SystemFallback("com.huawei.ar.measure", "icon9c1e1240", false),
        new SystemFallback("com.huawei.hicloud", "icon891a20f7", false),
        new SystemFallback("com.huawei.KoBackup", "app_databackup_foss", false),
        new SystemFallback("com.huawei.gamebox.global", "iconfe909574", false),
    };

    static final String[] HONOR_PREFIXES = new String[]{
        "com.hihonor.", "com.honor.", "com.android."
    };
    static final String[] HONOR_EXACT = new String[]{
        "com.example.android.notepad"
    };
    static final String[][] HONOR_ALIASES = new String[][]{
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
        {"com.huawei.music", "com.hihonor.music"},
        {"com.huawei.hwireader", "com.hihonor.dz.reader"},
        {"com.huawei.hwsearch", "com.hihonor.search"},
        {"com.huawei.mirror", "com.android.hwmirror"},
        {"com.hihonor.mirror", "com.android.hwmirror"},
        {"com.huawei.android.findmyphone", "com.hihonor.findmydevice"},
        {"com.huawei.hiskytone", "com.hihonor.redteamobile.roaming"},
        {"com.huawei.fans", "com.honor.club"},
        {"com.huawei.ar.measure", "com.hihonor.ar.measure"},
        {"com.huawei.hicloud", "com.hihonor.hncloud"},
        {"com.huawei.KoBackup", "com.hihonor.KoBackup"},
        {"com.huawei.tips", "com.hihonor.tips"},
        {"com.huawei.himovie", "com.hihonor.hnvideoplayer"},
        {"com.huawei.music", "com.hihonor.hnmusicplayer"},
        {"com.android.mms", "com.hihonor.mms"},
        {"com.huawei.camera", "com.hihonor.camera"},
        {"com.hihonor.camera", "com.honor.camera"},
        {"com.huawei.calendar", "com.hihonor.calendar"},
        {"com.android.calendar", "com.hihonor.calendar"},
        {"com.huawei.deskclock", "com.hihonor.deskclock"},
        {"com.android.deskclock", "com.hihonor.deskclock"},
        {"com.huawei.calculator", "com.hihonor.calculator"},
        {"com.huawei.photos", "com.hihonor.photos"},
    };
    static final SystemFallback[] HONOR_FALLBACKS = new SystemFallback[]{
        new SystemFallback("com.hihonor.email", "iconbd864817", false),
        new SystemFallback("com.hihonor.search", "iconf42174db", false),
        new SystemFallback("com.hihonor.wallet", "icon8af3ce61", false),
        new SystemFallback("com.hihonor.video", "iconb516c70f", false),
        new SystemFallback("com.hihonor.music", "iconeb4af34d", false),
        new SystemFallback("com.hihonor.gamecenter", "iconfe909574", false),
        new SystemFallback("com.hihonor.ar.measure", "icon9c1e1240", false),
        new SystemFallback("com.hihonor.hncloud", "icon891a20f7", false),
        new SystemFallback("com.hihonor.KoBackup", "app_databackup_foss", false),
    };

    static final String[] VIVO_PREFIXES = new String[]{
        "com.vivo.", "com.bbk.", "com.iqoo.", "com.android."
    };
    static final String[] VIVO_EXACT = new String[0];
    static final String[][] VIVO_ALIASES = new String[][]{
        {"com.android.bbkcalculator", "com.bbk.calculator"},
        {"com.vivo.calculator", "com.bbk.calculator"},
        {"com.android.notes", "com.vivo.notes"},
        {"com.android.VideoPlayer", "com.vivo.video"},
        {"com.vivo.space", "com.vivo.tips"},
        {"com.android.dialer", "com.android.dialer.BBKTwelveKeyDialer"},
        {"com.android.dialer", "com.android.dialer.TwelveKeyDialer"},
        {"com.android.dialer", "com.android.contacts.TwelveKeyDialer"},
        {"com.android.dialer.DialtactsActivity", "com.android.dialer.BBKTwelveKeyDialer"},
        {"com.bbk.cloud", "com.vivo.cloud"},
        {"com.android.camera", "com.android.camera.packet.CameraPacketActivity"},
        {"com.android.camera", "com.android.camera.packet.CameraPacketShortcutActivity"},
        {"com.android.camera", "com.vivo.alphacamera"},
        {"com.vivo.weather", "com.vivo.weather.WeatherMain"},
    };
    static final SystemFallback[] VIVO_FALLBACKS = new SystemFallback[]{
        new SystemFallback("com.android.camera.packet.CameraPacketActivity", "toast_vivo_camera_unlock", false),
        new SystemFallback("com.android.camera.packet.CameraPacketShortcutActivity", "toast_vivo_camera_unlock", false),
        new SystemFallback("com.vivo.globalsearch", "iconf42174db", false),
        new SystemFallback("com.vivo.gamespace", "iconfe909574", false),
        new SystemFallback("com.bbk.calculator", "icon3c302a2d", false),
        new SystemFallback("com.vivo.video", "iconb516c70f", false),
        new SystemFallback("com.vivo.cloud", "icon891a20f7", false),
        new SystemFallback("com.vivo.assistant", "icon2e75b84c", false),
        new SystemFallback("com.vivo.scanner", "icon63c38584", false),
        new SystemFallback("com.vivo.smartshot", "app_sydo_longscreenshot_8db0a8", false),
        new SystemFallback("com.vivo.videoeditor", "icon4a49a4da", false),
    };

    static final String[] COLOROS_PREFIXES = new String[]{
        "com.coloros.", "com.oplus.", "com.oppo.", "com.oneplus.", "com.heytap.", "com.nearme.", "com.realme.", "com.finshell.", "com.android."
    };
    static final String[] COLOROS_EXACT = new String[0];
    static final String[][] COLOROS_ALIASES = new String[][]{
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
        {"com.coloros.calendar", "com.android.providers.calendar"},
        {"com.coloros.calendar", "com.oplus.calendar"},
        {"com.coloros.calendar", "com.oneplus.calendar"},
        {"com.coloros.weather2", "net.oneplus.weather"},
        {"com.coloros.alarmclock", "com.oneplus.deskclock"},
    };
    static final SystemFallback[] COLOROS_FALLBACKS = new SystemFallback[]{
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
        new SystemFallback("com.oneplus.market", "toast_app_market", false),
        new SystemFallback("com.coloros.floatassistant", "app_ksxkq_floating_8060a0", false),
        new SystemFallback("com.oplus.linker", "toast_moto_connect", false),
    };

    static String vendorKey(ThemeArchive.Format format) {
        switch (format) {
            case MTZ:
            case MAGISK: return "hyperos";
            case HWT: return "huawei";
            case HNT: return "honor";
            case ITZ:
            case ITZ_COMPAT:
            case MAGISK_VIVO: return "vivo";
            case COLOR: return "coloros";
            default: return null;
        }
    }

    static String[][] aliases(ThemeArchive.Format format) {
        String k = vendorKey(format);
        if ("hyperos".equals(k)) return HYPEROS_ALIASES;
        if ("huawei".equals(k)) return HUAWEI_ALIASES;
        if ("honor".equals(k)) return HONOR_ALIASES;
        if ("vivo".equals(k)) return VIVO_ALIASES;
        if ("coloros".equals(k)) return COLOROS_ALIASES;
        return null;
    }

    static SystemFallback[] fallbacks(ThemeArchive.Format format) {
        String k = vendorKey(format);
        if ("hyperos".equals(k)) return HYPEROS_FALLBACKS;
        if ("huawei".equals(k)) return HUAWEI_FALLBACKS;
        if ("honor".equals(k)) return HONOR_FALLBACKS;
        if ("vivo".equals(k)) return VIVO_FALLBACKS;
        if ("coloros".equals(k)) return COLOROS_FALLBACKS;
        return null;
    }

    static boolean isVendorSystemKey(ThemeArchive.Format format, String key) {
        if (key == null || key.isEmpty()) return false;
        String k = vendorKey(format);
        String[] prefixes;
        String[] exact;
        if ("hyperos".equals(k)) { prefixes = HYPEROS_PREFIXES; exact = HYPEROS_EXACT; }
        else if ("huawei".equals(k)) { prefixes = HUAWEI_PREFIXES; exact = HUAWEI_EXACT; }
        else if ("honor".equals(k)) { prefixes = HONOR_PREFIXES; exact = HONOR_EXACT; }
        else if ("vivo".equals(k)) { prefixes = VIVO_PREFIXES; exact = VIVO_EXACT; }
        else if ("coloros".equals(k)) { prefixes = COLOROS_PREFIXES; exact = COLOROS_EXACT; }
        else return false;
        for (String e : exact) if (key.equals(e)) return true;
        for (String p : prefixes) if (key.startsWith(p)) return true;
        return false;
    }

    static int canvas(ThemeArchive.Format format) {
        switch (format) {
            case ITZ: return 320;
            case ITZ_COMPAT: return 192;
            case MTZ: return 256;
            case HWT: return 192;
            case HNT: return 192;
            case COLOR: return 192;
            case MAGISK: return 256;
            case MAGISK_VIVO: return 320;
            default: return 192;
        }
    }

    static int inset(ThemeArchive.Format format) {
        switch (format) {
            case ITZ: return 34;
            case ITZ_COMPAT: return 0;
            case MTZ: return 0;
            case HWT: return 0;
            case HNT: return 10;
            case COLOR: return 0;
            case MAGISK: return 0;
            case MAGISK_VIVO: return 34;
            default: return 0;
        }
    }

    static int maxIcons(ThemeArchive.Format format) {
        switch (format) {
            case ITZ: return 2000;
            case ITZ_COMPAT: return 2000;
            case MTZ: return 18000;
            case HWT: return 18000;
            case HNT: return 18000;
            case COLOR: return 18000;
            case MAGISK: return 18000;
            case MAGISK_VIVO: return 18000;
            default: return Integer.MAX_VALUE;
        }
    }

    static long maxBytes(ThemeArchive.Format format) {
        switch (format) {
            case ITZ: return 240L * MIB;
            case ITZ_COMPAT: return 240L * MIB;
            case MTZ: return 240L * MIB;
            case HWT: return 192L * MIB;
            case HNT: return 96L * MIB;
            case COLOR: return 240L * MIB;
            case MAGISK: return Long.MAX_VALUE;
            case MAGISK_VIVO: return Long.MAX_VALUE;
            default: return Long.MAX_VALUE;
        }
    }

    private ThemeVendorRules() {}
}
