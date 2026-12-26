package iconkit;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Official Xiaomi MIUI / HyperOS (.mtz) full-theme module writer matching theme_full_xiaomi.py. */
final class ThemeFullXiaomi {
    private static final int WALL_W = 1440;
    private static final int WALL_H = 3200;
    private static final int PREVIEW_W = 1080;
    private static final int PREVIEW_H = 2400;

    private static final String DAY_DIR = "res/drawable-xxhdpi/";
    private static final String NIGHT_DIR = "nightmode/res/drawable-xxhdpi/";

    private static final Set<String> ANDROID_PKG_KEYS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "system_neutral1_900",
            "system_neutral2_700",
            "system_neutral2_500",
            "notification_time_color",
            "notification_progress_horizontal_bg_color",
            "notification_progress_horizontal_progress_color"
    )));

    private static final String[][] MIUI_SETTINGS_ICONS = new String[][]{
            {"wifi", "ic_wifi_settings.png"},
            {"bt", "ic_bluetooth_settings.png"},
            {"display", "ic_display_settings.png"},
            {"sound", "ic_sound_settings.png"},
            {"battery", "ic_battery_settings.png"},
            {"security", "ic_security_settings_settings.png"},
    };

    private ThemeFullXiaomi() {}

    static byte[] miuiValuesXml(boolean dark, Map<String, String> colors,
                                Map<String, String> dimens, Map<String, Boolean> bools) {
        String tpl = dark ? "DarkTemplate" : "LightTemplate";
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
                .append("<MIUI_Theme_Values template=\"").append(tpl).append("\">\n");
        if (colors != null) {
            for (Map.Entry<String, String> e : colors.entrySet()) {
                String k = e.getKey();
                sb.append("  <color name=\"").append(k).append('"');
                if (ANDROID_PKG_KEYS.contains(k)) {
                    sb.append(" package=\"android\"");
                }
                sb.append('>').append(e.getValue()).append("</color>\n");
            }
        }
        if (dimens != null) {
            for (Map.Entry<String, String> e : dimens.entrySet()) {
                sb.append("  <dimen name=\"").append(e.getKey()).append("\">")
                        .append(e.getValue()).append("</dimen>\n");
            }
        }
        if (bools != null) {
            for (Map.Entry<String, Boolean> e : bools.entrySet()) {
                sb.append("  <bool name=\"").append(e.getKey()).append("\">")
                        .append(Boolean.TRUE.equals(e.getValue()) ? "true" : "false").append("</bool>\n");
            }
        }
        sb.append("</MIUI_Theme_Values>\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static void requirePut(ThemeZip z, String path, byte[] data, boolean compress) throws IOException {
        if (!z.putBytes(path, data, compress)) {
            throw new IOException("主题包容量已达厂商上限，无法写入文件：" + path);
        }
    }

    private static void putImgIfPresent(LinkedHashMap<String, byte[]> dst, ThemeArchive.Renderer r,
                                        String srcRel, String dstPath, int w, int h) throws IOException {
        if (ThemeFullPack.hasAsset(r, srcRel)) {
            dst.put(dstPath, ThemeFullPack.renderAsset(r, srcRel, w, h, true));
        }
    }

    private static LinkedHashMap<String, String> pluginColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String cardOff = dark ? m.qsInactiveBgDark : m.qsInactiveBgLight;
        String cardUnavail = ThemeFullPack.withAlphaHex(cardOff, "55");
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String textUnavail = ThemeFullPack.withAlphaHex(textMain, "66");
        String panelBg = ThemeFullPack.withAlphaHex(dark ? m.surfaceCardDark : m.surfaceCardLight, "EE");
        String btnBg = ThemeFullPack.withAlphaHex(textMain, "1A");
        String iconOn = m.qsIconActive;
        String iconOff = dark ? m.qsIconInactiveDark : m.qsIconInactiveLight;
        String iconUnavail = ThemeFullPack.withAlphaHex(iconOff, "66");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("qs_card_enabled_color", m.qsActiveBg);
        c.put("qs_card_cellular_color", m.dialerCallBtn);
        c.put("qs_card_disabled_color", cardOff);
        c.put("qs_card_unavailable_color", cardUnavail);
        c.put("qs_card_primary_text_enabled_color", iconOn);
        c.put("qs_card_primary_text_disabled_color", textMain);
        c.put("qs_card_primary_text_unavailable_color", textUnavail);
        c.put("qs_card_secondary_text_enabled_color", ThemeFullPack.withAlphaHex(iconOn, "D8"));
        c.put("qs_card_secondary_text_disabled_color", textDim);
        c.put("qs_card_secondary_text_unavailable_color", textUnavail);
        c.put("qs_card_secondary_text_warning_color", "#FFE8A838");
        c.put("qs_card_expand_indicator_color", textDim);
        c.put("detail_panel_background_color", panelBg);
        c.put("detail_panel_header_text_color", textMain);
        c.put("detail_panel_button_background_color", btnBg);
        c.put("detail_panel_button_text_color", textMain);
        c.put("toggle_slider_progress_color", m.accent);
        c.put("toggle_slider_progress_background_color", cardOff);
        c.put("toggle_slider_icon_color", iconOn);
        c.put("qs_enabled_color", m.qsActiveBg);
        c.put("qs_warning_color", m.accentPressed);
        c.put("qs_disabled_color", cardOff);
        c.put("qs_unavailable_color", cardUnavail);
        c.put("qs_text_enabled_color", textMain);
        c.put("qs_text_unavailable_color", textUnavail);
        c.put("qs_icon_enabled_color", iconOn);
        c.put("qs_icon_disabled_color", iconOff);
        c.put("qs_icon_unavailable_color", iconUnavail);
        c.put("header_clock_text_color", textMain);
        c.put("header_date_text_color", textDim);
        c.put("qs_page_indicator_dot_color", m.indicatorActive);
        c.put("customize_panel_added_primary_text_color", textMain);
        c.put("customize_panel_added_secondary_text_color", textDim);
        c.put("customize_panel_save_button_background_color", m.accent);
        c.put("customize_panel_save_button_text_color", iconOn);
        c.put("customize_panel_not_added_background_color", panelBg);
        c.put("customize_panel_not_added_indicator_color", m.accentSecondary);
        c.put("miui_volume_bg_color", panelBg);
        c.put("miui_volume_color_accent", m.accent);
        c.put("miui_volume_color_primary", textMain);
        c.put("miui_volume_ringer_btn_bg_color", cardOff);
        c.put("miui_volume_expand_background", panelBg);
        c.put("miui_volume_text_color", textMain);
        return c;
    }

    private static LinkedHashMap<String, String> sysuiColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String cardBg = ThemeFullPack.withAlphaHex(dark ? m.surfaceCardDark : m.surfaceCardLight, "EE");
        String headsUpBg = ThemeFullPack.withAlphaHex(dark ? m.surfaceCardDark : m.surfaceCardLight, "F5");
        String btnBg = ThemeFullPack.withAlphaHex(textMain, "1A");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("system_neutral1_900", textMain);
        c.put("system_neutral2_700", textDim);
        c.put("notification_bg_color", cardBg);
        c.put("notification_action_bg_color", cardBg);
        c.put("notification_primary_text_color_light", textMain);
        c.put("notification_secondary_text_color_light", textDim);
        c.put("notification_time_color", textDim);
        c.put("notification_action_text_color", m.accent);
        c.put("notification_heads_up_bg_color", headsUpBg);
        c.put("optimized_transparent_heads_up_notification_bg_color", headsUpBg);
        c.put("notification_heads_up_bg_stroke_color", ThemeFullPack.withAlphaHex(m.accentSecondary, "30"));
        c.put("notification_progress_horizontal_bg_color", dark ? m.qsInactiveBgDark : m.qsInactiveBgLight);
        c.put("notification_progress_horizontal_progress_color", m.accent);
        c.put("hybrid_overflow_number_bg", btnBg);
        c.put("qs_control_header_clock_color", textMain);
        c.put("qs_control_header_date_color", textDim);
        c.put("qs_control_header_tiles_title_color", textMain);
        c.put("control_center_detail_background_color", cardBg);
        c.put("control_center_detail_title_text_color", textMain);
        c.put("control_center_detail_button_text_color", m.qsIconActive);
        c.put("control_center_detail_button_background_color_n", m.accent);
        c.put("control_center_detail_item_selectable_background_color_s", m.accent);
        c.put("recent_tick_anim_color", m.dialerCallBtn);
        c.put("clickable_toast_text_color", textMain);
        return c;
    }

    private static LinkedHashMap<String, String> homeColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String menuBg = dark ? m.surfaceCardDark : m.surfaceCardLight;
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("icon_title_text_light", m.folderTextDark);
        c.put("icon_title_text_dark", m.folderTextLight);
        c.put("icon_notification_message_bg_color", m.accent);
        c.put("icon_message_text", m.qsIconActive);
        c.put("checkWidgetDisableDrawableBackgroundColor", menuBg);
        c.put("miuix_appcompat_checkbox_btn_on_foreground_color_light", m.qsIconActive);
        c.put("miuix_color_blue_light_primary_default", m.accent);
        c.put("search_bar_bg_color_light", ThemeFullPack.withAlphaHex(m.surfaceCardLight, "D8"));
        c.put("search_bar_stroke_color_light", ThemeFullPack.withAlphaHex(m.accentSecondary, "38"));
        c.put("search_bar_bg_color_dark", ThemeFullPack.withAlphaHex(m.surfaceCardDark, "D8"));
        c.put("search_bar_stroke_color_dark", ThemeFullPack.withAlphaHex(m.textPrimaryDark, "2A"));
        c.put("recent_tv_small_window_background_color", ThemeFullPack.withAlphaHex(menuBg, "52"));
        c.put("recents_tv_small_window_text_color", m.textPrimaryDark);
        c.put("task_manager_no_recents_text", ThemeFullPack.withAlphaHex(textMain, "80"));
        c.put("recent_menu_bg_color", menuBg);
        c.put("recent_tick_anim_color", m.dialerCallBtn);
        c.put("task_manager_text", m.textPrimaryDark);
        c.put("txt_memory_info_color", m.textPrimaryDark);
        c.put("folder_2x2_background_normal_color_light", m.folderBgLight);
        c.put("folder_2x2_background_normal_color_dark", m.folderBgDark);
        c.put("folder_2x2_background_stroke_color_light", ThemeFullPack.withAlphaHex(m.accentSecondary, "40"));
        c.put("folder_2x2_background_stroke_color_dark", ThemeFullPack.withAlphaHex(m.textPrimaryDark, "33"));
        c.put("folder_picker_color_light", m.folderBgLight);
        c.put("folder_picker_color_dark", m.folderBgDark);
        c.put("folder_badge_color", m.accent);
        c.put("indicator_color", m.indicatorActive);
        return c;
    }

    private static LinkedHashMap<String, String> settingsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String cardBg = dark ? m.settingsCardDark : m.settingsCardLight;
        String editBg = dark ? m.surfaceDark : ThemeFullPack.blendHex(m.settingsBgLight, m.accentSecondary, 0.08);
        String offBar = ThemeFullPack.withAlphaHex(textMain, "24");
        String divCol = ThemeFullPack.withAlphaHex(textMain, "14");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("miuix_preference_primary_text_color_light", textMain);
        c.put("miuix_preference_secondary_text_color_light", textDim);
        c.put("miuix_preference_category_text_color_light", textDim);
        c.put("miuix_appcompat_action_bar_title_text_color_light", textMain);
        c.put("miuix_color_blue_light_primary_default", m.accent);
        c.put("miuix_color_blue_light_primary_hover", m.accentPressed);
        c.put("miuix_color_blue_light_primary_pressed", m.accentPressed);
        c.put("miuix_color_blue_light_secondary_default", ThemeFullPack.withAlphaHex(m.accent, "1A"));
        c.put("miuix_appcompat_dialog_default_bg_color_light", cardBg);
        c.put("miuix_appcompat_bottom_menu_bg_light", cardBg);
        c.put("miuix_appcompat_edit_text_bg_color_light", editBg);
        c.put("card_view_background_color", cardBg);
        c.put("card_view_checked_color", m.accent);
        c.put("card_view_value_color", textMain);
        c.put("miuix_appcompat_sliding_button_bar_off_normal_color_light", offBar);
        c.put("miuix_appcompat_sliding_button_bar_on_light", m.accent);
        c.put("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m.qsIconActive);
        c.put("miuix_appcompat_sliding_btn_slider_off_normal_color_light", m.surfaceCardLight);
        c.put("miuix_appcompat_button_bg_color_normal_light", offBar);
        c.put("miuix_preference_first_last_divider_line_light", divCol);
        return c;
    }

    private static LinkedHashMap<String, String> contactsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String cardBg = dark ? m.dialerKeyBgDark : m.dialerKeyBgLight;
        String dialBg = dark ? m.dialerBgDark : m.dialerBgLight;
        String offBar = ThemeFullPack.withAlphaHex(textMain, "1F");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("contacts_accent_color", m.accent);
        c.put("dialer_title_text_color", textMain);
        c.put("dialer_item_number_color", textMain);
        c.put("dialer_item_letter_color", textDim);
        c.put("dialer_digits_location_text_color", textDim);
        c.put("dialer_menu_item_bg_color_fixed", offBar);
        c.put("miuix_color_blue_light_primary_default", m.accent);
        c.put("miuix_appcompat_action_bar_title_text_color_light", textMain);
        c.put("miuix_appcompat_bottom_menu_bg_light", cardBg);
        c.put("miuix_appcompat_dialog_default_bg_color_light", cardBg);
        c.put("miuix_appcompat_edit_text_bg_color_light", dialBg);
        c.put("miuix_appcompat_sliding_button_bar_off_normal_color_light", offBar);
        c.put("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m.qsIconActive);
        c.put("miuix_preference_primary_text_color_light", textMain);
        c.put("miuix_preference_secondary_text_color_light", textDim);
        return c;
    }

    private static LinkedHashMap<String, String> mmsColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String cardBg = dark ? m.surfaceCardDark : m.surfaceCardLight;
        String editBg = dark ? m.mmsBubbleInDark : m.mmsBubbleInLight;
        String offBar = ThemeFullPack.withAlphaHex(textMain, "1F");
        String divCol = ThemeFullPack.withAlphaHex(textMain, "14");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("miuix_appcompat_action_bar_title_text_color_light", textMain);
        c.put("miuix_preference_primary_text_color_light", textMain);
        c.put("conversation_date_color", textDim);
        c.put("miuix_preference_secondary_text_color_light", textDim);
        c.put("miuix_color_blue_light_primary_default", m.accent);
        c.put("miuix_appcompat_bottom_menu_bg_light", cardBg);
        c.put("miuix_appcompat_dialog_default_bg_color_light", cardBg);
        c.put("miuix_appcompat_edit_text_bg_color_light", editBg);
        c.put("border_color", divCol);
        c.put("new_card_body_bg", ThemeFullPack.withAlphaHex(cardBg, "E6"));
        c.put("miuix_appcompat_sliding_button_bar_off_normal_color_light", offBar);
        c.put("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m.qsIconActive);
        return c;
    }

    private static LinkedHashMap<String, String> miuixSharedColors(ThemeArchive.FullThemeMeta m, boolean dark) {
        String textMain = dark ? m.textPrimaryDark : m.textPrimaryLight;
        String textDim = dark ? m.textSecondaryDark : m.textSecondaryLight;
        String cardBg = dark ? m.surfaceCardDark : m.surfaceCardLight;
        String editBg = dark ? m.surfaceDark : ThemeFullPack.blendHex(m.surfaceLight, m.accentSecondary, 0.08);
        String offBar = ThemeFullPack.withAlphaHex(textMain, "24");
        LinkedHashMap<String, String> c = new LinkedHashMap<>();
        c.put("miuix_color_blue_light_primary_default", m.accent);
        c.put("miuix_color_blue_light_primary_hover", m.accentPressed);
        c.put("miuix_color_blue_light_primary_pressed", m.accentPressed);
        c.put("miuix_color_blue_light_secondary_default", ThemeFullPack.withAlphaHex(m.accent, "1A"));
        c.put("miuix_appcompat_action_bar_title_text_color_light", textMain);
        c.put("miuix_appcompat_dialog_default_bg_color_light", cardBg);
        c.put("miuix_appcompat_bottom_menu_bg_light", cardBg);
        c.put("miuix_appcompat_edit_text_bg_color_light", editBg);
        c.put("miuix_preference_secondary_text_color_light", textDim);
        c.put("miuix_preference_category_text_color_light", textDim);
        c.put("miuix_appcompat_sliding_button_bar_off_normal_color_light", offBar);
        c.put("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m.qsIconActive);
        c.put("miuix_appcompat_sliding_btn_slider_off_normal_color_light", m.surfaceCardLight);
        return c;
    }

    private static String xiaomiLockscreenXml(ThemeArchive.FullThemeMeta m,
                                              boolean hasFont, boolean hasClockFrame, boolean hasLockBadge,
                                              boolean hasDial, boolean hasChargeIcon) {
        int clockY = Math.round(2340 * m.clockYRatio);
        int midY = clockY - 24;
        int dateY = clockY + 84;
        int cSize = m.clockSize;
        int numGap = Math.max(24, cSize / 4);
        String variant = m.styleVariant;
        String fontAttr = hasFont ? " fontPath=\"digits.ttf\"" : "";
        String colon = ThemeFullPack.mamlColonNodes(540, midY, cSize, m.clockColor, variant);
        String frameNode = hasClockFrame
                ? "    <Image x=\"540\" y=\"" + clockY + "\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                : "";
        String badgeNode = hasLockBadge
                ? "  <Image x=\"540\" y=\"" + (clockY - 178) + "\" w=\"92\" h=\"92\" align=\"center\" alignV=\"center\" src=\"lock_badge.png\"/>\n"
                : "";
        int pillRad = Math.max(0, Math.min(44, m.pillRadius));
        int cardRad = "voxel".equals(variant) ? 6 : 36;
        String cardStroke = ThemeFullPack.withAlphaHex(m.pillBorder, "66");
        String trackCol = ThemeFullPack.withAlphaHex(m.hintColor, "40");
        int dialY = 310;
        String modeDots = ThemeFullPack.mamlModeDots(clockY + 392, m.accent, m.hintColor);
        String mode2Body = hasDial
                ? "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" src=\"clock_dial_day.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"(#hour12*30)+(#minute*0.5)\" src=\"clock_hand_hour.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#minute*6\" src=\"clock_hand_minute.png\"/>\n"
                + "    <Image x=\"330\" y=\"" + dialY + "\" w=\"420\" h=\"420\" pivotX=\"210\" pivotY=\"210\" rotation=\"#second*6\" src=\"clock_hand_second.png\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (dialY + 474) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                : "    <Rectangle x=\"540\" y=\"" + (clockY + 40) + "\" w=\"760\" h=\"280\" cornerRadius=\"" + cardRad + "," + cardRad + "\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + cardStroke + "\" weight=\"2\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY - 6) + "\" align=\"center\" alignV=\"center\" size=\"" + Math.max(96, cSize - 16) + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH:mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 92) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"yyyy年M月d日 EEEE\"/>\n";
        String chargeIconNode = hasChargeIcon
                ? "    <Image x=\"312\" y=\"#screen_height-354\" w=\"44\" h=\"44\" align=\"center\" alignV=\"center\" src=\"lock_charge_icon.png\"/>\n"
                : "";
        String chargeTextNode = hasChargeIcon
                ? "    <Text x=\"352\" y=\"#screen_height-354\" align=\"left\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n"
                : "    <Text x=\"540\" y=\"#screen_height-354\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"正在充电  %d%%\" paras=\"#battery_level\"/>\n";
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Lockscreen version=\"2\" frameRate=\"30\" displayDesktop=\"false\" screenWidth=\"1080\">\n"
                + "  <Var name=\"clock_mode\" expression=\"0\"/>\n"
                + "  <Var name=\"drawer_open\" expression=\"0\"/>\n"
                + "  <Var name=\"display_name\" expression=\"'" + ThemeFullPack.xmlEsc(m.displayName) + "'\" type=\"string\"/>\n"
                + "  <Image x=\"0\" y=\"0\" w=\"1080\" h=\"#screen_height\" src=\"lock_bg.jpg\"/>\n"
                + "  <Group visibility=\"eq(#clock_mode,0)\">\n"
                + frameNode
                + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH\"/>\n"
                + colon
                + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + dateY + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,1)\">\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY - 68) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH\"/>\n"
                + "    <Rectangle x=\"540\" y=\"" + (clockY + 38) + "\" w=\"180\" h=\"6\" cornerRadius=\"3,3\" align=\"center\" alignV=\"center\" fillColor=\"" + m.accent + "\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 148) + "\" align=\"center\" alignV=\"center\" size=\"184\" color=\"" + m.accent + "\"" + fontAttr + " format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"" + (clockY + 282) + "\" align=\"center\" alignV=\"center\" size=\"" + m.dateSize + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#clock_mode,2)\">\n"
                + mode2Body
                + "  </Group>\n"
                + modeDots
                + "  <Button x=\"220\" y=\"" + (clockY - 120) + "\" w=\"640\" h=\"460\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"clock_mode\" expression=\"(#clock_mode+1)%3\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + badgeNode
                + "  <Button x=\"470\" y=\"" + (clockY - 248) + "\" w=\"140\" h=\"140\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"drawer_open\" expression=\"1-#drawer_open\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + "  <Group visibility=\"eq(#drawer_open,1)\">\n"
                + "    <Rectangle x=\"540\" y=\"#screen_height-460\" w=\"620\" h=\"88\" cornerRadius=\"" + pillRad + "," + pillRad + "\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + "    <Text x=\"540\" y=\"#screen_height-460\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.clockColor + "\" format=\"电量 %d%%  ·  %s\" paras=\"#battery_level,@display_name\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#battery_state,1)+eq(#battery_state,3)\">\n"
                + "    <Rectangle x=\"540\" y=\"#screen_height-340\" w=\"560\" h=\"108\" cornerRadius=\"" + pillRad + "," + pillRad + "\" align=\"center\" alignV=\"center\" fillColor=\"" + m.pillFill + "\" strokeColor=\"" + m.pillBorder + "\" weight=\"2\"/>\n"
                + chargeIconNode
                + chargeTextNode
                + "    <Rectangle x=\"300\" y=\"#screen_height-312\" w=\"480\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + trackCol + "\"/>\n"
                + "    <Rectangle x=\"300\" y=\"#screen_height-312\" w=\"min(max(#battery_level,0),100)*4.8\" h=\"10\" cornerRadius=\"5,5\" fillColor=\"" + m.accent + "\"/>\n"
                + "  </Group>\n"
                + "  <Text x=\"540\" y=\"#screen_height-220\" align=\"center\" alignV=\"center\" size=\"28\" color=\"" + m.hintColor + "\" text=\"" + ThemeFullPack.xmlEsc(m.unlockHint) + "\"/>\n"
                + "  <Unlocker name=\"unlocker\" bounceInitSpeed=\"2000\">\n"
                + "    <StartPoint x=\"140\" y=\"#screen_height-380\" w=\"800\" h=\"340\"/>\n"
                + "    <EndPoint x=\"140\" y=\"#screen_height-820\" w=\"800\" h=\"240\"/>\n"
                + "  </Unlocker>\n"
                + "</Lockscreen>\n";
    }

    private static String xiaomiClock2x4Xml(ThemeArchive.FullThemeMeta m, boolean hasFont,
                                            boolean hasClockFrame, boolean hasWidgetDial) {
        int cSize = Math.max(88, m.clockSize - 20);
        int midY = 160;
        int numGap = Math.max(24, cSize / 4);
        String fontAttr = hasFont ? " fontPath=\"digits.ttf\"" : "";
        String colon = ThemeFullPack.mamlColonNodes(540, midY, cSize, m.clockColor, m.styleVariant);
        String frameNode = hasClockFrame
                ? "    <Image x=\"540\" y=\"180\" w=\"640\" h=\"260\" align=\"center\" alignV=\"center\" src=\"lock_clock_frame.png\"/>\n"
                : "";
        String mode1Body = hasWidgetDial
                ? "    <Image x=\"260\" y=\"60\" w=\"240\" h=\"240\" src=\"clock_dial_day.png\"/>\n"
                + "    <Image x=\"260\" y=\"60\" w=\"240\" h=\"240\" pivotX=\"120\" pivotY=\"120\" rotation=\"(#hour12*30)+(#minute*0.5)\" src=\"clock_hand_hour.png\"/>\n"
                + "    <Image x=\"260\" y=\"60\" w=\"240\" h=\"240\" pivotX=\"120\" pivotY=\"120\" rotation=\"#minute*6\" src=\"clock_hand_minute.png\"/>\n"
                + "    <DateTime x=\"540\" y=\"138\" align=\"left\" alignV=\"center\" size=\"76\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"M月d日\"/>\n"
                + "    <DateTime x=\"540\" y=\"216\" align=\"left\" alignV=\"center\" size=\"" + Math.max(28, m.dateSize) + "\" color=\"" + m.accent + "\" format=\"EEEE\"/>\n"
                : "    <DateTime x=\"540\" y=\"132\" align=\"center\" alignV=\"center\" size=\"" + Math.max(84, cSize - 16) + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH:mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"226\" align=\"center\" alignV=\"center\" size=\"" + Math.max(28, m.dateSize) + "\" color=\"" + m.accent + "\" format=\"M月d日 EEEE\"/>\n";
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n"
                + "<Clock version=\"2\" frameRate=\"30\" type=\"awesome\" useVariableUpdater=\"DateTime.Minute\" screenWidth=\"1080\" resDensity=\"480\" scaleByDensity=\"false\">\n"
                + "  <Var name=\"widget_mode\" expression=\"0\"/>\n"
                + "  <Group visibility=\"eq(#widget_mode,0)\">\n"
                + frameNode
                + "    <DateTime x=\"" + (540 - numGap) + "\" y=\"" + midY + "\" align=\"right\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"HH\"/>\n"
                + colon
                + "    <DateTime x=\"" + (540 + numGap) + "\" y=\"" + midY + "\" align=\"left\" alignV=\"center\" size=\"" + cSize + "\" color=\"" + m.clockColor + "\"" + fontAttr + " format=\"mm\"/>\n"
                + "    <DateTime x=\"540\" y=\"245\" align=\"center\" alignV=\"center\" size=\"" + Math.max(24, m.dateSize - 4) + "\" color=\"" + m.dateColor + "\" format=\"M月d日 EEEE\"/>\n"
                + "  </Group>\n"
                + "  <Group visibility=\"eq(#widget_mode,1)\">\n"
                + mode1Body
                + "  </Group>\n"
                + "  <Button x=\"140\" y=\"20\" w=\"800\" h=\"300\">\n"
                + "    <Triggers><Trigger action=\"up\"><VariableCommand name=\"widget_mode\" expression=\"(#widget_mode+1)%2\"/></Trigger></Triggers>\n"
                + "  </Button>\n"
                + "</Clock>\n";
    }

    static int write(ThemeArchive.Renderer r, ThemeZip outer, ThemeArchive.FullThemeMeta m,
                     File tempDir, BooleanSupplier cancelled) throws IOException {
        int modules = 0;
        String variant = m.styleVariant;
        byte[] homePreview = ThemeFullPack.renderFullPreviewBytes(r, "home", PREVIEW_W, PREVIEW_H, false);
        byte[] lockPreview = ThemeFullPack.renderFullPreviewBytes(r, "lock", PREVIEW_W, PREVIEW_H, false);
        byte[] lockBg = ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_LOCK, WALL_W, WALL_H, false);
        requirePut(outer, "wallpaper/default_wallpaper.jpg",
                ThemeFullPack.renderAsset(r, ThemeFullPack.WALL_HOME_LIGHT, WALL_W, WALL_H, false), false);
        requirePut(outer, "wallpaper/default_lock_wallpaper.jpg", lockBg, false);
        requirePut(outer, "preview/preview_icons_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_launcher_0.jpg", homePreview, false);
        requirePut(outer, "preview/en_US_icons_0.jpg", homePreview, false);
        requirePut(outer, "preview/en_US_launcher_0.jpg", homePreview, false);
        requirePut(outer, "preview/preview_lockscreen_0.jpg", lockPreview, false);

        byte[] fontBytes = r.hasDynamicFont() ? r.readDynamicFont() : null;
        boolean hasFont = fontBytes != null && fontBytes.length > 0;
        boolean hasFrame = ThemeFullPack.hasAsset(r, "theme/lock_clock_frame.png");
        boolean hasBadge = ThemeFullPack.hasAsset(r, "theme/lock_badge.png");
        boolean hasChargeIcon = ThemeFullPack.hasAsset(r, "theme/lock_charge_icon.png");
        boolean hasWidgetDial = ThemeFullPack.hasAsset(r, "theme/clock_dial_day.png")
                && ThemeFullPack.hasAsset(r, "theme/clock_hand_hour.png")
                && ThemeFullPack.hasAsset(r, "theme/clock_hand_minute.png");
        boolean hasDial = hasWidgetDial && ThemeFullPack.hasAsset(r, "theme/clock_hand_second.png");

        // 1. miui.systemui.plugin
        LinkedHashMap<String, String> pluginDimens = new LinkedHashMap<>();
        pluginDimens.put("qs_control_brightness_corner_radius", "17.454498dp");
        pluginDimens.put("panel_content_corner_radius", "12.0dp");
        LinkedHashMap<String, Boolean> pluginBools = new LinkedHashMap<>();
        pluginBools.put("expanded_status_bar_darkmode", false);
        pluginBools.put("battery_meter_use_legacy_drawable", false);
        LinkedHashMap<String, byte[]> pluginFiles = new LinkedHashMap<>();
        pluginFiles.put("theme_values.xml", miuiValuesXml(false, pluginColors(m, false), pluginDimens, pluginBools));
        pluginFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, pluginColors(m, true), pluginDimens, pluginBools));
        int sliderRad = "voxel".equals(variant) ? 4 : 44;
        byte[] sliderL = ThemeFullPack.renderCardNinePatchPair(
                656, 172, m.qsInactiveBgLight, ThemeFullPack.withAlphaHex(m.accentSecondary, "38"),
                sliderRad, variant, 2, 24, 16)[1];
        byte[] sliderD = ThemeFullPack.renderCardNinePatchPair(
                656, 172, m.qsInactiveBgDark, ThemeFullPack.withAlphaHex(m.textPrimaryDark, "33"),
                sliderRad, variant, 2, 24, 16)[1];
        pluginFiles.put(DAY_DIR + "toggle_slider_background.9.png", sliderL);
        pluginFiles.put(NIGHT_DIR + "toggle_slider_background.9.png", sliderD);
        putImgIfPresent(pluginFiles, r, "theme/qs_tile_on.png", DAY_DIR + "qs_background_enabled.png", 178, 178);
        putImgIfPresent(pluginFiles, r, "theme/qs_tile_on.png", NIGHT_DIR + "qs_background_enabled.png", 178, 178);
        putImgIfPresent(pluginFiles, r, "theme/qs_tile_off.png", DAY_DIR + "qs_background_disabled.png", 178, 178);
        String offDarkSrc = ThemeFullPack.hasAsset(r, "theme/qs_tile_off_dark.png")
                ? "theme/qs_tile_off_dark.png" : "theme/qs_tile_off.png";
        putImgIfPresent(pluginFiles, r, offDarkSrc, NIGHT_DIR + "qs_background_disabled.png", 178, 178);
        putImgIfPresent(pluginFiles, r, "theme/vol/vol_media_light.png", DAY_DIR + "ic_volume_slider_media_enabled.png", 68, 68);
        putImgIfPresent(pluginFiles, r, "theme/vol/vol_media_dark.png", NIGHT_DIR + "ic_volume_slider_media_enabled.png", 68, 68);
        putImgIfPresent(pluginFiles, r, "theme/vol/vol_media_mute_light.png", DAY_DIR + "ic_volume_slider_media_disabled.png", 68, 68);
        putImgIfPresent(pluginFiles, r, "theme/vol/vol_media_mute_dark.png", NIGHT_DIR + "ic_volume_slider_media_disabled.png", 68, 68);
        putImgIfPresent(pluginFiles, r, "theme/indicator_active.png", DAY_DIR + "qs_page_indicator_dot.png", 16, 16);
        putImgIfPresent(pluginFiles, r, "theme/indicator_active.png", NIGHT_DIR + "qs_page_indicator_dot.png", 16, 16);
        ThemeFullPack.putNestedZip(outer, "miui.systemui.plugin", tempDir, pluginFiles, cancelled);
        modules++;

        // 2. com.android.systemui
        int huRad = "voxel".equals(variant) ? 6 : 36;
        byte[] huL = ThemeFullPack.renderCardNinePatchPair(
                302, 142, ThemeFullPack.withAlphaHex(m.surfaceCardLight, "F5"),
                ThemeFullPack.withAlphaHex(m.accentSecondary, "38"), huRad, variant, 2, 24, 18)[1];
        byte[] huD = ThemeFullPack.renderCardNinePatchPair(
                302, 142, ThemeFullPack.withAlphaHex(m.surfaceCardDark, "F5"),
                ThemeFullPack.withAlphaHex(m.textPrimaryDark, "33"), huRad, variant, 2, 24, 18)[1];
        LinkedHashMap<String, byte[]> sysuiFiles = new LinkedHashMap<>();
        sysuiFiles.put("theme_values.xml", miuiValuesXml(false, sysuiColors(m, false), null, pluginBools));
        sysuiFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, sysuiColors(m, true), null, pluginBools));
        sysuiFiles.put(DAY_DIR + "notification_heads_up_transparent_bg.9.png", huL);
        sysuiFiles.put(NIGHT_DIR + "notification_heads_up_transparent_bg.9.png", huD);
        ThemeFullPack.putNestedZip(outer, "com.android.systemui", tempDir, sysuiFiles, cancelled);
        modules++;

        // 3. com.miui.home
        LinkedHashMap<String, String> homeDimens = new LinkedHashMap<>();
        homeDimens.put("folder_preview_width", "45.0dp");
        homeDimens.put("folder_preview_height", "45.0dp");
        homeDimens.put("folder_preview_item_padding", "0.3dp");
        int sbRad = "voxel".equals(variant) ? 4 : 42;
        byte[] sbL = ThemeFullPack.renderSoftPillPair(
                156, 126, ThemeFullPack.withAlphaHex(m.surfaceCardLight, "D8"),
                ThemeFullPack.withAlphaHex(m.accentSecondary, "40"), sbRad)[1];
        byte[] sbD = ThemeFullPack.renderSoftPillPair(
                156, 126, ThemeFullPack.withAlphaHex(m.surfaceCardDark, "D8"),
                ThemeFullPack.withAlphaHex(m.textPrimaryDark, "33"), sbRad)[1];
        LinkedHashMap<String, byte[]> homeFiles = new LinkedHashMap<>();
        homeFiles.put("theme_values.xml", miuiValuesXml(false, homeColors(m, false), homeDimens, null));
        homeFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, homeColors(m, true), homeDimens, null));
        homeFiles.put(DAY_DIR + "bg_search_bar_light.9.png", sbL);
        homeFiles.put(DAY_DIR + "bg_search_bar_dark.9.png", sbD);
        homeFiles.put(NIGHT_DIR + "bg_search_bar_light.9.png", sbD);
        homeFiles.put(NIGHT_DIR + "bg_search_bar_dark.9.png", sbD);
        putImgIfPresent(homeFiles, r, "theme/folder_bg.png", DAY_DIR + "folder_background.png", 256, 256);
        String fbgDarkSrc = ThemeFullPack.hasAsset(r, "theme/folder_bg_dark.png")
                ? "theme/folder_bg_dark.png" : "theme/folder_bg.png";
        putImgIfPresent(homeFiles, r, fbgDarkSrc, NIGHT_DIR + "folder_background.png", 256, 256);
        putImgIfPresent(homeFiles, r, "theme/folder_icon_cover.png", DAY_DIR + "folder_icon_cover.png", 256, 256);
        putImgIfPresent(homeFiles, r, "theme/folder_icon_cover.png", NIGHT_DIR + "folder_icon_cover.png", 256, 256);
        ThemeFullPack.putNestedZip(outer, "com.miui.home", tempDir, homeFiles, cancelled);
        modules++;

        // 4. com.android.settings
        LinkedHashMap<String, String> settingsDimens = new LinkedHashMap<>();
        settingsDimens.put("miuix_preference_high_light_radius", "18dp");
        byte[] winL = ThemeFullPack.renderSolidNinePatchPair(12, 22, m.settingsBgLight, null, null)[1];
        byte[] winD = ThemeFullPack.renderSolidNinePatchPair(12, 22, m.settingsBgDark, null, null)[1];
        LinkedHashMap<String, byte[]> settingsFiles = new LinkedHashMap<>();
        settingsFiles.put("theme_values.xml", miuiValuesXml(false, settingsColors(m, false), settingsDimens, null));
        settingsFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, settingsColors(m, true), settingsDimens, null));
        settingsFiles.put(DAY_DIR + "miuix_appcompat_settings_window_bg_light.9.png", winL);
        settingsFiles.put(NIGHT_DIR + "miuix_appcompat_settings_window_bg_light.9.png", winD);
        for (String[] pair : MIUI_SETTINGS_ICONS) {
            String srcRel = "theme/settings/" + pair[0] + ".png";
            putImgIfPresent(settingsFiles, r, srcRel, DAY_DIR + pair[1], 84, 84);
            putImgIfPresent(settingsFiles, r, srcRel, NIGHT_DIR + pair[1], 84, 84);
        }
        ThemeFullPack.putNestedZip(outer, "com.android.settings", tempDir, settingsFiles, cancelled);
        modules++;

        // 5. com.android.contacts (keep default_theme=true because no dial_num_*.png image digits are bundled)
        LinkedHashMap<String, Boolean> contactsBoolsL = new LinkedHashMap<>();
        contactsBoolsL.put("default_theme", true);
        contactsBoolsL.put("status_bar_color_enable", false);
        contactsBoolsL.put("status_bar_color_white", false);
        LinkedHashMap<String, Boolean> contactsBoolsD = new LinkedHashMap<>();
        contactsBoolsD.put("default_theme", true);
        contactsBoolsD.put("status_bar_color_enable", false);
        contactsBoolsD.put("status_bar_color_white", true);
        int callRad = "voxel".equals(variant) ? 4 : 48;
        byte[] simN = ThemeFullPack.renderCardNinePatchPair(
                177, 138, m.dialerCallBtn, ThemeFullPack.withAlphaHex(m.dialerCallBtn, "CC"),
                callRad, variant, 2, 20, 16)[1];
        byte[] simP = ThemeFullPack.renderCardNinePatchPair(
                177, 138, ThemeFullPack.blendHex(m.dialerCallBtn, "#FF000000", 0.16),
                ThemeFullPack.withAlphaHex(m.dialerCallBtn, "DD"), callRad, variant, 2, 20, 16)[1];
        int pressRad = "voxel".equals(variant) ? 4 : 20;
        byte[] btnPL = ThemeFullPack.renderCardNinePatchPair(
                120, 96, ThemeFullPack.withAlphaHex(m.accent, "28"),
                ThemeFullPack.withAlphaHex(m.accent, "44"), pressRad, variant, 1, 14, 12)[1];
        byte[] btnPD = ThemeFullPack.renderCardNinePatchPair(
                120, 96, ThemeFullPack.withAlphaHex(m.accent, "38"),
                ThemeFullPack.withAlphaHex(m.accent, "55"), pressRad, variant, 1, 14, 12)[1];
        LinkedHashMap<String, byte[]> contactsFiles = new LinkedHashMap<>();
        contactsFiles.put("theme_values.xml", miuiValuesXml(false, contactsColors(m, false), null, contactsBoolsL));
        contactsFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, contactsColors(m, true), null, contactsBoolsD));
        contactsFiles.put(DAY_DIR + "btn_call_sim1_normal.9.png", simN);
        contactsFiles.put(DAY_DIR + "btn_call_sim1_press.9.png", simP);
        contactsFiles.put(DAY_DIR + "dialer_button_pressed.9.png", btnPL);
        contactsFiles.put(NIGHT_DIR + "btn_call_sim1_normal.9.png", simN);
        contactsFiles.put(NIGHT_DIR + "btn_call_sim1_press.9.png", simP);
        contactsFiles.put(NIGHT_DIR + "dialer_button_pressed.9.png", btnPD);
        putImgIfPresent(contactsFiles, r, "theme/dial_call.png", DAY_DIR + "dialer_btn_call_normal.png", 80, 80);
        putImgIfPresent(contactsFiles, r, "theme/dial_call.png", DAY_DIR + "dialer_btn_call_pressed.png", 80, 80);
        putImgIfPresent(contactsFiles, r, "theme/dial_call.png", NIGHT_DIR + "dialer_btn_call_normal.png", 80, 80);
        putImgIfPresent(contactsFiles, r, "theme/dial_call.png", NIGHT_DIR + "dialer_btn_call_pressed.png", 80, 80);
        putImgIfPresent(contactsFiles, r, "theme/dial_del.png", DAY_DIR + "dialer_digits_clear_btn_normal.png", 80, 80);
        putImgIfPresent(contactsFiles, r, "theme/dial_del.png", NIGHT_DIR + "dialer_digits_clear_btn_normal.png", 80, 80);
        ThemeFullPack.putNestedZip(outer, "com.android.contacts", tempDir, contactsFiles, cancelled);
        modules++;

        // 6. com.android.mms (254x170 compiled npTc bubbles using exact v15 names incl. message_bubble_out_last_bg.9.png)
        int bubRad = "voxel".equals(variant) ? 6 : 34;
        byte[] bubOut = ThemeFullPack.renderCardNinePatchPair(
                254, 170, m.mmsBubbleOut, ThemeFullPack.withAlphaHex(m.accentPressed, "66"),
                bubRad, variant, 2, 28, 22)[1];
        byte[] bubOutMi = ThemeFullPack.renderCardNinePatchPair(
                254, 170, ThemeFullPack.blendHex(m.mmsBubbleOut, m.accentSecondary, 0.18),
                ThemeFullPack.withAlphaHex(m.accentPressed, "66"), bubRad, variant, 2, 28, 22)[1];
        byte[] bubInL = ThemeFullPack.renderCardNinePatchPair(
                254, 170, m.mmsBubbleInLight, ThemeFullPack.withAlphaHex(m.accentSecondary, "38"),
                bubRad, variant, 2, 28, 22)[1];
        byte[] bubInD = ThemeFullPack.renderCardNinePatchPair(
                254, 170, m.mmsBubbleInDark, ThemeFullPack.withAlphaHex(m.textPrimaryDark, "33"),
                bubRad, variant, 2, 28, 22)[1];
        LinkedHashMap<String, byte[]> mmsFiles = new LinkedHashMap<>();
        mmsFiles.put("theme_values.xml", miuiValuesXml(false, mmsColors(m, false), null, null));
        mmsFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, mmsColors(m, true), null, null));
        mmsFiles.put(DAY_DIR + "message_bubble_out_bg_n.9.png", bubOut);
        mmsFiles.put(DAY_DIR + "message_bubble_out_last_bg.9.png", bubOut);
        mmsFiles.put(DAY_DIR + "mi_message_bubble_out_bg_n.9.png", bubOutMi);
        mmsFiles.put(DAY_DIR + "message_bubble_in_bg_n.9.png", bubInL);
        mmsFiles.put(NIGHT_DIR + "message_bubble_out_bg_n.9.png", bubOut);
        mmsFiles.put(NIGHT_DIR + "message_bubble_out_last_bg.9.png", bubOut);
        mmsFiles.put(NIGHT_DIR + "mi_message_bubble_out_bg_n.9.png", bubOutMi);
        mmsFiles.put(NIGHT_DIR + "message_bubble_in_bg_n.9.png", bubInD);
        putImgIfPresent(mmsFiles, r, "theme/mms_empty.png", DAY_DIR + "ic_conversation_empty.png", 240, 240);
        putImgIfPresent(mmsFiles, r, "theme/mms_empty.png", NIGHT_DIR + "ic_conversation_empty.png", 240, 240);
        ThemeFullPack.putNestedZip(outer, "com.android.mms", tempDir, mmsFiles, cancelled);
        modules++;

        // 7. com.miui.securitycenter (3 real ASCII v15 keys)
        LinkedHashMap<String, String> secL = new LinkedHashMap<>();
        secL.put("notification_memory_text", m.textPrimaryLight);
        secL.put("notification_title_text_color", m.textPrimaryLight);
        secL.put("notification_memory_summary", m.textSecondaryLight);
        LinkedHashMap<String, String> secD = new LinkedHashMap<>();
        secD.put("notification_memory_text", m.textPrimaryDark);
        secD.put("notification_title_text_color", m.textPrimaryDark);
        secD.put("notification_memory_summary", m.textSecondaryDark);
        LinkedHashMap<String, byte[]> secFiles = new LinkedHashMap<>();
        secFiles.put("theme_values.xml", miuiValuesXml(false, secL, null, null));
        secFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, secD, null, null));
        ThemeFullPack.putNestedZip(outer, "com.miui.securitycenter", tempDir, secFiles, cancelled);
        modules++;

        // 8. framework-res (system_neutral2_500 with package="android")
        LinkedHashMap<String, String> fwL = new LinkedHashMap<>();
        fwL.put("system_neutral2_500", m.textSecondaryLight);
        LinkedHashMap<String, String> fwD = new LinkedHashMap<>();
        fwD.put("system_neutral2_500", m.textSecondaryDark);
        LinkedHashMap<String, byte[]> fwFiles = new LinkedHashMap<>();
        fwFiles.put("theme_values.xml", miuiValuesXml(false, fwL, null, null));
        fwFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, fwD, null, null));
        ThemeFullPack.putNestedZip(outer, "framework-res", tempDir, fwFiles, cancelled);
        modules++;

        // 9. framework-miui-res (shared miuix_* tokens)
        LinkedHashMap<String, byte[]> fwMiuiFiles = new LinkedHashMap<>();
        fwMiuiFiles.put("theme_values.xml", miuiValuesXml(false, miuixSharedColors(m, false), null, null));
        fwMiuiFiles.put("nightmode/theme_values.xml", miuiValuesXml(true, miuixSharedColors(m, true), null, null));
        ThemeFullPack.putNestedZip(outer, "framework-miui-res", tempDir, fwMiuiFiles, cancelled);
        modules++;

        // 10. lockscreen
        LinkedHashMap<String, byte[]> lockFiles = new LinkedHashMap<>();
        lockFiles.put("advance/manifest.xml",
                xiaomiLockscreenXml(m, hasFont, hasFrame, hasBadge, hasDial, hasChargeIcon).getBytes(StandardCharsets.UTF_8));
        lockFiles.put("advance/lock_bg.jpg", lockBg);
        putImgIfPresent(lockFiles, r, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260);
        putImgIfPresent(lockFiles, r, "theme/lock_badge.png", "advance/lock_badge.png", 160, 160);
        putImgIfPresent(lockFiles, r, "theme/clock_dial_day.png", "advance/clock_dial_day.png", 420, 420);
        putImgIfPresent(lockFiles, r, "theme/clock_hand_hour.png", "advance/clock_hand_hour.png", 420, 420);
        putImgIfPresent(lockFiles, r, "theme/clock_hand_minute.png", "advance/clock_hand_minute.png", 420, 420);
        putImgIfPresent(lockFiles, r, "theme/clock_hand_second.png", "advance/clock_hand_second.png", 420, 420);
        putImgIfPresent(lockFiles, r, "theme/lock_charge_icon.png", "advance/lock_charge_icon.png", 64, 64);
        if (hasFont) lockFiles.put("advance/digits.ttf", fontBytes);
        ThemeFullPack.putNestedZip(outer, "lockscreen", tempDir, lockFiles, cancelled);
        modules++;

        // 11. clock_2x4
        LinkedHashMap<String, byte[]> clockFiles = new LinkedHashMap<>();
        clockFiles.put("advance/manifest.xml",
                xiaomiClock2x4Xml(m, hasFont, hasFrame, hasWidgetDial).getBytes(StandardCharsets.UTF_8));
        putImgIfPresent(clockFiles, r, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260);
        putImgIfPresent(clockFiles, r, "theme/clock_dial_day.png", "advance/clock_dial_day.png", 240, 240);
        putImgIfPresent(clockFiles, r, "theme/clock_hand_hour.png", "advance/clock_hand_hour.png", 240, 240);
        putImgIfPresent(clockFiles, r, "theme/clock_hand_minute.png", "advance/clock_hand_minute.png", 240, 240);
        if (hasFont) clockFiles.put("advance/digits.ttf", fontBytes);
        ThemeFullPack.putNestedZip(outer, "clock_2x4", tempDir, clockFiles, cancelled);
        modules++;

        return modules;
    }
}
