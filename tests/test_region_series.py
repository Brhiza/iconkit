import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

JAVA_HARNESS = r"""
import com.alice.toast.RegionSeries;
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

public class CheckRegionSeries {
    static void eq(Object a, Object b, String msg) {
        if (!Objects.equals(a, b)) throw new AssertionError(msg + ": got=" + a + " expected=" + b);
    }
    public static void main(String[] args) throws Exception {
        // 1. Parse RegionSeries & verify encode/decode round-trip (including underscore in base ID)
        String regionTsv = String.join("\n",
            "# comment",
            "com.bmcc.ms.ui\ticon3e617b7c\t京\t北京移动",
            "com.kingpoint.gmcchh\ticon3e617b7c\t粤\t广东移动",
            "com.jsmcc\ticon3e617b7c\t苏\t江苏移动",
            "com.nxy.mobilebank.gz\ttoast_feedback_gxbank\t黔\t贵州农信"
        ) + "\n";
        RegionSeries region = RegionSeries.parse(new ByteArrayInputStream(regionTsv.getBytes(StandardCharsets.UTF_8)));
        eq(region.entries().size(), 4, "region count");
        eq(region.entryForPackage("com.bmcc.ms.ui").badge, "京", "beijing badge");
        eq(region.entryForComponent("com.kingpoint.gmcchh/com.kingpoint.Main").badge, "粤", "guangdong badge");

        String sid = RegionSeries.syntheticId("toast_feedback_gxbank", "黔");
        RegionSeries.Spec spec = RegionSeries.parseSynthetic(sid);
        eq(spec.baseDrawableId, "toast_feedback_gxbank", "underscore base id round-trip");
        eq(spec.badge, "黔", "badge round-trip");

        String sidDouble = RegionSeries.syntheticId("icon3e617b7c", "粤北");
        RegionSeries.Spec specDouble = RegionSeries.parseSynthetic(sidDouble);
        eq(specDouble.baseDrawableId, "icon3e617b7c", "double-char base id");
        eq(specDouble.badge, "粤北", "double-char badge");

        // 1b. Hex-suffix IDs (e.g. toast13_4_15, generic_ac) must round-trip unambiguously
        for (String hexBase : new String[]{"toast13_4_15", "generic_ac", "app_demo_deadbeef", "icon_1a_2b"}) {
            String hexSynth = RegionSeries.syntheticId(hexBase, "沪");
            RegionSeries.Spec hexSpec = RegionSeries.parseSynthetic(hexSynth);
            eq(hexSpec.baseDrawableId, hexBase, "hex suffix base id: " + hexBase);
            eq(hexSpec.badge, "沪", "hex suffix badge: " + hexBase);
        }
        // Legacy delimiter fallback remains readable
        RegionSeries.Spec legacy = RegionSeries.parseSynthetic("region_toast_feedback_gxbank_9ed4");
        eq(legacy.baseDrawableId, "toast_feedback_gxbank", "legacy fallback base id");
        eq(legacy.badge, "黔", "legacy fallback badge");

        // 2. Stacking bank series + region series
        Map<String, String> baseSeries = new HashMap<>();
        baseSeries.put("toast_feedback_gxbank", "series_toast_feedback_gxbank");
        Map<String, String> stacked = region.overridesFor(baseSeries);
        String expectedBankRegion = RegionSeries.syntheticId("series_toast_feedback_gxbank", "黔");
        eq(stacked.get("com.nxy.mobilebank.gz/toast_feedback_gxbank"), expectedBankRegion, "bank + region stacking");
        String expectedBeijing = RegionSeries.syntheticId("icon3e617b7c", "京");
        eq(stacked.get("com.bmcc.ms.ui/icon3e617b7c"), expectedBeijing, "mobile region override");

        // 3. Verify PackWriter.prepare maps distinct packages sharing one icon_id independently
        File zipPath = new File(args[0]);
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zipPath))) {
            String catalog = String.join("\n",
                "icon3e617b7c\t中国移动\t生活服务\tcom.greenpoint.android.mc10086.activity com.bmcc.ms.ui com.kingpoint.gmcchh\t",
                "toast_feedback_gxbank\t中国农信\t金融\tcom.nxy.mobilebank.gz\t"
            ) + "\n";
            String appfilter = String.join("\n",
                "<resources>",
                "  <item component=\"ComponentInfo{com.greenpoint.android.mc10086.activity/com.mc.Main}\" drawable=\"icon3e617b7c\"/>",
                "  <item component=\"ComponentInfo{com.bmcc.ms.ui/com.bmcc.Main}\" drawable=\"icon3e617b7c\"/>",
                "  <item component=\"ComponentInfo{com.kingpoint.gmcchh/com.gd.Main}\" drawable=\"icon3e617b7c\"/>",
                "  <item component=\"ComponentInfo{com.jsmcc/com.jsmcc.Main}\" drawable=\"icon3a45b501\"/>",
                "  <item component=\"ComponentInfo{com.nxy.mobilebank.gz/com.gz.Main}\" drawable=\"toast_feedback_gxbank\"/>",
                "</resources>"
            );
            String seriesTsv = "toast_feedback_gxbank\tbank\t银行卡\tseries_toast_feedback_gxbank\n";
            String aliasesTsv = "icon3a45b501\ticon3e617b7c\ts_6ebd038b58396db584465a331d09eb96\n";
            String[][] files = {
                {"assets/catalog.tsv", catalog},
                {"assets/aliases.tsv", aliasesTsv},
                {"assets/launcher-labels.tsv", ""},
                {"assets/series-icons.tsv", seriesTsv},
                {"assets/region-series.tsv", regionTsv},
                {"assets/appfilter.xml", appfilter},
                {"res/drawable-nodpi-v4/icon3e617b7c.png", "x"},
                {"res/drawable-nodpi-v4/toast_feedback_gxbank.png", "x"},
                {"assets/series/series_toast_feedback_gxbank.png", "x"},
            };
            for (String[] f : files) {
                out.putNextEntry(new ZipEntry(f[0]));
                out.write(f[1].getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        Set<String> installed = new HashSet<>(Arrays.asList(
            "com.greenpoint.android.mc10086.activity/com.mc.Main",
            "com.bmcc.ms.ui/com.bmcc.Main",
            "com.kingpoint.gmcchh/com.gd.Main",
            "com.jsmcc/com.jsmcc.Main",
            "com.nxy.mobilebank.gz/com.gz.Main"
        ));
        Map<String, String> choices = new HashMap<>();
        choices.put("com.kingpoint.gmcchh/com.gd.Main", "t/icon3e617b7c");
        Map<String, String> merged = new LinkedHashMap<>(baseSeries);
        merged.putAll(stacked);
        String expectedJiangsu = RegionSeries.syntheticId("icon3e617b7c", "苏");
        try (ZipFile zf = new ZipFile(zipPath)) {
            Class<?> pwCls = Class.forName("com.alice.toast.PackWriter");
            java.lang.reflect.Constructor<?> ctor = pwCls.getDeclaredConstructor();
            ctor.setAccessible(true);
            Object pw = ctor.newInstance();
            java.lang.reflect.Method prep = pwCls.getDeclaredMethod(
                "prepare", ZipFile.class, boolean.class, Map.class, Map.class, Set.class, File.class, Map.class);
            prep.setAccessible(true);
            PackMapping map = (PackMapping) prep.invoke(pw, zf, true, merged, choices, installed, null, new HashMap<>());
            eq(map.drawableFor("com.greenpoint.android.mc10086.activity/com.mc.Main"), "icon3e617b7c", "national mobile unchanged");
            eq(map.drawableFor("com.bmcc.ms.ui/com.bmcc.Main"), expectedBeijing, "beijing gets region badge");
            eq(map.drawableFor("com.kingpoint.gmcchh/com.gd.Main"), "icon3e617b7c", "manual choice beats region series");
            eq(map.drawableFor("com.jsmcc/com.jsmcc.Main"), expectedJiangsu, "alias appfilter entry gets region badge with useOriginals=true");
            eq(map.drawableFor("com.nxy.mobilebank.gz/com.gz.Main"), expectedBankRegion, "gz nongxin gets bank + region badge");
            java.lang.reflect.Method selKey = pwCls.getDeclaredMethod("selectionKey", String.class);
            selKey.setAccessible(true);
            eq(selKey.invoke(pw, expectedBeijing), "r/" + expectedBeijing, "selectionKey keeps r/ for synthetic region id");
        }
        System.out.println("RegionSeries & PackWriter stacking OK");
    }
}
"""


class RegionSeriesTests(unittest.TestCase):
    def test_region_series_and_stacking(self):
        with tempfile.TemporaryDirectory() as tmp:
            td = Path(tmp)
            harness = td / 'CheckRegionSeries.java'
            harness.write_text(JAVA_HARNESS, encoding='utf-8')
            sources = [
                *map(str, (ROOT / 'framework/src/iconkit').glob('*.java')),
                str(ROOT / 'src/com/alice/toast/PackWriter.java'),
                str(ROOT / 'src/com/alice/toast/SeriesIcons.java'),
                str(ROOT / 'src/com/alice/toast/RegionSeries.java'),
                str(harness),
            ]
            subprocess.run(['javac', '--release', '11', '-encoding', 'UTF-8', '-d', str(td), *sources], check=True)
            res = subprocess.run(['java', '-cp', str(td), 'CheckRegionSeries', str(td / 'mock.zip')],
                                 check=True, capture_output=True, text=True)
            self.assertIn('RegionSeries & PackWriter stacking OK', res.stdout)


if __name__ == '__main__':
    unittest.main()
