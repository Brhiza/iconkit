"""Official Huawei HarmonyOS/EMUI 12.0 (.hwt) and Honor MagicOS 8.1 (.hnt) theme module writers.

Derived strictly from official Theme Studio 11.0.20.310 (spec 12.0) and HnThemeEditor 2.6.0 (spec 8.1).
All .9.png outputs use compiled binary npTc chunks matching official editor exports.
"""
from __future__ import annotations

from pathlib import Path
from zipfile import ZipFile

try:
    from theme_full import (
        WALL_HOME_LIGHT,
        WALL_LAND,
        WALL_LOCK,
        _blend_hex,
        _color_xml,
        _has_asset,
        _maml_colon_nodes,
        _put_nested_zip,
        _render_card_nine_patch_pair,
        _render_solid_nine_patch_pair,
        _with_alpha_hex,
        _xml_esc,
        render_full_preview,
        render_theme_image,
    )
except ImportError:
    from .theme_full import (
        WALL_HOME_LIGHT,
        WALL_LAND,
        WALL_LOCK,
        _blend_hex,
        _color_xml,
        _has_asset,
        _maml_colon_nodes,
        _put_nested_zip,
        _render_card_nine_patch_pair,
        _render_solid_nine_patch_pair,
        _with_alpha_hex,
        _xml_esc,
        render_full_preview,
        render_theme_image,
    )

# Official 12.0 / 8.1 semantic accents preserved verbatim
_HW_RED = "#FFE84026"
_HW_GREEN = "#FF64BB5C"
_HN_RED = "#FFFA2A2D"
_HN_GREEN = "#FF41BA41"
_TRANSPARENT = "#00000000"


def _hw_unlock_xml() -> bytes:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<HWTheme>\n"
        '  <item style="slide"/>\n'
        '  <item package="com.huawei.ucdlockscreen"/>\n'
        '  <item dynamicPath="lockscreen"/>\n'
        '  <item minversion="2.0.24"/>\n'
        '  <item maxHeight="2160"/>\n'
        '  <item baseVersion="6.0"/>\n'
        '  <item engineType="HWThemeEngine"/>\n'
        '  <item supportChargingAnim="false"/>\n'
        "</HWTheme>\n"
    ).encode("utf-8")


def _hn_unlock_xml() -> bytes:
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<HnTheme>\n"
        '  <item style="slide"/>\n'
        '  <item package="com.hihonor.android.thememanager"/>\n'
        '  <item dynamicPath="lockscreen"/>\n'
        '  <item minversion="3.0.0"/>\n'
        '  <item maxHeight="2160"/>\n'
        '  <ScreenGesture type="swipe" required="true" directions="left"/>\n'
        '  <UseSysSmallTool required="true"/>\n'
        "</HnTheme>\n"
    ).encode("utf-8")


def _hw_hn_lockscreen_xml(m: dict, has_frame: bool, has_badge: bool,
                          has_charge: bool, has_dial: bool) -> bytes:
    clock_y = int(round(2160 * m["clockYRatio"]))
    mid_y = clock_y - 24
    date_y = clock_y + 84
    c_size = m["clockSize"]
    num_gap = max(24, c_size // 4)
    colon = _maml_colon_nodes(540, mid_y, c_size, m["clockColor"], m["styleVariant"])
    dial_y = 310
    pill_rad = max(14, min(54, int(m["pillRadius"])))
    hint_66 = _with_alpha_hex(m["hintColor"], "66")
    hint_40 = _with_alpha_hex(m["hintColor"], "40")
    frame_node = (
        f'    <Image x="540" y="{clock_y}" w="640" h="260" align="center" alignV="center" src="lock_clock_frame.png"/>\n'
        if has_frame
        else f'    <Rectangle x="540" y="{clock_y}" w="640" h="260" cornerRadius="36,36" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
    )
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
            f'    <Rectangle x="540" y="{clock_y}" w="640" h="260" cornerRadius="36,36" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
            f'    <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="HH"/>\n'
            f"{colon}"
            f'    <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="mm"/>\n'
            f'    <DateTime x="540" y="{date_y}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        )
    dot_y = clock_y + 392
    dots = "".join(
        f'  <Rectangle x="{x}" y="{dot_y}" w="12" h="12" cornerRadius="6,6" align="center" alignV="center" fillColor="{hint_66}" visibility="ne(#clock_mode,{idx})"/>\n'
        f'  <Rectangle x="{x}" y="{dot_y}" w="12" h="12" cornerRadius="6,6" align="center" alignV="center" fillColor="{m["accent"]}" visibility="eq(#clock_mode,{idx})"/>\n'
        for idx, x in enumerate((516, 540, 564))
    )
    badge_node = (
        f'  <Image x="540" y="{clock_y - 178}" w="92" h="92" align="center" alignV="center" src="lock_badge.png"/>\n'
        if has_badge
        else ""
    )
    charge_head = (
        '    <Image x="312" y="#screen_height-354" w="44" h="44" align="center" alignV="center" src="lock_charge_icon.png"/>\n'
        f'    <Text x="352" y="#screen_height-354" align="left" alignV="center" size="28" color="{m["clockColor"]}" format="正在充电  %d%%" paras="#battery_level"/>\n'
        if has_charge
        else f'    <Text x="540" y="#screen_height-354" align="center" alignV="center" size="28" color="{m["clockColor"]}" format="正在充电  %d%%" paras="#battery_level"/>\n'
    )
    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<Lockscreen displayDesktop="true" frameRate="60" screenWidth="1080" version="1" vibrate="false">\n'
        '  <Var name="clock_mode" expression="0"/>\n'
        '  <Var name="drawer_open" expression="0"/>\n'
        f'  <Var name="displayName" expression="\'{_xml_esc(m["displayName"])}\'" type="string"/>\n'
        '  <Image x="0" y="0" w="1080" h="#screen_height" src="lock_bg.jpg"/>\n'
        '  <Group visibility="eq(#clock_mode,0)">\n'
        f"{frame_node}"
        f'    <DateTime x="{540 - num_gap}" y="{mid_y}" align="right" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="HH"/>\n'
        f"{colon}"
        f'    <DateTime x="{540 + num_gap}" y="{mid_y}" align="left" alignV="center" size="{c_size}" color="{m["clockColor"]}" format="mm"/>\n'
        f'    <DateTime x="790" y="{mid_y + 28}" align="left" alignV="center" size="34" color="{m["dateColor"]}" format="ss"/>\n'
        f'    <DateTime x="540" y="{date_y}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,1)">\n'
        f'    <DateTime x="540" y="{clock_y - 68}" align="center" alignV="center" size="184" color="{m["clockColor"]}" format="HH"/>\n'
        f'    <Rectangle x="540" y="{clock_y + 38}" w="180" h="6" cornerRadius="3,3" align="center" alignV="center" fillColor="{m["accentSecondary"]}"/>\n'
        f'    <DateTime x="540" y="{clock_y + 148}" align="center" alignV="center" size="184" color="{m["accent"]}" format="mm"/>\n'
        f'    <DateTime x="540" y="{clock_y + 282}" align="center" alignV="center" size="{m["dateSize"]}" color="{m["dateColor"]}" format="M月d日 EEEE"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#clock_mode,2)">\n'
        f"{mode2_body}"
        '  </Group>\n'
        f'  <Button x="220" y="{clock_y - 120}" w="640" h="460">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="clock_mode" expression="(#clock_mode+1)%3"/></Trigger></Triggers>\n'
        '  </Button>\n'
        f"{dots}"
        f"{badge_node}"
        f'  <Button x="470" y="{clock_y - 248}" w="140" h="140">\n'
        '    <Triggers><Trigger action="up"><VariableCommand name="drawer_open" expression="1-#drawer_open"/></Trigger></Triggers>\n'
        '  </Button>\n'
        '  <Group visibility="eq(#drawer_open,1)">\n'
        f'    <Rectangle x="540" y="{clock_y + 464}" w="620" h="88" cornerRadius="44,44" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
        f'    <Text x="540" y="{clock_y + 464}" align="center" alignV="center" size="28" color="{m["clockColor"]}" format="电量 %d%%  ·  %s" paras="#battery_level,@displayName"/>\n'
        '  </Group>\n'
        '  <Group visibility="eq(#battery_state,1)+eq(#battery_state,3)">\n'
        f'    <Rectangle x="540" y="#screen_height-340" w="560" h="108" cornerRadius="{pill_rad},{pill_rad}" align="center" alignV="center" fillColor="{m["pillFill"]}" strokeColor="{m["pillBorder"]}" weight="2"/>\n'
        f"{charge_head}"
        f'    <Rectangle x="300" y="#screen_height-312" w="480" h="10" cornerRadius="5,5" fillColor="{hint_40}"/>\n'
        f'    <Rectangle x="300" y="#screen_height-312" w="min(max(#battery_level,0),100)*4.8" h="10" cornerRadius="5,5" fillColor="{m["accent"]}"/>\n'
        '  </Group>\n'
        f'  <Text x="540" y="#screen_height-180" align="center" alignV="center" size="28" color="{m["hintColor"]}" text="{_xml_esc(m["unlockHint"])}"/>\n'
        '  <Unlocker name="unlocker" bounceInitSpeed="2000">\n'
        '    <StartPoint x="140" y="#screen_height-380" w="800" h="340"/>\n'
        '    <EndPoint x="140" y="#screen_height-820" w="800" h="240"/>\n'
        '  </Unlocker>\n'
        "</Lockscreen>\n"
    ).encode("utf-8")


