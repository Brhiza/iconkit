package iconkit;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * 纯 Java Android APK Signature Scheme v2 签名器（SHA256withRSA, 0x0103，含 4096 页对齐填充）。
 */
public final class ApkV2Signer {
    private static final int SIG_ALG_RSA_PKCS1_V15_SHA256 = 0x0103;
    private static final int APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a;
    private static final int VERITY_PADDING_BLOCK_ID = 0x42726577;
    private static final int CHUNK_SIZE = 1024 * 1024;
    private static final long ALIGNMENT = 4096L;
    private static final long ZIP_UINT32_MAX = 0xFFFFFFFFL;
    private static final byte[] MAGIC = "APK Sig Block 42".getBytes(StandardCharsets.US_ASCII);

    public static void sign(File unsignedApk, OutputStream fos, PrivateKey privateKey, byte[] x509Cert) throws Exception {
        sign(unsignedApk, fos, privateKey, x509Cert, null);
    }

    public static void sign(File unsignedApk, OutputStream fos, PrivateKey privateKey, byte[] x509Cert,
                            BooleanSupplier cancelled) throws Exception {
        try (RandomAccessFile raf = new RandomAccessFile(unsignedApk, "r")) {
            checkCancel(cancelled);
            long fileLen = raf.length();
            long eocdOffset = findEocd(raf, fileLen);
            if (eocdOffset < 0) throw new IOException("无效 APK：未找到 EOCD");

            raf.seek(eocdOffset + 4);
            byte[] eocdFields = new byte[16];
            raf.readFully(eocdFields);
            ByteBuffer cdBuf = ByteBuffer.wrap(eocdFields).order(ByteOrder.LITTLE_ENDIAN);
            int diskNo = cdBuf.getShort() & 0xFFFF;
            int cdDiskNo = cdBuf.getShort() & 0xFFFF;
            int entriesOnDisk = cdBuf.getShort() & 0xFFFF;
            int totalEntries = cdBuf.getShort() & 0xFFFF;
            long cdSize = cdBuf.getInt() & ZIP_UINT32_MAX;
            long cdOffset = cdBuf.getInt() & ZIP_UINT32_MAX;
            if (diskNo != 0 || cdDiskNo != 0)
                throw new IOException("暂不支持分卷 ZIP 格式 APK");
            if (entriesOnDisk == 0xFFFF || totalEntries == 0xFFFF
                    || cdOffset == ZIP_UINT32_MAX || cdSize == ZIP_UINT32_MAX)
                throw new IOException("暂不支持 ZIP64 格式 APK");
            if (cdOffset < 0 || cdOffset + cdSize != eocdOffset)
                throw new IOException("无效 APK：中央目录与 EOCD 偏移不一致");
            if (cdOffset >= 24) {
                byte[] maybeMagic = new byte[16];
                raf.seek(cdOffset - 16);
                raf.readFully(maybeMagic);
                if (Arrays.equals(maybeMagic, MAGIC))
                    throw new IOException("APK 已包含 v2 签名块，请使用未签名包");
            }

            byte[] eocdBytes = new byte[(int) (fileLen - eocdOffset)];
            raf.seek(eocdOffset);
            raf.readFully(eocdBytes);

            // 复用单个 MessageDigest 与分块缓冲，计算 3 个分区的 1MB SHA-256 摘要
            MessageDigest chunkMd = MessageDigest.getInstance("SHA-256");
            int bufSize = (int) Math.min(CHUNK_SIZE, Math.max(1L, Math.max(cdOffset, cdSize)));
            byte[] sharedBuf = new byte[bufSize];
            byte[] chunkHeader = new byte[5];
            chunkHeader[0] = (byte) 0xa5;

            List<byte[]> chunkDigests = new ArrayList<>();
            digestSection(raf, 0, cdOffset, chunkMd, sharedBuf, chunkHeader, chunkDigests, cancelled);
            digestSection(raf, cdOffset, cdSize, chunkMd, sharedBuf, chunkHeader, chunkDigests, cancelled);
            digestBytes(eocdBytes, chunkMd, chunkHeader, chunkDigests, cancelled);

            chunkMd.reset();
            chunkMd.update((byte) 0x5a);
            chunkMd.update(intToLe(chunkDigests.size()));
            for (byte[] d : chunkDigests) chunkMd.update(d);
            byte[] contentDigest = chunkMd.digest();

            // 构造 signedData
            byte[] digestItem = lengthPrefixed(concat(
                    intToLe(SIG_ALG_RSA_PKCS1_V15_SHA256),
                    lengthPrefixed(contentDigest)
            ));
            byte[] certItem = lengthPrefixed(x509Cert);
            byte[] signedData = concat(
                    lengthPrefixed(digestItem),
                    lengthPrefixed(certItem),
                    intToLe(0) // additional attributes
            );

            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(privateKey);
            sig.update(signedData);
            byte[] signatureBytes = sig.sign();

            byte[] sigItem = lengthPrefixed(concat(
                    intToLe(SIG_ALG_RSA_PKCS1_V15_SHA256),
                    lengthPrefixed(signatureBytes)
            ));
            byte[] signer = concat(
                    lengthPrefixed(signedData),
                    lengthPrefixed(sigItem),
                    lengthPrefixed(getPublicKeyEncoded(x509Cert))
            );
            byte[] signersBlock = lengthPrefixed(lengthPrefixed(signer));

            // 构造 APK Signing Block，并按 4096 字节对齐追加 Verity Padding（0x42726577）
            long pairValueLen = 4L + signersBlock.length; // id(4) + value
            long baseBlockSize = 8L + pairValueLen + 8L + 16L; // pair(8 + pairValueLen) + size(8) + magic(16)
            long baseTotal = 8L + baseBlockSize;
            int padTotal = (int) ((ALIGNMENT - ((cdOffset + baseTotal) % ALIGNMENT)) % ALIGNMENT);
            if (padTotal > 0 && padTotal < 12) padTotal += (int) ALIGNMENT;
            int padBytes = padTotal > 0 ? padTotal - 12 : 0;
            long blockSizeField = baseBlockSize + padTotal;

            ByteArrayOutputStream blk = new ByteArrayOutputStream((int) (8L + blockSizeField));
            blk.write(longToLe(blockSizeField));
            blk.write(longToLe(pairValueLen));
            blk.write(intToLe(APK_SIGNATURE_SCHEME_V2_BLOCK_ID));
            blk.write(signersBlock);
            if (padTotal > 0) {
                blk.write(longToLe(4L + padBytes));
                blk.write(intToLe(VERITY_PADDING_BLOCK_ID));
                blk.write(new byte[padBytes]);
            }
            blk.write(longToLe(blockSizeField));
            blk.write(MAGIC);
            byte[] signingBlock = blk.toByteArray();

            long newCdOffset = cdOffset + signingBlock.length;
            if (newCdOffset > ZIP_UINT32_MAX)
                throw new IOException("签名后中央目录偏移超出 32 位上限");

            // 更新 EOCD 的 centralDirectoryOffset
            ByteBuffer newEocd = ByteBuffer.wrap(eocdBytes.clone()).order(ByteOrder.LITTLE_ENDIAN);
            newEocd.putInt(16, (int) newCdOffset);

            // 写出最终签名 APK
            copyRange(raf, 0, cdOffset, sharedBuf, fos, cancelled);
            fos.write(signingBlock);
            copyRange(raf, cdOffset, cdSize, sharedBuf, fos, cancelled);
            fos.write(newEocd.array());
        }
    }

