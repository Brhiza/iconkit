package iconkit;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** Official OPPO / OnePlus ColorOS 14-17 (.theme) full-shell writer matching theme_full_coloros.py. */
final class ThemeFullColorOs {
    private static final String COLOROS_ERROR_HEX = "#FFE32E27";
    private static final String COLOROS_MASK_HEX = "#66000000";

    private ThemeFullColorOs() {}

    private static boolean isDarkSurface(String argbHex) {
        String h = argbHex.startsWith("#") ? argbHex.substring(1) : argbHex;
        int off = h.length() == 8 ? 2 : 0;
        int r = Integer.parseInt(h.substring(off, off + 2), 16);
        int g = Integer.parseInt(h.substring(off + 2, off + 4), 16);
        int b = Integer.parseInt(h.substring(off + 4, off + 6), 16);
        return (299 * r + 587 * g + 114 * b) < 128000;
    }

    private static byte[] resourcesXml(
            LinkedHashMap<String, Boolean> bools,
            LinkedHashMap<String, Integer> integers,
            LinkedHashMap<String, String> colors
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        if (bools != null) {
            for (Map.Entry<String, Boolean> e : bools.entrySet()) {
                sb.append("  <bool name=\"").append(ThemeFullPack.xmlEsc(e.getKey())).append("\">")
                        .append(Boolean.TRUE.equals(e.getValue()) ? "true" : "false").append("</bool>\n");
            }
        }
        if (integers != null) {
            for (Map.Entry<String, Integer> e : integers.entrySet()) {
                sb.append("  <integer name=\"").append(ThemeFullPack.xmlEsc(e.getKey())).append("\">")
                        .append(e.getValue().intValue()).append("</integer>\n");
            }
        }
        if (colors != null) {
            for (Map.Entry<String, String> e : colors.entrySet()) {
                sb.append("  <color name=\"").append(ThemeFullPack.xmlEsc(e.getKey())).append("\">")
                        .append(ThemeFullPack.xmlEsc(e.getValue())).append("</color>\n");
            }
        }
        sb.append("</resources>\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static LinkedHashMap<String, Boolean> immersiveBools(Boolean darkSurface) {
        // ColorOS official packages check both spellings.
        LinkedHashMap<String, Boolean> out = new LinkedHashMap<>();
        out.put("is_immersive_theme", Boolean.TRUE);
        out.put("is_immsersive_theme", Boolean.TRUE);
        if (darkSurface != null) {
            out.put("is_status_white", darkSurface);
            out.put("is_navigation_night", darkSurface);
        }
        return out;
    }

    private static LinkedHashMap<String, Integer> horizontalBatteryIntegers() {
        // Value 1 selects system horizontal battery rendering when no custom battery PNGs are bundled.
        LinkedHashMap<String, Integer> out = new LinkedHashMap<>();
        out.put("oplus_battery_theme_version", 15);
        out.put("oplus_stat_horizontal_battery_frame_mode", 1);
        out.put("oplus_stat_horizontal_battery_theme_mode", 1);
        out.put("oplus_stat_horizontal_battery_out_progress_mode", 1);
        out.put("oplus_stat_horizontal_battery_out_bg_mode", 1);
        out.put("oplus_stat_horizontal_battery_out_charge_bg_mode", 0);
        return out;
    }

    private static LinkedHashMap<String, String> allSemanticColors(ThemeArchive.FullThemeMeta m) {
        String bg = m.surfaceLight;
        String card = m.surfaceCardLight;
        String txt = m.textPrimaryLight;
        String txt2 = m.textSecondaryLight;
        String accent = m.accent;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        // 49 verified coui_color_* semantic keys (OS14/15 legacy + current paired)
        c.put("coui_color_background", bg);
        c.put("coui_color_background_elevated", card);
        c.put("coui_color_background_top", bg);
        c.put("coui_color_bar", card);
        c.put("coui_color_bottom_bar", card);
        c.put("coui_color_card", card);
        c.put("coui_color_card_background", card);
        c.put("coui_color_card_pressed", ThemeFullPack.blendHex(card, txt, 0.08));
        c.put("coui_color_container4", ThemeFullPack.withAlphaHex(txt, "0A"));
        c.put("coui_color_container8", ThemeFullPack.withAlphaHex(txt, "14"));
        c.put("coui_color_container12", ThemeFullPack.withAlphaHex(txt, "1F"));
        c.put("coui_color_container16", ThemeFullPack.withAlphaHex(txt, "29"));
        c.put("coui_color_container_solid", card);
        c.put("coui_color_container_theme_blue", ThemeFullPack.withAlphaHex(accent, "24"));
        c.put("coui_color_container_theme_halftone_blue", ThemeFullPack.withAlphaHex(accent, "14"));
        c.put("coui_color_controls", m.qsInactiveBgLight);
        c.put("coui_color_disable_blue", ThemeFullPack.withAlphaHex(accent, "4D"));
        c.put("coui_color_disabled_neutral", ThemeFullPack.withAlphaHex(txt, "4D"));
        c.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        c.put("coui_color_error", COLOROS_ERROR_HEX);
        c.put("coui_color_focus_blue", accent);
        c.put("coui_color_focus_outline_blue", ThemeFullPack.withAlphaHex(accent, "66"));
        c.put("coui_color_hint_neutral", ThemeFullPack.withAlphaHex(txt2, "80"));
        c.put("coui_color_hover", ThemeFullPack.withAlphaHex(txt, "0D"));
        c.put("coui_color_label_on_color", m.qsIconActive);
        c.put("coui_color_label_primary", txt);
        c.put("coui_color_label_primary_variant", txt);
        c.put("coui_color_label_quaternary", ThemeFullPack.withAlphaHex(txt, "4D"));
        c.put("coui_color_label_secondary", txt2);
        c.put("coui_color_label_secondary_variant", txt2);
        c.put("coui_color_label_tertiary", ThemeFullPack.withAlphaHex(txt2, "A6"));
        c.put("coui_color_label_theme_blue", accent);
        c.put("coui_color_link", accent);
        c.put("coui_color_mask", COLOROS_MASK_HEX);
        c.put("coui_color_on_primary", m.mmsBubbleOutText);
        c.put("coui_color_press", ThemeFullPack.withAlphaHex(txt, "14"));
        c.put("coui_color_press_background", ThemeFullPack.withAlphaHex(txt, "0F"));
        c.put("coui_color_primary", accent);
        c.put("coui_color_primary_blue", accent);
        c.put("coui_color_primary_neutral", txt);
        c.put("coui_color_primary_text", txt);
        c.put("coui_color_second_neutral", txt2);
        c.put("coui_color_secondary_blue", m.accentSecondary);
        c.put("coui_color_secondary_neutral", txt2);
        c.put("coui_color_success", m.dialerCallBtn);
        c.put("coui_color_surface", card);
        c.put("coui_color_surface_top", card);
        c.put("coui_color_surface_with_card", bg);
        c.put("coui_color_tips", accent);
        // 6 verified oplus_* color keys (paired with 6 horizontal battery integer keys = 61 total)
        c.put("oplus_toolbar_bg", card);
        c.put("oplus_launcher_mainmenu_default_text_color", txt);
        c.put("oplus_volume_bar_progress_background", accent);
        c.put("oplus_volume_coui_background", card);
        c.put("oplus_volume_plane_text_color", txt);
        c.put("oplus_volume_seekbar_background", m.qsInactiveBgLight);
        return c;
    }

    private static byte[] colorOsLockscreenXml(
            ThemeArchive.FullThemeMeta m,
            int refH,
            boolean hasFrame,
            boolean hasBadge,
            boolean hasDial,
            boolean hasCharge
    ) {
        int clockY = (int) Math.floor(refH * (double) m.clockYRatio + 0.5);
        int midY = clockY - 24;
        int dateY = clockY + 84;
        int cSize = m.clockSize;
        int numGap = Math.max(24, cSize / 4);
        int dialY = Math.max(120, clockY - 120);
        int dotY = clockY + 392;
        int drawerY = clockY + 464;
        int pillRad = Math.min(m.pillRadius, 54);
        String inactiveDot = ThemeFullPack.withAlphaHex(m.hintColor, "66");
        String trackCol = ThemeFullPack.withAlphaHex(m.hintColor, "40");
        String colon = ThemeFullPack.mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        String frameNode = hasFrame
                ? "    <Image x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\" visibility=\"1\"/>\n"
                : "";
        String digitalBlock = frameNode
                + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + colon
                + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"790\" y=\"" + (midY + 28) + "\" align=\"left\" alignV=\"center\" size=\"34\" color=\"" + m.dateColor + "\" format=\"ss\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n";
        String mode2Block = hasDial
                ? "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" src=\"clock_dial_day.png\"/>\n"
                  + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"(#hour12*30)+(#minute*0.5)\" src=\"clock_hand_hour.png\"/>\n"
                  + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#minute*6\" src=\"clock_hand_minute.png\"/>\n"
                  + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#second*6\" src=\"clock_hand_second.png\"/>\n"
                  + "    <DateTime x=\"540\" y=\"" + (dialY + 450) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                : digitalBlock;
        int[] dotXs = {516, 540, 564};
        StringBuilder dotNodes = new StringBuilder();
        for (int i = 0; i < dotXs.length; i++) {
            dotNodes.append("  <Rectangle x=\"").append(dotXs[i]).append("\" y=\"").append(dotY)
                    .append("\" w=\"12\" h=\"12\" cornerRadius=\"6,6\" align=\"center\" alignV=\"center\" fillColor=\"")
                    .append(m.accent).append("\" visibility=\"eq(#clock_mode,").append(i).append(")\"/>\n");
            dotNodes.append("  <Rectangle x=\"").append(dotXs[i]).append("\" y=\"").append(dotY)
                    .append("\" w=\"12\" h=\"12\" cornerRadius=\"6,6\" align=\"center\" alignV=\"center\" fillColor=\"")
                    .append(inactiveDot).append("\" visibility=\"1-eq(#clock_mode,").append(i).append(")\"/>\n");
        }
        String badgeBlock = hasBadge
                ? "  <Image x=\"540\" y=\"" + (clockY - 178) + "\" w=\"92\" h=\"92\" align=\"center\" alignV=\"center\" src=\"lock_badge.png\" visibility=\"1\"/>\n"
                  + "  <Button x=\"470\" y=\"" + (clockY - 248) + "\" w=\"140\" h=\"140\">\n"
                  + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"drawer_open\" expression=\"1-#drawer_open\"/></Trigger></Triggers>\n"
                  + "  </Button>\n"
                  + "  <Group visibility=\"eq(#drawer_open,1)\">\n"
                  + "    <Rectangle x=\"540\" y=\"" + drawerY + "\" w=\"620\" h=\"88\" cornerRadius=\"44,44\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                  + "    <Text x=\"540\" y=\"" + drawerY + "\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"电量 %d%%  ·  %s\" paras=\"#battery_level,@displayName\"/>\n"
                  + "  </Group>\n"
                : "";
        String chargeIcon = hasCharge
                ? "    <Image x=\"312\" y=\"#screen_height-506\" w=\"44\" h=\"44\" align=\"center\" alignV=\"center\" src=\"lock_charge_icon.png\"/>\n"
                : "";
        String chargeText = hasCharge
                ? "    <Text x=\"352\" y=\"#screen_height-506\" align=\"left\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n"
                : "    <Text x=\"540\" y=\"#screen_height-506\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n";
        String xml = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Lockscreen version=\"1\" frameRate=\"60\" vibrate=\"false\" displayDesktop=\"true\" screenWidth=\"1080\">\n"
                + "  <Var name=\"clock_mode\" expression=\"0\"/>\n"
                + "  <Var name=\"drawer_open\" expression=\"0\"/>\n"
                + "  <Var name=\"displayName\" expression=\"'" + ThemeFullPack.xmlEsc(m.displayName) + "'\" type=\"string\"/>\n"
                + "  <Wallpaper src=\"default_lock_wallpaper.png\" visibility=\"1\"/>\n"
                + "  <Unlocker name=\"unlocker\">\n"
                + "    <StartPoint x=\"0\" y=\"#touch_begin_y\" w=\"#screen_width\" h=\"1\"/>\n"
                + "    <EndPoint x=\"0\" y=\"ifelse(gt(-#unlocker.move_y,450),#touch_y,-1)\" w=\"#screen_width\" h=\"1\"/>\n"
                + "  </Unlocker>\n"
                + "  <Group visibility=\"eq(#clock_mode,0)\">\n"
                + digitalBlock
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,1)\">\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY - 68) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 38) + "\" w=\"180\" h=\"6\" cornerRadius=\"3,3\" align=\"center\" alignV=\"center\" fillColor=\"" + m.accentSecondary + "\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 148) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.accent + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 282) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,2)\">\n"
                + mode2Block
                + "  </Group>\n"
                + dotNodes
                + "  <Button x=\"220\" y=\"" + (clockY - 120) + "\" w=\"640\" h=\"460\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"clock_mode\" expression=\"(#clock_mode+1)%3\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + badgeBlock
                + "  <Group visibility=\"eq(#battery_state,1)+eq(#battery_state,3)\">\n"
                + "    <Rectangle x=\"540\" y=\"#screen_height-492\" w=\"560\" h=\"108\" cornerRadius=\"" + pillRad + "," + pillRad + "\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + chargeIcon
                + chargeText
                + "    <Rectangle x=\"300\" y=\"#screen_height-464\" w=\"480\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + trackCol + "\"/>\n"
                + "    <Rectangle x=\"300\" y=\"#screen_height-464\" w=\"min(max(#battery_level,0),100)*4.8\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + m.accent + "\"/>\n"
                + "  </Group>\n"
                + "  <Text x=\"540\" y=\"#screen_height-220\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.hintColor + "\" text=\"" + ThemeFullPack.xmlEsc(m.unlockHint) + "\"/>\n"
                + "</Lockscreen>\n";
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    private static void requireOuterBytes(ThemeZip outer, String path, byte[] data, boolean compress) throws IOException {
        if (!outer.putBytes(path, data, compress)) {
            throw new IOException("主题包容量已达厂商上限，无法写入文件：" + path);
        }
    }

    /** Write ColorOS 14-17 wallpaper, previews, and 9 official child modules (returns 10). */
    static int write(ThemeArchive.Renderer r, ThemeZip outer, ThemeArchive.FullThemeMeta m,
                     File tempDir, BooleanSupplier cancelled) throws IOException {
        int modules = 0;
        String bg = m.surfaceLight;
        String card = m.surfaceCardLight;
        String txt = m.textPrimaryLight;
        String txt2 = m.textSecondaryLight;
        String accent = m.accent;
        String variant = m.styleVariant;
        int cardR = Math.min(m.folderCornerRadius, 24);
        String borderHex = ThemeFullPack.withAlphaHex(m.indicatorInactive, "99");
        boolean darkSurface = isDarkSurface(bg);
        LinkedHashMap<String, Integer> battInts = horizontalBatteryIntegers();

        // 1. wallpaper + outer previews (1080x2400 + 540x720 thumbnail)
        byte[] lockBgJpg = ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LOCK, 1080, 2400, false);
        LinkedHashMap<String, byte[]> wall = new LinkedHashMap<>();
        wall.put("res/drawable-xxhdpi/oppo_default_wallpaper.jpg",
                ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_HOME_LIGHT, 1080, 2400, false));
        wall.put("res/drawable-xxhdpi/oppo_default_keyguard_wallpaper.jpg", lockBgJpg);
        ThemeFullPack.putNestedZip(outer, "wallpaper", tempDir, wall, cancelled);
        modules++;

