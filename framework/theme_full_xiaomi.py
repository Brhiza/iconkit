"""Official Xiaomi MIUI / HyperOS (.mtz) full-theme module writer matching ThemeFullXiaomi.java."""
from __future__ import annotations

from pathlib import Path
from zipfile import ZipFile

try:
    import theme_dynamic as _td
    import theme_full as _tf
except ImportError:
    from . import theme_dynamic as _td
    from . import theme_full as _tf

WALL_W = 1440
WALL_H = 3200
PREVIEW_W = 1080
PREVIEW_H = 2400

ANDROID_PKG_KEYS = frozenset({
    "system_neutral1_900",
    "system_neutral2_700",
    "system_neutral2_500",
    "notification_time_color",
    "notification_progress_horizontal_bg_color",
    "notification_progress_horizontal_progress_color",
})

MIUI_SETTINGS_ICONS = (
    ("wifi", "ic_wifi_settings.png"),
    ("bt", "ic_bluetooth_settings.png"),
    ("display", "ic_display_settings.png"),
    ("sound", "ic_sound_settings.png"),
    ("battery", "ic_battery_settings.png"),
    ("security", "ic_security_settings_settings.png"),
)

_DAY_DIR = "res/drawable-xxhdpi/"
_NIGHT_DIR = "nightmode/res/drawable-xxhdpi/"


def _miui_values_xml(
    dark: bool,
    colors: list[tuple[str, str]],
    dimens: list[tuple[str, str]] = (),
    bools: list[tuple[str, bool]] = (),
) -> bytes:
    tpl = "DarkTemplate" if dark else "LightTemplate"
    lines = ['<?xml version="1.0" encoding="utf-8"?>', f'<MIUI_Theme_Values template="{tpl}">']
    for k, v in colors:
        pkg_attr = ' package="android"' if k in ANDROID_PKG_KEYS else ""
        lines.append(f'  <color name="{k}"{pkg_attr}>{v}</color>')
    for k, v in dimens:
        lines.append(f'  <dimen name="{k}">{v}</dimen>')
    for k, v in bools:
        lines.append(f'  <bool name="{k}">{"true" if v else "false"}</bool>')
    lines.append("</MIUI_Theme_Values>")
    return ("\n".join(lines) + "\n").encode("utf-8")


def _put_img_if_present(dst: dict[str, bytes], apk: ZipFile, src_rel: str, dst_path: str, w: int, h: int) -> None:
    if _tf._has_asset(apk, src_rel):
        dst[dst_path] = _tf.render_theme_image(apk, src_rel, w, h, True)


def _plugin_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    card_off = m["qsInactiveBgDark"] if dark else m["qsInactiveBgLight"]
    card_unavail = _tf._with_alpha_hex(card_off, "55")
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    text_unavail = _tf._with_alpha_hex(text_main, "66")
    panel_bg = _tf._with_alpha_hex(m["surfaceCardDark"] if dark else m["surfaceCardLight"], "EE")
    btn_bg = _tf._with_alpha_hex(text_main, "1A")
    icon_on = m["qsIconActive"]
    icon_off = m["qsIconInactiveDark"] if dark else m["qsIconInactiveLight"]
    icon_unavail = _tf._with_alpha_hex(icon_off, "66")
    return [
        ("qs_card_enabled_color", m["qsActiveBg"]),
        ("qs_card_cellular_color", m["dialerCallBtn"]),
        ("qs_card_disabled_color", card_off),
        ("qs_card_unavailable_color", card_unavail),
        ("qs_card_primary_text_enabled_color", icon_on),
        ("qs_card_primary_text_disabled_color", text_main),
        ("qs_card_primary_text_unavailable_color", text_unavail),
        ("qs_card_secondary_text_enabled_color", _tf._with_alpha_hex(icon_on, "D8")),
        ("qs_card_secondary_text_disabled_color", text_dim),
        ("qs_card_secondary_text_unavailable_color", text_unavail),
        ("qs_card_secondary_text_warning_color", "#FFE8A838"),
        ("qs_card_expand_indicator_color", text_dim),
        ("detail_panel_background_color", panel_bg),
        ("detail_panel_header_text_color", text_main),
        ("detail_panel_button_background_color", btn_bg),
        ("detail_panel_button_text_color", text_main),
        ("toggle_slider_progress_color", m["accent"]),
        ("toggle_slider_progress_background_color", card_off),
        ("toggle_slider_icon_color", icon_on),
        ("qs_enabled_color", m["qsActiveBg"]),
        ("qs_warning_color", m["accentPressed"]),
        ("qs_disabled_color", card_off),
        ("qs_unavailable_color", card_unavail),
        ("qs_text_enabled_color", text_main),
        ("qs_text_unavailable_color", text_unavail),
        ("qs_icon_enabled_color", icon_on),
        ("qs_icon_disabled_color", icon_off),
        ("qs_icon_unavailable_color", icon_unavail),
        ("header_clock_text_color", text_main),
        ("header_date_text_color", text_dim),
        ("qs_page_indicator_dot_color", m["indicatorActive"]),
        ("customize_panel_added_primary_text_color", text_main),
        ("customize_panel_added_secondary_text_color", text_dim),
        ("customize_panel_save_button_background_color", m["accent"]),
        ("customize_panel_save_button_text_color", icon_on),
        ("customize_panel_not_added_background_color", panel_bg),
        ("customize_panel_not_added_indicator_color", m["accentSecondary"]),
        # OS 1.0.3 live volume panel keys
        ("miui_volume_bg_color", panel_bg),
        ("miui_volume_color_accent", m["accent"]),
        ("miui_volume_color_primary", text_main),
        ("miui_volume_ringer_btn_bg_color", card_off),
        ("miui_volume_expand_background", panel_bg),
        ("miui_volume_text_color", text_main),
    ]


