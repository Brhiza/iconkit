import iconkit.PackMapping;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;

class Check {
    public static void main(String[] args) throws Exception {
        String xml = "<resources><package name='demo.one' drawable='a'/>"
            + "<item component='ComponentInfo{demo.two/demo.two.A}' drawable='a'/>"
            + "<item component='ComponentInfo{demo.two/demo.two.B}' drawable='b'/></resources>";
        PackMapping rules = new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            Map.of("a","preferred"), Map.of("demo.two/.A","manual"), Set.of("demo.one/demo.one.C","demo.two/demo.two.C"));
        assert rules.autoMatched().equals(Set.of("demo.one/demo.one.C"));
        assert "manual".equals(rules.drawableFor("demo.two/demo.two.A"));
        assert "preferred".equals(rules.drawableFor("demo.one/demo.one.C"));
        assert rules.drawableFor("demo.two/demo.two.C") == null;
        assert rules.binaryXml().length > 8;
        assert new String(rules.textXml(), StandardCharsets.UTF_8).contains("manual");
    }
}
