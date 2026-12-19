package com.alice.toast;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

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

        Path file=Files.createTempFile("update",".part");
        com.sun.net.httpserver.HttpServer server=com.sun.net.httpserver.HttpServer.create(
            new java.net.InetSocketAddress("127.0.0.1",0),0);
        AtomicInteger rangeCalls=new AtomicInteger();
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
        server.createContext("/retry416",exchange->{
            try {
                String range=exchange.getRequestHeaders().getFirst("Range");
                if(range!=null && rangeCalls.getAndIncrement()==0) {
                    exchange.sendResponseHeaders(416,-1);
                    return;
                }
                exchange.sendResponseHeaders(200,3);
                exchange.getResponseBody().write(new byte[]{97,98,99});
            } finally {exchange.close();}
        });
        server.createContext("/full200",exchange->{
            try {
                exchange.sendResponseHeaders(200,3);
                exchange.getResponseBody().write(new byte[]{97,98,99});
            } finally {exchange.close();}
        });
        server.createContext("/truncated",exchange->{
            try {
                exchange.sendResponseHeaders(200,3);
                exchange.getResponseBody().write(new byte[]{97});
            } finally {exchange.close();}
        });
        server.createContext("/oversized",exchange->{
            try {
                exchange.sendResponseHeaders(200,0);
                exchange.getResponseBody().write(new byte[]{97,98,99,100});
            } finally {exchange.close();}
        });
        server.start();
        String base="http://127.0.0.1:"+server.getAddress().getPort();
        try {
            // 206 resume + verify
            Files.writeString(file,"a");
            new UpdateFile().receive(base+"/update",file.toFile(),3,percent->{});
            UpdateFile.verify(file.toFile(),3,sha);

            // 416 deletes bad .part and falls back to full download
            Files.writeString(file,"x");
            new UpdateFile().receive(base+"/retry416",file.toFile(),3,percent->{});
            UpdateFile.verify(file.toFile(),3,sha);
            assert rangeCalls.get()==1;

            // Server ignoring Range with 200 overwrites partial file cleanly
            Files.writeString(file,"z");
            new UpdateFile().receive(base+"/full200",file.toFile(),3,percent->{});
            UpdateFile.verify(file.toFile(),3,sha);

            // Local partial larger than target size resets automatically
            Files.writeString(file,"toolong");
            new UpdateFile().receive(base+"/full200",file.toFile(),3,percent->{});
            UpdateFile.verify(file.toFile(),3,sha);

            // Local partial already complete skips network
            new UpdateFile().receive(base+"/truncated",file.toFile(),3,percent->{});
            UpdateFile.verify(file.toFile(),3,sha);

            // Truncated stream throws EOFException
            Files.deleteIfExists(file);
            try {
                new UpdateFile().receive(base+"/truncated",file.toFile(),3,percent->{});
                throw new AssertionError("应抛 EOFException");
            } catch(java.io.EOFException expected) {}

            // Oversized stream throws SecurityException
            Files.deleteIfExists(file);
            try {
                new UpdateFile().receive(base+"/oversized",file.toFile(),3,percent->{});
                throw new AssertionError("应抛 SecurityException");
            } catch(SecurityException expected) {}

            // Bad hash deletes file
            Files.writeString(file,"abd");
            try {UpdateFile.verify(file.toFile(),3,sha); throw new AssertionError();}
            catch(SecurityException expected) {assert !Files.exists(file);}
        } finally {
            server.stop(0);
            Files.deleteIfExists(file);
        }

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