        requireOuterBytes(outer, "picture/res/drawable-xxhdpi/preview_lock.png",
                ThemeFullPack.renderFullPreviewBytes(r, "lock", 1080, 2400, true), false);
        requireOuterBytes(outer, "picture/res/drawable-xxhdpi/preview_menu.png",
                ThemeFullPack.renderFullPreviewBytes(r, "home", 1080, 2400, true), false);
        requireOuterBytes(outer, "picture/res/drawable-xxhdpi/preview_third.png",
                ThemeFullPack.renderFullPreviewBytes(r, "icons2", 1080, 2400, true), false);
        requireOuterBytes(outer, "picture/res/drawable-xxhdpi/thumbnail.png",
                ThemeFullPack.renderFullPreviewBytes(r, "home", 540, 720, true), false);

        // 2. assets (global immersive flags + all 61 coui_color_*/oplus_* keys + 3 compiled npTc .9.png)
        LinkedHashMap<String, byte[]> assetsMod = new LinkedHashMap<>();
        assetsMod.put("assets/colors.xml", resourcesXml(immersiveBools(darkSurface), battInts, allSemanticColors(m)));
        assetsMod.put("res/drawable-xxhdpi/color_tool_tips_background.9.png",
                ThemeFullPack.renderCardNinePatchPair(96, 72, card, borderHex, Math.min(cardR, 18), variant, 2, 16, 12)[1]);
        assetsMod.put("res/drawable-xxhdpi/coui_window_background.9.png",
                ThemeFullPack.renderImageCompiledNinePatch(r, ThemeFullPack.UI_BG_LIGHT, 720, 1600, bg));
        assetsMod.put("res/drawable-xxhdpi/oplus_toolbar_bg.9.png",
                ThemeFullPack.renderCleanBarPair(64, 96, card, ThemeFullPack.withAlphaHex(txt, "1F"), false)[1]);
        ThemeFullPack.putNestedZip(outer, "assets", tempDir, assetsMod, cancelled);
        modules++;

