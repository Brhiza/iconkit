package com.alice.toast;
class CheckUpdates {
    public static void main(String[] args) {
        long day=86400000L;
        assert !UpdatePolicy.due(false,0,36,0,day);
        assert UpdatePolicy.due(true,0,36,1,day+1);
        assert !UpdatePolicy.due(true,0,36,1,day);
        assert UpdatePolicy.due(false,36,36,0,day);
        assert !UpdatePolicy.due(false,36,37,0,day);
        assert !UpdatePolicy.notify(36,36,true,36,0);
        assert UpdatePolicy.notify(36,37,false,36,0);
        assert !UpdatePolicy.notify(36,37,true,36,37);
        assert !UpdatePolicy.notify(36,38,false,0,37);
        assert UpdatePolicy.notify(36,38,true,0,37);
        String url=UpdatePolicy.endpoint("a")+"1.0.0/a.apk";
        assert UpdatePolicy.valid("a","p","a","p","1.0.0","a.apk",url,1);
        assert !UpdatePolicy.valid("a","p","a","q","1.0.0","a.apk",url,1);
        assert !UpdatePolicy.valid("a","p","b","p","1.0.0","a.apk",url,1);
        assert !UpdatePolicy.valid("a","p","a","p","1.0.0","a.apk",url+"?url=test",1);
        assert !UpdatePolicy.valid("a","p","a","p","1.0.0","a.apk",url.replace("tusi.cc","example.org"),1);
    }
}
