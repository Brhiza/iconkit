package iconkit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Merge a signed, bundled appfilter with this device's launcher entries. */
public final class PackMapping {
    private final Map<String,String> items=new LinkedHashMap<>(), packages=new LinkedHashMap<>(),
            calendars=new LinkedHashMap<>();
    private final Map<String,String> unique=new HashMap<>();
    private final Map<String,String> manual=new HashMap<>();
    private final Set<String> calendarPackages=new HashSet<>();
    private final Set<String> autoMatched=new HashSet<>();
    private final BinaryXmlWriter.Element root=new BinaryXmlWriter.Element("resources");

    private static String normalize(String component) throws IOException {
        if(component.startsWith("ComponentInfo{") && component.endsWith("}"))
            component=component.substring(14,component.length()-1);
        int separator=component.indexOf('/');
        if(separator<=0 || separator==component.length()-1 || separator!=component.lastIndexOf('/')
                || component.length()>2048 || component.matches("(?s).*[\\s\\p{Cntrl}{}<>].*"))
            throw new IOException("自选应用入口无效，请重新选择");
        String pkg=component.substring(0,separator), cls=component.substring(separator+1);
        return "ComponentInfo{"+pkg+"/"+(cls.startsWith(".")?pkg:"")+cls+"}";
    }
    private static String pkg(String component) {
        return component.substring(14,component.indexOf('/'));
    }

    /** Localized device labels are used only during on-device matching. */
    public static final class Labels {
        public Set<String> visible; // null when all entries are visible
        public final Map<String,String> entries=new LinkedHashMap<>(), apps=new HashMap<>(),
                catalog=new HashMap<>();
        private final Map<String,String[]> alternates=new HashMap<>();

        public void readAlternates(InputStream input) throws IOException {
            java.io.BufferedReader rows=new java.io.BufferedReader(
                    new java.io.InputStreamReader(input,StandardCharsets.UTF_8));
            String line;
            while((line=rows.readLine())!=null) {
                String[] fields=line.split("\t",-1);
                if(fields.length!=2 || !catalog.containsKey(fields[0]))
                    throw new IOException("系统入口名称表无效，请重新安装图标包");
                alternates.put(fields[0],fields[1].split("[|]"));
            }
        }

        private static String normalizeLabel(String value) {
            return value.trim().toLowerCase(java.util.Locale.ROOT);
        }

        public void readRow(String[] row) {
            if(row.length==5) catalog.put(row[0],row[1]);
            else if(row.length==3 && catalog.containsKey(row[1])) catalog.put(row[0],catalog.get(row[1]));
        }
    }

    public PackMapping(InputStream in, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed) throws Exception {
        this(in,preferred,choices,installed,new Labels());
    }