        // 3. com.android.systemui (no QS vector switch icon overrides per v9.0)
        LinkedHashMap<String, Boolean> sysuiBools = immersiveBools(null);
        sysuiBools.put("status_bar_qs_icon_bg_drawable_global_theme", Boolean.FALSE);
        sysuiBools.put("aod_clock_global_theme", Boolean.FALSE);
        sysuiBools.put("keyguard_clock_global_theme_enable", Boolean.TRUE);
        sysuiBools.put("keyguard_fp_global_theme_enable", Boolean.FALSE);
        LinkedHashMap<String, String> sysuiColors = new LinkedHashMap<>();
        sysuiColors.put("status_bar_qs_tile_bg_color_active", m.qsActiveBg);
        sysuiColors.put("status_bar_qs_tile_bg_color_inactive", m.qsInactiveBgLight);
        sysuiColors.put("status_bar_qs_tile_icon_color_active", m.qsIconActive);
        sysuiColors.put("status_bar_qs_tile_icon_color_inactive", m.qsIconInactiveLight);
        sysuiColors.put("status_bar_qs_tile_label_color", txt);
        sysuiColors.put("status_bar_qs_customizer_item_color", accent);
        sysuiColors.put("status_bar_qs_brightness_slider_bg_color", m.qsInactiveBgLight);
        sysuiColors.put("status_bar_qs_brightness_slider_progress_color", m.qsActiveBg);
        sysuiColors.put("status_bar_qs_page_indicator_color", m.indicatorActive);
        sysuiColors.put("status_bar_qs_footer_text_color", txt2);
        sysuiColors.put("oplus_volume_bar_progress_background", accent);
        sysuiColors.put("oplus_volume_coui_background", card);
        sysuiColors.put("oplus_volume_plane_text_color", txt);
        sysuiColors.put("oplus_volume_seekbar_background", m.qsInactiveBgLight);
        sysuiColors.put("coui_color_background", bg);
        sysuiColors.put("coui_color_surface", card);
        sysuiColors.put("coui_color_card_background", card);
        sysuiColors.put("coui_color_primary", accent);
        sysuiColors.put("coui_color_on_primary", m.qsIconActive);
        sysuiColors.put("coui_color_label_primary", txt);
        sysuiColors.put("coui_color_label_secondary", txt2);
        sysuiColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
        sysui.put("assets/colors.xml", resourcesXml(sysuiBools, battInts, sysuiColors));
        sysui.put("res/drawable-xxhdpi/systemui_panel_volume_bg.9.png",
                ThemeFullPack.renderCardNinePatchPair(120, 160, card, borderHex, cardR, variant, 2, 16, 16)[1]);
        sysui.put("res/drawable-xxhdpi/systemui_icon_volume_bg.9.png",
                ThemeFullPack.renderSoftPillPair(96, 96, card, ThemeFullPack.withAlphaHex(m.indicatorInactive, "80"), 48)[1]);
        ThemeFullPack.putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
        modules++;

