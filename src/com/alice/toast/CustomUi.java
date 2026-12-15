package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.*;
import static com.alice.toast.MainActivity.*;
import static com.alice.toast.CustomUiApps.Entry;

/** Local configuration. A desktop sees the new mapping only after selecting the exported APK. */
final class CustomUi {
    private static final int CREATE=361;
    private static final String SMART="prefer_original";
    private static final String[] FILTERS={"全部","待适配","已自选","按包名"};
    private static final ExportJob job=new ExportJob();
    private final MainActivity a;
    private final Feedback feedback;
    private final SharedPreferences prefs;
    private static final int IMPORT_IMAGE=7314;
    private final IconSources sources;
    private final Map<String,String> choices=new TreeMap<>();
    private final LinearLayout page,filters;
    private final TextView export,empty,caption,toneButton;
    private IconTone tone;
    private final EditText search;
    private final Switch prefer;
    private final ListView list;
    private final Rows adapter=new Rows();
    private final List<Entry> visible=new ArrayList<>();
    private CustomUiApps apps;
    private String target, targetLabel;
    private int filter;
    private boolean active;
    private boolean loading;

    CustomUi(MainActivity activity,Bundle state) {
        a=activity;
        sources=new IconSources(a);
        feedback=new Feedback(a,choices,state);
        prefs=a.getSharedPreferences("personal_pack",Context.MODE_PRIVATE);
        prefs.getAll().forEach((key,value)->{
            if(value instanceof String && key.contains("/")) choices.put(key,(String)value);
        });
        page=a.layout(true);
        page.setFocusableInTouchMode(true);
        page.setPadding(a.dp(16),a.dp(4),a.dp(16),a.dp(8));
        LinearLayout header=a.layout(false);
        TextView back=a.button("返回",false);
        back.setOnClickListener(v->back());
        header.addView(back,-2,a.dp(44));
        TextView title=a.text("自选适配",19,INK,true);
        title.setGravity(Gravity.CENTER);
        header.addView(title,a.stretch());
        TextView help=a.button("说明",false);
        help.setOnClickListener(v->guide());
        header.addView(help,-2,a.dp(44));
        page.addView(header,-1,a.dp(56));

        prefer=new Switch(a);
        prefer.setText("优先使用锤子原版");
        prefer.setTextColor(INK);
        prefer.setTextSize(16);
        prefer.setChecked(prefs.getBoolean(SMART,false));
        prefer.setOnCheckedChangeListener((v,checked)->{
            prefs.edit().putBoolean(SMART,checked).apply();
            refresh();
        });
        tone=IconTone.load(prefs);
        toneButton=a.button(tone.isDefault()?"滤镜":"滤镜 · 已调",false);
        toneButton.setOnClickListener(v->{
            hideKeyboard();
            new ToneDialog(a,tone,selected->{
                tone=selected;
                tone.save(prefs);
                toneButton.setText(tone.isDefault()?"滤镜":"滤镜 · 已调");
                refresh();
            });
        });
        LinearLayout style=a.layout(false);
        style.addView(prefer,a.stretch());
        LinearLayout.LayoutParams styleSize=new LinearLayout.LayoutParams(-2,a.dp(40));
        styleSize.leftMargin=a.dp(10);
        style.addView(toneButton,styleSize);
        page.addView(style,-1,a.dp(50));
        caption=a.text("",12,MUTED,false);
        caption.setSingleLine(false);
        page.addView(caption,-1,-2);
        search=a.search("搜索手机应用、包名或启动类");
        search.setBackground(a.round(WHITE,15));
        page.addView(search,a.spaced(46,8));
        filters=a.layout(false);
        for(int i=0;i<FILTERS.length;i++) {
            int index=i;
            TextView b=a.button(FILTERS[i],false);
            b.setTextSize(13);
            b.setPadding(0,0,0,0);
            b.setOnClickListener(v->{
                hideKeyboard();
                filter=index;
                refresh();
                listTop();
            });
            filters.addView(b,new LinearLayout.LayoutParams(0,a.dp(39),1));
        }
        page.addView(filters,-1,a.dp(52));
        list=new ListView(a);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setOnItemClickListener((parent,v,pos,id)->{
            if(job.busy) return;
            Entry app=visible.get(pos);
            hideKeyboard();
            if(apps.stale.contains(app.id)) { a.message("请先重新安装此应用"); return; }
            sources.sources(app.id,()->{
                select(app);
                a.showLibrary(page,targetLabel,false);
            },()->pickImage(app),bitmap->{
                select(app);
                confirmLocal(bitmap,app.id);
            });
        });
        empty=a.text("正在读取手机应用…",14,MUTED,false);
        empty.setSingleLine(false);
        empty.setGravity(Gravity.CENTER);
        page.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        page.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        list.setEmptyView(empty);
        export=a.button("导出个性版 APK",true);
        export.setOnClickListener(v->requestFile());
        LinearLayout actions=a.layout(false);
        TextView report=a.button("适配反馈",false);
        report.setOnClickListener(v->{hideKeyboard();feedback.show(apps,prefer.isChecked());});
        actions.addView(report,-2,a.dp(50));
        LinearLayout.LayoutParams exportSize=new LinearLayout.LayoutParams(0,-1,1);
        exportSize.leftMargin=a.dp(8);
        actions.addView(export,exportSize);
        page.addView(actions,a.spaced(50,6));
        page.addOnLayoutChangeListener((v,l,t,r,b,x,y,z,w)->{
            int display=b-t<a.dp(360) && search.hasFocus()?View.GONE:View.VISIBLE;
            caption.setVisibility(b-t<a.dp(360)?View.GONE:View.VISIBLE);
            style.setVisibility(display);
            actions.setVisibility(display);
        });
        if(state!=null) {
            filter=state.getInt("filter");
            search.setText(state.getString("app_search",""));
        }
        a.watch(search,()->{refresh();listTop();});
    }

