package com.alice.toast;
import iconkit.ApkV2Signer;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import javax.security.auth.x500.X500Principal;

/** Called on a worker thread after the user picks a document destination. */
final class CustomPack {
    private static final String KEY="toast-custom-pack-v1";
    private static final long STALE_TEMP_MS=3600L*1000L;

    enum Conflict { NONE, SIGNATURE_MISMATCH, VERSION_DOWNGRADE }

    static final class InstalledInfo {
        final String packageName;
        final String label;
        final String versionName;
        final long versionCode;
        final Conflict conflict;

        InstalledInfo(String packageName,String label,String versionName,long versionCode,Conflict conflict) {
            this.packageName=packageName;
            this.label=label;
            this.versionName=versionName;
            this.versionCode=versionCode;
            this.conflict=conflict;
        }
    }

    static String packageName(Context context) {
        return context.getPackageName()+".custom";
    }

    static Intent appDetailsIntent(Context context) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+packageName(context)));
    }

    @SuppressWarnings("deprecation")
    private static int legacySignatureFlag() {
        return PackageManager.GET_SIGNATURES;
    }

    @SuppressWarnings("deprecation")
    private static Signature[] legacySignatures(PackageInfo info) {
        return info.signatures;
    }

    @SuppressWarnings("deprecation")
    private static long packageVersionCode(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
    }

    static InstalledInfo inspectInstalled(Context context) {
        String pkg=packageName(context);
        PackageManager pm=context.getPackageManager();
        PackageInfo info;
        try {
            int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:legacySignatureFlag();
            info=pm.getPackageInfo(pkg,flags);
        } catch(PackageManager.NameNotFoundException e) {
            return null;
        } catch(Exception e) {
            return null;
        }
        String label=info.applicationInfo!=null?info.applicationInfo.loadLabel(pm).toString():Product.CUSTOM;
        String versionName=info.versionName!=null?info.versionName:"";
        long installedCode=packageVersionCode(info);
        Conflict conflict=Conflict.NONE;
        try {
            Signature[] signers;
            if(Build.VERSION.SDK_INT>=28) {
                SigningInfo si=info.signingInfo;
                signers=si==null?null:(si.hasMultipleSigners()?si.getApkContentsSigners():si.getSigningCertificateHistory());
            } else {
                signers=legacySignatures(info);
            }
            KeyStore store=KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if(!store.containsAlias(KEY)) {
                conflict=Conflict.SIGNATURE_MISMATCH;
            } else {
                Certificate cert=store.getCertificate(KEY);
                byte[] expected=cert==null?null:cert.getEncoded();
                boolean matched=false;
                if(expected!=null && signers!=null) {
                    for(Signature sig:signers) {
                        if(sig!=null && Arrays.equals(expected,sig.toByteArray())) {
                            matched=true;
                            break;
                        }
                    }
                }
                if(!matched) {
                    conflict=Conflict.SIGNATURE_MISMATCH;
                } else {
                    long hostCode=packageVersionCode(pm.getPackageInfo(context.getPackageName(),0));
                    if(installedCode>hostCode) conflict=Conflict.VERSION_DOWNGRADE;
                }
            }
        } catch(Exception e) {
            conflict=Conflict.SIGNATURE_MISMATCH;
        }
        return new InstalledInfo(pkg,label,versionName,installedCode,conflict);
    }

    static File tempDir(File cacheDir) throws IOException {
        File dir=new File(cacheDir,"export-tmp");
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建导出临时目录，请检查存储空间");
        return dir;
    }

    static void cleanupTempFiles(File cacheDir) {
        if(cacheDir==null) return;
        long cutoff=System.currentTimeMillis()-STALE_TEMP_MS;
        File exportTmp=new File(cacheDir,"export-tmp");
        File[] nested=exportTmp.listFiles();
        if(nested!=null) {
            for(File f:nested) {
                if(f.isFile() && f.lastModified()<cutoff) f.delete();
            }
        }
        File[] files=cacheDir.listFiles();
        if(files==null) return;
        for(File f:files) {
            String name=f.getName();
            boolean isLegacyTemp=(name.startsWith("toast-custom-") || name.startsWith("toast-theme-")
                    || name.startsWith("toast-signed-") || name.startsWith("toast-zip-")) && name.endsWith(".tmp");
            boolean isNestedTemp=(name.startsWith("toast-icons-") || name.startsWith("toast-wall-")) && name.endsWith(".zip");
            if((isLegacyTemp || isNestedTemp) && f.lastModified()<cutoff) {
                f.delete();
            }
        }
    }

    static void deleteQuietly(Context context,Uri uri) {
        try { DocumentsContract.deleteDocument(context.getContentResolver(),uri); }
        catch(Exception ignored) {}
    }

    private static KeyStore signingStore() throws Exception {
        try {
            KeyStore store=KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if(!store.containsAlias(KEY)) {
                Calendar cal=Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR,-1);
                Date notBefore=cal.getTime();
                cal=Calendar.getInstance();
                cal.add(Calendar.YEAR,30);
                Date notAfter=cal.getTime();
                KeyPairGenerator generator=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_RSA,"AndroidKeyStore");
                generator.initialize(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_SIGN)
                        .setCertificateSubject(new X500Principal("CN="+Product.PREFIX+"-custom, O=Toast Icon Pack"))
                        .setCertificateSerialNumber(new BigInteger(64,new SecureRandom()).abs().add(BigInteger.ONE))
                        .setCertificateNotBefore(notBefore)
                        .setCertificateNotAfter(notAfter)
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .setSignaturePaddings(KeyProperties.SIGNATURE_PADDING_RSA_PKCS1)
                        .setKeySize(2048).build());
                generator.generateKeyPair();
            }
            java.security.Key key=store.getKey(KEY,null);
            Certificate cert=store.getCertificate(KEY);
            if(!(key instanceof PrivateKey) || cert==null) {
                throw new IOException("本机签名密钥损坏或不可用，请在系统设置中清除应用数据后重试");
            }
            return store;
        } catch(IOException e) {
            throw e;
        } catch(Exception e) {
            throw new IOException("本机签名密钥初始化或读取失败，请清除应用数据或重启设备后重试",e);
        }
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
        File tmp=File.createTempFile("toast-custom-", ".tmp",tempDir(context.getCacheDir()));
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
            CustomUiApps.supplementChoices(context,labels,safeChoices==null?null:safeChoices.keySet());
            PackWriter.RegionRenderer regionRenderer=(baseId,baseStream,badge,selKey,transform,out)->{
                android.graphics.Bitmap base=android.graphics.BitmapFactory.decodeStream(baseStream);
                if(base==null) throw new IOException("地区系列底图损坏，请重新安装图标包");
                android.graphics.Bitmap styled=null;
                android.graphics.Bitmap badged=null;
                try {
                    IconTone.Profile p=(transform instanceof IconTone.Profile)?(IconTone.Profile)transform:null;
                    IconTone active=p==null?null:p.resolve(selKey);
                    IconBackdrop bg=p==null?null:p.resolveBackdrop(selKey);
                    styled=IconTone.applyBitmap(base,active,bg,IconTone.CUSTOM_PACK_SIZE);
                    badged=RegionBadge.apply(styled,badge);
                    if(!badged.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))
                        throw new IOException("地区铭牌合成失败，请检查存储空间");
                } finally {
                    if(badged!=null && badged!=styled) badged.recycle();
                    if(styled!=null && styled!=base) styled.recycle();
                    base.recycle();
                }
            };
            int iconCount=new PackWriter(labels).build(context.getApplicationInfo().sourceDir,tmp,useOriginals,
                    seriesOverrides,safeChoices,labels.entries.keySet(),progress,IconTone.Profile.forCustomExport(tone),
                    LocalIcons.directory(context),cancelled,deviceOnly,regionRenderer);
            if(cancelled!=null && cancelled.get()) throw new InterruptedIOException("已取消导出");
            progress.accept("正在使用本机密钥签名并保存");
            try(OutputStream out=new BufferedOutputStream(destination,131072)) {
                ApkV2Signer.sign(tmp,out,(PrivateKey)store.getKey(KEY,null),store.getCertificate(KEY).getEncoded(),
                        ()->cancelled!=null && cancelled.get());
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
        File tmpSigned=File.createTempFile("toast-signed-",".tmp",parent!=null?parent:tempDir(context.getCacheDir()));
        boolean moved=false;
        try {
            int count;
            try(java.io.FileOutputStream dest=new java.io.FileOutputStream(tmpSigned)) {
                count=buildAndSign(context,dest,deviceOnly,smartisanFirst,seriesOverrides,choices,tone,onProgress,cancelled);
            }
            if(tmpSigned.renameTo(destination)) {
                moved=true;
            } else {
                File copyFallback=File.createTempFile("toast-copy-",".tmp",parent!=null?parent:tempDir(context.getCacheDir()));
                try {
                    try(java.io.FileInputStream in=new java.io.FileInputStream(tmpSigned);
                        java.io.FileOutputStream out=new java.io.FileOutputStream(copyFallback)) {
                        byte[] buf=new byte[65536];
                        int n;
                        while((n=in.read(buf))!=-1) out.write(buf,0,n);
                    }
                    if(copyFallback.renameTo(destination)) {
                        moved=true;
                    } else {
                        try(java.io.FileInputStream in=new java.io.FileInputStream(copyFallback);
                            java.io.FileOutputStream out=new java.io.FileOutputStream(destination)) {
                            byte[] buf=new byte[65536];
                            int n;
                            while((n=in.read(buf))!=-1) out.write(buf,0,n);
                        }
                        moved=true;
                    }
                } finally {
                    if(copyFallback.exists()) copyFallback.delete();
                }
            }
            return count;
        } finally {
            if(tmpSigned.exists()) tmpSigned.delete();
        }
    }
}
