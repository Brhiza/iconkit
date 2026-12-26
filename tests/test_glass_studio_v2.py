import subprocess
import tempfile
import unittest
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'framework'))
from common import sdk_tools

_, _, ANDROID_JAR = sdk_tools()

JAVA_HARNESS = r"""
package com.alice.toast;

import java.util.Base64;
import java.util.Objects;

public class CheckGlassStudioV2 {
    static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError(msg);
    }

    static void eq(Object a, Object b, String msg) {
        if (!Objects.equals(a, b)) {
            throw new AssertionError(msg + ": got=" + a + " expected=" + b);
        }
    }

    public static void main(String[] args) {
        int[] styles = {
            IconBackdrop.STYLE_KEYCAP,
            IconBackdrop.STYLE_BEZEL,
            IconBackdrop.STYLE_POP,
            IconBackdrop.STYLE_FRAME,
            IconBackdrop.STYLE_ACRYLIC,
            IconBackdrop.STYLE_CARTRIDGE,
            IconBackdrop.STYLE_SCULPT,
            IconBackdrop.STYLE_COIN,
            IconBackdrop.STYLE_CRT,
            IconBackdrop.STYLE_STAMP,
            IconBackdrop.STYLE_PRISM,
        };
        for (int s : styles) {
            IconBackdrop def = IconBackdrop.defaultPresetFor(s);
            eq(def.style, s, "defaultPresetFor style " + s);
            check(def.isStylized(), "must report isStylized() for " + s);
            check(def.hasPlate(), "must report hasPlate() for " + s);
            check(!def.styleName().isEmpty(), "styleName must not be empty for " + s);
        }

        // Verify all 9 textures & all 15 fgStyle values clamp and name cleanly.
        for (int tex = IconBackdrop.TEXTURE_NONE; tex <= IconBackdrop.TEXTURE_SUNBURST; tex++) {
            IconBackdrop b = new IconBackdrop(
                IconBackdrop.STYLE_KEYCAP, 24, 70, 6, false, false,
                88, true, 0, 0, 0, 0, 0xFF3B6DF6,
                24, 52, 22, 60, 315, 100, 40, 0, 0,
                tex, 50, 0xFF8B5CF6, false, 0, 0, 55
            );
            eq(b.plateTexture, tex, "texture clamp " + tex);
        }
        IconBackdrop texOverflow = new IconBackdrop(
            IconBackdrop.STYLE_KEYCAP, 24, 70, 6, false, false,
            88, true, 0, 0, 0, 0, 0xFF3B6DF6,
            24, 52, 22, 60, 315, 100, 40, 0, 0,
            99, 50, 0xFF8B5CF6, false, 0, 99, 150
        );
        eq(texOverflow.plateTexture, IconBackdrop.TEXTURE_SUNBURST, "texture max clamp");
        eq(texOverflow.plateVariant, IconBackdrop.MAX_PLATE_VARIANT, "variant max clamp");
        eq(texOverflow.plateDepth, 100, "depth max clamp");

        for (int fg = IconTone.FG_AUTO; fg <= IconTone.FG_PHOSPHOR; fg++) {
            IconTone t = new IconTone(0, 0, 100, 0, 100, false, false,
                fg, 0xFFF4D88C, 100, 56, 0, 0, 40, 315, 0xFF8C6122, 0, 0);
            eq(t.fgStyle, fg, "fgStyle clamp " + fg);
            check(!t.fgStyleName().isEmpty(), "fgStyleName must not be empty for " + fg);
        }
        check(new IconTone(0, 0, 100, 0, 100, false, false,
            IconTone.FG_PHOSPHOR, 0xFF3B6DF6, 100, 50, 0, 0, 0, 315).needsDarkPreviewWithoutPlate(),
            "FG_PHOSPHOR needs dark preview without plate");

        // Distinct cache keys across variants and depths
        check(!IconBackdrop.KEYCAP_DARK.cacheKey().equals(IconBackdrop.KEYCAP_CREAM.cacheKey()),
            "keycap dark vs cream cacheKey must differ");
        check(!IconBackdrop.BEZEL_GOLD.cacheKey().equals(IconBackdrop.BEZEL_TITANIUM.cacheKey()),
            "bezel gold vs titanium cacheKey must differ");
        IconBackdrop shallower = new IconBackdrop(
            IconBackdrop.STYLE_PRISM, 24, 71, 6, false, false,
            94, true, IconBackdrop.GLASS_TINT_ICE, 56, 66, 0, 0xFF3B6DF6,
            30, 62, 46, 50, 315, 100, 48, 68, 56,
            0, 0, 0xFF8B5CF6, false, 0, 0, 30
        );
        check(!IconBackdrop.ICE_PRISM.cacheKey().equals(shallower.cacheKey()),
            "prism depth difference must change cacheKey");

        // AppearanceRecipe V1 round-trip remains untouched
        String v1Code = AppearanceRecipe.encode(IconBackdrop.OBSIDIAN_ROUND, IconTone.DEFAULT);
        byte[] v1Buf = Base64.getUrlDecoder().decode(v1Code.substring(AppearanceRecipe.PREFIX.length()));
        eq((int) v1Buf[0], 1, "obsidian round encodes as V1");
        AppearanceRecipe.Entry v1Dec = AppearanceRecipe.decode(v1Code, false, false, false, false);
        check(v1Dec != null, "V1 decode must succeed");
        check(v1Dec.backdrop.matchesPreset(IconBackdrop.OBSIDIAN_ROUND), "V1 backdrop mismatch");
        eq(v1Dec.backdrop.plateVariant, IconBackdrop.DEFAULT_PLATE_VARIANT, "V1 default variant");
        eq(v1Dec.backdrop.plateDepth, IconBackdrop.DEFAULT_PLATE_DEPTH, "V1 default depth");

        // AppearanceRecipe V2 round-trip remains untouched
        String v2Code = AppearanceRecipe.encode(IconBackdrop.BRUSHED_TITANIUM, IconTone.DEFAULT);
        byte[] v2Buf = Base64.getUrlDecoder().decode(v2Code.substring(AppearanceRecipe.PREFIX.length()));
        eq((int) v2Buf[0], 2, "brushed titanium encodes as V2");
        AppearanceRecipe.Entry v2Dec = AppearanceRecipe.decode(v2Code, false, false, false, false);
        check(v2Dec != null, "V2 decode must succeed");
        check(v2Dec.backdrop.matchesPreset(IconBackdrop.BRUSHED_TITANIUM), "V2 backdrop mismatch");

        // AppearanceRecipe V3 round-trip across stylized presets + new foreground crafts
        IconBackdrop[] v3Plates = {
            IconBackdrop.KEYCAP_DARK,
            IconBackdrop.KEYCAP_CREAM,
            IconBackdrop.BEZEL_GOLD,
            IconBackdrop.POP_COMIC,
            IconBackdrop.COIN_MEDALLION,
            IconBackdrop.ICE_PRISM,
            IconBackdrop.CRT_DISPLAY,
            IconBackdrop.POSTAGE_STAMP,
        };
        int[] v3Fgs = {
            IconTone.FG_ORIGINAL,
            IconTone.FG_DEBOSSED,
            IconTone.FG_METAL_RELIEF,
            IconTone.FG_INK_OUTLINE,
            IconTone.FG_METAL_RELIEF,
            IconTone.FG_ORIGINAL,
            IconTone.FG_PHOSPHOR,
            IconTone.FG_DEBOSSED,
        };
        for (int i = 0; i < v3Plates.length; i++) {
            IconBackdrop plate = v3Plates[i];
            IconTone tone = new IconTone(0, 0, 100, 0, 100, false, false,
                v3Fgs[i], 0xFFF4D88C, 100, 56, 0, 0, 40, 315, 0xFF8C6122, 0, 0);
            String code = AppearanceRecipe.encode(plate, tone);
            byte[] raw = Base64.getUrlDecoder().decode(code.substring(AppearanceRecipe.PREFIX.length()));
            eq((int) raw[0], 3, "stylized preset encodes as V3: " + plate.styleName());
            AppearanceRecipe.Entry dec = AppearanceRecipe.decode("share " + code + "!", false, false, false, false);
            check(dec != null, "V3 decode failed for " + plate.styleName());
            check(dec.backdrop.matchesPreset(plate), "V3 backdrop mismatch for " + plate.styleName());
            eq(dec.backdrop.plateVariant, plate.plateVariant, "V3 variant mismatch for " + plate.styleName());
            eq(dec.backdrop.plateDepth, plate.plateDepth, "V3 depth mismatch for " + plate.styleName());
            eq(dec.tone.fgStyle, v3Fgs[i], "V3 fgStyle mismatch for " + plate.styleName());
        }

        // Corrupted V3 CRC-8 must be rejected
        String bad = AppearanceRecipe.encode(IconBackdrop.KEYCAP_DARK, IconTone.DEFAULT);
        char last = bad.charAt(bad.length() - 1);
        char flipped = last == 'A' ? 'B' : 'A';
        String corrupted = bad.substring(0, bad.length() - 1) + flipped;
        check(AppearanceRecipe.decode(corrupted, false, false, false, false) == null,
            "corrupted CRC-8 must be rejected");

        // Contrast helper / dark preview checks
        check(IconBackdrop.needsDarkPreview(IconBackdrop.KEYCAP_DARK, IconTone.DEFAULT), "KEYCAP_DARK dark preview");
        check(!IconBackdrop.needsDarkPreview(IconBackdrop.KEYCAP_CREAM, IconTone.DEFAULT), "KEYCAP_CREAM light preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.BEZEL_GOLD, IconTone.DEFAULT), "BEZEL_GOLD dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.ICE_PRISM, IconTone.DEFAULT), "ICE_PRISM dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.ACRYLIC_NEON, IconTone.DEFAULT), "ACRYLIC_NEON dark preview");
        check(IconBackdrop.needsDarkPreview(IconBackdrop.CRT_DISPLAY, IconTone.DEFAULT), "CRT_DISPLAY dark preview");

        System.out.println("GlassStudioV2 behavioral tests OK");
    }
}
"""


