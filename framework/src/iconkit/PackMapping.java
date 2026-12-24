package iconkit;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Merge a signed, bundled appfilter with this device's launcher entries. */
public final class PackMapping {
    private static final Pattern VALID_CLASS=Pattern.compile("[a-zA-Z0-9_$]+(\\.[a-zA-Z0-9_$]+)*");
    private final List<String> scales=new ArrayList<>();
    private final Map<String,String> items=new LinkedHashMap<>(), packages=new LinkedHashMap<>(),
            calendars=new LinkedHashMap<>();
    private final Map<String,String> unique=new HashMap<>();
    private final Map<String,String> manual=new HashMap<>();
    private final Set<String> autoMatched=new HashSet<>();
    private BinaryXmlWriter.Element cachedRoot;

    private static boolean invalidComponentChars(String component) {
        for(int i=0;i<component.length();i++) {
            char c=component.charAt(i);
            if(Character.isWhitespace(c) || Character.isISOControl(c)
                    || c=='{' || c=='}' || c=='<' || c=='>') return true;
        }
        return false;
    }

    private static String normalize(String component) throws IOException {
        if(component==null) throw new IOException("自选应用入口无效，请重新选择");
        if(component.startsWith("ComponentInfo{") && component.endsWith("}"))
            component=component.substring(14,component.length()-1);
        int separator=component.indexOf('/');
        if(separator<=0 || separator==component.length()-1 || separator!=component.lastIndexOf('/')
                || component.length()>2048 || invalidComponentChars(component))
            throw new IOException("自选应用入口无效，请重新选择");
        String pkg=component.substring(0,separator), cls=component.substring(separator+1);
        return "ComponentInfo{"+pkg+"/"+(cls.startsWith(".")?pkg:"")+cls+"}";
    }