def _write_dynamic_unlock(apk: ZipFile, outer, m: dict, lock_wall: bytes, unlock_xml: bytes) -> None:
    has_frame = _has_asset(apk, "theme/lock_clock_frame.png")
    has_badge = _has_asset(apk, "theme/lock_badge.png")
    has_charge = _has_asset(apk, "theme/lock_charge_icon.png")
    dial_keys = (
        "theme/clock_dial_day.png",
        "theme/clock_hand_hour.png",
        "theme/clock_hand_minute.png",
        "theme/clock_hand_second.png",
    )
    has_dial = all(_has_asset(apk, k) for k in dial_keys)
    outer.put_bytes("unlock/theme.xml", unlock_xml, deflate=True)
    outer.put_bytes(
        "unlock/lockscreen/manifest.xml",
        _hw_hn_lockscreen_xml(m, has_frame, has_badge, has_charge, has_dial),
        deflate=True,
    )
    outer.put_bytes("unlock/lockscreen/lock_bg.jpg", lock_wall)
    if has_frame:
        outer.put_bytes("unlock/lockscreen/lock_clock_frame.png", render_theme_image(apk, "theme/lock_clock_frame.png", 640, 260, png=True))
    if has_badge:
        outer.put_bytes("unlock/lockscreen/lock_badge.png", render_theme_image(apk, "theme/lock_badge.png", 92, 92, png=True))
    if has_charge:
        outer.put_bytes("unlock/lockscreen/lock_charge_icon.png", render_theme_image(apk, "theme/lock_charge_icon.png", 64, 64, png=True))
    if has_dial:
        for k in dial_keys:
            outer.put_bytes(f"unlock/lockscreen/{Path(k).name}", render_theme_image(apk, k, 420, 420, png=True))


def _hw_framework_colors(m: dict) -> list[tuple[str, str]]:
    """All 87 official Huawei 12.0 framework-res-hwext/theme.xml color keys."""
    acc = m["accent"]
    bg = m["surfaceLight"]
    card = m["surfaceCardLight"]
    subbg = _blend_hex(bg, m["textPrimaryLight"], 0.04)
    pri = m["textPrimaryLight"]
    sec = m["textSecondaryLight"]
    inv = m["surfaceCardLight"]
    # Semi-transparent light bar/mask tokens derived from card/surface
    toolbar_bg = _with_alpha_hex(card, "F2")
    appbar_e6 = _with_alpha_hex(card, "E6")
    bar_blur = _with_alpha_hex(m["surfaceDark"], "FE")
    bar_blur_light = _with_alpha_hex(card, "FE")
    ctl_norm = _with_alpha_hex(pri, "19")
    ctl_hover = _with_alpha_hex(pri, "0C")
    div_h = _with_alpha_hex(pri, "33")
    div_sub = _with_alpha_hex(pri, "08")
    icon_e5 = _with_alpha_hex(pri, "E5")
    hint_99 = _with_alpha_hex(pri, "99")
    edge_66 = _with_alpha_hex(pri, "66")
    icon_4d = _with_alpha_hex(pri, "4D")
    icon_3f = _with_alpha_hex(pri, "3F")
    icon_33 = _with_alpha_hex(pri, "33")
    white_33 = _with_alpha_hex(card, "33")
    dis_0e = _with_alpha_hex(pri, "0E")
    return [
        ("emui_appbar_bg", card),
        ("emui_appbar_subbg", subbg),
        ("emui_appbar_bg_blur", bar_blur),
        ("hwtoolbar_background", appbar_e6),
        ("emui_toolbar_bg", toolbar_bg),
        ("emui_toolbar_subbg", subbg),
        ("emui_toolbar_bg_blur", bar_blur),
        ("emui_bottombar_bg", toolbar_bg),
        ("emui_bottombar_bg_blur", bar_blur_light),
        ("emui_navigationbar_bg", _with_alpha_hex(card, "F2")),
        ("emui_navigationbar_bg_blur", bar_blur),
        ("navigationbar_emui_light", _with_alpha_hex(card, "F2")),
        ("emui_subtab_bg", appbar_e6),
        ("emui_subtab_bg_blur", bar_blur),
        ("emui_color_tips_bg", _blend_hex(m["surfaceDark"], card, 0.25)),
        ("emui_color_bg", bg),
        ("emui_control_normal", ctl_norm),
        ("emui_control_hover", ctl_hover),
        ("emui_button_default", ctl_hover),
        ("emui_inputbox_bg", card),
        ("emui_inputbox_subbg", ctl_hover),
        ("emui_card_panel_bg", _with_alpha_hex(subbg, "33")),
        ("emui_card_bg", card),
        ("emui_bottomsheet_bg", subbg),
        ("emui_color_divider_horizontal", div_h),
        ("emui_color_connected", _HW_GREEN),
        ("emui_accent", acc),
        ("editor_cursor_light", acc),
        ("editor_drag_ball_outside_light", acc),
        ("editor_drag_bar_light", acc),
        ("emui_functional_blue", acc),
        ("emui_switch_bg_on", acc),
        ("hwsubtab_emui_subtab_text_on", acc),
        ("emui_subtab_text_on", acc),
        ("hwsubtab_indicator_color", acc),
        ("emui_subtab_line_on", acc),
        ("emui_bottombar_icon_on", acc),
        ("emui_bottombar_icon_on_auxcolor_01", _with_alpha_hex(card, "CC")),
        ("emui_bottombar_icon_on_auxcolor_02", _with_alpha_hex(acc, "99")),
        ("emui_bottombar_text_on", acc),
        ("emui_control_focused_outline", acc),
        ("emui_badge_red", _HW_RED),
        ("emui_functional_red", _HW_RED),
        ("emui_color_progress", sec),
        ("emui_progress", sec),
        ("emui_primary", pri),
        ("emui_spinner_icon", icon_e5),
        ("emui_color_spinner_icon", icon_e5),
        ("emui_text_primary", pri),
        ("emui_appbar_icon", icon_e5),
        ("emui_appbar_icon_pressed", icon_e5),
        ("emui_appbar_title", icon_e5),
        ("emui_toolbar_icon", icon_e5),
        ("emui_toolbar_icon_actived", acc),
        ("emui_toolbar_icon_pressed", icon_e5),
        ("emui_toolbar_text", icon_e5),
        ("emui_toolbar_text_actived", acc),
        ("emui_toolbar_text_pressed", icon_e5),
        ("hwsubtab_emui_subtab_text_off", hint_99),
        ("emui_subtab_text_off", inv),
        ("emui_bottombar_icon_off", icon_33),
        ("emui_bottombar_icon_off_auxcolor_01", icon_3f),
        ("emui_bottombar_icon_off_auxcolor_02", edge_66),
        ("emui_bottombar_text_off", hint_99),
        ("emui_text_hint", hint_99),
        ("emui_icon_tertiary", icon_4d),
        ("emui_secondary", hint_99),
        ("emui_appbar_subtitle", hint_99),
        ("emui_fastscroll_lable_bg", _blend_hex(bg, pri, 0.09)),
        ("emui_color_subbg", subbg),
        ("emui_switch_bg_off", white_33),
        ("switch_track_off_bg_emui", white_33),
        ("switch_off_disable_emui", dis_0e),
        ("emui_checkbox_boxedge", edge_66),
        ("emui_switch_outline_off", edge_66),
        ("emui_white_bg", white_33),
        ("emui_dialog_bg_blur", _with_alpha_hex(subbg, "B8")),
        ("emui_dialog_bg", card),
        ("emui_toast_bg", _blend_hex(m["surfaceDark"], card, 0.25)),
        ("emui_color_subheader_divider", div_sub),
        ("clickeffic_default_color_emui", ctl_norm),
        ("emui_color_fg", icon_33),
        ("emui_color_fg_inverse", inv),
        ("emui_color_gray_10", _blend_hex(m["surfaceDark"], card, 0.06)),
        ("emui_color_gray_7", sec),
        ("emui_text_primary_inverse", inv),
        ("emui_primary_inverse", inv),
    ]


