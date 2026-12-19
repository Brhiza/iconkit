package com.alice.toast;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.provider.DocumentsContract;
import iconkit.PackMapping;
import iconkit.ThemeArchive;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.ZipFile;

/** One export snapshot. Resolve the same catalog and choices as the APK writer. */
final class ThemeExport implements ThemeArchive.Renderer {
    private static final int PNG_CACHE_LIMIT=16*1024*1024;
    private final PackWriter catalog;
    private final Map<String,File> local=new HashMap<>();
    private final ZipFile source;
    private final IconTone tone;
    private final Consumer<String> progress;
    private final AtomicBoolean cancelled;
    private final List<String> sample=new ArrayList<>();
    private final Set<String> sharedKeys=new HashSet<>();
    private final Map<String,byte[]> encodedCache=new HashMap<>();
    private final int size,inset;
    private final Bitmap reusable;
    private final Canvas reusableCanvas;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect iconArea;
    private int cachedBytes,count,total;

    private ThemeExport(PackMapping.Labels labels,ZipFile source,IconTone tone,
                        Consumer<String> progress,ThemeArchive.Format format,AtomicBoolean cancelled) {
        catalog=new PackWriter(labels);
        this.source=source;
        this.tone=tone;
        this.progress=progress;
        this.cancelled=cancelled;
        size=format.canvas();
        inset=format.inset();
        reusable=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        reusableCanvas=new Canvas(reusable);
        iconArea=new Rect(inset,inset,size-inset,size-inset);
    }

    private void close() {
        reusable.recycle();
        encodedCache.clear();
    }

    private static String packageOfChoice(String key) {
        if(key.startsWith("ComponentInfo{") && key.endsWith("}")) key=key.substring(14,key.length()-1);
        int slash=key.indexOf('/');
        return slash>0?key.substring(0,slash):null;
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> choices,IconTone tone,
                       Consumer<String> progress,AtomicBoolean cancelled) throws Exception {
        PackMapping.Labels labels=CustomUiApps.launchers(app,true);
        Set<String> visible=labels.entries.keySet();
        if(deviceOnly) choices.keySet().retainAll(visible);
        Set<String> conflicts=new TreeSet<>();
        CustomPack.cleanupTempFiles(app.getCacheDir());
        File tmp=File.createTempFile("toast-theme-", ".tmp",app.getCacheDir());
        boolean saved=false;
        ThemeExport export=null;
        try(ZipFile source=new ZipFile(app.getApplicationInfo().sourceDir)) {
            export=new ThemeExport(labels,source,tone,progress,format,cancelled);
            PackMapping rules=export.catalog.prepare(source,originals,choices,visible,LocalIcons.directory(app),export.local);
            Map<String,String> icons=rules.themeIcons(deviceOnly?visible:null,conflicts);
            export.total=icons.size();
            Map<String,Integer> freq=new HashMap<>();
            for(String key:icons.values()) freq.merge(key,1,Integer::sum);
            for(Map.Entry<String,Integer> e:freq.entrySet()) if(e.getValue()>1) export.sharedKeys.add(e.getKey());
            LinkedHashSet<String> sampleSet=new LinkedHashSet<>();
            for(String entry:choices.keySet()) {
                String pkg=packageOfChoice(entry);
                String key=pkg==null?null:icons.get(pkg);
                if(key!=null) sampleSet.add(key);
                if(sampleSet.size()==64) break;
            }
            for(String key:icons.values()) {
                if(sampleSet.size()==64) break;
                sampleSet.add(key);
            }
            export.sample.addAll(sampleSet);
            String version=app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;
            try(OutputStream file=new FileOutputStream(tmp)) {
                ThemeArchive.write(file,format,MainActivity.CUSTOM_NAME,"Brhiza",version,icons,export);
            }
            if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
            progress.accept("正在保存 "+format.suffix.toUpperCase(Locale.ROOT));
            try(InputStream in=new FileInputStream(tmp);
                OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) {
                if(out==null) throw new IOException("无法写入，请重新选择保存位置");
                byte[] buffer=new byte[131072];
                int n;
                while((n=in.read(buffer))!=-1) {
                    if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
                    out.write(buffer,0,n);
                }
            }
            saved=true;
            StringBuilder result=new StringBuilder("已写入 "+icons.size()+" 个包名 · ."+format.suffix);
            if(!conflicts.isEmpty()) {
                result.append("\n跳过 ").append(conflicts.size()).append(" 个多图包名。可为同包入口统一选图后重试。\n");
                int i=0;
                for(String pkg:conflicts) {
                    if(i++==4) { result.append("…"); break; }
                    result.append(pkg).append('\n');
                }
            }
            if(format==ThemeArchive.Format.ZIP) return result+"\n解压即可获取透明 PNG。";
            result.append("\n导入后，在主题混搭中只选「图标」。");
            if(format.vivo()) return result+"\n文件已保存。部分 i主题版本无法导入本地 ITZ，第三方工具能否应用取决于系统版本。";
            return result+"\n能否导入取决于系统及主题应用版本。";
        } finally {
            if(export!=null) export.close();
            tmp.delete();
            if(!saved) CustomPack.deleteQuietly(app,uri);
        }
    }

