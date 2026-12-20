package com.alice.toast;

import android.content.SharedPreferences;
import android.graphics.*;
import java.io.*;

/** Immutable snapshot shared by the preview and the background APK writer. */
final class IconTone implements PackWriter.Transform {
    static final int MIN_SCALE=70, MAX_SCALE=150, DEFAULT_SCALE=100;
    static final IconTone DEFAULT=new IconTone(0,0,100,0);
    final int brightness, warmth, saturation, contrast, scale;
    final ColorMatrixColorFilter filter;
    final boolean official,local;

    IconTone(int brightness,int warmth,int saturation,int contrast) {
        this(brightness,warmth,saturation,contrast,DEFAULT_SCALE,false,false);
    }
    IconTone(int brightness,int warmth,int saturation,int contrast,int scale,boolean official,boolean local) {
        this.official=official;
        this.local=local;
        this.brightness=limit(brightness,-30,30);
        this.warmth=limit(warmth,-40,40);
        this.saturation=limit(saturation,0,160);
        this.contrast=limit(contrast,-30,30);
        this.scale=limit(scale,MIN_SCALE,MAX_SCALE);
        ColorMatrix matrix=new ColorMatrix();
        matrix.setSaturation(this.saturation/100f);
        float gain=1+this.contrast/100f;
        float offset=this.brightness*1.5f+128*(1-gain);
        float temp=this.warmth*.8f;
        matrix.postConcat(new ColorMatrix(new float[]{
            gain,0,0,0,offset+temp,
            0,gain,0,0,offset,
            0,0,gain,0,offset-temp,
            0,0,0,1,0
        }));
        filter=isColorDefault()?null:new ColorMatrixColorFilter(matrix);
    }

    private static int limit(int n,int lo,int hi) { return Math.max(lo,Math.min(hi,n)); }
    boolean isColorDefault() { return brightness==0 && warmth==0 && saturation==100 && contrast==0; }
    boolean isDefault() { return isColorDefault() && scale==DEFAULT_SCALE; }
    float scaleFactor() { return scale/100f; }
    static IconTone load(SharedPreferences p) {
        return new IconTone(p.getInt("tone_light",0),p.getInt("tone_temp",0),
                p.getInt("tone_sat",100),p.getInt("tone_contrast",0),
                p.getInt("tone_scale",DEFAULT_SCALE),
                p.getBoolean("tone_official",false),p.getBoolean("tone_local",false));
    }
    void save(SharedPreferences p) {
        p.edit().putInt("tone_light",brightness).putInt("tone_temp",warmth)
            .putInt("tone_sat",saturation).putInt("tone_contrast",contrast)
            .putInt("tone_scale",scale)
            .putBoolean("tone_official",official).putBoolean("tone_local",local).apply();
    }

    @Override public boolean applies(String key) {
        return !isDefault() && key!=null && (key.startsWith("t/") || official && key.startsWith("s/")
                || local && key.startsWith("u/"));
    }

    private static final ThreadLocal<Paint> THREAD_PAINT=ThreadLocal.withInitial(Paint::new);

    @Override public void write(InputStream in,OutputStream out) throws IOException {
        Bitmap source=BitmapFactory.decodeStream(in);
        if(source==null) throw new IOException("读取图标失败，请重新安装完整图标包");
        Bitmap result=null;
        try {
            int w=source.getWidth(),h=source.getHeight();
            result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
            result.setDensity(source.getDensity());
            Paint paint=THREAD_PAINT.get();
            paint.reset();
            paint.setFilterBitmap(true);
            paint.setAntiAlias(true);
            paint.setColorFilter(filter);
            Canvas canvas=new Canvas(result);
            if(scale==DEFAULT_SCALE) {
                canvas.drawBitmap(source,0,0,paint);
            } else {
                float f=scaleFactor(),hw=w*f/2f,hh=h*f/2f;
                canvas.drawBitmap(source,null,new RectF(w/2f-hw,h/2f-hh,w/2f+hw,h/2f+hh),paint);
            }
            if(!result.compress(Bitmap.CompressFormat.PNG,100,out))
                throw new IOException("微调图标保存失败，请检查剩余空间");
        } finally {
            if(result!=null) result.recycle();
            source.recycle();
        }
    }
}
