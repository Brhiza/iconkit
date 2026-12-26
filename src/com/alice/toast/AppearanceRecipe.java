package com.alice.toast;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compact CRC-8 verified combined appearance recipe codec (TR1-...) and local saved-preset store. */
final class AppearanceRecipe {
    static final String PREFIX = "TR1-";
    static final int MAX_SAVED = 12;
    static final int MAX_NAME_LEN = 12;
    static final String PREF_SAVED_KEY = "appearance_saved_presets";
    private static final int PAYLOAD_LEN_V1 = 40;
    private static final int PACKET_LEN_V1 = PAYLOAD_LEN_V1 + 1;
    private static final int PAYLOAD_LEN_V2 = 51;
    private static final int PACKET_LEN_V2 = PAYLOAD_LEN_V2 + 1;
    private static final int PAYLOAD_LEN_V3 = 53;
    private static final int PACKET_LEN_V3 = PAYLOAD_LEN_V3 + 1;
    private static final int PAYLOAD_LEN_V4 = 55;
    private static final int PACKET_LEN_V4 = PAYLOAD_LEN_V4 + 1;
    private static final int FORMAT_VERSION_V1 = 1;
    private static final int FORMAT_VERSION_V2 = 2;
    private static final int FORMAT_VERSION_V3 = 3;
    private static final int FORMAT_VERSION_V4 = 4;
    private static final Pattern CODE_PATTERN = Pattern.compile("TR1-[A-Za-z0-9_-]{46,96}");

    private AppearanceRecipe() {}

    static final class Entry {
        final IconBackdrop backdrop;
        final IconTone tone;

        Entry(IconBackdrop backdrop, IconTone tone) {
            this.backdrop = backdrop == null ? IconBackdrop.NONE : backdrop;
            this.tone = tone == null ? IconTone.DEFAULT : tone;
        }
    }

    static final class SavedPreset {
        final String id;
        final String name;
        final String code;
        final IconBackdrop backdrop;
        final IconTone tone;

        SavedPreset(String id, String name, String code, IconBackdrop backdrop, IconTone tone) {
            this.id = id;
            this.name = name;
            this.code = code;
            this.backdrop = backdrop;
            this.tone = tone;
        }

        boolean matches(IconBackdrop curBackdrop, IconTone curTone) {
            boolean bdMatch = !Product.BACKDROP || backdrop.matchesPreset(curBackdrop);
            return bdMatch && tone.matchesPreset(curTone);
        }

        String summary() {
            String tn = tone.summary();
            if (!Product.BACKDROP) return tn;
            boolean hasBd = backdrop.isEnabled();
            String bd = hasBd ? backdrop.styleName() + "底板" : "无底板";
            if (!hasBd) return "无底板 · " + tn;
            return "默认".equals(tn) ? bd : bd + " · " + tn;
        }
    }