    private void draw(Canvas canvas,String key,Rect area) throws IOException {
        File file=local.get(key);
        try(InputStream in=file==null?catalog.image(source,key):new FileInputStream(file)) {
            Bitmap bitmap=BitmapFactory.decodeStream(in);
            if(bitmap==null) throw new IOException("图标文件损坏，请重新选图");
            try {
                paint.setColorFilter(tone.applies(catalog.selectionKey(key))?tone.filter:null);
                float scale=Math.min((float)area.width()/bitmap.getWidth(),(float)area.height()/bitmap.getHeight());
                float x=bitmap.getWidth()*scale/2, y=bitmap.getHeight()*scale/2;
                canvas.drawBitmap(bitmap,null,new RectF(area.centerX()-x,area.centerY()-y,
                        area.centerX()+x,area.centerY()+y),paint);
            } finally { bitmap.recycle(); }
        }
    }

    @Override public void icon(String key,OutputStream out) throws IOException {
        if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
        if(count%40==0) progress.accept("打包 "+count+" / "+total);
        byte[] cached=encodedCache.get(key);
        if(cached!=null) {
            out.write(cached);
            count++;
            return;
        }
        reusable.eraseColor(Color.TRANSPARENT);
        draw(reusableCanvas,key,iconArea);
        if(sharedKeys.contains(key) && cachedBytes<PNG_CACHE_LIMIT) {
            ByteArrayOutputStream buf=new ByteArrayOutputStream(32768);
            if(!reusable.compress(Bitmap.CompressFormat.PNG,100,buf)) throw new IOException("图标写入失败，请检查存储空间");
            byte[] png=buf.toByteArray();
            if(cachedBytes+png.length<=PNG_CACHE_LIMIT) {
                encodedCache.put(key,png);
                cachedBytes+=png.length;
            }
            out.write(png);
        } else {
            if(!reusable.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException("图标写入失败，请检查存储空间");
        }
        count++;
    }

    @Override public void preview(int offset,int cols,int rows,int w,int h,boolean png,OutputStream out) throws IOException {
        if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
        Bitmap page=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        try {
            Canvas canvas=new Canvas(page);
            canvas.drawColor(offset==0?0xfffaf5ee:0xff2c3039);
            int cell=Math.min(w/cols,h/rows), half=cell*36/100;
            for(int i=0;i<cols*rows;i++) {
                int x=(2*(i%cols)+1)*w/(2*cols), y=(2*(i/cols)+1)*h/(2*rows);
                draw(canvas,sample.get((offset+i)%sample.size()),new Rect(x-half,y-half,x+half,y+half));
            }
            if(!page.compress(png?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,92,out)) throw new IOException("预览图写入失败");
        } finally { page.recycle(); }
    }
}