def _hw_sysui_colors(m: dict) -> list[tuple[str, str]]:
    """All 14 official Huawei 12.0 com.android.systemui/theme.xml color keys."""
    acc = m["accent"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    return [
        ("qs_customize_background_color1", _with_alpha_hex(card, "99")),
        ("ripple_drawable_dark_color", _with_alpha_hex(pri, "19")),
        ("notification_button_pressed_bg_color", _with_alpha_hex(pri, "19")),
        ("notification_background_color_without_alpha", card),
        ("edit_line_color", _with_alpha_hex(pri, "33")),
        ("qs_tile_tint_on", m["qsIconActive"]),
        ("emui_control_normal", _with_alpha_hex(pri, "19")),
        ("emui_accent", acc),
        ("volume_image_color", acc),
        ("volume_progress_back_color", _with_alpha_hex(pri, "19")),
        ("volume_background_color", _with_alpha_hex(card, "B8")),
        ("volume_background_lower_color", _with_alpha_hex(card, "F2")),
        ("volume_unfocus", _with_alpha_hex(pri, "61")),
        ("volume_line_color", _with_alpha_hex(pri, "61")),
    ]


def _hw_launcher_colors(m: dict, dyn_meta: dict | None) -> list[tuple[str, str]]:
    """All 13 official Huawei 12.0 com.huawei.android.launcher/theme.xml color keys."""
    acc = m["accent"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    cal_date = (dyn_meta or {}).get("calendarDateColor") or pri
    cal_shadow = (dyn_meta or {}).get("calendarShadowColor") or _TRANSPARENT
    return [
        ("folder_background_simple", card),
        ("workspace_app_text_color", "#FFFFFFFF"),
        ("folder_app_text_color", m["folderTextLight"]),
        ("widget_text_color", "#FFFFFFFF"),
        ("calendar_dynamic_date", cal_date),
        ("calendar_dynamic", acc),
        ("calendar_dynamic_shadow", cal_shadow),
        ("clock_dynamic_icon_color", pri),
        ("alphaindexer_pop_text_color", pri),
        ("ic_home_checkbox_off_center_color", card),
        ("ic_home_checkbox_off_rim_color", pri),
        ("drawer_select_letter", acc),
        ("emui_card_panel_bg", _with_alpha_hex(_blend_hex(m["surfaceLight"], pri, 0.08), "33")),
    ]


def _hw_contacts_colors(m: dict) -> list[tuple[str, str]]:
    """All 37 official Huawei 12.0 com.android.contacts/theme.xml keys (retains official typos)."""
    acc = m["accent"]
    acc_p = m["accentPressed"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    call = m["dialerCallBtn"]
    call_sh = _with_alpha_hex(call, "4D")
    acc_sh = _with_alpha_hex(acc, "4D")
    toolbar_bg = _with_alpha_hex(card, "F2")
    return [
        ("emui_toolbar_bg", toolbar_bg),
        ("emui_toolbar_bg_blur", _with_alpha_hex(m["surfaceDark"], "FE")),
        ("hwfab_bg", acc),
        ("emui_fab_bg_normal", acc),
        ("hwfab_pressed", acc_p),
        ("emui_fab_bg_pressed", acc_p),
        ("hwfab_shadow_start", acc_sh),
        ("emui_fab_shadow_start", acc_sh),
        ("hwfab_shadow_end", acc_sh),
        ("emui_fab_shadow_end", acc_sh),
        ("dial_fab_backgrounp", call),
        ("dial_fab_backgrounp_pressed", _blend_hex(call, "#FF000000", 0.14)),
        ("dial_fab_backgrounp_focue", call),
        ("dial_hwfab_shadow_start", call_sh),
        ("dial_hwfab_shadow_end", call_sh),
        ("hwfab_icon_start", "#FFFFFFFF"),
        ("emui_fab_icon_start", "#FFFFFFFF"),
        ("hwfab_icon_end", "#FFFFFFFF"),
        ("emui_fab_icon_end", "#FFFFFFFF"),
        ("contact_svg_icon_base_green_color_a", call),
        ("contact_svg_icon_base_grey_color_c", _blend_hex(m["surfaceLight"], pri, 0.16)),
        ("bottom_tab_bg", toolbar_bg),
        ("tips_and_divider_color", _with_alpha_hex(pri, "0C")),
        ("hwsubtab_emui_color_bg", _with_alpha_hex(card, "00")),
        ("editor_default_avatar_element_icon", _with_alpha_hex(card, "E5")),
        ("hwsubtab_emui_subtab_text_on", acc),
        ("hwsubtab_indicator_color", acc),
        ("hwsubtab_emui_subtab_text_off", _with_alpha_hex(pri, "99")),
        ("background_change", "#00000002"),
        ("hicall_recent_call_type_image", _with_alpha_hex(card, "66")),
        ("hwdotspageindicator_emui_gray_3", _with_alpha_hex(pri, "99")),
        ("emui_accent", acc),
        ("emui_functional_blue", acc),
        ("emui_text_primary", pri),
        ("familyname_overlay_list_divider", _with_alpha_hex(pri, "33")),
        ("divider_color", _with_alpha_hex(pri, "33")),
        ("contacts_header_background", _TRANSPARENT),
    ]


def _hw_mms_colors(m: dict) -> list[tuple[str, str]]:
    """All 11 official Huawei 12.0 com.android.mms/theme.xml keys (retains official 'messaeg' typos)."""
    acc = m["accent"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    out_bg = m["mmsBubbleOut"]
    out_txt = m["mmsBubbleOutText"]
    return [
        ("fab_new_message_bg_press", _with_alpha_hex(pri, "19")),
        ("color_gray_one", _with_alpha_hex(card, "F2")),
        ("message_editor_background", card),
        ("ic_switchsimcard_forecard_rcs_bg_color", acc),
        ("ic_switchsimcard_forecard_sms_bg_color", out_bg),
        ("mms_color_primary_dark", card),
        ("messaeg_pop_text_color_send_sms_theme_adapter", out_txt),
        ("encrypt_pop_send_text_color", out_txt),
        ("messaeg_pop_text_color_send_rcs_theme_adapter", out_txt),
        ("message_pop_send_bg_color", out_bg),
        ("duoqu_rcs_url_bg_color", card),
    ]


def _hw_incallui_colors(m: dict) -> list[tuple[str, str]]:
    """Official Huawei 12.0 com.android.incallui/theme.xml (3 keys, retains 'nornal' typo)."""
    return [
        ("decline_normal_color", _HW_RED),
        ("answer_nornal_color", m["dialerCallBtn"]),
        ("btn_redial_color_press", _with_alpha_hex("#FFFFFFFF", "33")),
    ]


def _hw_incallui_hwext_colors(m: dict) -> list[tuple[str, str]]:
    inv = m["surfaceCardLight"]
    return [
        ("emui_color_fg_inverse", inv),
        ("emui_primary_inverse", inv),
    ]


def write_huawei_full(apk: ZipFile, outer, m: dict, samples: list[bytes],
                      work_dir: Path, zip_cls, dyn_meta: dict | None = None) -> int:
    """Write official Huawei HarmonyOS/EMUI 12.0 (.hwt) theme structure (6 core modules, no night/)."""
    var = m["styleVariant"]
    acc = m["accent"]
    card = m["surfaceCardLight"]
    bg = m["surfaceLight"]
    pri = m["textPrimaryLight"]
    border = _blend_hex(bg, pri, 0.14)
    fw_xml = _color_xml("resources", _hw_framework_colors(m))

    # Wallpapers (phone 2160x2160 / 1080x2160 + tablet/foldable reuse WALL_LAND)
    home_preview = render_full_preview(apk, samples, m, "home", 1080, 2160)
    lock_preview = render_full_preview(apk, samples, m, "lock", 1080, 2160)
    land_preview = render_full_preview(apk, samples, m, "land", 2560, 1600)
    land_wall = render_theme_image(apk, WALL_LAND, 2560, 1600)
    lock_wall = render_theme_image(apk, WALL_LOCK, 1080, 2160)
    outer.put_bytes("wallpaper/home_wallpaper_0.jpg", render_theme_image(apk, WALL_HOME_LIGHT, 2160, 2160))
    outer.put_bytes("wallpaper/unlock_wallpaper_0.jpg", lock_wall)
    outer.put_bytes("wallpaper-tablet/home_wallpaper_0.jpg", land_wall)
    outer.put_bytes("wallpaper-tablet/unlock_wallpaper_0.jpg", land_wall)
    outer.put_bytes("wallpaper-foldable/home_wallpaper_0.jpg", land_wall)
    outer.put_bytes("wallpaper-foldable/unlock_wallpaper_0.jpg", land_wall)
    _write_dynamic_unlock(apk, outer, m, lock_wall, _hw_unlock_xml())

    # 11 preview JPGs (icon_small.jpg strictly 510x340)
    outer.put_bytes("preview/cover.jpg", render_full_preview(apk, samples, m, "home", 1080, 1920))
    outer.put_bytes("preview/icon_small.jpg", render_full_preview(apk, samples, m, "icons", 510, 340))
    outer.put_bytes("preview/icon_small_1.jpg", render_full_preview(apk, samples, m, "icons", 640, 640))
    outer.put_bytes("preview/preview_icons_0.jpg", home_preview)
    outer.put_bytes("preview/preview_icons_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160))
    outer.put_bytes("preview/preview_unlock_0.jpg", lock_preview)
    outer.put_bytes("preview/preview_widget_0.jpg", home_preview)
    outer.put_bytes("preview/preview_widget_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160))
    outer.put_bytes("preview/preview_land_icons_0.jpg", land_preview)
    outer.put_bytes("preview/preview_land_unlock_0.jpg", land_wall)
    outer.put_bytes("preview/preview_land_widget_0.jpg", land_preview)

    modules = 0
    # 1. framework-res-hwext (87 keys + optional scrubbers + compiled npTc .9.png)
    has_thumb = _has_asset(apk, "theme/seek_thumb.png")
    bg_emui_9 = _render_solid_nine_patch_pair(10, 10, bg)[1]
    edit_9 = _render_card_nine_patch_pair(154, 129, card, border, 18, var, 2, 16, 12)[1]
    spinner_9 = _render_card_nine_patch_pair(154, 129, card, border, 20, var, 2, 16, 12)[1]
    fw_files: dict[str, bytes] = {
        "theme.xml": fw_xml,
        "res/drawable-xxhdpi/background_emui.9.png": bg_emui_9,
        "res/drawable-xxhdpi/bg_edittext_item.9.png": edit_9,
        "res/drawable-xxhdpi/spinner_menu_background.9.png": spinner_9,
    }
    sysui_files: dict[str, bytes] = {
        "theme.xml": _color_xml("resources", _hw_sysui_colors(m)),
        "framework-res-hwext/theme.xml": fw_xml,
    }
    if has_thumb:
        thumb_120 = render_theme_image(apk, "theme/seek_thumb.png", 120, 120, png=True)
        fw_files["res/drawable-xxhdpi/scrubber_control_normal_emui.png"] = thumb_120
        fw_files["res/drawable-xxhdpi/scrubber_control_pressed_emui.png"] = thumb_120
        sysui_files["res/drawable-xxhdpi/hwseekbar_slider_thumb_normal_emui.png"] = thumb_120
        sysui_files["res/drawable-xxhdpi/hwseekbar_slider_thumb_pressed_emui.png"] = thumb_120
        sysui_files["res/drawable-xxhdpi/ic_seekbar_thumb.png"] = render_theme_image(apk, "theme/seek_thumb.png", 96, 96, png=True)
    _put_nested_zip(outer, "framework-res-hwext", work_dir, zip_cls, fw_files)
    modules += 1

    # 2. com.android.systemui (14 keys + embedded hwext + optional seekbar thumbs)
    _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, sysui_files)
    modules += 1

    # 3. com.huawei.android.launcher (13 keys + embedded hwext + ic_mark.9.png)
    mark_9 = _render_card_nine_patch_pair(54, 54, acc, card, 20, var, 2, 6, 6)[1]
    _put_nested_zip(outer, "com.huawei.android.launcher", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hw_launcher_colors(m, dyn_meta)),
        "framework-res-hwext/theme.xml": fw_xml,
        "res/drawable-xxhdpi/ic_mark.9.png": mark_9,
    })
    modules += 1

    # 4. com.android.contacts (37 keys + embedded hwext + dialpad/profile compiled npTc)
    dial_9 = _render_solid_nine_patch_pair(12, 12, m["dialerBgLight"])[1]
    profile_9 = _render_card_nine_patch_pair(256, 256, card, border, 28, var, 2, 20, 20)[1]
    _put_nested_zip(outer, "com.android.contacts", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hw_contacts_colors(m)),
        "framework-res-hwext/theme.xml": fw_xml,
        "res/drawable-xxhdpi/dialpad_background_drawable.9.png": dial_9,
        "res/drawable-xxhdpi/profile_simple_card_background.9.png": profile_9,
    })
    modules += 1

    # 5. com.android.mms (11 keys + embedded hwext + 161x103 compiled npTc bubbles)
    bub_in_9 = _render_card_nine_patch_pair(161, 103, m["mmsBubbleInLight"], border, 24, var, 2, 20, 14)[1]
    bub_out_9 = _render_card_nine_patch_pair(161, 103, m["mmsBubbleOut"], _blend_hex(m["mmsBubbleOut"], "#FF000000", 0.12), 24, var, 2, 20, 14)[1]
    _put_nested_zip(outer, "com.android.mms", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hw_mms_colors(m)),
        "framework-res-hwext/theme.xml": fw_xml,
        "res/drawable-xxhdpi/message_pop_incoming_bg.9.png": bub_in_9,
        "res/drawable-xxhdpi/message_pop_send_bg.9.png": bub_out_9,
        "res/drawable-xxhdpi/message_pop_rcs_send_bg.9.png": bub_out_9,
    })
    modules += 1

    # 6. com.android.incallui (3 keys + minimal 2-key embedded hwext)
    _put_nested_zip(outer, "com.android.incallui", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hw_incallui_colors(m)),
        "framework-res-hwext/theme.xml": _color_xml("resources", _hw_incallui_hwext_colors(m)),
    })
    modules += 1
    return modules


