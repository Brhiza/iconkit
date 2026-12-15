package iconkit;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.List;

/**
 * 纯 Java Android APK Signature Scheme v2 签名器（SHA256withRSA, 0x0103）。
 */
public final class ApkV2Signer {
    private static final int SIG_ALG_RSA_PKCS1_V15_SHA256 = 0x0103;
    private static final int APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a;
    private static final int CHUNK_SIZE = 1024 * 1024;
    private static final byte[] MAGIC = "APK Sig Block 42".getBytes(StandardCharsets.US_ASCII);

    public static void sign(File unsignedApk, OutputStream fos, PrivateKey privateKey, byte[] x509Cert) throws Exception {
        try (RandomAccessFile raf = new RandomAccessFile(unsignedApk, "r")) {
            long fileLen = raf.length();
            long eocdOffset = findEocd(raf, fileLen);
            if (eocdOffset < 0) throw new IOException("无效 APK：未找到 EOCD");

            raf.seek(eocdOffset + 12);
            byte[] cdInfo = new byte[8];
            raf.readFully(cdInfo);
            ByteBuffer cdBuf = ByteBuffer.wrap(cdInfo).order(ByteOrder.LITTLE_ENDIAN);
            long cdSize = cdBuf.getInt() & 0xFFFFFFFFL;
            long cdOffset = cdBuf.getInt() & 0xFFFFFFFFL;

            byte[] eocdBytes = new byte[(int) (fileLen - eocdOffset)];
            raf.seek(eocdOffset);
            raf.readFully(eocdBytes);

            // 计算 3 个分区的 1MB 分块 SHA-256 摘要
            List<byte[]> chunkDigests = new ArrayList<>();
            digestSection(raf, 0, cdOffset, chunkDigests);
            digestSection(raf, cdOffset, cdSize, chunkDigests);
            digestSection(raf, eocdOffset, eocdBytes.length, chunkDigests);

            MessageDigest topMd = MessageDigest.getInstance("SHA-256");
            topMd.update((byte) 0x5a);
            topMd.update(intToLe(chunkDigests.size()));
            for (byte[] d : chunkDigests) topMd.update(d);
            byte[] contentDigest = topMd.digest();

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

            // 构造 APK Signing Block
            long pairValueLen = 4L + signersBlock.length; // id(4) + value
            long blockSizeField = 8L + pairValueLen + 8L + 16L; // pair(8 + pairValueLen) + size(8) + magic(16)
            ByteArrayOutputStream blk = new ByteArrayOutputStream();
            blk.write(longToLe(blockSizeField));
            blk.write(longToLe(pairValueLen));
            blk.write(intToLe(APK_SIGNATURE_SCHEME_V2_BLOCK_ID));
            blk.write(signersBlock);
            blk.write(longToLe(blockSizeField));
            blk.write(MAGIC);
            byte[] signingBlock = blk.toByteArray();

            // 更新 EOCD 的 centralDirectoryOffset
            ByteBuffer newEocd = ByteBuffer.wrap(eocdBytes.clone()).order(ByteOrder.LITTLE_ENDIAN);
            newEocd.putInt(16, (int) (cdOffset + signingBlock.length));

            // 写出最终签名 APK
            copyRange(raf, 0, cdOffset, fos);
            fos.write(signingBlock);
            copyRange(raf, cdOffset, cdSize, fos);
            fos.write(newEocd.array());
        }
    }

    private static byte[] getPublicKeyEncoded(byte[] x509Cert) throws Exception {
        java.security.cert.CertificateFactory cf = java.security.cert.CertificateFactory.getInstance("X.509");
        java.security.cert.X509Certificate cert = (java.security.cert.X509Certificate)
                cf.generateCertificate(new java.io.ByteArrayInputStream(x509Cert));
        return cert.getPublicKey().getEncoded();
    }

    private static void digestSection(RandomAccessFile raf, long offset, long length, List<byte[]> out) throws Exception {
        raf.seek(offset);
        byte[] buf = new byte[CHUNK_SIZE];
        long remaining = length;
        while (remaining > 0) {
            int toRead = (int) Math.min(CHUNK_SIZE, remaining);
            raf.readFully(buf, 0, toRead);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update((byte) 0xa5);
            md.update(intToLe(toRead));
            md.update(buf, 0, toRead);
            out.add(md.digest());
            remaining -= toRead;
        }
    }

    private static void copyRange(RandomAccessFile raf, long offset, long length, OutputStream fos) throws IOException {
        raf.seek(offset);
        byte[] buf = new byte[65536];
        long remaining = length;
        while (remaining > 0) {
            int n = raf.read(buf, 0, (int) Math.min(buf.length, remaining));
            if (n <= 0) throw new IOException("读取 APK 失败");
            fos.write(buf, 0, n);
            remaining -= n;
        }
    }

    private static long findEocd(RandomAccessFile raf, long fileLen) throws IOException {
        int maxSearch = (int) Math.min(fileLen, 65536 + 22);
        byte[] tail = new byte[maxSearch];
        raf.seek(fileLen - maxSearch);
        raf.readFully(tail);
        for (int i = maxSearch - 22; i >= 0; i--) {
            if (tail[i] == 0x50 && tail[i + 1] == 0x4b && tail[i + 2] == 0x05 && tail[i + 3] == 0x06) {
                return (fileLen - maxSearch) + i;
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
        ByteArrayOutputStream out = new ByteArrayOutputStream();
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
