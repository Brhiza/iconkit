package com.alice.toast;

import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.drawable.Drawable;
import android.util.Xml;
import android.view.ViewGroup;
import android.widget.*;
import org.xmlpull.v1.XmlPullParser;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

final class IconSources {
    private final MainActivity a;

    IconSources(MainActivity activity) { a=activity; }

    void pickInstalledPack(String target,Consumer<Bitmap> use) {
        load(()->installedPacks(),packs->choosePack(packs,target,use),"无法读取已安装的图标包");
    }

    void readAppIcon(String target,Consumer<Bitmap> use) {
        load(()->LocalIcons.render(a.getPackageManager().getActivityIcon(
                ComponentName.unflattenFromString(target)),384),use,"无法读取应用原图");
    }

    void sources(String target,Runnable library,Runnable file,Consumer<Bitmap> use) {
        new AlertDialog.Builder(a).setTitle("选择图标来源")
                .setItems(new String[]{"吐司图标库","已安装的图标包","应用原图","导入图片"},(d,i)->{
                    switch(i) {
                        case 0: library.run(); break;
                        case 1: pickInstalledPack(target,use); break;
                        case 2: readAppIcon(target,use); break;
                        case 3: file.run(); break;
                    }
                }).show();
    }

    <T> void load(Callable<T> work,Consumer<T> success,String error) {
        new Thread(()->{
            try {
                T value=work.call();
                a.runOnUiThread(()->{ if(!a.isFinishing() && !a.isDestroyed()) success.accept(value); });
            } catch(Exception e) {
                a.runOnUiThread(()->{ if(!a.isFinishing() && !a.isDestroyed()) a.message(error); });
            }
        },"toast-icon-source").start();
    }

    private Map<String,String> installedPacks() {
        PackageManager pm=a.getPackageManager();
        Map<String,String> packs=new LinkedHashMap<>();
        for(String action:new String[]{"org.adw.ActivityStarter.THEMES","com.novalauncher.THEME",
                "com.teslacoilsw.launcher.THEME","com.anddoes.launcher.THEME","com.gau.go.launcherex.theme"}) {
            for(ResolveInfo info:pm.queryIntentActivities(new Intent(action),0)) {
                String pkg=info.activityInfo.packageName;
                if(!pkg.equals(a.getPackageName()) && !pkg.equals(a.getPackageName()+".custom"))
                    packs.put(pkg,info.activityInfo.applicationInfo.loadLabel(pm).toString());
            }
        }
        return packs;
    }

    private void choosePack(Map<String,String> packs,String target,Consumer<Bitmap> use) {
        if(packs.isEmpty()) { a.message("没有找到可读取的已安装图标包"); return; }
        List<String> ids=new ArrayList<>(packs.keySet());
        ids.sort(Comparator.comparing(packs::get));
        String[] titles=ids.stream().map(packs::get).toArray(String[]::new);
        new AlertDialog.Builder(a).setTitle("已安装的图标包").setItems(titles,(d,i)->
            load(()->new PackIcons(a,ids.get(i),target),icons->browse(titles[i],icons,use),"无法读取此图标包")
        ).show();
    }

