package iconkit;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Pure JVM checks for BinaryXmlWriter (UTF-8 AXML) and ApkV2Signer (padding, EOCD, RSA verify). */
public final class CheckApk {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private static int readUtf8Len(ByteBuffer buf) {
        int b = buf.get() & 0xFF;
        if ((b & 0x80) != 0) {
            return ((b & 0x7F) << 8) | (buf.get() & 0xFF);
        }
        return b;
    }

    private static void checkBinaryXml() throws Exception {
        String longAscii = "a".repeat(200);
        BinaryXmlWriter.Element root = new BinaryXmlWriter.Element("resources")
                .child(new BinaryXmlWriter.Element("group")
                        .attr("name", "吐司·方糖 🍞 \"quoted\"")
                        .child(new BinaryXmlWriter.Element("item")
                                .attr("component", "ComponentInfo{com.demo/com.demo.Main}")
                                .attr("drawable", longAscii)));
        byte[] data = BinaryXmlWriter.encode(root);
        ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        check(buf.getShort() == 0x0003, "AXML 文件头异常");
        check(buf.getShort() == 8, "AXML headerSize 异常");
        check(buf.getInt() == data.length, "AXML 总大小异常");

        // String pool chunk
        check(buf.getShort() == 0x0001, "缺少字符串池 chunk");
        int poolHeader = buf.getShort();
        int poolSize = buf.getInt();
        int strCount = buf.getInt();
        int styleCount = buf.getInt();
        int flags = buf.getInt();
        int stringsStart = buf.getInt();
        int stylesStart = buf.getInt();
        check(poolHeader == 28 && styleCount == 0 && stylesStart == 0, "字符串池头部异常");
        check((flags & 0x100) != 0, "字符串池应启用 UTF-8 标志");
        int[] offsets = new int[strCount];
        for (int i = 0; i < strCount; i++) offsets[i] = buf.getInt();
        int dataBase = 8 + stringsStart;
        String[] pool = new String[strCount];
        for (int i = 0; i < strCount; i++) {
            buf.position(dataBase + offsets[i]);
            int charLen = readUtf8Len(buf);
            int byteLen = readUtf8Len(buf);
            byte[] strBytes = new byte[byteLen];
            buf.get(strBytes);
            check(buf.get() == 0, "字符串末尾缺少 NUL");
            pool[i] = new String(strBytes, StandardCharsets.UTF_8);
            check(pool[i].length() == charLen, "UTF-8 charLen 不匹配: " + pool[i]);
        }
        check(Arrays.asList(pool).contains("吐司·方糖 🍞 \"quoted\""), "中文/Emoji 往返失败");
        check(Arrays.asList(pool).contains(longAscii), "200 字符长串往返失败");

        // Immediately after string pool there must be START_ELEMENT, no empty 0x0180 resource map.
        buf.position(8 + poolSize);
        List<Integer> lines = new ArrayList<>();
        int depth = 0;
        while (buf.hasRemaining()) {
            int type = buf.getShort() & 0xFFFF;
            buf.getShort(); // header
            int chunkSize = buf.getInt();
            int line = buf.getInt();
            check(type != 0x0180, "不应包含无效空 RES_XML_RESOURCE_MAP");
            if (type == 0x0102) {
                lines.add(line);
                depth++;
                buf.position(buf.position() + chunkSize - 12);
            } else if (type == 0x0103) {
                lines.add(line);
                depth--;
                buf.position(buf.position() + chunkSize - 12);
            } else {
                throw new AssertionError("未知 AXML chunk: " + type);
            }
        }
        check(depth == 0, "AXML 元素未闭合");
        for (int i = 1; i < lines.size(); i++) {
            check(lines.get(i) > lines.get(i - 1), "多层嵌套行号应严格递增: " + lines);
        }
    }

    private static void checkSigner() throws Exception {
        File dir = Files.createTempDirectory("check-sign-").toFile();
        try {
            File ks = new File(dir, "k.p12");
            Process p = new ProcessBuilder("keytool", "-genkeypair", "-alias", "t", "-keyalg", "RSA",
                    "-keysize", "2048", "-keystore", ks.getPath(), "-storetype", "PKCS12",
                    "-storepass", "secret12", "-dname", "CN=CheckApk", "-validity", "1")
                    .redirectErrorStream(true).start();
            check(p.waitFor() == 0, "keytool 生成测试密钥失败");
            java.security.KeyStore store = java.security.KeyStore.getInstance("PKCS12");
            try (var in = Files.newInputStream(ks.toPath())) { store.load(in, "secret12".toCharArray()); }
            var priv = (java.security.PrivateKey) store.getKey("t", "secret12".toCharArray());
            var cert = store.getCertificate("t");
            byte[] certDer = cert.getEncoded();

            // Build >1.2 MiB multi-chunk unsigned ZIP with fake EOCD magic inside comment.
            File unsigned = new File(dir, "unsigned.zip");
            try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(unsigned))) {
                z.setLevel(0);
                z.putNextEntry(new ZipEntry("payload.bin"));
                byte[] chunk = new byte[1200 * 1024];
                for (int i = 0; i < chunk.length; i++) chunk[i] = (byte) (i * 31 + 7);
                z.write(chunk);
                z.closeEntry();
                z.setComment("fakePK\u0005\u0006tail");
            }

