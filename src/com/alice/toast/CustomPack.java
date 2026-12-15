package com.alice.toast;
import iconkit.ApkV2Signer;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** Called on a worker thread after the user picks a document destination. */
final class CustomPack {
    private static final String KEY="toast-custom-pack-v1";

    static Set<String> launchers(Context context,boolean visibleOnly) {
        Set<String> entries=new LinkedHashSet<>();
        Intent intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo info:context.getPackageManager().queryIntentActivities(
                intent,visibleOnly?0:PackageManager.MATCH_DISABLED_COMPONENTS)) {
            ActivityInfo a=info.activityInfo;
            if(a!=null && a.exported && (!visibleOnly || !a.packageName.equals(context.getPackageName()+".custom"))) entries.add(a.packageName+"/"+a.name);
        }
        return entries;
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
            Map<String,String> choices,IconTone tone,Consumer<String> onProgress) throws Exception {
        Consumer<String> progress=onProgress!=null?onProgress:ignored->{};
        progress.accept("正在核对本机应用入口");
        File tmp=File.createTempFile("toast-custom-", ".tmp",context.getCacheDir());
        try {
            KeyStore store=signingStore();
            new PackWriter().build(context.getApplicationInfo().sourceDir,tmp,smartisanFirst,
                    choices,launchers(context,false),progress,tone.isDefault()?null:tone,LocalIcons.directory(context));
            progress.accept("正在使用本机密钥签名并保存");
            OutputStream stream=context.getContentResolver().openOutputStream(destination,"wt");
            if(stream==null) throw new IOException("无法写入，请选择其他保存位置");
            try(OutputStream out=new BufferedOutputStream(stream,131072)) {
                ApkV2Signer.sign(tmp,out,(PrivateKey)store.getKey(KEY,null),store.getCertificate(KEY).getEncoded());
            }
        } finally {
            tmp.delete();
        }
    }
}