def _sysui_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    card_bg = _tf._with_alpha_hex(m["surfaceCardDark"] if dark else m["surfaceCardLight"], "EE")
    heads_up_bg = _tf._with_alpha_hex(m["surfaceCardDark"] if dark else m["surfaceCardLight"], "F5")
    btn_bg = _tf._with_alpha_hex(text_main, "1A")
    return [
        ("system_neutral1_900", text_main),
        ("system_neutral2_700", text_dim),
        ("notification_bg_color", card_bg),
        ("notification_action_bg_color", card_bg),
        ("notification_primary_text_color_light", text_main),
        ("notification_secondary_text_color_light", text_dim),
        ("notification_time_color", text_dim),
        ("notification_action_text_color", m["accent"]),
        ("notification_heads_up_bg_color", heads_up_bg),
        ("optimized_transparent_heads_up_notification_bg_color", heads_up_bg),
        ("notification_heads_up_bg_stroke_color", _tf._with_alpha_hex(m["accentSecondary"], "30")),
        ("notification_progress_horizontal_bg_color", m["qsInactiveBgDark"] if dark else m["qsInactiveBgLight"]),
        ("notification_progress_horizontal_progress_color", m["accent"]),
        ("hybrid_overflow_number_bg", btn_bg),
        ("qs_control_header_clock_color", text_main),
        ("qs_control_header_date_color", text_dim),
        ("qs_control_header_tiles_title_color", text_main),
        ("control_center_detail_background_color", card_bg),
        ("control_center_detail_title_text_color", text_main),
        ("control_center_detail_button_text_color", m["qsIconActive"]),
        ("control_center_detail_button_background_color_n", m["accent"]),
        ("control_center_detail_item_selectable_background_color_s", m["accent"]),
        ("recent_tick_anim_color", m["dialerCallBtn"]),
        ("clickable_toast_text_color", text_main),
    ]


def _home_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    menu_bg = m["surfaceCardDark"] if dark else m["surfaceCardLight"]
    return [
        # v15 official keys (18)
        ("icon_title_text_light", m["folderTextDark"]),
        ("icon_title_text_dark", m["folderTextLight"]),
        ("icon_notification_message_bg_color", m["accent"]),
        ("icon_message_text", m["qsIconActive"]),
        ("checkWidgetDisableDrawableBackgroundColor", menu_bg),
        ("miuix_appcompat_checkbox_btn_on_foreground_color_light", m["qsIconActive"]),
        ("miuix_color_blue_light_primary_default", m["accent"]),
        ("search_bar_bg_color_light", _tf._with_alpha_hex(m["surfaceCardLight"], "D8")),
        ("search_bar_stroke_color_light", _tf._with_alpha_hex(m["accentSecondary"], "38")),
        ("search_bar_bg_color_dark", _tf._with_alpha_hex(m["surfaceCardDark"], "D8")),
        ("search_bar_stroke_color_dark", _tf._with_alpha_hex(m["textPrimaryDark"], "2A")),
        ("recent_tv_small_window_background_color", _tf._with_alpha_hex(menu_bg, "52")),
        ("recents_tv_small_window_text_color", m["textPrimaryDark"]),
        ("task_manager_no_recents_text", _tf._with_alpha_hex(text_main, "80")),
        ("recent_menu_bg_color", menu_bg),
        ("recent_tick_anim_color", m["dialerCallBtn"]),
        ("task_manager_text", m["textPrimaryDark"]),
        ("txt_memory_info_color", m["textPrimaryDark"]),
        # OS 1.0.3 live folder & indicator keys
        ("folder_2x2_background_normal_color_light", m["folderBgLight"]),
        ("folder_2x2_background_normal_color_dark", m["folderBgDark"]),
        ("folder_2x2_background_stroke_color_light", _tf._with_alpha_hex(m["accentSecondary"], "40")),
        ("folder_2x2_background_stroke_color_dark", _tf._with_alpha_hex(m["textPrimaryDark"], "33")),
        ("folder_picker_color_light", m["folderBgLight"]),
        ("folder_picker_color_dark", m["folderBgDark"]),
        ("folder_badge_color", m["accent"]),
        ("indicator_color", m["indicatorActive"]),
    ]


