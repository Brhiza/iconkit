package com.alice.toast;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import iconkit.PackMapping;
import iconkit.ThemeArchive;
import java.io.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.ZipFile;

/** One export snapshot. Resolve the same catalog and choices as the APK writer. */
final class ThemeExport implements ThemeArchive.Renderer {
    private final PackWriter catalog;
    private final Map<String,File> local=new HashMap<>();
    private final ZipFile source;
    private final IconTone tone;
    private final Consumer<String> progress;
    private final List<String> sample=new ArrayList<>();
    private final int size,inset;
    private int count,total;

    private ThemeExport(PackMapping.Labels labels,ZipFile source,IconTone tone,Consumer<String> progress,ThemeArchive.Format format) {
        catalog=new PackWriter(labels);
        this.source=source;
        this.tone=tone;
        this.progress=progress;
        size=format.canvas();
        inset=format.inset();
    }

    static String save(Context app,Uri uri,ThemeArchive.Format format,boolean deviceOnly,
                       boolean originals,Map<String,String> choices,IconTone tone,Consumer<String> progress) throws Exception {
        PackMapping.Labels labels=CustomUiApps.launchers(app,true);
        Set<String> visible=labels.entries.keySet();
        if(deviceOnly) choices.keySet().retainAll(visible);
        Set<String> conflicts=new TreeSet<>();
        File tmp=File.createTempFile("toast-theme-", ".tmp",app.getCacheDir());
        try(ZipFile source=new ZipFile(app.getApplicationInfo().sourceDir)) {
            ThemeExport export=new ThemeExport(labels,source,tone,progress,format);
            PackMapping rules=export.catalog.prepare(source,originals,choices,visible,LocalIcons.directory(app),export.local);
            Map<String,String> icons=rules.themeIcons(deviceOnly?visible:null,conflicts);
            export.total=icons.size();
            for(String entry:choices.keySet()) {
                String key=icons.get(entry.substring(0,entry.indexOf('/')));
                if(key!=null && !export.sample.contains(key)) export.sample.add(key);
                if(export.sample.size()==64) break;
            }
            for(String key:icons.values()) {
                if(export.sample.size()==64) break;
                if(!export.sample.contains(key)) export.sample.add(key);
            }
            String version=app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName;
            try(OutputStream file=new FileOutputStream(tmp)) {
                ThemeArchive.write(file,format,MainActivity.CUSTOM_NAME,"Brhiza",version,icons,export);
            }
            progress.accept("正在保存 "+format.suffix.toUpperCase(Locale.ROOT));
            try(InputStream in=new FileInputStream(tmp);
                OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) {
                if(out==null) throw new IOException("无法写入，请重新选择保存位置");
                byte[] buffer=new byte[131072];
                int n;
                while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
            }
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
        } finally { tmp.delete(); }
    }

    private void draw(Canvas canvas,String key,Rect area) throws IOException {
        File file=local.get(key);
        try(InputStream in=file==null?catalog.image(source,key):new FileInputStream(file)) {
            Bitmap bitmap=BitmapFactory.decodeStream(in);
            if(bitmap==null) throw new IOException("图标文件损坏，请重新选图");
            try {
                Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
                if(tone.applies(catalog.selectionKey(key))) paint.setColorFilter(tone.filter);
                float scale=Math.min((float)area.width()/bitmap.getWidth(),(float)area.height()/bitmap.getHeight());
                float x=bitmap.getWidth()*scale/2, y=bitmap.getHeight()*scale/2;
                canvas.drawBitmap(bitmap,null,new RectF(area.centerX()-x,area.centerY()-y,
                        area.centerX()+x,area.centerY()+y),paint);
            } finally { bitmap.recycle(); }
        }
    }

    @Override public void icon(String key,OutputStream out) throws IOException {
        if(count%40==0) progress.accept("打包 "+count+" / "+total);
        Bitmap image=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);
        try {
            draw(new Canvas(image),key,new Rect(inset,inset,size-inset,size-inset));
            if(!image.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException("图标写入失败，请检查存储空间");
            count++;
        } finally { image.recycle(); }
    }

    @Override public void preview(int offset,int cols,int rows,int w,int h,boolean png,OutputStream out) throws IOException {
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
