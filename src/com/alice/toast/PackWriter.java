package com.alice.toast;
import iconkit.PackMapping;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/** Build the custom APK without loading the entire image library into memory. */
final class PackWriter {
    static final int LOCAL_ICON_LIMIT=512;
    private static final String DRAWABLE="res/drawable-nodpi-v4/";
    private static final byte[] TEMPLATE_MAGIC={'T','P','L','1'};
    private final Map<String,String> images=new LinkedHashMap<>(), originals=new HashMap<>();

    private final PackMapping.Labels labels;

    PackWriter() { this(new PackMapping.Labels()); }
    PackWriter(PackMapping.Labels labels) { this.labels=labels; }

    private static InputStream open(ZipFile source,String path) throws IOException {
        ZipEntry entry=source.getEntry(path);
        if(entry==null) throw new IOException("图标库不完整，请重新安装吐司");
        return source.getInputStream(entry);
    }

    private void readCatalog(ZipFile source,String table) throws IOException {
        try(BufferedReader rows=new BufferedReader(new InputStreamReader(open(source,table), StandardCharsets.UTF_8))) {
            String line;
            while((line=rows.readLine())!=null) {
                String[] fields=line.split("\t",-1);
                if(fields.length==2) {
                    originals.put(fields[0],fields[1]);
                    continue;
                }
                if(table.endsWith("official-variants.tsv")) {
                    String ref=fields[4];
                    images.put(ref,"assets/smartisan/"+ref+".png");
                    continue;
                }
                labels.readRow(fields);
                String id=fields[0], original=fields[fields.length-1];
                String webp=DRAWABLE+id+".webp";
                images.put(id,source.getEntry(webp)!=null?webp:DRAWABLE+id+".png");
                if(!original.isEmpty()) {
                    images.put(original,"assets/smartisan/"+original+".png");
                    originals.put(id,original);
                }
            }
        }
    }