STUB_COLOR = r"""
package android.graphics;
public class Color {
    public static int alpha(int c) { return (c >>> 24) & 0xFF; }
    public static int red(int c) { return (c >> 16) & 0xFF; }
    public static int green(int c) { return (c >> 8) & 0xFF; }
    public static int blue(int c) { return c & 0xFF; }
    public static int argb(int a, int r, int g, int b) { return (a << 24) | (r << 16) | (g << 8) | b; }
    public static int rgb(int r, int g, int b) { return 0xFF000000 | (r << 16) | (g << 8) | b; }
}
"""

STUB_COLOR_MATRIX = r"""
package android.graphics;
public class ColorMatrix {
    private final float[] m = new float[20];
    public ColorMatrix() { reset(); }
    public ColorMatrix(float[] src) { System.arraycopy(src, 0, m, 0, 20); }
    public void reset() { m[0]=m[6]=m[12]=m[18]=1f; }
    public float[] getArray() { return m; }
    public void setSaturation(float sat) {}
    public void postConcat(ColorMatrix post) {}
}
"""

STUB_COLOR_MATRIX_FILTER = r"""
package android.graphics;
public class ColorMatrixColorFilter extends ColorFilter {
    public ColorMatrixColorFilter(ColorMatrix m) {}
}
"""

