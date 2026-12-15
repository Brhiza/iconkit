package com.alice.toast;
import iconkit.PackMapping;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.util.*;

/** Each launcher entry is independent, including aliases such as Contacts and Dialer. */
final class CustomUiApps {
    static final class Entry {
        final String label, id, keywords, toast, original;
        final boolean auto;
        Entry(String label,String id,String toast,String original,boolean auto) {
            this.label=label;
            this.id=id;
            this.toast=toast;
            this.original=original;
            this.auto=auto;
            keywords=(label+" "+id).toLowerCase(Locale.ROOT);
        }
        String key(boolean prefer) {
            return prefer && original!=null ? "s/"+original : toast==null ? null : "t/"+toast;
        }
    }

    final List<Entry> entries=new ArrayList<>();
    final Set<String> stale=new HashSet<>();

    CustomUiApps(Context app,Set<String> selected) throws Exception {
        Map<String,String> labels=new HashMap<>(), originals=new HashMap<>();
        PackageManager pm=app.getPackageManager();
        Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for(ResolveInfo info:pm.queryIntentActivities(launcher,0)) {
            if(info.activityInfo==null || !info.activityInfo.exported) continue;
            String pkg=info.activityInfo.packageName;
            if(pkg.equals(app.getPackageName()+".custom")) continue;
            String id=new ComponentName(pkg,info.activityInfo.name).flattenToString();
            CharSequence label=info.loadLabel(pm);
            labels.put(id,label==null?pkg:label.toString());
        }
        for(String file:new String[]{"catalog.tsv","aliases.tsv"}) {
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(
                    app.getAssets().open(file),StandardCharsets.UTF_8))) {
                String line;
                while((line=reader.readLine())!=null) {
                    String[] row=line.split("\t",-1);
                    String ref=row[row.length-1];
                    if(!ref.isEmpty()) originals.put(row[0],ref);
                }
            }
        }
        try(InputStream input=app.getAssets().open("appfilter.xml")) {
            PackMapping rules=new PackMapping(input,Collections.emptyMap(),Collections.emptyMap(),labels.keySet());
            labels.forEach((id,label)->{
                String key=rules.drawableFor(id);
                entries.add(new Entry(label,id,key,originals.get(key),rules.autoMatched().contains(id)));
            });
        }
        // Keep stale choices removable even after the target app is uninstalled.
        for(String id:selected) if(!labels.containsKey(id)) {
            stale.add(id);
            entries.add(new Entry("未找到入口",id,null,null,false));
        }
        Collator collator=Collator.getInstance(Locale.CHINA);
        entries.sort((a,b)->collator.compare(a.label,b.label));
    }
}
