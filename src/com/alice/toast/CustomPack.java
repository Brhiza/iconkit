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

    static synchronized void export(Context context,Uri destination,boolean smartisanFirst,
            Map<String,String> seriesOverrides,Map<String,String> choices,IconTone.Profile tone,
            Consumer<String> onProgress,AtomicBoolean cancelled) throws Exception {
        Consumer<String> progress=onProgress!=null?onProgress:ignored->{};
        cleanupTempFiles(context.getCacheDir());
        progress.accept("正在核对本机应用入口");
        File tmp=File.createTempFile("toast-custom-", ".tmp",context.getCacheDir());
        boolean saved=false;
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
            new PackWriter(labels).build(context.getApplicationInfo().sourceDir,tmp,useOriginals,
                    seriesOverrides,safeChoices,labels.entries.keySet(),progress,tone!=null && tone.hasAny()?tone:null,
                    LocalIcons.directory(context),cancelled);
            if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
            progress.accept("正在使用本机密钥签名并保存");
            OutputStream stream=context.getContentResolver().openOutputStream(destination,"wt");
            if(stream==null) throw new IOException("无法写入，请选择其他保存位置");
            try(OutputStream out=new BufferedOutputStream(stream,131072)) {
                ApkV2Signer.sign(tmp,out,(PrivateKey)store.getKey(KEY,null),store.getCertificate(KEY).getEncoded());
            }
            saved=true;
        } finally {
            tmp.delete();
            if(!saved) deleteQuietly(context,destination);
        }
    }
}
