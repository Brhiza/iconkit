package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.text.*;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.*;

public final class MainActivity extends Activity {
    static final int INK=0xff412819, MUTED=0xff80654f, ACCENT=0xffa84116,
            MILK=0xfffff9f1, CREAM=0xfff6e8d9, WHITE=0xffffffff;
    private static final String ALL="全部", NO_LAUNCHER="无独立入口", ORIGINAL="锤子原版";
    static final String PACK_NAME=Product.NAME;
    static final String CUSTOM_NAME=Product.CUSTOM;
    static final String COPYRIGHT="锤子原版图标版权归锤子科技所有";
    static final int MAX_CONTENT_DP=760;
    private static final Map<String,String> SHORT_LABELS=new HashMap<>();
    static {
        SHORT_LABELS.put("Google Play 游戏","Play 游戏");
        SHORT_LABELS.put("Google 云端硬盘","Google 云盘");
    }

    private static final class Icon {
        final String id, name, nameLower, section, packages, original, keywords, launcherNote;
        final boolean officialOnly;
        Icon(String line, Map<String,String> aliases, Map<String,String> inactive, boolean officialOnly) {
            this.officialOnly=officialOnly;
            String[] fields=line.split("\t",-1);
            id=fields[0];
            name=fields[1];
            nameLower=name.toLowerCase(Locale.ROOT);
            section=fields[2];
            packages=fields[3];
            original=fields.length>4 ? fields[4] : "";
            List<String> notes=new ArrayList<>();
            for(String pkg:packages.split(" ")) if(inactive.containsKey(pkg)) notes.add(inactive.get(pkg));
            launcherNote=String.join("\n",notes);
            String extra=fields.length>5 ? fields[5] : "";
            keywords=(extra+" "+(launcherNote.isEmpty()?"":NO_LAUNCHER+" ")+name+" "+packages+" "+section+" "+id+" "+aliases.getOrDefault(id,"")).toLowerCase(Locale.ROOT);
        }
        boolean matchesSection(String type) {
            return ALL.equals(type) || section.equals(type) || (NO_LAUNCHER.equals(type) && !launcherNote.isEmpty());
        }
        int searchRank(String query) {
            if(nameLower.equals(query)) return 0;
            if(nameLower.startsWith(query)) return 1;
            return nameLower.contains(query) ? 2 : 3;
        }
        boolean replaced(boolean enabled) { return enabled && !original.isEmpty(); }
        String key(boolean enabled) { return replaced(enabled) ? "s/"+original : "t/"+id; }
    }

    private final List<Icon> library=new ArrayList<>(), results=new ArrayList<>();
    private final Set<String> libraryIds=new HashSet<>();
    private final Set<String> sections=new TreeSet<>(Collator.getInstance(Locale.CHINA));
    private final Handler mainHandler=new Handler(Looper.getMainLooper());
    private final Runnable pendingSearch=this::refresh;
    private final Tiles tiles=new Tiles();
    private IconLoader iconLoader;
    private boolean picking;
    private Updates.Screen updates;
    private CustomUi custom;
    private TextView customize;
    private LinearLayout libraryPage, header, nav;
    private FrameLayout pages;
    private String section=ALL;
    private int mode;
    private int thumbPx;
    private TextView subtitle, title, empty, notice;
    private final String[] tabs={"图标库","通用适配","锤子原版","收藏"};
    private LinearLayout chips;
    private EditText query;
    private GridView grid;
    private SharedPreferences favorites;
    private GradientDrawable navActiveBg, navIdleBg, chipActiveBg, chipIdleBg;
    private Object backCallback;
    private boolean backRegistered;
    private boolean imeVisible;
    private int sysLeft, sysTop, sysRight, sysBottom;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        iconLoader=new IconLoader(this);
        iconLoader.preloadResIds();
        thumbPx=Math.max(128,Math.min(192,dp(64)));
        navActiveBg=round(CREAM,18);
        navIdleBg=round(MILK,18);
        chipActiveBg=round(INK,19);
        chipIdleBg=round(MILK,19);

        String action=getIntent().getAction();
        picking=Intent.ACTION_PICK.equals(action) || Intent.ACTION_GET_CONTENT.equals(action)
                || "org.adw.launcher.icons.ACTION_PICK_ICON".equals(action)
                || "com.phonemetra.turbo.launcher.icons.ACTION_PICK_ICON".equals(action);
        if(!picking) updates=new Updates.Screen(this,Product.UPDATES);
        favorites=getSharedPreferences("favorites",MODE_PRIVATE);
        if(state!=null) {
            section=state.getString("section",ALL);
            mode=state.getInt("mode",0);
        }