    private void listTop() { list.setSelection(0); }

    void show() {
        boolean returning=active;
        active=true;
        target=targetLabel=null;
        a.showPage(page);
        job.listener=this;
        updateProgress();
        if(loading || (returning && apps!=null)) { refresh(); return; }
        loading=true;
        apps=null;
        visible.clear();
        adapter.notifyDataSetChanged();
        empty.setText("正在核对本机启动入口…");
        Context ctx=a.getApplicationContext();
        Set<String> ids=new HashSet<>(choices.keySet());
        new Thread(()->{
            try {
                CustomUiApps result=new CustomUiApps(ctx,ids);
                a.runOnUiThread(()->{
                    if(a.isDestroyed()) return;
                    loading=false;
                    apps=result;
                    refresh();
                });
            } catch(Exception ex) {
                a.runOnUiThread(()->{
                    loading=false;
                    empty.setText("应用列表读取失败，请返回重试");
                });
            }
        },"toast-launchers").start();
    }

    private void refresh() {
        if(apps==null) return;
        String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        visible.clear();
        int pending=0, automatic=0;
        for(Entry app:apps.entries) {
            boolean saved=choices.containsKey(app.id);
            boolean needs=!saved && app.toast==null;
            if(needs) pending++;
            boolean byPackage=app.auto && !saved;
            if(byPackage) automatic++;
            if(filter==1 && !needs || filter==2 && !saved || filter==3 && !byPackage) continue;
            if(app.keywords.contains(q)) visible.add(app);
        }
        int[] counts={apps.entries.size(),pending,choices.size(),automatic};
        for(int i=0;i<FILTERS.length;i++) {
            TextView button=(TextView)filters.getChildAt(i);
            button.setText(FILTERS[i]+" "+counts[i]);
            button.setTextColor(i==filter?WHITE:MUTED);
            button.setBackground(a.round(i==filter?INK:MILK,19));
        }
        caption.setText(filter==3 || automatic>0
                ? "主包缺少 "+automatic+" 个精确入口。可反馈，或导出个性版并在桌面选用。"
                : prefer.isChecked()?"自选优先 · "+COPYRIGHT:"点选应用更换图标，再导出并安装个性版。");
        empty.setText(!q.isEmpty()?"没有找到应用，试试其他关键词":
                filter==3?"没有需要按包名补齐的入口":
                filter==2?"还没有自选图标，先去「全部」选择应用":
                filter==1?"当前可见的应用均有匹配图标":"没有可见的应用入口");
        adapter.notifyDataSetChanged();
    }

    void preview(ImageView image,String key) {
        image.setColorFilter(key!=null && key.startsWith("t/")?tone.filter:null);
    }

    boolean choosing() { return target!=null; }

    void save(String key) {
        if(target==null || job.busy) return;
        String previous=choices.get(target);
        if(!prefs.edit().putString(target,key).commit()) {
            LocalIcons.remove(a,key);
            a.message("无法保存自选图标，请检查存储空间");
            return;
        }
        choices.put(target,key);
        if(!key.equals(previous)) LocalIcons.remove(a,previous);
        a.message("已保存，导出并安装个性版后生效");
        show();
    }

    private void select(Entry app) {
        target=app.id;
        targetLabel=app.label;
    }

    private void pickImage(Entry app) {
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try {
            a.startActivityForResult(picker,IMPORT_IMAGE);
            select(app);
        } catch(ActivityNotFoundException e) { a.message("未找到系统文件选择器"); }
    }