    public PackMapping(InputStream in, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed, Labels labels) throws Exception {
        Map<String,Map<String,String>> named=new HashMap<>();
        Set<String> staticIcons=new HashSet<>(preferred.values());
        // Only read the app's own APK, never external XML.
        NodeList nodes=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in)
                .getDocumentElement().getChildNodes();
        for(int i=0;i<nodes.getLength();i++) {
            if(!(nodes.item(i) instanceof Element)) continue;
            Element e=(Element)nodes.item(i);
            String component=e.getAttribute("component"), key=e.getAttribute("drawable");
            String p=component.isEmpty()?e.getAttribute("name"):pkg(component);
            String icon=preferred.getOrDefault(p+"/"+key,preferred.getOrDefault(key,key));
            switch(e.getTagName()){
                case "scale":
                    root.child(new BinaryXmlWriter.Element("scale").attr("factor",e.getAttribute("factor")));
                    continue;
                case "calendar":
                    calendars.put(component,e.getAttribute("prefix"));
                    calendarPackages.add(pkg(component));
                    continue;
                case "item": items.put(component,icon); break;
                case "package": packages.put(e.getAttribute("name"),icon); break;
                default: throw new IOException("图标包中的映射格式无法识别");
            }
            unique.merge(p,icon,PackMapping::agree);
            String name=labels.catalog.get(key);
            if(name!=null && !name.trim().isEmpty() && labels.apps.containsKey(p)) {
                // Never use a label to introduce another package's icon.
                Map<String,String> candidates=named.computeIfAbsent(p,k->new HashMap<>());
                candidates.merge(Labels.normalizeLabel(name),icon,PackMapping::agree);
                String[] alternates=labels.alternates.get(key);
                if(alternates!=null) for(String alias:alternates)
                    candidates.merge(Labels.normalizeLabel(alias),icon,PackMapping::agree);
            }
        }
        // Archive entries exist only when originals are enabled. They must never
        // create a package-wide alias or displace an existing style's exact match.
        for(Map.Entry<String,String> entry:new java.util.TreeMap<>(preferred).entrySet()) {
            String component=entry.getKey();
            if(component.startsWith("ComponentInfo{")) items.putIfAbsent(component,entry.getValue());
        }
        // Use an application label only when it cannot mask another launcher.
        Map<String,Integer> counts=new HashMap<>();
        for(String flat:installed) {
            if(labels.visible==null || labels.visible.contains(flat))
                counts.merge(pkg(normalize(flat)),1,Integer::sum);
        }
        Map<String,String> singleThemes=new HashMap<>();
        for(String flat:installed) {
            String component=normalize(flat), p=pkg(component);
            String icon=unique.get(p);
            boolean single=(labels.visible==null || labels.visible.contains(flat))
                    && counts.getOrDefault(p,0)==1;
            if(icon==null && single) {
                icon=items.getOrDefault(component,preferred.get(p+"/"));
                if(icon!=null) singleThemes.put(p,icon);
            }
            if("".equals(icon) && single && items.containsKey(component)) {
                // A single exact entry is more reliable than its localized label.
                singleThemes.put(p,items.get(component));
            } else if("".equals(icon) && named.containsKey(p)) {
                Map<String,String> candidates=named.get(p);
                icon=candidates.get(Labels.normalizeLabel(labels.entries.getOrDefault(flat,"")));
                if(icon==null && single) icon=candidates.get(Labels.normalizeLabel(labels.apps.get(p)));
                // Themes have one slot per package. Keep conflicts for multiple launchers.
                if(single && icon!=null && !icon.isEmpty())
                    singleThemes.put(p,items.getOrDefault(component,icon));
            }
            if(icon!=null && !icon.isEmpty() && !items.containsKey(component)) {
                items.put(component,icon);
                autoMatched.add(flat);
                if(calendarPackages.contains(p)) calendars.put(component,"calendar_d");
            }
        }
        // Dynamic date pages belong to the base style and override static icons on launchers.
        calendars.keySet().removeIf(component->staticIcons.contains(items.get(component)));
        unique.putAll(singleThemes);
        for(Map.Entry<String,String> custom:choices.entrySet()) {
            String component=normalize(custom.getKey());
            String shortName=component.replace("/"+pkg(component)+".","/.");
            if(!shortName.equals(component)) {
                items.remove(shortName);
                calendars.remove(shortName);
            }
            manual.merge(pkg(component),custom.getValue(),PackMapping::agree);
            items.put(component,custom.getValue());
            calendars.remove(component);
        }
        append("item","component","drawable",items);
        append("package","name","drawable",packages);
        append("calendar","component","prefix",calendars);
    }

    private static String agree(String a,String b) { return a.equals(b)?a:""; }

    /** A theme can hold one icon per package. A single explicit choice overrides defaults. */
    public Map<String,String> themeIcons(Set<String> visible, Set<String> conflicts) throws IOException {
        Map<String,String> result=new java.util.TreeMap<>(unique);
        result.putAll(manual);
        if(visible!=null) {
            Set<String> allowed=new HashSet<>();
            for(String entry:visible) allowed.add(pkg(normalize(entry)));
            result.keySet().retainAll(allowed);
        }
        result.entrySet().removeIf(e->{
            if(!e.getValue().isEmpty()) return false;
            conflicts.add(e.getKey());
            return true;
        });
        return result;
    }

    public Set<String> autoMatched() { return java.util.Collections.unmodifiableSet(autoMatched); }

    public String drawableFor(String flat) { return items.get("ComponentInfo{"+flat+"}"); }

    private void append(String tag,String first,String second,Map<String,String> records) {
        for(Map.Entry<String,String> e:records.entrySet())
            root.child(new BinaryXmlWriter.Element(tag).attr(first,e.getKey()).attr(second,e.getValue()));
    }

    public byte[] binaryXml() throws IOException { return BinaryXmlWriter.encode(root); }

    public byte[] textXml() {
        StringBuilder out=new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        for(BinaryXmlWriter.Element child:root.children) {
            out.append("    <").append(child.tag);
            for(BinaryXmlWriter.Attr a:child.attrs) {
                String value=a.value.replace("&","&amp;").replace("\"","&quot;")
                        .replace("<","&lt;").replace(">","&gt;");
                out.append(' ').append(a.name).append("=\"").append(value).append('"');
            }
            out.append(" />\n");
        }
        return out.append("</resources>\n").toString().getBytes(StandardCharsets.UTF_8);
    }
}
