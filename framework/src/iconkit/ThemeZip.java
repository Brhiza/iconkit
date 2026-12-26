package iconkit;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.CRC32;
import java.util.zip.Deflater;

/**
 * Standard ZIP writer for vendor theme archives.
 *
 * Writes real CRC-32 and sizes in every local file header (no data descriptor,
 * flags=0x0800 UTF-8 only), uniform DOS/FAT origin (create_system=0) with
 * archive/directory external attributes (0x20 / 0x10), explicit STORED folder
 * entries, optional entry/byte limits, and case-insensitive duplicate checks.
 */
final class ThemeZip implements Closeable {
    private static final int LOCAL_SIG = 0x04034b50;
    private static final int CENTRAL_SIG = 0x02014b50;
    private static final int END_SIG = 0x06054b50;
    private static final int VERSION_NEEDED = 20;
    private static final int VERSION_MADE_BY = 0x0014; // DOS/FAT (0) + ZIP 2.0 (20)
    private static final int FLAG_UTF8 = 0x0800; // bit 3 (data descriptor) is NEVER set
    private static final int METHOD_STORED = 0;
    private static final int METHOD_DEFLATED = 8;
    private static final int ATTR_DIR = 0x10;
    private static final int ATTR_FILE = 0x20;
    private static final long MAX_ZIP32 = 0xFFFFFFFFL;
    private static final int BUFFER_SIZE = 65536;
    private static final int END_SIZE = 22;
    private static final int LOCAL_FIXED = 30;
    private static final int CENTRAL_FIXED = 46;

    private final OutputStream out;
    private final ByteArrayOutputStream central = new ByteArrayOutputStream(8192);
    private final Set<String> lowerNames = new HashSet<>();
    private boolean caseSensitive;
    private final int dosTime;
    private final int dosDate;
    private long offset;
    private int entries;
    private int maxEntries = Integer.MAX_VALUE;
    private long maxBytes = Long.MAX_VALUE;
    private boolean finished;
    private boolean aborted;
    private BooleanSupplier cancelled;

    ThemeZip(OutputStream out) {
        this(out, System.currentTimeMillis());
    }

    ThemeZip(OutputStream out, long timestampMillis) {
        this.out = out instanceof BufferedOutputStream ? out : new BufferedOutputStream(out, BUFFER_SIZE);
        Calendar cal = Calendar.getInstance(TimeZone.getDefault(), Locale.ROOT);
        cal.setTimeInMillis(timestampMillis);
        int year = cal.get(Calendar.YEAR);
        if (year < 1980) year = 1980;
        if (year > 2107) year = 2107;
        int month = cal.get(Calendar.MONTH) + 1;
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int minute = cal.get(Calendar.MINUTE);
        int second = cal.get(Calendar.SECOND) / 2;
        this.dosDate = ((year - 1980) << 9) | (month << 5) | day;
        this.dosTime = (hour << 11) | (minute << 5) | second;
    }

    void setLimits(int maxEntries, long maxBytes) {
        this.maxEntries = maxEntries;
        this.maxBytes = maxBytes;
    }

    void setCancelled(BooleanSupplier cancelled) {
        this.cancelled = cancelled;
    }

    void setCaseSensitive(boolean caseSensitive) {
        this.caseSensitive = caseSensitive;
    }

    private String key(String name) {
        return caseSensitive ? name : name.toLowerCase(Locale.ROOT);
    }

    private void checkCancel() throws InterruptedIOException {
        if (cancelled != null && cancelled.getAsBoolean()) {
            throw new InterruptedIOException("已取消导出");
        }
    }

    int count() {
        return entries;
    }

    long size() {
        return offset + central.size() + END_SIZE;
    }

    boolean hasLower(String name) {
        return lowerNames.contains(key(name));
    }

    void abort() {
        aborted = true;
    }