    private void confirmLocal(android.graphics.Bitmap bitmap,String entry) {
        if(job.busy || !entry.equals(target)) return;
        ImageView preview=new ImageView(a);
        preview.setImageBitmap(bitmap);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        preview.setPadding(a.dp(60),a.dp(18),a.dp(60),a.dp(18));
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(a.dp(220));
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("为 "+targetLabel+" 使用此图标")
                .setView(preview).setNegativeButton("取消",null)
                .setPositiveButton("保存图标",(d,i)->{
                    if(!entry.equals(target) || job.busy) return;
                    long count=choices.values().stream().filter(key->key.startsWith("u/")).count();
                    String current=choices.get(entry);
                    if(count>=PackWriter.LOCAL_ICON_LIMIT && (current==null || !current.startsWith("u/"))) {
                        a.message("个性版最多使用 "+PackWriter.LOCAL_ICON_LIMIT+" 枚本地图标，请先移除一枚");
                        return;
                    }
                    try { save(LocalIcons.store(a,bitmap)); }
                    catch(java.io.IOException e) { a.message("保存图标失败，请检查存储空间"); }
                }).create();
        dialog.setOnDismissListener(d->{if(entry.equals(target)) show();});
        dialog.show();
    }

    boolean back() {
        if(!active) return false;
        if(choosing()) {show();return true;}
        if(job.busy) {a.message("正在导出，请稍候");return true;}
        hideKeyboard();
        active=false;
        detach();
        a.showLibrary(page,null,false);
        return true;
    }

    private void hideKeyboard() {
        a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(page.getWindowToken(),0);
        page.requestFocus();
    }

    void restore(Bundle state) {
        show();
        target=state.getString("target");
        targetLabel=state.getString("targetLabel");
        if(choosing()) a.showLibrary(page,targetLabel,true);
    }

    void saveState(Bundle out) {
        feedback.saveState(out);
        out.putString("target",target);
        out.putString("targetLabel",targetLabel);
        out.putBoolean("custom",active);
        out.putString("app_search",search.getText().toString());
        out.putInt("filter",filter);
    }

    void detach() {
        if(job.listener==this) job.listener=null;
    }

    private void guide() {
        new AlertDialog.Builder(a).setTitle("自选适配")
            .setMessage("图标未生效时，点「适配反馈」。按包名推断的入口会自动勾选，其他应用可在「全部」勾选。预览后可保存文件或发送邮件。\n\n只改一枚图标时，在支持的桌面长按应用并从吐司选图，只需安装主包。\n\n「按包名」列出已自动匹配图标的本机入口。无需手选，直接导出即可。重新进入此页可刷新列表。「待适配」列出仍未匹配的入口。点选后可使用图库、通用物件、锤子原版或收藏。自选图标优先于整套设置。\n\n导出后手动安装个性版，再到桌面选择「吐司 · 自选」。修改后重新导出并覆盖安装。若曾卸载主包导致签名变化，请先卸载旧个性版。\n\n"+COPYRIGHT+"。")
            .setPositiveButton("知道了",null).show();
    }

    private final class Rows extends BaseAdapter {
        public int getCount() {return visible.size();}
        public Entry getItem(int position) {return visible.get(position);}
        public long getItemId(int position) {return position;}
        public View getView(int position,View recycled,ViewGroup parent) {
            LinearLayout row=(LinearLayout)recycled;
            if(row==null) {
                row=a.layout(false);
                row.setPadding(0,a.dp(8),0,a.dp(8));
                row.addView(new ImageView(a),a.dp(44),a.dp(44));
                LinearLayout text=a.layout(true);
                text.setPadding(a.dp(10),0,a.dp(4),0);
                text.addView(a.text("",15,INK,true));
                text.addView(a.text("",11,MUTED,false));
                text.addView(a.text("",11,ACCENT,false));
                row.addView(text,a.stretch());
                TextView remove=a.button("移除",false);
                remove.setFocusable(false);
                row.addView(remove,-2,a.dp(44));
            }
            Entry app=getItem(position);
            boolean saved=choices.containsKey(app.id);
            String key=saved?choices.get(app.id):app.key(prefer.isChecked());
            ImageView image=(ImageView)row.getChildAt(0);
            a.bindImage(image,key);
            preview(image,key);
            if(key==null) {
                image.setImageResource(android.R.drawable.ic_input_add);
                image.setBackground(a.round(CREAM,12));
            } else image.setBackground(null);
            LinearLayout names=(LinearLayout)row.getChildAt(1);
            ((TextView)names.getChildAt(0)).setText(app.label);
            TextView id=(TextView)names.getChildAt(1);
            id.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
            id.setText(app.id);
            String info=key==null?"待适配":
                    (saved?"已自选 · ":app.auto?"按包名 · ":"")+(key.startsWith("s/")?"锤子原版":key.startsWith("u/")?"本地图标":"吐司原创");
            ((TextView)names.getChildAt(2)).setText(info);
            TextView remove=(TextView)row.getChildAt(2);
            remove.setVisibility(saved?View.VISIBLE:View.GONE);
            remove.setOnClickListener(v->{
                if(job.busy) return;
                if(!prefs.edit().remove(app.id).commit()) {
                    a.message("移除失败，请检查存储空间");
                    return;
                }
                LocalIcons.remove(a,choices.remove(app.id));
                if(apps.stale.remove(app.id)) apps.entries.remove(app);
                refresh();
            });
            return row;
        }
    }

