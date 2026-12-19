package com.alice.toast;

import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.*;
import java.io.*;
import java.util.Arrays;
import org.json.JSONObject;

/** Private dialog for a download explicitly requested from the version prompt. */
public final class UpdateActivity extends Activity {
    private static final Object LOCK=new Object();
    private final UpdateFile transfer=new UpdateFile();
    private TextView status;
    private ProgressBar progress;
    private Button action;
    private Thread worker;
    private boolean resumed,waiting;
    private File ready;

    static void start(Activity a,JSONObject data) {
        a.startActivity(new Intent(a,UpdateActivity.class)
            .putExtra("url",data.optString("apkUrl")).putExtra("hash",data.optString("sha256"))
            .putExtra("size",data.optLong("apkSize")).putExtra("code",data.optInt("versionCode"))
            .putExtra("version",data.optString("version")));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setFinishOnTouchOutside(false);
        setTitle("更新到 "+getIntent().getStringExtra("version"));
        LinearLayout box=new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(20*getResources().getDisplayMetrics().density);
        box.setPadding(pad,pad,pad,pad/2);
        status=new TextView(this);
        box.addView(status);
        progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        box.addView(progress,-1,pad*2);
        LinearLayout buttons=new LinearLayout(this);
        buttons.setGravity(Gravity.END);
        Button cancel=new Button(this);
        cancel.setText("取消");
        cancel.setOnClickListener(v->finish());
        buttons.addView(cancel);
        action=new Button(this);
        buttons.addView(action);
        box.addView(buttons,-1,-2);
        setContentView(box);
        begin();
    }

    private void begin() {
        action.setVisibility(Button.GONE);
        progress.setVisibility(ProgressBar.VISIBLE);
        status.setText("正在连接下载源…");
        worker=new Thread(()->{
            try {
                File file;
                synchronized(LOCK) {
                    if(Thread.currentThread().isInterrupted()) return;
                    file=download();
                }
                runOnUiThread(()->{
                    if(isFinishing() || isDestroyed()) return;
                    ready=file;
                    if(resumed) install();
                });
            } catch(SecurityException e) {
                failed("安装包校验失败，已清理损坏缓存。请重试下载或重新检查更新。",true);
            } catch(Exception e) {
                failed("下载中断，请检查网络和存储空间后重试。",true);
            }
        },"toast-apk");
        worker.start();
    }

    private File download() throws Exception {
        Intent args=getIntent();
        String hash=args.getStringExtra("hash");
        long size=args.getLongExtra("size",0);
        File dir=UpdateProvider.directory(this);
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
        File partial=new File(dir,hash+".part"), apk=new File(dir,hash+".apk");
        File[] cached=dir.listFiles();
        if(cached!=null) for(File f:cached) if(!f.equals(partial) && !f.equals(apk)) f.delete();
        if(apk.exists()) {
            try {
                UpdateFile.verify(apk,size,hash);
            } catch(SecurityException corrupted) {
                apk.delete();
            }
        }
        if(!apk.exists()) {
            transfer.receive(args.getStringExtra("url"),partial,size,value->runOnUiThread(()->{
                if(isFinishing() || isDestroyed()) return;
                status.setText("正在下载  "+value+"%");
                progress.setProgress(value);
            }));
        }
        runOnUiThread(()->{
            if(!isFinishing() && !isDestroyed()) status.setText("正在校验安装包…");
        });
        File file=apk.exists()?apk:partial;
        UpdateFile.verify(file,size,hash);
        // PackageManager needs an .apk path to parse the archive.
        if(file.equals(partial) && !partial.renameTo(apk)) throw new IOException();
        PackageManager pm=getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo current=pm.getPackageInfo(getPackageName(),flags);
        PackageInfo next=pm.getPackageArchiveInfo(apk.getPath(),flags);
        if(next==null || !getPackageName().equals(next.packageName)
            || !args.getStringExtra("version").equals(next.versionName)
            || code(next)!=args.getIntExtra("code",0) || code(next)<=code(current)
            || signers(current).length==0 || !Arrays.equals(signers(current),signers(next))) {
            apk.delete();
            throw new SecurityException();
        }
        return apk;
    }

    private static long code(PackageInfo p) {
        return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;
    }

    private static Signature[] signers(PackageInfo p) {
        if(Build.VERSION.SDK_INT<28) return p.signatures==null?new Signature[0]:p.signatures;
        return p.signingInfo==null?new Signature[0]:p.signingInfo.getApkContentsSigners();
    }

    private void failed(String text,boolean retry) {
        runOnUiThread(()->{
            if(isFinishing() || isDestroyed()) return;
            status.setText(text);
            progress.setVisibility(ProgressBar.GONE);
            if(retry) {
                action.setText("重试");
                action.setVisibility(Button.VISIBLE);
                action.setOnClickListener(v->begin());
            }
        });
    }

    private void install() {
        progress.setVisibility(ProgressBar.GONE);
        if(!getPackageManager().canRequestPackageInstalls()) {
            status.setText("安装包已校验。请允许此应用安装未知应用，返回后由系统确认安装。");
            action.setText("去设置");
            action.setVisibility(Button.VISIBLE);
            action.setOnClickListener(v->{
                try {
                    waiting=true;
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:"+getPackageName())));
                } catch(ActivityNotFoundException | SecurityException e) {
                    waiting=false;
                    status.setText("请在系统设置中为本应用开启「安装未知应用」，再返回。");
                }
            });
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW)
                .setDataAndType(UpdateProvider.uri(this,ready),UpdateProvider.TYPE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            finish();
        } catch(ActivityNotFoundException | SecurityException e) {
            failed("无法打开安装界面，请检查系统安装器是否可用。",true);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed=true;
        if(ready!=null && (!waiting || getPackageManager().canRequestPackageInstalls())) install();
        waiting=false;
    }

    @Override protected void onPause() {resumed=false; super.onPause();}

    @Override protected void onDestroy() {
        if(worker!=null && worker.isAlive()) {
            worker.interrupt();
            new Thread(transfer::disconnect,"toast-cancel").start();
        }
        super.onDestroy();
    }
}