    private static byte[] getPublicKeyEncoded(byte[] x509Cert) throws Exception {
        java.security.cert.CertificateFactory cf = java.security.cert.CertificateFactory.getInstance("X.509");
        java.security.cert.X509Certificate cert = (java.security.cert.X509Certificate)
                cf.generateCertificate(new java.io.ByteArrayInputStream(x509Cert));
        return cert.getPublicKey().getEncoded();
    }

    private static void writeIntLe(byte[] out, int off, int v) {
        out[off] = (byte) v;
        out[off + 1] = (byte) (v >>> 8);
        out[off + 2] = (byte) (v >>> 16);
        out[off + 3] = (byte) (v >>> 24);
    }

    private static void checkCancel(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled != null && cancelled.getAsBoolean()) {
            throw new InterruptedIOException("已取消签名");
        }
    }

    private static void digestSection(RandomAccessFile raf, long offset, long length,
                                      MessageDigest md, byte[] buf, byte[] header, List<byte[]> out,
                                      BooleanSupplier cancelled) throws IOException {
        raf.seek(offset);
        long remaining = length;
        while (remaining > 0) {
            checkCancel(cancelled);
            int toRead = (int) Math.min(CHUNK_SIZE, remaining);
            raf.readFully(buf, 0, toRead);
            md.reset();
            writeIntLe(header, 1, toRead);
            md.update(header, 0, 5);
            md.update(buf, 0, toRead);
            out.add(md.digest());
            remaining -= toRead;
        }
    }

    private static void digestBytes(byte[] data, MessageDigest md, byte[] header, List<byte[]> out,
                                    BooleanSupplier cancelled) throws IOException {
        int offset = 0;
        int remaining = data.length;
        while (remaining > 0) {
            checkCancel(cancelled);
            int toRead = Math.min(CHUNK_SIZE, remaining);
            md.reset();
            writeIntLe(header, 1, toRead);
            md.update(header, 0, 5);
            md.update(data, offset, toRead);
            out.add(md.digest());
            offset += toRead;
            remaining -= toRead;
        }
    }

    private static void copyRange(RandomAccessFile raf, long offset, long length, byte[] buf, OutputStream fos,
                                  BooleanSupplier cancelled) throws IOException {
        raf.seek(offset);
        long remaining = length;
        while (remaining > 0) {
            checkCancel(cancelled);
            int n = raf.read(buf, 0, (int) Math.min(buf.length, remaining));
            if (n <= 0) throw new IOException("读取 APK 失败");
            fos.write(buf, 0, n);
            remaining -= n;
        }
    }

    private static long findEocd(RandomAccessFile raf, long fileLen) throws IOException {
        if (fileLen < 22) return -1;
        int maxSearch = (int) Math.min(fileLen, 65536 + 22);
        byte[] tail = new byte[maxSearch];
        raf.seek(fileLen - maxSearch);
        raf.readFully(tail);
        for (int i = maxSearch - 22; i >= 0; i--) {
            if (tail[i] == 0x50 && tail[i + 1] == 0x4b && tail[i + 2] == 0x05 && tail[i + 3] == 0x06) {
                int commentLen = (tail[i + 20] & 0xFF) | ((tail[i + 21] & 0xFF) << 8);
                if (i + 22 + commentLen == maxSearch) {
                    return (fileLen - maxSearch) + i;
                }
            }
        }
        return -1;
    }

    private static byte[] lengthPrefixed(byte[] data) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(4 + data.length);
        out.write(intToLe(data.length));
        out.write(data);
        return out.toByteArray();
    }

    private static byte[] concat(byte[]... arrays) throws IOException {
        int total = 0;
        for (byte[] a : arrays) total += a.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(total);
        for (byte[] a : arrays) out.write(a);
        return out.toByteArray();
    }

    private static byte[] intToLe(int v) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array();
    }

    private static byte[] longToLe(long v) {
        return ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array();
    }
}