        // 4. com.android.launcher (official rule_version > 8000 launcher package)
        LinkedHashMap<String, Boolean> launcherBools = immersiveBools(null);
        launcherBools.put("is_navigation_night", darkSurface);
        LinkedHashMap<String, String> launcherColors = new LinkedHashMap<>();
        launcherColors.put("launcher_popup_shortcut_container_bg_color", card);
        launcherColors.put("oplus_launcher_mainmenu_default_text_color", txt);
        launcherColors.put("launcher_deep_shortcut_bg_color", card);
        launcherColors.put("launcher_deep_shortcut_item_text_color", txt);
        launcherColors.put("launcher_delete_app_panel_content_text_color", txt);
        launcherColors.put("coui_color_background", bg);
        launcherColors.put("coui_color_surface", card);
        launcherColors.put("coui_color_surface_with_card", bg);
        launcherColors.put("coui_color_card_background", card);
        launcherColors.put("coui_color_primary", accent);
        launcherColors.put("coui_color_on_primary", m.mmsBubbleOutText);
        launcherColors.put("coui_color_label_primary", txt);
        launcherColors.put("coui_color_label_secondary", txt2);
        launcherColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
        launcher.put("assets/colors.xml", resourcesXml(launcherBools, null, launcherColors));
        ThemeFullPack.putNestedZip(outer, "com.android.launcher", tempDir, launcher, cancelled);
        modules++;