        LinearLayout root=libraryPage=layout(true);
        root.setFocusableInTouchMode(true);
        root.setBackgroundColor(MILK);
        header=layout(false);
        ImageView logo=new ImageView(this);
        logo.setImageResource(R.drawable.toast_self);
        header.addView(logo,dp(54),dp(54));
        LinearLayout heading=layout(true);
        heading.setPadding(dp(10),0,dp(5),0);
        title=text(PACK_NAME,22,INK,true);
        subtitle=text("正在读取图标…",12,MUTED,false);
        heading.addView(title);
        heading.addView(subtitle);
        header.addView(heading,stretch());
        customize=button("自选适配",true);
        customize.setTextSize(14);
        customize.setVisibility(picking?View.GONE:View.VISIBLE);
        customize.setOnClickListener(v->{
            hideKeyboard();
            if(custom==null) custom=new CustomUi(this,null);
            custom.show();
            syncBackCallback();
        });
        header.addView(customize,-2,dp(44));
        TextView help=button("?",false);
        help.setContentDescription("使用说明");
        help.setTextSize(18);
        help.setPadding(0,0,0,0);
        help.setOnClickListener(v->guide());
        LinearLayout.LayoutParams helpSize=new LinearLayout.LayoutParams(dp(42),dp(42));
        helpSize.leftMargin=dp(6);
        header.addView(help,helpSize);
        root.addView(header,-1,dp(76));

        LinearLayout bar=layout(false);
        GradientDrawable outline=round(WHITE,17);
        outline.setStroke(dp(1),0xffecdecf);
        bar.setBackground(outline);
        bar.setPadding(dp(14),0,dp(4),0);
        ImageView searchIcon=new ImageView(this);
        searchIcon.setImageResource(R.drawable.search);
        bar.addView(searchIcon,dp(21),dp(21));
        query=search("搜索应用、分类或包名");
        bar.addView(query,new LinearLayout.LayoutParams(0,-1,1));
        TextView clear=text("×",23,MUTED,false);
        clear.setGravity(Gravity.CENTER);
        clear.setContentDescription("清空搜索");
        clear.setVisibility(View.INVISIBLE);
        clear.setOnClickListener(v->query.setText(""));
        watch(query,()->clear.setVisibility(query.length()>0?View.VISIBLE:View.INVISIBLE));
        bar.addView(clear,dp(44),dp(44));
        root.addView(bar,spaced(48,2));

        HorizontalScrollView categories=new HorizontalScrollView(this);
        categories.setHorizontalScrollBarEnabled(false);
        chips=layout(false);
        categories.addView(chips);
        root.addView(categories,-1,dp(54));

        notice=text(COPYRIGHT,12,MUTED,false);
        notice.setGravity(Gravity.CENTER);
        notice.setBackground(round(CREAM,10));
        notice.setVisibility(View.GONE);
        root.addView(notice,-1,dp(34));

        grid=new GridView(this);
        grid.setPadding(0,dp(10),0,dp(6));
        grid.setClipToPadding(false);
        grid.setVerticalScrollBarEnabled(false);
        grid.setAdapter(tiles);
        grid.setSelector(round(CREAM,14));
        grid.setDrawSelectorOnTop(false);
        grid.setVerticalSpacing(dp(6));
        grid.setOnItemClickListener((parent,view,position,id)->preview(results.get(position)));
        empty=text("没有找到图标，试试其他分类或关键词",14,MUTED,false);
        empty.setGravity(Gravity.CENTER);
        empty.setSingleLine(false);
        root.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        grid.setEmptyView(empty);

        View line=new View(this);
        line.setBackgroundColor(0xffeaded0);
        root.addView(line,-1,dp(1));

