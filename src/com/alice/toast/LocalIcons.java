package com.alice.toast;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.BitmapFactory;
import android.graphics.Paint;
import android.os.Build;
import java.io.InputStream;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Set;
import java.util.UUID;

final class LocalIcons {
    private static final int EDGE=384;
    private static final long ORPHAN_GRACE_MS=3600L*1000L;

    static File directory(Context context) { return new File(context.getFilesDir(),"local-icons"); }

    static Bitmap read(Context context,Uri uri) throws IOException {
        Bitmap bitmap=Build.VERSION.SDK_INT>=28 ? decodeImage(context,uri) : decodeLegacy(context,uri);
        Bitmap square=null;
        boolean ok=false;
        try {
            square=Bitmap.createBitmap(EDGE,EDGE,Bitmap.Config.ARGB_8888);
            double ratio=Math.min(1.0,(double)EDGE/Math.max(bitmap.getWidth(),bitmap.getHeight()));
            int w=Math.max(1,(int)(bitmap.getWidth()*ratio)),h=Math.max(1,(int)(bitmap.getHeight()*ratio));
            int left=(EDGE-w)/2,top=(EDGE-h)/2;
            Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            new Canvas(square).drawBitmap(bitmap,null,new Rect(left,top,left+w,top+h),paint);
            ok=true;
            return square;
        } finally {
            if(bitmap!=null && !bitmap.isRecycled()) bitmap.recycle();
            if(!ok && square!=null && !square.isRecycled()) square.recycle();
        }
    }

    private static Bitmap decodeImage(Context context,Uri uri) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.getContentResolver(),uri),
                (decoder,info,source)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    double ratio=Math.min(1.0,(double)EDGE/Math.max(w,h));
                    decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
    }

    private static Bitmap decodeLegacy(Context context,Uri uri) throws IOException {
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        try(InputStream in=context.getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in,null,options);
        }
        if(options.outWidth<1 || options.outHeight<1) throw new IOException();
        int max=Math.max(options.outWidth,options.outHeight);
        options.inJustDecodeBounds=false;
        options.inSampleSize=1;
        while(max/options.inSampleSize>EDGE*2) options.inSampleSize*=2;
        try(InputStream in=context.getContentResolver().openInputStream(uri)) {
            Bitmap bitmap=BitmapFactory.decodeStream(in,null,options);
            if(bitmap==null) throw new IOException();
            return bitmap;
        }
    }

    static Bitmap render(Drawable icon,int edge) {
        Bitmap bitmap=Bitmap.createBitmap(edge,edge,Bitmap.Config.ARGB_8888);
        int rawW=icon.getIntrinsicWidth(),rawH=icon.getIntrinsicHeight();
        int w=rawW>0 ? rawW : edge,h=rawH>0 ? rawH : edge;
        double scale=(double)edge/Math.max(w,h);
        int width=Math.max(1,(int)(w*scale)),height=Math.max(1,(int)(h*scale));
        int left=(edge-width)/2, top=(edge-height)/2;
        Rect old=new Rect(icon.getBounds());
        icon.setBounds(left,top,left+width,top+height);
        icon.draw(new Canvas(bitmap));
        icon.setBounds(old);
        return bitmap;
    }

    static String store(Context context,Bitmap image) throws IOException {
        File dir=directory(context);
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
        String key="u/"+UUID.randomUUID();
        File file=file(context,key);
        File tmp=File.createTempFile(".local-",".tmp",dir);
        boolean complete=false;
        try {
            try(FileOutputStream out=new FileOutputStream(tmp)) {
                if(!image.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException();
            }
            if(!tmp.renameTo(file)) throw new IOException();
            complete=true;
            return key;
        } finally {
            if(!complete && tmp.exists()) tmp.delete();
        }
    }

    static void pruneOrphans(Context context,Set<String> activeKeys) {
        File dir=directory(context);
        File[] files=dir.listFiles();
        if(files==null) return;
        long cutoff=System.currentTimeMillis()-ORPHAN_GRACE_MS;
        for(File f:files) {
            if(!f.isFile() || f.lastModified()>=cutoff) continue;
            String name=f.getName();
            if(name.endsWith(".tmp")) {
                f.delete();
            } else if(name.endsWith(".png")) {
                String key="u/"+name.substring(0,name.length()-4);
                if(activeKeys==null || !activeKeys.contains(key)) f.delete();
            }
        }
    }

    static File file(Context context,String key) throws IOException {
        if(key==null || !key.matches("u/[0-9a-f-]{36}")) throw new IOException();
        return new File(directory(context),key.substring(2)+".png");
    }

    static void remove(Context context,String key) {
        if(key==null || !key.startsWith("u/")) return;
        try { file(context,key).delete(); } catch(IOException ignored) {}
    }
}
