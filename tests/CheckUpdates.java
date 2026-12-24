package com.alice.toast;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

class CheckUpdates {
    private static String sha256(byte[] data) throws Exception {
        MessageDigest d = MessageDigest.getInstance("SHA-256");
        StringBuilder sb = new StringBuilder();
        for (byte b : d.digest(data)) sb.append(String.format(Locale.ROOT, "%02x", b & 255));
        return sb.toString();
    }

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

        // Multi-source payload (1 MiB) for burst/steady/drop tests
        byte[] payload = new byte[1024 * 1024];
        for (int i = 0; i < payload.length; i++) payload[i] = (byte) ((i * 31 + 17) & 0xff);
        String payloadSha = sha256(payload);
        List<String> switchRangeHeaders = new CopyOnWriteArrayList<>();

        // Burst-then-throttle server: instantly sends 256 KiB then crawls at ~64 KB/s
        server.createContext("/burst-trap", exchange -> {
            try {
                String range = exchange.getRequestHeaders().getFirst("Range");
                int start = 0, end = payload.length - 1;
                if (range != null && range.startsWith("bytes=")) {
                    String[] p = range.substring(6).split("-");
                    start = Integer.parseInt(p[0]);
                    end = Integer.parseInt(p[1]);
                }
                int len = end - start + 1;
                exchange.getResponseHeaders().set("Content-Type", "application/vnd.android.package-archive");
                exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + payload.length);
                exchange.sendResponseHeaders(206, len);
                OutputStream out = exchange.getResponseBody();
                int burstEnd = Math.min(end + 1, start + 262144);
                out.write(payload, start, burstEnd - start);
                out.flush();
                int pos = burstEnd;
                while (pos <= end) {
                    Thread.sleep(250);
                    int n = Math.min(16384, end - pos + 1);
                    out.write(payload, pos, n);
                    out.flush();
                    pos += n;
                }
            } catch (Exception ignored) {
            } finally { exchange.close(); }
        });

        // Early EOF server: sends 128 KiB and terminates prematurely
        server.createContext("/early-eof", exchange -> {
            try {
                String range = exchange.getRequestHeaders().getFirst("Range");
                int start = 0, end = payload.length - 1;
                if (range != null && range.startsWith("bytes=")) {
                    String[] p = range.substring(6).split("-");
                    start = Integer.parseInt(p[0]);
                    end = Integer.parseInt(p[1]);
                }
                exchange.getResponseHeaders().set("Content-Type", "application/vnd.android.package-archive");
                exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + payload.length);
                exchange.sendResponseHeaders(206, end - start + 1);
                OutputStream out = exchange.getResponseBody();
                out.write(payload, start, Math.min(131072, end - start + 1));
                out.flush();
            } catch (Exception ignored) {
            } finally { exchange.close(); }
        });

        // Higher-TTFB steady fast server for ranking / fallback / resume tests
        server.createContext("/fast-rank", exchange -> {
            try {
                String range = exchange.getRequestHeaders().getFirst("Range");
                if (range != null) switchRangeHeaders.add(range);
                Thread.sleep(60);
                int start = 0, end = payload.length - 1;
                int status = 200;
                if (range != null && range.startsWith("bytes=")) {
                    String[] p = range.substring(6).split("-");
                    start = Integer.parseInt(p[0]);
                    end = Integer.parseInt(p[1]);
                    status = 206;
                    exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + payload.length);
                }
                exchange.getResponseHeaders().set("Content-Type", "application/vnd.android.package-archive");
                exchange.sendResponseHeaders(status, end - start + 1);
                exchange.getResponseBody().write(payload, start, end - start + 1);
            } catch (Exception ignored) {
            } finally { exchange.close(); }
        });

        // Server that sends first 128 KiB fast then drops to ~100 KB/s (above 64 KB/s floor, triggers relative drop)
        server.createContext("/drop-mid", exchange -> {
            try {
                String range = exchange.getRequestHeaders().getFirst("Range");
                int start = 0, end = payload.length - 1;
                int status = 200;
                if (range != null && range.startsWith("bytes=")) {
                    String[] p = range.substring(6).split("-");
                    start = Integer.parseInt(p[0]);
                    end = Integer.parseInt(p[1]);
                    status = 206;
                    exchange.getResponseHeaders().set("Content-Range", "bytes " + start + "-" + end + "/" + payload.length);
                }
                exchange.getResponseHeaders().set("Content-Type", "application/vnd.android.package-archive");
                exchange.sendResponseHeaders(status, end - start + 1);
                OutputStream out = exchange.getResponseBody();
                int fastEnd = Math.min(end + 1, start + 131072);
                out.write(payload, start, fastEnd - start);
                out.flush();
                int pos = fastEnd;
                while (pos <= end) {
                    Thread.sleep(200);
                    int n = Math.min(20480, end - pos + 1);
                    out.write(payload, pos, n);
                    out.flush();
                    pos += n;
                }
            } catch (Exception ignored) {
            } finally { exchange.close(); }
        });

        // Bad servers: 502 and text/html
        server.createContext("/bad502", exchange -> {
            try { exchange.sendResponseHeaders(502, -1); }
            finally { exchange.close(); }
        });
        server.createContext("/badhtml", exchange -> {
            try {
                byte[] body = "<html>blocked</html>".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });

        // Controlled slow-but-valid single server for fallback completion test
        server.createContext("/slow-only", exchange -> {
            try {
                exchange.getResponseHeaders().set("Content-Type", "application/vnd.android.package-archive");
                exchange.sendResponseHeaders(200, payload.length);
                OutputStream out = exchange.getResponseBody();
                int pos = 0;
                while (pos < payload.length) {
                    int n = Math.min(131072, payload.length - pos);
                    out.write(payload, pos, n);
                    out.flush();
                    pos += n;
                    Thread.sleep(40);
                }
            } catch (Exception ignored) {
            } finally { exchange.close(); }
        });

        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newCachedThreadPool();
        server.setExecutor(executor);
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

            // Test 2: Burst-then-throttle and early EOF lose to steady fast source
            UpdateFile.TransferConfig steadyCfg = new UpdateFile.TransferConfig(
                1024 * 1024, 2000, 2000, 600, 1200, 400, 300, 262144, 65536, 100_000_000L,
                2000, 3000, 150L, 250L, 65536L, 0.25, 1_048_576L, 50L, true
            );
            List<UpdatePolicy.Source> rankList = Arrays.asList(
                new UpdatePolicy.Source("突发陷阱", base + "/burst-trap", false),
                new UpdatePolicy.Source("提前断流", base + "/early-eof", false),
                new UpdatePolicy.Source("稳态高速", base + "/fast-rank", false)
            );
            List<UpdatePolicy.Source> ranked = new UpdateFile(steadyCfg).rankCandidates(rankList, 0, payload.length);
            assert "稳态高速".equals(ranked.get(0).name) : "Expected steady fast source first, got " + ranked.get(0).name;

            // Test 3: Mid-stream relative speed drop (above 64 KB/s floor) auto-switches and resumes via Range
            Files.deleteIfExists(file);
            switchRangeHeaders.clear();
            List<String> phases = new CopyOnWriteArrayList<>();
            UpdateFile.TransferConfig relDropCfg = new UpdateFile.TransferConfig(
                10, 100, 100, 50, 80, 10, 10, 2, 2, 100_000_000L,
                2000, 4000, 150L, 300L, 16384L, 0.25, 1_048_576L, 50L, true
            );
            new UpdateFile(relDropCfg).receive(
                Arrays.asList(
                    new UpdatePolicy.Source("暴跌源", base + "/drop-mid", false),
                    new UpdatePolicy.Source("续传源", base + "/fast-rank", false)
                ),
                file.toFile(),
                payload.length,
                new UpdateFile.Listener() {
                    @Override public void onPhase(String message) { phases.add(message); }
                    @Override public void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate) {}
                }
            );
            UpdateFile.verify(file.toFile(), payload.length, payloadSha);
            assert switchRangeHeaders.stream().anyMatch(h -> !h.equals("bytes=0-" + (payload.length - 1)) && h.startsWith("bytes="))
                : "Expected resumed Range request, got " + switchRangeHeaders;

            // Test 4: 502 and text/html sources are skipped automatically
            Files.deleteIfExists(file);
            new UpdateFile(steadyCfg).receive(
                Arrays.asList(
                    new UpdatePolicy.Source("故障502", base + "/bad502", false),
                    new UpdatePolicy.Source("劫持HTML", base + "/badhtml", false),
                    new UpdatePolicy.Source("正常源", base + "/fast-rank", false)
                ),
                file.toFile(),
                payload.length,
                new UpdateFile.Listener() {
                    @Override public void onPhase(String message) {}
                    @Override public void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate) {}
                }
            );
            UpdateFile.verify(file.toFile(), payload.length, payloadSha);

            // Test 5: Manual switchSource() keeps .part and resumes on alternate source
            Files.deleteIfExists(file);
            switchRangeHeaders.clear();
            UpdateFile manualTransfer = new UpdateFile(relDropCfg);
            java.util.concurrent.atomic.AtomicBoolean triggered = new java.util.concurrent.atomic.AtomicBoolean(false);
            manualTransfer.receive(
                Arrays.asList(
                    new UpdatePolicy.Source("首源", base + "/drop-mid", false),
                    new UpdatePolicy.Source("备源", base + "/fast-rank", false)
                ),
                file.toFile(),
                payload.length,
                new UpdateFile.Listener() {
                    @Override public void onPhase(String message) {}
                    @Override public void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate) {
                        if (percent >= 5 && triggered.compareAndSet(false, true)) {
                            new Thread(manualTransfer::switchSource).start();
                        }
                    }
                }
            );
            assert triggered.get();
            UpdateFile.verify(file.toFile(), payload.length, payloadSha);

            // Test 6: Single/last slow source does NOT trigger slow cutoff loop and completes cleanly
            Files.deleteIfExists(file);
            UpdateFile.TransferConfig strictSlowCfg = new UpdateFile.TransferConfig(
                1024 * 1024, 2000, 2000, 500, 1000, 200, 200, 262144, 65536, 100_000_000L,
                2000, 4000, 100L, 150L, 100_000_000L, 0.25, 100_000_000L, 50L, true
            );
            new UpdateFile(strictSlowCfg).receive(
                Collections.singletonList(new UpdatePolicy.Source("慢单源", base + "/slow-only", false)),
                file.toFile(),
                payload.length,
                new UpdateFile.Listener() {
                    @Override public void onPhase(String message) {}
                    @Override public void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate) {}
                }
            );
            UpdateFile.verify(file.toFile(), payload.length, payloadSha);
        } finally {
            server.stop(0);
            executor.shutdownNow();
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

        // UpdatePolicy new helpers
        assert UpdatePolicy.manifestEndpoints("toast-skeuomorphic").equals(Arrays.asList(
            "https://download.tusi.cc/apps/toast-skeuomorphic/android/latest.json",
            "https://tusi.cc/apps/toast-skeuomorphic/android/latest.json"
        ));
        assert UpdatePolicy.validMirrorPrefix("https://fastgit.cc/");
        assert !UpdatePolicy.validMirrorPrefix("http://fastgit.cc/");
        assert !UpdatePolicy.validMirrorPrefix("https://fastgit.cc/sub/");
        assert !UpdatePolicy.validMirrorPrefix("https://fastgit.cc:8443/");
        String ghUrl = "https://github.com/Brhiza/tusi-icons/releases/download/toast-v1.12.0/a.apk";
        assert UpdatePolicy.validFallbackUrl(ghUrl, "a.apk");
        assert !UpdatePolicy.validFallbackUrl(ghUrl, "b.apk");
        assert !UpdatePolicy.validFallbackUrl(ghUrl.replace("Brhiza", "Other"), "a.apk");
        assert !UpdatePolicy.validFallbackUrl(ghUrl + "?x=1", "a.apk");

        // Public candidate sources include validated mirrors, primary, and GitHub direct
        List<UpdatePolicy.Source> pub = UpdatePolicy.candidateSources(
            url, ghUrl, "a.apk",
            Arrays.asList(
                new UpdatePolicy.Source("MirrorA", "https://fastgit.cc/", true),
                new UpdatePolicy.Source("Bad", "http://evil.test/", true)
            )
        );
        assert pub.size() == 3;
        assert "https://fastgit.cc/".equals(pub.get(0).url.substring(0, "https://fastgit.cc/".length()));
        assert pub.get(0).allowRedirect;
        assert url.equals(pub.get(1).url) && !pub.get(1).allowRedirect;
        assert ghUrl.equals(pub.get(2).url) && pub.get(2).allowRedirect;

        // Without remote mirrors, do not inject hardcoded third-party proxy domains
        List<UpdatePolicy.Source> noMirrorsNull = UpdatePolicy.candidateSources(url, ghUrl, "a.apk", null);
        assert noMirrorsNull.size() == 2;
        assert url.equals(noMirrorsNull.get(0).url) && !noMirrorsNull.get(0).allowRedirect;
        assert ghUrl.equals(noMirrorsNull.get(1).url) && noMirrorsNull.get(1).allowRedirect;

        List<UpdatePolicy.Source> noMirrorsEmpty = UpdatePolicy.candidateSources(url, ghUrl, "a.apk", Collections.emptyList());
        assert noMirrorsEmpty.size() == 2;
        assert url.equals(noMirrorsEmpty.get(0).url) && !noMirrorsEmpty.get(0).allowRedirect;
        assert ghUrl.equals(noMirrorsEmpty.get(1).url) && noMirrorsEmpty.get(1).allowRedirect;

        // Private app without fallbackUrl keeps only primary source
        List<UpdatePolicy.Source> priv = UpdatePolicy.candidateSources(url, "", "a.apk", null);
        assert priv.size() == 1 && url.equals(priv.get(0).url) && !priv.get(0).allowRedirect;

        // Redirect downgrade and private/loopback host rejection
        assert UpdatePolicy.resolveSafeRedirect("https://a.test/x", "https://b.test/y", false) != null;
        assert UpdatePolicy.resolveSafeRedirect("https://a.test/x", "http://b.test/y", false) == null;
        assert UpdatePolicy.resolveSafeRedirect("https://a.test/x", "http://127.0.0.1:8080/y", false) == null;
        assert UpdatePolicy.resolveSafeRedirect("https://a.test/x", "http://127.0.0.1:8080/y", true) != null;
        String[] blockedHosts = {
            "localhost", "127.0.0.1", "10.0.0.1", "172.16.0.5", "192.168.1.2",
            "169.254.1.1", "[::1]", "[fe80::1]", "printer.local"
        };
        for (String h : blockedHosts) {
            assert !UpdatePolicy.validMirrorPrefix("https://" + h + "/") : "Should block mirror host " + h;
            assert UpdatePolicy.resolveSafeRedirect("https://a.test/x", "https://" + h + "/y", false) == null
                : "Should block redirect host " + h;
        }
        // Verify dirty partial file is deleted on oversized SecurityException and unrecoverable 416
        com.sun.net.httpserver.HttpServer errSrv = com.sun.net.httpserver.HttpServer.create(
            new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        errSrv.createContext("/always416", ex -> {
            try { ex.sendResponseHeaders(416, -1); }
            finally { ex.close(); }
        });
        errSrv.createContext("/oversized", ex -> {
            try {
                ex.sendResponseHeaders(200, 0);
                ex.getResponseBody().write(new byte[]{1, 2, 3, 4});
            } finally { ex.close(); }
        });
        errSrv.start();
        Path dirty = Files.createTempFile("dirty", ".part");
        try {
            String errBase = "http://127.0.0.1:" + errSrv.getAddress().getPort();
            Files.writeString(dirty, "ab");
            try {
                new UpdateFile().receive(errBase + "/always416", dirty.toFile(), 3, p -> {});
                throw new AssertionError("Expected 416 failure");
            } catch (java.io.IOException expected) {
                assert !Files.exists(dirty) : "416 should delete dirty partial file";
            }
            Files.deleteIfExists(dirty);
            try {
                new UpdateFile().receive(errBase + "/oversized", dirty.toFile(), 3, p -> {});
                throw new AssertionError("Expected oversized SecurityException");
            } catch (SecurityException expected) {
                assert !Files.exists(dirty) : "Oversized SecurityException should delete dirty partial file";
            }
        } finally {
            errSrv.stop(0);
            Files.deleteIfExists(dirty);
        }
    }
}
