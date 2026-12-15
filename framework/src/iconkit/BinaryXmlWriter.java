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
 * 纯 Java Android 二进制 XML (AXML) 编码器，用于生成 res/xml/appfilter.xml。
 */
final class BinaryXmlWriter {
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
        byte[] resMap = buildResourceMap(strings.size());

        ByteArrayOutputStream treeOut = new ByteArrayOutputStream();
        writeElementTree(treeOut, root, strIndex, 1);
        byte[] treeBytes = treeOut.toByteArray();

        int totalSize = 8 + stringPool.length + resMap.length + treeBytes.length;
        ByteBuffer buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0x0003); // RES_XML_TYPE
        buf.putShort((short) 8);
        buf.putInt(totalSize);
        buf.put(stringPool);
        buf.put(resMap);
        buf.put(treeBytes);
        return buf.array();
    }

    private static int intern(String s, List<String> list, Map<String, Integer> map) {
        Integer idx = map.get(s);
        if (idx != null) return idx;
        int n = list.size();
        list.add(s);
        map.put(s, n);
        return n;
    }

    private static void collectStrings(Element el, List<String> list, Map<String, Integer> map) {
        intern(el.tag, list, map);
        for (Attr a : el.attrs) {
            intern(a.name, list, map);
            intern(a.value, list, map);
        }
        for (Element c : el.children) {
            collectStrings(c, list, map);
        }
    }

    private static byte[] buildStringPool(List<String> strings) throws IOException {
        int count = strings.size();
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int[] offsets = new int[count];
        for (int i = 0; i < count; i++) {
            offsets[i] = data.size();
            String s = strings.get(i);
            int len = s.length();
            if (len >= 0x8000) throw new IOException("组件名称过长");
            data.write(len & 0xFF);
            data.write((len >> 8) & 0xFF);
            data.write(s.getBytes(StandardCharsets.UTF_16LE));
            data.write(0);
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
        buf.putInt(0); // flags (UTF-16)
        buf.putInt(stringsStart);
        buf.putInt(0); // stylesStart
        for (int off : offsets) buf.putInt(off);
        buf.put(strBytes);
        return buf.array();
    }

    private static byte[] buildResourceMap(int count) {
        int chunkSize = 8 + count * 4;
        ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) 0x0180); // RES_XML_RESOURCE_MAP_TYPE
        buf.putShort((short) 8);
        buf.putInt(chunkSize);
        for (int i = 0; i < count; i++) buf.putInt(0);
        return buf.array();
    }

    private static void writeElementTree(ByteArrayOutputStream out, Element el,
                                         Map<String, Integer> strIndex, int line) throws IOException {
        int attrCount = el.attrs.size();
        int startSize = 36 + attrCount * 20;
        ByteBuffer start = ByteBuffer.allocate(startSize).order(ByteOrder.LITTLE_ENDIAN);
        start.putShort((short) 0x0102); // RES_XML_START_ELEMENT_TYPE
        start.putShort((short) 16);
        start.putInt(startSize);
        start.putInt(line);
        start.putInt(-1); // comment
        start.putInt(-1); // ns
        start.putInt(strIndex.get(el.tag));
        start.putShort((short) 0x14); // attributeStart
        start.putShort((short) 0x14); // attributeSize
        start.putShort((short) attrCount);
        start.putShort((short) 0); // idIndex
        start.putShort((short) 0); // classIndex
        start.putShort((short) 0); // styleIndex

        for (Attr a : el.attrs) {
            int valIdx = strIndex.get(a.value);
            start.putInt(-1); // ns
            start.putInt(strIndex.get(a.name));
            start.putInt(valIdx); // rawValue
            start.putShort((short) 8); // typedValue size
            start.put((byte) 0); // res0
            start.put((byte) 0x03); // TYPE_STRING
            start.putInt(valIdx); // data
        }
        out.write(start.array());

        int childLine = line + 1;
        for (Element c : el.children) {
            writeElementTree(out, c, strIndex, childLine++);
        }

        ByteBuffer end = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        end.putShort((short) 0x0103); // RES_XML_END_ELEMENT_TYPE
        end.putShort((short) 16);
        end.putInt(24);
        end.putInt(childLine);
        end.putInt(-1);
        end.putInt(-1);
        end.putInt(strIndex.get(el.tag));
        out.write(end.array());
    }
}