        // 5. com.android.settings
        String setBg = m.settingsBgLight;
        String setCard = m.settingsCardLight;
        LinkedHashMap<String, String> settingsColors = new LinkedHashMap<>();
        settingsColors.put("settings_empty_icon_tint_color", txt2);
        settingsColors.put("settings_empty_text_color", txt2);
        settingsColors.put("settings_indicator_bg_color", accent);
        settingsColors.put("coui_color_background", setBg);
        settingsColors.put("coui_color_background_elevated", setCard);
        settingsColors.put("coui_color_background_top", setBg);
        settingsColors.put("coui_color_surface", setCard);
        settingsColors.put("coui_color_surface_top", setCard);
        settingsColors.put("coui_color_surface_with_card", setBg);
        settingsColors.put("coui_color_card", setCard);
        settingsColors.put("coui_color_card_background", setCard);
        settingsColors.put("coui_color_card_pressed", ThemeFullPack.blendHex(setCard, txt, 0.08));
        settingsColors.put("coui_color_bar", setCard);
        settingsColors.put("coui_color_bottom_bar", setCard);
        settingsColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        settingsColors.put("coui_color_primary", accent);
        settingsColors.put("coui_color_primary_blue", accent);
        settingsColors.put("coui_color_secondary_blue", m.accentSecondary);
        settingsColors.put("coui_color_on_primary", m.mmsBubbleOutText);
        settingsColors.put("coui_color_label_primary", txt);
        settingsColors.put("coui_color_label_secondary", txt2);
        settingsColors.put("coui_color_label_tertiary", ThemeFullPack.withAlphaHex(txt2, "A6"));
        settingsColors.put("coui_color_label_on_color", m.qsIconActive);
        settingsColors.put("coui_color_label_theme_blue", accent);
        settingsColors.put("coui_color_link", accent);
        settingsColors.put("coui_color_primary_text", txt);
        settingsColors.put("coui_color_primary_neutral", txt);
        settingsColors.put("coui_color_secondary_neutral", txt2);
        settingsColors.put("coui_color_hint_neutral", ThemeFullPack.withAlphaHex(txt2, "80"));
        settingsColors.put("coui_color_disabled_neutral", ThemeFullPack.withAlphaHex(txt, "4D"));
        settingsColors.put("coui_color_press_background", ThemeFullPack.withAlphaHex(txt, "0F"));
        settingsColors.put("coui_color_container_theme_blue", ThemeFullPack.withAlphaHex(accent, "24"));
        settingsColors.put("coui_color_container_theme_halftone_blue", ThemeFullPack.withAlphaHex(accent, "14"));
        settingsColors.put("coui_color_error", COLOROS_ERROR_HEX);
        settingsColors.put("coui_color_success", m.dialerCallBtn);
        LinkedHashMap<String, byte[]> settings = new LinkedHashMap<>();
        settings.put("assets/colors.xml", resourcesXml(immersiveBools(null), null, settingsColors));
        ThemeFullPack.putNestedZip(outer, "com.android.settings", tempDir, settings, cancelled);
        modules++;