            File signed = new File(dir, "signed.apk");
            try (FileOutputStream out = new FileOutputStream(signed)) {
                ApkV2Signer.sign(unsigned, out, priv, certDer);
            }
            byte[] all = Files.readAllBytes(signed.toPath());
            int eocd = -1;
            for (int i = all.length - 22; i >= Math.max(0, all.length - 65558); i--) {
                if (all[i] == 0x50 && all[i + 1] == 0x4b && all[i + 2] == 0x05 && all[i + 3] == 0x06) {
                    int comment = (all[i + 20] & 0xFF) | ((all[i + 21] & 0xFF) << 8);
                    if (i + 22 + comment == all.length) { eocd = i; break; }
                }
            }
            check(eocd > 0, "签名包未找到 EOCD");
            ByteBuffer eb = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
            int cdSize = eb.getInt(eocd + 12);
            int cdOffset = eb.getInt(eocd + 16);
            check(cdOffset + cdSize == eocd, "签名后 CD 偏移异常");
            check(cdOffset % 4096 == 0, "签名后 CD 偏移未 4096 字节对齐: " + cdOffset);
            String magic = new String(all, cdOffset - 16, 16, StandardCharsets.US_ASCII);
            check("APK Sig Block 42".equals(magic), "Signing Block 魔数缺失");
            long sizeTail = eb.getLong(cdOffset - 24);
            int blockStart = (int) (cdOffset - 8 - sizeTail);
            check(eb.getLong(blockStart) == sizeTail, "Signing Block 首尾长度不一致");

            // Verify v2 pair, optional Verity padding, and RSA signature over signedData.
            int pos = blockStart + 8;
            int end = cdOffset - 24;
            boolean sawV2 = false;
            boolean sawPad = false;
            byte[] signedData = null, signatureBytes = null;
            while (pos < end) {
                long pairLen = eb.getLong(pos);
                int id = eb.getInt(pos + 8);
                int valStart = pos + 12;
                int valLen = (int) (pairLen - 4);
                if (id == 0x7109871a) {
                    sawV2 = true;
                    int signersLen = eb.getInt(valStart);
                    int signerLen = eb.getInt(valStart + 4);
                    int sPos = valStart + 8;
                    int sdLen = eb.getInt(sPos);
                    signedData = Arrays.copyOfRange(all, sPos + 4, sPos + 4 + sdLen);
                    sPos += 4 + sdLen;
                    int sigsLen = eb.getInt(sPos);
                    int sigItemLen = eb.getInt(sPos + 4);
                    int sigAlg = eb.getInt(sPos + 8);
                    check(sigAlg == 0x0103 && sigsLen == sigItemLen + 4 && signerLen > 0 && signersLen > 0, "签名算法或结构异常");
                    int sigLen = eb.getInt(sPos + 12);
                    signatureBytes = Arrays.copyOfRange(all, sPos + 16, sPos + 16 + sigLen);
                } else if (id == 0x42726577) {
                    sawPad = true;
                    for (int i = 0; i < valLen; i++) check(all[valStart + i] == 0, "Verity padding 非零");
                }
                pos += 8 + (int) pairLen;
            }
            check(sawV2 && sawPad, "缺少 v2 块或 Verity padding");
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(cert.getPublicKey());
            verifier.update(signedData);
            check(verifier.verify(signatureBytes), "RSA v2 签名验证失败");

            // Double-signing must be refused.
            try (ByteArrayOutputStream sink = new ByteArrayOutputStream()) {
                ApkV2Signer.sign(signed, sink, priv, certDer);
                throw new AssertionError("二次重签未被拒绝");
            } catch (IOException expected) {}

            // Trailing garbage after EOCD must be refused.
            File dirty = new File(dir, "dirty.zip");
            try (FileOutputStream out = new FileOutputStream(dirty)) {
                Files.copy(unsigned.toPath(), out);
                out.write(new byte[]{1, 2, 3});
            }
            try (ByteArrayOutputStream sink = new ByteArrayOutputStream()) {
                ApkV2Signer.sign(dirty, sink, priv, certDer);
                throw new AssertionError("尾部脏数据未被拒绝");
            } catch (IOException expected) {}
        } finally {
            for (File f : dir.listFiles()) f.delete();
            dir.delete();
        }
    }

    public static void main(String[] args) throws Exception {
        checkBinaryXml();
        checkSigner();
        System.out.println("BinaryXmlWriter 与 ApkV2Signer 校验通过");
    }
}