    private static void validatePath(String name, boolean dir) throws IOException {
        if (name == null || name.isEmpty() || name.startsWith("/") || name.indexOf('\\') >= 0
                || name.indexOf(':') >= 0) {
            throw new IOException("主题压缩路径无效");
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c < 32 || c == 127) throw new IOException("主题压缩路径包含非法字符");
        }
        String check = dir ? name.substring(0, name.length() - 1) : name;
        if (check.isEmpty()) throw new IOException("主题压缩路径无效");
        int start = 0;
        while (start <= check.length()) {
            int slash = check.indexOf('/', start);
            String seg = slash < 0 ? check.substring(start) : check.substring(start, slash);
            if (seg.isEmpty() || seg.equals(".") || seg.equals("..")) {
                throw new IOException("主题压缩路径无效");
            }
            if (slash < 0) break;
            start = slash + 1;
        }
        if (name.getBytes(StandardCharsets.UTF_8).length > 0xFFFF) {
            throw new IOException("主题压缩路径过长");
        }
    }

    private List<String> missingParents(String path) {
        List<String> parents = new ArrayList<>();
        int idx = path.indexOf('/');
        while (idx > 0) {
            String dir = path.substring(0, idx + 1);
            if (!lowerNames.contains(key(dir))) {
                parents.add(dir);
            }
            idx = path.indexOf('/', idx + 1);
        }
        return parents;
    }

    private static long entryOverhead(String name) {
        int len = name.getBytes(StandardCharsets.UTF_8).length;
        return LOCAL_FIXED + CENTRAL_FIXED + 2L * len;
    }

    private boolean canFit(List<String> dirs, String name, long compressedSize) {
        int addEntries = dirs.size() + 1;
        if ((long) entries + addEntries > maxEntries || (long) entries + addEntries > 0xFFFFL) return false;
        long addBytes = entryOverhead(name) + compressedSize;
        long localBytes = LOCAL_FIXED + name.getBytes(StandardCharsets.UTF_8).length + compressedSize;
        for (String d : dirs) {
            addBytes += entryOverhead(d);
            localBytes += LOCAL_FIXED + d.getBytes(StandardCharsets.UTF_8).length;
        }
        if (offset + localBytes > MAX_ZIP32) return false;
        if (maxBytes != Long.MAX_VALUE && size() + addBytes > maxBytes) return false;
        return true;
    }

    boolean folder(String rawName) throws IOException {
        ensureOpen();
        String name = rawName.endsWith("/") ? rawName : rawName + "/";
        validatePath(name, true);
        if (hasLower(name)) return false;
        List<String> parents = missingParents(name.substring(0, name.length() - 1));
        long addBytes = entryOverhead(name);
        long localBytes = LOCAL_FIXED + name.getBytes(StandardCharsets.UTF_8).length;
        for (String p : parents) {
            addBytes += entryOverhead(p);
            localBytes += LOCAL_FIXED + p.getBytes(StandardCharsets.UTF_8).length;
        }
        if ((long) entries + parents.size() + 1 > maxEntries
                || (long) entries + parents.size() + 1 > 0xFFFFL
                || offset + localBytes > MAX_ZIP32) return false;
        if (maxBytes != Long.MAX_VALUE && size() + addBytes > maxBytes) return false;
        for (String p : parents) writeDirEntry(p);
        writeDirEntry(name);
        return true;
    }

    private void writeDirEntry(String dir) throws IOException {
        String lower = key(dir);
        if (lowerNames.contains(lower)) return;
        byte[] nameBytes = dir.getBytes(StandardCharsets.UTF_8);
        long localOff = offset;
        writeLocalHeader(nameBytes, METHOD_STORED, 0L, 0L, 0L);
        appendCentralHeader(nameBytes, METHOD_STORED, 0L, 0L, 0L, ATTR_DIR, localOff);
        lowerNames.add(lower);
        entries++;
    }

    boolean putBytes(String name, byte[] data, boolean deflate) throws IOException {
        ensureOpen();
        validatePath(name, false);
        if (hasLower(name)) return false;
        long crc = crc32(data);
        int method = METHOD_STORED;
        byte[] payload = data;
        if (deflate && data.length > 0) {
            byte[] compressed = deflateBytes(data);
            if (compressed.length < data.length) {
                method = METHOD_DEFLATED;
                payload = compressed;
            }
        }
        List<String> parents = missingParents(name);
        if (!canFit(parents, name, payload.length)) return false;
        for (String p : parents) writeDirEntry(p);
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        long localOff = offset;
        writeLocalHeader(nameBytes, method, crc, payload.length, data.length);
        out.write(payload);
        offset += payload.length;
        appendCentralHeader(nameBytes, method, crc, payload.length, data.length, ATTR_FILE, localOff);
        lowerNames.add(key(name));
        entries++;
        return true;
    }

    boolean putFile(String name, File file, boolean deflate) throws IOException {
        ensureOpen();
        validatePath(name, false);
        if (hasLower(name)) return false;
        long rawSize = file.length();
        long crc = crc32File(file, cancelled);
        return putFileWithCrc(name, file, crc, rawSize, deflate);
    }

    boolean putFileWithCrc(String name, File file, long crc, long rawSize, boolean deflate) throws IOException {
        ensureOpen();
        validatePath(name, false);
        if (hasLower(name)) return false;
        if (deflate && rawSize > 0) {
            File tmp = File.createTempFile("toast-zip-", ".tmp", file.getParentFile());
            try {
                long compSize = deflateFile(file, tmp, cancelled);
                if (compSize < rawSize) {
                    return writeFileInternal(name, tmp, METHOD_DEFLATED, crc, compSize, rawSize);
                }
            } finally {
                tmp.delete();
            }
        }
        return writeFileInternal(name, file, METHOD_STORED, crc, rawSize, rawSize);
    }

    private boolean writeFileInternal(String name, File source, int method, long crc,
                                      long compressedSize, long rawSize) throws IOException {
        List<String> parents = missingParents(name);
        if (!canFit(parents, name, compressedSize)) return false;
        for (String p : parents) writeDirEntry(p);
        byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
        long localOff = offset;
        writeLocalHeader(nameBytes, method, crc, compressedSize, rawSize);
        byte[] buf = new byte[BUFFER_SIZE];
        long copied = 0;
        try (InputStream in = new FileInputStream(source)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                checkCancel();
                out.write(buf, 0, n);
                copied += n;
            }
        }
        if (copied != compressedSize) throw new IOException("主题临时文件大小变化，请重试导出");
        offset += copied;
        appendCentralHeader(nameBytes, method, crc, compressedSize, rawSize, ATTR_FILE, localOff);
        lowerNames.add(key(name));
        entries++;
        return true;
    }

    private void ensureOpen() throws IOException {
        checkCancel();
        if (finished || aborted) throw new IOException("主题压缩包已关闭");
    }

    private void writeLocalHeader(byte[] nameBytes, int method, long crc,
                                  long compressedSize, long rawSize) throws IOException {
        if (nameBytes.length > 0xFFFF) throw new IOException("主题压缩路径过长");
        byte[] h = new byte[LOCAL_FIXED];
        putU32(h, 0, LOCAL_SIG);
        putU16(h, 4, VERSION_NEEDED);
        putU16(h, 6, FLAG_UTF8);
        putU16(h, 8, method);
        putU16(h, 10, dosTime);
        putU16(h, 12, dosDate);
        putU32(h, 14, crc);
        putU32(h, 18, compressedSize);
        putU32(h, 22, rawSize);
        putU16(h, 26, nameBytes.length);
        putU16(h, 28, 0);
        out.write(h);
        out.write(nameBytes);
        offset += h.length + nameBytes.length;
    }

    private void appendCentralHeader(byte[] nameBytes, int method, long crc,
                                     long compressedSize, long rawSize,
                                     int externalAttr, long localOffset) {
        byte[] h = new byte[CENTRAL_FIXED];
        putU32(h, 0, CENTRAL_SIG);
        putU16(h, 4, VERSION_MADE_BY);
        putU16(h, 6, VERSION_NEEDED);
        putU16(h, 8, FLAG_UTF8);
        putU16(h, 10, method);
        putU16(h, 12, dosTime);
        putU16(h, 14, dosDate);
        putU32(h, 16, crc);
        putU32(h, 20, compressedSize);
        putU32(h, 24, rawSize);
        putU16(h, 28, nameBytes.length);
        putU16(h, 30, 0);
        putU16(h, 32, 0);
        putU16(h, 34, 0);
        putU16(h, 36, 0);
        putU32(h, 38, externalAttr);
        putU32(h, 42, localOffset);
        central.write(h, 0, h.length);
        central.write(nameBytes, 0, nameBytes.length);
    }

    void finish() throws IOException {
        if (finished || aborted) return;
        finished = true;
        byte[] cd = central.toByteArray();
        if (offset > MAX_ZIP32 || entries > 0xFFFF) {
            throw new IOException("主题压缩包超出 ZIP32 容量限制");
        }
        byte[] eocd = new byte[END_SIZE];
        putU32(eocd, 0, END_SIG);
        putU16(eocd, 4, 0);
        putU16(eocd, 6, 0);
        putU16(eocd, 8, entries);
        putU16(eocd, 10, entries);
        putU32(eocd, 12, cd.length);
        putU32(eocd, 16, offset);
        putU16(eocd, 20, 0);
        out.write(cd);
        out.write(eocd);
        out.flush();
    }

    @Override
    public void close() throws IOException {
        try {
            if (!finished && !aborted) finish();
        } finally {
            out.close();
        }
    }

    private static long crc32(byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(data);
        return crc.getValue();
    }

    private static long crc32File(File file, BooleanSupplier cancelled) throws IOException {
        CRC32 crc = new CRC32();
        byte[] buf = new byte[BUFFER_SIZE];
        try (InputStream in = new FileInputStream(file)) {
            int n;
            while ((n = in.read(buf)) != -1) {
                if (cancelled != null && cancelled.getAsBoolean()) {
                    throw new InterruptedIOException("已取消导出");
                }
                crc.update(buf, 0, n);
            }
        }
        return crc.getValue();
    }

    private static byte[] deflateBytes(byte[] data) {
        Deflater deflater = new Deflater(6, true);
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(data.length);
            byte[] buf = new byte[8192];
            while (!deflater.finished()) {
                int n = deflater.deflate(buf);
                if (n > 0) out.write(buf, 0, n);
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }

    private static long deflateFile(File source, File target, BooleanSupplier cancelled) throws IOException {
        Deflater deflater = new Deflater(6, true);
        byte[] inBuf = new byte[BUFFER_SIZE];
        byte[] outBuf = new byte[BUFFER_SIZE];
        long total = 0;
        try (InputStream in = new FileInputStream(source);
             OutputStream out = new BufferedOutputStream(new FileOutputStream(target), BUFFER_SIZE)) {
            int n;
            while ((n = in.read(inBuf)) != -1) {
                if (cancelled != null && cancelled.getAsBoolean()) {
                    throw new InterruptedIOException("已取消导出");
                }
                deflater.setInput(inBuf, 0, n);
                while (!deflater.needsInput()) {
                    int m = deflater.deflate(outBuf);
                    if (m > 0) { out.write(outBuf, 0, m); total += m; }
                }
            }
            deflater.finish();
            while (!deflater.finished()) {
                int m = deflater.deflate(outBuf);
                if (m > 0) { out.write(outBuf, 0, m); total += m; }
            }
            return total;
        } finally {
            deflater.end();
        }
    }

    private static void putU16(byte[] b, int off, int value) {
        b[off] = (byte) (value & 0xFF);
        b[off + 1] = (byte) ((value >>> 8) & 0xFF);
    }

    private static void putU32(byte[] b, int off, long value) {
        b[off] = (byte) (value & 0xFF);
        b[off + 1] = (byte) ((value >>> 8) & 0xFF);
        b[off + 2] = (byte) ((value >>> 16) & 0xFF);
        b[off + 3] = (byte) ((value >>> 24) & 0xFF);
    }
}