        nav=layout(false);
        int[] glyphs={R.drawable.library,R.drawable.shapes,R.drawable.hammer,R.drawable.star};
        for(int i=0;i<tabs.length;i++){
            int next=i;
            TextView item=text(tabs[i],12,INK,true);
            item.setGravity(Gravity.CENTER);
            item.setCompoundDrawablesWithIntrinsicBounds(0,glyphs[i],0,0);
            item.setCompoundDrawablePadding(dp(4));
            item.setOnClickListener(v->{
                hideKeyboard();
                mode=next;
                section=ALL;
                rebuildChips();
                refresh();
                chips.post(()->categories.scrollTo(0,0));
            });
            item.setFocusable(true);
            nav.addView(item,new LinearLayout.LayoutParams(0,dp(60),1));
        }
        root.addView(nav,spaced(62,4));

        pages=new FrameLayout(this);
        pages.setBackgroundColor(MILK);
        pages.addView(root);
        setContentView(pages);
        pages.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());
                sysLeft=bars.left;
                sysTop=bars.top;
                sysRight=bars.right;
                sysBottom=Math.max(bars.bottom,ime.bottom);
                imeVisible=insets.isVisible(WindowInsets.Type.ime());
            } else {
                sysLeft=insets.getSystemWindowInsetLeft();
                sysTop=insets.getSystemWindowInsetTop();
                sysRight=insets.getSystemWindowInsetRight();
                sysBottom=insets.getSystemWindowInsetBottom();
                imeVisible=sysBottom>dp(120);
            }
            applyResponsiveLayout();
            return insets;
        });
        applyResponsiveLayout();
        root.requestFocus();
        root.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB)->updateImeChrome(b-t));
        watch(query,()->{
            mainHandler.removeCallbacks(pendingSearch);
            mainHandler.postDelayed(pendingSearch,120);
        });
        if(state!=null) query.setText(state.getString("query",""));
        empty.setText("正在读取图标…");
        iconLoader.run(this::readLibrary);
        if(!picking && state!=null && state.getBoolean("custom")) {
            custom=new CustomUi(this,state);
            custom.restore(state);
        }
        syncBackCallback();
    }

    private void updateImeChrome(int height) {
        header.setVisibility(imeVisible && height<dp(480) && query.hasFocus()?View.GONE:View.VISIBLE);
        nav.setVisibility(imeVisible?View.GONE:View.VISIBLE);
    }

    int horizontalPadding(int baseDp) {
        int base=dp(baseDp);
        int width=getResources().getDisplayMetrics().widthPixels-sysLeft-sysRight;
        int max=dp(MAX_CONTENT_DP);
        return width>max?(width-max)/2:base;
    }

    void applyPageInsets(View page,int baseHPadDp,int topDp,int bottomDp) {
        int h=horizontalPadding(baseHPadDp);
        page.setPadding(sysLeft+h,sysTop+dp(topDp),sysRight+h,sysBottom+dp(bottomDp));
    }

    private void applyResponsiveLayout() {
        applyPageInsets(libraryPage,16,4,3);
        int availPx=getResources().getDisplayMetrics().widthPixels-sysLeft-sysRight;
        int contentDp=Math.min(MAX_CONTENT_DP,Math.round(availPx/getResources().getDisplayMetrics().density));
        grid.setNumColumns(Math.max(3,Math.min(10,(contentDp-32)/86)));
        updateImeChrome(libraryPage.getHeight()>0?libraryPage.getHeight():getResources().getDisplayMetrics().heightPixels);
        if(custom!=null) custom.applyInsets();
    }

    @Override public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        thumbPx=Math.max(128,Math.min(192,dp(64)));
        applyResponsiveLayout();
    }

    boolean hasIcon(String id) { return libraryIds.contains(id); }
    boolean hasOriginalAsset(String id) { return iconLoader.hasOriginalAsset(id); }

    List<String> sampleToastKeys(int count) {
        List<String> keys=new ArrayList<>(count);
        for(Icon icon:library) {
            if(!icon.officialOnly) {
                keys.add("t/"+icon.id);
                if(keys.size()>=count) break;
            }
        }
        return keys;
    }

    String sampleOriginalKey() {
        for(Icon icon:library) {
            if(!icon.original.isEmpty()) return "s/"+icon.original;
        }
        return null;
    }

    private void syncBackCallback() {
        if(Build.VERSION.SDK_INT<33) return;
        boolean need=custom!=null && custom.isActive();
        if(need && !backRegistered) {
            if(backCallback==null) {
                backCallback=(OnBackInvokedCallback)()->{
                    if(custom!=null) custom.back();
                    syncBackCallback();
                };
            }
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT,(OnBackInvokedCallback)backCallback);
            backRegistered=true;
        } else if(!need && backRegistered) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback)backCallback);
            backRegistered=false;
        }
    }

    private void readLibrary() {
        List<Icon> data=new ArrayList<>();
        Map<String,String> aliases=new HashMap<>();
        try(BufferedReader names=new BufferedReader(new InputStreamReader(getAssets().open("search-aliases.tsv"),StandardCharsets.UTF_8))) {
            String line;
            while((line=names.readLine())!=null) {
                String[] pair=line.split("\t",2);
                if(pair.length==2) aliases.put(pair[0],pair[1]);
            }
        } catch(IOException ignored) {
            // 图标库仍可按标题、包名和分类搜索。
        }
        Map<String,String> inactive=new HashMap<>();
        try(BufferedReader versions=new BufferedReader(new InputStreamReader(getAssets().open("no-launcher.tsv"),StandardCharsets.UTF_8));
            BufferedReader reader=new BufferedReader(new InputStreamReader(getAssets().open("catalog.tsv"),StandardCharsets.UTF_8))) {
            String row;
            while((row=versions.readLine())!=null) {
                String[] fields=row.split("\t",-1);
                if(fields.length!=4) throw new IOException();
                inactive.put(fields[0],fields[0]+" · "+fields[2]+" · "+fields[3]);
            }
            String line;
            while((line=reader.readLine())!=null) {
                // Dynamic date pages are selected by the launcher, never by hand.
                if(!line.isEmpty() && !line.startsWith("calendar_d")) data.add(new Icon(line,aliases,inactive,false));
            }
            if(data.isEmpty()) throw new IOException();
            try(BufferedReader variants=new BufferedReader(new InputStreamReader(
                    getAssets().open("official-variants.tsv"),StandardCharsets.UTF_8))) {
                while((line=variants.readLine())!=null)
                    data.add(new Icon(resolveArchiveLabel(line),aliases,inactive,true));
            }
        } catch(Exception ex) {
            runOnUiThread(()->{ if(!isFinishing() && !isDestroyed()) empty.setText("图标目录读取失败，请重新安装完整版本"); });
            return;
        }
        runOnUiThread(()->{
            if(isDestroyed()) return;
            library.addAll(data);
            for(Icon icon:data) {
                if(!icon.officialOnly) libraryIds.add(icon.id);
                sections.add(icon.section);
            }
            sections.add(NO_LAUNCHER);
            empty.setText("没有找到图标，试试其他分类或关键词");
            rebuildChips();
            refresh();
        });
    }

    // Called by the library worker. Only unresolved legacy names need a local lookup.
    private String resolveArchiveLabel(String line) {
        if(!line.endsWith("\tpending")) return line;
        String[] row=line.split("\t",-1);
        if(row.length!=7) return line;
        String titleText=row[1];
        try {
            android.content.pm.PackageManager pm=getPackageManager();
            CharSequence label=pm.getApplicationLabel(pm.getApplicationInfo(row[3],0));
            String local=label==null?"":label.toString().replaceAll("[\\p{Cntrl}]"," ").trim();
            if(!local.isEmpty() && local.length()<=100 && !local.equals(row[3])) {
                int suffix=titleText.indexOf(" · ");
                row[1]=local+(suffix<0?"":titleText.substring(suffix));
                row[5]=titleText+" "+row[5];
                return String.join("\t",row);
            }
        } catch(android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) {
            // Missing packages and unavailable resources leave the archive searchable.
        }
        row[1]=titleText+"（待核验）";
        return String.join("\t",row);
    }

    private void rebuildChips() {
        chips.removeAllViews();
        Set<String> present=new HashSet<>();
        for(Icon icon:library) {
            if(inTab(icon)) {
                present.add(icon.section);
                if(!icon.launcherNote.isEmpty()) present.add(NO_LAUNCHER);
            }
        }
        Set<String> items=new LinkedHashSet<>();
        items.add(ALL);
        for(String type:sections) {
            if(present.contains(type)) items.add(type);
        }
        if(!items.contains(section)) section=ALL;
        for(String name:items) {
            TextView chip=button(name,false);
            chip.setOnClickListener(v->{section=name; refresh();});
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,dp(38));
            params.rightMargin=dp(6);
            chips.addView(chip,params);
        }
    }

    private boolean original(Icon icon) {
        return icon.replaced(icon.officialOnly || mode==2 || mode==3 && favorites.getBoolean("original_"+icon.id,false));
    }
    private boolean inTab(Icon icon) {
        switch(mode) {
            case 1:return icon.id.startsWith("generic_");
            case 2:return !icon.original.isEmpty();
            case 3:return favorites.getBoolean(icon.id,false);
            default:return !icon.officialOnly;
        }
    }

    private void refresh() {
        String q=query.getText().toString().trim().toLowerCase(Locale.ROOT);
        results.clear();
        for(Icon item:library) {
            if(item.keywords.contains(q) && inTab(item) && item.matchesSection(section)) results.add(item);
        }
        // 先显示同名应用，再显示仅包名或分类包含关键词的结果。
        if(!q.isEmpty()) results.sort(Comparator.comparingInt(icon -> icon.searchRank(q)));
        if(mode==2) {
            // Filter and rank first so searching a manufacturer still shows the right title.
            Set<String> shown=new HashSet<>();
            results.removeIf(icon->!shown.add(icon.original));
        }
        for(int i=0;i<nav.getChildCount();i++){
            TextView item=(TextView)nav.getChildAt(i);
            int color=i==mode ? ACCENT : MUTED;
            item.setSelected(i==mode);
            item.setTextColor(color);
            item.setCompoundDrawableTintList(ColorStateList.valueOf(color));
            item.setBackground(i==mode?navActiveBg:navIdleBg);
        }
        for(int i=0;i<chips.getChildCount();i++) {
            TextView chip=(TextView)chips.getChildAt(i);
            boolean selected=section.contentEquals(chip.getText());
            chip.setTextColor(selected?WHITE:MUTED);
            chip.setBackground(selected?chipActiveBg:chipIdleBg);
        }
        subtitle.setText(tabs[mode]+"  ·  "+results.size()+" 枚");
        notice.setVisibility(mode==2?View.VISIBLE:View.GONE);
        empty.setText(mode==3 && favorites.getAll().isEmpty()?"点开图标即可收藏":"没有找到图标，试试其他分类或关键词");
        tiles.notifyDataSetChanged();
        grid.setSelection(0);
    }

    private void preview(Icon icon) {
        hideKeyboard();
        String key=icon.key(original(icon));
        if(picking) {
            iconLoader.loadFull(key,bmp->{
                if(isFinishing() || isDestroyed()) return;
                if(bmp==null) { message("图标读取失败，请重新安装完整版本"); return; }
                Uri uri=Uri.parse("content://"+getPackageName()+".icons/"+key);
                Intent result=new Intent().setDataAndType(uri,"image/png")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        .putExtra("icon",Bitmap.createScaledBitmap(bmp,192,192,true));
                setResult(RESULT_OK,result);
                finish();
            });
            return;
        }
        LinearLayout content=layout(true);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(14),dp(18),dp(14),0);
        ImageView picture=new ImageView(this);
        Bitmap initial=iconLoader.getCachedFull(key);
        if(initial==null) initial=iconLoader.getCachedThumbnail(key,thumbPx);
        if(initial!=null) picture.setImageBitmap(initial);
        if(custom!=null && custom.choosing()) custom.preview(picture,key);
        int size=dp(Math.min(176,getResources().getConfiguration().screenHeightDp/3));
        content.addView(picture,size,size);
        TextView caption=text(icon.section+" · "+(original(icon)?COPYRIGHT:"吐司原创"),13,MUTED,false);
        caption.setSingleLine(false);
        caption.setGravity(Gravity.CENTER);
        content.addView(caption,spaced(-2,14));
        if(!icon.launcherNote.isEmpty()) {
            TextView note=text("以下版本无独立桌面入口\n"+icon.launcherNote,12,MUTED,false);
            note.setSingleLine(false);
            note.setGravity(Gravity.CENTER);
            content.addView(note,spaced(-2,8));
        }
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(icon.name).setView(content);
        boolean saved=favorites.getBoolean(icon.id,false);
        AlertDialog shown;
        if(custom!=null && custom.choosing()) {
            shown=dialog.setNegativeButton("再看看",null).setPositiveButton("保存适配",(d,i)->custom.save(key)).show();
        } else {
            shown=dialog.setNegativeButton("关闭",null).setPositiveButton(saved?"取消收藏":"收藏",(d,i)->{
                if(saved) favorites.edit().remove(icon.id).remove("original_"+icon.id).apply();
                else favorites.edit().putBoolean(icon.id,true).putBoolean("original_"+icon.id,original(icon)).apply();
                if(mode==3){rebuildChips();refresh();}
            }).show();
        }
        if(iconLoader.getCachedFull(key)==null) {
            iconLoader.loadFull(key,bmp->{
                if(bmp!=null && shown.isShowing() && !isFinishing() && !isDestroyed()) picture.setImageBitmap(bmp);
            });
        }
    }

    private void guide(){
        AlertDialog.Builder guide=new AlertDialog.Builder(this).setTitle("使用吐司")
            .setMessage("在支持第三方图标包的桌面设置里，打开「图标包」并选择「"+getApplicationInfo().loadLabel(getPackageManager())+"」。\n\n单枚替换\n长按桌面图标，选择编辑图标，再从吐司里选图。收藏可让常用图标更好找。\n\n自选适配\n手选单枚图标只需安装吐司。要批量应用自选方案或优先使用锤子原版，请在「自选适配」中导出个性版 APK、厂商主题或 PNG 压缩包。APK 需手动安装并在桌面选用。\n\n"+COPYRIGHT+"。")
            .setPositiveButton("知道了",null);
        if(updates!=null) guide.setNeutralButton("版本更新",(d,i)->updates.settings());
        guide.show();
    }

    @Override protected void onResume() {
        super.onResume();
        if(updates!=null) updates.resume(libraryPage.getVisibility()==View.VISIBLE);
    }

    @Override protected void onPause() {
        if(updates!=null) updates.pause();
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("section",section);
        out.putInt("mode",mode);
        out.putString("query",query.getText().toString());
        if(custom!=null) custom.saveState(out);
        super.onSaveInstanceState(out);
    }

    void showPage(View page) {
        if(page.getParent()==null) pages.addView(page);
        libraryPage.setVisibility(View.GONE);
        page.setVisibility(View.VISIBLE);
        if(custom!=null) custom.applyInsets();
        page.requestFocus();
        syncBackCallback();
    }

    void showLibrary(View page, String target,boolean restoring) {
        page.setVisibility(View.GONE);
        libraryPage.setVisibility(View.VISIBLE);
        title.setText(target==null?PACK_NAME:"为 "+target+" 选图");
        customize.setText(target==null?"自选适配":"取消选择");
        syncBackCallback();
        if(restoring) return;
        mode=0;
        section=ALL;
        query.setText("");
        rebuildChips();
        refresh();
        libraryPage.requestFocus();
    }

    @Override public void onBackPressed() {
        if(custom==null || !custom.back()) super.onBackPressed();
        syncBackCallback();
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(custom!=null) custom.onResult(request,result,data);
    }

    @Override protected void onDestroy() {
        mainHandler.removeCallbacks(pendingSearch);
        if(Build.VERSION.SDK_INT>=33 && backRegistered) {
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((OnBackInvokedCallback)backCallback);
            backRegistered=false;
        }
        iconLoader.shutdown();
        if(custom!=null) custom.detach();
        super.onDestroy();
    }

    private static final class TileHolder {
        final ImageView image;
        final TextView label;
        TileHolder(ImageView image,TextView label) { this.image=image; this.label=label; }
    }

    private final class Tiles extends BaseAdapter {
        public int getCount() { return results.size(); }
        public Icon getItem(int position) { return results.get(position); }
        public long getItemId(int position) { return position; }

        @Override public View getView(int position,View recycled,ViewGroup parent) {
            LinearLayout tile=(LinearLayout)recycled;
            TileHolder holder;
            if(tile==null) {
                tile=layout(true);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(3),dp(6),dp(3),dp(5));
                ImageView iv=new ImageView(MainActivity.this);
                tile.addView(iv,dp(60),dp(60));
                TextView label=text("",12,INK,false);
                label.setGravity(Gravity.CENTER);
                label.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                tile.addView(label,spaced(19,5));
                holder=new TileHolder(iv,label);
                tile.setTag(holder);
            } else {
                holder=(TileHolder)tile.getTag();
            }
            Icon icon=getItem(position);
            String key=icon.key(original(icon));
            String shortLabel=SHORT_LABELS.getOrDefault(icon.name,icon.name);
            holder.label.setText(shortLabel);
            tile.setContentDescription(icon.name+"，"+(original(icon)?ORIGINAL:"吐司原创"));
            bindImage(holder.image,key);
            if(custom!=null && custom.choosing()) custom.preview(holder.image,key);
            else {
                holder.image.clearColorFilter();
                holder.image.setScaleX(1f);
                holder.image.setScaleY(1f);
            }
            return tile;
        }
    }

    void loadPackPreview(ImageView image,IconSources.PackIcons pack,String name) {
        iconLoader.bindPackPreview(image,pack,name,Math.max(96,dp(56)));
    }

    void bindImage(ImageView image,String key) {
        iconLoader.bindThumbnail(image,key,thumbPx);
    }

    /** Only the specific PNG granted through the system picker can be read. */
    public static final class IconProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public String getType(Uri uri) { return "image/png"; }
        private String validKey(Uri uri) throws FileNotFoundException {
            String path=uri.getPath();
            if(path==null || !path.matches("/[ts]/[a-zA-Z0-9_]+")) throw new FileNotFoundException();
            return path.substring(1);
        }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
            if(!"r".equals(mode)) throw new FileNotFoundException();
            String key=validKey(uri);
            InputStream preOpened;
            try { preOpened=IconLoader.openIconStatic(getContext(),key); }
            catch(IOException ex) { throw new FileNotFoundException(); }
            return openPipeHelper(uri,getType(uri),null,preOpened,(fd,u,m,o,stream)->{
                try(OutputStream dest=new ParcelFileDescriptor.AutoCloseOutputStream(fd);
                    InputStream src=stream) {
                    // Launchers expect the advertised image/png, even for WebP resources.
                    Bitmap bitmap=BitmapFactory.decodeStream(src);
                    if(bitmap==null) return;
                    try { bitmap.compress(Bitmap.CompressFormat.PNG,100,dest); }
                    finally { bitmap.recycle(); }
                } catch(IOException ignored) { /* The receiver may have stopped reading. */ }
            });
        }
        @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order) {
            try {
                String key=validKey(uri);
                try(InputStream ignored=IconLoader.openIconStatic(getContext(),key)) {}
                String[] names=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
                MatrixCursor cursor=new MatrixCursor(names);
                MatrixCursor.RowBuilder row=cursor.newRow();
                for(String name:names) row.add(OpenableColumns.DISPLAY_NAME.equals(name)?uri.getLastPathSegment()+".png":null);
                return cursor;
            } catch(IOException ex) {
                return null;
            }
        }
        @Override public Uri insert(Uri u,ContentValues values) { throw new UnsupportedOperationException(); }
        @Override public int update(Uri u,ContentValues values,String s,String[] args) { throw new UnsupportedOperationException(); }
        @Override public int delete(Uri u,String s,String[] args) { throw new UnsupportedOperationException(); }
    }

    private void hideKeyboard() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(query.getWindowToken(),0);
        query.clearFocus();
    }

    int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    void message(String message) { Toast.makeText(this,message,Toast.LENGTH_LONG).show(); }
    LinearLayout.LayoutParams stretch() { return new LinearLayout.LayoutParams(0,-2,1); }
    LinearLayout.LayoutParams spaced(int height,int margin) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));
        p.topMargin=dp(margin);
        return p;
    }
    LinearLayout layout(boolean vertical) {
        LinearLayout row=new LinearLayout(this);
        row.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        if(!vertical) row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }
    GradientDrawable round(int color,int radius) {
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radius));
        return bg;
    }
    TextView text(String value,int sp,int color,boolean bold) {
        TextView t=new TextView(this);
        t.setText(value);
        t.setTextSize(sp);
        t.setTextColor(color);
        if(bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }
    TextView button(String name,boolean primary) {
        TextView btn=text(name,primary?16:14,primary?WHITE:ACCENT,true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22000000),
                round(primary?ACCENT:CREAM,primary?16:22),null));
        btn.setPadding(dp(13),0,dp(13),0);
        btn.setFocusable(true);
        return btn;
    }
    EditText search(String hint) {
        EditText edit=new EditText(this);
        edit.setHint(hint);
        edit.setSingleLine(true);
        edit.setTextSize(15);
        edit.setHintTextColor(MUTED);
        edit.setTextColor(INK);
        edit.setBackground(null);
        edit.setPadding(dp(9),0,0,0);
        edit.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        return edit;
    }
    void watch(EditText edit,Runnable run) {
        edit.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(Editable e) { run.run(); }
        });
    }
}
