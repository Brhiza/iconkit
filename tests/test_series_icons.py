import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

JAVA_HARNESS = r"""
import com.alice.toast.SeriesIcons;
import iconkit.PackMapping;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public class CheckSeries {
    static void eq(Object a, Object b, String msg) {
        if (!Objects.equals(a, b)) throw new AssertionError(msg + ": got=" + a + " expected=" + b);
    }
    public static void main(String[] args) throws Exception {
        // 1. Parse SeriesIcons TSV with brand-logo series_* targets
        String tsv = String.join("\n",
            "# comment",
            "icond79aaee0\tbank\t银行卡\tseries_icond79aaee0",
            "icon7168d3b6\tbank\t银行卡\tseries_icon7168d3b6",
            "cn_qdrive\tdrive\t云盘\tseries_cn_qdrive"
        ) + "\n";
        SeriesIcons parsed = SeriesIcons.parse(new ByteArrayInputStream(tsv.getBytes(StandardCharsets.UTF_8)));
        eq(parsed.groups().size(), 2, "group count");
        eq(parsed.groups().get(0).id, "bank", "first group");
        eq(parsed.groups().get(0).count, 2, "bank count");
        eq(parsed.groups().get(0).previewTargets.size(), 2, "bank previews");
        eq(parsed.overridesFor(Collections.singleton("bank")).size(), 2, "bank overrides");
        eq(parsed.overridesFor(Collections.emptySet()).size(), 0, "empty overrides");

        // 2. Verify PackWriter priority: choices (t/s/r) > seriesOverrides (r/) > preferOriginals (s/) > default (t/)
        File zipPath = new File(args[0]);
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zipPath))) {
            String catalog = String.join("\n",
                "icond79aaee0\t中国工商银行\t金融\tcom.icbc\ts_icbc",
                "icon7168d3b6\t中国建设银行\t金融\tcom.ccb\ts_ccb",
                "cn_qdrive\t夸克网盘\t工具\tcom.quark\t"
            ) + "\n";
            String appfilter = String.join("\n",
                "<resources>",
                "  <item component=\"ComponentInfo{com.icbc/com.icbc.Main}\" drawable=\"icond79aaee0\"/>",
                "  <item component=\"ComponentInfo{com.ccb/com.ccb.Main}\" drawable=\"icon7168d3b6\"/>",
                "  <item component=\"ComponentInfo{com.quark/com.quark.Main}\" drawable=\"cn_qdrive\"/>",
                "</resources>"
            );
            String officialPref = "com.icbc/icond79aaee0\ts_icbc\n";
            String[][] files = {
                {"assets/catalog.tsv", catalog},
                {"assets/aliases.tsv", ""},
                {"assets/official-variants.tsv", ""},
                {"assets/official-preferred.tsv", officialPref},
                {"assets/launcher-labels.tsv", ""},
                {"assets/series-icons.tsv", tsv},
                {"assets/appfilter.xml", appfilter},
                {"res/drawable-nodpi-v4/icond79aaee0.png", "x"},
                {"res/drawable-nodpi-v4/icon7168d3b6.png", "x"},
                {"res/drawable-nodpi-v4/cn_qdrive.png", "x"},
                {"assets/series/series_icond79aaee0.webp", "x"},
                {"assets/series/series_icon7168d3b6.png", "x"},
                {"assets/series/series_cn_qdrive.webp", "x"},
                {"assets/smartisan/s_icbc.png", "x"},
                {"assets/smartisan/s_ccb.png", "x"},
            };
            for (String[] f : files) {
                out.putNextEntry(new ZipEntry(f[0]));
                out.write(f[1].getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        Set<String> installed = new HashSet<>(Arrays.asList(
            "com.icbc/com.icbc.Main",
            "com.ccb/com.ccb.Main",
            "com.quark/com.quark.Main"
        ));
        Map<String, String> choices = new HashMap<>();
        choices.put("com.ccb/com.ccb.Main", "t/icon7168d3b6");
        Map<String, String> series = parsed.overridesFor(Collections.singleton("bank"));
        try (ZipFile zf = new ZipFile(zipPath)) {
            Class<?> pwCls = Class.forName("com.alice.toast.PackWriter");
            java.lang.reflect.Constructor<?> ctor = pwCls.getDeclaredConstructor();
            ctor.setAccessible(true);
            Object pw = ctor.newInstance();
            java.lang.reflect.Method prep = pwCls.getDeclaredMethod(
                "prepare", ZipFile.class, boolean.class, Map.class, Map.class, Set.class, File.class, Map.class);
            prep.setAccessible(true);
            PackMapping map = (PackMapping) prep.invoke(pw, zf, true, series, choices, installed, null, new HashMap<>());
            eq(map.drawableFor("com.icbc/com.icbc.Main"), "series_icond79aaee0", "series wins over original");
            eq(map.drawableFor("com.ccb/com.ccb.Main"), "icon7168d3b6", "manual choice wins over series");
            eq(map.drawableFor("com.quark/com.quark.Main"), "cn_qdrive", "disabled series keeps default");
            java.lang.reflect.Method selKey = pwCls.getDeclaredMethod("selectionKey", String.class);
            selKey.setAccessible(true);
            eq(selKey.invoke(pw, "series_icond79aaee0"), "r/series_icond79aaee0", "selectionKey uses r/ prefix");
            eq(selKey.invoke(pw, "series_icon7168d3b6"), "r/series_icon7168d3b6", "selectionKey png uses r/ prefix");
        }
        // 3. Verify PackWriter works without Smartisan tables/assets even when useOriginals=true
        File noSmZip = new File(args[0] + ".nosm.zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(noSmZip))) {
            String catalog = "icond79aaee0\t中国工商银行\t金融\tcom.icbc\t\n";
            String appfilter = "<resources><item component=\"ComponentInfo{com.icbc/com.icbc.Main}\" drawable=\"icond79aaee0\"/></resources>";
            String[][] files = {
                {"assets/catalog.tsv", catalog},
                {"assets/aliases.tsv", ""},
                {"assets/launcher-labels.tsv", ""},
                {"assets/appfilter.xml", appfilter},
                {"res/drawable-nodpi-v4/icond79aaee0.png", "x"},
            };
            for (String[] f : files) {
                out.putNextEntry(new ZipEntry(f[0]));
                out.write(f[1].getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        try (ZipFile zf = new ZipFile(noSmZip)) {
            Class<?> pwCls = Class.forName("com.alice.toast.PackWriter");
            java.lang.reflect.Constructor<?> ctor = pwCls.getDeclaredConstructor();
            ctor.setAccessible(true);
            Object pw = ctor.newInstance();
            java.lang.reflect.Method prep = pwCls.getDeclaredMethod(
                "prepare", ZipFile.class, boolean.class, Map.class, Map.class, Set.class, File.class, Map.class);
            prep.setAccessible(true);
            PackMapping map = (PackMapping) prep.invoke(pw, zf, true, Collections.emptyMap(),
                Collections.emptyMap(), Collections.singleton("com.icbc/com.icbc.Main"), null, new HashMap<>());
            eq(map.drawableFor("com.icbc/com.icbc.Main"), "icond79aaee0", "non-smartisan keeps default icon");
        }
        System.out.println("SeriesIcons & PackWriter r/ priority OK");
    }
}
"""


class SeriesIconsTests(unittest.TestCase):
    def test_series_icons_parse_and_override_priority(self):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            harness = td / 'CheckSeries.java'
            harness.write_text(JAVA_HARNESS, encoding='utf-8')
            sources = [
                *map(str, (ROOT / 'framework/src/iconkit').glob('*.java')),
                str(ROOT / 'src/com/alice/toast/PackWriter.java'),
                str(ROOT / 'src/com/alice/toast/SeriesIcons.java'),
                str(ROOT / 'src/com/alice/toast/RegionSeries.java'),
                str(harness),
            ]
            subprocess.run(['javac', '--release', '11', '-encoding', 'UTF-8', '-d', str(td), *sources], check=True)
            res = subprocess.run(['java', '-cp', str(td), 'CheckSeries', str(td / 'mock.zip')],
                                 check=True, capture_output=True, text=True)
            self.assertIn('SeriesIcons & PackWriter r/ priority OK', res.stdout)


if __name__ == '__main__':
    unittest.main()