        // 6. com.android.contacts
        String dialBg = m.dialerBgLight;
        String dialKey = m.dialerKeyBgLight;
        LinkedHashMap<String, String> contactsColors = new LinkedHashMap<>();
        contactsColors.put("pb_color_dial_input_number", txt);
        contactsColors.put("pb_color_dialpad_number", txt);
        contactsColors.put("pb_color_dialpad_letter", txt2);
        contactsColors.put("pb_color_dialpad_call_button_bg", m.dialerCallBtn);
        contactsColors.put("coui_color_background", dialBg);
        contactsColors.put("coui_color_surface", dialKey);
        contactsColors.put("coui_color_surface_with_card", dialBg);
        contactsColors.put("coui_color_card_background", dialKey);
        contactsColors.put("coui_color_primary", accent);
        contactsColors.put("coui_color_primary_blue", accent);
        contactsColors.put("coui_color_on_primary", m.mmsBubbleOutText);
        contactsColors.put("coui_color_label_primary", txt);
        contactsColors.put("coui_color_label_secondary", txt2);
        contactsColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        contactsColors.put("coui_color_press_background", ThemeFullPack.withAlphaHex(txt, "0F"));
        contactsColors.put("coui_color_error", COLOROS_ERROR_HEX);
        contactsColors.put("coui_color_success", m.dialerCallBtn);
        LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
        contacts.put("assets/colors.xml", resourcesXml(immersiveBools(null), null, contactsColors));
        contacts.put("res/drawable-xxhdpi/pb_bg_dialer.9.png",
                ThemeFullPack.renderSolidNinePatchPair(64, 96, dialBg, ThemeFullPack.withAlphaHex(txt, "14"), null)[1]);
        ThemeFullPack.putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
        modules++;

