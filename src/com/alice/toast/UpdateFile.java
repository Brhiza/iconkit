package com.alice.toast;

import java.io.*;
import java.net.*;
import java.security.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Multi-source adaptive downloader with sustained steady-state probing, drop switching, and safe redirects. */
final class UpdateFile {
    interface Progress { void report(int percent); }

    interface Listener {
        void onPhase(String message);
        void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate);
    }

    static final class TransferConfig {
        final int probeBytes;
        final int probeConnectTimeoutMs;
        final int probeReadTimeoutMs;
        final int probeSampleMs;
        final int probeTotalTimeoutMs;
        final int probeGraceMs;
        final int probeFastGraceMs;
        final int probeWarmBytes;
        final int probeMinValidBytes;
        final long fastBytesPerSec;
        final int connectTimeoutMs;
        final int readTimeoutMs;
        final long warmUpMs;
        final long slowWindowMs;
        final long minBytesPerSec;
        final double relativeSlowRatio;
        final long relativeSlowCeilingBps;
        final long progressIntervalMs;
        final boolean allowLocalHttpRedirect;

        TransferConfig(
            int probeBytes,
            int probeConnectTimeoutMs,
            int probeReadTimeoutMs,
            int probeSampleMs,
            int probeTotalTimeoutMs,
            int probeGraceMs,
            int probeFastGraceMs,
            int probeWarmBytes,
            int probeMinValidBytes,
            long fastBytesPerSec,
            int connectTimeoutMs,
            int readTimeoutMs,
            long warmUpMs,
            long slowWindowMs,
            long minBytesPerSec,
            double relativeSlowRatio,
            long relativeSlowCeilingBps,
            long progressIntervalMs,
            boolean allowLocalHttpRedirect
        ) {
            this.probeBytes = probeBytes;
            this.probeConnectTimeoutMs = probeConnectTimeoutMs;
            this.probeReadTimeoutMs = probeReadTimeoutMs;
            this.probeSampleMs = probeSampleMs;
            this.probeTotalTimeoutMs = probeTotalTimeoutMs;
            this.probeGraceMs = probeGraceMs;
            this.probeFastGraceMs = probeFastGraceMs;
            this.probeWarmBytes = probeWarmBytes;
            this.probeMinValidBytes = probeMinValidBytes;
            this.fastBytesPerSec = fastBytesPerSec;
            this.connectTimeoutMs = connectTimeoutMs;
            this.readTimeoutMs = readTimeoutMs;
            this.warmUpMs = warmUpMs;
            this.slowWindowMs = slowWindowMs;
            this.minBytesPerSec = minBytesPerSec;
            this.relativeSlowRatio = relativeSlowRatio;
            this.relativeSlowCeilingBps = relativeSlowCeilingBps;
            this.progressIntervalMs = progressIntervalMs;
            this.allowLocalHttpRedirect = allowLocalHttpRedirect;
        }

        static TransferConfig defaults() {
            return new TransferConfig(
                1024 * 1024,      // 1 MiB sustained probe cap
                4000,             // probe connect timeout
                3000,             // probe read timeout
                2500,             // 2.5s sustained body sampling window
                4500,             // 4.5s total probe deadline
                800,              // grace after first complete 1 MiB
                200,              // shortened grace if >= 8 MB/s
                262144,           // skip first 256 KiB burst
                65536,            // min valid bytes within window
                8_000_000L,       // 8 MB/s fast threshold
                8000,             // download connect timeout
                12000,            // download read timeout
                6000L,            // slow-switch warm-up
                6000L,            // slow-switch observation window
                262144L,          // 256 KB/s floor for >=10 MiB APK
                0.25,             // relative drop threshold: <25% of peak
                1_048_576L,       // relative drop applies only when below 1 MB/s
                500L,             // progress callback interval
                false
            );
        }
    }

    private static final int MAX_REDIRECTS = 5;
    private static final long LARGE_FILE_THRESHOLD = 10_485_760L; // 10 MiB

    static boolean metadata(long size,String hash) {
        return size>0 && size<=Integer.MAX_VALUE && hash.matches("[0-9a-f]{64}");
    }

    static boolean append(int status,String range,long offset,long size) throws IOException {
        if(status==200) return false;
        if(status==206 && ("bytes "+offset+"-"+(size-1)+"/"+size).equals(range)) return true;
        throw new IOException("下载响应异常，请稍后重试");
    }

    static void verify(File file,long size,String hash) throws IOException {
        MessageDigest digest;
        try {digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException e) {throw new AssertionError(e);}
        byte[] buffer=new byte[131072];
        try(InputStream in=new FileInputStream(file)) {
            for(int n;(n=in.read(buffer))!=-1;) {
                if(Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                digest.update(buffer,0,n);
            }
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:digest.digest()) hex.append(String.format(Locale.ROOT,"%02x",b&255));
        if(file.length()!=size || !hash.contentEquals(hex)) {
            file.delete();
            throw new SecurityException("安装包校验失败，请重新下载");
        }
    }

    private final TransferConfig config;
    private final Object connLock = new Object();
    private HttpURLConnection connection;
    private final CopyOnWriteArrayList<HttpURLConnection> probeConnections = new CopyOnWriteArrayList<>();
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicBoolean switchRequested = new AtomicBoolean(false);

    UpdateFile() {
        this(TransferConfig.defaults());
    }

    UpdateFile(TransferConfig config) {
        this.config = config;
    }

    void disconnect() {
        HttpURLConnection active;
        synchronized (connLock) {
            cancelled.set(true);
            active = connection;
            connection = null;
        }
        if (active != null) active.disconnect();
        for (HttpURLConnection probe : probeConnections) {
            try { probe.disconnect(); } catch (Exception ignored) {}
        }
        probeConnections.clear();
    }

    void switchSource() {
        HttpURLConnection active;
        synchronized (connLock) {
            switchRequested.set(true);
            active = connection;
            connection = null;
        }
        if (active != null) active.disconnect();
    }

    private static boolean isHtml(HttpURLConnection c) {
        String ct = c.getContentType();
        return ct != null && ct.toLowerCase(Locale.ROOT).contains("text/html");
    }

    private HttpURLConnection openFollowingRedirects(
        UpdatePolicy.Source source,
        String rangeHeader,
        int connectTimeoutMs,
        int readTimeoutMs,
        boolean trackProbe
    ) throws IOException {
        String current = source.url;
        for (int hops = 0; hops <= MAX_REDIRECTS; hops++) {
            if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException();
            }
            HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setConnectTimeout(connectTimeoutMs);
            c.setReadTimeout(readTimeoutMs);
            c.setRequestProperty("Accept", "application/vnd.android.package-archive");
            c.setRequestProperty("Accept-Encoding", "identity");
            if (rangeHeader != null) {
                c.setRequestProperty("Range", rangeHeader);
            }
            if (trackProbe) {
                synchronized (connLock) {
                    if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                        c.disconnect();
                        throw new InterruptedIOException();
                    }
                    probeConnections.add(c);
                }
            } else {
                synchronized (connLock) {
                    if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                        c.disconnect();
                        throw new InterruptedIOException();
                    }
                    if (switchRequested.get()) {
                        c.disconnect();
                        throw new ManualSwitchException();
                    }
                    connection = c;
                }
            }
            int code;
            try {
                code = c.getResponseCode();
            } catch (IOException e) {
                if (trackProbe) {
                    probeConnections.remove(c);
                } else {
                    synchronized (connLock) {
                        if (connection == c) connection = null;
                    }
                }
                c.disconnect();
                if (!trackProbe && switchRequested.get()) {
                    throw new ManualSwitchException();
                }
                throw e;
            }
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String location = c.getHeaderField("Location");
                if (trackProbe) {
                    probeConnections.remove(c);
                } else {
                    synchronized (connLock) {
                        if (connection == c) connection = null;
                    }
                }
                c.disconnect();
                if (!source.allowRedirect || hops == MAX_REDIRECTS) {
                    throw new IOException("不允许的下载重定向");
                }
                String next = UpdatePolicy.resolveSafeRedirect(current, location, config.allowLocalHttpRedirect);
                if (next == null) {
                    throw new IOException("不安全的重定向地址");
                }
                current = next;
                continue;
            }
            return c;
        }
        throw new IOException("重定向次数过多");
    }

    private static final class ProbeResult {
        final UpdatePolicy.Source source;
        final double score;
        final long steadyBps;
        final boolean partialOk;
        final boolean complete;

        ProbeResult(UpdatePolicy.Source source, double score, long steadyBps, boolean partialOk, boolean complete) {
            this.source = source;
            this.score = score;
            this.steadyBps = steadyBps;
            this.partialOk = partialOk;
            this.complete = complete;
        }
    }

    private static final class RankOutcome {
        final List<UpdatePolicy.Source> ordered;
        final Map<String, Long> probedSpeedByUrl;

        RankOutcome(List<UpdatePolicy.Source> ordered, Map<String, Long> probedSpeedByUrl) {
            this.ordered = ordered;
            this.probedSpeedByUrl = probedSpeedByUrl;
        }
    }

    List<UpdatePolicy.Source> rankCandidates(List<UpdatePolicy.Source> candidates, long offset, long size) {
        return rankCandidatesWithMetrics(candidates, offset, size).ordered;
    }

    private RankOutcome rankCandidatesWithMetrics(List<UpdatePolicy.Source> candidates, long offset, long size) {
        if (candidates.size() <= 1 || offset >= size) {
            return new RankOutcome(new ArrayList<>(candidates), Collections.emptyMap());
        }
        long want = Math.min(config.probeBytes, size - offset);
        long end = offset + want - 1;
        long effWarmBytes = Math.min(config.probeWarmBytes, want / 4);
        long effMinValidBytes = Math.min(config.probeMinValidBytes, want);
        long effMinSteadyBytes = Math.min(262144L, Math.max(1L, want - effWarmBytes));
        String rangeHeader = "bytes=" + offset + "-" + end;
        String expectedRange = "bytes " + offset + "-" + end + "/" + size;

        int threads = Math.min(candidates.size(), 4);
        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "toast-probe");
            t.setDaemon(true);
            return t;
        });

        CopyOnWriteArrayList<ProbeResult> results = new CopyOnWriteArrayList<>();
        AtomicBoolean stop = new AtomicBoolean(false);
        AtomicInteger remaining = new AtomicInteger(candidates.size());
        AtomicLong deadlineNanos = new AtomicLong(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(config.probeTotalTimeoutMs));
        AtomicBoolean gotFirstComplete = new AtomicBoolean(false);
        CountDownLatch allDone = new CountDownLatch(candidates.size());

        try {
            for (UpdatePolicy.Source source : candidates) {
                pool.execute(() -> {
                    HttpURLConnection c = null;
                    long tb = 0L;
                    long received = 0L;
                    long warmAtBytes = 0L;
                    long warmNanos = 0L;
                    long sampleEndNanos = Long.MAX_VALUE;
                    boolean validHeader = false;
                    boolean partialOk = false;
                    boolean stoppedByWindow = false;
                    boolean naturalEof = false;
                    try {
                        if (stop.get() || cancelled.get()) return;
                        c = openFollowingRedirects(source, rangeHeader, config.probeConnectTimeoutMs, config.probeReadTimeoutMs, true);
                        if (stop.get() || cancelled.get() || isHtml(c)) return;
                        int code = c.getResponseCode();
                        if (code == 206 && expectedRange.equals(c.getHeaderField("Content-Range"))) {
                            validHeader = true;
                            partialOk = true;
                        } else if (offset == 0 && code == 200) {
                            long cl = c.getContentLengthLong();
                            if (cl < 0 || cl == size) {
                                validHeader = true;
                                partialOk = false;
                            }
                        }
                        if (!validHeader) return;
                        tb = System.nanoTime();
                        if (config.probeSampleMs > 0) {
                            sampleEndNanos = tb + TimeUnit.MILLISECONDS.toNanos(config.probeSampleMs);
                        }
                        byte[] buf = new byte[32768];
                        try (InputStream in = c.getInputStream()) {
                            while (received < want) {
                                if (stop.get() || cancelled.get() || System.nanoTime() >= sampleEndNanos) {
                                    stoppedByWindow = true;
                                    break;
                                }
                                int maxRead = (int) Math.min(buf.length, want - received);
                                int n = in.read(buf, 0, maxRead);
                                if (n == -1) {
                                    if (received < want && !stop.get() && System.nanoTime() < sampleEndNanos) {
                                        naturalEof = true;
                                    }
                                    break;
                                }
                                received += n;
                                if (warmNanos == 0L && effWarmBytes > 0L && received >= effWarmBytes) {
                                    warmAtBytes = received;
                                    warmNanos = Math.max(1L, System.nanoTime() - tb);
                                }
                            }
                        }
                    } catch (IOException ignored) {
                        if (stop.get() || System.nanoTime() >= sampleEndNanos) {
                            stoppedByWindow = true;
                        }
                    } finally {
                        long now = System.nanoTime();
                        if (stop.get() || now >= sampleEndNanos) {
                            stoppedByWindow = true;
                        }
                        boolean complete = validHeader && received >= want;
                        boolean validWindowed = validHeader && !naturalEof && stoppedByWindow && received >= effMinValidBytes;
                        if (complete || validWindowed) {
                            double bodySec = Math.max(0.005, (now - tb) / 1e9);
                            double avgBps = received / bodySec;
                            double steadyBps = avgBps;
                            if (warmNanos > 0L) {
                                long steadyBytes = received - warmAtBytes;
                                double steadyMs = (now - tb - warmNanos) / 1e6;
                                if (steadyBytes >= effMinSteadyBytes && steadyMs >= 150.0) {
                                    steadyBps = steadyBytes / Math.max(0.005, steadyMs / 1000.0);
                                }
                            }
                            double score = (steadyBps * 0.8 + avgBps * 0.2) * (partialOk ? 1.0 : 0.7);
                            results.add(new ProbeResult(source, score, (long) steadyBps, partialOk, complete));
                            if (complete && gotFirstComplete.compareAndSet(false, true)) {
                                long grace = steadyBps >= config.fastBytesPerSec ? config.probeFastGraceMs : config.probeGraceMs;
                                long graceEnd = now + TimeUnit.MILLISECONDS.toNanos(grace);
                                deadlineNanos.accumulateAndGet(graceEnd, Math::min);
                            }
                        }
                        if (c != null) {
                            probeConnections.remove(c);
                            c.disconnect();
                        }
                        remaining.decrementAndGet();
                        allDone.countDown();
                    }
                });
            }

            while (remaining.get() > 0 && !cancelled.get()) {
                long leftMs = TimeUnit.NANOSECONDS.toMillis(deadlineNanos.get() - System.nanoTime());
                if (leftMs <= 0) break;
                try {
                    allDone.await(Math.min(leftMs, 50L), TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    cancelled.set(true);
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        } finally {
            stop.set(true);
            for (HttpURLConnection probe : probeConnections) {
                try { probe.disconnect(); } catch (Exception ignored) {}
            }
            probeConnections.clear();
            pool.shutdownNow();
        }

        List<ProbeResult> scored = new ArrayList<>(results);
        scored.sort(Comparator.comparingDouble((ProbeResult r) -> r.score).reversed());

        List<UpdatePolicy.Source> ordered = new ArrayList<>();
        Map<String, Long> probedSpeedByUrl = new HashMap<>();
        Set<String> seen = new LinkedHashSet<>();
        for (ProbeResult r : scored) {
            if (seen.add(r.source.url)) {
                ordered.add(r.source);
                probedSpeedByUrl.put(r.source.url, r.steadyBps);
            }
        }
        for (UpdatePolicy.Source s : candidates) {
            if (seen.add(s.url)) ordered.add(s);
        }
        return new RankOutcome(ordered, probedSpeedByUrl);
    }

    private static final class SlowSourceException extends IOException {
        SlowSourceException(String message) { super(message); }
    }

    private static final class ManualSwitchException extends IOException {
        ManualSwitchException() { super("用户切换线路"); }
    }

    void receive(String url, File partial, long size, Progress progress) throws IOException {
        UpdatePolicy.Source single = new UpdatePolicy.Source("下载源", url, false);
        receive(Collections.singletonList(single), partial, size, new Listener() {
            @Override public void onPhase(String message) {}
            @Override public void onProgress(int percent, long bytesPerSec, String sourceName, boolean hasAlternate) {
                progress.report(percent);
            }
        });
    }

    void receive(List<UpdatePolicy.Source> candidates, File partial, long size, Listener listener) throws IOException {
        cancelled.set(false);
        switchRequested.set(false);
        if (candidates == null || candidates.isEmpty()) {
            throw new IOException("无可用下载线路");
        }
        long offset = partial.length();
        if (offset == size) return;
        if (offset > size) {
            partial.delete();
            offset = 0;
        }
        File parent = partial.getParentFile();
        if (parent != null && parent.getUsableSpace() < size - offset) {
            throw new IOException("空间不足");
        }

        List<UpdatePolicy.Source> ranked;
        Map<String, Long> initialSpeedByUrl;
        if (candidates.size() > 1) {
            listener.onPhase("正在持续测速优选线路…");
            RankOutcome outcome = rankCandidatesWithMetrics(candidates, offset, size);
            ranked = outcome.ordered;
            initialSpeedByUrl = outcome.probedSpeedByUrl;
            if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                throw new InterruptedIOException();
            }
        } else {
            ranked = new ArrayList<>(candidates);
            initialSpeedByUrl = Collections.emptyMap();
        }

        Map<String, Long> avgSpeedByUrl = new HashMap<>(initialSpeedByUrl);
        IOException lastError = null;
        int totalRounds = ranked.size() > 1 ? 2 : 1;

        for (int round = 0; round < totalRounds; round++) {
            List<UpdatePolicy.Source> order = new ArrayList<>(ranked);
            if (round == 1) {
                order.sort((a, b) -> Long.compare(
                    avgSpeedByUrl.getOrDefault(b.url, 0L),
                    avgSpeedByUrl.getOrDefault(a.url, 0L)
                ));
            }
            for (int i = 0; i < order.size(); i++) {
                if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                    throw new InterruptedIOException();
                }
                UpdatePolicy.Source source = order.get(i);
                boolean hasMoreInRound = (i + 1 < order.size());
                boolean allowSlowSwitch = (round == 0 && ranked.size() > 1 && hasMoreInRound);
                boolean hasAlternate = ranked.size() > 1;
                long seedPeakBps = avgSpeedByUrl.getOrDefault(source.url, 0L);
                switchRequested.set(false);

                try {
                    long avg = downloadFromSource(source, partial, size, allowSlowSwitch, hasAlternate, seedPeakBps, listener);
                    avgSpeedByUrl.put(source.url, avg);
                    return;
                } catch (SecurityException e) {
                    partial.delete();
                    throw e;
                } catch (InterruptedIOException e) {
                    if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                        throw e;
                    }
                    lastError = e;
                    if (switchRequested.get()) {
                        listener.onPhase("正在切换其他线路…");
                    } else if (hasMoreInRound) {
                        listener.onPhase("线路连接中断，正在自动切换…");
                    }
                } catch (ManualSwitchException e) {
                    listener.onPhase("正在切换其他线路…");
                    lastError = e;
                    if (!hasMoreInRound && round == totalRounds - 1) {
                        round = -1;
                        break;
                    }
                } catch (SlowSourceException e) {
                    avgSpeedByUrl.put(source.url, 0L);
                    lastError = e;
                    listener.onPhase("当前线路较慢，正在切换更快线路…");
                } catch (IOException e) {
                    if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                        throw new InterruptedIOException();
                    }
                    if ("空间不足".equals(e.getMessage())) {
                        throw e;
                    }
                    lastError = e;
                    if (switchRequested.get()) {
                        listener.onPhase("正在切换其他线路…");
                    } else if (hasMoreInRound || round + 1 < totalRounds) {
                        listener.onPhase("当前线路不可用，正在自动切换…");
                    }
                }
            }
        }
        throw lastError != null ? lastError : new IOException("下载中断，请稍后重试");
    }

    private long downloadFromSource(
        UpdatePolicy.Source source,
        File partial,
        long size,
        boolean allowSlowSwitch,
        boolean hasAlternate,
        long seedPeakBps,
        Listener listener
    ) throws IOException {
        long absoluteFloor = size >= LARGE_FILE_THRESHOLD ? config.minBytesPerSec : Math.min(config.minBytesPerSec, 65536L);
        for (int rangeAttempt = 0; rangeAttempt < 2; rangeAttempt++) {
            long offset = partial.length();
            if (offset == size) return 0L;
            if (offset > size) {
                partial.delete();
                offset = 0;
            }
            String rangeHeader = offset > 0 ? "bytes=" + offset + "-" + (size - 1) : null;
            if (offset > 0) {
                listener.onProgress((int) (offset * 100 / size), 0L, source.name, hasAlternate);
            }
            HttpURLConnection c = openFollowingRedirects(
                source, rangeHeader, config.connectTimeoutMs, config.readTimeoutMs, false
            );
            boolean restartFromZero = false;
            try {
                if (switchRequested.get()) throw new ManualSwitchException();
                if (isHtml(c)) throw new IOException("响应内容异常");
                int code = c.getResponseCode();
                boolean resume;
                try {
                    resume = append(code, c.getHeaderField("Content-Range"), offset, size);
                } catch (IOException badRange) {
                    if (code == 416) {
                        partial.delete();
                        if (offset > 0 && rangeAttempt == 0) {
                            restartFromZero = true;
                            resume = false;
                        } else {
                            throw badRange;
                        }
                    } else if (offset > 0 && rangeAttempt == 0 && code == 206) {
                        partial.delete();
                        restartFromZero = true;
                        resume = false;
                    } else {
                        throw badRange;
                    }
                }
                if (!restartFromZero) {
                    if (!resume) offset = 0;
                    long length = c.getContentLengthLong();
                    if (length >= 0 && length != size - offset) {
                        throw new IOException("安装包大小不符");
                    }
                    File parent = partial.getParentFile();
                    if (parent != null && parent.getUsableSpace() < size - offset) {
                        throw new IOException("空间不足");
                    }
                    long startMs = System.currentTimeMillis();
                    long bytesDownloaded = 0;
                    long windowStartMs = startMs;
                    long windowBytes = 0;
                    long peakBps = seedPeakBps;
                    long slowSinceMs = 0;
                    long lastReportMs = 0;
                    int displayed = -1;
                    byte[] block = new byte[131072];
                    try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(partial, resume)) {
                        for (int n; (n = in.read(block)) != -1; ) {
                            if (cancelled.get() || Thread.currentThread().isInterrupted()) {
                                out.flush();
                                throw new InterruptedIOException();
                            }
                            if (switchRequested.get()) {
                                out.flush();
                                throw new ManualSwitchException();
                            }
                            if (offset + n > size) {
                                partial.delete();
                                throw new SecurityException("安装包大小异常，请重新下载");
                            }
                            out.write(block, 0, n);
                            offset += n;
                            bytesDownloaded += n;
                            windowBytes += n;

                            long now = System.currentTimeMillis();
                            long elapsed = now - startMs;
                            long winElapsed = now - windowStartMs;
                            int percent = (int) (offset * 100 / size);
                            long curBps = winElapsed > 0 ? (windowBytes * 1000L / winElapsed)
                                : (elapsed > 0 ? (bytesDownloaded * 1000L / elapsed) : 0L);
                            if (elapsed >= Math.min(500L, config.warmUpMs) && curBps > peakBps) {
                                peakBps = curBps;
                            }
                            if (percent != displayed || now - lastReportMs >= config.progressIntervalMs) {
                                displayed = percent;
                                lastReportMs = now;
                                listener.onProgress(percent, curBps, source.name, hasAlternate);
                            }

                            if (allowSlowSwitch && elapsed >= config.warmUpMs && winElapsed >= 200L) {
                                long winBps = windowBytes * 1000L / winElapsed;
                                long relativeFloor = Math.min(
                                    config.relativeSlowCeilingBps,
                                    (long) (peakBps * config.relativeSlowRatio)
                                );
                                long effectiveThreshold = Math.max(absoluteFloor, relativeFloor);
                                if (winBps < effectiveThreshold) {
                                    if (slowSinceMs == 0) {
                                        slowSinceMs = now;
                                    } else if (now - slowSinceMs >= config.slowWindowMs) {
                                        out.flush();
                                        throw new SlowSourceException("线路速率过低");
                                    }
                                } else {
                                    slowSinceMs = 0;
                                }
                                if (winElapsed >= config.slowWindowMs) {
                                    windowStartMs = now;
                                    windowBytes = 0;
                                }
                            }
                        }
                        out.flush();
                    } catch (IOException e) {
                        if (switchRequested.get()) throw new ManualSwitchException();
                        throw e;
                    }
                    if (offset != size) throw new EOFException();
                    long totalMs = Math.max(1L, System.currentTimeMillis() - startMs);
                    return bytesDownloaded * 1000L / totalMs;
                }
            } finally {
                synchronized (connLock) {
                    if (connection == c) connection = null;
                }
                c.disconnect();
            }
        }
        throw new IOException("下载响应异常，请稍后重试");
    }
}