    private void requestFile() {
        hideKeyboard();
        if(job.busy) return;
        new AlertDialog.Builder(a).setTitle("导出个性版")
                .setMessage((prefer.isChecked()?"锤子原版优先":"吐司原创")+" · 自选 "+choices.size()+" 个入口"+(tone.isDefault()?"":" · 已调滤镜")+"\n\n文件包含自动补齐和自选应用的包名及启动类，建议保存到本机。导出期间请保持应用打开。")
                .setPositiveButton("选择位置",(d,i)->{
                    Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/vnd.android.package-archive")
                            .putExtra(Intent.EXTRA_TITLE,"toast-custom.apk");
                    try {a.startActivityForResult(save,CREATE);}
                    catch(ActivityNotFoundException e) {a.message("找不到系统文件选择器，请启用系统文件管理");}
                }).setNegativeButton("取消",null).show();
    }

    void onResult(int request,int result,Intent data) {
        if(request==IMPORT_IMAGE) {
            Uri uri=data==null?null:data.getData();
            String entry=target;
            if(result==Activity.RESULT_OK && uri!=null && "content".equals(uri.getScheme()) && entry!=null) {
                sources.load(()->{
                    try { return LocalIcons.read(a,uri); }
                    catch(Exception e) { return null; }
                },bitmap->{
                    if(!entry.equals(target)) return;
                    if(bitmap==null) { a.message("无法读取图片，请选择 PNG、JPEG 或 WebP 文件"); show(); }
                    else confirmLocal(bitmap,entry);
                },"无法读取图片");
            } else if(entry!=null) show();
            return;
        }
        if(feedback.result(request,result,data)) return;
        if(request!=CREATE || result!=Activity.RESULT_OK || job.busy) return;
        Uri file=data==null?null:data.getData();
        if(file==null || !"content".equals(file.getScheme())) {
            a.message("保存位置无效，请重新选择本机文件夹");
            return;
        }
        job.start(a.getApplicationContext(),file,prefer.isChecked(),new TreeMap<>(choices),tone);
    }

    private void updateProgress() {
        export.setEnabled(!job.busy);
        prefer.setEnabled(!job.busy);
        toneButton.setEnabled(!job.busy);
        export.setText(job.busy?job.status:"导出个性版 APK");
        if(job.result!=null && !a.isFinishing() && !a.isDestroyed()) {
            new AlertDialog.Builder(a).setTitle(job.failed?"导出失败":"已导出个性版")
                    .setMessage(job.result).setPositiveButton("知道了",null).show();
            job.result=null;
        }
    }

    /** The current activity may rotate or be recreated while the document is written. */
    private static final class ExportJob {
        CustomUi listener;
        boolean busy,failed;
        String status,result;
        final Handler main=new Handler(Looper.getMainLooper());
        void start(Context app,Uri uri,boolean smartisan,Map<String,String> choices,IconTone tone) {
            busy=true;
            status="正在准备图标…";
            notifyUi();
            new Thread(()->{
                try {
                    CustomPack.export(app,uri,smartisan,choices,tone,
                            text->main.post(()->{status=text;notifyUi();}));
                    main.post(()->finish(false,"在文件管理中打开刚保存的 APK，安装后到桌面的图标包设置中选择「吐司 · 自选」。下次更改请重新导出并覆盖安装。"));
                } catch(Exception e) {
                    String detail=e.getMessage();
                    String message=detail!=null && detail.matches("(?s).*[一-鿿].*")?detail:
                            "无法写入个性版，请确认本机存储空间充足，重新选择可写入的文件夹。";
                    main.post(()->finish(true,message));
                }
            },"toast-export").start();
        }
        void notifyUi() {if(listener!=null) listener.updateProgress();}
        void finish(boolean error,String message) {
            busy=false;
            result=message;
            failed=error;
            notifyUi();
        }
    }
}
