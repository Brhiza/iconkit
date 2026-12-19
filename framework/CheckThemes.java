import iconkit.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.*;
import javax.xml.parsers.DocumentBuilderFactory;

/** JVM regression tests, no Android SDK or artwork required. */
class CheckThemes {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static int u16(byte[] b, int off) { return (b[off] & 255) | ((b[off + 1] & 255) << 8); }
    static int u32(byte[] b, int off) {
        return (b[off] & 255) | ((b[off + 1] & 255) << 8)
                | ((b[off + 2] & 255) << 16) | ((b[off + 3] & 255) << 24);
    }

    static void checkHntCentralDirectory(byte[] data) throws IOException {
        int eocd = -1;
        for (int i = data.length - 22; i >= Math.max(0, data.length - 65558); i--) {
            if (u32(data, i) == 0x06054b50) {
                int comment = u16(data, i + 20);
                if (i + 22 + comment == data.length) { eocd = i; break; }
            }
        }
        check(eocd >= 0, "HNT 缺少有效 EOCD");
        int cdOffset = u32(data, eocd + 16);
        int cdCount = u16(data, eocd + 10);
        int p = cdOffset;
        for (int i = 0; i < cdCount; i++) {
            check(u32(data, p) == 0x02014b50, "HNT CD 签名异常");
            int madeBy = u16(data, p + 4);
            check((madeBy >> 8) == 0, "HNT 必须使用 FAT 源系统标识");
            int nameLen = u16(data, p + 28);
            int extraLen = u16(data, p + 30);
            int commentLen = u16(data, p + 32);
            String name = new String(data, p + 46, nameLen, StandardCharsets.UTF_8);
            int extAttr = u32(data, p + 38);
            int expected = name.endsWith("/") ? 16 : 32;
            check(extAttr == expected, "HNT DOS 属性异常: " + name + " -> " + extAttr);
            if (name.equals("preview/")) {
                check(u16(data, p + 10) == 0 && u32(data, p + 20) == 0 && u32(data, p + 24) == 0,
                        "preview/ 目录条目应为 STORED 且大小为 0");
            }
            p += 46 + nameLen + extraLen + commentLen;
        }
        check(p == eocd, "HNT CD 结束偏移不一致");
    }

    static Map<String,byte[]> entries(byte[] data) throws Exception {
        Map<String,byte[]> result=new HashMap<>();
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(data))) {
            ZipEntry file;
            while((file=zip.getNextEntry())!=null) {
                byte[] bytes=zip.readAllBytes();
                check(result.put(file.getName(),bytes)==null, "重复条目 "+file.getName());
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
        check(rules.themeIcons(null,conflicts).equals(Map.of("a.b","official","m.n","local")), "主题映射不符");
        check(conflicts.equals(Set.of("c.d")), "冲突集合不符");
        check(rules.themeIcons(Set.of("m.n/.New"),new HashSet<>()).equals(Map.of("m.n","local")), "可见过滤不符");
        PackMapping manual=new PackMapping(new ByteArrayInputStream(filter),Map.of("first","official"),
                Map.of("a.b/.A","override","c.d/.One","x","c.d/.Two","y"),Set.of());
        check(manual.themeIcons(null,new HashSet<>()).equals(Map.of("a.b","override")), "手选覆盖不符");

        AtomicInteger vivoFullCalls = new AtomicInteger();
        ThemeArchive.Renderer renderer=new ThemeArchive.Renderer() {
            public void icon(String key,OutputStream out) throws IOException {out.write(42);}
            public void preview(int i,int c,int r,int w,int h,boolean png,OutputStream out) throws IOException {
                if (w == 1080 && h == 2376 && png) vivoFullCalls.incrementAndGet();
                out.write(24);
            }
        };
        check(ThemeArchive.Format.ITZ.canvas()==320 && ThemeArchive.Format.ITZ.inset()==34, "ITZ 尺寸不符");
        check(ThemeArchive.Format.ITZ_COMPAT.canvas()==192 && ThemeArchive.Format.ITZ_COMPAT.inset()==0, "ITZ_COMPAT 尺寸不符");
        for(ThemeArchive.Format f:ThemeArchive.Format.values()) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            ThemeArchive.write(bytes,f,"A & B \"Q\"","C < D's","1.0.0",Map.of("a.b","first"),renderer);
            byte[] raw = bytes.toByteArray();
            if (f == ThemeArchive.Format.HNT) checkHntCentralDirectory(raw);
            Map<String,byte[]> outer=entries(raw);
            if (f == ThemeArchive.Format.HNT) checkHntCentralDirectory(outer.get("icons"));
            Map<String,byte[]> images=outer.containsKey("icons")?entries(outer.get("icons")):outer;
            if(f.vivo()) {
                check(!new String(outer.get("description.xml"),StandardCharsets.UTF_8).contains("sysromver"), "ITZ 不应包含 sysromver");
                check(outer.containsKey("thumbnail.png") && outer.containsKey("preview/preview_launcher_1.png") && outer.containsKey("thumb/thumb_0.png"), "ITZ 预览缺失");
                check(Arrays.equals(outer.get("preview/preview_launcher_1.png"), outer.get("thumb/thumb_0.png")), "ITZ 双预览应一致");
            }
            if(f==ThemeArchive.Format.COLOR)
                check(new String(images.get("allApps.xml"),StandardCharsets.UTF_8).contains("package=\"a.b\""), "ColorOS 索引缺失");
            check(images.values().stream().anyMatch(b->Arrays.equals(b,new byte[]{42})), "图标内容缺失");
            check(f==ThemeArchive.Format.ZIP || outer.containsKey(f==ThemeArchive.Format.COLOR?"themeInfo.xml":"description.xml"), "元数据缺失");
            try {
                ThemeArchive.write(bytes,f,"Test","Test","1",Map.of("../bad","first"),renderer);
                throw new AssertionError("Invalid package accepted");
            } catch(IOException expected) { check(expected.getMessage().contains("包名"), "异常信息不符"); }
        }
        check(vivoFullCalls.get() == 2, "ITZ 和 ITZ_COMPAT 各自应仅渲染 1 次 1080x2376 预览，实际 " + vivoFullCalls.get());

        // Renderer failure inside HNT must propagate original exception, not be masked by ThemeZip.
        try {
            ThemeArchive.write(new ByteArrayOutputStream(), ThemeArchive.Format.HNT, "T", "A", "1",
                    Map.of("a.b", "first"), new ThemeArchive.Renderer() {
                        public void icon(String key, OutputStream out) throws IOException {
                            out.write(1);
                            throw new IOException("boom");
                        }
                        public void preview(int i, int c, int r, int w, int h, boolean png, OutputStream out) {}
                    });
            throw new AssertionError("应抛出 boom");
        } catch (IOException expected) {
            check("boom".equals(expected.getMessage()), "ThemeZip 掩盖了原始异常: " + expected.getMessage());
        }
        System.out.println("主题映射、目录、XML 与路径校验通过");
    }
}