    static String encode(IconBackdrop b, IconTone t) {
        IconBackdrop bd = (Product.BACKDROP && b != null) ? b : IconBackdrop.NONE;
        IconTone tn = t == null ? IconTone.DEFAULT : t;
        boolean needsV4 = bd.plateOverlay != IconBackdrop.OVERLAY_NONE || bd.plateOverlayStrength != 0;
        boolean needsV3 = needsV4
                || bd.style >= IconBackdrop.STYLE_KEYCAP
                || bd.plateVariant != IconBackdrop.DEFAULT_PLATE_VARIANT
                || bd.plateDepth != IconBackdrop.DEFAULT_PLATE_DEPTH
                || bd.plateTexture > IconBackdrop.TEXTURE_MICRO_GRID
                || tn.fgStyle > IconTone.FG_DUOTONE;
        boolean needsV2 = needsV3
                || bd.plateTexture != IconBackdrop.TEXTURE_NONE
                || bd.plateTextureStrength != 0
                || bd.dualColorPlate
                || tn.fgStyle >= IconTone.FG_OUTLINE_BRAND
                || tn.colorHarmony != IconTone.HARMONY_NONE
                || tn.colorHarmonyStrength != 0;
        int payloadLen = needsV4 ? PAYLOAD_LEN_V4 : (needsV3 ? PAYLOAD_LEN_V3 : (needsV2 ? PAYLOAD_LEN_V2 : PAYLOAD_LEN_V1));
        byte[] buf = new byte[payloadLen + 1];
        buf[0] = (byte) (needsV4 ? FORMAT_VERSION_V4 : (needsV3 ? FORMAT_VERSION_V3 : (needsV2 ? FORMAT_VERSION_V2 : FORMAT_VERSION_V1)));
        // Backdrop (23 bytes: [1..23])
        buf[1] = (byte) (bd.style & 0xFF);
        buf[2] = (byte) (bd.corner & 0xFF);
        buf[3] = (byte) (bd.iconScale & 0xFF);
        buf[4] = (byte) (bd.outerInset & 0xFF);
        buf[5] = (byte) (bd.rim & 0xFF);
        buf[6] = (byte) (bd.squircle ? 1 : 0);
        buf[7] = (byte) (bd.glassTint & 0xFF);
        buf[8] = (byte) (bd.fillOpacity & 0xFF);
        buf[9] = (byte) (bd.chromatic & 0xFF);
        buf[10] = (byte) (bd.brandMode & 0xFF);
        buf[11] = (byte) ((bd.customColor >> 16) & 0xFF);
        buf[12] = (byte) ((bd.customColor >> 8) & 0xFF);
        buf[13] = (byte) (bd.customColor & 0xFF);
        buf[14] = (byte) (bd.plateLightness & 0xFF);
        buf[15] = (byte) (bd.plateGradient & 0xFF);
        buf[16] = (byte) (bd.innerGlow & 0xFF);
        buf[17] = (byte) (bd.shadow & 0xFF);
        buf[18] = (byte) ((bd.lightAngle >> 8) & 0xFF);
        buf[19] = (byte) (bd.lightAngle & 0xFF);
        buf[20] = (byte) (bd.rimWidth & 0xFF);
        buf[21] = (byte) (bd.ambientGlow & 0xFF);
        buf[22] = (byte) (bd.caustics & 0xFF);
        buf[23] = (byte) (bd.specularSweep & 0xFF);
        // Tone & foreground (16 bytes: [24..39])
        buf[24] = (byte) ((tn.brightness + 30) & 0xFF);
        buf[25] = (byte) ((tn.warmth + 40) & 0xFF);
        buf[26] = (byte) (tn.saturation & 0xFF);
        buf[27] = (byte) ((tn.contrast + 30) & 0xFF);
        buf[28] = (byte) (tn.scale & 0xFF);
        buf[29] = (byte) (tn.fgStyle & 0xFF);
        buf[30] = (byte) ((tn.fgCustomColor >> 16) & 0xFF);
        buf[31] = (byte) ((tn.fgCustomColor >> 8) & 0xFF);
        buf[32] = (byte) (tn.fgCustomColor & 0xFF);
        buf[33] = (byte) (tn.fgOpacity & 0xFF);
        buf[34] = (byte) (tn.fgTint & 0xFF);
        buf[35] = (byte) (tn.fgEmboss & 0xFF);
        buf[36] = (byte) (tn.fgGlow & 0xFF);
        buf[37] = (byte) ((tn.fgShadow + 1) & 0xFF);
        buf[38] = (byte) ((tn.fgLightAngle >> 8) & 0xFF);
        buf[39] = (byte) (tn.fgLightAngle & 0xFF);
        if (needsV2) {
            // V2 extension (11 bytes: [40..50])
            buf[40] = (byte) (bd.plateTexture & 0xFF);
            buf[41] = (byte) (bd.plateTextureStrength & 0xFF);
            buf[42] = (byte) (bd.dualColorPlate ? 1 : 0);
            buf[43] = (byte) ((bd.secondaryColor >> 16) & 0xFF);
            buf[44] = (byte) ((bd.secondaryColor >> 8) & 0xFF);
            buf[45] = (byte) (bd.secondaryColor & 0xFF);
            buf[46] = (byte) ((tn.fgSecondaryColor >> 16) & 0xFF);
            buf[47] = (byte) ((tn.fgSecondaryColor >> 8) & 0xFF);
            buf[48] = (byte) (tn.fgSecondaryColor & 0xFF);
            buf[49] = (byte) (tn.colorHarmony & 0xFF);
            buf[50] = (byte) (tn.colorHarmonyStrength & 0xFF);
        }
        if (needsV3) {
            // V3 extension (2 bytes: [51..52])
            buf[51] = (byte) (bd.plateVariant & 0xFF);
            buf[52] = (byte) (bd.plateDepth & 0xFF);
        }
        if (needsV4) {
            // V4 extension (2 bytes: [53..54])
            buf[53] = (byte) (bd.plateOverlay & 0xFF);
            buf[54] = (byte) (bd.plateOverlayStrength & 0xFF);
        }
        buf[payloadLen] = crc8(buf, payloadLen);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    static Entry decode(String raw, boolean bOff, boolean bLoc, boolean tOff, boolean tLoc) {
        if (raw == null || raw.isEmpty()) return null;
        Matcher matcher = CODE_PATTERN.matcher(raw);
        while (matcher.find()) {
            String token = matcher.group();
            byte[] buf;
            try {
                buf = Base64.getUrlDecoder().decode(token.substring(PREFIX.length()));
            } catch (IllegalArgumentException e) {
                continue;
            }
            int ver = buf.length >= 1 ? u8(buf[0]) : -1;
            int payloadLen;
            if (ver == FORMAT_VERSION_V1 && buf.length == PACKET_LEN_V1) {
                payloadLen = PAYLOAD_LEN_V1;
            } else if (ver == FORMAT_VERSION_V2 && buf.length == PACKET_LEN_V2) {
                payloadLen = PAYLOAD_LEN_V2;
            } else if (ver == FORMAT_VERSION_V3 && buf.length == PACKET_LEN_V3) {
                payloadLen = PAYLOAD_LEN_V3;
            } else if (ver == FORMAT_VERSION_V4 && buf.length == PACKET_LEN_V4) {
                payloadLen = PAYLOAD_LEN_V4;
            } else {
                continue;
            }
            if (crc8(buf, payloadLen) != buf[payloadLen]) continue;

            int plateTexture = IconBackdrop.TEXTURE_NONE;
            int plateTextureStrength = 0;
            boolean dualColorPlate = false;
            int secondaryColor = IconBackdrop.DEFAULT_SECONDARY_COLOR;
            int fgSecondaryColor = IconTone.DEFAULT_FG_SECONDARY_COLOR;
            int colorHarmony = IconTone.HARMONY_NONE;
            int colorHarmonyStrength = 0;
            int plateVariant = IconBackdrop.DEFAULT_PLATE_VARIANT;
            int plateDepth = IconBackdrop.DEFAULT_PLATE_DEPTH;
            int plateOverlay = IconBackdrop.OVERLAY_NONE;
            int plateOverlayStrength = 0;
            if (ver >= FORMAT_VERSION_V2) {
                plateTexture = u8(buf[40]);
                plateTextureStrength = u8(buf[41]);
                dualColorPlate = (buf[42] & 1) != 0;
                secondaryColor = 0xFF000000 | (u8(buf[43]) << 16) | (u8(buf[44]) << 8) | u8(buf[45]);
                fgSecondaryColor = 0xFF000000 | (u8(buf[46]) << 16) | (u8(buf[47]) << 8) | u8(buf[48]);
                colorHarmony = u8(buf[49]);
                colorHarmonyStrength = u8(buf[50]);
            }
            if (ver >= FORMAT_VERSION_V3) {
                plateVariant = u8(buf[51]);
                plateDepth = u8(buf[52]);
            }
            if (ver == FORMAT_VERSION_V4) {
                plateOverlay = u8(buf[53]);
                plateOverlayStrength = u8(buf[54]);
            }

            IconBackdrop backdrop = IconBackdrop.NONE;
            if (Product.BACKDROP) {
                int customColor = 0xFF000000 | (u8(buf[11]) << 16) | (u8(buf[12]) << 8) | u8(buf[13]);
                int lightAngle = (u8(buf[18]) << 8) | u8(buf[19]);
                backdrop = new IconBackdrop(
                    u8(buf[1]), u8(buf[2]), u8(buf[3]), u8(buf[4]), bOff, bLoc,
                    u8(buf[5]), (buf[6] & 1) != 0,
                    u8(buf[7]), u8(buf[8]), u8(buf[9]), u8(buf[10]), customColor,
                    u8(buf[14]), u8(buf[15]), u8(buf[16]), u8(buf[17]),
                    lightAngle, u8(buf[20]), u8(buf[21]), u8(buf[22]), u8(buf[23]),
                    plateTexture, plateTextureStrength, secondaryColor, dualColorPlate,
                    0, plateVariant, plateDepth, "", plateOverlay, plateOverlayStrength
                );
            }
            int fgCustomColor = 0xFF000000 | (u8(buf[30]) << 16) | (u8(buf[31]) << 8) | u8(buf[32]);
            int fgLightAngle = (u8(buf[38]) << 8) | u8(buf[39]);
            IconTone tone = new IconTone(
                u8(buf[24]) - 30, u8(buf[25]) - 40, u8(buf[26]), u8(buf[27]) - 30, u8(buf[28]),
                tOff, tLoc,
                u8(buf[29]), fgCustomColor, u8(buf[33]), u8(buf[34]),
                u8(buf[35]), u8(buf[36]), u8(buf[37]) - 1, fgLightAngle,
                fgSecondaryColor, colorHarmony, colorHarmonyStrength
            );
            return new Entry(backdrop, tone);
        }
        return null;
    }

    private static int u8(byte b) { return b & 0xFF; }

    private static byte crc8(byte[] data, int len) {
        int crc = 0;
        for (int i = 0; i < len; i++) {
            crc ^= (data[i] & 0xFF);
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x80) != 0) crc = ((crc << 1) ^ 0x07) & 0xFF;
                else crc = (crc << 1) & 0xFF;
            }
        }
        return (byte) crc;
    }

    static List<SavedPreset> loadSaved(SharedPreferences prefs) {
        if (prefs == null) return Collections.emptyList();
        String raw = prefs.getString(PREF_SAVED_KEY, "");
        if (raw == null || raw.isEmpty()) return Collections.emptyList();
        List<SavedPreset> out = new ArrayList<>();
        for (String line : raw.split("\n")) {
            if (line.isEmpty() || out.size() >= MAX_SAVED) continue;
            String[] cols = line.split("\t", 3);
            if (cols.length != 3) continue;
            Entry entry = decode(cols[2], false, false, false, false);
            if (entry == null) continue;
            out.add(new SavedPreset(cols[0], cols[1], cols[2], entry.backdrop, entry.tone));
        }
        return Collections.unmodifiableList(out);
    }

    static SavedPreset savePreset(SharedPreferences prefs, String rawName, IconBackdrop backdrop, IconTone tone) {
        if (prefs == null) return null;
        List<SavedPreset> current = new ArrayList<>(loadSaved(prefs));
        if (current.size() >= MAX_SAVED) return null;
        String cleanName = sanitizeName(rawName, current.size() + 1);
        String id = "r" + System.currentTimeMillis() + "_" + current.size();
        String code = encode(backdrop, tone);
        Entry decoded = decode(code, false, false, false, false);
        if (decoded == null) return null;
        SavedPreset created = new SavedPreset(id, cleanName, code, decoded.backdrop, decoded.tone);
        current.add(created);
        persist(prefs, current);
        return created;
    }

    static boolean deletePreset(SharedPreferences prefs, String id) {
        if (prefs == null || id == null || id.isEmpty()) return false;
        List<SavedPreset> current = new ArrayList<>(loadSaved(prefs));
        boolean removed = current.removeIf(item -> id.equals(item.id));
        if (removed) persist(prefs, current);
        return removed;
    }

    private static String sanitizeName(String rawName, int fallbackIndex) {
        String cleaned = rawName == null ? "" : rawName.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ').trim();
        if (cleaned.isEmpty()) return "我的预设 " + fallbackIndex;
        if (cleaned.length() > MAX_NAME_LEN) return cleaned.substring(0, MAX_NAME_LEN);
        return cleaned;
    }

    private static void persist(SharedPreferences prefs, List<SavedPreset> items) {
        StringBuilder sb = new StringBuilder();
        for (SavedPreset item : items) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(item.id).append('\t').append(item.name).append('\t').append(item.code);
        }
        prefs.edit().putString(PREF_SAVED_KEY, sb.toString()).apply();
    }
}
