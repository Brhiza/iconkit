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
        Map<String,String> specific=Map.of("a","generic","demo.one/a","vendor","demo.extra/","archive");
        String extra="demo.extra/demo.extra.Start";
        PackMapping original=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            specific,Map.of(),Set.of(extra,"demo.one/demo.one.C"));
        assert "vendor".equals(original.drawableFor("demo.one/demo.one.C"));
        assert "generic".equals(original.drawableFor("demo.two/demo.two.A"));
        assert "archive".equals(original.drawableFor(extra));
        assert "archive".equals(original.themeIcons(Set.of(extra),new java.util.HashSet<>()).get("demo.extra"));
        PackMapping unknownMultiple=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            specific,Map.of(extra,"chosen"),Set.of(extra,"demo.extra/demo.extra.Second"));
        assert "chosen".equals(unknownMultiple.drawableFor(extra));
        assert unknownMultiple.drawableFor("demo.extra/demo.extra.Second")==null;
        String first="demo.archive/demo.archive.Start", second="demo.archive/demo.archive.Other";
        Map<String,String> archiveRules=Map.of("ComponentInfo{"+first+"}","archived");
        PackMapping mixed=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            archiveRules,Map.of(),Set.of(first,second));
        assert "archived".equals(mixed.drawableFor(first)) && mixed.drawableFor(second)==null;
        assert mixed.autoMatched().isEmpty();
        assert mixed.themeIcons(Set.of(first,second),new java.util.HashSet<>()).isEmpty();
        PackMapping singleArchive=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            archiveRules,Map.of(),Set.of(first));
        assert "archived".equals(singleArchive.themeIcons(Set.of(first),new java.util.HashSet<>()).get("demo.archive"));
        PackMapping override=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
            archiveRules,Map.of(first,"chosen"),Set.of(first));
        assert "chosen".equals(override.drawableFor(first));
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
        PackMapping shared=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of("a","same","b","same"),Map.of(),Set.of(alias));
        assert "same".equals(shared.drawableFor(alias)) && shared.autoMatched().contains(alias);
        PackMapping single=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of("a","original"),Map.of(),Set.of(exact));
        assert "original".equals(single.themeIcons(Set.of(exact),new java.util.HashSet<>()).get("demo.two"));
        String days="<resources><item component='ComponentInfo{cal/cal.Home}' drawable='day'/>"
                +"<calendar component='ComponentInfo{cal/cal.Home}' prefix='calendar_d'/></resources>";
        for(boolean prefer:new boolean[]{false,true}) {
            PackMapping calendar=new PackMapping(new ByteArrayInputStream(days.getBytes(StandardCharsets.UTF_8)),
                    prefer?Map.of("day","official"):Map.of(),Map.of(),Set.of("cal/cal.Other"));
            assert new String(calendar.textXml(),StandardCharsets.UTF_8).contains("<calendar ")!=prefer;
            assert (prefer?"official":"day").equals(calendar.drawableFor("cal/cal.Other"));
        }
        PackMapping.Labels oem=new PackMapping.Labels();
        oem.readRow(new String[]{"a","电话","系统","demo.two",""});
        oem.readRow(new String[]{"b","联系人","系统","demo.two",""});
        oem.readAlternates(new ByteArrayInputStream("a\tPhone|Shared\nb\tContacts|通讯录|Shared\n".getBytes(StandardCharsets.UTF_8)));
        oem.apps.put("demo.two","Phone");
        oem.entries.put(exact,"Contacts");
        oem.entries.put(alias,"  CONTACTS ");
        String unknown="demo.two/demo.two.Unknown";
        oem.entries.put(unknown,"Contacts Pro");
        String conflict="demo.two/demo.two.Conflict";
        oem.entries.put(conflict,"Shared");
        PackMapping localized=new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of("a","official"),Map.of(),oem.entries.keySet(),oem);
        assert "official".equals(localized.drawableFor(exact));
        assert "b".equals(localized.drawableFor(alias));
        assert localized.drawableFor(unknown)==null && localized.drawableFor(conflict)==null;
        assert rules.binaryXml().length > 8;
        assert new String(rules.textXml(), StandardCharsets.UTF_8).contains("manual");

        // Short class name in appfilter.xml must normalize and match full ComponentName.
        String shortXml = "<resources><item component='ComponentInfo{demo.short/.Main}' drawable='s_main'/></resources>";
        PackMapping shortRule = new PackMapping(new ByteArrayInputStream(shortXml.getBytes(StandardCharsets.UTF_8)),
                Map.of(), Map.of(), Set.of("demo.short/demo.short.Main"));
        check("s_main".equals(shortRule.drawableFor("demo.short/demo.short.Main")), "短类名精确匹配失败");
        check("s_main".equals(shortRule.drawableFor("demo.short/.Main")), "短类名查询失败");
        check(shortRule.autoMatched().isEmpty(), "短类名精确匹配不应计入 autoMatched");

        // Custom calendar prefix, package-level override removal, and unrelated preferred value isolation.
        String customCal = "<resources><package name='cal2' drawable='day'/>"
                + "<calendar component='ComponentInfo{cal2/cal2.Home}' prefix='custom_d'/></resources>";
        PackMapping calKeep = new PackMapping(new ByteArrayInputStream(customCal.getBytes(StandardCharsets.UTF_8)),
                Map.of("unrelated", "day"), Map.of(), Set.of("cal2/cal2.Other"));
        String keepText = new String(calKeep.textXml(), StandardCharsets.UTF_8);
        check(keepText.contains("prefix=\"custom_d\"") && keepText.contains("cal2.Other"), "自定义日历前缀丢失或误删");
        PackMapping calDrop = new PackMapping(new ByteArrayInputStream(customCal.getBytes(StandardCharsets.UTF_8)),
                Map.of("day", "official"), Map.of(), Set.of("cal2/cal2.Other"));
        check(!new String(calDrop.textXml(), StandardCharsets.UTF_8).contains("<calendar "), "包级原版日历未移除动态日期");

        // Empty alternates must be ignored.
        PackMapping.Labels emptyAlt = new PackMapping.Labels();
        emptyAlt.readRow(new String[]{"a","甲","系统","demo.two",""});
        emptyAlt.readRow(new String[]{"b","乙","系统","demo.two",""});
        emptyAlt.readAlternates(new ByteArrayInputStream("a\t| |甲|\n".getBytes(StandardCharsets.UTF_8)));
        emptyAlt.entries.put("demo.two/demo.two.Blank", "   ");
        PackMapping blankRule = new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(), Map.of(), emptyAlt.entries.keySet(), emptyAlt);
        check(blankRule.drawableFor("demo.two/demo.two.Blank") == null, "空别名不应命中无名入口");

        // Invalid component name must fail fast.
        try {
            new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                    Map.of(), Map.of("bad component", "x"), Set.of());
            throw new AssertionError("非法组件名未被拒绝");
        } catch (java.io.IOException expected) {}

        // Multi-level BinaryXmlWriter smoke check lives in CheckApk; here ensure lazy textXml strips control chars.
        PackMapping ctrlRule = new PackMapping(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)),
                Map.of(), Map.of("demo.two/.Ctrl", "val\u0007ok"), Set.of());
        check(new String(ctrlRule.textXml(), StandardCharsets.UTF_8).contains("drawable=\"valok\""), "未剥离 XML 控制字符");

        // Device-only filtering must keep only installed/explicit components, packages, calendars, and usedDrawables.
        String filterXml = "<resources>"
                + "<package name='keep.pkg' drawable='ico_keep_pkg'/>"
                + "<package name='drop.pkg' drawable='ico_drop_pkg'/>"
                + "<item component='ComponentInfo{keep.app/keep.app.Main}' drawable='ico_keep_item'/>"
                + "<item component='ComponentInfo{drop.app/drop.app.Main}' drawable='ico_drop_item'/>"
                + "<calendar component='ComponentInfo{keep.cal/keep.cal.Home}' prefix='calendar_d'/>"
                + "<calendar component='ComponentInfo{drop.cal/drop.cal.Home}' prefix='drop_d'/>"
                + "</resources>";
        PackMapping filtered = new PackMapping(new ByteArrayInputStream(filterXml.getBytes(StandardCharsets.UTF_8)),
                Map.of(), Map.of("choice.app/choice.app.Main", "ico_choice"),
                Set.of("keep.pkg/keep.pkg.Launcher", "keep.app/keep.app.Main", "keep.cal/keep.cal.Home"));
        filtered.filterToInstalled(
                Set.of("keep.pkg/keep.pkg.Launcher", "keep.app/keep.app.Main", "keep.cal/keep.cal.Home"),
                Set.of("choice.app/choice.app.Main"));
        String filteredText = new String(filtered.textXml(), StandardCharsets.UTF_8);
        check(filteredText.contains("ico_keep_pkg") && filteredText.contains("ico_keep_item")
                && filteredText.contains("ico_choice") && filteredText.contains("keep.cal.Home"), "精简导出误删本机或自选映射");
        check(!filteredText.contains("drop.pkg") && !filteredText.contains("drop.app")
                && !filteredText.contains("drop.cal"), "精简导出未剔除未安装映射");
        Set<String> used = filtered.usedDrawables();
        check(used.contains("ico_keep_pkg") && used.contains("ico_keep_item") && used.contains("ico_choice")
                && used.contains("calendar_d1") && used.contains("calendar_d31") && used.contains("toast_self"),
                "usedDrawables 缺少必需图标");
        check(!used.contains("ico_drop_pkg") && !used.contains("ico_drop_item") && !used.contains("drop_d1"),
                "usedDrawables 包含未安装图标");

        // Multi-launcher package with a manual override on one entry must still rescue sibling activities.
        String multiXml = "<resources>"
                + "<item component='ComponentInfo{com.demo.contacts/com.demo.contacts.PeopleActivity}' drawable='ico_people'/>"
                + "<item component='ComponentInfo{com.demo.contacts/com.demo.contacts.DialtactsActivity}' drawable='ico_dial'/>"
                + "</resources>";
        PackMapping multiRescue = new PackMapping(new ByteArrayInputStream(multiXml.getBytes(StandardCharsets.UTF_8)),
                Map.of(),
                Map.of("com.demo.contacts/com.demo.contacts.PeopleActivity", "ico_people_custom"),
                Set.of("com.demo.contacts/com.demo.contacts.PeopleActivity",
                       "com.demo.contacts/com.demo.contacts.DialtactsActivity",
                       "bad malformed oem entry"));
        Map<String, String> themeRes = multiRescue.themeEntries(null, true, new java.util.HashSet<>());
        check("ico_people_custom".equals(themeRes.get("com.demo.contacts.PeopleActivity")), "手选入口未保留");
        check("ico_dial".equals(themeRes.get("com.demo.contacts.DialtactsActivity")), "多入口包手选单枚后同包兄弟入口丢失");
        check("ico_people_custom".equals(themeRes.get("com.demo.contacts")), "多入口包手选兜底未生效");
        System.out.println("PackMapping 核心与边界校验通过");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
