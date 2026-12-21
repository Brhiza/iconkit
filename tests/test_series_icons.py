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
        // 1. Parse SeriesIcons TSV
        String tsv = String.join("\n",
            "# comment",
            "icond79aaee0\tbank\t银行卡\tgeneric_bank_red",
            "icon7168d3b6\tbank\t银行卡\tgeneric_bank_blue",
            "cn_qdrive\tdrive\t云盘\tgeneric_drive_indigo"
        );
        SeriesIcons parsed = SeriesIcons.parse(new ByteArrayInputStream(tsv.getBytes(StandardCharsets.UTF_8)));
        eq(parsed.groups().size(), 2, "group count");
        eq(parsed.groups().get(0).id, "bank", "first group");
        eq(parsed.groups().get(0).count, 2, "bank count");
        eq(parsed.groups().get(0).previewTargets.size(), 2, "bank previews");
        eq(parsed.overridesFor(Collections.singleton("bank")).size(), 2, "bank overrides");
        eq(parsed.overridesFor(Collections.emptySet()).size(), 0, "empty overrides");

        // 2. Verify PackWriter priority: choices > seriesOverrides > preferOriginals > default
        File zipPath = new File(args[0]);
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zipPath))) {
            String catalog = String.join("\n",
                "icond79aaee0\t中国工商银行\t金融\tcom.icbc\ts_icbc",
                "icon7168d3b6\t中国建设银行\t金融\tcom.ccb\ts_ccb",
                "cn_qdrive\t夸克网盘\t工具\tcom.quark\t",
                "generic_bank_red\t银行卡 · 红\t金融\t\t",
                "generic_bank_blue\t银行卡 · 蓝\t金融\t\t",
                "generic_drive_indigo\t云盘 · 靛蓝\t工具\t\t"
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
                {"assets/appfilter.xml", appfilter},
                {"res/drawable-nodpi-v4/icond79aaee0.png", "x"},
                {"res/drawable-nodpi-v4/icon7168d3b6.png", "x"},
                {"res/drawable-nodpi-v4/cn_qdrive.png", "x"},
                {"res/drawable-nodpi-v4/generic_bank_red.png", "x"},
                {"res/drawable-nodpi-v4/generic_bank_blue.png", "x"},
                {"res/drawable-nodpi-v4/generic_drive_indigo.png", "x"},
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
        Map<String, String> choices = Collections.singletonMap("com.ccb/com.ccb.Main", "t/icon7168d3b6");
        Map<String, String> series = parsed.overridesFor(Collections.singleton("bank"));
        try (ZipFile zf = new ZipFile(zipPath)) {
            PackMapping map = invokePrepare(zf, true, series, choices, installed);
            // icbc: originals=ON AND series=bank -> series MUST win over pkg/key original
            eq(map.drawableFor("com.icbc/com.icbc.Main"), "generic_bank_red", "series wins over original");
            // ccb: manual choice=t/icon7168d3b6 AND series=bank -> manual choice MUST win
            eq(map.drawableFor("com.ccb/com.ccb.Main"), "icon7168d3b6", "manual choice wins over series");
            // quark: drive series OFF -> keeps default toast icon
            eq(map.drawableFor("com.quark/com.quark.Main"), "cn_qdrive", "disabled series keeps default");
        }
        System.out.println("SeriesIcons & PackWriter priority OK");
    }

    static PackMapping invokePrepare(ZipFile zf, boolean orig, Map<String, String> series,
                                     Map<String, String> choices, Set<String> installed) throws Exception {
        Class<?> pwCls = Class.forName("com.alice.toast.PackWriter");
        java.lang.reflect.Constructor<?> ctor = pwCls.getDeclaredConstructor();
        ctor.setAccessible(true);
        Object pw = ctor.newInstance();
        java.lang.reflect.Method m = pwCls.getDeclaredMethod(
            "prepare", ZipFile.class, boolean.class, Map.class, Map.class, Set.class, File.class, Map.class);
        m.setAccessible(true);
        return (PackMapping) m.invoke(pw, zf, orig, series, choices, installed, null, new HashMap<>());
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
                str(harness),
            ]
            subprocess.run(['javac', '--release', '11', '-encoding', 'UTF-8', '-d', str(td), *sources], check=True)
            res = subprocess.run(['java', '-cp', str(td), 'CheckSeries', str(td / 'mock.zip')],
                                 check=True, capture_output=True, text=True)
            self.assertIn('SeriesIcons & PackWriter priority OK', res.stdout)


if __name__ == '__main__':
    unittest.main()