    private Map<String,String> resolve(Map<String,String> choices,File localDirectory,Map<String,File> local)
            throws IOException {
        Map<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:choices.entrySet()) {
            String key=e.getValue();
            if(key!=null && key.matches("u/[0-9a-f-]{36}")) {
                if(localDirectory==null || local.size()>=LOCAL_ICON_LIMIT)
                    throw new IOException("无法导出本地图标，请检查图标数量");
                File file=new File(localDirectory,key.substring(2)+".png");
                if(!file.isFile() || file.length()<1 || file.length()>1024*1024)
                    throw new IOException("本地图标不可用，请重新选择");
                String name="toast_local_"+local.size();
                local.put(name,file);
                result.put(e.getKey(),name);
                continue;
            }
            if(key==null || !(key.startsWith("s/") || key.startsWith("t/"))
                    || !images.containsKey(key.substring(2))
                    || key.startsWith("s/")!=images.get(key.substring(2)).startsWith("assets/"))
                throw new IOException("自选图标已移除，请重新选择");
            result.put(e.getKey(),key.substring(2));
        }
        return result;
    }

    PackMapping prepare(ZipFile source,boolean useOriginals,Map<String,String> choices,
                        Set<String> installed,File localDirectory,Map<String,File> local) throws Exception {
        readCatalog(source,"assets/catalog.tsv");
        readCatalog(source,"assets/aliases.tsv");
        readCatalog(source,"assets/official-variants.tsv");
        readCatalog(source,"assets/official-preferred.tsv");
        try(InputStream in=open(source,"assets/launcher-labels.tsv")) {
            labels.readAlternates(in);
        }
        try(InputStream stream=open(source,"assets/appfilter.xml")) {
            return new PackMapping(stream,useOriginals?originals:java.util.Collections.emptyMap(),
                    resolve(choices,localDirectory,local),installed,labels);
        }
    }

    InputStream image(ZipFile source,String key) throws IOException {
        String path=images.get(key);
        if(path==null) throw new IOException("无法找到图标，请重新选择");
        return open(source,path);
    }

    String selectionKey(String key) {
        String path=images.get(key);
        return (path==null?"u/":path.startsWith(DRAWABLE)?"t/":"s/")+key;
    }

    private static void entry(ZipOutputStream out,String name,byte[] data) throws IOException {
        ZipEntry e=new ZipEntry(name);
        if(name.equals("resources.arsc")) {
            // This is always the first ZIP entry. 30 bytes + 14 ASCII chars is 4-byte aligned.
            CRC32 crc=new CRC32();
            crc.update(data);
            e.setMethod(ZipEntry.STORED);
            e.setSize(data.length);
            e.setCompressedSize(data.length);
            e.setCrc(crc.getValue());
        }
        out.putNextEntry(e);
        out.write(data);
        out.closeEntry();
    }

    private static byte[] bytes(InputStream in) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buf=new byte[16384];
        int n;
        while((n=in.read(buf))!=-1) out.write(buf,0,n);
        return out.toByteArray();
    }

    private static void copyTemplate(InputStream raw,ZipOutputStream out,Map<String,File> local) throws IOException {
        byte[] magic=new byte[TEMPLATE_MAGIC.length];
        for(int offset=0;offset<magic.length;) {
            int n=raw.read(magic,offset,magic.length-offset);
            if(n<0) throw new IOException("自选模板已损坏，请重新安装吐司");
            offset+=n;
        }
        if(!Arrays.equals(magic,TEMPLATE_MAGIC)) throw new IOException("自选模板格式无效，请重新安装吐司");
        Inflater inflater=new Inflater(true);
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new InflaterInputStream(raw,inflater),16384))) {
            int count=in.readInt();
            if(count<1 || count>64) throw new IOException("自选模板条目数异常");
            for(int i=0;i<count;i++) {
                int nameLen=in.readUnsignedShort();
                byte[] nameBytes=new byte[nameLen];
                in.readFully(nameBytes);
                String path=new String(nameBytes,StandardCharsets.UTF_8);
                int dataLen=in.readInt();
                if(dataLen<0 || dataLen>32*1024*1024) throw new IOException("自选模板条目大小异常");
                byte[] data=new byte[dataLen];
                in.readFully(data);
                entry(out,path,data);
            }
            int placeholders=in.readInt();
            int placeholderLen=in.readInt();
            if(placeholders<0 || placeholders>LOCAL_ICON_LIMIT || placeholderLen<1 || placeholderLen>1024*1024)
                throw new IOException("自选占位图信息异常");
            byte[] placeholder=new byte[placeholderLen];
            in.readFully(placeholder);
            for(int i=0;i<placeholders;i++) {
                if(!local.containsKey("toast_local_"+i))
                    entry(out,DRAWABLE+"toast_local_"+i+".png",placeholder);
            }
        } finally {
            inflater.end();
        }
    }

    interface Transform {
        default boolean applies(String key) { return key.startsWith("t/"); }
        void write(InputStream in,java.io.OutputStream out) throws IOException;
    }

    void build(String apk,File unsigned,boolean useOriginals,Map<String,String> choices,
               Set<String> installed,Consumer<String> progress) throws Exception {
        build(apk,unsigned,useOriginals,choices,installed,progress,null);
    }

    void build(String apk,File unsigned,boolean useOriginals,Map<String,String> choices,
               Set<String> installed,Consumer<String> progress,Transform transform) throws Exception {
        build(apk,unsigned,useOriginals,choices,installed,progress,transform,null);
    }

    void build(String apk,File unsigned,boolean useOriginals,Map<String,String> choices,
               Set<String> installed,Consumer<String> progress,Transform transform,File localDirectory) throws Exception {
        Map<String,File> local=new LinkedHashMap<>();
        try(ZipFile source=new ZipFile(apk);
            ZipOutputStream out=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(unsigned),65536))) {
            PackMapping mapping=prepare(source,useOriginals,choices,installed,localDirectory,local);
            // Tone filters re-encode every pack drawable as PNG. Otherwise reuse the APK bytes.
            boolean packed=transform==null && source.getEntry("assets/custom_webp.dat")!=null;
            String templateName=packed?"assets/custom_webp.dat":"assets/custom_base.dat";
            try(InputStream raw=open(source,templateName)) {
                copyTemplate(raw,out,local);
            }
            entry(out,"assets/appfilter.xml",mapping.textXml());
            entry(out,"res/xml/appfilter.xml",mapping.binaryXml());
            for(String path:new String[]{"assets/drawable.xml","assets/NOTICE.txt"}) {
                try(InputStream in=open(source,path)) { entry(out,path,bytes(in)); }
            }
            // PNG and WebP are already compressed. Level 0 avoids recompressing the entire library.
            out.setLevel(0);
            byte[] buffer=new byte[65536];
            for(Map.Entry<String,File> icon:local.entrySet()) {
                String path=DRAWABLE+icon.getKey()+".png";
                if(transform!=null && transform.applies(selectionKey(icon.getKey()))) {
                    out.putNextEntry(new ZipEntry(path));
                    try(InputStream in=new java.io.FileInputStream(icon.getValue())) { transform.write(in,out); }
                    out.closeEntry();
                } else entry(out,path,java.nio.file.Files.readAllBytes(icon.getValue().toPath()));
            }
            int count=0;
            for(Map.Entry<String,String> icon:images.entrySet()) {
                if(count%50==0) progress.accept((transform==null?"正在打包图标 ":"正在调色并打包 ")+count+" / "+images.size());
                try(InputStream in=open(source,icon.getValue())) {
                    String extension=packed && icon.getValue().endsWith(".webp")?".webp":".png";
                    out.putNextEntry(new ZipEntry(DRAWABLE+icon.getKey()+extension));
                    if(transform!=null && transform.applies(selectionKey(icon.getKey()))) {
                        transform.write(in,out);
                    } else {
                        int n;
                        while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
                    }
                    out.closeEntry();
                }
                count++;
            }
        }
    }
}
