package com.alice.toast;

import android.widget.CheckBox;
import android.app.AlertDialog;
import android.content.*;
import iconkit.ThemeArchive.Format;

/** Encode the format and scope in the activity request so rotation cannot change the output. */
enum ExportDialog {
    APK("个性版 APK · 桌面图标包",null),
    COMPAT("vivo / iQOO · ITZ 兼容",Format.ITZ_COMPAT),
    XIAOMI("小米 / Redmi · MTZ",Format.MTZ),
    HUAWEI("华为 EMUI / 鸿蒙 · HWT",Format.HWT),
    HONOR("荣耀 MagicOS · HNT",Format.HNT),
    OPPO("ColorOS · THEME（推荐直接用 APK）",Format.COLOR),
    PNG("透明 PNG · ZIP",Format.ZIP),
    VIVO("vivo / iQOO · ITZ",Format.ITZ),
    MAGISK("Magisk 模块 · ZIP",Format.MAGISK);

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
        ExportDialog[] items={APK,HUAWEI,HONOR,XIAOMI,VIVO,OPPO,MAGISK,PNG};
        String[] labels=new String[items.length];
        for(int i=0;i<items.length;i++) labels[i]=items[i].label;
        new AlertDialog.Builder(a).setTitle("选择导出格式").setItems(labels,(d,i)->
            items[i].confirm(a,summary)).setNegativeButton("取消",null).show();
    }

    private String formatNote() {
        switch(this) {
            case PNG:
                return "192 × 192 透明 PNG，按包名命名。";
            case MAGISK:
                return "适用于 Magisk / KernelSU / APatch（自动适配 MIUI / HyperOS、OriginOS）。";
            case HUAWEI:
                return "已打包为完整主题壳（自动兼容 Activity 级多图应用）。放入内部存储 Huawei/Themes/ 后，在「主题 → 我的」应用或混搭只选「图标」。";
            case HONOR:
                return "已打包为完整主题壳并自动控容 ≤96 MB（优先本机应用，兼容多图应用）。放入 Honor/Themes/（新版 MagicOS 可放主题商店 Download/Honor/Themes/）后在混搭中只选「图标」。";
            case XIAOMI:
                return "已打包为完整主题壳。大陆稳定版需通过设计师账号或第三方工具导入后，在「混搭 → 图标」中应用。";
            case OPPO:
                return "ColorOS 12+ 桌面可直接套用吐司 APK（无试用限制，优先推荐）。导出的 .theme 为完整主题壳，第三方主题在部分版本有 5 分钟试用限制。";
            case VIVO:
            case COMPAT:
            default:
                return "已打包为完整主题壳（兼容 VFont / zTheme，自动控容 ≤2000 图）。新版 i主题不支持直接导入本地 ITZ，需用 VFont（配合 Shizuku）等工具应用。";
        }
    }

    private void confirm(MainActivity a,String summary) {
        AlertDialog.Builder dialog=new AlertDialog.Builder(a).setTitle(label).setNegativeButton("取消",null);
        if(this==APK) {
            dialog.setMessage(summary+"\n\n包含自动补齐和自选的包名、启动类。请保存在本机，导出时保持应用打开。")
                .setPositiveButton("选择位置",(d,i)->save(a,false));
        } else {
            String note=formatNote();
            CheckBox compat=this==VIVO?new CheckBox(a):null;
            if(compat!=null) {
                compat.setText("兼容模式 · 192 px（无额外留边）");
                dialog.setView(compat);
            }
            String scopeHint=(this==PNG || this==MAGISK)
                    ?"仅本机只打包当前可见的应用，完整图库包含未安装应用。"
                    :"推荐「仅本机应用」，体积更小、导入成功率更高；选「完整图库」且超出厂商上限时会自动优先保留本机应用。";
            dialog.setMessage(summary+"\n\n"+note+"\n\n"+scopeHint+"导出期间保持应用打开。")
                .setPositiveButton("仅本机应用（推荐）",(d,i)->selected(compat).save(a,true))
                .setNeutralButton("完整图库",(d,i)->selected(compat).save(a,false));
        }
        dialog.show();
    }
    private ExportDialog selected(CheckBox compat) {
        return compat!=null && compat.isChecked()?COMPAT:this;
    }
    private void save(MainActivity a,boolean deviceOnly) {
        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(this==APK?"application/vnd.android.package-archive":(this==PNG || this==MAGISK)?"application/zip":"application/octet-stream")
            .putExtra(Intent.EXTRA_TITLE,Product.PREFIX+(this==VIVO?"-320.":this==COMPAT?"-192.":this==MAGISK?"-magisk.":"-custom.")+(this==APK?"apk":format.suffix));
        try { a.startActivityForResult(intent,BASE+ordinal()*2+(deviceOnly?1:0)); }
        catch(ActivityNotFoundException ex) { a.message("找不到系统文件选择器，请启用系统文件管理"); }
    }
}
