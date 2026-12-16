package com.alice.toast;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.alice.toast.CustomUiApps.Entry;
import static com.alice.toast.MainActivity.*;

/** User-selected launcher entries only. No network, screenshot, account or device identifiers. */
final class Feedback {
    private static final int SAVE=362;
    private static final String EMAIL="tusiicon@163.com";
    private final MainActivity a;
    private final Map<String,String> choices;
    private final Set<String> selected=new HashSet<>();
    private final List<Entry> all=new ArrayList<>(), rows=new ArrayList<>();
    private final Rows adapter=new Rows();
    private final TextView[] tabs=new TextView[3];
    private TextView count, toggle;
    private EditText search;
    private ListView list;
    private int filter;
    private String pending;
    private boolean prefer;

    Feedback(MainActivity a,Map<String,String> choices,Bundle state) {
        this.a=a;
        this.choices=choices;
        if(state!=null) pending=state.getString("feedbackFile");
    }

    void saveState(Bundle state) { state.putString("feedbackFile",pending); }

    void show(CustomUiApps apps,boolean original) {
        if(apps==null) { a.message("请等应用列表加载完成"); return; }
        prefer=original;
        all.clear();
        selected.clear();
        for(Entry e:apps.entries) if(!apps.stale.contains(e.id)) {
            all.add(e);
            if(e.auto || e.toast==null) selected.add(e.id);
        }
        filter=2;
        Dialog dialog=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout page=a.layout(true);
        page.setBackgroundColor(MILK);
        page.setPadding(a.dp(14),a.dp(8),a.dp(14),a.dp(10));
        LinearLayout header=a.layout(false);
        TextView back=a.button("返回",false);
        back.setOnClickListener(v->dialog.dismiss());
        header.addView(back,-2,a.dp(42));
        TextView title=a.text("适配反馈",19,INK,true);
        title.setGravity(Gravity.CENTER);
        header.addView(title,a.stretch());
        toggle=a.button("全选",false);
        toggle.setOnClickListener(v->{
            boolean remove=allChecked();
            for(Entry e:rows) if(remove) selected.remove(e.id); else selected.add(e.id);
            update();
        });
        header.addView(toggle,-2,a.dp(42));
        page.addView(header,-1,a.dp(50));
        TextView tip=a.text("默认勾选按包名匹配和待适配的入口。已有图标但没生效？也可手动勾选。只导出勾选项。",13,MUTED,false);
        tip.setSingleLine(false);
        page.addView(tip,a.spaced(-2,8));
        search=a.search("搜索应用名、包名或启动类");
        search.setBackground(a.round(WHITE,14));
        page.addView(search,a.spaced(44,8));
        LinearLayout bar=a.layout(false);
        String[] names={"按包名","待适配","全部"};
        for(int i=0;i<tabs.length;i++) {
            final int f=i;
            tabs[i]=a.button(names[i],false);
            tabs[i].setPadding(0,0,0,0);
            tabs[i].setOnClickListener(v->{ filter=f;refresh(); });
            bar.addView(tabs[i],new LinearLayout.LayoutParams(0,-1,1));
        }
        page.addView(bar,a.spaced(40,8));
        list=new ListView(a);
        list.setDivider(null);
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent,v,i,id)->{
            String key=rows.get(i).id;
            if(!selected.add(key)) selected.remove(key);
            update();
        });
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        TextView empty=a.text("没有符合条件的入口",14,MUTED,false);
        empty.setGravity(Gravity.CENTER);
        page.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        list.setEmptyView(empty);
        count=a.button("",true);
        count.setOnClickListener(v->preview());
        page.addView(count,a.spaced(50,6));
        a.watch(search,this::refresh);
        refresh();
        dialog.setContentView(page);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                |WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.show();
    }

    private boolean allChecked() {
        for(Entry e:rows) if(!selected.contains(e.id)) return false;
        return !rows.isEmpty();
    }
    private void refresh() {
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        rows.clear();
        for(Entry e:all) if((filter==2 || (filter==0?e.auto:e.toast==null)) && e.keywords.contains(q)) rows.add(e);
        for(int i=0;i<tabs.length;i++) {
            tabs[i].setTextColor(i==filter?WHITE:MUTED);
            tabs[i].setBackground(a.round(i==filter?INK:MILK,18));
        }
        update();
        list.setSelection(0);
    }
    private void update() {
        toggle.setEnabled(!rows.isEmpty());
        toggle.setText(allChecked()?"取消全选":"全选");
        count.setEnabled(!selected.isEmpty());
        count.setAlpha(selected.isEmpty()?0.55f:1);
        count.setText("预览反馈  ·  已选 "+selected.size()+" 项");
        adapter.notifyDataSetChanged();
    }

    private String status(Entry e) {
        return e.auto?"按包名":e.toast==null?"待适配":"已匹配启动类";
    }
    private final class Rows extends BaseAdapter {
        public int getCount(){return rows.size();}
        public Entry getItem(int i){return rows.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View view,ViewGroup parent) {
            Entry e=getItem(i);
            CheckedTextView t=(CheckedTextView)view;
            if(t==null) {
                t=new CheckedTextView(a);
                t.setCheckMarkDrawable(new CheckBox(a).getButtonDrawable());
                t.setTextSize(14);
                t.setTextColor(INK);
                t.setPadding(a.dp(8),a.dp(10),a.dp(6),a.dp(10));
            }
            t.setChecked(selected.contains(e.id));
            t.setBackground(a.round(t.isChecked()?CREAM:MILK,12));
            t.setText(e.label+"  ·  "+status(e)+(choices.containsKey(e.id)?"  ·  已自选":"")+"\n"+e.id);
            return t;
        }
    }

    private String version(String pkg) {
        try {
            android.content.pm.PackageInfo info=a.getPackageManager().getPackageInfo(pkg,0);
            return info.versionName==null?"版本码 "+info.versionCode:info.versionName;
        }
        catch(PackageManager.NameNotFoundException | SecurityException e) {return "未知";}
    }
    // Certificate digests identify an application's signer without exporting the APK.
    private JSONArray signerDigests(String pkg) {
        JSONArray result=new JSONArray();
        try {
            PackageManager pm=a.getPackageManager();
            android.content.pm.PackageInfo info=pm.getPackageInfo(pkg, Build.VERSION.SDK_INT>=28
                    ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES);
            android.content.pm.Signature[] signatures=Build.VERSION.SDK_INT>=28
                    ? (info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()) : info.signatures;
            if(signatures==null) return result;
            ArrayList<String> hashes=new ArrayList<>();
            for(android.content.pm.Signature signature:signatures) {
                byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
                StringBuilder hex=new StringBuilder();
                for(byte b:digest) hex.append(String.format(Locale.ROOT,"%02x",b & 0xff));
                hashes.add(hex.toString());
            }
            Collections.sort(hashes);
            for(String hash:hashes) result.put(hash);
        } catch(PackageManager.NameNotFoundException | RuntimeException | java.security.NoSuchAlgorithmException e) {
            return new JSONArray();
        }
        return result;
    }
    private JSONObject describe(ComponentName component,Entry entry) throws JSONException {
        String pkg=component.getPackageName();
        JSONObject item=new JSONObject().put("应用",entry.label).put("包名",pkg)
                .put("启动类",component.getClassName()).put("版本","未知");
        PackageManager pm=a.getPackageManager();
        try {
            android.content.pm.PackageInfo info=pm.getPackageInfo(pkg,0);
            long code=Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
            item.put("版本码",code).put("版本",info.versionName==null?"版本码 "+code:info.versionName);
            if(info.applicationInfo!=null)
                item.put("应用名称",String.valueOf(info.applicationInfo.loadLabel(pm)));
            android.content.pm.ActivityInfo activity=pm.getActivityInfo(component,0);
            if(activity.targetActivity!=null) item.put("别名目标",activity.targetActivity);
        } catch(PackageManager.NameNotFoundException | RuntimeException ignored) {
            // Retain the queried launcher identity if the app was removed during preview.
        }
        return item;
    }

    private static Drawable launcherIcon(PackageManager pm,ComponentName component,JSONObject item)
            throws PackageManager.NameNotFoundException,JSONException {
        android.content.pm.ActivityInfo info=pm.getActivityInfo(component,0);
        int id=info.getIconResource();
        if(id!=0) {
            try {
                Drawable icon=pm.getResourcesForApplication(info.applicationInfo)
                        .getDrawableForDensity(id,android.util.DisplayMetrics.DENSITY_XXXHIGH,null);
                if(icon!=null) {
                    item.put("图标来源",info.icon!=0?"启动组件资源":"应用资源");
                    return icon;
                }
            } catch(PackageManager.NameNotFoundException | RuntimeException ignored) {
                // Some vendor resources require a system theme.
            }
        }
        item.put("图标来源","系统加载，可能受主题影响");
        return info.loadIcon(pm);
    }

    private void preview() {
        try {
            JSONArray entries=new JSONArray();
            for(Entry e:all) if(selected.contains(e.id)) {
                ComponentName c=ComponentName.unflattenFromString(e.id);
                entries.put(describe(c,e)
                        .put("签名证书SHA256",signerDigests(c.getPackageName()))
                        .put("主包匹配",status(e)).put("主包图标",e.toast)
                        .put("自选方案图标",choices.getOrDefault(e.id,e.key(prefer)))
                        .put("手动指定",choices.containsKey(e.id)));
            }
            String report=new JSONObject().put("吐司版本",version(a.getPackageName()))
                    .put("Android",Build.VERSION.RELEASE).put("品牌",Build.BRAND)
                    .put("入口",entries).toString(2);
            Dialog preview=new Dialog(a,android.R.style.Theme_Material_Light_NoActionBar);
            LinearLayout page=a.layout(true);
            page.setBackgroundColor(MILK);
            page.setPadding(a.dp(14),a.dp(8),a.dp(14),a.dp(10));
            LinearLayout header=a.layout(false);
            TextView back=a.button("返回",false);
            back.setOnClickListener(v->preview.dismiss());
            header.addView(back,-2,a.dp(44));
            TextView title=a.text("反馈预览 · "+entries.length()+" 项",19,INK,true);
            title.setGravity(Gravity.CENTER);
            header.addView(title,a.stretch());
            header.addView(new Space(a),a.dp(55),1);
            page.addView(header,-1,a.dp(50));
            TextView note=a.text("反馈将打包为 ZIP，包含所选入口的应用名称、版本码、别名目标、签名证书摘要及图标。优先读取应用资源，系统回退图可能受主题影响。邮件发送前请检查附件和收件人。选择分享应用或导出成功后，打开图标包会联网检查新版并提醒一次。",13,MUTED,false);
            note.setSingleLine(false);
            page.addView(note,a.spaced(-2,6));
            TextView body=a.text(report,13,INK,false);
            body.setSingleLine(false);
            body.setTextIsSelectable(true);
            body.setPadding(a.dp(12),a.dp(12),a.dp(12),a.dp(12));
            ScrollView scroll=new ScrollView(a);
            scroll.setBackground(a.round(WHITE,14));
            scroll.addView(body);
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-1,0,1);
            size.topMargin=a.dp(10);
            page.addView(scroll,size);
            LinearLayout actions=a.layout(false);
            TextView file=a.button("导出文件",false);
            file.setOnClickListener(v->prepare(report,false,entries.length()));
            actions.addView(file,new LinearLayout.LayoutParams(0,-1,1));
            actions.addView(new Space(a),a.dp(8),1);
            TextView email=a.button("邮件反馈",true);
            email.setOnClickListener(v->prepare(report,true,entries.length()));
            actions.addView(email,new LinearLayout.LayoutParams(0,-1,1));
            page.addView(actions,a.spaced(50,8));
            preview.setContentView(page);
            preview.show();
        } catch(JSONException e) {a.message("生成反馈失败，请返回重试");}
    }

    private void prepare(String report,boolean email,int size) {
        ProgressDialog progress=new ProgressDialog(a);
        progress.setMessage("正在打包反馈和应用图标…");
        progress.setCancelable(false);
        progress.show();
        new Thread(()->{
            File file=null;
            try {
                File dir=FeedbackProvider.directory(a);
                if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("无法创建缓存目录");
                File[] old=dir.listFiles();
                if(old!=null) for(File f:old) if(f.lastModified()<System.currentTimeMillis()-7L*86400000L) f.delete();
                file=File.createTempFile("feedback-",".zip",dir);
                JSONObject data=new JSONObject(report);
                JSONArray items=data.getJSONArray("入口");
                int missing=0;
                try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(file))) {
                    for(int i=0;i<items.length();i++) {
                        JSONObject item=items.getJSONObject(i);
                        ComponentName component=new ComponentName(item.getString("包名"),item.getString("启动类"));
                        String name="icons/"+String.format(Locale.ROOT,"%04d",i+1)+".png";
                        byte[] png=null;
                        try {
                            Drawable icon=launcherIcon(a.getPackageManager(),component,item);
                            if(icon==null) throw new IOException("图标为空");
                            Bitmap bitmap=Bitmap.createBitmap(256,256,Bitmap.Config.ARGB_8888);
                            icon.setBounds(0,0,256,256); icon.draw(new Canvas(bitmap));
                            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                            boolean ok=bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);
                            bitmap.recycle();
                            if(!ok) throw new IOException("无法编码图标");
                            png=bytes.toByteArray();
                        } catch(PackageManager.NameNotFoundException | IOException | RuntimeException e) {
                            item.put("原图标",JSONObject.NULL);
                            item.put("原图标状态","读取失败");
                            missing++;
                        }
                        if(png!=null) {
                            zip.putNextEntry(new ZipEntry(name)); zip.write(png); zip.closeEntry();
                            item.put("原图标",name);
                        }
                    }
                    zip.putNextEntry(new ZipEntry("toast-feedback.json"));
                    zip.write(data.toString(2).getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
                File ready=file; int failures=missing;
                a.runOnUiThread(()->{
                    progress.dismiss();
                    if(failures>0) a.message(failures+" 个入口的原图标读取失败，已在报告中标明");
                    if(email) mail(ready,size); else save(ready);
                });
            } catch(Exception e) {
                if(file!=null) file.delete();
                a.runOnUiThread(()->{progress.dismiss();a.message("反馈打包失败，请检查存储空间后重试");});
            }
        },"toast-feedback-zip").start();
    }

    private void mail(File file,int size) {
        Uri uri=new Uri.Builder().scheme("content").authority(a.getPackageName()+".feedback")
                .appendPath(file.getName()).build();
        Intent send=new Intent(Intent.ACTION_SEND).setType("application/zip")
                .putExtra(Intent.EXTRA_EMAIL,new String[]{EMAIL})
                .putExtra(Intent.EXTRA_SUBJECT,"吐司图标适配反馈（"+size+" 个入口）")
                .putExtra(Intent.EXTRA_TEXT,"适配反馈及所选应用的原图标见附件。")
                .putExtra(Intent.EXTRA_STREAM,uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        send.setClipData(ClipData.newRawUri("反馈附件",uri));
        try {a.startActivity(Intent.createChooser(send,"选择邮箱发送反馈",Updates.chosen(a)));}
        catch(ActivityNotFoundException | SecurityException e) {
            new AlertDialog.Builder(a).setTitle("无法打开分享")
                    .setMessage("请导出 ZIP 文件，再作为附件发送给 "+EMAIL+"。")
                    .setPositiveButton("导出文件",(d,i)->save(file)).setNegativeButton("取消",null).show();
        }
    }

    private void save(File file) {
        try {
            pending=file.getName();
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/zip").putExtra(Intent.EXTRA_TITLE,"toast-feedback.zip");
            a.startActivityForResult(save,SAVE);
        } catch(ActivityNotFoundException | SecurityException e) {
            file.delete(); pending=null;
            a.message("无法创建反馈文件，请检查存储空间和系统文件管理");
        }
    }
    boolean result(int request,int result,Intent data) {
        if(request!=SAVE) return false;
        if(pending==null) return true;
        File file=new File(FeedbackProvider.directory(a),pending);
        pending=null;
        if(result!=Activity.RESULT_OK) {file.delete();return true;}
        Uri dest=data==null?null:data.getData();
        if(dest==null || !"content".equals(dest.getScheme())) {
            file.delete();a.message("保存位置无效，请重新导出");return true;
        }
        new Thread(()->{
            try(InputStream in=new FileInputStream(file);
                OutputStream out=a.getContentResolver().openOutputStream(dest,"wt")) {
                if(out==null) throw new IOException();
                byte[] buf=new byte[8192];
                int n;
                while((n=in.read(buf))!=-1) out.write(buf,0,n);
            } catch(Exception e) {
                a.runOnUiThread(()->a.message("反馈保存失败，请检查空间或改存到本机"));return;
            } finally {file.delete();}
            Updates.requested(a);
            a.runOnUiThread(()->a.message("反馈文件已保存，可以分享给维护者"));
        },"toast-feedback").start();
        return true;
    }
}
