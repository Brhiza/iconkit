package com.alice.toast;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;
import static com.alice.toast.MainActivity.*;

/** Changes stay local to the dialog until the user presses Save. */
final class ToneDialog {
    private final MainActivity a;
    private final LinearLayout body, sample;
    private final ImageView[] images=new ImageView[8];
    private final TextView[] values=new TextView[5];
    private final SeekBar[] controls=new SeekBar[5];
    private final int[] minima={IconTone.MIN_SCALE,-30,-40,0,-30};
    private final IconTone[] presets={IconTone.DEFAULT,new IconTone(8,-7,108,3),
            new IconTone(4,-18,100,2),new IconTone(3,14,95,0),new IconTone(2,0,0,8)};
    private final TextView[] buttons=new TextView[presets.length];
    private IconTone current;
    private final CheckBox official,local;
    private final String[] keys=new String[8];
    private boolean dark=true,updating;

    ToneDialog(MainActivity a,IconTone initial,String localSample,Consumer<IconTone> save) {
        this.a=a;
        body=a.layout(true);
        body.setPadding(a.dp(18),a.dp(14),a.dp(18),a.dp(4));
        LinearLayout header=a.layout(false);
        header.addView(a.text("图标微调",20,INK,true),a.stretch());
        TextView background=a.button("换浅色背景",false);
        header.addView(background,-2,a.dp(40));
        body.addView(header,-1,a.dp(44));
        sample=a.layout(true);
        sample.setPadding(a.dp(4),a.dp(7),a.dp(4),a.dp(7));
        sample.setBackground(a.round(0xff292c34,16));
        background.setOnClickListener(v->{
            dark=!dark;
            sample.setBackground(a.round(dark?0xff292c34:0xffe6e9ed,16));
            background.setText(dark?"换浅色背景":"换深色背景");
        });
        String[] preferredIds={"iconbe3df197","iconc0cc5517","icon9b94ba82","cn_red",
                "cn_meituan","icon98e57426","icon23c27238","icon2613de68"};
        java.util.List<String> fallback=a.sampleToastKeys(8);
        int fbIdx=0;
        LinearLayout row=null;
        for(int i=0;i<preferredIds.length;i++){
            if(i%4==0) {
                row=a.layout(false);
                sample.addView(row,-1,a.dp(60));
            }
            ImageView image=images[i]=new ImageView(a);
            int pad=a.dp(6);
            image.setPadding(pad,pad,pad,pad);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            row.addView(image,new LinearLayout.LayoutParams(0,-1,1));
            String resolved=null;
            if(i==6) {
                String defOrig="s_7c5bef4db09e4f29884bbba9eb28469c";
                resolved=a.hasOriginalAsset(defOrig)?"s/"+defOrig:a.sampleOriginalKey();
            } else if(i==7 && localSample!=null) {
                resolved=localSample;
            } else if(a.hasIcon(preferredIds[i])) {
                resolved="t/"+preferredIds[i];
            }
            if(resolved==null && !fallback.isEmpty()) resolved=fallback.get((fbIdx++)%fallback.size());
            keys[i]=resolved;
            a.bindImage(image,keys[i]);
        }
        body.addView(sample,a.spaced(-2,10));
        String[] titles={"默认","明亮","冷白","暖调","黑白"};
        LinearLayout options=a.layout(false);
        for(int i=0;i<titles.length;i++) {
            int index=i;
            TextView b=buttons[i]=a.button(titles[i],false);
            b.setPadding(0,0,0,0);
            b.setTextSize(13);
            b.setOnClickListener(v->{
                IconTone preset=presets[index];
                set(index==0?IconTone.DEFAULT:new IconTone(preset.brightness,preset.warmth,
                        preset.saturation,preset.contrast,current.scale,official.isChecked(),local.isChecked()));
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);
            if(i>0) lp.leftMargin=a.dp(4);
            options.addView(b,lp);
        }
        body.addView(options,a.spaced(40,12));
        String[] labels={"大小","亮度","冷暖","饱和度","对比度"};
        int[] max={IconTone.MAX_SCALE,30,40,160,30};
        for(int i=0;i<labels.length;i++) {
            LinearLayout line=a.layout(false);
            line.addView(a.text(labels[i],14,INK,true),a.dp(50),-2);
            SeekBar bar=controls[i]=new SeekBar(a);
            bar.setMax(max[i]-minima[i]);
            bar.setContentDescription(labels[i]);
            bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
            bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
            line.addView(bar,new LinearLayout.LayoutParams(0,-1,1));
            values[i]=a.text("",13,MUTED,false);
            values[i].setGravity(Gravity.END);
            line.addView(values[i],a.dp(49),-2);
            body.addView(line,a.spaced(44,i==0?8:0));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
                public void onProgressChanged(SeekBar s,int value,boolean user) {
                    if(!updating) update(new IconTone(get(1),get(2),get(3),get(4),get(0),
                            official.isChecked(),local.isChecked()));
                }
            });
        }
        body.addView(a.text("微调默认用于吐司原创，也可同时调整",13,MUTED,false),a.spaced(-2,5));
        LinearLayout scope=a.layout(false);
        official=option(scope,"锤子原版",initial.official);
        local=option(scope,"本地图标",initial.local);
        body.addView(scope,-1,a.dp(46));
        set(initial);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(body);
        new AlertDialog.Builder(a).setView(scroll).setNegativeButton("取消",null)
            .setPositiveButton("保存",(d,i)->save.accept(current)).show();
    }

    private CheckBox option(LinearLayout row,String title,boolean checked) {
        CheckBox box=new CheckBox(a);
        box.setText(title);
        box.setTextColor(INK);
        box.setButtonTintList(ColorStateList.valueOf(ACCENT));
        box.setChecked(checked);
        box.setOnCheckedChangeListener((v,on)->update(current));
        row.addView(box,new LinearLayout.LayoutParams(0,-1,1));
        return box;
    }

    private int get(int i) { return controls[i].getProgress()+minima[i]; }
    private void set(IconTone t) {
        updating=true;
        int[] settings={t.scale,t.brightness,t.warmth,t.saturation,t.contrast};
        for(int i=0;i<settings.length;i++) controls[i].setProgress(settings[i]-minima[i]);
        updating=false;
        update(t);
    }
    private void update(IconTone t) {
        current=new IconTone(t.brightness,t.warmth,t.saturation,t.contrast,t.scale,official.isChecked(),local.isChecked());
        for(int i=0;i<images.length;i++) {
            boolean applied=current.applies(keys[i]);
            images[i].setColorFilter(applied?current.filter:null);
            float factor=applied?current.scaleFactor():1f;
            images[i].setScaleX(factor);
            images[i].setScaleY(factor);
        }
        for(int i=0;i<values.length;i++) {
            int v=get(i);
            values[i].setText((i==0 || i==3)?v+"%":i==2 && v!=0?(v<0?"冷 ":"暖 ")+Math.abs(v):(v>0?"+":"")+v);
        }
        for(int i=0;i<presets.length;i++) {
            IconTone p=presets[i];
            boolean chosen=i==0?current.isDefault():(t.brightness==p.brightness && t.warmth==p.warmth
                    && t.saturation==p.saturation && t.contrast==p.contrast);
            buttons[i].setBackground(a.round(chosen?INK:CREAM,15));
            buttons[i].setTextColor(chosen?WHITE:INK);
        }
    }
}
