package com.alice.toast;
class CheckUpdates {
    public static void main(String[] args) throws Exception {
        String sha="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        assert UpdateFile.metadata(3,sha);
        assert !UpdateFile.metadata(0,sha);
        assert !UpdateFile.metadata(3,"../bad");
        assert UpdateFile.append(206,"bytes 1-2/3",1,3);
        assert !UpdateFile.append(200,null,1,3);
        try {UpdateFile.append(206,"bytes 0-2/3",1,3); throw new AssertionError();}
        catch(java.io.IOException expected) {}
        java.nio.file.Path file=java.nio.file.Files.createTempFile("update",".part");
        com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(
            new java.net.InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/update",exchange->{
            try {
                if(!"bytes=1-2".equals(exchange.getRequestHeaders().getFirst("Range"))) {
                    exchange.sendResponseHeaders(400,-1);
                    return;
                }
                exchange.getResponseHeaders().set("Content-Range","bytes 1-2/3");
                exchange.sendResponseHeaders(206,2);
                exchange.getResponseBody().write(new byte[]{98,99});
            } finally {exchange.close();}
        });
        server.start();
        try {
            java.nio.file.Files.writeString(file,"a");
            new UpdateFile().receive("http://127.0.0.1:"+server.getAddress().getPort()+"/update",
                file.toFile(),3,percent->{});
        } finally {server.stop(0);}
        UpdateFile.verify(file.toFile(),3,sha);
        java.nio.file.Files.writeString(file,"abd");
        try {UpdateFile.verify(file.toFile(),3,sha); throw new AssertionError();}
        catch(SecurityException expected) {assert !java.nio.file.Files.exists(file);}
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
