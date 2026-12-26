import re
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
import sys
sys.path.insert(0, str(ROOT / 'framework'))
from common import sdk_tools

TUNING_TSV = ROOT / 'assets/glass-icon-tuning.tsv'
CURATED_TSV = ROOT / 'design/glass-tuning-curated.tsv'
CATALOG_TSV = ROOT / 'assets/catalog.tsv'
_, _, ANDROID_JAR = sdk_tools()

STUB_ICON_TONE = r"""
package com.alice.toast;

final class IconTone {
    static final int MIN_SCALE = 70, MAX_SCALE = 120, DEFAULT_SCALE = 100;
    static final int FG_AUTO = 0, FG_ORIGINAL = 1, FG_FROSTED_WHITE = 2, FG_TINTED_GLASS = 3;
    static final int FG_MONO_WHITE = 4, FG_MONO_CHARCOAL = 5, FG_MONO_CUSTOM = 6;
    static final int FG_OUTLINE_BRAND = 7, FG_OUTLINE_WHITE = 8, FG_OUTLINE_CUSTOM = 9, FG_DUOTONE = 10;
    static final int FG_INK_OUTLINE = 11, FG_METAL_RELIEF = 12, FG_DEBOSSED = 13, FG_PHOSPHOR = 14;
    static final int HARMONY_NONE = 0;
    static final int DEFAULT_FG_OPACITY = 100, DEFAULT_FG_TINT = 50, FG_SHADOW_AUTO = -1, DEFAULT_FG_LIGHT_ANGLE = 315;
    static final int DEFAULT_FG_CUSTOM_COLOR = 0xFF3B6DF6, DEFAULT_FG_SECONDARY_COLOR = 0xFF8B5CF6;
    static final IconTone DEFAULT = new IconTone(0, 0, 100, 0, DEFAULT_SCALE, false, false,
            FG_AUTO, DEFAULT_FG_CUSTOM_COLOR, DEFAULT_FG_OPACITY, DEFAULT_FG_TINT, 0, 0, FG_SHADOW_AUTO,
            DEFAULT_FG_LIGHT_ANGLE, DEFAULT_FG_SECONDARY_COLOR, HARMONY_NONE, 0);

    final int brightness, warmth, saturation, contrast, scale;
    final int fgStyle, fgCustomColor, fgSecondaryColor, fgOpacity, fgTint, fgEmboss, fgGlow, fgShadow, fgLightAngle;
    final int colorHarmony, colorHarmonyStrength;
    final boolean official, local;

    IconTone(int brightness, int warmth, int saturation, int contrast, int scale, boolean official, boolean local,
             int fgStyle, int fgCustomColor, int fgOpacity, int fgTint,
             int fgEmboss, int fgGlow, int fgShadow, int fgLightAngle,
             int fgSecondaryColor, int colorHarmony, int colorHarmonyStrength) {
        this.brightness = brightness;
        this.warmth = warmth;
        this.saturation = saturation;
        this.contrast = contrast;
        this.scale = scale;
        this.official = official;
        this.local = local;
        this.fgStyle = fgStyle;
        this.fgCustomColor = fgCustomColor;
        this.fgOpacity = fgOpacity;
        this.fgTint = fgTint;
        this.fgEmboss = fgEmboss;
        this.fgGlow = fgGlow;
        this.fgShadow = fgShadow;
        this.fgLightAngle = fgLightAngle;
        this.fgSecondaryColor = fgSecondaryColor;
        this.colorHarmony = colorHarmony;
        this.colorHarmonyStrength = colorHarmonyStrength;
    }

    int resolvedFgStyle(IconBackdrop b) {
        if ((b == null || !b.hasPlate()) && fgStyle == FG_AUTO) return FG_ORIGINAL;
        return fgStyle;
    }

    boolean isOutlineStyle() {
        return fgStyle == FG_OUTLINE_BRAND || fgStyle == FG_OUTLINE_WHITE || fgStyle == FG_OUTLINE_CUSTOM;
    }
}
"""

STUB_ICON_BACKDROP = r"""
package com.alice.toast;

final class IconBackdrop {
    static final int STYLE_NONE = 0, STYLE_LIQUID_GLASS = 6, STYLE_OUTLINE = 8;
    final int style, tintOverride;

    IconBackdrop(int style, int tintOverride) {
        this.style = style;
        this.tintOverride = tintOverride;
    }

    boolean hasPlate() { return style != STYLE_NONE; }
    boolean isGlass() { return style == STYLE_LIQUID_GLASS; }
    boolean isOutline() { return style == STYLE_OUTLINE; }

    IconBackdrop withTintOverride(int color) {
        int norm = color == 0 ? 0 : (color | 0xFF000000);
        return norm == this.tintOverride ? this : new IconBackdrop(style, norm);
    }
}
"""

