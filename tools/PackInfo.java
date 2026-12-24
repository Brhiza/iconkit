package com.alice.toast.custom;
public final class PackInfo extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView info=new android.widget.TextView(this);
        int pad=Math.round(22*getResources().getDisplayMetrics().density);
        info.setPadding(pad,pad,pad,pad);
        String notice=PackInfoConfig.ORIGINALS_COPYRIGHT.isEmpty()?"":"\n\n"+PackInfoConfig.ORIGINALS_COPYRIGHT+"。";
        info.setText("请在桌面设置的图标包中选择「"+getApplicationInfo().loadLabel(getPackageManager())+"」。"+notice);
        setContentView(info);
    }
}
