package com.alice.toast;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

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
            if(e.auto) selected.add(e.id);
        }
        filter=selected.isEmpty()?2:0;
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
        TextView tip=a.text("默认勾选仅按包名匹配的入口。已有图标但没生效？在「全部」里勾选。只导出勾选项。",13,MUTED,false);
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
    private void preview() {
        try {
            JSONArray entries=new JSONArray();
            for(Entry e:all) if(selected.contains(e.id)) {
                ComponentName c=ComponentName.unflattenFromString(e.id);
                entries.put(new JSONObject().put("应用",e.label).put("包名",c.getPackageName())
                        .put("启动类",c.getClassName()).put("版本",version(c.getPackageName()))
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
            TextView note=a.text("可只保存文件。选择邮件反馈时，请在邮箱中确认发送给 "+EMAIL+"。",13,MUTED,false);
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
            file.setOnClickListener(v->save(report));
            actions.addView(file,new LinearLayout.LayoutParams(0,-1,1));
            actions.addView(new Space(a),a.dp(8),1);
            TextView email=a.button("邮件反馈",true);
            email.setOnClickListener(v->mail(report,entries.length()));
            actions.addView(email,new LinearLayout.LayoutParams(0,-1,1));
            page.addView(actions,a.spaced(50,8));
            preview.setContentView(page);
            preview.show();
        } catch(JSONException e) {a.message("生成反馈失败，请返回重试");}
    }

    private void mail(String report,int size) {
        String title="吐司图标适配反馈（"+size+" 个入口）";
        if(report.length()<48000) {
            Intent send=new Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"+EMAIL))
                    .putExtra(Intent.EXTRA_EMAIL,new String[]{EMAIL})
                    .putExtra(Intent.EXTRA_SUBJECT,title).putExtra(Intent.EXTRA_TEXT,report);
            try {a.startActivity(send);return;}
            catch(ActivityNotFoundException | SecurityException ignored) {}
        }
        new AlertDialog.Builder(a).setTitle("请改用文件反馈")
                .setMessage((report.length()>=48000?"反馈较长，邮件正文可能被截断。":"未能打开邮箱应用。")
                        +"可保存 JSON 文件，作为附件发给 "+EMAIL+"。")
                .setPositiveButton("导出文件",(d,i)->save(report)).setNegativeButton("取消",null).show();
    }

    private void save(String report) {
        // Only a random private filename crosses activity recreation, never the whole report.
        try {
            File file=File.createTempFile("feedback-",".json",a.getCacheDir());
            pending=file.getName();
            try(OutputStream out=new FileOutputStream(file)) {
                out.write(report.getBytes(StandardCharsets.UTF_8));
            }
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE,"toast-feedback.json");
            a.startActivityForResult(save,SAVE);
        } catch(IOException | ActivityNotFoundException | SecurityException e) {
            if(pending!=null) new File(a.getCacheDir(),pending).delete();
            pending=null;
            a.message("无法创建反馈文件，请检查存储空间和系统文件管理");
        }
    }
    boolean result(int request,int result,Intent data) {
        if(request!=SAVE) return false;
        if(pending==null) return true;
        File file=new File(a.getCacheDir(),pending);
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
            a.runOnUiThread(()->a.message("反馈文件已保存，可以分享给维护者"));
        },"toast-feedback").start();
        return true;
    }
}
