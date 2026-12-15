import iconkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

/** JVM regression tests, no Android SDK or artwork required. */
class CheckThemes {
    static Map<String,byte[]> entries(byte[] data) throws Exception {
        Map<String,byte[]> result=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry file;
            while((file=zip.getNextEntry())!=null) {
                byte[] bytes=zip.readAllBytes();
                assert result.put(file.getName(),bytes)==null;
                if(file.getName().endsWith(".xml"))
                    DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
            }
        }
        return result;
    }
    public static void main(String[] args) throws Exception {
        String xml="<resources><package name='a.b' drawable='first'/>"
                +"<item component='ComponentInfo{c.d/c.d.One}' drawable='one'/>"
                +"<item component='ComponentInfo{c.d/c.d.Two}' drawable='two'/></resources>";
        byte[] filter=xml.getBytes(StandardCharsets.UTF_8);
        Set<String> conflicts=new TreeSet<>();
        PackMapping rules=new PackMapping(new ByteArrayInputStream(filter),Map.of("first","official"),
                Map.of("m.n/.New","local"),Set.of());
        assert rules.themeIcons(null,conflicts).equals(Map.of("a.b","official","m.n","local"));
        assert conflicts.equals(Set.of("c.d"));
        assert rules.themeIcons(Set.of("m.n/.New"),new HashSet<>()).equals(Map.of("m.n","local"));
        PackMapping manual=new PackMapping(new ByteArrayInputStream(filter),Map.of("first","official"),
                Map.of("a.b/.A","override","c.d/.One","x","c.d/.Two","y"),Set.of());
        assert manual.themeIcons(null,new HashSet<>()).equals(Map.of("a.b","override"));
        ThemeArchive.Renderer renderer=new ThemeArchive.Renderer() {
            public void icon(String key,OutputStream out) throws IOException {out.write(42);}
            public void preview(int i,int c,int r,int w,int h,boolean png,OutputStream out) throws IOException {out.write(24);}
        };
        assert ThemeArchive.Format.ITZ.canvas()==320 && ThemeArchive.Format.ITZ.inset()==34;
        assert ThemeArchive.Format.ITZ_COMPAT.canvas()==192 && ThemeArchive.Format.ITZ_COMPAT.inset()==0;
        for(ThemeArchive.Format f:ThemeArchive.Format.values()) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            ThemeArchive.write(bytes,f,"A & B","C < D","1.0.0",Map.of("a.b","first"),renderer);
            Map<String,byte[]> outer=entries(bytes.toByteArray());
            Map<String,byte[]> images=outer.containsKey("icons")?entries(outer.get("icons")):outer;
            if(f.vivo()) {
                assert !new String(outer.get("description.xml"),StandardCharsets.UTF_8).contains("sysromver");
                assert outer.containsKey("thumbnail.png") && outer.containsKey("preview/preview_launcher_1.png") && outer.containsKey("thumb/thumb_0.png");
            }
            if(f==ThemeArchive.Format.COLOR)
                assert new String(images.get("allApps.xml"),StandardCharsets.UTF_8).contains("package=\"a.b\"");
            assert images.values().stream().anyMatch(b->Arrays.equals(b,new byte[]{42}));
            assert f==ThemeArchive.Format.ZIP || outer.containsKey(f==ThemeArchive.Format.COLOR?"themeInfo.xml":"description.xml");
            try {
                ThemeArchive.write(bytes,f,"Test","Test","1",Map.of("../bad","first"),renderer);
                throw new AssertionError("Invalid package accepted");
            } catch(IOException expected) { assert expected.getMessage().contains("包名"); }
        }
        System.out.println("主题映射、目录、XML 与路径校验通过");
    }
}
