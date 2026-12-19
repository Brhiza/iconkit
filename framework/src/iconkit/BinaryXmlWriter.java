package iconkit;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 纯 Java Android 二进制 XML (AXML) 编码器（UTF-8 字符串池，零中间缓冲）。
 */
final class BinaryXmlWriter {
    private static final int UTF8_FLAG = 0x00000100;

    public static class Attr {
        public final String name;
        public final String value;
        public Attr(String name, String value) {
            this.name = name;
            this.value = value;
        }
    }

    public static class Element {
        public final String tag;
        public final List<Attr> attrs = new ArrayList<>();
        public final List<Element> children = new ArrayList<>();
        public Element(String tag) { this.tag = tag; }
        public Element attr(String name, String value) {
            attrs.add(new Attr(name, value));
            return this;
        }
        public Element child(Element e) {
            children.add(e);
            return this;
        }
    }

    public static byte[] encode(Element root) throws IOException {
        List<String> strings = new ArrayList<>();
        Map<String, Integer> strIndex = new LinkedHashMap<>();

        collectStrings(root, strings, strIndex);

        byte[] stringPool = buildStringPool(strings);
        int treeBytes = treeSize(root);
        int totalSize = 8 + stringPool.length + treeBytes;

        ByteBuffer buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0x0003); // RES_XML_TYPE
        buf.putShort((short) 8);
        buf.putInt(totalSize);
        buf.put(stringPool);
        writeElementTree(buf, root, strIndex, 1);
        return buf.array();
    }

    private static int intern(String s, List<String> list, Map<String, Integer> map) throws IOException {
        if (s == null) throw new IOException("XML 节点或属性为空");
        Integer idx = map.get(s);
        if (idx != null) return idx;
        int n = list.size();
        list.add(s);
        map.put(s, n);
        return n;
    }

    private static void collectStrings(Element el, List<String> list, Map<String, Integer> map) throws IOException {
        if (el == null || el.tag == null) throw new IOException("XML 节点为空");
        if (el.attrs.size() > 0xFFFF) throw new IOException("XML 属性数量超出上限");
        intern(el.tag, list, map);
        for (Attr a : el.attrs) {
            if (a == null) throw new IOException("XML 属性为空");
            intern(a.name, list, map);
            intern(a.value, list, map);
        }
        for (Element c : el.children) {
            collectStrings(c, list, map);
        }
    }

    private static void writeUtf8Length(ByteArrayOutputStream out, int len) {
        if (len < 0x80) {
            out.write(len);
        } else {
            out.write(0x80 | ((len >> 8) & 0x7F));
            out.write(len & 0xFF);
        }
    }

    private static byte[] buildStringPool(List<String> strings) throws IOException {
        int count = strings.size();
        ByteArrayOutputStream data = new ByteArrayOutputStream(count * 32 + 16);
        int[] offsets = new int[count];
        for (int i = 0; i < count; i++) {
            offsets[i] = data.size();
            String s = strings.get(i);
            int charLen = s.length();
            byte[] utf8 = s.getBytes(StandardCharsets.UTF_8);
            int byteLen = utf8.length;
            if (charLen >= 0x8000 || byteLen >= 0x8000) throw new IOException("组件名称过长");
            writeUtf8Length(data, charLen);
            writeUtf8Length(data, byteLen);
            data.write(utf8);
            data.write(0);
        }
        while (data.size() % 4 != 0) data.write(0);
        byte[] strBytes = data.toByteArray();

        int headerSize = 28;
        int offsetsSize = count * 4;
        int stringsStart = headerSize + offsetsSize;
        int chunkSize = stringsStart + strBytes.length;

        ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0x0001); // RES_STRING_POOL_TYPE
        buf.putShort((short) headerSize);
        buf.putInt(chunkSize);
        buf.putInt(count);
        buf.putInt(0); // styleCount
        buf.putInt(UTF8_FLAG);
        buf.putInt(stringsStart);
        buf.putInt(0); // stylesStart
        for (int off : offsets) buf.putInt(off);
        buf.put(strBytes);
        return buf.array();
    }

    private static int treeSize(Element el) {
        int size = 36 + el.attrs.size() * 20 + 24;
        for (Element c : el.children) size += treeSize(c);
        return size;
    }

    private static int writeElementTree(ByteBuffer buf, Element el,
                                        Map<String, Integer> strIndex, int line) {
        int attrCount = el.attrs.size();
        int startSize = 36 + attrCount * 20;
        buf.putShort((short) 0x0102); // RES_XML_START_ELEMENT_TYPE
        buf.putShort((short) 16);
        buf.putInt(startSize);
        buf.putInt(line);
        buf.putInt(-1); // comment
        buf.putInt(-1); // ns
        buf.putInt(strIndex.get(el.tag));
        buf.putShort((short) 0x14); // attributeStart
        buf.putShort((short) 0x14); // attributeSize
        buf.putShort((short) attrCount);
        buf.putShort((short) 0); // idIndex
        buf.putShort((short) 0); // classIndex
        buf.putShort((short) 0); // styleIndex

        for (Attr a : el.attrs) {
            int valIdx = strIndex.get(a.value);
            buf.putInt(-1); // ns
            buf.putInt(strIndex.get(a.name));
            buf.putInt(valIdx); // rawValue
            buf.putShort((short) 8); // typedValue size
            buf.put((byte) 0); // res0
            buf.put((byte) 0x03); // TYPE_STRING
            buf.putInt(valIdx); // data
        }

        int nextLine = line + 1;
        for (Element c : el.children) {
            nextLine = writeElementTree(buf, c, strIndex, nextLine);
        }

        buf.putShort((short) 0x0103); // RES_XML_END_ELEMENT_TYPE
        buf.putShort((short) 16);
        buf.putInt(24);
        buf.putInt(nextLine);
        buf.putInt(-1);
        buf.putInt(-1);
        buf.putInt(strIndex.get(el.tag));
        return nextLine + 1;
    }
}
