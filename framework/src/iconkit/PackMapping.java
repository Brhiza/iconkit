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

    public PackMapping(InputStream in, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed) throws Exception {
        // Only read the app's own APK, never external XML.
        NodeList nodes=DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(in)
                .getDocumentElement().getChildNodes();
        for(int i=0;i<nodes.getLength();i++) {
            if(!(nodes.item(i) instanceof Element)) continue;
            Element e=(Element)nodes.item(i);
            String component=e.getAttribute("component"), key=e.getAttribute("drawable");
            String icon=preferred.getOrDefault(key,key);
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
            String p=component.isEmpty()?e.getAttribute("name"):pkg(component);
            unique.merge(p,icon,PackMapping::agree);
        }
        // Expand package-only records and known single-icon aliases. Never guess between
        // multiple entries such as Phone and Contacts sharing the same package.
        for(String flat:installed) {
            String component=normalize(flat), p=pkg(component);
            String icon=unique.get(p);
            if(icon!=null && !icon.isEmpty() && !items.containsKey(component)) {
                items.put(component,icon);
                autoMatched.add(flat);
                if(calendarPackages.contains(p)) calendars.put(component,"calendar_d");
            }
        }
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
