/*
 * Copyright 2026 ZalmonZhang
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.zai.jmeter.sampler;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class TCPFrameCodecTest {

    private static final Charset UTF8 = StandardCharsets.UTF_8;

    @Test
    void encodesEightDigitDecimalLengthExcludingPrefix() {
        byte[] frame = TCPFrameCodec.buildRequest("<a/>", UTF8, "\r\n", 10, 8, false);
        assertArrayEquals(bytes("00000006<a/>\r\n"), frame);
    }

    @Test
    void encodesLengthIncludingItself() {
        byte[] frame = TCPFrameCodec.buildRequest("<a/>", UTF8, "\r\n", 10, 8, true);
        assertArrayEquals(bytes("00000014<a/>\r\n"), frame);
    }

    @Test
    void padsToTwoAndTwelveDigits() {
        assertArrayEquals(bytes("10abcdefgh\r\n"),
                TCPFrameCodec.buildRequest("abcdefgh", UTF8, "\r\n", 10, 2, false));
        assertArrayEquals(bytes("000000000005abc\r\n"),
                TCPFrameCodec.buildRequest("abc", UTF8, "\r\n", 10, 12, false));
    }

    @Test
    void encodesUppercaseHexadecimalPrefix() {
        byte[] frame = TCPFrameCodec.buildRequest("<a/>", UTF8, "\r\n", 16, 4, false);
        assertArrayEquals(bytes("0006<a/>\r\n"), frame);
    }

    @Test
    void countsEncodedBytesForGbk() {
        Charset gbk = Charset.forName("GBK");
        byte[] body = "中\r\n".getBytes(gbk);
        byte[] prefix = bytes("00000004");
        byte[] expected = new byte[prefix.length + body.length];
        System.arraycopy(prefix, 0, expected, 0, prefix.length);
        System.arraycopy(body, 0, expected, prefix.length, body.length);

        assertArrayEquals(expected, TCPFrameCodec.buildRequest("中", gbk, "\r\n", 10, 8, false));
    }

    @Test
    void omitsPrefixWhenLengthModeIsNone() {
        byte[] frame = TCPFrameCodec.buildRequest("<a/>", UTF8, "\r\n", 0, 8, false);
        assertArrayEquals(bytes("<a/>\r\n"), frame);
    }

    @Test
    void rejectsLengthThatDoesNotFitTheConfiguredDigits() {
        char[] body = new char[100];
        java.util.Arrays.fill(body, 'a');
        assertThrows(IllegalArgumentException.class,
                () -> TCPFrameCodec.buildRequest(new String(body), UTF8, "\r\n", 10, 2, false));
    }

    @Test
    void rejectsLengthDigitCountsOutsideSupportedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> TCPFrameCodec.buildRequest("abc", UTF8, "\r\n", 10, 1, false));
        assertThrows(IllegalArgumentException.class,
                () -> TCPFrameCodec.buildRequest("abc", UTF8, "\r\n", 10, 13, false));
    }

    @Test
    void appendsTerminatorOnlyOnce() {
        assertArrayEquals(bytes("00000006<a/>\r\n"),
                TCPFrameCodec.buildRequest("<a/>\r\n", UTF8, "\r\n", 10, 8, false));
        assertArrayEquals(bytes("00000006<a/>\r\n"),
                TCPFrameCodec.buildRequest("<a/>\n", UTF8, "\r\n", 10, 8, false));
        assertArrayEquals(bytes("00000006<a/>\r\n"),
                TCPFrameCodec.buildRequest("<a/>\r", UTF8, "\r\n", 10, 8, false));
    }

    @Test
    void preservesContentWhenNoTerminatorIsConfigured() {
        assertArrayEquals(bytes("x\n"),
                TCPFrameCodec.buildRequest("x\n", UTF8, "", 0, 8, false));
    }

    @Test
    void stripsOneTrailingLineBreak() {
        assertEquals("abc", TCPFrameCodec.stripTrailingLineBreak("abc\r\n"));
        assertEquals("abc", TCPFrameCodec.stripTrailingLineBreak("abc\n"));
        assertEquals("abc", TCPFrameCodec.stripTrailingLineBreak("abc\r"));
        assertEquals("abc ", TCPFrameCodec.stripTrailingLineBreak("abc "));
        assertEquals("abc", TCPFrameCodec.stripTrailingLineBreak("abc"));
    }

    @Test
    void stripsConfiguredTerminatorFromResponse() {
        assertArrayEquals(bytes("abc"),
                TCPFrameCodec.stripTerminator(bytes("abc\r\n"), "\r\n"));
        assertArrayEquals(bytes("abc\r\n"),
                TCPFrameCodec.stripTerminator(bytes("abc\r\n"), ""));
        assertArrayEquals(bytes("abc\n"),
                TCPFrameCodec.stripTerminator(bytes("abc\n"), "\r\n"));
    }

    @Test
    void readsLengthPrefixedFrameAndStripsTerminator() throws IOException {
        byte[] response = TCPFrameCodec.readFrame(stream("00000006<a/>\r\n"), 10, 8, false, "\r\n");
        assertArrayEquals(bytes("<a/>"), response);
    }

    @Test
    void readsLengthIncludingPrefix() throws IOException {
        byte[] response = TCPFrameCodec.readFrame(stream("00000014<a/>\r\n"), 10, 8, true, "\r\n");
        assertArrayEquals(bytes("<a/>"), response);
    }

    @Test
    void readsTerminatedFrameWithoutPrefix() throws IOException {
        byte[] response = TCPFrameCodec.readFrame(stream("<a/>\r\n"), 0, 8, false, "\r\n");
        assertArrayEquals(bytes("<a/>"), response);
    }

    @Test
    void readsUntilEndOfStreamWithoutPrefixOrTerminator() throws IOException {
        byte[] response = TCPFrameCodec.readFrame(stream("<a/>"), 0, 8, false, "");
        assertArrayEquals(bytes("<a/>"), response);
    }

    @Test
    void rejectsInvalidPrefix() {
        IOException error = assertThrows(IOException.class,
                () -> TCPFrameCodec.readFrame(stream("XXXXXXXX<a/>"), 10, 8, false, "\r\n"));
        assertTrue(error.getMessage().contains("invalid length prefix"));
    }

    @Test
    void rejectsOversizedResponseBeforeAllocatingIt() {
        IOException error = assertThrows(IOException.class,
                () -> TCPFrameCodec.readFrame(stream("33554433"), 10, 8, false, "\r\n"));
        assertTrue(error.getMessage().contains("out of range"));
    }

    @Test
    void rejectsTruncatedFrame() {
        assertThrows(IOException.class,
                () -> TCPFrameCodec.readFrame(stream("00000010abc"), 10, 8, false, "\r\n"));
    }

    @Test
    void sanitizesResponseForCsvJtl() {
        assertEquals("a  b c;d", TCPFrameCodec.sanitizeForJtl("a\r\nb\tc,d"));
        assertEquals("abc", TCPFrameCodec.sanitizeForJtl("  abc  "));
        assertEquals("", TCPFrameCodec.sanitizeForJtl(null));
    }

    @Test
    void truncatesLongResponseForJtl() {
        StringBuilder value = new StringBuilder();
        for (int i = 0; i < TCPFrameCodec.MAX_JTL_RESPONSE_CHARS + 5; i++) {
            value.append('x');
        }
        String sanitized = TCPFrameCodec.sanitizeForJtl(value.toString());
        assertEquals(TCPFrameCodec.MAX_JTL_RESPONSE_CHARS, sanitized.length());
    }

    @Test
    void resolvesLengthModesAndTerminators() {
        assertEquals(0, TCPFrameCodec.lengthRadix("none"));
        assertEquals(10, TCPFrameCodec.lengthRadix("decimal"));
        assertEquals(16, TCPFrameCodec.lengthRadix("HEX"));
        assertEquals(-1, TCPFrameCodec.lengthRadix("binary"));
        assertEquals("\r\n", TCPFrameCodec.terminator("CRLF"));
        assertEquals("\n", TCPFrameCodec.terminator("LF"));
        assertEquals("\r", TCPFrameCodec.terminator("CR"));
        assertEquals("", TCPFrameCodec.terminator("NONE"));
    }

    private static byte[] bytes(String value) {
        return value.getBytes(UTF8);
    }

    private static ByteArrayInputStream stream(String value) {
        return new ByteArrayInputStream(bytes(value));
    }
}