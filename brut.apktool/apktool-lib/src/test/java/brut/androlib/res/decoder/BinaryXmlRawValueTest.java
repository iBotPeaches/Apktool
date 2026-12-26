/*
 *  Copyright (C) 2010 Ryszard Wiśniewski <brut.alll@gmail.com>
 *  Copyright (C) 2010 Connor Tumbleson <connor.tumbleson@gmail.com>
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package brut.androlib.res.decoder;

import brut.androlib.BaseTest;
import brut.androlib.meta.ApkInfo;
import brut.androlib.res.data.ResChunkHeader;
import brut.androlib.res.table.ResTable;
import brut.androlib.res.table.value.ResValue;
import brut.androlib.res.xml.ResXmlSerializer;
import brut.androlib.res.xml.ResXmlUtils;
import org.junit.Test;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class BinaryXmlRawValueTest extends BaseTest {
    private static final int NO_INDEX = -1;
    private static final int RES_STRING_POOL_UTF8_FLAG = 0x00000100;

    @Test
    public void emptyRawValueFallsBackToTypedValueWhenOtherRawValuePresent() throws Exception {
        List<String> pool = Arrays.asList(
            "",
            "android",
            ResXmlUtils.ANDROID_RES_NS,
            "manifest",
            "versionCode",
            "versionName",
            "platformBuildVersionCode",
            "23",
            "1.0.68",
            "glEsVersion",
            "anyDensity",
            "label",
            "nullAttr",
            "emptyAttr",
            "uses-sdk",
            "minSdkVersion",
            "targetSdkVersion"
        );
        byte[] axml = buildXml(
            pool,
            new int[] {
                0, 0, 0, 0,
                0x0101021b, // android:versionCode
                0x0101021c  // android:versionName
            },
            startNamespace(1, 2),
            startElement(NO_INDEX, 3,
                attr(2, 4, 0, ResValue.TYPE_INT_DEC, 68),
                attr(2, 5, 8, ResValue.TYPE_STRING, 8),
                attr(NO_INDEX, 6, 7, ResValue.TYPE_INT_DEC, 23),
                attr(2, 9, 0, ResValue.TYPE_INT_HEX, 0x20000),
                attr(2, 10, 0, ResValue.TYPE_INT_BOOLEAN, 0xFFFFFFFF),
                attr(2, 11, 0, ResValue.TYPE_STRING, 0),
                attr(NO_INDEX, 12, 0, ResValue.TYPE_NULL, ResValue.DATA_NULL_UNDEFINED),
                attr(NO_INDEX, 13, 0, ResValue.TYPE_NULL, ResValue.DATA_NULL_EMPTY)),
            startElement(NO_INDEX, 14,
                attr(2, 15, 0, ResValue.TYPE_INT_DEC, 19),
                attr(2, 16, 0, ResValue.TYPE_INT_DEC, 26)),
            endElement(NO_INDEX, 14),
            endElement(NO_INDEX, 3),
            endNamespace(1, 2)
        );

        // Verify raw parser attribute decoding directly.
        BinaryXmlResourceParser parser = new BinaryXmlResourceParser(new ResTable(sConfig), false, false);
        parser.setInput(new ByteArrayInputStream(axml), null);

        assertEquals(XmlPullParser.START_TAG, parser.next());
        assertEquals("manifest", parser.getName());
        assertTrue(parser.hasRawValues());
        assertEquals("68", parser.getAttributeValue(0));
        assertEquals("1.0.68", parser.getAttributeValue(1));
        assertEquals("23", parser.getAttributeValue(2));
        assertEquals("0x20000", parser.getAttributeValue(3));
        assertEquals("true", parser.getAttributeValue(4));
        assertEquals("", parser.getAttributeValue(5));
        assertEquals("@null", parser.getAttributeValue(6));
        assertEquals("@empty", parser.getAttributeValue(7));

        assertEquals(XmlPullParser.START_TAG, parser.next());
        assertEquals("uses-sdk", parser.getName());
        assertEquals("19", parser.getAttributeValue(0));
        assertEquals("26", parser.getAttributeValue(1));

        // Verify end-to-end manifest decoding via ResXmlPullStreamDecoder + ManifestPullEventHandler.
        ApkInfo apkInfo = new ApkInfo();
        BinaryXmlResourceParser manifestParser = new BinaryXmlResourceParser(new ResTable(sConfig), false, false);
        ResXmlPullStreamDecoder decoder = new ResXmlPullStreamDecoder(
            manifestParser, new ResXmlSerializer(true), new ManifestPullEventHandler(apkInfo, false));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        decoder.decode(new ByteArrayInputStream(axml), out);

        assertTrue(manifestParser.hasRawValues());
        assertEquals(68, apkInfo.getVersionInfo().getVersionCode());
        assertEquals("1.0.68", apkInfo.getVersionInfo().getVersionName());
        assertEquals("19", apkInfo.getSdkInfo().getMinSdkVersion());
        assertEquals("26", apkInfo.getSdkInfo().getTargetSdkVersion());
    }

    @Test
    public void onlyEmptyRawValuesOnTypedAttributesDoNotFlagHasRawValues() throws Exception {
        List<String> pool = Arrays.asList("", "manifest", "versionCode", "anyDensity");
        byte[] axml = buildXml(
            pool,
            new int[0],
            startElement(NO_INDEX, 1,
                attr(NO_INDEX, 2, 0, ResValue.TYPE_INT_DEC, 68),
                attr(NO_INDEX, 3, 0, ResValue.TYPE_INT_BOOLEAN, 0xFFFFFFFF)),
            endElement(NO_INDEX, 1)
        );

        BinaryXmlResourceParser parser = new BinaryXmlResourceParser(new ResTable(sConfig), false, false);
        parser.setInput(new ByteArrayInputStream(axml), null);

        assertEquals(XmlPullParser.START_TAG, parser.next());
        assertFalse(parser.hasRawValues());
        assertEquals("68", parser.getAttributeValue(0));
        assertEquals("true", parser.getAttributeValue(1));
    }

    @Test
    public void nonEmptyRawValueOnTypedAttributeIsHonoredUnlessIgnored() throws Exception {
        List<String> pool = Arrays.asList("", "manifest", "versionCode", "23");
        byte[] axml = buildXml(
            pool,
            new int[0],
            startElement(NO_INDEX, 1,
                attr(NO_INDEX, 2, 3, ResValue.TYPE_INT_DEC, 68)),
            endElement(NO_INDEX, 1)
        );

        BinaryXmlResourceParser keepRawParser = new BinaryXmlResourceParser(new ResTable(sConfig), false, false);
        keepRawParser.setInput(new ByteArrayInputStream(axml), null);
        assertEquals(XmlPullParser.START_TAG, keepRawParser.next());
        assertTrue(keepRawParser.hasRawValues());
        assertEquals("23", keepRawParser.getAttributeValue(0));

        BinaryXmlResourceParser ignoreRawParser = new BinaryXmlResourceParser(new ResTable(sConfig), true, false);
        ignoreRawParser.setInput(new ByteArrayInputStream(axml), null);
        assertEquals(XmlPullParser.START_TAG, ignoreRawParser.next());
        assertTrue(ignoreRawParser.hasRawValues());
        assertEquals("68", ignoreRawParser.getAttributeValue(0));
    }

    private static byte[] buildXml(List<String> strings, int[] resMap, byte[]... chunks) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(buildStringPool(strings));
        if (resMap.length > 0) {
            body.write(buildResourceMap(resMap));
        }
        for (byte[] chunk : chunks) {
            body.write(chunk);
        }
        byte[] bodyBytes = body.toByteArray();
        ByteBuffer buf = ByteBuffer.allocate(8 + bodyBytes.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) ResChunkHeader.RES_XML_TYPE);
        buf.putShort((short) 8);
        buf.putInt(8 + bodyBytes.length);
        buf.put(bodyBytes);
        return buf.array();
    }

    private static byte[] buildStringPool(List<String> strings) throws IOException {
        int count = strings.size();
        int[] offsets = new int[count];
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        for (int i = 0; i < count; i++) {
            offsets[i] = data.size();
            byte[] utf8 = strings.get(i).getBytes(StandardCharsets.UTF_8);
            data.write(strings.get(i).length());
            data.write(utf8.length);
            data.write(utf8);
            data.write(0);
        }
        while (data.size() % 4 != 0) {
            data.write(0);
        }
        byte[] strBytes = data.toByteArray();
        int headerSize = 28;
        int stringsOffset = headerSize + count * 4;
        int chunkSize = stringsOffset + strBytes.length;

        ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) ResChunkHeader.RES_STRING_POOL_TYPE);
        buf.putShort((short) headerSize);
        buf.putInt(chunkSize);
        buf.putInt(count);
        buf.putInt(0); // styleCount
        buf.putInt(RES_STRING_POOL_UTF8_FLAG);
        buf.putInt(stringsOffset);
        buf.putInt(0); // stylesOffset
        for (int offset : offsets) {
            buf.putInt(offset);
        }
        buf.put(strBytes);
        return buf.array();
    }

    private static byte[] buildResourceMap(int[] resIds) {
        int chunkSize = 8 + resIds.length * 4;
        ByteBuffer buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) ResChunkHeader.RES_XML_RESOURCE_MAP_TYPE);
        buf.putShort((short) 8);
        buf.putInt(chunkSize);
        for (int id : resIds) {
            buf.putInt(id);
        }
        return buf.array();
    }

    private static byte[] startNamespace(int prefix, int uri) {
        return namespaceChunk(ResChunkHeader.RES_XML_START_NAMESPACE_TYPE, prefix, uri);
    }

    private static byte[] endNamespace(int prefix, int uri) {
        return namespaceChunk(ResChunkHeader.RES_XML_END_NAMESPACE_TYPE, prefix, uri);
    }

    private static byte[] namespaceChunk(int type, int prefix, int uri) {
        ByteBuffer buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) type);
        buf.putShort((short) 16);
        buf.putInt(24);
        buf.putInt(1); // lineNumber
        buf.putInt(NO_INDEX); // comment
        buf.putInt(prefix);
        buf.putInt(uri);
        return buf.array();
    }

    private static byte[] attr(int ns, int name, int rawValue, int valueType, int valueData) {
        ByteBuffer buf = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(ns);
        buf.putInt(name);
        buf.putInt(rawValue);
        buf.putShort((short) 8); // valueSize
        buf.put((byte) 0); // res0
        buf.put((byte) valueType);
        buf.putInt(valueData);
        return buf.array();
    }

    private static byte[] startElement(int ns, int name, byte[]... attrs) throws IOException {
        int size = 16 + 20 + attrs.length * 20;
        ByteBuffer buf = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) ResChunkHeader.RES_XML_START_ELEMENT_TYPE);
        buf.putShort((short) 16);
        buf.putInt(size);
        buf.putInt(1); // lineNumber
        buf.putInt(NO_INDEX); // comment
        buf.putInt(ns);
        buf.putInt(name);
        buf.putShort((short) 20); // attributeStart
        buf.putShort((short) 20); // attributeSize
        buf.putShort((short) attrs.length);
        buf.putShort((short) 0); // idIndex
        buf.putShort((short) 0); // classIndex
        buf.putShort((short) 0); // styleIndex
        for (byte[] a : attrs) {
            buf.put(a);
        }
        return buf.array();
    }

    private static byte[] endElement(int ns, int name) {
        ByteBuffer buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        buf.putShort((short) ResChunkHeader.RES_XML_END_ELEMENT_TYPE);
        buf.putShort((short) 16);
        buf.putInt(24);
        buf.putInt(1); // lineNumber
        buf.putInt(NO_INDEX); // comment
        buf.putInt(ns);
        buf.putInt(name);
        return buf.array();
    }
}
