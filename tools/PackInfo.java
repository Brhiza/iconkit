package com.alice.toast.custom;
public final class PackInfo extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView info=new android.widget.TextView(this);
        int pad=Math.round(22*getResources().getDisplayMetrics().density);
        info.setPadding(pad,pad,pad,pad);
        info.setText("请在桌面设置的图标包中选择「"+getApplicationInfo().loadLabel(getPackageManager())+"」。\n\n锤子原版图标版权归锤子科技所有。");
        setContentView(info);
    }
}
