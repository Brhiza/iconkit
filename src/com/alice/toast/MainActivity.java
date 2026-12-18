package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;

import android.content.res.ColorStateList;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    static final int INK=0xff412819, MUTED=0xff80654f, ACCENT=0xffa84116,
            MILK=0xfffff9f1, CREAM=0xfff6e8d9, WHITE=0xffffffff;
    private static final String ALL="全部", NO_LAUNCHER="无独立入口", ORIGINAL="锤子原版";
    static final String PACK_NAME=Product.NAME;
    static final String CUSTOM_NAME=Product.CUSTOM;
    static final String COPYRIGHT="锤子原版图标版权归锤子科技所有";

    private static final class Icon {
        final String id, name, section, packages, original, keywords, launcherNote;
        final boolean officialOnly;
        Icon(String line, Map<String,String> aliases, Map<String,String> inactive, boolean officialOnly) {
            this.officialOnly=officialOnly;
            String[] fields=line.split("\t",-1);
            id=fields[0];
            name=fields[1];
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
            if(name.equalsIgnoreCase(query)) return 0;
            if(name.regionMatches(true,0,query,0,query.length())) return 1;
            return name.toLowerCase(Locale.ROOT).contains(query) ? 2 : 3;
        }
        boolean replaced(boolean enabled) { return enabled && !original.isEmpty(); }
        String key(boolean enabled) { return replaced(enabled) ? "s/"+original : "t/"+id; }
    }

    private final List<Icon> library=new ArrayList<>(), results=new ArrayList<>();

    private final Set<String> sections=new TreeSet<>(Collator.getInstance(Locale.CHINA));
    private final ExecutorService executor=Executors.newFixedThreadPool(3);
    private final LruCache<String,Bitmap> images=new LruCache<String,Bitmap>(20*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap value) { return value.getByteCount(); }
    };
    private final Tiles tiles=new Tiles();
    private boolean picking;
    private Updates.Screen updates;
    private CustomUi custom;
    private TextView customize;
    private LinearLayout libraryPage;
    private FrameLayout pages;
    private String section=ALL;
    private int mode;
    private TextView subtitle, title, empty, notice;
    private final String[] tabs={"图标库","通用适配","锤子原版","收藏"};
    private LinearLayout chips, nav;
    private EditText query;
    private GridView grid;
    private SharedPreferences favorites;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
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
        root.setPadding(dp(16),dp(4),dp(16),dp(3));
        LinearLayout header=layout(false);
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
        grid.setNumColumns(Math.max(3,Math.min(9,(getResources().getConfiguration().screenWidthDp-32)/86)));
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
        pages.addView(root);
        setContentView(pages);
        root.requestFocus();
        root.addOnLayoutChangeListener((v,l,t,r,b,oldL,oldT,oldR,oldB)->{
            // Keep the results visible on small landscape screens and above the keyboard.
            header.setVisibility(b-t<dp(420) && query.hasFocus()?View.GONE:View.VISIBLE);
            nav.setVisibility(b-t<dp(335)?View.GONE:View.VISIBLE);
        });
        watch(query,this::refresh);
        if(state!=null) query.setText(state.getString("query",""));
        empty.setText("正在读取图标…");
        executor.execute(this::readLibrary);
        if(!picking && state!=null && state.getBoolean("custom")) {
            custom=new CustomUi(this,state);
            custom.restore(state);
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
            runOnUiThread(()->empty.setText("图标目录读取失败，请重新安装完整版本"));
            return;
        }
        runOnUiThread(()->{
            if(isDestroyed()) return;
            library.addAll(data);
            for(Icon icon:data) sections.add(icon.section);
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
        String title=row[1];
        try {
            android.content.pm.PackageManager pm=getPackageManager();
            CharSequence label=pm.getApplicationLabel(pm.getApplicationInfo(row[3],0));
            String local=label==null?"":label.toString().replaceAll("[\\p{Cntrl}]"," ").trim();
            if(!local.isEmpty() && local.length()<=100 && !local.equals(row[3])) {
                int suffix=title.indexOf(" · ");
                row[1]=local+(suffix<0?"":title.substring(suffix));
                row[5]=title+" "+row[5];
                return String.join("\t",row);
            }
        } catch(android.content.pm.PackageManager.NameNotFoundException | RuntimeException ignored) {
            // Missing packages and unavailable resources leave the archive searchable.
        }
        row[1]=title+"（待核验）";
        return String.join("\t",row);
    }

    private void rebuildChips() {
        chips.removeAllViews();
        Set<String> items=new LinkedHashSet<>();
        items.add(ALL);
        for(String type:sections) {
            for(Icon icon:library) if(icon.matchesSection(type) && inTab(icon)) {
                items.add(type);
                break;
            }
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
            item.setBackground(round(i==mode ? CREAM : MILK,18));
        }
        for(int i=0;i<chips.getChildCount();i++) {
            TextView chip=(TextView)chips.getChildAt(i);
            boolean selected=section.contentEquals(chip.getText());
            chip.setTextColor(selected?WHITE:MUTED);
            chip.setBackground(round(selected?INK:MILK,19));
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
        Bitmap bmp=images.get(key);
        if(bmp==null) bmp=decode(this,key);
        if(bmp==null) { message("图标读取失败，请重新安装完整版本"); return; }
        if(picking) {
            Uri uri=Uri.parse("content://"+getPackageName()+".icons/"+key);
            Intent result=new Intent().setDataAndType(uri,"image/png")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .putExtra("icon",Bitmap.createScaledBitmap(bmp,192,192,true));
            setResult(RESULT_OK,result);
            finish();
            return;
        }
        LinearLayout content=layout(true);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(14),dp(18),dp(14),0);
        ImageView picture=new ImageView(this);
        picture.setImageBitmap(bmp);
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
        if(custom!=null && custom.choosing()) {
            dialog.setNegativeButton("再看看",null).setPositiveButton("保存适配",(d,i)->custom.save(key)).show();
            return;
        }
        dialog.setNegativeButton("关闭",null).setPositiveButton(saved?"取消收藏":"收藏",(d,i)->{
            if(saved) favorites.edit().remove(icon.id).remove("original_"+icon.id).apply();
            else favorites.edit().putBoolean(icon.id,true).putBoolean("original_"+icon.id,original(icon)).apply();
            if(mode==3){rebuildChips();refresh();}
        });
        dialog.show();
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
        page.requestFocus();
    }

    void showLibrary(View page, String target,boolean restoring) {
        page.setVisibility(View.GONE);
        libraryPage.setVisibility(View.VISIBLE);
        title.setText(target==null?PACK_NAME:"为 "+target+" 选图");
        customize.setText(target==null?"自选适配":"取消选择");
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
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(custom!=null) custom.onResult(request,result,data);
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        if(custom!=null) custom.detach();
        super.onDestroy();
    }

    private final class Tiles extends BaseAdapter {
        public int getCount() { return results.size(); }
        public Icon getItem(int position) { return results.get(position); }
        public long getItemId(int position) { return position; }

        @Override public View getView(int position,View recycled,ViewGroup parent) {
            LinearLayout tile=(LinearLayout)recycled;
            if(tile==null) {
                tile=layout(true);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(3),dp(6),dp(3),dp(5));
                tile.addView(new ImageView(MainActivity.this),dp(60),dp(60));
                TextView label=text("",12,INK,false);
                label.setGravity(Gravity.CENTER);
                label.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                tile.addView(label,spaced(19,5));
            }
            Icon icon=getItem(position);
            String key=icon.key(original(icon));
            ImageView image=(ImageView)tile.getChildAt(0);
            String shortLabel=icon.name;
            if ("Google Play 游戏".equals(shortLabel)) shortLabel="Play 游戏";
            if ("Google 云端硬盘".equals(shortLabel)) shortLabel="Google 云盘";
            ((TextView)tile.getChildAt(1)).setText(shortLabel);
            tile.setContentDescription(icon.name+"，"+(original(icon)?ORIGINAL:"吐司原创"));
            bindImage(image,key);
            if(custom!=null && custom.choosing()) custom.preview(image,key);
            else image.clearColorFilter();
            return tile;
        }
    }

    void loadPackPreview(ImageView image,IconSources.PackIcons pack,String name) {
        if(executor.isShutdown()) return;
        executor.execute(()->{
            try {
                Bitmap bitmap=pack.bitmap(name,96);
                runOnUiThread(()->{
                    if(!isDestroyed() && name.equals(image.getTag())) image.setImageBitmap(bitmap);
                });
            } catch(RuntimeException ignored) {}
        });
    }

    void bindImage(ImageView image,String key) {
        java.util.concurrent.Future<?> previous=(java.util.concurrent.Future<?>)image.getTag();
        if(previous!=null) previous.cancel(false);
        image.setTag(null);
        Bitmap cached=key==null?null:images.get(key);
        image.setImageBitmap(cached);
        if(key!=null && cached==null && !executor.isShutdown()) {
            java.util.concurrent.FutureTask<Bitmap> task=new java.util.concurrent.FutureTask<Bitmap>(
                    ()->decode(MainActivity.this,key)) {
                @Override protected void done() {
                    if(isCancelled()) return;
                    Bitmap loaded;
                    try { loaded=get(); }
                    catch(java.util.concurrent.ExecutionException e) { return; }
                    catch(InterruptedException e) { Thread.currentThread().interrupt(); return; }
                    if(loaded==null) return;
                    images.put(key,loaded);
                    runOnUiThread(()->{
                        if(!isDestroyed() && image.getTag()==this) image.setImageBitmap(loaded);
                    });
                }
            };
            image.setTag(task);
            executor.execute(task);
        }
    }

    private static Bitmap decode(Context context,String key) {
        try(InputStream in=openIcon(context,key)) { Bitmap bitmap=BitmapFactory.decodeStream(in);
            if(bitmap!=null) bitmap.setHasMipMap(true);
            return bitmap; }
        catch(IOException | android.content.res.Resources.NotFoundException ex) { return null; }
    }

    private static InputStream openIcon(Context context,String key) throws IOException {
        if(key.startsWith("u/")) return new FileInputStream(LocalIcons.file(context,key));
        if(!key.matches("[ts]/[a-zA-Z0-9_.-]+")) throw new FileNotFoundException();
        String id=key.substring(2);
        if(key.startsWith("s/")) return context.getAssets().open("smartisan/"+id+".png");
        int res=context.getResources().getIdentifier(id,"drawable",context.getPackageName());
        if(res==0) throw new FileNotFoundException();
        return context.getResources().openRawResource(res);
    }

    /** Only the specific PNG granted through the system picker can be read. */
    public static final class IconProvider extends ContentProvider {
        @Override public boolean onCreate() { return true; }
        @Override public String getType(Uri uri) { return "image/png"; }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
            if(!"r".equals(mode) || uri.getPath()==null || !uri.getPath().matches("/[ts]/[a-zA-Z0-9_.-]+"))
                throw new FileNotFoundException();
            return openPipeHelper(uri,getType(uri),null,uri.getPath().substring(1),(fd,u,m,o,key)->{
                try(OutputStream dest=new ParcelFileDescriptor.AutoCloseOutputStream(fd);
                    InputStream src=openIcon(getContext(),key)) {
                    // Launchers expect the advertised image/png, even for WebP resources.
                    Bitmap bitmap=BitmapFactory.decodeStream(src);
                    if(bitmap==null) return;
                    try {bitmap.compress(Bitmap.CompressFormat.PNG,100,dest);}
                    finally {bitmap.recycle();}
                } catch(IOException ignored) { /* The receiver may have stopped reading. */ }
            });
        }
        @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String order) {
            String[] names=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
            MatrixCursor cursor=new MatrixCursor(names);
            MatrixCursor.RowBuilder row=cursor.newRow();
            for(String name:names) row.add(OpenableColumns.DISPLAY_NAME.equals(name)?uri.getLastPathSegment()+".png":null);
            return cursor;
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
