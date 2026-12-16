package com.alice.toast;

final class UpdatePolicy {
    static boolean due(boolean automatic,int pending,int installed,long last,long now) {
        return (automatic || pending>=installed) && (last==0 || now<last || now-last>=86400000L);
    }

    static boolean notify(int installed,int latest,boolean automatic,int pending,int shown) {
        return latest>installed && latest>shown && (automatic || pending>=installed);
    }

    static boolean valid(String id,String pkg,String actualId,String actualPackage,String version,
                         String file,String url,int code) {
        return id.equals(actualId) && pkg.equals(actualPackage) && code>0
            && version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
            && file.matches("[a-zA-Z0-9_][a-zA-Z0-9_.-]*\\.apk")
            && url.equals(endpoint(id)+version+"/"+file);
    }

    static String endpoint(String id) {
        return "https://download.tusi.cc/apps/"+id+"/android/";
    }
}