def _settings_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    card_bg = m["settingsCardDark"] if dark else m["settingsCardLight"]
    edit_bg = m["surfaceDark"] if dark else _tf._blend_hex(m["settingsBgLight"], m["accentSecondary"], 0.08)
    off_bar = _tf._with_alpha_hex(text_main, "24")
    div_col = _tf._with_alpha_hex(text_main, "14")
    return [
        ("miuix_preference_primary_text_color_light", text_main),
        ("miuix_preference_secondary_text_color_light", text_dim),
        ("miuix_preference_category_text_color_light", text_dim),
        ("miuix_appcompat_action_bar_title_text_color_light", text_main),
        ("miuix_color_blue_light_primary_default", m["accent"]),
        ("miuix_color_blue_light_primary_hover", m["accentPressed"]),
        ("miuix_color_blue_light_primary_pressed", m["accentPressed"]),
        ("miuix_color_blue_light_secondary_default", _tf._with_alpha_hex(m["accent"], "1A")),
        ("miuix_appcompat_dialog_default_bg_color_light", card_bg),
        ("miuix_appcompat_bottom_menu_bg_light", card_bg),
        ("miuix_appcompat_edit_text_bg_color_light", edit_bg),
        ("card_view_background_color", card_bg),
        ("card_view_checked_color", m["accent"]),
        ("card_view_value_color", text_main),
        ("miuix_appcompat_sliding_button_bar_off_normal_color_light", off_bar),
        ("miuix_appcompat_sliding_button_bar_on_light", m["accent"]),
        ("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m["qsIconActive"]),
        ("miuix_appcompat_sliding_btn_slider_off_normal_color_light", m["surfaceCardLight"]),
        ("miuix_appcompat_button_bg_color_normal_light", off_bar),
        ("miuix_preference_first_last_divider_line_light", div_col),
    ]


def _contacts_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    card_bg = m["dialerKeyBgDark"] if dark else m["dialerKeyBgLight"]
    dial_bg = m["dialerBgDark"] if dark else m["dialerBgLight"]
    off_bar = _tf._with_alpha_hex(text_main, "1F")
    return [
        ("contacts_accent_color", m["accent"]),
        ("dialer_title_text_color", text_main),
        ("dialer_item_number_color", text_main),
        ("dialer_item_letter_color", text_dim),
        ("dialer_digits_location_text_color", text_dim),
        ("dialer_menu_item_bg_color_fixed", off_bar),
        ("miuix_color_blue_light_primary_default", m["accent"]),
        ("miuix_appcompat_action_bar_title_text_color_light", text_main),
        ("miuix_appcompat_bottom_menu_bg_light", card_bg),
        ("miuix_appcompat_dialog_default_bg_color_light", card_bg),
        ("miuix_appcompat_edit_text_bg_color_light", dial_bg),
        ("miuix_appcompat_sliding_button_bar_off_normal_color_light", off_bar),
        ("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m["qsIconActive"]),
        ("miuix_preference_primary_text_color_light", text_main),
        ("miuix_preference_secondary_text_color_light", text_dim),
    ]


def _mms_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    card_bg = m["surfaceCardDark"] if dark else m["surfaceCardLight"]
    edit_bg = m["mmsBubbleInDark"] if dark else m["mmsBubbleInLight"]
    off_bar = _tf._with_alpha_hex(text_main, "1F")
    div_col = _tf._with_alpha_hex(text_main, "14")
    return [
        ("miuix_appcompat_action_bar_title_text_color_light", text_main),
        ("miuix_preference_primary_text_color_light", text_main),
        ("conversation_date_color", text_dim),
        ("miuix_preference_secondary_text_color_light", text_dim),
        ("miuix_color_blue_light_primary_default", m["accent"]),
        ("miuix_appcompat_bottom_menu_bg_light", card_bg),
        ("miuix_appcompat_dialog_default_bg_color_light", card_bg),
        ("miuix_appcompat_edit_text_bg_color_light", edit_bg),
        ("border_color", div_col),
        ("new_card_body_bg", _tf._with_alpha_hex(card_bg, "E6")),
        ("miuix_appcompat_sliding_button_bar_off_normal_color_light", off_bar),
        ("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m["qsIconActive"]),
    ]


def _miuix_shared_colors(m: dict, dark: bool) -> list[tuple[str, str]]:
    text_main = m["textPrimaryDark"] if dark else m["textPrimaryLight"]
    text_dim = m["textSecondaryDark"] if dark else m["textSecondaryLight"]
    card_bg = m["surfaceCardDark"] if dark else m["surfaceCardLight"]
    edit_bg = m["surfaceDark"] if dark else _tf._blend_hex(m["surfaceLight"], m["accentSecondary"], 0.08)
    off_bar = _tf._with_alpha_hex(text_main, "24")
    return [
        ("miuix_color_blue_light_primary_default", m["accent"]),
        ("miuix_color_blue_light_primary_hover", m["accentPressed"]),
        ("miuix_color_blue_light_primary_pressed", m["accentPressed"]),
        ("miuix_color_blue_light_secondary_default", _tf._with_alpha_hex(m["accent"], "1A")),
        ("miuix_appcompat_action_bar_title_text_color_light", text_main),
        ("miuix_appcompat_dialog_default_bg_color_light", card_bg),
        ("miuix_appcompat_bottom_menu_bg_light", card_bg),
        ("miuix_appcompat_edit_text_bg_color_light", edit_bg),
        ("miuix_preference_secondary_text_color_light", text_dim),
        ("miuix_preference_category_text_color_light", text_dim),
        ("miuix_appcompat_sliding_button_bar_off_normal_color_light", off_bar),
        ("miuix_appcompat_sliding_btn_slider_on_normal_color_light", m["qsIconActive"]),
        ("miuix_appcompat_sliding_btn_slider_off_normal_color_light", m["surfaceCardLight"]),
    ]


def _xiaomi_lockscreen_xml(
    m: dict,
    has_font: bool,
    has_clock_frame: bool,
    has_lock_badge: bool,
    has_dial: bool = False,
    has_charge_icon: bool = False,
) -> bytes:
    clock_y = int(round(2340 * m["clockYRatio"]))
    mid_y = clock_y - 24
    date_y = clock_y + 84
    c_size = m["clockSize"]
    num_gap = max(24, c_size // 4)
    variant = m["styleVariant"]
    font_attr = ' fontPath="digits.ttf"' if has_font else ""
    colon = _tf._maml_colon_nodes(540, mid_y, c_size, m["clockColor"], variant)
    frame_node = (
        f'    <Image x="540" y="{clock_y}" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        if has_clock_frame else ""
    )
    badge_node = (
        f'  <Image x="540" y="{clock_y - 178}" w="92" h="92" align="center" alignV="center" src="lock_badge.png"/>\n'
        if has_lock_badge else ""
    )
    pill_rad = max(0, min(44, int(m["pillRadius"])))
    card_rad = 6 if variant == "voxel" else 36
    card_stroke = _tf._with_alpha_hex(m["pillBorder"], "66")
    track_col = _tf._with_alpha_hex(m["hintColor"], "40")
    dial_y = 310
    mode_dots = _tf._maml_mode_dots(clock_y + 392, m["accent"], m["hintColor"])
    if has_dial:
        mode2_body = (
            f'    <Image x="330" y="{dial_y}" w="420" h="420" src="clock_dial_day.png"/>\n'
            f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="(#hour12*30)+(#minute*0.5)" src="clock_hand_hour.png"/>\n'
            f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="#minute*6" src="clock_hand_minute.png"/>\n'
            f'    <Image x="330" y="{dial_y}" w="420" h="420" pivotX="210" pivotY="210" rotation="#second*6" src="clock_hand_second.png"/>\n'
            f'    <DateTime x="540" y="{dial_y + 474}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        )
    else:
        mode2_body = (
            f'    <Rectangle x="540" y="{clock_y + 40}" w="760" h="280" cornerRadius="{card_rad},{card_rad}" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{card_stroke}" weight="2"/>\n'
            f'    <DateTime x="540" y="{clock_y - 6}" align="center" alignV="center" size="{max(96, c_size - 16)}" color="{m["clockColor"]}"{font_attr} format="HH:mm"/>\n'
            f'    <DateTime x="540" y="{clock_y + 92}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="yyyy年M月d日 EEEE"/>\n'
        )
    charge_icon_node = (
        '    <Image x="312" y="#screen_height-354" w="44" h="44" align="center" alignV="center" src="lock_charge_icon.png"/>\n'
        if has_charge_icon else ""
    )
    charge_text_node = (
        f'    <Text x="352" y="#screen_height-354" align="left" alignV="center" size="28" color="{m["clockColor"]}" format="正在充电  %d%%" paras="#battery_level"/>\n'
        if has_charge_icon else
        f'    <Text x="540" y="#screen_height-354" align="center" alignV="center" size="28" color="{m["clockColor"]}" format="正在充电  %d%%" paras="#battery_level"/>\n'
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Lockscreen version="2" frameRate="30" displayDesktop="false" screenWidth="1080">\n'
        '  <Var name="clock_mode" expression="0"/>\n'
        '  <Var name="drawer_open" expression="0"/>\n'
        f'  <Var name="display_name" expression="\'{_tf._xml_esc(m["displayName"])}\'" type="string"/>\n'
        '  <Image x="0" y="0" w="1080" h="#screen_height" src="lock_bg.jpg"/>\n'
        '  <Group visibility="eq(#clock_mode,0)">\n'
        f"{frame_node}"
        f'    <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="HH"/>\n'
        f"{colon}"
        f'    <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="mm"/>\n'
        f'    <DateTime x="540" y="{date_y}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,1)">\n'
        f'    <DateTime x="540" y="{clock_y - 68}" align="center" alignV="center" size="184" color="{m["clockColor"]}"{font_attr} format="HH"/>\n'
        f'    <Rectangle x="540" y="{clock_y + 38}" w="180" h="6" cornerRadius="3,3" align="center" alignV="center" fillColor="{m["accent"]}"/>\n'
        f'    <DateTime x="540" y="{clock_y + 148}" align="center" alignV="center" size="184" color="{m["accent"]}"{font_attr} format="mm"/>\n'
        f'    <DateTime x="540" y="{clock_y + 282}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,2)">\n'
        f"{mode2_body}"
        '  </Group>\n'
        f"{mode_dots}"
        f'  <Button x="220" y="{clock_y - 120}" w="640" h="460">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="clock_mode" expression="(#clock_mode+1)%3"/></Trigger></Triggers>\n'
        '  </Button>\n'
        f"{badge_node}"
        f'  <Button x="470" y="{clock_y - 248}" w="140" h="140">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="drawer_open" expression="1-#drawer_open"/></Trigger></Triggers>\n'
        '  </Button>\n'
        '  <Group visibility="eq(#drawer_open,1)">\n'
        f'    <Rectangle x="540" y="#screen_height-460" w="620" h="88" cornerRadius="{pill_rad},{pill_rad}" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
        f'    <Text x="540" y="#screen_height-460" align="center" alignV="center" size="28" color="{m["clockColor"]}" format="电量 %d%%  ·  %s" paras="#battery_level,@display_name"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#battery_state,1)+eq(#battery_state,3)">\n'
        f'    <Rectangle x="540" y="#screen_height-340" w="560" h="108" cornerRadius="{pill_rad},{pill_rad}" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
        f"{charge_icon_node}"
        f"{charge_text_node}"
        f'    <Rectangle x="300" y="#screen_height-312" w="480" h="10" cornerRadius="5,5" fillColor="{track_col}"/>\n'
        f'    <Rectangle x="300" y="#screen_height-312" w="min(max(#battery_level,0),100)*4.8" h="10" cornerRadius="5,5" fillColor="{m["accent"]}"/>\n'
        '  </Group>\n'
        f'  <Text x="540" y="#screen_height-220" align="center" alignV="center" size="28" color="{m["hintColor"]}" text="{_tf._xml_esc(m["unlockHint"])}"/>\n'
        '  <Unlocker name="unlocker" bounceInitSpeed="2000">\n'
        '    <StartPoint x="140" y="#screen_height-380" w="800" h="340"/>\n'
        '    <EndPoint x="140" y="#screen_height-820" w="800" h="240"/>\n'
        '  </Unlocker>\n'
        '</Lockscreen>\n'
    ).encode("utf-8")


def _xiaomi_clock_2x4_xml(m: dict, has_font: bool, has_clock_frame: bool, has_widget_dial: bool = False) -> bytes:
    c_size = max(88, m["clockSize"] - 20)
    mid_y = 160
    num_gap = max(24, c_size // 4)
    font_attr = ' fontPath="digits.ttf"' if has_font else ""
    colon = _tf._maml_colon_nodes(540, mid_y, c_size, m["clockColor"], m["styleVariant"])
    frame_node = (
        '    <Image x="540" y="180" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        if has_clock_frame else ""
    )
    if has_widget_dial:
        mode1_body = (
            '    <Image x="260" y="60" w="240" h="240" src="clock_dial_day.png"/>\n'
            '    <Image x="260" y="60" w="240" h="240" pivotX="120" pivotY="120" rotation="(#hour12*30)+(#minute*0.5)" src="clock_hand_hour.png"/>\n'
            '    <Image x="260" y="60" w="240" h="240" pivotX="120" pivotY="120" rotation="#minute*6" src="clock_hand_minute.png"/>\n'
            f'    <DateTime x="540" y="138" align="left" alignV="center" size="76" color="{m["clockColor"]}"{font_attr} format="M月d日"/>\n'
            f'    <DateTime x="540" y="216" align="left" alignV="center" size="{max(28, m["dateSize"])}" color="{m["accent"]}" format="EEEE"/>\n'
        )
    else:
        mode1_body = (
            f'    <DateTime x="540" y="132" align="center" alignV="center" size="{max(84, c_size - 16)}" color="{m["clockColor"]}"{font_attr} format="HH:mm"/>\n'
            f'    <DateTime x="540" y="226" align="center" alignV="center" size="{max(28, m["dateSize"])}" color="{m["accent"]}" format="M月d日 EEEE"/>\n'
        )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Clock version="2" frameRate="30" type="awesome" useVariableUpdater="DateTime.Minute" screenWidth="1080" resDensity="480" scaleByDensity="false">\n'
        '  <Var name="widget_mode" expression="0"/>\n'
        '  <Group visibility="eq(#widget_mode,0)">\n'
        f"{frame_node}"
        f'    <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="HH"/>\n'
        f"{colon}"
        f'    <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}"{font_attr} format="mm"/>\n'
        f'    <DateTime x="540" y="245" align="center" alignV="center" size="{max(24, m["dateSize"] - 4)}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#widget_mode,1)">\n'
        f"{mode1_body}"
        '  </Group>\n'
        '  <Button x="140" y="20" w="800" h="300">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="widget_mode" expression="(#widget_mode+1)%2"/></Trigger></Triggers>\n'
        '  </Button>\n'
        '</Clock>\n'
    ).encode("utf-8")


def write_xiaomi_full(apk: ZipFile, outer, m: dict, samples: list[bytes], work_dir: Path, zip_cls) -> int:
    modules = 0
    variant = m["styleVariant"]
    home_preview = _tf.render_full_preview(apk, samples, m, "home", PREVIEW_W, PREVIEW_H, False)
    lock_preview = _tf.render_full_preview(apk, samples, m, "lock", PREVIEW_W, PREVIEW_H, False)
    lock_bg = _tf.render_theme_image(apk, _tf.WALL_LOCK, WALL_W, WALL_H, False)
    outer.put_bytes("wallpaper/default_wallpaper.jpg", _tf.render_theme_image(apk, _tf.WALL_HOME_LIGHT, WALL_W, WALL_H, False))
    outer.put_bytes("wallpaper/default_lock_wallpaper.jpg", lock_bg)
    outer.put_bytes("preview/preview_icons_0.jpg", home_preview)
    outer.put_bytes("preview/preview_launcher_0.jpg", home_preview)
    outer.put_bytes("preview/en_US_icons_0.jpg", home_preview)
    outer.put_bytes("preview/en_US_launcher_0.jpg", home_preview)
    outer.put_bytes("preview/preview_lockscreen_0.jpg", lock_preview)

    font_bytes = _td._read_asset_bytes(apk, _td.DIGITS_FONT) if _td.has_dynamic_font(apk) else None
    has_font = bool(font_bytes)
    has_frame = _tf._has_asset(apk, "theme/lock_clock_frame.png")
    has_badge = _tf._has_asset(apk, "theme/lock_badge.png")
    has_charge_icon = _tf._has_asset(apk, "theme/lock_charge_icon.png")
    has_widget_dial = all(_tf._has_asset(apk, f"theme/{fn}") for fn in (
        "clock_dial_day.png", "clock_hand_hour.png", "clock_hand_minute.png",
    ))
    has_dial = has_widget_dial and _tf._has_asset(apk, "theme/clock_hand_second.png")

    # 1. miui.systemui.plugin (control center + brightness/volume sliders)
    plugin_dimens = [
        ("qs_control_brightness_corner_radius", "17.454498dp"),
        ("panel_content_corner_radius", "12.0dp"),
    ]
    plugin_bools = [
        ("expanded_status_bar_darkmode", False),
        ("battery_meter_use_legacy_drawable", False),
    ]
    plugin_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _plugin_colors(m, False), plugin_dimens, plugin_bools),
        "nightmode/theme_values.xml": _miui_values_xml(True, _plugin_colors(m, True), plugin_dimens, plugin_bools),
    }
    slider_rad = 4 if variant == "voxel" else 44
    slider_l = _tf._render_card_nine_patch_pair(
        656, 172, m["qsInactiveBgLight"], _tf._with_alpha_hex(m["accentSecondary"], "38"), slider_rad, variant, 2, 24, 16,
    )[1]
    slider_d = _tf._render_card_nine_patch_pair(
        656, 172, m["qsInactiveBgDark"], _tf._with_alpha_hex(m["textPrimaryDark"], "33"), slider_rad, variant, 2, 24, 16,
    )[1]
    plugin_files[_DAY_DIR + "toggle_slider_background.9.png"] = slider_l
    plugin_files[_NIGHT_DIR + "toggle_slider_background.9.png"] = slider_d
    _put_img_if_present(plugin_files, apk, "theme/qs_tile_on.png", _DAY_DIR + "qs_background_enabled.png", 178, 178)
    _put_img_if_present(plugin_files, apk, "theme/qs_tile_on.png", _NIGHT_DIR + "qs_background_enabled.png", 178, 178)
    _put_img_if_present(plugin_files, apk, "theme/qs_tile_off.png", _DAY_DIR + "qs_background_disabled.png", 178, 178)
    off_dark_src = "theme/qs_tile_off_dark.png" if _tf._has_asset(apk, "theme/qs_tile_off_dark.png") else "theme/qs_tile_off.png"
    _put_img_if_present(plugin_files, apk, off_dark_src, _NIGHT_DIR + "qs_background_disabled.png", 178, 178)
    _put_img_if_present(plugin_files, apk, "theme/vol/vol_media_light.png", _DAY_DIR + "ic_volume_slider_media_enabled.png", 68, 68)
    _put_img_if_present(plugin_files, apk, "theme/vol/vol_media_dark.png", _NIGHT_DIR + "ic_volume_slider_media_enabled.png", 68, 68)
    _put_img_if_present(plugin_files, apk, "theme/vol/vol_media_mute_light.png", _DAY_DIR + "ic_volume_slider_media_disabled.png", 68, 68)
    _put_img_if_present(plugin_files, apk, "theme/vol/vol_media_mute_dark.png", _NIGHT_DIR + "ic_volume_slider_media_disabled.png", 68, 68)
    _put_img_if_present(plugin_files, apk, "theme/indicator_active.png", _DAY_DIR + "qs_page_indicator_dot.png", 16, 16)
    _put_img_if_present(plugin_files, apk, "theme/indicator_active.png", _NIGHT_DIR + "qs_page_indicator_dot.png", 16, 16)
    _tf._put_nested_zip(outer, "miui.systemui.plugin", work_dir, zip_cls, plugin_files)
    modules += 1

    # 2. com.android.systemui (notifications, status bar, heads-up)
    hu_rad = 6 if variant == "voxel" else 36
    hu_l = _tf._render_card_nine_patch_pair(
        302, 142, _tf._with_alpha_hex(m["surfaceCardLight"], "F5"),
        _tf._with_alpha_hex(m["accentSecondary"], "38"), hu_rad, variant, 2, 24, 18,
    )[1]
    hu_d = _tf._render_card_nine_patch_pair(
        302, 142, _tf._with_alpha_hex(m["surfaceCardDark"], "F5"),
        _tf._with_alpha_hex(m["textPrimaryDark"], "33"), hu_rad, variant, 2, 24, 18,
    )[1]
    sysui_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _sysui_colors(m, False), (), plugin_bools),
        "nightmode/theme_values.xml": _miui_values_xml(True, _sysui_colors(m, True), (), plugin_bools),
        _DAY_DIR + "notification_heads_up_transparent_bg.9.png": hu_l,
        _NIGHT_DIR + "notification_heads_up_transparent_bg.9.png": hu_d,
    }
    _tf._put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, sysui_files)
    modules += 1

    # 3. com.miui.home (launcher, folders, search bar)
    home_dimens = [
        ("folder_preview_width", "45.0dp"),
        ("folder_preview_height", "45.0dp"),
        ("folder_preview_item_padding", "0.3dp"),
    ]
    sb_rad = 4 if variant == "voxel" else 42
    sb_l = _tf._render_soft_pill_pair(
        156, 126, _tf._with_alpha_hex(m["surfaceCardLight"], "D8"),
        _tf._with_alpha_hex(m["accentSecondary"], "40"), sb_rad,
    )[1]
    sb_d = _tf._render_soft_pill_pair(
        156, 126, _tf._with_alpha_hex(m["surfaceCardDark"], "D8"),
        _tf._with_alpha_hex(m["textPrimaryDark"], "33"), sb_rad,
    )[1]
    home_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _home_colors(m, False), home_dimens),
        "nightmode/theme_values.xml": _miui_values_xml(True, _home_colors(m, True), home_dimens),
        _DAY_DIR + "bg_search_bar_light.9.png": sb_l,
        _DAY_DIR + "bg_search_bar_dark.9.png": sb_d,
        _NIGHT_DIR + "bg_search_bar_light.9.png": sb_d,
        _NIGHT_DIR + "bg_search_bar_dark.9.png": sb_d,
    }
    _put_img_if_present(home_files, apk, "theme/folder_bg.png", _DAY_DIR + "folder_background.png", 256, 256)
    fbg_dark_src = "theme/folder_bg_dark.png" if _tf._has_asset(apk, "theme/folder_bg_dark.png") else "theme/folder_bg.png"
    _put_img_if_present(home_files, apk, fbg_dark_src, _NIGHT_DIR + "folder_background.png", 256, 256)
    _put_img_if_present(home_files, apk, "theme/folder_icon_cover.png", _DAY_DIR + "folder_icon_cover.png", 256, 256)
    _put_img_if_present(home_files, apk, "theme/folder_icon_cover.png", _NIGHT_DIR + "folder_icon_cover.png", 256, 256)
    _tf._put_nested_zip(outer, "com.miui.home", work_dir, zip_cls, home_files)
    modules += 1

    # 4. com.android.settings (miuix colors + 6 official 84x84 icons + compiled window bg .9.png)
    settings_dimens = [("miuix_preference_high_light_radius", "18dp")]
    win_l = _tf._render_solid_nine_patch_pair(12, 22, m["settingsBgLight"])[1]
    win_d = _tf._render_solid_nine_patch_pair(12, 22, m["settingsBgDark"])[1]
    settings_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _settings_colors(m, False), settings_dimens),
        "nightmode/theme_values.xml": _miui_values_xml(True, _settings_colors(m, True), settings_dimens),
        _DAY_DIR + "miuix_appcompat_settings_window_bg_light.9.png": win_l,
        _NIGHT_DIR + "miuix_appcompat_settings_window_bg_light.9.png": win_d,
    }
    for src_kind, dst_name in MIUI_SETTINGS_ICONS:
        src_rel = f"theme/settings/{src_kind}.png"
        _put_img_if_present(settings_files, apk, src_rel, _DAY_DIR + dst_name, 84, 84)
        _put_img_if_present(settings_files, apk, src_rel, _NIGHT_DIR + dst_name, 84, 84)
    _tf._put_nested_zip(outer, "com.android.settings", work_dir, zip_cls, settings_files)
    modules += 1

    # 5. com.android.contacts (keep default_theme=true because no dial_num_*.png image digits are bundled)
    contacts_bools_l = [
        ("default_theme", True),
        ("status_bar_color_enable", False),
        ("status_bar_color_white", False),
    ]
    contacts_bools_d = [
        ("default_theme", True),
        ("status_bar_color_enable", False),
        ("status_bar_color_white", True),
    ]
    call_rad = 4 if variant == "voxel" else 48
    sim_n = _tf._render_card_nine_patch_pair(
        177, 138, m["dialerCallBtn"], _tf._with_alpha_hex(m["dialerCallBtn"], "CC"), call_rad, variant, 2, 20, 16,
    )[1]
    sim_p = _tf._render_card_nine_patch_pair(
        177, 138, _tf._blend_hex(m["dialerCallBtn"], "#FF000000", 0.16),
        _tf._with_alpha_hex(m["dialerCallBtn"], "DD"), call_rad, variant, 2, 20, 16,
    )[1]
    btn_p_l = _tf._render_card_nine_patch_pair(
        120, 96, _tf._with_alpha_hex(m["accent"], "28"),
        _tf._with_alpha_hex(m["accent"], "44"), 4 if variant == "voxel" else 20, variant, 1, 14, 12,
    )[1]
    btn_p_d = _tf._render_card_nine_patch_pair(
        120, 96, _tf._with_alpha_hex(m["accent"], "38"),
        _tf._with_alpha_hex(m["accent"], "55"), 4 if variant == "voxel" else 20, variant, 1, 14, 12,
    )[1]
    contacts_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _contacts_colors(m, False), (), contacts_bools_l),
        "nightmode/theme_values.xml": _miui_values_xml(True, _contacts_colors(m, True), (), contacts_bools_d),
        _DAY_DIR + "btn_call_sim1_normal.9.png": sim_n,
        _DAY_DIR + "btn_call_sim1_press.9.png": sim_p,
        _DAY_DIR + "dialer_button_pressed.9.png": btn_p_l,
        _NIGHT_DIR + "btn_call_sim1_normal.9.png": sim_n,
        _NIGHT_DIR + "btn_call_sim1_press.9.png": sim_p,
        _NIGHT_DIR + "dialer_button_pressed.9.png": btn_p_d,
    }
    _put_img_if_present(contacts_files, apk, "theme/dial_call.png", _DAY_DIR + "dialer_btn_call_normal.png", 80, 80)
    _put_img_if_present(contacts_files, apk, "theme/dial_call.png", _DAY_DIR + "dialer_btn_call_pressed.png", 80, 80)
    _put_img_if_present(contacts_files, apk, "theme/dial_call.png", _NIGHT_DIR + "dialer_btn_call_normal.png", 80, 80)
    _put_img_if_present(contacts_files, apk, "theme/dial_call.png", _NIGHT_DIR + "dialer_btn_call_pressed.png", 80, 80)
    _put_img_if_present(contacts_files, apk, "theme/dial_del.png", _DAY_DIR + "dialer_digits_clear_btn_normal.png", 80, 80)
    _put_img_if_present(contacts_files, apk, "theme/dial_del.png", _NIGHT_DIR + "dialer_digits_clear_btn_normal.png", 80, 80)
    _tf._put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, contacts_files)
    modules += 1

    # 6. com.android.mms (254x170 compiled npTc bubbles using exact v15 names incl. message_bubble_out_last_bg.9.png)
    bub_rad = 6 if variant == "voxel" else 34
    bub_out = _tf._render_card_nine_patch_pair(
        254, 170, m["mmsBubbleOut"], _tf._with_alpha_hex(m["accentPressed"], "66"), bub_rad, variant, 2, 28, 22,
    )[1]
    bub_out_mi = _tf._render_card_nine_patch_pair(
        254, 170, _tf._blend_hex(m["mmsBubbleOut"], m["accentSecondary"], 0.18),
        _tf._with_alpha_hex(m["accentPressed"], "66"), bub_rad, variant, 2, 28, 22,
    )[1]
    bub_in_l = _tf._render_card_nine_patch_pair(
        254, 170, m["mmsBubbleInLight"], _tf._with_alpha_hex(m["accentSecondary"], "38"), bub_rad, variant, 2, 28, 22,
    )[1]
    bub_in_d = _tf._render_card_nine_patch_pair(
        254, 170, m["mmsBubbleInDark"], _tf._with_alpha_hex(m["textPrimaryDark"], "33"), bub_rad, variant, 2, 28, 22,
    )[1]
    mms_files: dict[str, bytes] = {
        "theme_values.xml": _miui_values_xml(False, _mms_colors(m, False)),
        "nightmode/theme_values.xml": _miui_values_xml(True, _mms_colors(m, True)),
        _DAY_DIR + "message_bubble_out_bg_n.9.png": bub_out,
        _DAY_DIR + "message_bubble_out_last_bg.9.png": bub_out,
        _DAY_DIR + "mi_message_bubble_out_bg_n.9.png": bub_out_mi,
        _DAY_DIR + "message_bubble_in_bg_n.9.png": bub_in_l,
        _NIGHT_DIR + "message_bubble_out_bg_n.9.png": bub_out,
        _NIGHT_DIR + "message_bubble_out_last_bg.9.png": bub_out,
        _NIGHT_DIR + "mi_message_bubble_out_bg_n.9.png": bub_out_mi,
        _NIGHT_DIR + "message_bubble_in_bg_n.9.png": bub_in_d,
    }
    _put_img_if_present(mms_files, apk, "theme/mms_empty.png", _DAY_DIR + "ic_conversation_empty.png", 240, 240)
    _put_img_if_present(mms_files, apk, "theme/mms_empty.png", _NIGHT_DIR + "ic_conversation_empty.png", 240, 240)
    _tf._put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, mms_files)
    modules += 1

    # 7. com.miui.securitycenter (3 real ASCII v15 keys)
    _tf._put_nested_zip(outer, "com.miui.securitycenter", work_dir, zip_cls, {
        "theme_values.xml": _miui_values_xml(False, [
            ("notification_memory_text", m["textPrimaryLight"]),
            ("notification_title_text_color", m["textPrimaryLight"]),
            ("notification_memory_summary", m["textSecondaryLight"]),
        ]),
        "nightmode/theme_values.xml": _miui_values_xml(True, [
            ("notification_memory_text", m["textPrimaryDark"]),
            ("notification_title_text_color", m["textPrimaryDark"]),
            ("notification_memory_summary", m["textSecondaryDark"]),
        ]),
    })
    modules += 1

    # 8. framework-res (system_neutral2_500 with package="android")
    _tf._put_nested_zip(outer, "framework-res", work_dir, zip_cls, {
        "theme_values.xml": _miui_values_xml(False, [("system_neutral2_500", m["textSecondaryLight"])]),
        "nightmode/theme_values.xml": _miui_values_xml(True, [("system_neutral2_500", m["textSecondaryDark"])]),
    })
    modules += 1

    # 9. framework-miui-res (shared miuix_* tokens verified across settings/mms/contacts)
    _tf._put_nested_zip(outer, "framework-miui-res", work_dir, zip_cls, {
        "theme_values.xml": _miui_values_xml(False, _miuix_shared_colors(m, False)),
        "nightmode/theme_values.xml": _miui_values_xml(True, _miuix_shared_colors(m, True)),
    })
    modules += 1

    # 10. lockscreen (3-mode interactive MAML, responsive #screen_height, conditional assets)
    lock_files: dict[str, bytes] = {
        "advance/manifest.xml": _xiaomi_lockscreen_xml(m, has_font, has_frame, has_badge, has_dial, has_charge_icon),
        "advance/lock_bg.jpg": lock_bg,
    }
    _put_img_if_present(lock_files, apk, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260)
    _put_img_if_present(lock_files, apk, "theme/lock_badge.png", "advance/lock_badge.png", 160, 160)
    for src_rel, dst_name, sz in (
        ("theme/clock_dial_day.png", "advance/clock_dial_day.png", (420, 420)),
        ("theme/clock_hand_hour.png", "advance/clock_hand_hour.png", (420, 420)),
        ("theme/clock_hand_minute.png", "advance/clock_hand_minute.png", (420, 420)),
        ("theme/clock_hand_second.png", "advance/clock_hand_second.png", (420, 420)),
        ("theme/lock_charge_icon.png", "advance/lock_charge_icon.png", (64, 64)),
    ):
        _put_img_if_present(lock_files, apk, src_rel, dst_name, sz[0], sz[1])
    if has_font and font_bytes:
        lock_files["advance/digits.ttf"] = font_bytes
    _tf._put_nested_zip(outer, "lockscreen", work_dir, zip_cls, lock_files)
    modules += 1

    # 11. clock_2x4 (dual-mode interactive widget, conditional frame/dial/font)
    clock_files: dict[str, bytes] = {
        "advance/manifest.xml": _xiaomi_clock_2x4_xml(m, has_font, has_frame, has_widget_dial),
    }
    _put_img_if_present(clock_files, apk, "theme/lock_clock_frame.png", "advance/lock_clock_frame.png", 640, 260)
    for src_rel, dst_name in (
        ("theme/clock_dial_day.png", "advance/clock_dial_day.png"),
        ("theme/clock_hand_hour.png", "advance/clock_hand_hour.png"),
        ("theme/clock_hand_minute.png", "advance/clock_hand_minute.png"),
    ):
        _put_img_if_present(clock_files, apk, src_rel, dst_name, 240, 240)
    if has_font and font_bytes:
        clock_files["advance/digits.ttf"] = font_bytes
    _tf._put_nested_zip(outer, "clock_2x4", work_dir, zip_cls, clock_files)
    modules += 1

    return modules
