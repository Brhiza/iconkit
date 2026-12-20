package com.alice.toast;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

public final class Updates extends BroadcastReceiver {
    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("updates",Context.MODE_PRIVATE);
    }

    static IntentSender chosen(Context context) {
        Intent intent=new Intent(context,Updates.class);
        return PendingIntent.getBroadcast(context,0,intent,PendingIntent.FLAG_IMMUTABLE).getIntentSender();
    }

    @Override public void onReceive(Context context,Intent intent) {
        requested(context);
    }

    private static int versionCode(PackageInfo info) {
        return (int)(android.os.Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode);
    }

    static void requested(Context context) {
        prefs(context).edit().putInt("pending",versionCode(installed(context))).apply();
    }

    private static PackageInfo installed(Context context) {
        try {
            return context.getPackageManager().getPackageInfo(context.getPackageName(),0);
        } catch(PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    static final class Screen {
        private final MainActivity a;
        private final SharedPreferences p;
        private final PackageInfo local;
        private final String id;
        private boolean active, checking, manual;
        private Runnable result;

        Screen(MainActivity activity,String appId) {
            a=activity;
            id=appId;
            local=installed(a);
            p=prefs(a);
            if(pending()<versionCode(local) && pending()>0) p.edit().remove("pending").apply();
        }

        private int pending() { return p.getInt("pending",0); }
        private boolean automatic() { return p.getBoolean("auto",false); }
        String versionName() { return local.versionName==null?String.valueOf(versionCode(local)):local.versionName; }
        boolean isAutomatic() { return automatic(); }
        void setAutomatic(boolean on) { p.edit().putBoolean("auto",on).apply(); }
        boolean hasPending() { return pending()>0; }
        void setPending(boolean on) { p.edit().putInt("pending",on?versionCode(local):0).apply(); }
        void checkManual() { check(true); }

        void resume(boolean library) {
            active=true;
            if(result!=null) {
                Runnable task=result;
                result=null;
                task.run();
            } else if(library && !checking && UpdatePolicy.due(automatic(),pending(),versionCode(local),
                       p.getLong("last",0),System.currentTimeMillis())) check(false);
        }

        void pause() { active=false; }

        void settings() {
            LinearLayout box=a.layout(true);
            box.setPadding(a.dp(22),a.dp(10),a.dp(22),0);
            Switch auto=new Switch(a);
            auto.setText("自动检查更新");
            auto.setMinHeight(a.dp(48));
            auto.setChecked(automatic());
            auto.setOnCheckedChangeListener((v,on)->p.edit().putBoolean("auto",on).apply());
            box.addView(auto,-1,-2);
            TextView hint=a.text("打开图标包时，每 24 小时最多联网检查一次。下载和安装由你确认。",14,MainActivity.MUTED,false);
            hint.setSingleLine(false);
            box.addView(hint,-1,-2);
            if(pending()>0) {
                Switch once=new Switch(a);
                once.setText("适配反馈后提醒一次");
                once.setMinHeight(a.dp(48));
                once.setChecked(true);
                once.setOnCheckedChangeListener((v,on)->p.edit().putInt("pending",on?versionCode(local):0).apply());
                box.addView(once,-1,-2);
            }
            ScrollView scroll=new ScrollView(a);
            scroll.addView(box);
            new AlertDialog.Builder(a).setTitle("当前版本 "+local.versionName).setView(scroll)
                    .setNegativeButton("关闭",null).setPositiveButton("检查更新",(d,i)->check(true)).show();
        }

        private void check(boolean user) {
            if(user) {manual=true; a.message("正在检查更新…");}
            if(checking) return;
            checking=true;
            new Thread(()->{
                JSONObject data;
                try { data=fetch(id,a.getPackageName()); }
                catch(Exception e) { data=null; }
                JSONObject response=data;
                a.runOnUiThread(()->{
                    if(a.isFinishing() || a.isDestroyed()) return;
                    if(active) finish(response);
                    else result=()->finish(response);
                });
            },"toast-updates").start();
        }

        private void finish(JSONObject data) {
            boolean user=manual;
            manual=checking=false;
            if(data==null) {
                if(user) a.message("检查失败，请检查网络或稍后重试");
                return;
            }
            // Only record cooldown timestamp after a valid response so offline failures retry next open.
            p.edit().putLong("last",System.currentTimeMillis()).apply();
            int code=data.optInt("versionCode",0);
            int installedCode=versionCode(local);
            if(code<=installedCode) {
                if(user) a.message(code==0?"暂无正式版":"暂无更新，当前版本 "+local.versionName);
                return;
            }
            if(!user && !UpdatePolicy.notify(installedCode,code,automatic(),pending(),p.getInt("shown",0))) return;
            String notes=data.optString("releaseNotes","");
            new AlertDialog.Builder(a).setTitle("发现新版本 "+data.optString("version"))
                .setMessage(notes).setNegativeButton("稍后",null)
                .setPositiveButton("下载更新 · "+((data.optLong("apkSize")+1048575)/1048576)+" MB",
                    (d,i)->UpdateActivity.start(a,data)).show();
            p.edit().putInt("shown",code).remove("pending").apply();
        }
    }

    private static boolean localPreview() { return Product.DEVELOPMENT; }

    static JSONObject fetch(String id,String pkg) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL(UpdatePolicy.endpoint(id)+"latest.json").openConnection();
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(6000);
        c.setReadTimeout(8000);
        c.setRequestProperty("Accept","application/json");
        try {
            int status=c.getResponseCode();
            if(status==404 && localPreview()) return new JSONObject();
            if(status!=200 || c.getContentType()==null || !c.getContentType().startsWith("application/json"))
                throw new IOException();
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] block=new byte[4096];
                for(int n;(n=in.read(block))!=-1;) {
                    if(out.size()+n>65536) throw new IOException();
                    out.write(block,0,n);
                }
                JSONObject d=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
                if(!Integer.valueOf(1).equals(d.get("schemaVersion")) || !"latest".equals(d.getString("channel"))
                    || !"android".equals(d.getString("platform")) || !(d.get("versionCode") instanceof Integer)
                    || !(d.get("apkSize") instanceof Integer)
                    || !UpdateFile.metadata(d.getLong("apkSize"),d.getString("sha256"))
                    || !UpdatePolicy.valid(id,pkg,d.getString("appId"),d.getString("packageName"),
                        d.getString("version"),d.getString("fileName"),d.getString("apkUrl"),d.getInt("versionCode")))
                    throw new IOException();
                return d;
            }
        } finally { c.disconnect(); }
    }
}