JAVA_HARNESS = r"""
package com.alice.toast;

import java.io.FileInputStream;
import java.util.Objects;

public class CheckTuning {
    static void eq(Object a, Object b, String msg) {
        if (!Objects.equals(a, b)) throw new AssertionError(msg + ": got=" + a + " expected=" + b);
    }
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }
    public static void main(String[] args) throws Exception {
        GlassIconTuning tuning;
        long t0 = System.nanoTime();
        try (FileInputStream in = new FileInputStream(args[0])) {
            tuning = GlassIconTuning.parse(in);
        }
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;
        check(!tuning.isEmpty(), "tuning must not be empty");
        check(tuning.size() >= 1000, "expected >= 1000 tuned entries, got " + tuning.size());
        check(elapsedMs < 500, "parse took too long: " + elapsedMs + "ms");
        check(tuning.entryForKey("t/icone350847b") != null, "Amap t/ entry missing");
        check(tuning.entryForKey("icone350847b") != null, "Amap bare id entry missing");
        check(tuning.entryForKey("s/icone350847b") == null, "s/ prefix must not match");
        check(tuning.entryForKey("u/icone350847b") == null, "u/ prefix must not match");

        // VIP spot checks
        GlassIconTuning.Entry qq = tuning.entryForKey("t/iconc0cc5517");
        check(qq != null, "QQ entry missing");
        eq(qq.fgTintDelta, -6, "QQ fgTintDelta");
        GlassIconTuning.Entry xhs = tuning.entryForKey("t/cn_red");
        check(xhs != null, "Xiaohongshu entry missing");
        eq(xhs.wireGlowDelta, 22, "Xiaohongshu wireGlowDelta");
        GlassIconTuning.Entry play = tuning.entryForKey("t/iconb2e2fc08");
        check(play != null, "Play Store entry missing");
        eq(play.brandTint, 0xFF00E5A0, "Play Store tint");
        GlassIconTuning.Entry chrome = tuning.entryForKey("t/iconb800c572");
        check(chrome != null, "Chrome entry missing");
        eq(chrome.brandTint, 0xFF4285F4, "Chrome tint");

        // Backdrop tint override
        IconBackdrop glass = new IconBackdrop(IconBackdrop.STYLE_LIQUID_GLASS, 0);
        IconBackdrop tunedGlass = tuning.applyBackdrop("t/icone350847b", glass);
        eq(tunedGlass.tintOverride, 0xFF38BDF8, "Amap brand tint");
        IconBackdrop bare = new IconBackdrop(IconBackdrop.STYLE_NONE, 0);
        eq(tuning.applyBackdrop("t/icone350847b", bare), bare, "no-plate backdrop unchanged");
        eq(tuning.applyBackdrop("s/icone350847b", glass), glass, "s/ backdrop unchanged");

        // Tone deltas on glass auto -> resolves to frosted white internally
        IconTone glassTone = tuning.applyTone("t/icone350847b", null, tunedGlass);
        check(glassTone != null, "Amap glass tone should apply deltas");
        eq(glassTone.scale, 98, "Amap scale delta -2");
        eq(glassTone.fgTint, 60, "Amap fgTint delta +10");
        eq(glassTone.fgEmboss, 12, "Amap emboss delta +12");
        eq(glassTone.fgGlow, 0, "wire glow must not fire on non-outline glass");

        // Tone deltas on wireframe outline
        IconBackdrop wire = new IconBackdrop(IconBackdrop.STYLE_OUTLINE, 0);
        IconTone baseWire = new IconTone(0, 0, 100, 0, 100, false, false,
                IconTone.FG_OUTLINE_BRAND, 0xFF3B6DF6, 100, 48, 0, 64, 0, 315, 0xFF8B5CF6, 0, 0);
        IconTone tunedWire = tuning.applyTone("t/icone350847b", baseWire, wire);
        eq(tunedWire.fgGlow, 88, "Amap wire glow delta +24");
        eq(tunedWire.fgTint, 58, "Amap wire thickness delta +10");

        // Unstyled bare icon with null tone stays null
        eq(tuning.applyTone("t/unknown_id", null, bare), null, "unknown id untouched");
        // No-plate with null tone stays null even for tuned id (avoids altering raw unstyled mode)
        eq(tuning.applyTone("t/icone350847b", null, bare), null, "bare null tone untouched");

        System.out.println("GlassIconTuning behavioral tests OK");
    }
}
"""