        // 7. com.android.incallui
        LinkedHashMap<String, String> incallColors = new LinkedHashMap<>();
        incallColors.put("coui_color_primary", accent);
        incallColors.put("coui_color_error", COLOROS_ERROR_HEX);
        incallColors.put("coui_color_success", m.dialerCallBtn);
        LinkedHashMap<String, byte[]> incall = new LinkedHashMap<>();
        incall.put("assets/colors.xml", resourcesXml(immersiveBools(null), null, incallColors));
        ThemeFullPack.putNestedZip(outer, "com.android.incallui", tempDir, incall, cancelled);
        modules++;

        // 8. com.android.mms
        LinkedHashMap<String, String> mmsColors = new LinkedHashMap<>();
        mmsColors.put("coui_color_background", bg);
        mmsColors.put("coui_color_background_elevated", card);
        mmsColors.put("coui_color_surface", card);
        mmsColors.put("coui_color_surface_with_card", bg);
        mmsColors.put("coui_color_card_background", card);
        mmsColors.put("coui_color_primary", m.mmsBubbleOut);
        mmsColors.put("coui_color_primary_blue", m.mmsBubbleOut);
        mmsColors.put("coui_color_on_primary", m.mmsBubbleOutText);
        mmsColors.put("coui_color_label_primary", txt);
        mmsColors.put("coui_color_label_secondary", txt2);
        mmsColors.put("coui_color_label_on_color", m.mmsBubbleOutText);
        mmsColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        mmsColors.put("coui_color_press_background", ThemeFullPack.withAlphaHex(txt, "0F"));
        mmsColors.put("coui_color_container_solid", m.mmsBubbleInLight);
        mmsColors.put("coui_color_container_theme_blue", ThemeFullPack.withAlphaHex(accent, "24"));
        mmsColors.put("coui_color_error", COLOROS_ERROR_HEX);
        mmsColors.put("coui_color_success", m.dialerCallBtn);
        LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
        mms.put("assets/colors.xml", resourcesXml(immersiveBools(null), null, mmsColors));
        mms.put("res/drawable-xxhdpi/mms_bg_receive_message_normal.9.png",
                ThemeFullPack.renderCardNinePatchPair(128, 96, m.mmsBubbleInLight, ThemeFullPack.withAlphaHex(txt, "1F"), Math.min(cardR, 20), variant, 1, 24, 16)[1]);
        mms.put("res/drawable-xxhdpi/mms_bg_send_out_first_message_normal.9.png",
                ThemeFullPack.renderCardNinePatchPair(128, 96, m.mmsBubbleOut, ThemeFullPack.withAlphaHex(m.accentPressed, "66"), Math.min(cardR, 20), variant, 1, 24, 16)[1]);
        ThemeFullPack.putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
        modules++;

