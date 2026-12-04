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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * Stateless frame encoding and decoding helpers for {@link XMLTCPSampler}.
 *
 * <p>This class deliberately has no JMeter dependencies so the wire-format
 * rules can be unit tested with plain Java.</p>
 */
final class TCPFrameCodec {

    static final int MAX_RESPONSE = 32 * 1024 * 1024;
    static final int MAX_JTL_RESPONSE_CHARS = 60000;
    static final int MIN_LENGTH_DIGITS = 2;
    static final int MAX_LENGTH_DIGITS = 12;

    private static final byte[] EMPTY = new byte[0];

    private TCPFrameCodec() {
    }

    /**
     * Resolves a configured terminator name to its byte representation.
     * Unknown names fall back to CRLF, matching the GUI default.
     */
    static String terminator(String name) {
        if (name == null) {
            return "\r\n";
        }
        switch (name.trim().toUpperCase(Locale.ROOT)) {
            case "LF":
                return "\n";
            case "CR":
                return "\r";
            case "NONE":
            case "无":
                return "";
            case "CRLF":
            default:
                return "\r\n";
        }
    }

    /**
     * Human-readable terminator label used in sampler data.
     */
    static String terminatorLabel(String name) {
        if (name == null) {
            return "\\r\\n";
        }
        switch (name.trim().toUpperCase(Locale.ROOT)) {
            case "LF":
                return "\\n";
            case "CR":
                return "\\r";
            case "NONE":
            case "无":
                return "无";
            case "CRLF":
            default:
                return "\\r\\n";
        }
    }

    /**
     * Returns 0 for no prefix, 10 for decimal, 16 for hexadecimal, or -1 for
     * an unsupported value.
     */
    static int lengthRadix(String mode) {
        if (mode == null) {
            return 10;
        }
        switch (mode.trim().toLowerCase(Locale.ROOT)) {
            case "none":
                return 0;
            case "hex":
                return 16;
            case "decimal":
                return 10;
            default:
                return -1;
        }
    }

    /**
     * Builds a complete request frame.
     *
     * <pre>
     * payload = request + terminator
     * length  = len(payload) + (includesSelf ? digits : 0)
     * frame   = zeroPadded(length, digits, radix) + payload
     * </pre>
     */
    static byte[] buildRequest(String request, Charset charset, String terminator,
                               int radix, int digits, boolean includesSelf) {
        if (radix != 0 && (digits < MIN_LENGTH_DIGITS || digits > MAX_LENGTH_DIGITS)) {
            throw new IllegalArgumentException("length digits must be between "
                    + MIN_LENGTH_DIGITS + " and " + MAX_LENGTH_DIGITS);
        }

        String body = request == null ? "" : request;
        // The GUI adds the terminator from the separate option. Strip one
        // trailing line break so a formatted request ending in LF does not
        // become LF+CRLF when the configured terminator is CRLF.
        if (!terminator.isEmpty()) {
            body = stripTrailingLineBreak(body);
        }
        byte[] payload = (body + terminator).getBytes(charset);
        if (radix == 0) {
            return payload;
        }

        int length = payload.length + (includesSelf ? digits : 0);
        String prefix = Integer.toString(length, radix);
        if (radix == 16) {
            prefix = prefix.toUpperCase(Locale.ROOT);
        }
        if (prefix.length() > digits) {
            throw new IllegalArgumentException("frame length " + length
                    + " exceeds " + digits + " digits");
        }

        StringBuilder padded = new StringBuilder(digits);
        for (int i = prefix.length(); i < digits; i++) {
            padded.append('0');
        }
        padded.append(prefix);

        byte[] prefixBytes = padded.toString().getBytes(StandardCharsets.US_ASCII);
        byte[] frame = new byte[prefixBytes.length + payload.length];
        System.arraycopy(prefixBytes, 0, frame, 0, prefixBytes.length);
        System.arraycopy(payload, 0, frame, prefixBytes.length, payload.length);
        return frame;
    }

