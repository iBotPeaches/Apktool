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
import brut.androlib.res.data.StyledString;

import org.junit.*;
import static org.junit.Assert.*;

public class PositionalSpecifiersTest extends BaseTest {

    @Test
    public void noSpecifiersTest() {
        assertEquals("test", normalize("test"));
    }

    @Test
    public void twoSpecifiersTest() {
        assertEquals("%1$s, %2$s, and 1 other.", normalize("%s, %s, and 1 other."));
    }

    @Test
    public void twoPositionalSpecifiersTest() {
        assertEquals("%1$s, %2$s and 1 other", normalize("%1$s, %2$s and 1 other"));
    }

    @Test
    public void threeSpecifiersTest() {
        assertEquals("%1$s, %2$s, and %3$d other.", normalize("%s, %s, and %d other."));
    }

    @Test
    public void threePositionalSpecifiersTest() {
        assertEquals(" %1$s, %2$s and %3$d other", normalize(" %1$s, %2$s and %3$d other"));
    }

    @Test
    public void fourSpecifiersTest() {
        assertEquals("%1$s, %2$s, and %3$d other and %4$d.", normalize("%s, %s, and %d other and %d."));
    }

    @Test
    public void fourPositionalSpecifiersTest() {
        assertEquals(" %1$s, %2$s and %3$d other and %4$d.", normalize(" %1$s, %2$s and %3$d other and %4$d."));
    }

    @Test
    public void trailingPercentIsNotNumberedTest() {
        assertEquals("%1$d%", normalize("%d%"));
        assertEquals("%1$d files, 50%", normalize("%1$d files, 50%"));
        assertEquals("100%", normalize("100%"));
    }

    @Test
    public void trailingPercentWithTwoSpecifiersTest() {
        assertEquals("%1$s, %2$s, 50%", normalize("%s, %s, 50%"));
    }

    @Test
    public void trailingPercentIsCountedAsSpecifierTest() {
        int[][] specs = ResStringEncoder.findFormatSpecifiers("foo %d bar %");
        assertArrayEquals(new int[] { 4, 11 }, specs[0]);
        assertEquals(0, specs[1].length);
    }

    @Test
    public void lineSeparatorIsNotNumberedTest() {
        assertEquals("%1$d item%nfor %2$s", normalize("%d item%nfor %s"));
        assertEquals("%1$d%%%n%2$s", normalize("%d%%%n%s"));
        assertEquals("Total: %d%n", normalize("Total: %d%n"));
    }

    @Test
    public void lineSeparatorIsNotCountedAsSpecifierTest() {
        int[][] specs = ResStringEncoder.findFormatSpecifiers("%d%n%s");
        assertArrayEquals(new int[] { 0, 4 }, specs[0]);
        assertEquals(0, specs[1].length);
    }

    @Test
    public void relativeIndexIsNotNumberedTest() {
        assertEquals("%1$s %<s %2$s", normalize("%s %<s %s"));
        assertEquals("%1$d of %2$d (%<d left)", normalize("%d of %d (%<d left)"));
        assertEquals("%1$s %<s", normalize("%s %<s"));
    }

    @Test
    public void relativeIndexIsCountedAsSpecifierTest() {
        int[][] specs = ResStringEncoder.findFormatSpecifiers("%s %<s");
        assertArrayEquals(new int[] { 0, 3 }, specs[0]);
        assertEquals(0, specs[1].length);
    }

    @Test
    public void relativeIndexInEncodedTextTest() {
        assertEquals("%1$s and %&lt;s in %2$d", normalizeAndEncode("%s and %<s in %d"));
    }

    @Test
    public void tagAttributeIsNotNumberedTest() {
        String str = "%d files in %s";
        String tag = "a;href=https://example.com/my%20files";
        assertEquals("<a href=\"https://example.com/my%20files\">%1$d files</a> in %2$s",
            normalizeAndEncode(styled(str, new StyledString.Span(tag, 0, 7))));
        // A single specifier needs no number, the one in the attribute doesn't count.
        assertEquals("<a href=\"https://example.com/my%20files\">%d files</a>",
            normalizeAndEncode(styled("%d files", new StyledString.Span(tag, 0, 7))));
    }

    @Test
    public void spansAreShiftedTest() {
        assertEquals("%1$d of <b>%2$d</b> <i>files</i>", normalizeAndEncode(styled("%d of %d files",
            new StyledString.Span("b", 6, 7), new StyledString.Span("i", 9, 13))));
        assertEquals("%1$d<br/>%2$d", normalizeAndEncode(styled("%d%d", new StyledString.Span("br", 2, 1))));
    }

    private StyledString styled(String value, StyledString.Span... spans) {
        return new StyledString(value, spans);
    }

    private String normalizeAndEncode(CharSequence text) {
        return ResStringEncoder.encodeTextValue(ResStringEncoder.normalizeFormatSpecifiers(text));
    }

    private String normalize(String value) {
        return ResStringEncoder.normalizeFormatSpecifiers(value);
    }
}
