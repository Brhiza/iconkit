package iconkit;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.function.BooleanSupplier;

/**
 * Official Huawei HarmonyOS/EMUI 12.0 (.hwt) and Honor MagicOS 8.1 (.hnt) theme module writers.
 * Byte-for-byte mirror of framework/theme_full_huawei_honor.py.
 * All .9.png outputs use compiled binary npTc chunks matching official editor exports.
 */
final class ThemeFullHuaweiHonor {
    private static final String HW_RED = "#FFE84026";
    private static final String HW_GREEN = "#FF64BB5C";
    private static final String HN_RED = "#FFFA2A2D";
    private static final String HN_GREEN = "#FF41BA41";
    private static final String TRANSPARENT = "#00000000";

    private ThemeFullHuaweiHonor() {}

    private static void requirePut(ThemeZip z, String path, byte[] data, boolean compress) throws IOException {
        if (!z.putBytes(path, data, compress)) {
            throw new IOException("主题包容量已达厂商上限，无法写入文件：" + path);
        }
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static String hwUnlockXml() {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<HWTheme>\n"
                + "  <item style=\"slide\"/>\n"
                + "  <item package=\"com.huawei.ucdlockscreen\"/>\n"
                + "  <item dynamicPath=\"lockscreen\"/>\n"
                + "  <item minversion=\"2.0.24\"/>\n"
                + "  <item maxHeight=\"2160\"/>\n"
                + "  <item baseVersion=\"6.0\"/>\n"
                + "  <item engineType=\"HWThemeEngine\"/>\n"
                + "  <item supportChargingAnim=\"false\"/>\n"
                + "</HWTheme>\n";
    }

    private static String hnUnlockXml() {
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<HnTheme>\n"
                + "  <item style=\"slide\"/>\n"
                + "  <item package=\"com.hihonor.android.thememanager\"/>\n"
                + "  <item dynamicPath=\"lockscreen\"/>\n"
                + "  <item minversion=\"3.0.0\"/>\n"
                + "  <item maxHeight=\"2160\"/>\n"
                + "  <ScreenGesture type=\"swipe\" required=\"true\" directions=\"left\"/>\n"
                + "  <UseSysSmallTool required=\"true\"/>\n"
                + "</HnTheme>\n";
    }

    private static String hwHnLockscreenXml(ThemeArchive.FullThemeMeta m, boolean hasFrame,
                                            boolean hasBadge, boolean hasCharge, boolean hasDial) {
        int clockY = (int) Math.round(2160.0 * m.clockYRatio);
        int midY = clockY - 24;
        int dateY = clockY + 84;
        int cSize = m.clockSize;
        int numGap = Math.max(24, cSize / 4);
        String colon = ThemeFullPack.mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        int dialY = 310;
        int pillRad = Math.max(14, Math.min(54, m.pillRadius));
        String hint66 = ThemeFullPack.withAlphaHex(m.hintColor, "66");
        String hint40 = ThemeFullPack.withAlphaHex(m.hintColor, "40");
        String frameNode = hasFrame
                ? "    <Image x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                : "    <Rectangle x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" cornerRadius=\"36,36\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n";
        String mode2Body;
        if (hasDial) {
            mode2Body = "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" src=\"clock_dial_day.png\"/>\n"
                    + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"(#hour12*30)+(#minute*0.5)\" src=\"clock_hand_hour.png\"/>\n"
                    + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#minute*6\" src=\"clock_hand_minute.png\"/>\n"
                    + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#second*6\" src=\"clock_hand_second.png\"/>\n"
                    + "    <DateTime x=\"540\" y=\"" + (dialY + 474) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n";
        } else {
            mode2Body = "    <Rectangle x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" cornerRadius=\"36,36\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                    + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                    + colon
                    + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"mm\"/>\n"
                    + "    <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n";
        }
        int dotY = clockY + 392;
        int[] dotXs = {516, 540, 564};
        StringBuilder dots = new StringBuilder();
        for (int i = 0; i < dotXs.length; i++) {
            dots.append("  <Rectangle x=\"").append(dotXs[i]).append("\" y=\"").append(dotY)
                    .append("\" w=\"12\" h=\"12\" cornerRadius=\"6,6\" align=\"center\" alignV=\"center\" fillColor=\"")
                    .append(hint66).append("\" visibility=\"ne(#clock_mode,").append(i).append(")\"/>\n");
            dots.append("  <Rectangle x=\"").append(dotXs[i]).append("\" y=\"").append(dotY)
                    .append("\" w=\"12\" h=\"12\" cornerRadius=\"6,6\" align=\"center\" alignV=\"center\" fillColor=\"")
                    .append(m.accent).append("\" visibility=\"eq(#clock_mode,").append(i).append(")\"/>\n");
        }
        String badgeNode = hasBadge
                ? "  <Image x=\"540\" y=\"" + (clockY - 178) + "\" w=\"92\" h=\"92\" align=\"center\" alignV=\"center\" src=\"lock_badge.png\"/>\n"
                : "";
        String chargeHead = hasCharge
                ? "    <Image x=\"312\" y=\"#screen_height-354\" w=\"44\" h=\"44\" align=\"center\" alignV=\"center\" src=\"lock_charge_icon.png\"/>\n"
                        + "    <Text x=\"352\" y=\"#screen_height-354\" align=\"left\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n"
                : "    <Text x=\"540\" y=\"#screen_height-354\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n";
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Lockscreen displayDesktop=\"true\" frameRate=\"60\" screenWidth=\"1080\" version=\"1\" vibrate=\"false\">\n"
                + "  <Var name=\"clock_mode\" expression=\"0\"/>\n"
                + "  <Var name=\"drawer_open\" expression=\"0\"/>\n"
                + "  <Var name=\"displayName\" expression=\"'" + ThemeFullPack.xmlEsc(m.displayName) + "'\" type=\"string\"/>\n"
                + "  <Image x=\"0\" y=\"0\" w=\"1080\" h=\"#screen_height\" src=\"lock_bg.jpg\"/>\n"
                + "  <Group visibility=\"eq(#clock_mode,0)\">\n"
                + frameNode
                + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + colon
                + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"790\" y=\"" + (midY + 28) + "\" align=\"left\" alignV=\"center\" size=\"34\" color=\"" + m.dateColor + "\" format=\"ss\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,1)\">\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY - 68) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.clockColor + "\" format=\"HH\"/>\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 38) + "\" w=\"180\" h=\"6\" cornerRadius=\"3,3\" align=\"center\" alignV=\"center\" fillColor=\"" + m.accentSecondary + "\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 148) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.accent + "\" format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 282) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,2)\">\n"
                + mode2Body
                + "  </Group>\n"
                + "  <Button x=\"220\" y=\"" + (clockY - 120) + "\" w=\"640\" h=\"460\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"clock_mode\" expression=\"(#clock_mode+1)%3\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + dots
                + badgeNode
                + "  <Button x=\"470\" y=\"" + (clockY - 248) + "\" w=\"140\" h=\"140\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"drawer_open\" expression=\"1-#drawer_open\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + "  <Group visibility=\"eq(#drawer_open,1)\">\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 464) + "\" w=\"620\" h=\"88\" cornerRadius=\"44,44\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + "    <Text x=\"540\" y=\"" + (clockY + 464) + "\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"电量 %d%%  ·  %s\" paras=\"#battery_level,@displayName\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#battery_state,1)+eq(#battery_state,3)\">\n"
                + "    <Rectangle x=\"540\" y=\"#screen_height-340\" w=\"560\" h=\"108\" cornerRadius=\"" + pillRad + "," + pillRad + "\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + chargeHead
                + "    <Rectangle x=\"300\" y=\"#screen_height-312\" w=\"480\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + hint40 + "\"/>\n"
                + "    <Rectangle x=\"300\" y=\"#screen_height-312\" w=\"min(max(#battery_level,0),100)*4.8\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + m.accent + "\"/>\n"
                + "  </Group>\n"
                + "  <Text x=\"540\" y=\"#screen_height-180\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.hintColor + "\" text=\"" + ThemeFullPack.xmlEsc(m.unlockHint) + "\"/>\n"
                + "  <Unlocker name=\"unlocker\" bounceInitSpeed=\"2000\">\n"
                + "    <StartPoint x=\"140\" y=\"#screen_height-380\" w=\"800\" h=\"340\"/>\n"
                + "    <EndPoint x=\"140\" y=\"#screen_height-820\" w=\"800\" h=\"240\"/>\n"
                + "  </Unlocker>\n"
                + "</Lockscreen>\n";
    }

    private static void writeDynamicUnlock(ThemeArchive.Renderer r, ThemeZip outer, ThemeArchive.FullThemeMeta m,
                                           byte[] lockWall, String unlockXml) throws IOException {
        boolean hasFrame = ThemeFullPack.hasAsset(r, "theme/lock_clock_frame.png");
        boolean hasBadge = ThemeFullPack.hasAsset(r, "theme/lock_badge.png");
        boolean hasCharge = ThemeFullPack.hasAsset(r, "theme/lock_charge_icon.png");
        String[] dialKeys = {
                "theme/clock_dial_day.png",
                "theme/clock_hand_hour.png",
                "theme/clock_hand_minute.png",
                "theme/clock_hand_second.png"
        };
        boolean hasDial = true;
        for (String k : dialKeys) {
            if (!ThemeFullPack.hasAsset(r, k)) {
                hasDial = false;
                break;
            }
        }
        requirePut(outer, "unlock/theme.xml", utf8(unlockXml), true);
        requirePut(outer, "unlock/lockscreen/manifest.xml",
                utf8(hwHnLockscreenXml(m, hasFrame, hasBadge, hasCharge, hasDial)), true);
        requirePut(outer, "unlock/lockscreen/lock_bg.jpg", lockWall, false);
        if (hasFrame) {
            requirePut(outer, "unlock/lockscreen/lock_clock_frame.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_clock_frame.png", 640, 260, true), false);
        }
        if (hasBadge) {
            requirePut(outer, "unlock/lockscreen/lock_badge.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_badge.png", 92, 92, true), false);
        }
        if (hasCharge) {
            requirePut(outer, "unlock/lockscreen/lock_charge_icon.png",
                    ThemeFullPack.renderAsset(r, "theme/lock_charge_icon.png", 64, 64, true), false);
        }
        if (hasDial) {
            for (String k : dialKeys) {
                String name = k.substring(k.lastIndexOf('/') + 1);
                requirePut(outer, "unlock/lockscreen/" + name, ThemeFullPack.renderAsset(r, k, 420, 420, true), false);
            }
        }
    }

    private static LinkedHashMap<String, String> hwFrameworkColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String bg = m.surfaceLight;
        String card = m.surfaceCardLight;
        String subbg = ThemeFullPack.blendHex(bg, m.textPrimaryLight, 0.04);
        String pri = m.textPrimaryLight;
        String sec = m.textSecondaryLight;
        String inv = m.surfaceCardLight;
        String toolbarBg = ThemeFullPack.withAlphaHex(card, "F2");
        String appbarE6 = ThemeFullPack.withAlphaHex(card, "E6");
        String barBlur = ThemeFullPack.withAlphaHex(m.surfaceDark, "FE");
        String barBlurLight = ThemeFullPack.withAlphaHex(card, "FE");
        String ctlNorm = ThemeFullPack.withAlphaHex(pri, "19");
        String ctlHover = ThemeFullPack.withAlphaHex(pri, "0C");
        String divH = ThemeFullPack.withAlphaHex(pri, "33");
        String divSub = ThemeFullPack.withAlphaHex(pri, "08");
        String iconE5 = ThemeFullPack.withAlphaHex(pri, "E5");
        String hint99 = ThemeFullPack.withAlphaHex(pri, "99");
        String edge66 = ThemeFullPack.withAlphaHex(pri, "66");
        String icon4D = ThemeFullPack.withAlphaHex(pri, "4D");
        String icon3F = ThemeFullPack.withAlphaHex(pri, "3F");
        String icon33 = ThemeFullPack.withAlphaHex(pri, "33");
        String white33 = ThemeFullPack.withAlphaHex(card, "33");
        String dis0E = ThemeFullPack.withAlphaHex(pri, "0E");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("emui_appbar_bg", card);
        c.put("emui_appbar_subbg", subbg);
        c.put("emui_appbar_bg_blur", barBlur);
        c.put("hwtoolbar_background", appbarE6);
        c.put("emui_toolbar_bg", toolbarBg);
        c.put("emui_toolbar_subbg", subbg);
        c.put("emui_toolbar_bg_blur", barBlur);
        c.put("emui_bottombar_bg", toolbarBg);
        c.put("emui_bottombar_bg_blur", barBlurLight);
        c.put("emui_navigationbar_bg", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("emui_navigationbar_bg_blur", barBlur);
        c.put("navigationbar_emui_light", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("emui_subtab_bg", appbarE6);
        c.put("emui_subtab_bg_blur", barBlur);
        c.put("emui_color_tips_bg", ThemeFullPack.blendHex(m.surfaceDark, card, 0.25));
        c.put("emui_color_bg", bg);
        c.put("emui_control_normal", ctlNorm);
        c.put("emui_control_hover", ctlHover);
        c.put("emui_button_default", ctlHover);
        c.put("emui_inputbox_bg", card);
        c.put("emui_inputbox_subbg", ctlHover);
        c.put("emui_card_panel_bg", ThemeFullPack.withAlphaHex(subbg, "33"));
        c.put("emui_card_bg", card);
        c.put("emui_bottomsheet_bg", subbg);
        c.put("emui_color_divider_horizontal", divH);
        c.put("emui_color_connected", HW_GREEN);
        c.put("emui_accent", acc);
        c.put("editor_cursor_light", acc);
        c.put("editor_drag_ball_outside_light", acc);
        c.put("editor_drag_bar_light", acc);
        c.put("emui_functional_blue", acc);
        c.put("emui_switch_bg_on", acc);
        c.put("hwsubtab_emui_subtab_text_on", acc);
        c.put("emui_subtab_text_on", acc);
        c.put("hwsubtab_indicator_color", acc);
        c.put("emui_subtab_line_on", acc);
        c.put("emui_bottombar_icon_on", acc);
        c.put("emui_bottombar_icon_on_auxcolor_01", ThemeFullPack.withAlphaHex(card, "CC"));
        c.put("emui_bottombar_icon_on_auxcolor_02", ThemeFullPack.withAlphaHex(acc, "99"));
        c.put("emui_bottombar_text_on", acc);
        c.put("emui_control_focused_outline", acc);
        c.put("emui_badge_red", HW_RED);
        c.put("emui_functional_red", HW_RED);
        c.put("emui_color_progress", sec);
        c.put("emui_progress", sec);
        c.put("emui_primary", pri);
        c.put("emui_spinner_icon", iconE5);
        c.put("emui_color_spinner_icon", iconE5);
        c.put("emui_text_primary", pri);
        c.put("emui_appbar_icon", iconE5);
        c.put("emui_appbar_icon_pressed", iconE5);
        c.put("emui_appbar_title", iconE5);
        c.put("emui_toolbar_icon", iconE5);
        c.put("emui_toolbar_icon_actived", acc);
        c.put("emui_toolbar_icon_pressed", iconE5);
        c.put("emui_toolbar_text", iconE5);
        c.put("emui_toolbar_text_actived", acc);
        c.put("emui_toolbar_text_pressed", iconE5);
        c.put("hwsubtab_emui_subtab_text_off", hint99);
        c.put("emui_subtab_text_off", inv);
        c.put("emui_bottombar_icon_off", icon33);
        c.put("emui_bottombar_icon_off_auxcolor_01", icon3F);
        c.put("emui_bottombar_icon_off_auxcolor_02", edge66);
        c.put("emui_bottombar_text_off", hint99);
        c.put("emui_text_hint", hint99);
        c.put("emui_icon_tertiary", icon4D);
        c.put("emui_secondary", hint99);
        c.put("emui_appbar_subtitle", hint99);
        c.put("emui_fastscroll_lable_bg", ThemeFullPack.blendHex(bg, pri, 0.09));
        c.put("emui_color_subbg", subbg);
        c.put("emui_switch_bg_off", white33);
        c.put("switch_track_off_bg_emui", white33);
        c.put("switch_off_disable_emui", dis0E);
        c.put("emui_checkbox_boxedge", edge66);
        c.put("emui_switch_outline_off", edge66);
        c.put("emui_white_bg", white33);
        c.put("emui_dialog_bg_blur", ThemeFullPack.withAlphaHex(subbg, "B8"));
        c.put("emui_dialog_bg", card);
        c.put("emui_toast_bg", ThemeFullPack.blendHex(m.surfaceDark, card, 0.25));
        c.put("emui_color_subheader_divider", divSub);
        c.put("clickeffic_default_color_emui", ctlNorm);
        c.put("emui_color_fg", icon33);
        c.put("emui_color_fg_inverse", inv);
        c.put("emui_color_gray_10", ThemeFullPack.blendHex(m.surfaceDark, card, 0.06));
        c.put("emui_color_gray_7", sec);
        c.put("emui_text_primary_inverse", inv);
        c.put("emui_primary_inverse", inv);
        return c;
    }

    private static LinkedHashMap<String, String> hwSysuiColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("qs_customize_background_color1", ThemeFullPack.withAlphaHex(card, "99"));
        c.put("ripple_drawable_dark_color", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("notification_button_pressed_bg_color", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("notification_background_color_without_alpha", card);
        c.put("edit_line_color", ThemeFullPack.withAlphaHex(pri, "33"));
        c.put("qs_tile_tint_on", m.qsIconActive);
        c.put("emui_control_normal", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("emui_accent", acc);
        c.put("volume_image_color", acc);
        c.put("volume_progress_back_color", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("volume_background_color", ThemeFullPack.withAlphaHex(card, "B8"));
        c.put("volume_background_lower_color", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("volume_unfocus", ThemeFullPack.withAlphaHex(pri, "61"));
        c.put("volume_line_color", ThemeFullPack.withAlphaHex(pri, "61"));
        return c;
    }

    private static LinkedHashMap<String, String> hwLauncherColors(ThemeArchive.FullThemeMeta m,
                                                                  ThemeArchive.DynamicMeta dynMeta) {
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String calDate = (dynMeta != null && dynMeta.calendarDateColor != null && !dynMeta.calendarDateColor.isEmpty())
                ? dynMeta.calendarDateColor : pri;
        String calShadow = (dynMeta != null && dynMeta.calendarShadowColor != null && !dynMeta.calendarShadowColor.isEmpty())
                ? dynMeta.calendarShadowColor : TRANSPARENT;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("folder_background_simple", card);
        c.put("workspace_app_text_color", "#FFFFFFFF");
        c.put("folder_app_text_color", m.folderTextLight);
        c.put("widget_text_color", "#FFFFFFFF");
        c.put("calendar_dynamic_date", calDate);
        c.put("calendar_dynamic", acc);
        c.put("calendar_dynamic_shadow", calShadow);
        c.put("clock_dynamic_icon_color", pri);
        c.put("alphaindexer_pop_text_color", pri);
        c.put("ic_home_checkbox_off_center_color", card);
        c.put("ic_home_checkbox_off_rim_color", pri);
        c.put("drawer_select_letter", acc);
        c.put("emui_card_panel_bg", ThemeFullPack.withAlphaHex(ThemeFullPack.blendHex(m.surfaceLight, pri, 0.08), "33"));
        return c;
    }

    private static LinkedHashMap<String, String> hwContactsColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String accP = m.accentPressed;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String call = m.dialerCallBtn;
        String callSh = ThemeFullPack.withAlphaHex(call, "4D");
        String accSh = ThemeFullPack.withAlphaHex(acc, "4D");
        String toolbarBg = ThemeFullPack.withAlphaHex(card, "F2");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("emui_toolbar_bg", toolbarBg);
        c.put("emui_toolbar_bg_blur", ThemeFullPack.withAlphaHex(m.surfaceDark, "FE"));
        c.put("hwfab_bg", acc);
        c.put("emui_fab_bg_normal", acc);
        c.put("hwfab_pressed", accP);
        c.put("emui_fab_bg_pressed", accP);
        c.put("hwfab_shadow_start", accSh);
        c.put("emui_fab_shadow_start", accSh);
        c.put("hwfab_shadow_end", accSh);
        c.put("emui_fab_shadow_end", accSh);
        c.put("dial_fab_backgrounp", call);
        c.put("dial_fab_backgrounp_pressed", ThemeFullPack.blendHex(call, "#FF000000", 0.14));
        c.put("dial_fab_backgrounp_focue", call);
        c.put("dial_hwfab_shadow_start", callSh);
        c.put("dial_hwfab_shadow_end", callSh);
        c.put("hwfab_icon_start", "#FFFFFFFF");
        c.put("emui_fab_icon_start", "#FFFFFFFF");
        c.put("hwfab_icon_end", "#FFFFFFFF");
        c.put("emui_fab_icon_end", "#FFFFFFFF");
        c.put("contact_svg_icon_base_green_color_a", call);
        c.put("contact_svg_icon_base_grey_color_c", ThemeFullPack.blendHex(m.surfaceLight, pri, 0.16));
        c.put("bottom_tab_bg", toolbarBg);
        c.put("tips_and_divider_color", ThemeFullPack.withAlphaHex(pri, "0C"));
        c.put("hwsubtab_emui_color_bg", ThemeFullPack.withAlphaHex(card, "00"));
        c.put("editor_default_avatar_element_icon", ThemeFullPack.withAlphaHex(card, "E5"));
        c.put("hwsubtab_emui_subtab_text_on", acc);
        c.put("hwsubtab_indicator_color", acc);
        c.put("hwsubtab_emui_subtab_text_off", ThemeFullPack.withAlphaHex(pri, "99"));
        c.put("background_change", "#00000002");
        c.put("hicall_recent_call_type_image", ThemeFullPack.withAlphaHex(card, "66"));
        c.put("hwdotspageindicator_emui_gray_3", ThemeFullPack.withAlphaHex(pri, "99"));
        c.put("emui_accent", acc);
        c.put("emui_functional_blue", acc);
        c.put("emui_text_primary", pri);
        c.put("familyname_overlay_list_divider", ThemeFullPack.withAlphaHex(pri, "33"));
        c.put("divider_color", ThemeFullPack.withAlphaHex(pri, "33"));
        c.put("contacts_header_background", TRANSPARENT);
        return c;
    }

    private static LinkedHashMap<String, String> hwMmsColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String outBg = m.mmsBubbleOut;
        String outTxt = m.mmsBubbleOutText;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("fab_new_message_bg_press", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("color_gray_one", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("message_editor_background", card);
        c.put("ic_switchsimcard_forecard_rcs_bg_color", acc);
        c.put("ic_switchsimcard_forecard_sms_bg_color", outBg);
        c.put("mms_color_primary_dark", card);
        c.put("messaeg_pop_text_color_send_sms_theme_adapter", outTxt);
        c.put("encrypt_pop_send_text_color", outTxt);
        c.put("messaeg_pop_text_color_send_rcs_theme_adapter", outTxt);
        c.put("message_pop_send_bg_color", outBg);
        c.put("duoqu_rcs_url_bg_color", card);
        return c;
    }

    private static LinkedHashMap<String, String> hwIncalluiColors(ThemeArchive.FullThemeMeta m) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("decline_normal_color", HW_RED);
        c.put("answer_nornal_color", m.dialerCallBtn);
        c.put("btn_redial_color_press", ThemeFullPack.withAlphaHex("#FFFFFFFF", "33"));
        return c;
    }

    private static LinkedHashMap<String, String> hwIncalluiHwextColors(ThemeArchive.FullThemeMeta m) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("emui_color_fg_inverse", m.surfaceCardLight);
        c.put("emui_primary_inverse", m.surfaceCardLight);
        return c;
    }

    static int writeHuawei(ThemeArchive.Renderer r, ThemeZip outer, ThemeArchive.FullThemeMeta m,
                           ThemeArchive.DynamicMeta dynMeta, File tempDir,
                           BooleanSupplier cancelled) throws IOException {
        String var = m.styleVariant;
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String bg = m.surfaceLight;
        String pri = m.textPrimaryLight;
        String border = ThemeFullPack.blendHex(bg, pri, 0.14);
        byte[] fwXml = utf8(ThemeFullPack.colorXml("resources", hwFrameworkColors(m)));

        byte[] homePreview = ThemeFullPack.renderFullPreviewBytes(r, "home", 1080, 2160, false);
        byte[] lockPreview = ThemeFullPack.renderFullPreviewBytes(r, "lock", 1080, 2160, false);
        byte[] landPreview = ThemeFullPack.renderFullPreviewBytes(r, "land", 2560, 1600, false);
        byte[] landWall = ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LAND, 2560, 1600, false);
        byte[] lockWall = ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LOCK, 1080, 2160, false);
        requirePut(outer, "wallpaper/home_wallpaper_0.jpg", ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_HOME_LIGHT, 2160, 2160, false), false);
        requirePut(outer, "wallpaper/unlock_wallpaper_0.jpg", lockWall, false);
        requirePut(outer, "wallpaper-tablet/home_wallpaper_0.jpg", landWall, false);
        requirePut(outer, "wallpaper-tablet/unlock_wallpaper_0.jpg", landWall, false);
        requirePut(outer, "wallpaper-foldable/home_wallpaper_0.jpg", landWall, false);
        requirePut(outer, "wallpaper-foldable/unlock_wallpaper_0.jpg", landWall, false);
        writeDynamicUnlock(r, outer, m, lockWall, hwUnlockXml());

        requirePut(outer, "preview/cover.jpg", ThemeFullPack.renderFullPreviewBytes(r, "home", 1080, 1920, false), false);
        requirePut(outer, "preview/icon_small.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons", 510, 340, false), false);
        requirePut(outer, "preview/icon_small_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons", 640, 640, false), false);
        requirePut(outer, "preview/preview_icons_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_icons_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
        requirePut(outer, "preview/preview_unlock_0.jpg", lockPreview, false);
        requirePut(outer, "preview/preview_widget_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_widget_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
        requirePut(outer, "preview/preview_land_icons_0.jpg", landPreview, false);
        requirePut(outer, "preview/preview_land_unlock_0.jpg", landWall, false);
        requirePut(outer, "preview/preview_land_widget_0.jpg", landPreview, false);

        int modules = 0;
        boolean hasThumb = ThemeFullPack.hasAsset(r, "theme/seek_thumb.png");

        // 1. framework-res-hwext
        LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
        fw.put("theme.xml", fwXml);
        fw.put("res/drawable-xxhdpi/background_emui.9.png", ThemeFullPack.renderSolidNinePatchPair(10, 10, bg, null, null)[1]);
        fw.put("res/drawable-xxhdpi/bg_edittext_item.9.png", ThemeFullPack.renderCardNinePatchPair(154, 129, card, border, 18, var, 2, 16, 12)[1]);
        fw.put("res/drawable-xxhdpi/spinner_menu_background.9.png", ThemeFullPack.renderCardNinePatchPair(154, 129, card, border, 20, var, 2, 16, 12)[1]);

        // 2. com.android.systemui
        LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
        sysui.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hwSysuiColors(m))));
        sysui.put("framework-res-hwext/theme.xml", fwXml);
        if (hasThumb) {
            byte[] thumb120 = ThemeFullPack.renderAsset(r, "theme/seek_thumb.png", 120, 120, true);
            fw.put("res/drawable-xxhdpi/scrubber_control_normal_emui.png", thumb120);
            fw.put("res/drawable-xxhdpi/scrubber_control_pressed_emui.png", thumb120);
            sysui.put("res/drawable-xxhdpi/hwseekbar_slider_thumb_normal_emui.png", thumb120);
            sysui.put("res/drawable-xxhdpi/hwseekbar_slider_thumb_pressed_emui.png", thumb120);
            sysui.put("res/drawable-xxhdpi/ic_seekbar_thumb.png", ThemeFullPack.renderAsset(r, "theme/seek_thumb.png", 96, 96, true));
        }
        ThemeFullPack.putNestedZip(outer, "framework-res-hwext", tempDir, fw, cancelled);
        modules++;
        ThemeFullPack.putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
        modules++;

        // 3. com.huawei.android.launcher
        LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
        launcher.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hwLauncherColors(m, dynMeta))));
        launcher.put("framework-res-hwext/theme.xml", fwXml);
        launcher.put("res/drawable-xxhdpi/ic_mark.9.png", ThemeFullPack.renderCardNinePatchPair(54, 54, acc, card, 20, var, 2, 6, 6)[1]);
        ThemeFullPack.putNestedZip(outer, "com.huawei.android.launcher", tempDir, launcher, cancelled);
        modules++;

        // 4. com.android.contacts
        LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
        contacts.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hwContactsColors(m))));
        contacts.put("framework-res-hwext/theme.xml", fwXml);
        contacts.put("res/drawable-xxhdpi/dialpad_background_drawable.9.png", ThemeFullPack.renderSolidNinePatchPair(12, 12, m.dialerBgLight, null, null)[1]);
        contacts.put("res/drawable-xxhdpi/profile_simple_card_background.9.png", ThemeFullPack.renderCardNinePatchPair(256, 256, card, border, 28, var, 2, 20, 20)[1]);
        ThemeFullPack.putNestedZip(outer, "com.android.contacts", tempDir, contacts, cancelled);
        modules++;

        // 5. com.android.mms
        byte[] bubIn9 = ThemeFullPack.renderCardNinePatchPair(161, 103, m.mmsBubbleInLight, border, 24, var, 2, 20, 14)[1];
        byte[] bubOut9 = ThemeFullPack.renderCardNinePatchPair(161, 103, m.mmsBubbleOut, ThemeFullPack.blendHex(m.mmsBubbleOut, "#FF000000", 0.12), 24, var, 2, 20, 14)[1];
        LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
        mms.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hwMmsColors(m))));
        mms.put("framework-res-hwext/theme.xml", fwXml);
        mms.put("res/drawable-xxhdpi/message_pop_incoming_bg.9.png", bubIn9);
        mms.put("res/drawable-xxhdpi/message_pop_send_bg.9.png", bubOut9);
        mms.put("res/drawable-xxhdpi/message_pop_rcs_send_bg.9.png", bubOut9);
        ThemeFullPack.putNestedZip(outer, "com.android.mms", tempDir, mms, cancelled);
        modules++;

        // 6. com.android.incallui
        LinkedHashMap<String, byte[]> incall = new LinkedHashMap<>();
        incall.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hwIncalluiColors(m))));
        incall.put("framework-res-hwext/theme.xml", utf8(ThemeFullPack.colorXml("resources", hwIncalluiHwextColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.android.incallui", tempDir, incall, cancelled);
        modules++;
        return modules;
    }

    private static LinkedHashMap<String, String> hnFrameworkColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String bg = m.surfaceLight;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String inv = card;
        String subbg = ThemeFullPack.blendHex(bg, pri, 0.06);
        String toolbarBg = ThemeFullPack.withAlphaHex(card, "F2");
        String barBlur = ThemeFullPack.withAlphaHex(card, "FE");
        String priE6 = ThemeFullPack.withAlphaHex(pri, "E6");
        String hint99 = ThemeFullPack.withAlphaHex(pri, "99");
        String ctl19 = ThemeFullPack.withAlphaHex(pri, "19");
        String div33 = ThemeFullPack.withAlphaHex(pri, "33");
        String edge4D = ThemeFullPack.withAlphaHex(pri, "4D");
        String click0C = ThemeFullPack.withAlphaHex(pri, "0C");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("magic_appbar_bg", TRANSPARENT);
        c.put("magic_appbar_bg_blur", TRANSPARENT);
        c.put("hwtoolbar_background", TRANSPARENT);
        c.put("magic_toolbar_bg", toolbarBg);
        c.put("magic_toolbar_bg_blur", barBlur);
        c.put("magic_navigationbar_bg", toolbarBg);
        c.put("magic_navigationbar_bg_blur", barBlur);
        c.put("navigationbar_magic_light", toolbarBg);
        c.put("magic_subtab_bg", TRANSPARENT);
        c.put("magic_subtab_bg_blur", TRANSPARENT);
        c.put("magic_color_tips_bg", toolbarBg);
        c.put("magic_color_bg", TRANSPARENT);
        c.put("magic_control_normal", ctl19);
        c.put("magic_color_divider_horizontal", div33);
        c.put("magic_color_connected", HN_GREEN);
        c.put("magic_accent", acc);
        c.put("magic_functional_blue", acc);
        c.put("magic_switch_bg_on", acc);
        c.put("magic_functional_red", HN_RED);
        c.put("magic_progress", acc);
        c.put("hwsubtab_magic_subtab_text_on", acc);
        c.put("magic_subtab_text_on", acc);
        c.put("hwsubtab_indicator_color", acc);
        c.put("magic_subtab_line_on", acc);
        c.put("magic_bottombar_icon_on", acc);
        c.put("magic_bottombar_text_on", acc);
        c.put("magic_primary", priE6);
        c.put("magic_spinner_icon", pri);
        c.put("magic_color_spinner_icon", pri);
        c.put("magic_text_primary", priE6);
        c.put("magic_appbar_icon", priE6);
        c.put("magic_appbar_icon_pressed", priE6);
        c.put("magic_appbar_title", priE6);
        c.put("magic_toolbar_icon", priE6);
        c.put("magic_toolbar_icon_actived", acc);
        c.put("magic_toolbar_icon_pressed", priE6);
        c.put("magic_toolbar_text", priE6);
        c.put("magic_toolbar_text_actived", acc);
        c.put("magic_toolbar_text_pressed", priE6);
        c.put("hwsubtab_magic_subtab_text_off", priE6);
        c.put("magic_subtab_text_off", priE6);
        c.put("magic_bottombar_icon_off", priE6);
        c.put("magic_bottombar_text_off", priE6);
        c.put("magic_text_hint", hint99);
        c.put("magic_icon_tertiary", priE6);
        c.put("magic_secondary", priE6);
        c.put("magic_appbar_subtitle", priE6);
        c.put("magic_fastscroll_lable_bg", ctl19);
        c.put("switch_track_off_bg_magic", ctl19);
        c.put("switch_off_disable_magic", ctl19);
        c.put("magic_checkbox_boxedge", edge4D);
        c.put("magic_switch_outline_off", edge4D);
        c.put("magic_switch_bg_off", ctl19);
        c.put("magic_white_bg", ctl19);
        c.put("magic_dialog_bg_blur", ThemeFullPack.withAlphaHex(card, "B8"));
        c.put("magic_dialog_bg", card);
        c.put("magic_toast_bg", subbg);
        c.put("magic_color_subheader_divider", div33);
        c.put("clickeffic_default_color_magic", click0C);
        c.put("magic_color_fg", pri);
        c.put("magic_color_fg_inverse", inv);
        c.put("magic_color_gray_10", priE6);
        c.put("magic_color_gray_7", priE6);
        c.put("magic_text_primary_inverse", inv);
        c.put("magic_primary_inverse", inv);
        c.put("magic_listcard_bg_translucent", card);
        return c;
    }

    private static LinkedHashMap<String, String> hnSysuiColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String trackOff = ThemeFullPack.blendHex(m.surfaceLight, pri, 0.10);
        String ctrl3 = ThemeFullPack.blendHex(m.surfaceLight, pri, 0.30);
        String blurB8 = ThemeFullPack.withAlphaHex(card, "B8");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("qs_customize_background_color1", blurB8);
        c.put("qs_tile_icon_color", ThemeFullPack.withAlphaHex(pri, "99"));
        c.put("control_main_color", card);
        c.put("ripple_drawable_dark_color", ThemeFullPack.withAlphaHex(ThemeFullPack.blendHex(m.surfaceLight, pri, 0.15), "80"));
        c.put("notification_button_pressed_bg_color", ThemeFullPack.withAlphaHex(pri, "0D"));
        c.put("qs_tile_tint_on", m.qsIconActive);
        c.put("volume_image_color", acc);
        c.put("notification_background_color_without_alpha", card);
        c.put("volume_progress_back_color", ThemeFullPack.withAlphaHex(pri, "19"));
        c.put("volume_background_color", blurB8);
        c.put("volume_background_lower_color", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("volume_unfocus", ThemeFullPack.withAlphaHex(pri, "61"));
        c.put("volume_line_color", ThemeFullPack.withAlphaHex(pri, "61"));
        c.put("magic_color_bg", ThemeFullPack.withAlphaHex(pri, "4D"));
        c.put("magic_control_normal_3", ctrl3);
        c.put("magic_accent", acc);
        c.put("hwswitch_off_track_bg", trackOff);
        c.put("switch_track_off_bg_magic", trackOff);
        c.put("switch_off_disable_magic", ThemeFullPack.withAlphaHex(pri, "0E"));
        c.put("magic_color_quaternary", pri);
        c.put("hnnotification_icon_color", pri);
        c.put("hnnotification_accent", acc);
        c.put("panel_slider_blur_mask", blurB8);
        c.put("panel_slider_no_blur_color", card);
        c.put("hnnotification_brightness_icon_color", pri);
        c.put("hnnotification_brightness_slider_color", ThemeFullPack.withAlphaHex(pri, "4D"));
        c.put("icon_volume_dialog_color", pri);
        c.put("volume_slider_background_color", blurB8);
        c.put("bg_slider_noblur_second", blurB8);
        c.put("magic_color_text_primary", pri);
        c.put("magic_color_secondary", pri);
        c.put("magic_activated", acc);
        c.put("magic_functional_blue", acc);
        c.put("magic_launchercard_public_color_text_secondary", pri);
        c.put("magic_launchercard_public_btn_bg", acc);
        c.put("magic_control_normal", ThemeFullPack.withAlphaHex(pri, "99"));
        c.put("hnnotification_default_color", card);
        c.put("magic_listcard_bg_translucent", card);
        c.put("custom_tile_bg_without_blur", ThemeFullPack.withAlphaHex(card, "80"));
        c.put("magic_color_fg", pri);
        return c;
    }

    private static LinkedHashMap<String, String> hnLauncherColors(ThemeArchive.FullThemeMeta m,
                                                                  ThemeArchive.DynamicMeta dynMeta) {
        String acc = m.accent;
        String card = m.surfaceCardLight;
        String dkCard = m.surfaceCardDark;
        String pri = m.textPrimaryLight;
        String trackOff = ThemeFullPack.blendHex(m.surfaceLight, pri, 0.10);
        String ctrl3 = ThemeFullPack.blendHex(m.surfaceLight, pri, 0.30);
        String blurLight = ThemeFullPack.withAlphaHex(card, "85");
        String blurDark = ThemeFullPack.withAlphaHex(dkCard, "85");
        String calDate = (dynMeta != null && dynMeta.calendarDateColor != null && !dynMeta.calendarDateColor.isEmpty())
                ? dynMeta.calendarDateColor : acc;
        String calShadow = (dynMeta != null && dynMeta.calendarShadowColor != null && !dynMeta.calendarShadowColor.isEmpty())
                ? dynMeta.calendarShadowColor : TRANSPARENT;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("folder_background_simple", card);
        c.put("widget_text_color", "#FFFFFFFF");
        c.put("calendar_dynamic_date", calDate);
        c.put("calendar_dynamic", pri);
        c.put("calendar_dynamic_shadow", calShadow);
        c.put("clock_dynamic_icon_color", pri);
        c.put("alphaindexer_pop_text_color", pri);
        c.put("ic_home_checkbox_off_center_color", card);
        c.put("ic_home_checkbox_off_rim_color", pri);
        c.put("drawer_select_letter", acc);
        c.put("magic_activated", acc);
        c.put("magic_color_quaternary", pri);
        c.put("magic_color_bg", ThemeFullPack.withAlphaHex(pri, "4D"));
        c.put("magic_control_normal_3", ctrl3);
        c.put("magic_accent", acc);
        c.put("hwswitch_off_track_bg", trackOff);
        c.put("switch_track_off_bg_magic", trackOff);
        c.put("switch_off_disable_magic", ThemeFullPack.withAlphaHex(pri, "0E"));
        c.put("magic_color_fg_inverse", "#FFFFFFFF");
        c.put("magic_listcard_bg_translucent", card);
        c.put("magic_dialog_alert_button_text", ThemeFullPack.withAlphaHex(pri, "CC"));
        c.put("app_card_bg_color_blur", blurLight);
        c.put("app_card_bg_color_blur_light", blurLight);
        c.put("app_card_bg_color_blur_night", blurDark);
        c.put("dock_background_blur_color", blurLight);
        c.put("app_card_round_default_color", blurLight);
        c.put("magic_toolbar_bg", ThemeFullPack.withAlphaHex(card, "F2"));
        return c;
    }

    private static LinkedHashMap<String, String> hnContactsColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String accP = m.accentPressed;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String call = m.dialerCallBtn;
        String sh = ThemeFullPack.withAlphaHex(pri, "4D");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("hwfab_bg", acc);
        c.put("emui_fab_bg_normal", acc);
        c.put("hwfab_pressed", accP);
        c.put("emui_fab_bg_pressed", accP);
        c.put("hwfab_shadow_start", sh);
        c.put("emui_fab_shadow_start", sh);
        c.put("hwfab_shadow_end", sh);
        c.put("emui_fab_shadow_end", sh);
        c.put("dial_fab_backgrounp", call);
        c.put("dial_fab_backgrounp_pressed", ThemeFullPack.blendHex(call, "#FF000000", 0.14));
        c.put("dial_fab_backgrounp_focue", call);
        c.put("dial_hwfab_shadow_start", ThemeFullPack.withAlphaHex(call, "4D"));
        c.put("dial_hwfab_shadow_end", ThemeFullPack.withAlphaHex(call, "4D"));
        c.put("hwfab_icon_start", "#FFFFFFFF");
        c.put("emui_fab_icon_start", "#FFFFFFFF");
        c.put("hwfab_icon_end", "#FFFFFFFF");
        c.put("emui_fab_icon_end", "#FFFFFFFF");
        c.put("contact_svg_icon_base_green_color_a", call);
        c.put("contact_svg_icon_base_grey_color_c", ThemeFullPack.blendHex(m.surfaceLight, pri, 0.16));
        c.put("bottom_tab_bg", card);
        c.put("tips_and_divider_color", ThemeFullPack.withAlphaHex(pri, "0C"));
        c.put("hwsubtab_emui_color_bg", TRANSPARENT);
        c.put("editor_default_avatar_element_icon", ThemeFullPack.withAlphaHex(card, "99"));
        c.put("hwsubtab_emui_subtab_text_on", acc);
        c.put("hwsubtab_indicator_color", acc);
        c.put("hwsubtab_emui_subtab_text_off", pri);
        c.put("background_change", "#00000002");
        c.put("hicall_recent_call_type_image", "#FFFFFFFF");
        c.put("magic_accent", acc);
        c.put("magic_toolbar_bg", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("magic_listcard_bg_translucent", card);
        c.put("magic_bottombar_icon_on", acc);
        c.put("magic_bottombar_text_on", acc);
        c.put("magic_bottombar_icon_off", pri);
        c.put("magic_bottombar_text_off", pri);
        return c;
    }

    private static LinkedHashMap<String, String> hnMmsColors(ThemeArchive.FullThemeMeta m) {
        String acc = m.accent;
        String accP = m.accentPressed;
        String card = m.surfaceCardLight;
        String pri = m.textPrimaryLight;
        String outBg = m.mmsBubbleOut;
        String outTxt = m.mmsBubbleOutText;
        String trackOff = ThemeFullPack.blendHex(m.surfaceLight, pri, 0.10);
        String sh = ThemeFullPack.withAlphaHex(pri, "4D");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("fab_new_message_bg_press", ThemeFullPack.withAlphaHex(pri, "1A"));
        c.put("color_gray_one", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("message_editor_background", ThemeFullPack.withAlphaHex(pri, "0D"));
        c.put("ic_switchsimcard_forecard_rcs_bg_color", acc);
        c.put("ic_switchsimcard_forecard_sms_bg_color", outBg);
        c.put("mms_color_primary_dark", card);
        c.put("messaeg_pop_text_color_send_sms_theme_adapter", outTxt);
        c.put("encrypt_pop_send_text_color", outTxt);
        c.put("messaeg_pop_text_color_send_rcs_theme_adapter", outTxt);
        c.put("message_pop_send_bg_color", outBg);
        c.put("duoqu_rcs_url_bg_color", card);
        c.put("magic_fab_icon_start", "#FFFFFFFF");
        c.put("magic_fab_icon_end", "#FFFFFFFF");
        c.put("magic_fab_bg_normal", acc);
        c.put("magic_fab_bg_pressed", accP);
        c.put("magic_fab_shadow_start", sh);
        c.put("magic_fab_shadow_end", sh);
        c.put("hwfab_shadow_start", sh);
        c.put("hwfab_shadow_end", sh);
        c.put("magic_color_4_translucent", outBg);
        c.put("magic_primary", pri);
        c.put("magic_color_primary", pri);
        c.put("magic_bottombar_text_off", pri);
        c.put("magic_functional_blue", acc);
        c.put("magic_card_bg_2", ThemeFullPack.withAlphaHex(card, "F2"));
        c.put("magic_color_secondary", pri);
        c.put("magic_color_bg", TRANSPARENT);
        c.put("magic_control_normal_3", ThemeFullPack.blendHex(m.surfaceLight, pri, 0.30));
        c.put("magic_accent", acc);
        c.put("hwswitch_off_track_bg", trackOff);
        c.put("switch_track_off_bg_magic", trackOff);
        c.put("switch_off_disable_magic", ThemeFullPack.withAlphaHex(pri, "0E"));
        c.put("magic_color_quaternary", ThemeFullPack.withAlphaHex(pri, "33"));
        c.put("magic_bottombar_icon_off", pri);
        c.put("magic_color_bg_cardview", TRANSPARENT);
        c.put("magic_functional_red", HN_RED);
        c.put("hwfab_icon_start", "#FFFFFFFF");
        c.put("hwfab_icon_end", "#FFFFFFFF");
        c.put("hwfab_bg", acc);
        c.put("magic_color_primary_translucent", card);
        c.put("magic_listcard_bg_translucent", card);
        c.put("magic_color_fg", pri);
        c.put("magic_gray_2", card);
        c.put("magic_toolbar_bg", ThemeFullPack.withAlphaHex(card, "F2"));
        return c;
    }

    private static LinkedHashMap<String, String> hnIncalluiColors(ThemeArchive.FullThemeMeta m) {
        String call = m.dialerCallBtn;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("decline_normal_color", HN_RED);
        c.put("answer_nornal_color", call);
        c.put("btn_redial_color_press", ThemeFullPack.withAlphaHex("#FFFFFFFF", "33"));
        c.put("magic_color_handup_translucent", HN_RED);
        c.put("magic_color_connected_translucent", call);
        c.put("magic_color_8_600_dark", ThemeFullPack.withAlphaHex(HN_RED, "E6"));
        c.put("magic_color_4_500_dark", ThemeFullPack.withAlphaHex(call, "E6"));
        c.put("magic_listcard_bg_translucent", m.surfaceCardLight);
        return c;
    }

    private static LinkedHashMap<String, String> hnIncalluiHnextColors(ThemeArchive.FullThemeMeta m) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("magic_color_fg_inverse", m.surfaceCardLight);
        c.put("magic_primary_inverse", m.surfaceCardLight);
        return c;
    }

    private static LinkedHashMap<String, String> hnFilemanagerColors(ThemeArchive.FullThemeMeta m) {
        String dk = m.surfaceDark;
        String dkCard = m.surfaceCardDark;
        String txtD = m.textPrimaryDark;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("widget_big_card_start", ThemeFullPack.blendHex(dkCard, txtD, 0.08));
        c.put("widget_big_card_end", dkCard);
        c.put("widget_small_card_item", ThemeFullPack.withAlphaHex(dk, "61"));
        c.put("widget_source_name", ThemeFullPack.withAlphaHex(txtD, "DB"));
        c.put("widget_lock_text_color", ThemeFullPack.withAlphaHex(txtD, "99"));
        c.put("widget_file_icon", m.accentSecondary);
        return c;
    }

    private static LinkedHashMap<String, String> hnDeskclockColors(ThemeArchive.FullThemeMeta m) {
        String txtD = m.textPrimaryDark;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("card_city_color", txtD);
        c.put("card_date_color", ThemeFullPack.withAlphaHex(txtD, "99"));
        return c;
    }

    private static LinkedHashMap<String, String> hnCalendarColors(ThemeArchive.FullThemeMeta m) {
        String dk = m.surfaceDark;
        String dkCard = m.surfaceCardDark;
        String txtD = m.textPrimaryDark;
        String acc = m.accent;
        String sec = m.accentSecondary;
        String lightAcc = ThemeFullPack.blendHex(txtD, acc, 0.22);
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("card_bg_start_custom_theme", ThemeFullPack.blendHex(dkCard, txtD, 0.06));
        c.put("card_bg_end_custom_theme", dkCard);
        c.put("magic_color_text_primary_custom_theme", ThemeFullPack.withAlphaHex(txtD, "DB"));
        c.put("magic_color_text_secondary_custom_theme", ThemeFullPack.withAlphaHex(txtD, "99"));
        c.put("magic_color_text_tertiary_custom_theme", ThemeFullPack.withAlphaHex(txtD, "61"));
        c.put("magic_accent_custom_theme", lightAcc);
        c.put("magic_text_primary_inverse_custom_theme", dk);
        c.put("holiday_text_custom_theme", sec);
        c.put("magic_functional_blue_custom_theme", acc);
        c.put("magic_button_default_custom_theme", ThemeFullPack.withAlphaHex(txtD, "19"));
        c.put("card_calendar_icon_color_custom_theme", dk);
        c.put("card_calendar_bg_color_custom_theme", lightAcc);
        c.put("magic_activated_custom_theme", acc);
        c.put("magic_color_divider_horizontal_custom_theme", ThemeFullPack.withAlphaHex(txtD, "33"));
        c.put("magic_color_bg_custom_theme", dk);
        c.put("desktop_card_bg_gradient_start_custom_theme", dkCard);
        c.put("desktop_card_bg_gradient_end_custom_theme", ThemeFullPack.blendHex(dkCard, txtD, 0.06));
        return c;
    }

    private static LinkedHashMap<String, String> hnNotepadColors(ThemeArchive.FullThemeMeta m) {
        String dk = m.surfaceDark;
        String dkCard = m.surfaceCardDark;
        String txtD = m.textPrimaryDark;
        String acc = m.accent;
        String headEnd = ThemeFullPack.blendHex(acc, m.accentSecondary, 0.35);
        String rowDot = ThemeFullPack.blendHex(dkCard, txtD, 0.32);
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("magic_launchercard_public_bg_color_start", ThemeFullPack.blendHex(dkCard, txtD, 0.06));
        c.put("magic_launchercard_public_bg_color_end", dkCard);
        c.put("widget_head_color_start", acc);
        c.put("widget_head_color_end", headEnd);
        c.put("widget_head_title_color", ThemeFullPack.withAlphaHex(m.qsIconActive, "E5"));
        c.put("magic_launchercard_public_color_text_primary", ThemeFullPack.withAlphaHex(txtD, "DB"));
        c.put("magic_launchercard_public_color_text_secondary", ThemeFullPack.withAlphaHex(txtD, "99"));
        c.put("widget_head_circle", ThemeFullPack.withAlphaHex(m.qsIconActive, "61"));
        c.put("widget_note_add_magic_primary_inverse", ThemeFullPack.withAlphaHex(m.textPrimaryLight, "E5"));
        c.put("widget_line_color", ThemeFullPack.withAlphaHex(txtD, "1F"));
        c.put("widget_row_circle", rowDot);
        c.put("widget_row_circle_shadow", rowDot);
        c.put("widget_app_lock_magic_primary", ThemeFullPack.withAlphaHex(txtD, "33"));
        c.put("widget_edit_card_magic_color_bg", dk);
        c.put("widget_edit_card_item_press_bg", ThemeFullPack.withAlphaHex(txtD, "19"));
        return c;
    }

    private static LinkedHashMap<String, String> hnNotificationColors(ThemeArchive.FullThemeMeta m) {
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("hnnotification_center_theme_color", m.accent);
        return c;
    }

    static int writeHonor(ThemeArchive.Renderer r, ThemeZip outer, ThemeArchive.FullThemeMeta m,
                          ThemeArchive.DynamicMeta dynMeta, File tempDir,
                          BooleanSupplier cancelled) throws IOException {
        String var = m.styleVariant;
        String bgL = m.surfaceLight;
        String bgD = m.surfaceDark;
        String cardL = m.surfaceCardLight;
        String cardD = m.surfaceCardDark;
        String borderL = ThemeFullPack.blendHex(bgL, m.textPrimaryLight, 0.14);
        String borderD = ThemeFullPack.blendHex(bgD, m.textPrimaryDark, 0.18);
        byte[] hnextXml = utf8(ThemeFullPack.colorXml("resources", hnFrameworkColors(m)));

        byte[] homePreview = ThemeFullPack.renderFullPreviewBytes(r, "home", 1080, 2160, false);
        byte[] lockPreview = ThemeFullPack.renderFullPreviewBytes(r, "lock", 1080, 2160, false);
        byte[] landPreview = ThemeFullPack.renderFullPreviewBytes(r, "land", 2560, 1600, false);
        byte[] lockWall = ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LOCK, 1080, 2160, false);
        requirePut(outer, "wallpaper/home_wallpaper_0.jpg", ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_HOME_LIGHT, 2160, 2160, false), false);
        requirePut(outer, "wallpaper/unlock_wallpaper_0.jpg", lockWall, false);
        writeDynamicUnlock(r, outer, m, lockWall, hnUnlockXml());

        requirePut(outer, "preview/cover.jpg", ThemeFullPack.renderFullPreviewBytes(r, "home", 1080, 1920, false), false);
        requirePut(outer, "preview/icon_small.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons", 510, 345, false), false);
        requirePut(outer, "preview/icon_small_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons", 640, 640, false), false);
        requirePut(outer, "preview/preview_icons_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_icons_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
        requirePut(outer, "preview/preview_unlock_0.jpg", lockPreview, false);
        requirePut(outer, "preview/preview_widget_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_widget_1.jpg", ThemeFullPack.renderFullPreviewBytes(r, "icons2", 1080, 2160, false), false);
        requirePut(outer, "preview/preview_land_icons_0.jpg", landPreview, false);
        requirePut(outer, "preview/preview_land_unlock_0.jpg", ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LAND, 2560, 1600, false), false);
        requirePut(outer, "preview/preview_land_widget_0.jpg", landPreview, false);

        int modules = 0;
        // 1. framework-res-hnext
        LinkedHashMap<String, byte[]> fw = new LinkedHashMap<>();
        fw.put("theme.xml", hnextXml);
        fw.put("res/drawable-xxhdpi/background_magic.9.png", ThemeFullPack.renderSolidNinePatchPair(12, 12, bgL, null, null)[1]);
        fw.put("res/drawable-night-xxhdpi/background_magic.9.png", ThemeFullPack.renderSolidNinePatchPair(12, 12, bgD, null, null)[1]);
        ThemeFullPack.putNestedZip(outer, "framework-res-hnext", tempDir, fw, cancelled);
        modules++;

        // 2. com.android.systemui
        LinkedHashMap<String, byte[]> sysui = new LinkedHashMap<>();
        sysui.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnSysuiColors(m))));
        sysui.put("framework-res-hnext/theme.xml", hnextXml);
        sysui.put("res/drawable-xxhdpi/volume_popup.9.png", ThemeFullPack.renderCardNinePatchPair(120, 120, cardL, borderL, 28, var, 2, 16, 16)[1]);
        sysui.put("res/drawable-night-xxhdpi/volume_popup.9.png", ThemeFullPack.renderCardNinePatchPair(120, 120, cardD, borderD, 28, var, 2, 16, 16)[1]);
        if (ThemeFullPack.hasAsset(r, "theme/seek_thumb.png")) {
            sysui.put("res/drawable-xxhdpi/ic_seekbar_thumb.png", ThemeFullPack.renderAsset(r, "theme/seek_thumb.png", 96, 96, true));
        }
        ThemeFullPack.putNestedZip(outer, "com.android.systemui", tempDir, sysui, cancelled);
        modules++;

        // 3. com.hihonor.android.launcher
        LinkedHashMap<String, byte[]> launcher = new LinkedHashMap<>();
        launcher.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnLauncherColors(m, dynMeta))));
        launcher.put("framework-res-hnext/theme.xml", hnextXml);
        ThemeFullPack.putNestedZip(outer, "com.hihonor.android.launcher", tempDir, launcher, cancelled);
        modules++;

        // 4. com.hihonor.contacts
        LinkedHashMap<String, byte[]> contacts = new LinkedHashMap<>();
        contacts.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnContactsColors(m))));
        contacts.put("framework-res-hnext/theme.xml", hnextXml);
        contacts.put("res/drawable-xxhdpi/dialpad_background_drawable.9.png", ThemeFullPack.renderSolidNinePatchPair(12, 12, m.dialerBgLight, null, null)[1]);
        contacts.put("res/drawable-night-xxhdpi/dialpad_background_drawable.9.png", ThemeFullPack.renderSolidNinePatchPair(12, 12, m.dialerBgDark, null, null)[1]);
        ThemeFullPack.putNestedZip(outer, "com.hihonor.contacts", tempDir, contacts, cancelled);
        modules++;

        // 5. com.hihonor.mms
        byte[] bubInL = ThemeFullPack.renderCardNinePatchPair(161, 103, m.mmsBubbleInLight, borderL, 24, var, 2, 20, 14)[1];
        byte[] bubInD = ThemeFullPack.renderCardNinePatchPair(161, 103, m.mmsBubbleInDark, borderD, 24, var, 2, 20, 14)[1];
        byte[] bubOut = ThemeFullPack.renderCardNinePatchPair(161, 103, m.mmsBubbleOut, ThemeFullPack.blendHex(m.mmsBubbleOut, "#FF000000", 0.12), 24, var, 2, 20, 14)[1];
        LinkedHashMap<String, byte[]> mms = new LinkedHashMap<>();
        mms.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnMmsColors(m))));
        mms.put("framework-res-hnext/theme.xml", hnextXml);
        mms.put("res/drawable-xxhdpi/message_pop_incoming_bg.9.png", bubInL);
        mms.put("res/drawable-night-xxhdpi/message_pop_incoming_bg.9.png", bubInD);
        mms.put("res/drawable-xxhdpi/message_pop_send_bg.9.png", bubOut);
        mms.put("res/drawable-night-xxhdpi/message_pop_send_bg.9.png", bubOut);
        ThemeFullPack.putNestedZip(outer, "com.hihonor.mms", tempDir, mms, cancelled);
        modules++;

        // 6. com.android.incallui
        LinkedHashMap<String, byte[]> incall = new LinkedHashMap<>();
        incall.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnIncalluiColors(m))));
        incall.put("framework-res-hnext/theme.xml", utf8(ThemeFullPack.colorXml("resources", hnIncalluiHnextColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.android.incallui", tempDir, incall, cancelled);
        modules++;

        // 7. com.hihonor.filemanager
        LinkedHashMap<String, byte[]> fm = new LinkedHashMap<>();
        fm.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnFilemanagerColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.hihonor.filemanager", tempDir, fm, cancelled);
        modules++;

        // 8. com.hihonor.deskclock
        LinkedHashMap<String, byte[]> dc = new LinkedHashMap<>();
        dc.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnDeskclockColors(m))));
        if (ThemeFullPack.hasAsset(r, "theme/clock_dial_day.png")) {
            byte[] dialL = ThemeFullPack.renderAsset(r, "theme/clock_dial_day.png", 360, 360, true);
            byte[] dialD = ThemeFullPack.hasAsset(r, "theme/clock_dial_night.png")
                    ? ThemeFullPack.renderAsset(r, "theme/clock_dial_night.png", 360, 360, true)
                    : dialL;
            String[] lightDials = {
                    "img_widget_white.png", "img_widget_preview.png",
                    "img_worldclock_white_light.png", "img_worldclock_preview.png"
            };
            for (String nm : lightDials) {
                dc.put("res/drawable-xxhdpi/" + nm, dialL);
            }
            dc.put("res/drawable-xxhdpi/img_widget_black.png", dialD);
            dc.put("res/drawable-xxhdpi/img_worldclock_black_dark.png", dialD);
        }
        if (ThemeFullPack.hasAsset(r, "theme/clock_hand_second.png")) {
            byte[] sec360 = ThemeFullPack.renderAsset(r, "theme/clock_hand_second.png", 360, 360, true);
            String[] secNames = {"widget_second.png", "widget_second_dark.png", "card_second.png", "card_second_dark.png"};
            for (String nm : secNames) {
                dc.put("res/drawable-xxhdpi/" + nm, sec360);
            }
        }
        ThemeFullPack.putNestedZip(outer, "com.hihonor.deskclock", tempDir, dc, cancelled);
        modules++;

        // 9. com.hihonor.calendar
        LinkedHashMap<String, byte[]> cal = new LinkedHashMap<>();
        cal.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnCalendarColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.hihonor.calendar", tempDir, cal, cancelled);
        modules++;

        // 10. com.hihonor.notepad
        LinkedHashMap<String, byte[]> notepad = new LinkedHashMap<>();
        notepad.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnNotepadColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.hihonor.notepad", tempDir, notepad, cancelled);
        modules++;

        // 11. com.android.systemui.notification
        LinkedHashMap<String, byte[]> notif = new LinkedHashMap<>();
        notif.put("theme.xml", utf8(ThemeFullPack.colorXml("resources", hnNotificationColors(m))));
        ThemeFullPack.putNestedZip(outer, "com.android.systemui.notification", tempDir, notif, cancelled);
        modules++;
        return modules;
    }
}