class GlassStudioV2Tests(unittest.TestCase):
    @unittest.skipUnless(ANDROID_JAR.is_file(), 'Android SDK 36 jar missing')
    def test_models_and_recipe_v3_roundtrip(self):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            prod = td / 'Product.java'
            prod.write_text(
                'package com.alice.toast;\n'
                'final class Product { static final String STYLE="glass"; static final boolean SMARTISAN=false; static final boolean BACKDROP=true; }\n',
                encoding='utf-8',
            )
            harness = td / 'CheckGlassStudioV2.java'
            harness.write_text(JAVA_HARNESS, encoding='utf-8')
            stubs_dir = td / 'stubs/android/graphics'
            stubs_dir.mkdir(parents=True)
            (stubs_dir / 'Color.java').write_text(STUB_COLOR, encoding='utf-8')
            (stubs_dir / 'ColorMatrix.java').write_text(STUB_COLOR_MATRIX, encoding='utf-8')
            (stubs_dir / 'ColorMatrixColorFilter.java').write_text(STUB_COLOR_MATRIX_FILTER, encoding='utf-8')
            rt_dir = td / 'rt'
            rt_dir.mkdir()
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8',
                '-cp', str(ANDROID_JAR), '-d', str(rt_dir),
                str(stubs_dir / 'Color.java'),
                str(stubs_dir / 'ColorMatrix.java'),
                str(stubs_dir / 'ColorMatrixColorFilter.java'),
            ], check=True)
            subprocess.run([
                'javac', '--release', '11', '-encoding', 'UTF-8',
                '-cp', str(ANDROID_JAR), '-d', str(td),
                str(prod),
                str(ROOT / 'src/com/alice/toast/PackWriter.java'),
                str(ROOT / 'src/com/alice/toast/SeriesIcons.java'),
                str(ROOT / 'src/com/alice/toast/RegionSeries.java'),
                str(ROOT / 'src/com/alice/toast/RegionBadge.java'),
                str(ROOT / 'src/com/alice/toast/GlassIconTuning.java'),
                str(ROOT / 'src/com/alice/toast/IconForegroundPipeline.java'),
                str(ROOT / 'src/com/alice/toast/BackdropRenderer.java'),
                str(ROOT / 'src/com/alice/toast/StylizedPlateRenderer.java'),
                str(ROOT / 'src/com/alice/toast/IconBackdrop.java'),
                str(ROOT / 'src/com/alice/toast/IconTone.java'),
                str(ROOT / 'src/com/alice/toast/AppearanceRecipe.java'),
                *map(str, (ROOT / 'framework/src/iconkit').glob('*.java')),
                str(harness),
            ], check=True)
            res = subprocess.run(
                ['java', '-cp', f'{rt_dir}:{td}:{ANDROID_JAR}', 'com.alice.toast.CheckGlassStudioV2'],
                capture_output=True, text=True,
            )
            self.assertEqual(res.returncode, 0, f'stdout={res.stdout}\nstderr={res.stderr}')
            self.assertIn('GlassStudioV2 behavioral tests OK', res.stdout)


if __name__ == '__main__':
    unittest.main()