    private static String normalizeOrNull(String component) {
        try { return normalize(component); }
        catch(IOException ignored) { return null; }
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
                addAlternateRow(line.split("\t",-1));
            }
        }

        public void addAlternateRow(String[] fields) throws IOException {
            if(fields==null || fields.length!=2 || !catalog.containsKey(fields[0]))
                throw new IOException("系统入口名称表无效，请重新安装图标包");
            List<String> valid=new ArrayList<>();
            for(String alias:fields[1].split("[|]")) {
                String normalized=normalizeLabel(alias);
                if(!normalized.isEmpty()) valid.add(normalized);
            }
            if(!valid.isEmpty()) alternates.put(fields[0],valid.toArray(new String[0]));
        }

        private static String normalizeLabel(String value) {
            return value==null?"":value.trim().toLowerCase(Locale.ROOT);
        }

        public void readRow(String[] row) {
            if(row.length==5) catalog.put(row[0],row[1]);
            else if(row.length==3 && catalog.containsKey(row[1])) catalog.put(row[0],catalog.get(row[1]));
        }
    }

    /** Immutable pre-parsed appfilter.xml rules reusable across multiple preferred-icon views. */
    public static final class RawAppFilter {
        final List<String> scales;
        final Map<String,String> items;
        final Map<String,String> packages;
        final Map<String,String> calendars;
        final Map<String,String> calendarPackages;

        RawAppFilter(List<String> scales, Map<String,String> items, Map<String,String> packages,
                     Map<String,String> calendars, Map<String,String> calendarPackages) {
            this.scales=Collections.unmodifiableList(scales);
            this.items=Collections.unmodifiableMap(items);
            this.packages=Collections.unmodifiableMap(packages);
            this.calendars=Collections.unmodifiableMap(calendars);
            this.calendarPackages=Collections.unmodifiableMap(calendarPackages);
        }
    }

    /** Stream-parse appfilter.xml once without DOM allocation or external entity resolution. */
    public static RawAppFilter parse(InputStream in) throws Exception {
        List<String> scales=new ArrayList<>();
        Map<String,String> items=new LinkedHashMap<>();
        Map<String,String> packages=new LinkedHashMap<>();
        Map<String,String> calendars=new LinkedHashMap<>();
        Map<String,String> calendarPackages=new HashMap<>();

        SAXParserFactory factory=SAXParserFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setValidating(false);
        factory.newSAXParser().parse(in,new DefaultHandler() {
            private int depth;
            @Override public InputSource resolveEntity(String publicId,String systemId) {
                return new InputSource(new StringReader(""));
            }
            @Override public void startElement(String uri,String localName,String qName,Attributes attrs)
                    throws SAXException {
                depth++;
                if(depth==1) {
                    if(!"resources".equals(qName))
                        throw new SAXException(new IOException("图标包中的映射格式无法识别"));
                    return;
                }
                if(depth!=2) return;
                try {
                    String rawComponent=attrs.getValue("component");
                    String key=attrs.getValue("drawable");
                    if(key==null) key="";
                    switch(qName) {
                        case "scale": {
                            String factor=attrs.getValue("factor");
                            if(factor!=null) scales.add(factor);
                            return;
                        }
                        case "calendar": {
                            String component=normalize(rawComponent);
                            String prefix=attrs.getValue("prefix");
                            if(prefix==null) prefix="";
                            calendars.put(component,prefix);
                            String p=pkg(component);
                            if(!prefix.isEmpty()) calendarPackages.merge(p,prefix,PackMapping::agree);
                            return;
                        }
                        case "item": {
                            String component=normalize(rawComponent);
                            items.put(component,key);
                            return;
                        }
                        case "package": {
                            String name=attrs.getValue("name");
                            if(name==null || name.isEmpty())
                                throw new IOException("图标包中的映射格式无法识别");
                            packages.put(name,key);
                            return;
                        }
                        default:
                            throw new IOException("图标包中的映射格式无法识别");
                    }
                } catch(IOException ex) {
                    throw new SAXException(ex);
                }
            }
            @Override public void endElement(String uri,String localName,String qName) {
                depth--;
            }
        });
        return new RawAppFilter(scales,items,packages,calendars,calendarPackages);
    }

    public PackMapping(InputStream in, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed) throws Exception {
        this(parse(in),preferred,choices,installed,new Labels());
    }

    public PackMapping(InputStream in, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed, Labels labels) throws Exception {
        this(parse(in),preferred,choices,installed,labels);
    }

    public PackMapping(RawAppFilter raw, Map<String,String> preferred, Map<String,String> choices,
                Set<String> installed, Labels labels) throws Exception {
        this.scales.addAll(raw.scales);
        this.calendars.putAll(raw.calendars);
        Map<String,String> itemKeys=new LinkedHashMap<>(raw.items.size()*2+1);
        Map<String,String> packageKeys=new LinkedHashMap<>(raw.packages.size()*2+1);
        Map<String,String> calendarPackages=raw.calendarPackages;
        Set<String> overriddenItems=new HashSet<>(), overriddenPackages=new HashSet<>();
        Set<String> overriddenPkgIcon=new HashSet<>();

        for(Map.Entry<String,String> e:raw.items.entrySet()) {
            String component=e.getKey(), key=e.getValue();
            String p=pkg(component);
            String icon=preferred.getOrDefault(p+"/"+key,preferred.getOrDefault(key,key));
            items.put(component,icon);
            itemKeys.put(component,key);
            if(!icon.equals(key)) {
                overriddenItems.add(component);
                overriddenPkgIcon.add(p+"\0"+icon);
            }
        }
        for(Map.Entry<String,String> e:raw.packages.entrySet()) {
            String name=e.getKey(), key=e.getValue();
            String icon=preferred.getOrDefault(name+"/"+key,preferred.getOrDefault(key,key));
            packages.put(name,icon);
            packageKeys.put(name,key);
            if(!icon.equals(key)) {
                overriddenPackages.add(name);
                overriddenPkgIcon.add(name+"\0"+icon);
            }
        }

        // Pre-normalize installed components once and collect their package names.
        Map<String,String> normalizedInstalled=new LinkedHashMap<>(installed.size()*2+1);
        Set<String> installedPackages=new HashSet<>();
        Map<String,Integer> counts=new HashMap<>();
        for(String flat:installed) {
            String component=normalizeOrNull(flat);
            if(component==null) continue;
            String p=pkg(component);
            normalizedInstalled.put(flat,component);
            installedPackages.add(p);
            if(labels.visible==null || labels.visible.contains(flat))
                counts.merge(p,1,Integer::sum);
        }

        // Compute unique icons and localized name candidates after deduplication.
        Map<String,Map<String,String>> named=new HashMap<>();
        for(Map.Entry<String,String> entry:items.entrySet()) {
            String component=entry.getKey(), icon=entry.getValue(), p=pkg(component);
            unique.merge(p,icon,PackMapping::agree);
            addNamed(named,labels,installedPackages,p,itemKeys.get(component),icon);
        }
        for(Map.Entry<String,String> entry:packages.entrySet()) {
            String p=entry.getKey(), icon=entry.getValue();
            unique.merge(p,icon,PackMapping::agree);
            addNamed(named,labels,installedPackages,p,packageKeys.get(p),icon);
        }

        // Archive entries exist only when originals are enabled. They must never
        // create a package-wide alias or displace an existing style's exact match.
        List<String> archiveComponents=new ArrayList<>();
        for(String key:preferred.keySet()) {
            if(key.startsWith("ComponentInfo{")) archiveComponents.add(key);
        }
        Collections.sort(archiveComponents);
        for(String rawComponent:archiveComponents) {
            String component=normalize(rawComponent);
            String value=preferred.get(rawComponent);
            if(items.putIfAbsent(component,value)==null) {
                overriddenItems.add(component);
                overriddenPkgIcon.add(pkg(component)+"\0"+value);
            }
        }

        // Use an application label only when it cannot mask another launcher.
        Map<String,String> singleThemes=new HashMap<>();
        for(Map.Entry<String,String> entry:normalizedInstalled.entrySet()) {
            String flat=entry.getKey(), component=entry.getValue(), p=pkg(component);
            String icon=unique.get(p);
            boolean single=(labels.visible==null || labels.visible.contains(flat))
                    && counts.getOrDefault(p,0)==1;
            boolean fromPackageFallback=false;
            if(icon==null && single) {
                icon=items.get(component);
                if(icon==null) {
                    icon=preferred.get(p+"/");
                    fromPackageFallback=icon!=null;
                }
                if(icon!=null) singleThemes.put(p,icon);
            }
            if("".equals(icon) && single && items.containsKey(component)) {
                // A single exact entry is more reliable than its localized label.
                singleThemes.put(p,items.get(component));
            } else if("".equals(icon) && named.containsKey(p)) {
                Map<String,String> candidates=named.get(p);
                String entryLabel=Labels.normalizeLabel(labels.entries.getOrDefault(flat,""));
                icon=entryLabel.isEmpty()?null:candidates.get(entryLabel);
                if(icon==null && single) {
                    String appLabel=Labels.normalizeLabel(labels.apps.get(p));
                    if(!appLabel.isEmpty()) icon=candidates.get(appLabel);
                }
                // Themes have one slot per package. Keep conflicts for multiple launchers.
                if(single && icon!=null && !icon.isEmpty())
                    singleThemes.put(p,items.getOrDefault(component,icon));
            }
            if(icon!=null && !icon.isEmpty() && !items.containsKey(component)) {
                items.put(component,icon);
                autoMatched.add(flat);
                if(fromPackageFallback || overriddenPkgIcon.contains(p+"\0"+icon))
                    overriddenItems.add(component);
                String prefix=calendarPackages.get(p);
                if(prefix!=null && !prefix.isEmpty()) calendars.put(component,prefix);
            }
        }
        // Dynamic date pages belong to the base style and override static icons on launchers.
        calendars.keySet().removeIf(component->
                overriddenItems.contains(component) || overriddenPackages.contains(pkg(component)));
        unique.putAll(singleThemes);
        for(Map.Entry<String,String> custom:choices.entrySet()) {
            String component=normalize(custom.getKey());
            manual.merge(pkg(component),custom.getValue(),PackMapping::agree);
            items.put(component,custom.getValue());
            calendars.remove(component);
        }
    }

    private static void addNamed(Map<String,Map<String,String>> named,Labels labels,
            Set<String> installedPackages,String p,String key,String icon) {
        String name=labels.catalog.get(key);
        if(name==null || !(labels.apps.containsKey(p) || installedPackages.contains(p))) return;
        String normalized=Labels.normalizeLabel(name);
        if(normalized.isEmpty()) return;
        // Never use a label to introduce another package's icon.
        Map<String,String> candidates=named.computeIfAbsent(p,k->new HashMap<>());
        candidates.merge(normalized,icon,PackMapping::agree);
        String[] alternates=labels.alternates.get(key);
        if(alternates!=null) for(String alias:alternates)
            candidates.merge(alias,icon,PackMapping::agree);
    }

    private static String agree(String a,String b) { return a.equals(b)?a:""; }

    /** A theme can hold one icon per package. A single explicit choice overrides defaults. */
    public Map<String,String> themeIcons(Set<String> visible, Set<String> conflicts) throws IOException {
        return themeEntries(visible,false,conflicts);
    }

    /**
     * Resolve theme icon entries. When allowActivityNames is true (HWT/HNT/ITZ),
     * multi-icon packages are rescued using full Activity class names instead of
     * being dropped completely, with a non-dialer package-level fallback when present.
     */
    public Map<String,String> themeEntries(Set<String> visible, boolean allowActivityNames,
                                           Set<String> conflicts) throws IOException {
        Map<String,String> pkgMap=new java.util.TreeMap<>(unique);
        for(Map.Entry<String,String> e:manual.entrySet()) {
            String p=e.getKey();
            // For activity-aware theme formats, keep the multi-launcher sentinel ("") so
            // sibling activities in the same package still get rescued; manual.get(p) serves as package fallback.
            if(allowActivityNames && "".equals(unique.get(p))) continue;
            pkgMap.put(p,e.getValue());
        }
        Set<String> normalizedVisible=null;
        if(visible!=null) {
            Set<String> allowed=new HashSet<>();
            normalizedVisible=new HashSet<>();
            for(String entry:visible) {
                String comp=normalize(entry);
                allowed.add(pkg(comp));
                normalizedVisible.add(comp);
            }
            pkgMap.keySet().retainAll(allowed);
        }
        Set<String> multiPkgs=new java.util.TreeSet<>();
        pkgMap.entrySet().removeIf(e->{
            if(!e.getValue().isEmpty()) return false;
            multiPkgs.add(e.getKey());
            return true;
        });
        if(!allowActivityNames) {
            conflicts.addAll(multiPkgs);
            return pkgMap;
        }
        Map<String,String> result=new java.util.TreeMap<>(pkgMap);
        Map<String,List<Map.Entry<String,String>>> byPkg=new HashMap<>();
        for(Map.Entry<String,String> entry:items.entrySet()) {
            String comp=entry.getKey();
            if(!comp.startsWith("ComponentInfo{") || !comp.endsWith("}")) continue;
            String p=pkg(comp);
            if(!multiPkgs.contains(p)) continue;
            if(normalizedVisible!=null && !normalizedVisible.contains(comp)) continue;
            byPkg.computeIfAbsent(p,k->new ArrayList<>()).add(entry);
        }
        for(String p:multiPkgs) {
            List<Map.Entry<String,String>> list=byPkg.get(p);
            if(list==null || list.isEmpty()) {
                conflicts.add(p);
                continue;
            }
            int added=0;
            boolean preferDialer=isDialerPackage(p);
            String fallback=null;
            for(Map.Entry<String,String> entry:list) {
                String icon=entry.getValue();
                if(icon==null || icon.isEmpty()) continue;
                String comp=entry.getKey();
                int slash=comp.indexOf('/');
                String fullCls=comp.substring(slash+1,comp.length()-1);
                if(!VALID_CLASS.matcher(fullCls).matches() || fullCls.equals(p)) continue;
                if(!result.containsKey(fullCls)) {
                    result.put(fullCls,icon);
                    added++;
                }
                if(fallback==null && (preferDialer?isDialerActivity(fullCls):!isDialerActivity(fullCls)))
                    fallback=icon;
            }
            String manualIcon=manual.get(p);
            String pkgFallback=(manualIcon!=null && !manualIcon.isEmpty())?manualIcon:fallback;
            if(pkgFallback!=null && !result.containsKey(p)) {
                result.put(p,pkgFallback);
                added++;
            }
            if(added==0) {
                conflicts.add(p);
            }
        }
        return result;
    }

    private static boolean isDialerPackage(String pkg) {
        return pkg.equals("com.android.dialer") || pkg.endsWith(".dialer") || pkg.endsWith(".phone");
    }

    private static boolean isDialerActivity(String fullCls) {
        int dot=fullCls.lastIndexOf('.');
        String simple=(dot>=0?fullCls.substring(dot+1):fullCls).toLowerCase(Locale.ROOT);
        return simple.contains("dial") || simple.contains("phone")
                || simple.contains("call") || simple.contains("twelvekey");
    }

    public Set<String> autoMatched() { return Collections.unmodifiableSet(autoMatched); }

    /** Keep only mappings relevant to installed launcher components and explicit user choices. */
    public void filterToInstalled(Set<String> installed, Set<String> explicitChoices) throws IOException {
        Set<String> keepComponents=new HashSet<>();
        Set<String> keepPackages=new HashSet<>();
        if(installed!=null) {
            for(String flat:installed) {
                if(flat==null || flat.isEmpty()) continue;
                String comp=normalizeOrNull(flat);
                if(comp==null) continue;
                keepComponents.add(comp);
                keepPackages.add(pkg(comp));
            }
        }
        if(explicitChoices!=null) {
            for(String flat:explicitChoices) {
                if(flat==null || flat.isEmpty()) continue;
                String comp=normalize(flat);
                keepComponents.add(comp);
                keepPackages.add(pkg(comp));
            }
        }
        items.keySet().retainAll(keepComponents);
        calendars.keySet().retainAll(keepComponents);
        packages.keySet().retainAll(keepPackages);
        cachedRoot=null;
    }

    /** Return all drawable names referenced by active items, packages, calendars, and toast_self. */
    public Set<String> usedDrawables() {
        Set<String> used=new java.util.LinkedHashSet<>();
        for(String v:items.values()) if(v!=null && !v.isEmpty()) used.add(v);
        for(String v:packages.values()) if(v!=null && !v.isEmpty()) used.add(v);
        for(String prefix:calendars.values()) {
            if(prefix==null || prefix.isEmpty()) continue;
            for(int d=1;d<=31;d++) used.add(prefix+d);
        }
        used.add("toast_self");
        return used;
    }

    public String drawableFor(String flat) {
        String component=normalizeOrNull(flat);
        return component==null?null:items.get(component);
    }

    private static void append(BinaryXmlWriter.Element target,String tag,String first,String second,
            Map<String,String> records) {
        for(Map.Entry<String,String> e:records.entrySet())
            target.child(new BinaryXmlWriter.Element(tag).attr(first,e.getKey()).attr(second,e.getValue()));
    }

    private BinaryXmlWriter.Element root() {
        if(cachedRoot!=null) return cachedRoot;
        BinaryXmlWriter.Element built=new BinaryXmlWriter.Element("resources");
        for(String factor:scales)
            built.child(new BinaryXmlWriter.Element("scale").attr("factor",factor));
        append(built,"item","component","drawable",items);
        append(built,"package","name","drawable",packages);
        append(built,"calendar","component","prefix",calendars);
        cachedRoot=built;
        return built;
    }

    public byte[] binaryXml() throws IOException { return BinaryXmlWriter.encode(root()); }

    /** Encode a filtered drawable.xml resource table for device-only custom APKs. */
    public static byte[] drawableBinaryXml(Iterable<String> names) throws IOException {
        BinaryXmlWriter.Element built=new BinaryXmlWriter.Element("resources");
        for(String name:names)
            built.child(new BinaryXmlWriter.Element("item").attr("drawable",name));
        return BinaryXmlWriter.encode(built);
    }

    public static byte[] drawableTextXml(Iterable<String> names) {
        StringBuilder out=new StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        for(String name:names)
            out.append("    <item drawable=\"").append(escapeXml(name)).append("\" />\n");
        return out.append("</resources>\n").toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String escapeXml(String raw) {
        StringBuilder sb=new StringBuilder(raw.length());
        for(int i=0;i<raw.length();i++) {
            char c=raw.charAt(i);
            if(c<0x20 && c!='\t' && c!='\n' && c!='\r') continue;
            switch(c) {
                case '&': sb.append("&amp;"); break;
                case '"': sb.append("&quot;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }

    public byte[] textXml() {
        BinaryXmlWriter.Element r=root();
        StringBuilder out=new StringBuilder(r.children.size()*110+64);
        out.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n");
        for(BinaryXmlWriter.Element child:r.children) {
            out.append("    <").append(child.tag);
            for(BinaryXmlWriter.Attr a:child.attrs) {
                out.append(' ').append(a.name).append("=\"").append(escapeXml(a.value)).append('"');
            }
            out.append(" />\n");
        }
        return out.append("</resources>\n").toString().getBytes(StandardCharsets.UTF_8);
    }
}
