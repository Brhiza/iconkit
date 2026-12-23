package com.alice.toast;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compact CRC-8 verified recipe codec (TG1-...) and local saved-preset store (up to 6 items). */
final class BackdropRecipe {
    static final String PREFIX = "TG1-";
    static final int MAX_SAVED = 6;
    static final int MAX_NAME_LEN = 12;
    static final String PREF_SAVED_KEY = "backdrop_saved_presets";
    private static final int PAYLOAD_LEN = 33;
    private static final int PACKET_LEN = PAYLOAD_LEN + 1;
    private static final int FORMAT_VERSION = 1;
    private static final Pattern CODE_PATTERN = Pattern.compile("TG1-[A-Za-z0-9_-]{40,64}");

    private BackdropRecipe() {}

    static final class SavedPreset {
        final String id;
        final String name;
        final String code;
        final IconBackdrop backdrop;

        SavedPreset(String id, String name, String code, IconBackdrop backdrop) {
            this.id = id;
            this.name = name;
            this.code = code;
            this.backdrop = backdrop;
        }
    }

    static String encode(IconBackdrop b) {
        if (b == null) return "";
        byte[] buf = new byte[PACKET_LEN];
        buf[0] = FORMAT_VERSION;
        buf[1] = (byte) (b.style & 0xFF);
        buf[2] = (byte) (b.corner & 0xFF);
        buf[3] = (byte) (b.iconScale & 0xFF);
        buf[4] = (byte) (b.outerInset & 0xFF);
        buf[5] = (byte) (b.fgStyle & 0xFF);
        buf[6] = (byte) (b.rim & 0xFF);
        buf[7] = (byte) (b.squircle ? 1 : 0);
        buf[8] = (byte) (b.glassTint & 0xFF);
        buf[9] = (byte) (b.fillOpacity & 0xFF);
        buf[10] = (byte) (b.chromatic & 0xFF);
        buf[11] = (byte) (b.brandMode & 0xFF);
        buf[12] = (byte) ((b.customColor >> 16) & 0xFF);
        buf[13] = (byte) ((b.customColor >> 8) & 0xFF);
        buf[14] = (byte) (b.customColor & 0xFF);
        buf[15] = (byte) (b.plateLightness & 0xFF);
        buf[16] = (byte) (b.plateGradient & 0xFF);
        buf[17] = (byte) (b.innerGlow & 0xFF);
        buf[18] = (byte) (b.shadow & 0xFF);
        buf[19] = (byte) ((b.lightAngle >> 8) & 0xFF);
        buf[20] = (byte) (b.lightAngle & 0xFF);
        buf[21] = (byte) (b.rimWidth & 0xFF);
        buf[22] = (byte) (b.fgOpacity & 0xFF);
        buf[23] = (byte) (b.fgTint & 0xFF);
        buf[24] = (byte) (b.fgShadow & 0xFF);
        buf[25] = (byte) (b.ambientGlow & 0xFF);
        buf[26] = (byte) ((b.fgCustomColor >> 16) & 0xFF);
        buf[27] = (byte) ((b.fgCustomColor >> 8) & 0xFF);
        buf[28] = (byte) (b.fgCustomColor & 0xFF);
        buf[29] = (byte) (b.fgEmboss & 0xFF);
        buf[30] = (byte) (b.fgGlow & 0xFF);
        buf[31] = (byte) (b.caustics & 0xFF);
        buf[32] = (byte) (b.specularSweep & 0xFF);
        buf[33] = crc8(buf, PAYLOAD_LEN);
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }

    static IconBackdrop decode(String raw, boolean official, boolean local) {
        if (raw == null || raw.isEmpty()) return null;
        Matcher matcher = CODE_PATTERN.matcher(raw);
        if (!matcher.find()) return null;
        String token = matcher.group();
        String body = token.substring(PREFIX.length());
        byte[] buf;
        try {
            buf = Base64.getUrlDecoder().decode(body);
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (buf.length != PACKET_LEN) return null;
        if ((buf[0] & 0xFF) != FORMAT_VERSION) return null;
        if (crc8(buf, PAYLOAD_LEN) != buf[PAYLOAD_LEN]) return null;
        int customColor = 0xFF000000 | (u8(buf[12]) << 16) | (u8(buf[13]) << 8) | u8(buf[14]);
        int lightAngle = (u8(buf[19]) << 8) | u8(buf[20]);
        int fgCustomColor = 0xFF000000 | (u8(buf[26]) << 16) | (u8(buf[27]) << 8) | u8(buf[28]);
        return new IconBackdrop(
            u8(buf[1]), u8(buf[2]), u8(buf[3]), u8(buf[4]), official, local,
            u8(buf[5]), u8(buf[6]), (buf[7] & 1) != 0,
            u8(buf[8]), u8(buf[9]), u8(buf[10]), u8(buf[11]), customColor,
            u8(buf[15]), u8(buf[16]), u8(buf[17]), u8(buf[18]),
            lightAngle, u8(buf[21]), u8(buf[22]), u8(buf[23]), u8(buf[24]), u8(buf[25]),
            fgCustomColor, u8(buf[29]), u8(buf[30]), u8(buf[31]), u8(buf[32])
        );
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
        String[] lines = raw.split("\n");
        for (String line : lines) {
            if (line.isEmpty() || out.size() >= MAX_SAVED) continue;
            String[] cols = line.split("\t", 3);
            if (cols.length != 3) continue;
            IconBackdrop decoded = decode(cols[2], false, false);
            if (decoded == null) continue;
            out.add(new SavedPreset(cols[0], cols[1], cols[2], decoded));
        }
        return Collections.unmodifiableList(out);
    }

    static SavedPreset savePreset(SharedPreferences prefs, String rawName, IconBackdrop backdrop) {
        if (prefs == null || backdrop == null) return null;
        List<SavedPreset> current = new ArrayList<>(loadSaved(prefs));
        if (current.size() >= MAX_SAVED) return null;
        String cleanName = sanitizeName(rawName, current.size() + 1);
        String id = "p" + System.currentTimeMillis() + "_" + current.size();
        String code = encode(backdrop);
        SavedPreset created = new SavedPreset(id, cleanName, code, decode(code, false, false));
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
