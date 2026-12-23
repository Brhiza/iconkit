package com.alice.toast;
import iconkit.ApkV2Signer;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/** Called on a worker thread after the user picks a document destination. */
final class CustomPack {
    private static final String KEY="toast-custom-pack-v1";
    private static final long STALE_TEMP_MS=3600L*1000L;

    static void cleanupTempFiles(File cacheDir) {
        if(cacheDir==null) return;
        File[] files=cacheDir.listFiles();
        if(files==null) return;
        long cutoff=System.currentTimeMillis()-STALE_TEMP_MS;
        for(File f:files) {
            String name=f.getName();
            if((name.startsWith("toast-custom-") || name.startsWith("toast-theme-"))
                    && name.endsWith(".tmp") && f.lastModified()<cutoff) {
                f.delete();
            }
        }
    }

    static void deleteQuietly(Context context,Uri uri) {
        try { DocumentsContract.deleteDocument(context.getContentResolver(),uri); }
        catch(Exception ignored) {}
    }

    private static KeyStore signingStore() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(!store.containsAlias(KEY)) {
            KeyPairGenerator generator=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_SIGN)
                    .setDigests(KeyProperties.DIGEST_SHA256)
                    .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                    .setKeySize(2048).build());
            generator.generateKeyPair();
        }
        return store;
    }

    static synchronized void export(Context context,Uri destination,boolean smartisanFirst,
            Map<String,String> choices,IconTone.Profile tone,Consumer<String> onProgress,
            AtomicBoolean cancelled) throws Exception {
        export(context,destination,smartisanFirst,java.util.Collections.emptyMap(),choices,tone,onProgress,cancelled);
    }

    private static int buildAndSign(Context context,OutputStream destination,boolean deviceOnly,
            boolean smartisanFirst,Map<String,String> seriesOverrides,Map<String,String> choices,
            IconTone.Profile tone,Consumer<String> onProgress,AtomicBoolean cancelled) throws Exception {
        Consumer<String> progress=onProgress!=null?onProgress:ignored->{};
        cleanupTempFiles(context.getCacheDir());
        progress.accept("正在核对本机应用入口");
        File tmp=File.createTempFile("toast-custom-", ".tmp",context.getCacheDir());
        try {
            KeyStore store=signingStore();
            iconkit.PackMapping.Labels labels=CustomUiApps.launchers(context,false);
            boolean useOriginals=Product.SMARTISAN && smartisanFirst;
            Map<String,String> safeChoices=choices;
            if(!Product.SMARTISAN && choices!=null) {
                safeChoices=new java.util.LinkedHashMap<>();
                for(Map.Entry<String,String> e:choices.entrySet()) {
                    if(e.getValue()!=null && !e.getValue().startsWith("s/")) safeChoices.put(e.getKey(),e.getValue());
                }
            }
            int iconCount=new PackWriter(labels).build(context.getApplicationInfo().sourceDir,tmp,useOriginals,
                    seriesOverrides,safeChoices,labels.entries.keySet(),progress,IconTone.Profile.forCustomExport(tone),
                    LocalIcons.directory(context),cancelled,deviceOnly);
            if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
            progress.accept("正在使用本机密钥签名并保存");
            try(OutputStream out=new BufferedOutputStream(destination,131072)) {
                ApkV2Signer.sign(tmp,out,(PrivateKey)store.getKey(KEY,null),store.getCertificate(KEY).getEncoded());
            }
            return iconCount;
        } finally {
            tmp.delete();
        }
    }

    static synchronized void export(Context context,Uri destination,boolean smartisanFirst,
            Map<String,String> seriesOverrides,Map<String,String> choices,IconTone.Profile tone,
            Consumer<String> onProgress,AtomicBoolean cancelled) throws Exception {
        export(context,destination,false,smartisanFirst,seriesOverrides,choices,tone,onProgress,cancelled);
    }

    static synchronized int export(Context context,Uri destination,boolean deviceOnly,boolean smartisanFirst,
            Map<String,String> seriesOverrides,Map<String,String> choices,IconTone.Profile tone,
            Consumer<String> onProgress,AtomicBoolean cancelled) throws Exception {
        boolean saved=false;
        try(OutputStream stream=context.getContentResolver().openOutputStream(destination,"wt")) {
            if(stream==null) throw new IOException("无法写入，请选择其他保存位置");
            int count=buildAndSign(context,stream,deviceOnly,smartisanFirst,seriesOverrides,choices,tone,onProgress,cancelled);
            saved=true;
            return count;
        } finally {
            if(!saved) deleteQuietly(context,destination);
        }
    }

    static synchronized int exportToFile(Context context,File destination,boolean deviceOnly,boolean smartisanFirst,
            Map<String,String> seriesOverrides,Map<String,String> choices,IconTone.Profile tone,
            Consumer<String> onProgress,AtomicBoolean cancelled) throws Exception {
        File parent=destination.getParentFile();
        if(parent!=null && !parent.isDirectory() && !parent.mkdirs())
            throw new IOException("无法创建缓存目录，请检查存储空间");
        File tmpSigned=File.createTempFile("toast-signed-",".tmp",parent!=null?parent:context.getCacheDir());
        boolean moved=false;
        try {
            int count;
            try(java.io.FileOutputStream dest=new java.io.FileOutputStream(tmpSigned)) {
                count=buildAndSign(context,dest,deviceOnly,smartisanFirst,seriesOverrides,choices,tone,onProgress,cancelled);
            }
            if(destination.exists() && !destination.delete())
                throw new IOException("无法更新缓存安装包，请重试");
            if(tmpSigned.renameTo(destination)) {
                moved=true;
            } else {
                try(java.io.FileInputStream in=new java.io.FileInputStream(tmpSigned);
                    java.io.FileOutputStream out=new java.io.FileOutputStream(destination)) {
                    byte[] buf=new byte[65536];
                    int n;
                    while((n=in.read(buf))!=-1) out.write(buf,0,n);
                }
                moved=true;
            }
            return count;
        } finally {
            if(!moved) tmpSigned.delete();
            else if(tmpSigned.exists()) tmpSigned.delete();
        }
    }
}
