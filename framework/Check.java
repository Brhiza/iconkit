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
        PackMapping.Labels labels=new PackMapping.Labels();
        labels.readRow(new String[]{"a","咪咕音乐","音乐","demo.two",""});
        labels.readRow(new String[]{"b","动听","音乐","demo.two",""});
        String alias="demo.two/demo.two.NewAlias";
        labels.apps.put("demo.two","动听");
        labels.entries.put(alias,"播放");
        PackMapping named=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(),Map.of(),Set.of(alias),labels);
        assert "b".equals(named.drawableFor(alias));
        assert named.autoMatched().contains(alias);
        assert "b".equals(named.themeIcons(Set.of(alias),new java.util.HashSet<>()).get("demo.two"));
        String exact="demo.two/demo.two.A";
        labels.entries.put(exact,"动听");
        PackMapping multi=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(),Map.of(),Set.of(alias,exact),labels);
        assert "a".equals(multi.drawableFor(exact));
        assert multi.drawableFor(alias)==null;
        assert !multi.themeIcons(null,new java.util.HashSet<>()).containsKey("demo.two");
        labels.visible=Set.of(alias);
        PackMapping disabled=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(),Map.of(),Set.of(alias,exact,"demo.two/demo.two.Inactive"),labels);
        assert "b".equals(disabled.drawableFor(alias));
        assert disabled.drawableFor("demo.two/demo.two.Inactive")==null;
        labels.visible=null;
        labels.entries.put(alias,"咪咕音乐");
        PackMapping preferred=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of("a","original"),Map.of(),Set.of(alias,exact),labels);
        assert "original".equals(preferred.drawableFor(alias));
        labels.catalog.put("b","咪咕音乐");
        PackMapping ambiguous=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(),Map.of(),Set.of(alias),labels);
        assert ambiguous.drawableFor(alias)==null;
        assert rules.binaryXml().length > 8;
        assert new String(rules.textXml(), StandardCharsets.UTF_8).contains("manual");
    }
}