        // 9. com.coloros.alarmclock
        LinkedHashMap<String, Boolean> alarmBools = new LinkedHashMap<>();
        alarmBools.put("configure_clock_widget_overall_theme_enabled", Boolean.TRUE);
        LinkedHashMap<String, String> alarmColors = new LinkedHashMap<>();
        alarmColors.put("coui_color_background", bg);
        alarmColors.put("coui_color_background_elevated", card);
        alarmColors.put("coui_color_surface", card);
        alarmColors.put("coui_color_surface_with_card", bg);
        alarmColors.put("coui_color_card_background", card);
        alarmColors.put("coui_color_primary", accent);
        alarmColors.put("coui_color_primary_blue", accent);
        alarmColors.put("coui_color_on_primary", m.mmsBubbleOutText);
        alarmColors.put("coui_color_label_primary", txt);
        alarmColors.put("coui_color_label_secondary", txt2);
        alarmColors.put("coui_color_divider", ThemeFullPack.withAlphaHex(txt, "1F"));
        alarmColors.put("coui_color_error", COLOROS_ERROR_HEX);
        alarmColors.put("coui_color_success", m.dialerCallBtn);
        LinkedHashMap<String, byte[]> alarm = new LinkedHashMap<>();
        alarm.put("assets/colors.xml", resourcesXml(alarmBools, null, alarmColors));
        ThemeFullPack.putNestedZip(outer, "com.coloros.alarmclock", tempDir, alarm, cancelled);
        modules++;

        // 10. lockscreen (official ColorOS <Lockscreen version="1"> across 4 screen ratios)
        boolean hasFrame = ThemeFullPack.hasAsset(r, "theme/lock_clock_frame.png");
        boolean hasBadge = ThemeFullPack.hasAsset(r, "theme/lock_badge.png");
        boolean hasDial = ThemeFullPack.hasAsset(r, "theme/clock_dial_day.png")
                && ThemeFullPack.hasAsset(r, "theme/clock_hand_hour.png")
                && ThemeFullPack.hasAsset(r, "theme/clock_hand_minute.png")
                && ThemeFullPack.hasAsset(r, "theme/clock_hand_second.png");
        boolean hasCharge = ThemeFullPack.hasAsset(r, "theme/lock_charge_icon.png");
        LinkedHashMap<String, byte[]> lock = new LinkedHashMap<>();
        lock.put("advance/manifest.xml", colorOsLockscreenXml(m, 2340, hasFrame, hasBadge, hasDial, hasCharge));
        lock.put("advance/19x9/manifest.xml", colorOsLockscreenXml(m, 2280, hasFrame, hasBadge, hasDial, hasCharge));
        lock.put("advance/20x9/manifest.xml", colorOsLockscreenXml(m, 2400, hasFrame, hasBadge, hasDial, hasCharge));
        lock.put("advance/11x5/manifest.xml", colorOsLockscreenXml(m, 2480, hasFrame, hasBadge, hasDial, hasCharge));
        lock.put("advance/default_lock_wallpaper.png",
                ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LOCK, 1080, 2400, true));
        if (hasFrame) {
            lock.put("advance/lock_clock_frame.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_clock_frame.png", 640, 260, true));
        }
        if (hasBadge) {
            lock.put("advance/lock_badge.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_badge.png", 160, 160, true));
        }
        if (hasDial) {
            lock.put("advance/clock_dial_day.png",
                    ThemeFullPack.renderAsset(r, "theme/clock_dial_day.png", 420, 420, true));
            lock.put("advance/clock_hand_hour.png",
                    ThemeFullPack.renderAsset(r, "theme/clock_hand_hour.png", 420, 420, true));
            lock.put("advance/clock_hand_minute.png",
                    ThemeFullPack.renderAsset(r, "theme/clock_hand_minute.png", 420, 420, true));
            lock.put("advance/clock_hand_second.png",
                    ThemeFullPack.renderAsset(r, "theme/clock_hand_second.png", 420, 420, true));
        }
        if (hasCharge) {
            lock.put("advance/lock_charge_icon.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_charge_icon.png", 64, 64, true));
        }
        ThemeFullPack.putNestedZip(outer, "lockscreen", tempDir, lock, cancelled);
        modules++;

        return modules;
    }
}