class GlassIconTuningTests(unittest.TestCase):
    def _validate_tsv(self, path, catalog_ids):
        seen = {}
        for idx, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
            if not line.strip() or line.lstrip().startswith('#'):
                continue
            cols = line.split('\t')
            self.assertEqual(len(cols), 7, f'{path.name}:{idx}: expected 7 columns, got {len(cols)}')
            icon_id, tint, scale_d, fg_d, emboss_d, glow_d, note = cols
            self.assertIn(icon_id, catalog_ids, f'{path.name}:{idx}: unknown icon_id {icon_id}')
            self.assertNotIn(icon_id, seen, f'{path.name}:{idx}: duplicate icon_id {icon_id}')
            self.assertTrue(tint == '-' or re.fullmatch(r'#[0-9A-Fa-f]{6}', tint), f'{path.name}:{idx}: invalid tint {tint}')
            for val, lo, hi in (
                (int(scale_d), -20, 20),
                (int(fg_d), -40, 40),
                (int(emboss_d), -40, 40),
                (int(glow_d), -40, 50),
            ):
                self.assertTrue(lo <= val <= hi, f'{path.name}:{idx}: delta {val} outside [{lo}, {hi}]')
            self.assertTrue(note.strip(), f'{path.name}:{idx}: missing note')
            seen[icon_id] = (tint, int(scale_d), int(fg_d), int(emboss_d), int(glow_d))
        return seen

    def test_tsv_schema_and_catalog_ids(self):
        self.assertTrue(TUNING_TSV.is_file(), 'missing assets/glass-icon-tuning.tsv')
        self.assertTrue(CURATED_TSV.is_file(), 'missing design/glass-tuning-curated.tsv')
        catalog_ids = {
            line.split('\t', 1)[0]
            for line in CATALOG_TSV.read_text(encoding='utf-8').splitlines()
            if line.strip() and not line.startswith('#')
        }
        curated = self._validate_tsv(CURATED_TSV, catalog_ids)
        generated = self._validate_tsv(TUNING_TSV, catalog_ids)
        self.assertIn('icone350847b', generated, 'Amap must be present in curated tuning table')
        self.assertGreaterEqual(len(generated), 1000)
        for icon_id, params in curated.items():
            self.assertIn(icon_id, generated, f'curated id missing in generated output: {icon_id}')
            self.assertEqual(generated[icon_id], params, f'curated params mismatch for {icon_id}')

    def test_java_parser_and_apply_behavior(self):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            stub_dir = td / 'com/alice/toast'
            stub_dir.mkdir(parents=True)
            (stub_dir / 'IconTone.java').write_text(STUB_ICON_TONE, encoding='utf-8')
            (stub_dir / 'IconBackdrop.java').write_text(STUB_ICON_BACKDROP, encoding='utf-8')
            harness = td / 'CheckTuning.java'
            harness.write_text(JAVA_HARNESS, encoding='utf-8')
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8', '-d', str(td),
                str(stub_dir / 'IconTone.java'),
                str(stub_dir / 'IconBackdrop.java'),
                str(ROOT / 'src/com/alice/toast/GlassIconTuning.java'),
                str(harness),
            ], check=True)
            res = subprocess.run(
                ['java', '-cp', str(td), 'com.alice.toast.CheckTuning', str(TUNING_TSV)],
                check=True, capture_output=True, text=True,
            )
            self.assertIn('GlassIconTuning behavioral tests OK', res.stdout)

    @unittest.skipUnless(ANDROID_JAR.is_file(), 'Android SDK 36 jar missing')
    def test_real_sources_javac_against_android_jar(self):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            prod = td / 'Product.java'
            prod.write_text(
                'package com.alice.toast;\n'
                'final class Product { static final String STYLE="glass"; static final boolean SMARTISAN=false; static final boolean BACKDROP=true; }\n',
                encoding='utf-8',
            )
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8',
                '-cp', str(ANDROID_JAR), '-d', str(td),
                str(prod),
                str(ROOT / 'src/com/alice/toast/PackWriter.java'),
                str(ROOT / 'src/com/alice/toast/SeriesIcons.java'),
                str(ROOT / 'src/com/alice/toast/RegionSeries.java'),
                str(ROOT / 'src/com/alice/toast/RegionBadge.java'),
                str(ROOT / 'src/com/alice/toast/GlassIconTuning.java'),
                str(ROOT / 'src/com/alice/toast/BrandColorTable.java'),
                str(ROOT / 'src/com/alice/toast/IconForegroundPipeline.java'),
                str(ROOT / 'src/com/alice/toast/BackdropImageStore.java'),
                str(ROOT / 'src/com/alice/toast/BackdropRenderer.java'),
                str(ROOT / 'src/com/alice/toast/StylizedPlateRenderer.java'),
                str(ROOT / 'src/com/alice/toast/IconBackdrop.java'),
                str(ROOT / 'src/com/alice/toast/IconTone.java'),
                str(ROOT / 'src/com/alice/toast/AppearanceRecipe.java'),
                *map(str, (ROOT / 'framework/src/iconkit').glob('*.java')),
            ], check=True)


if __name__ == '__main__':
    unittest.main()
