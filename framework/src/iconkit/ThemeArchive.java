package iconkit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;

/** Streaming static icon packages. No wallpaper, system overlays or device identifiers. */
public final class ThemeArchive {
    private static final Pattern VALID_PACKAGE = Pattern.compile("[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)*");

    public enum Format {
        ITZ("itz","icons/"), ITZ_COMPAT("itz","icons/"), MTZ("mtz","res/drawable-xxhdpi/"),
        HWT("hwt",""), HNT("hnt",""), COLOR("theme","res/drawable-xxhdpi/"), ZIP("zip","");
        public final String suffix;
        final String prefix;
        Format(String suffix,String prefix) { this.suffix=suffix; this.prefix=prefix; }
        public boolean vivo() { return this==ITZ || this==ITZ_COMPAT; }
        public int canvas() { return this==ITZ?320:192; }
        public int inset() { return this==ITZ?34:this==HNT?10:0; }
        boolean nested() { return !vivo() && this!=ZIP; }
    }
    public interface Renderer {
        void icon(String key,OutputStream out) throws IOException;
        void preview(int offset,int cols,int rows,int w,int h,boolean png,OutputStream out) throws IOException;
    }

    private static String xml(String s) {
        StringBuilder out=new StringBuilder(s.length());
        for(int i=0;i<s.length();i++) {
            char c=s.charAt(i);
            if(c<0x20 && c!='\t' && c!='\n' && c!='\r') continue;
            switch(c) {
                case '&': out.append("&amp;"); break;
                case '<': out.append("&lt;"); break;
                case '>': out.append("&gt;"); break;
                case '"': out.append("&quot;"); break;
                case '\'': out.append("&apos;"); break;
                default: out.append(c);
            }
        }
        return out.toString();
    }
    private static String metadata(Format f,String name,String author,String version) {
        String title=xml(name), by=xml(author), v=xml(version);
        String time=Long.toString(System.currentTimeMillis());
        String header="<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n";
        switch(f) {
            case ITZ_COMPAT:
            case ITZ:
                return header+"<theme><id>"+time+"</id><version>"+v+"</version>"
                    +"<titles><title locale=\"zh_CN\">"+title+"</title></titles>"
                    +"<authors><author locale=\"zh_CN\">"+by+"</author></authors>"
                    +"<designers><designer locale=\"zh_CN\">"+by+"</designer></designers>"
                    +"<descriptions><description locale=\"zh_CN\">"+title+"</description></descriptions>"
                    +"<time>"+time+"</time></theme>";
            case MTZ:
                return header+"<MIUI-Theme><version>"+v+"</version><uiVersion>12</uiVersion><author>"+by
                    +"</author><designer>"+by+"</designer><title>"+title+"</title><description>"+title+"</description></MIUI-Theme>";
            case HWT:
                return header+"<HwTheme><title>Custom Icons</title><title-cn>"+title+"</title-cn><author>"+by
                    +"</author><designer>"+by+"</designer><screen>WQHD</screen><version>"+v
                    +"</version><font>Default</font><font-cn>默认</font-cn><briefinfo>"+title+"</briefinfo></HwTheme>";
            case HNT:
                return header+"<HnTheme><title>"+title+"</title><designer>"+by+"</designer><version>"+v
                    +"</version><briefInfo>"+title+"</briefInfo><extra>{\"extraContentFlag\":\"5\"}</extra></HnTheme>";
            case COLOR:
                return header+"<OplusSmartPhoneThemeInfo><Author>"+by+"</Author><Summary>"+title
                    +"</Summary><Description>"+title+"</Description><UUID>"+UUID.randomUUID()
                    +"</UUID><VersionName>"+v+"</VersionName><VersionCode>1</VersionCode>"
                    +"<LastModifyTime>"+time+"</LastModifyTime><IsGlobalTheme>0</IsGlobalTheme>"
                    +"<package name=\"icons\"/></OplusSmartPhoneThemeInfo>";
            default: throw new IllegalArgumentException();
        }
    }