    private void browse(String title,PackIcons pack,Consumer<Bitmap> use) {
        if(pack.names.isEmpty()) { a.message("此图标包没有可读取的图标目录"); return; }
        LinearLayout body=a.layout(true);
        EditText search=a.search("搜索图标资源名");
        body.addView(search,-1,a.dp(44));
        GridView grid=new GridView(a);
        int widthDp=Math.max(300,a.getResources().getConfiguration().screenWidthDp-80);
        grid.setNumColumns(Math.max(3,Math.min(7,widthDp/76)));
        int maxH=a.dp(Math.max(220,Math.min(460,a.getResources().getConfiguration().screenHeightDp*48/100)));
        body.addView(grid,-1,maxH);
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(a,android.R.layout.simple_list_item_1) {
            @Override public android.view.View getView(int pos,android.view.View recycled,ViewGroup parent) {
                LinearLayout tile=recycled==null?a.layout(true):(LinearLayout)recycled;
                if(recycled==null) {
                    ImageView image=new ImageView(a);
                    tile.addView(image,-1,a.dp(57));
                    TextView label=a.text("",11,MainActivity.INK,false);
                    label.setGravity(android.view.Gravity.CENTER);
                    tile.addView(label,-1,a.dp(24));
                }
                String name=getItem(pos);
                ImageView image=(ImageView)tile.getChildAt(0);
                ((TextView)tile.getChildAt(1)).setText(name);
                a.loadPackPreview(image,pack,name);
                return tile;
            }
        };
        grid.setAdapter(adapter);
        android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
        Runnable filter=()->{
            String query=search.getText().toString().trim().toLowerCase(Locale.ROOT);
            adapter.setNotifyOnChange(false);
            adapter.clear();
            for(String name:pack.names) if(name.toLowerCase(Locale.ROOT).contains(query)) adapter.add(name);
            adapter.notifyDataSetChanged();
        };
        filter.run();
        a.watch(search,()->{
            handler.removeCallbacks(filter);
            handler.postDelayed(filter,120);
        });
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle(title).setView(body)
                .setNegativeButton("返回",null).create();
        dialog.setOnDismissListener(d->handler.removeCallbacks(filter));
        grid.setOnItemClickListener((p,v,i,id)->{
            String name=adapter.getItem(i);
            dialog.dismiss();
            load(()->pack.bitmap(name,384),use,"无法读取这枚图标");
        });
        dialog.show();
    }

    static final class PackIcons {
        final Resources resources;
        final String pkg;
        final Set<String> names=new LinkedHashSet<>();

        PackIcons(MainActivity a,String pkg,String target) throws Exception {
            this.pkg=pkg;
            resources=a.getPackageManager().getResourcesForApplication(pkg);
            Set<String> collected=new LinkedHashSet<>();
            for(String index:new String[]{"appfilter","drawable"}) {
                int id=resources.getIdentifier(index,"xml",pkg);
                if(id!=0) {
                    try(XmlResourceParser parser=resources.getXml(id)) { read(parser,target,collected); }
                    catch(Exception ignored) {}
                }
                ContextAssets.read(resources,index,(parser)->read(parser,target,collected));
            }
            int icons=resources.getIdentifier("icon_pack","array",pkg);
            if(icons!=0) {
                try { for(String name:resources.getStringArray(icons)) add(collected,name); }
                catch(Resources.NotFoundException ignored) {}
            }
            names.addAll(collected);
            names.removeIf(name->resource(name)==0);
        }

        private void read(XmlPullParser parser,String target,Set<String> collected) throws Exception {
            int entries=0;
            while(parser.next()!=XmlPullParser.END_DOCUMENT && entries++<150000) {
                if(parser.getEventType()!=XmlPullParser.START_TAG || !"item".equals(parser.getName())) continue;
                String name=parser.getAttributeValue(null,"drawable");
                String component=parser.getAttributeValue(null,"component");
                if(component!=null && component.startsWith("ComponentInfo{") && component.endsWith("}")) {
                    ComponentName c=ComponentName.unflattenFromString(component.substring(14,component.length()-1));
                    if(c!=null && c.flattenToString().equals(target)) add(names,name);
                }
                add(collected,name);
            }
        }

        private void add(Set<String> dest,String name) {
            if(name!=null && name.matches("[a-zA-Z0-9_]+")) dest.add(name);
        }

        private int resource(String name) {
            int id=resources.getIdentifier(name,"drawable",pkg);
            return id!=0?id:resources.getIdentifier(name,"mipmap",pkg);
        }

        Bitmap bitmap(String name,int size) {
            Drawable icon=resources.getDrawable(resource(name),null);
            return LocalIcons.render(icon,size);
        }
    }

    private static final class ContextAssets {
        interface Reader { void read(XmlPullParser parser) throws Exception; }
        static void read(Resources resources,String index,Reader reader) {
            try(InputStream in=resources.getAssets().open(index+".xml")) {
                XmlPullParser parser=Xml.newPullParser();
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);
                parser.setInput(in,null);
                reader.read(parser);
            } catch(Exception ignored) {}
        }
    }
}