    static String stripTrailingLineBreak(String value) {
        if (value.endsWith("\r\n")) {
            return value.substring(0, value.length() - 2);
        }
        if (value.endsWith("\n") || value.endsWith("\r")) {
            return value.substring(0, value.length() - 1);
        }
        return value;
    }

    /**
     * Removes the configured terminator from the end of a response body.
     */
    static byte[] stripTerminator(byte[] body, String terminator) {
        if (body == null || body.length == 0 || terminator == null || terminator.isEmpty()) {
            return body == null ? EMPTY : body;
        }
        byte[] term = terminator.getBytes(StandardCharsets.US_ASCII);
        if (body.length < term.length) {
            return body;
        }
        int offset = body.length - term.length;
        for (int i = 0; i < term.length; i++) {
            if (body[offset + i] != term[i]) {
                return body;
            }
        }
        return Arrays.copyOf(body, offset);
    }

    /**
     * Reads one response frame.
     *
     * <p>With a length prefix the declared number of bytes is read exactly.
     * Without a length prefix the configured terminator delimits the frame.
     * With neither a prefix nor a terminator the stream is read until the peer
     * closes the connection.</p>
     */
    static byte[] readFrame(InputStream in, int radix, int digits,
                            boolean includesSelf, String terminator) throws IOException {
        if (radix != 0) {
            byte[] prefix = readExactly(in, digits);
            long length;
            try {
                length = Long.parseLong(new String(prefix, StandardCharsets.US_ASCII), radix);
            } catch (NumberFormatException e) {
                throw new IOException("invalid length prefix: "
                        + new String(prefix, StandardCharsets.US_ASCII));
            }
            if (includesSelf) {
                length -= digits;
            }
            if (length < 0 || length > MAX_RESPONSE) {
                throw new IOException("response length out of range: " + length);
            }
            byte[] body = readExactly(in, (int) length);
            return stripTerminator(body, terminator);
        }
        if (terminator.isEmpty()) {
            return readAll(in, MAX_RESPONSE);
        }
        return readUntilTerminator(in, terminator, MAX_RESPONSE);
    }

    private static byte[] readUntilTerminator(InputStream in, String terminator, int max)
            throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1024);
        byte[] term = terminator.getBytes(StandardCharsets.US_ASCII);
        int matched = 0;
        int b;
        while ((b = in.read()) != -1) {
            out.write(b);
            if (out.size() > max) {
                throw new IOException("response exceeds " + max + " bytes");
            }
            if ((byte) b == term[matched]) {
                matched++;
                if (matched == term.length) {
                    byte[] all = out.toByteArray();
                    return Arrays.copyOf(all, all.length - term.length);
                }
            } else if ((byte) b == term[0]) {
                matched = 1;
            } else {
                matched = 0;
            }
        }
        throw new IOException("connection closed before terminator");
    }

    static byte[] readExactly(InputStream in, int n) throws IOException {
        byte[] out = new byte[n];
        int offset = 0;
        while (offset < n) {
            int read = in.read(out, offset, n - offset);
            if (read < 0) {
                throw new IOException("connection closed while reading frame");
            }
            offset += read;
        }
        return out;
    }

    static byte[] readAll(InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1024);
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
            if (out.size() > max) {
                throw new IOException("response exceeds " + max + " bytes");
            }
        }
        return out.toByteArray();
    }

    /**
     * Makes a response safe for a CSV JTL {@code responseMessage} field.
     * Line breaks and tabs become spaces, commas become semicolons, and very
     * large responses are truncated.
     */
    static String sanitizeForJtl(String text) {
        if (text == null) {
            return "";
        }
        String value = text.replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .replace(',', ';')
                .trim();
        if (value.length() > MAX_JTL_RESPONSE_CHARS) {
            value = value.substring(0, MAX_JTL_RESPONSE_CHARS);
        }
        return value;
    }
}