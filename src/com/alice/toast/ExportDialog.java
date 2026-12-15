package com.alice.toast;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import iconkit.ThemeArchive.Format;

/** Encode the format and scope in the activity request so rotation cannot change the output. */
enum ExportDialog {
    APK("个性版 APK · 桌面图标包",null),
    VIVO("vivo / iQOO · ITZ（实验）",Format.ITZ),
    XIAOMI("小米 / Redmi · MTZ",Format.MTZ),
    HUAWEI("华为 EMUI · HWT",Format.HWT),
    HONOR("荣耀 · HNT",Format.HNT),
    OPPO("ColorOS · THEME",Format.COLOR),
    PNG("透明 PNG · ZIP",Format.ZIP);

    private static final int BASE=8100;
    final String label;
    final Format format;
    ExportDialog(String label,Format format) {this.label=label; this.format=format;}

    static ExportDialog from(int request) {
        int i=request-BASE;
        return i>=0 && i<values().length*2?values()[i/2]:null;
    }
    static boolean deviceOnly(int request) {return (request-BASE)%2==1;}

    static void show(MainActivity a,String summary) {
        String[] labels=new String[values().length];
        for(ExportDialog item:values()) labels[item.ordinal()]=item.label;
        new AlertDialog.Builder(a).setTitle("选择导出格式").setItems(labels,(d,i)->
            values()[i].confirm(a,summary)).setNegativeButton("取消",null).show();
    }
    private void confirm(MainActivity a,String summary) {
        AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle(label).setNegativeButton("取消",null);
        if(this==APK) {
            dialog.setMessage(summary+"\n\n包含自动补齐和自选的包名、启动类。请保存在本机，导出时保持应用打开。")
                .setPositiveButton("选择位置",(d,i)->save(a,false));
        } else {
            String note=this==PNG?"192 × 192 透明 PNG，按包名命名。":"实验性静态图标主题，系统可能不支持本地导入。";
            if(this==VIVO) note="仅导出图标文件。i主题 11.5.5.0 实测未识别本地 ITZ。";
            dialog.setMessage(summary+"\n\n"+note+"\n同包共用一张图，手选优先。多张手选不同或无手选且多图时跳过。"
                +"\n\n仅本机只打包当前可见的应用，完整图库包含未安装应用。文件含包名和选图，请留在本机。导出期间保持应用打开。")
                .setPositiveButton("仅本机应用",(d,i)->save(a,true))
                .setNeutralButton("完整图库",(d,i)->save(a,false));
        }
        dialog.show();
    }
    private void save(MainActivity a,boolean deviceOnly) {
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(this==APK?"application/vnd.android.package-archive":this==PNG?"application/zip":"application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE,"toast-custom."+(this==APK?"apk":format.suffix));
        try { a.startActivityForResult(intent,BASE+ordinal()*2+(deviceOnly?1:0)); }
        catch(ActivityNotFoundException ex) { a.message("找不到系统文件选择器，请启用系统文件管理"); }
    }
}
