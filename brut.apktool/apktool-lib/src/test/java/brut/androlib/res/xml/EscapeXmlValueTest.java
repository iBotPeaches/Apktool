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
package brut.androlib.res.xml;

import brut.androlib.BaseTest;

import org.junit.*;
import static org.junit.Assert.*;

public class EscapeXmlValueTest extends BaseTest {

    @Test
    public void escapeXmlValueTest() {
        assertEquals("foo", escape("foo"));
        assertEquals("\"'foo'\"", escape("'foo'"));
        assertEquals("\\\"foo\\\"", escape("\"foo\""));
        assertEquals("foo&amp;bar", escape("foo&bar"));
        assertEquals("&lt;foo>", escape("<foo>"));
        assertEquals("&lt;![CDATA[foo]]&gt;", escape("<![CDATA[foo]]>"));
        assertEquals("", escape("\u0000"));
    }

    @Test
    public void escapeAttributeValueWithSpacesTest() {
        assertEquals("\\ 123", ResStringEncoder.encodeAttributeValue(" 123"));
        assertEquals("\\123 ", ResStringEncoder.encodeAttributeValue("123 "));
        assertEquals("\\ @string/foo", ResStringEncoder.encodeAttributeValue(" @string/foo"));
        assertEquals(" foo", ResStringEncoder.encodeAttributeValue(" foo"));
        assertEquals(" ", ResStringEncoder.encodeAttributeValue(" "));
    }

    private static String escape(String value) {
        return ResStringEncoder.encodeTextValue(value);
    }
}