    private static void text(ZipOutputStream z,String path,String value) throws IOException {
        z.putNextEntry(new ZipEntry(path));
        z.write(value.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    private static void dir(ZipOutputStream z,String path) throws IOException {
        ZipEntry entry=new ZipEntry(path);
        entry.setMethod(ZipEntry.STORED);
        entry.setSize(0);
        entry.setCompressedSize(0);
        entry.setCrc(0);
        z.putNextEntry(entry);
        z.closeEntry();
    }

    private static void images(ZipOutputStream z,Format format,Map<String,String> icons,Renderer renderer) throws IOException {
        StringBuilder index=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<iconinfo>\n");
        int n=0;
        for(Map.Entry<String,String> entry:icons.entrySet()) {
            String pkg=entry.getKey();
            if(!VALID_PACKAGE.matcher(pkg).matches()) throw new IOException("无法使用此包名导出主题");
            String file=pkg+".png";
            if(format==Format.COLOR) {
                file="icon_"+(++n)+".png";
                index.append("<icon name=\"").append(file).append("\" package=\"").append(pkg).append("\"/>\n");
            }
            z.putNextEntry(new ZipEntry(format.prefix+file));
            renderer.icon(entry.getValue(),z);
            z.closeEntry();
        }
        if(format==Format.COLOR) text(z,"allApps.xml",index.append("</iconinfo>").toString());
    }

    private static void preview(ZipOutputStream z,Renderer r,String name,int offset,int cols,int rows,int w,int h) throws IOException {
        z.putNextEntry(new ZipEntry("preview/"+name+".jpg"));
        r.preview(offset,cols,rows,w,h,false,z);
        z.closeEntry();
    }

    public static void write(OutputStream destination,Format format,String name,String author,String version,
                             Map<String,String> icons,Renderer renderer) throws IOException {
        if(icons.isEmpty()) throw new IOException("没有可导出的图标，请手选图标或切换到完整图库");
        try(ZipOutputStream outer=ThemeZip.open(new BufferedOutputStream(destination,131072),format)) {
            if(format!=Format.ZIP)
                text(outer,format==Format.COLOR?"themeInfo.xml":"description.xml",metadata(format,name,author,version));
            if(format.nested()) {
                outer.putNextEntry(new ZipEntry("icons"));
                // The inner ZIP must finish without closing its parent.
                try(ZipOutputStream inner=ThemeZip.open(new BufferedOutputStream(outer,65536) {
                    @Override public void close() throws IOException { flush(); }
                },format)) {
                    images(inner,format,icons,renderer);
                    inner.finish();
                }
                outer.closeEntry();
            } else images(outer,format,icons,renderer);
            if(format.vivo()) {
                ByteArrayOutputStream full=new ByteArrayOutputStream(262144);
                renderer.preview(0,4,8,1080,2376,true,full);
                byte[] fullBytes=full.toByteArray();
                for(String path:new String[]{"preview/preview_launcher_1.png","thumb/thumb_0.png"}) {
                    outer.putNextEntry(new ZipEntry(path));
                    outer.write(fullBytes);
                    outer.closeEntry();
                }
                outer.putNextEntry(new ZipEntry("thumbnail.png"));
                renderer.preview(0,3,4,540,720,true,outer);
                outer.closeEntry();
            }
            if(format==Format.HWT || format==Format.HNT || format==Format.MTZ) {
                dir(outer,"preview/");
                preview(outer,renderer,"preview_icons_0",0,4,8,1080,2160);
                if(format!=Format.MTZ) {
                    preview(outer,renderer,"preview_icons_1",32,4,8,1080,2160);
                    preview(outer,renderer,"icon_small",0,3,2,510,345);
                    preview(outer,renderer,"icon_small_1",0,2,2,640,640);
                }
            }
            outer.finish();
        }
    }
}