def _hn_framework_colors(m: dict) -> list[tuple[str, str]]:
    """All 66 official Honor MagicOS 8.1 framework-res-hnext/theme.xml magic_* keys."""
    acc = m["accent"]
    bg = m["surfaceLight"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    inv = card
    subbg = _blend_hex(bg, pri, 0.06)
    toolbar_bg = _with_alpha_hex(card, "F2")
    bar_blur = _with_alpha_hex(card, "FE")
    pri_e6 = _with_alpha_hex(pri, "E6")
    hint_99 = _with_alpha_hex(pri, "99")
    ctl_19 = _with_alpha_hex(pri, "19")
    div_33 = _with_alpha_hex(pri, "33")
    edge_4d = _with_alpha_hex(pri, "4D")
    click_0c = _with_alpha_hex(pri, "0C")
    return [
        ("magic_appbar_bg", _TRANSPARENT),
        ("magic_appbar_bg_blur", _TRANSPARENT),
        ("hwtoolbar_background", _TRANSPARENT),
        ("magic_toolbar_bg", toolbar_bg),
        ("magic_toolbar_bg_blur", bar_blur),
        ("magic_navigationbar_bg", toolbar_bg),
        ("magic_navigationbar_bg_blur", bar_blur),
        ("navigationbar_magic_light", toolbar_bg),
        ("magic_subtab_bg", _TRANSPARENT),
        ("magic_subtab_bg_blur", _TRANSPARENT),
        ("magic_color_tips_bg", toolbar_bg),
        ("magic_color_bg", _TRANSPARENT),
        ("magic_control_normal", ctl_19),
        ("magic_color_divider_horizontal", div_33),
        ("magic_color_connected", _HN_GREEN),
        ("magic_accent", acc),
        ("magic_functional_blue", acc),
        ("magic_switch_bg_on", acc),
        ("magic_functional_red", _HN_RED),
        ("magic_progress", acc),
        ("hwsubtab_magic_subtab_text_on", acc),
        ("magic_subtab_text_on", acc),
        ("hwsubtab_indicator_color", acc),
        ("magic_subtab_line_on", acc),
        ("magic_bottombar_icon_on", acc),
        ("magic_bottombar_text_on", acc),
        ("magic_primary", pri_e6),
        ("magic_spinner_icon", pri),
        ("magic_color_spinner_icon", pri),
        ("magic_text_primary", pri_e6),
        ("magic_appbar_icon", pri_e6),
        ("magic_appbar_icon_pressed", pri_e6),
        ("magic_appbar_title", pri_e6),
        ("magic_toolbar_icon", pri_e6),
        ("magic_toolbar_icon_actived", acc),
        ("magic_toolbar_icon_pressed", pri_e6),
        ("magic_toolbar_text", pri_e6),
        ("magic_toolbar_text_actived", acc),
        ("magic_toolbar_text_pressed", pri_e6),
        ("hwsubtab_magic_subtab_text_off", pri_e6),
        ("magic_subtab_text_off", pri_e6),
        ("magic_bottombar_icon_off", pri_e6),
        ("magic_bottombar_text_off", pri_e6),
        ("magic_text_hint", hint_99),
        ("magic_icon_tertiary", pri_e6),
        ("magic_secondary", pri_e6),
        ("magic_appbar_subtitle", pri_e6),
        ("magic_fastscroll_lable_bg", ctl_19),
        ("switch_track_off_bg_magic", ctl_19),
        ("switch_off_disable_magic", ctl_19),
        ("magic_checkbox_boxedge", edge_4d),
        ("magic_switch_outline_off", edge_4d),
        ("magic_switch_bg_off", ctl_19),
        ("magic_white_bg", ctl_19),
        ("magic_dialog_bg_blur", _with_alpha_hex(card, "B8")),
        ("magic_dialog_bg", card),
        ("magic_toast_bg", subbg),
        ("magic_color_subheader_divider", div_33),
        ("clickeffic_default_color_magic", click_0c),
        ("magic_color_fg", pri),
        ("magic_color_fg_inverse", inv),
        ("magic_color_gray_10", pri_e6),
        ("magic_color_gray_7", pri_e6),
        ("magic_text_primary_inverse", inv),
        ("magic_primary_inverse", inv),
        ("magic_listcard_bg_translucent", card),
    ]


def _hn_sysui_colors(m: dict) -> list[tuple[str, str]]:
    """All 40 official Honor MagicOS 8.1 com.android.systemui/theme.xml color keys."""
    acc = m["accent"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    track_off = _blend_hex(m["surfaceLight"], pri, 0.10)
    ctrl_3 = _blend_hex(m["surfaceLight"], pri, 0.30)
    blur_b8 = _with_alpha_hex(card, "B8")
    return [
        ("qs_customize_background_color1", blur_b8),
        ("qs_tile_icon_color", _with_alpha_hex(pri, "99")),
        ("control_main_color", card),
        ("ripple_drawable_dark_color", _with_alpha_hex(_blend_hex(m["surfaceLight"], pri, 0.15), "80")),
        ("notification_button_pressed_bg_color", _with_alpha_hex(pri, "0D")),
        ("qs_tile_tint_on", m["qsIconActive"]),
        ("volume_image_color", acc),
        ("notification_background_color_without_alpha", card),
        ("volume_progress_back_color", _with_alpha_hex(pri, "19")),
        ("volume_background_color", blur_b8),
        ("volume_background_lower_color", _with_alpha_hex(card, "F2")),
        ("volume_unfocus", _with_alpha_hex(pri, "61")),
        ("volume_line_color", _with_alpha_hex(pri, "61")),
        ("magic_color_bg", _with_alpha_hex(pri, "4D")),
        ("magic_control_normal_3", ctrl_3),
        ("magic_accent", acc),
        ("hwswitch_off_track_bg", track_off),
        ("switch_track_off_bg_magic", track_off),
        ("switch_off_disable_magic", _with_alpha_hex(pri, "0E")),
        ("magic_color_quaternary", pri),
        ("hnnotification_icon_color", pri),
        ("hnnotification_accent", acc),
        ("panel_slider_blur_mask", blur_b8),
        ("panel_slider_no_blur_color", card),
        ("hnnotification_brightness_icon_color", pri),
        ("hnnotification_brightness_slider_color", _with_alpha_hex(pri, "4D")),
        ("icon_volume_dialog_color", pri),
        ("volume_slider_background_color", blur_b8),
        ("bg_slider_noblur_second", blur_b8),
        ("magic_color_text_primary", pri),
        ("magic_color_secondary", pri),
        ("magic_activated", acc),
        ("magic_functional_blue", acc),
        ("magic_launchercard_public_color_text_secondary", pri),
        ("magic_launchercard_public_btn_bg", acc),
        ("magic_control_normal", _with_alpha_hex(pri, "99")),
        ("hnnotification_default_color", card),
        ("magic_listcard_bg_translucent", card),
        ("custom_tile_bg_without_blur", _with_alpha_hex(card, "80")),
        ("magic_color_fg", pri),
    ]


def _hn_launcher_colors(m: dict, dyn_meta: dict | None) -> list[tuple[str, str]]:
    """All 27 official Honor MagicOS 8.1 com.hihonor.android.launcher/theme.xml color keys."""
    acc = m["accent"]
    card = m["surfaceCardLight"]
    dk_card = m["surfaceCardDark"]
    pri = m["textPrimaryLight"]
    track_off = _blend_hex(m["surfaceLight"], pri, 0.10)
    ctrl_3 = _blend_hex(m["surfaceLight"], pri, 0.30)
    blur_light = _with_alpha_hex(card, "85")
    blur_dark = _with_alpha_hex(dk_card, "85")
    cal_date = (dyn_meta or {}).get("calendarDateColor") or acc
    cal_shadow = (dyn_meta or {}).get("calendarShadowColor") or _TRANSPARENT
    return [
        ("folder_background_simple", card),
        ("widget_text_color", "#FFFFFFFF"),
        ("calendar_dynamic_date", cal_date),
        ("calendar_dynamic", pri),
        ("calendar_dynamic_shadow", cal_shadow),
        ("clock_dynamic_icon_color", pri),
        ("alphaindexer_pop_text_color", pri),
        ("ic_home_checkbox_off_center_color", card),
        ("ic_home_checkbox_off_rim_color", pri),
        ("drawer_select_letter", acc),
        ("magic_activated", acc),
        ("magic_color_quaternary", pri),
        ("magic_color_bg", _with_alpha_hex(pri, "4D")),
        ("magic_control_normal_3", ctrl_3),
        ("magic_accent", acc),
        ("hwswitch_off_track_bg", track_off),
        ("switch_track_off_bg_magic", track_off),
        ("switch_off_disable_magic", _with_alpha_hex(pri, "0E")),
        ("magic_color_fg_inverse", "#FFFFFFFF"),
        ("magic_listcard_bg_translucent", card),
        ("magic_dialog_alert_button_text", _with_alpha_hex(pri, "CC")),
        ("app_card_bg_color_blur", blur_light),
        ("app_card_bg_color_blur_light", blur_light),
        ("app_card_bg_color_blur_night", blur_dark),
        ("dock_background_blur_color", blur_light),
        ("app_card_round_default_color", blur_light),
        ("magic_toolbar_bg", _with_alpha_hex(card, "F2")),
    ]


def _hn_contacts_colors(m: dict) -> list[tuple[str, str]]:
    """Core Honor 8.1 com.hihonor.contacts/theme.xml colors (magic_* + preserved hwfab/emui_fab aliases)."""
    acc = m["accent"]
    acc_p = m["accentPressed"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    call = m["dialerCallBtn"]
    sh = _with_alpha_hex(pri, "4D")
    return [
        ("hwfab_bg", acc),
        ("emui_fab_bg_normal", acc),
        ("hwfab_pressed", acc_p),
        ("emui_fab_bg_pressed", acc_p),
        ("hwfab_shadow_start", sh),
        ("emui_fab_shadow_start", sh),
        ("hwfab_shadow_end", sh),
        ("emui_fab_shadow_end", sh),
        ("dial_fab_backgrounp", call),
        ("dial_fab_backgrounp_pressed", _blend_hex(call, "#FF000000", 0.14)),
        ("dial_fab_backgrounp_focue", call),
        ("dial_hwfab_shadow_start", _with_alpha_hex(call, "4D")),
        ("dial_hwfab_shadow_end", _with_alpha_hex(call, "4D")),
        ("hwfab_icon_start", "#FFFFFFFF"),
        ("emui_fab_icon_start", "#FFFFFFFF"),
        ("hwfab_icon_end", "#FFFFFFFF"),
        ("emui_fab_icon_end", "#FFFFFFFF"),
        ("contact_svg_icon_base_green_color_a", call),
        ("contact_svg_icon_base_grey_color_c", _blend_hex(m["surfaceLight"], pri, 0.16)),
        ("bottom_tab_bg", card),
        ("tips_and_divider_color", _with_alpha_hex(pri, "0C")),
        ("hwsubtab_emui_color_bg", _TRANSPARENT),
        ("editor_default_avatar_element_icon", _with_alpha_hex(card, "99")),
        ("hwsubtab_emui_subtab_text_on", acc),
        ("hwsubtab_indicator_color", acc),
        ("hwsubtab_emui_subtab_text_off", pri),
        ("background_change", "#00000002"),
        ("hicall_recent_call_type_image", "#FFFFFFFF"),
        ("magic_accent", acc),
        ("magic_toolbar_bg", _with_alpha_hex(card, "F2")),
        ("magic_listcard_bg_translucent", card),
        ("magic_bottombar_icon_on", acc),
        ("magic_bottombar_text_on", acc),
        ("magic_bottombar_icon_off", pri),
        ("magic_bottombar_text_off", pri),
    ]


def _hn_mms_colors(m: dict) -> list[tuple[str, str]]:
    """Core Honor 8.1 com.hihonor.mms/theme.xml colors (magic_* + preserved mms keys)."""
    acc = m["accent"]
    acc_p = m["accentPressed"]
    card = m["surfaceCardLight"]
    pri = m["textPrimaryLight"]
    out_bg = m["mmsBubbleOut"]
    out_txt = m["mmsBubbleOutText"]
    track_off = _blend_hex(m["surfaceLight"], pri, 0.10)
    sh = _with_alpha_hex(pri, "4D")
    return [
        ("fab_new_message_bg_press", _with_alpha_hex(pri, "1A")),
        ("color_gray_one", _with_alpha_hex(card, "F2")),
        ("message_editor_background", _with_alpha_hex(pri, "0D")),
        ("ic_switchsimcard_forecard_rcs_bg_color", acc),
        ("ic_switchsimcard_forecard_sms_bg_color", out_bg),
        ("mms_color_primary_dark", card),
        ("messaeg_pop_text_color_send_sms_theme_adapter", out_txt),
        ("encrypt_pop_send_text_color", out_txt),
        ("messaeg_pop_text_color_send_rcs_theme_adapter", out_txt),
        ("message_pop_send_bg_color", out_bg),
        ("duoqu_rcs_url_bg_color", card),
        ("magic_fab_icon_start", "#FFFFFFFF"),
        ("magic_fab_icon_end", "#FFFFFFFF"),
        ("magic_fab_bg_normal", acc),
        ("magic_fab_bg_pressed", acc_p),
        ("magic_fab_shadow_start", sh),
        ("magic_fab_shadow_end", sh),
        ("hwfab_shadow_start", sh),
        ("hwfab_shadow_end", sh),
        ("magic_color_4_translucent", out_bg),
        ("magic_primary", pri),
        ("magic_color_primary", pri),
        ("magic_bottombar_text_off", pri),
        ("magic_functional_blue", acc),
        ("magic_card_bg_2", _with_alpha_hex(card, "F2")),
        ("magic_color_secondary", pri),
        ("magic_color_bg", _TRANSPARENT),
        ("magic_control_normal_3", _blend_hex(m["surfaceLight"], pri, 0.30)),
        ("magic_accent", acc),
        ("hwswitch_off_track_bg", track_off),
        ("switch_track_off_bg_magic", track_off),
        ("switch_off_disable_magic", _with_alpha_hex(pri, "0E")),
        ("magic_color_quaternary", _with_alpha_hex(pri, "33")),
        ("magic_bottombar_icon_off", pri),
        ("magic_color_bg_cardview", _TRANSPARENT),
        ("magic_functional_red", _HN_RED),
        ("hwfab_icon_start", "#FFFFFFFF"),
        ("hwfab_icon_end", "#FFFFFFFF"),
        ("hwfab_bg", acc),
        ("magic_color_primary_translucent", card),
        ("magic_listcard_bg_translucent", card),
        ("magic_color_fg", pri),
        ("magic_gray_2", card),
        ("magic_toolbar_bg", _with_alpha_hex(card, "F2")),
    ]


def _hn_incallui_colors(m: dict) -> list[tuple[str, str]]:
    """All 8 official Honor MagicOS 8.1 com.android.incallui/theme.xml color keys."""
    call = m["dialerCallBtn"]
    return [
        ("decline_normal_color", _HN_RED),
        ("answer_nornal_color", call),
        ("btn_redial_color_press", _with_alpha_hex("#FFFFFFFF", "33")),
        ("magic_color_handup_translucent", _HN_RED),
        ("magic_color_connected_translucent", call),
        ("magic_color_8_600_dark", _with_alpha_hex(_HN_RED, "E6")),
        ("magic_color_4_500_dark", _with_alpha_hex(call, "E6")),
        ("magic_listcard_bg_translucent", m["surfaceCardLight"]),
    ]


def _hn_incallui_hnext_colors(m: dict) -> list[tuple[str, str]]:
    inv = m["surfaceCardLight"]
    return [
        ("magic_color_fg_inverse", inv),
        ("magic_primary_inverse", inv),
    ]


def _hn_filemanager_colors(m: dict) -> list[tuple[str, str]]:
    """All 6 official Honor MagicOS 8.1 com.hihonor.filemanager/theme.xml keys."""
    dk = m["surfaceDark"]
    dk_card = m["surfaceCardDark"]
    txt_d = m["textPrimaryDark"]
    return [
        ("widget_big_card_start", _blend_hex(dk_card, txt_d, 0.08)),
        ("widget_big_card_end", dk_card),
        ("widget_small_card_item", _with_alpha_hex(dk, "61")),
        ("widget_source_name", _with_alpha_hex(txt_d, "DB")),
        ("widget_lock_text_color", _with_alpha_hex(txt_d, "99")),
        ("widget_file_icon", m["accentSecondary"]),
    ]


def _hn_deskclock_colors(m: dict) -> list[tuple[str, str]]:
    """All 2 official Honor MagicOS 8.1 com.hihonor.deskclock/theme.xml keys."""
    txt_d = m["textPrimaryDark"]
    return [
        ("card_city_color", txt_d),
        ("card_date_color", _with_alpha_hex(txt_d, "99")),
    ]


def _hn_calendar_colors(m: dict) -> list[tuple[str, str]]:
    """Official Honor MagicOS 8.1 com.hihonor.calendar/theme.xml core custom-theme colors."""
    dk = m["surfaceDark"]
    dk_card = m["surfaceCardDark"]
    txt_d = m["textPrimaryDark"]
    acc = m["accent"]
    sec = m["accentSecondary"]
    light_acc = _blend_hex(txt_d, acc, 0.22)
    return [
        ("card_bg_start_custom_theme", _blend_hex(dk_card, txt_d, 0.06)),
        ("card_bg_end_custom_theme", dk_card),
        ("magic_color_text_primary_custom_theme", _with_alpha_hex(txt_d, "DB")),
        ("magic_color_text_secondary_custom_theme", _with_alpha_hex(txt_d, "99")),
        ("magic_color_text_tertiary_custom_theme", _with_alpha_hex(txt_d, "61")),
        ("magic_accent_custom_theme", light_acc),
        ("magic_text_primary_inverse_custom_theme", dk),
        ("holiday_text_custom_theme", sec),
        ("magic_functional_blue_custom_theme", acc),
        ("magic_button_default_custom_theme", _with_alpha_hex(txt_d, "19")),
        ("card_calendar_icon_color_custom_theme", dk),
        ("card_calendar_bg_color_custom_theme", light_acc),
        ("magic_activated_custom_theme", acc),
        ("magic_color_divider_horizontal_custom_theme", _with_alpha_hex(txt_d, "33")),
        ("magic_color_bg_custom_theme", dk),
        ("desktop_card_bg_gradient_start_custom_theme", dk_card),
        ("desktop_card_bg_gradient_end_custom_theme", _blend_hex(dk_card, txt_d, 0.06)),
    ]


def _hn_notepad_colors(m: dict) -> list[tuple[str, str]]:
    """All 15 official Honor MagicOS 8.1 com.hihonor.notepad/theme.xml keys."""
    dk = m["surfaceDark"]
    dk_card = m["surfaceCardDark"]
    txt_d = m["textPrimaryDark"]
    acc = m["accent"]
    head_end = _blend_hex(acc, m["accentSecondary"], 0.35)
    row_dot = _blend_hex(dk_card, txt_d, 0.32)
    return [
        ("magic_launchercard_public_bg_color_start", _blend_hex(dk_card, txt_d, 0.06)),
        ("magic_launchercard_public_bg_color_end", dk_card),
        ("widget_head_color_start", acc),
        ("widget_head_color_end", head_end),
        ("widget_head_title_color", _with_alpha_hex(m["qsIconActive"], "E5")),
        ("magic_launchercard_public_color_text_primary", _with_alpha_hex(txt_d, "DB")),
        ("magic_launchercard_public_color_text_secondary", _with_alpha_hex(txt_d, "99")),
        ("widget_head_circle", _with_alpha_hex(m["qsIconActive"], "61")),
        ("widget_note_add_magic_primary_inverse", _with_alpha_hex(m["textPrimaryLight"], "E5")),
        ("widget_line_color", _with_alpha_hex(txt_d, "1F")),
        ("widget_row_circle", row_dot),
        ("widget_row_circle_shadow", row_dot),
        ("widget_app_lock_magic_primary", _with_alpha_hex(txt_d, "33")),
        ("widget_edit_card_magic_color_bg", dk),
        ("widget_edit_card_item_press_bg", _with_alpha_hex(txt_d, "19")),
    ]


def _hn_notification_colors(m: dict) -> list[tuple[str, str]]:
    """Official Honor MagicOS 8.1 com.android.systemui.notification/theme.xml key."""
    return [
        ("hnnotification_center_theme_color", m["accent"]),
    ]


def write_honor_full(apk: ZipFile, outer, m: dict, samples: list[bytes],
                     work_dir: Path, zip_cls, dyn_meta: dict | None = None) -> int:
    """Write official Honor MagicOS 8.1 (.hnt) theme structure (11 core modules, res/drawable-night-xxhdpi/)."""
    var = m["styleVariant"]
    bg_l = m["surfaceLight"]
    bg_d = m["surfaceDark"]
    card_l = m["surfaceCardLight"]
    card_d = m["surfaceCardDark"]
    border_l = _blend_hex(bg_l, m["textPrimaryLight"], 0.14)
    border_d = _blend_hex(bg_d, m["textPrimaryDark"], 0.18)
    hnext_xml = _color_xml("resources", _hn_framework_colors(m))

    # Wallpapers + 11 preview JPGs (omit bulky tablet/foldable 3200x2560 duplicates to keep <= 96 MiB)
    home_preview = render_full_preview(apk, samples, m, "home", 1080, 2160)
    lock_preview = render_full_preview(apk, samples, m, "lock", 1080, 2160)
    land_preview = render_full_preview(apk, samples, m, "land", 2560, 1600)
    lock_wall = render_theme_image(apk, WALL_LOCK, 1080, 2160)
    outer.put_bytes("wallpaper/home_wallpaper_0.jpg", render_theme_image(apk, WALL_HOME_LIGHT, 2160, 2160))
    outer.put_bytes("wallpaper/unlock_wallpaper_0.jpg", lock_wall)
    _write_dynamic_unlock(apk, outer, m, lock_wall, _hn_unlock_xml())

    outer.put_bytes("preview/cover.jpg", render_full_preview(apk, samples, m, "home", 1080, 1920))
    outer.put_bytes("preview/icon_small.jpg", render_full_preview(apk, samples, m, "icons", 510, 345))
    outer.put_bytes("preview/icon_small_1.jpg", render_full_preview(apk, samples, m, "icons", 640, 640))
    outer.put_bytes("preview/preview_icons_0.jpg", home_preview)
    outer.put_bytes("preview/preview_icons_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160))
    outer.put_bytes("preview/preview_unlock_0.jpg", lock_preview)
    outer.put_bytes("preview/preview_widget_0.jpg", home_preview)
    outer.put_bytes("preview/preview_widget_1.jpg", render_full_preview(apk, samples, m, "icons2", 1080, 2160))
    outer.put_bytes("preview/preview_land_icons_0.jpg", land_preview)
    outer.put_bytes("preview/preview_land_unlock_0.jpg", render_theme_image(apk, WALL_LAND, 2560, 1600))
    outer.put_bytes("preview/preview_land_widget_0.jpg", land_preview)

    modules = 0
    # 1. framework-res-hnext (66 magic_* keys + light/night compiled npTc background_magic.9.png)
    bg_magic_l = _render_solid_nine_patch_pair(12, 12, bg_l)[1]
    bg_magic_d = _render_solid_nine_patch_pair(12, 12, bg_d)[1]
    _put_nested_zip(outer, "framework-res-hnext", work_dir, zip_cls, {
        "theme.xml": hnext_xml,
        "res/drawable-xxhdpi/background_magic.9.png": bg_magic_l,
        "res/drawable-night-xxhdpi/background_magic.9.png": bg_magic_d,
    })
    modules += 1

    # 2. com.android.systemui (40 keys + volume_popup.9.png npTc + optional ic_seekbar_thumb.png 96x96)
    vol_pop_l = _render_card_nine_patch_pair(120, 120, card_l, border_l, 28, var, 2, 16, 16)[1]
    vol_pop_d = _render_card_nine_patch_pair(120, 120, card_d, border_d, 28, var, 2, 16, 16)[1]
    hn_sysui_files: dict[str, bytes] = {
        "theme.xml": _color_xml("resources", _hn_sysui_colors(m)),
        "framework-res-hnext/theme.xml": hnext_xml,
        "res/drawable-xxhdpi/volume_popup.9.png": vol_pop_l,
        "res/drawable-night-xxhdpi/volume_popup.9.png": vol_pop_d,
    }
    if _has_asset(apk, "theme/seek_thumb.png"):
        hn_sysui_files["res/drawable-xxhdpi/ic_seekbar_thumb.png"] = render_theme_image(apk, "theme/seek_thumb.png", 96, 96, png=True)
    _put_nested_zip(outer, "com.android.systemui", work_dir, zip_cls, hn_sysui_files)
    modules += 1

    # 3. com.hihonor.android.launcher (27 keys)
    _put_nested_zip(outer, "com.hihonor.android.launcher", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_launcher_colors(m, dyn_meta)),
        "framework-res-hnext/theme.xml": hnext_xml,
    })
    modules += 1

    # 4. com.hihonor.contacts (core magic_* + hwfab/emui_fab + dialpad_background_drawable.9.png)
    dial_l = _render_solid_nine_patch_pair(12, 12, m["dialerBgLight"])[1]
    dial_d = _render_solid_nine_patch_pair(12, 12, m["dialerBgDark"])[1]
    _put_nested_zip(outer, "com.hihonor.contacts", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_contacts_colors(m)),
        "framework-res-hnext/theme.xml": hnext_xml,
        "res/drawable-xxhdpi/dialpad_background_drawable.9.png": dial_l,
        "res/drawable-night-xxhdpi/dialpad_background_drawable.9.png": dial_d,
    })
    modules += 1

    # 5. com.hihonor.mms (44 keys + compiled npTc message_pop_{incoming,send}_bg.9.png)
    bub_in_l = _render_card_nine_patch_pair(161, 103, m["mmsBubbleInLight"], border_l, 24, var, 2, 20, 14)[1]
    bub_in_d = _render_card_nine_patch_pair(161, 103, m["mmsBubbleInDark"], border_d, 24, var, 2, 20, 14)[1]
    bub_out = _render_card_nine_patch_pair(161, 103, m["mmsBubbleOut"], _blend_hex(m["mmsBubbleOut"], "#FF000000", 0.12), 24, var, 2, 20, 14)[1]
    _put_nested_zip(outer, "com.hihonor.mms", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_mms_colors(m)),
        "framework-res-hnext/theme.xml": hnext_xml,
        "res/drawable-xxhdpi/message_pop_incoming_bg.9.png": bub_in_l,
        "res/drawable-night-xxhdpi/message_pop_incoming_bg.9.png": bub_in_d,
        "res/drawable-xxhdpi/message_pop_send_bg.9.png": bub_out,
        "res/drawable-night-xxhdpi/message_pop_send_bg.9.png": bub_out,
    })
    modules += 1

    # 6. com.android.incallui (8 keys + minimal 2-key embedded hnext)
    _put_nested_zip(outer, "com.android.incallui", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_incallui_colors(m)),
        "framework-res-hnext/theme.xml": _color_xml("resources", _hn_incallui_hnext_colors(m)),
    })
    modules += 1

    # 7. com.hihonor.filemanager (6 keys)
    _put_nested_zip(outer, "com.hihonor.filemanager", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_filemanager_colors(m)),
    })
    modules += 1

    # 8. com.hihonor.deskclock (2 keys + optional 360x360 clock widget dial/second drawables)
    hn_dc_files: dict[str, bytes] = {
        "theme.xml": _color_xml("resources", _hn_deskclock_colors(m)),
    }
    if _has_asset(apk, "theme/clock_dial_day.png"):
        dial_l = render_theme_image(apk, "theme/clock_dial_day.png", 360, 360, png=True)
        dial_d = (
            render_theme_image(apk, "theme/clock_dial_night.png", 360, 360, png=True)
            if _has_asset(apk, "theme/clock_dial_night.png")
            else dial_l
        )
        for nm in ("img_widget_white.png", "img_widget_preview.png", "img_worldclock_white_light.png", "img_worldclock_preview.png"):
            hn_dc_files[f"res/drawable-xxhdpi/{nm}"] = dial_l
        for nm in ("img_widget_black.png", "img_worldclock_black_dark.png"):
            hn_dc_files[f"res/drawable-xxhdpi/{nm}"] = dial_d
    if _has_asset(apk, "theme/clock_hand_second.png"):
        sec_360 = render_theme_image(apk, "theme/clock_hand_second.png", 360, 360, png=True)
        for nm in ("widget_second.png", "widget_second_dark.png", "card_second.png", "card_second_dark.png"):
            hn_dc_files[f"res/drawable-xxhdpi/{nm}"] = sec_360
    _put_nested_zip(outer, "com.hihonor.deskclock", work_dir, zip_cls, hn_dc_files)
    modules += 1

    # 9. com.hihonor.calendar (17 core custom-theme keys)
    _put_nested_zip(outer, "com.hihonor.calendar", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_calendar_colors(m)),
    })
    modules += 1

    # 10. com.hihonor.notepad (15 official MagicOS 8.1 keys)
    _put_nested_zip(outer, "com.hihonor.notepad", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_notepad_colors(m)),
    })
    modules += 1

    # 11. com.android.systemui.notification (hnnotification_center_theme_color)
    _put_nested_zip(outer, "com.android.systemui.notification", work_dir, zip_cls, {
        "theme.xml": _color_xml("resources", _hn_notification_colors(m)),
    })
    modules += 1
    return modules
