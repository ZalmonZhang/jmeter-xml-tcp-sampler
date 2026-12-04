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

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.Charset;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.apache.jmeter.samplers.AbstractSampler;
import org.apache.jmeter.samplers.Entry;
import org.apache.jmeter.samplers.Interruptible;
import org.apache.jmeter.samplers.SampleResult;
import org.apache.jmeter.testelement.ThreadListener;

/**
 * XML TCP sampler for generic length-prefixed or terminated XML over raw TCP.
 *
 * <p>The default frame is an 8-digit ASCII decimal length (excluding the
 * prefix) followed by the request bytes and CRLF. The sampler can also run in
 * long-connection mode, disable the length prefix or use a hexadecimal prefix,
 * choose LF/CR/NONE, use GBK, and optionally keep the XML response for
 * JTL/report troubleshooting.</p>
 */
public class XMLTCPSampler extends AbstractSampler implements ThreadListener, Interruptible {

    private static final long serialVersionUID = 1L;

    public static final String SERVER = "XMLTCPSampler.server";
    public static final String PORT = "XMLTCPSampler.port";
    public static final String REQUEST = "XMLTCPSampler.request";
    public static final String CONNECTION_MODE = "XMLTCPSampler.connectionMode";
    public static final String USE_LENGTH_PREFIX = "XMLTCPSampler.useLengthPrefix";
    public static final String LENGTH_MODE = "XMLTCPSampler.lengthMode";
    public static final String LENGTH_DIGITS = "XMLTCPSampler.lengthDigits";
    public static final String LENGTH_INCLUDES_SELF = "XMLTCPSampler.lengthIncludesSelf";
    public static final String TERMINATOR = "XMLTCPSampler.terminator";
    public static final String REQUEST_ENCODING = "XMLTCPSampler.requestEncoding";
    public static final String CONNECT_TIMEOUT = "XMLTCPSampler.connectTimeout";
    public static final String RESPONSE_TIMEOUT = "XMLTCPSampler.responseTimeout";
    public static final String SAVE_RESPONSE = "XMLTCPSampler.saveResponse";

    public static final String MODE_SHORT = "short";
    public static final String MODE_LONG = "long";
    public static final String LENGTH_NONE = "none";
    public static final String LENGTH_DECIMAL = "decimal";
    public static final String LENGTH_HEX = "hex";
    public static final String TERM_CRLF = "CRLF";
    public static final String TERM_LF = "LF";
    public static final String TERM_CR = "CR";
    public static final String TERM_NONE = "NONE";
    public static final String ENCODING_UTF8 = "UTF-8";
    public static final String ENCODING_GBK = "GBK";

    private static final int DEFAULT_CONNECT_TIMEOUT = 20000;
    private static final int DEFAULT_RESPONSE_TIMEOUT = 60000;

    private static final ThreadLocal<Map<String, Socket>> LONG_SOCKETS =
            ThreadLocal.withInitial(ConcurrentHashMap::new);
    private volatile Socket activeSocket;

    @Override
    public SampleResult sample(Entry entry) {
        SampleResult result = new SampleResult();
        result.setSampleLabel(getName());
        result.setDataType(SampleResult.TEXT);

        String server = getPropertyAsString(SERVER, "127.0.0.1");
        int port = getPropertyAsInt(PORT, 19000);
        String request = getPropertyAsString(REQUEST, "");
        String mode = getPropertyAsString(CONNECTION_MODE, MODE_SHORT);
        String lengthMode = getPropertyAsString(LENGTH_MODE, "").trim();
        if (lengthMode.isEmpty()) {
            lengthMode = getPropertyAsBoolean(USE_LENGTH_PREFIX, true) ? LENGTH_DECIMAL : LENGTH_NONE;
        }
        int lengthRadix = TCPFrameCodec.lengthRadix(lengthMode);
        if (lengthRadix < 0) {
            return failBeforeSample(result, "unsupported length mode: " + lengthMode);
        }
        int digits = getPropertyAsInt(LENGTH_DIGITS, 8);
        boolean includesSelf = getPropertyAsBoolean(LENGTH_INCLUDES_SELF, false);
        String termName = getPropertyAsString(TERMINATOR, TERM_CRLF);
        String encodingName = getPropertyAsString(REQUEST_ENCODING, ENCODING_UTF8);
        int connectTimeout = getPropertyAsInt(CONNECT_TIMEOUT, DEFAULT_CONNECT_TIMEOUT);
        int responseTimeout = getPropertyAsInt(RESPONSE_TIMEOUT, DEFAULT_RESPONSE_TIMEOUT);
        boolean saveResponse = getPropertyAsBoolean(SAVE_RESPONSE, false);

        if (lengthRadix != 0
                && (digits < TCPFrameCodec.MIN_LENGTH_DIGITS || digits > TCPFrameCodec.MAX_LENGTH_DIGITS)) {
            return failBeforeSample(result, "length digits must be between "
                    + TCPFrameCodec.MIN_LENGTH_DIGITS + " and " + TCPFrameCodec.MAX_LENGTH_DIGITS);
        }
        if (port <= 0 || port > 65535) {
            return failBeforeSample(result, "port must be between 1 and 65535");
        }
        if (server == null || server.trim().isEmpty()) {
            return failBeforeSample(result, "server is required");
        }

        Charset charset;
        try {
            charset = Charset.forName(ENCODING_GBK.equalsIgnoreCase(encodingName) ? "GBK" : "UTF-8");
        } catch (Exception e) {
            return failBeforeSample(result, "unsupported encoding: " + encodingName);
        }

        String terminator = TCPFrameCodec.terminator(termName);
        byte[] requestBytes;
        try {
            requestBytes = TCPFrameCodec.buildRequest(request, charset, terminator,
                    lengthRadix, digits, includesSelf);
        } catch (IllegalArgumentException e) {
            return failBeforeSample(result, e.getMessage());
        }

        result.setSamplerData(requestSummary(server, port, mode, lengthMode, digits, includesSelf,
                termName, encodingName, connectTimeout, responseTimeout, saveResponse,
                requestBytes.length)
                + new String(requestBytes, charset));
        result.sampleStart();
        String host = server.trim();
        boolean reuse = MODE_LONG.equalsIgnoreCase(mode);
        Socket socket = null;
        try {
            socket = reuse
                    ? longSocket(host, port, connectTimeout, responseTimeout)
                    : newSocket(host, port, connectTimeout, responseTimeout);
            result.connectEnd();
            if (socket == null) {
                throw new IOException("failed to open socket");
            }
            OutputStream out = socket.getOutputStream();
            out.write(requestBytes);
            out.flush();

            byte[] response = TCPFrameCodec.readFrame(socket.getInputStream(),
                    lengthRadix, digits, includesSelf, terminator);
            result.latencyEnd();
            result.sampleEnd();
            result.setBytes(response.length);
            result.setBodySize(response.length);
            result.setSentBytes(requestBytes.length);
            result.setSuccessful(true);
            result.setResponseCode("200");
            result.setDataEncoding(charset.name());
            result.setResponseData(response);
            result.setDataType(SampleResult.TEXT);
            if (saveResponse) {
                result.setResponseMessage(sanitizeForJtl(new String(response, charset)));
            } else {
                result.setResponseMessage("OK");
            }
        } catch (SocketTimeoutException e) {
            result.sampleEnd();
            result.setSuccessful(false);
            result.setResponseCode("504");
            result.setResponseMessage("timeout: " + e.getMessage());
            closeQuietly(socket, reuse, host, port);
        } catch (Exception e) {
            result.sampleEnd();
            result.setSuccessful(false);
            result.setResponseCode("500");
            result.setResponseMessage(e.getClass().getSimpleName() + ": " + e.getMessage());
            closeQuietly(socket, reuse, host, port);
        } finally {
            if (!reuse) {
                closeQuietly(socket);
                if (activeSocket == socket) {
                    activeSocket = null;
                }
            }
        }
        return result;
    }

    private static SampleResult failBeforeSample(SampleResult result, String message) {
        result.sampleStart();
        result.sampleEnd();
        result.setSuccessful(false);
        result.setResponseCode("500");
        result.setResponseMessage(message);
        return result;
    }

    private static String requestSummary(String server, int port, String mode, String lengthMode,
                                         int digits, boolean includesSelf, String termName,
                                         String encodingName, int connectTimeout, int responseTimeout,
                                         boolean saveResponse, int frameBytes) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("目标服务器: ").append(server).append(':').append(port).append('\n');
        sb.append("连接方式: ").append(mode).append('\n');
        sb.append("超时(ms): 连接=").append(connectTimeout)
                .append(", 响应=").append(responseTimeout).append('\n');
        sb.append("长度位: ").append(lengthMode)
                .append(", 位数=").append(digits)
                .append(", 含自身=").append(includesSelf).append('\n');
        sb.append("结束符: ").append(TCPFrameCodec.terminatorLabel(termName)).append('\n');
        sb.append("编码: ").append(encodingName).append('\n');
        sb.append("保存响应到 JTL: ").append(saveResponse).append('\n');
        sb.append("实际发送字节: ").append(frameBytes).append('\n');
        sb.append("---- 实际发送报文 ----\n");
        return sb.toString();
    }

    private Socket newSocket(String host, int port, int connectTimeout, int responseTimeout)
            throws IOException {
        Socket socket = new Socket();
        try {
            socket.setTcpNoDelay(true);
            socket.connect(new InetSocketAddress(host, port), connectTimeout);
            socket.setSoTimeout(responseTimeout);
            activeSocket = socket;
            return socket;
        } catch (IOException e) {
            closeQuietly(socket);
            throw e;
        }
    }

    private Socket longSocket(String host, int port, int connectTimeout, int responseTimeout)
            throws IOException {
        String key = host + ":" + port;
        Map<String, Socket> sockets = LONG_SOCKETS.get();
        Socket socket = sockets.get(key);
        if (socket != null && !socket.isClosed() && socket.isConnected()) {
            socket.setSoTimeout(responseTimeout);
            activeSocket = socket;
            return socket;
        }
        sockets.remove(key);
        Socket created = newSocket(host, port, connectTimeout, responseTimeout);
        sockets.put(key, created);
        return created;
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException ignored) {
            // Best effort cleanup.
        }
    }

    private void closeQuietly(Socket socket, boolean reuse, String host, int port) {
        if (reuse && socket != null) {
            Map<String, Socket> sockets = LONG_SOCKETS.get();
            String key = host + ":" + port;
            if (sockets.get(key) == socket) {
                sockets.remove(key);
            }
        }
        closeQuietly(socket);
        if (activeSocket == socket) {
            activeSocket = null;
        }
    }

    /**
     * Kept for backwards compatibility. New code should use
     * {@link TCPFrameCodec#sanitizeForJtl(String)} internally.
     */
    public static String sanitizeForJtl(String text) {
        return TCPFrameCodec.sanitizeForJtl(text);
    }

    @Override
    public void threadStarted() {
        // Sockets are created lazily by the sampler.
    }

    @Override
    public void threadFinished() {
        Map<String, Socket> sockets = LONG_SOCKETS.get();
        for (Socket socket : sockets.values()) {
            closeQuietly(socket);
            if (activeSocket == socket) {
                activeSocket = null;
            }
        }
        sockets.clear();
        LONG_SOCKETS.remove();
    }

    @Override
    public boolean interrupt() {
        Socket socket = activeSocket;
        activeSocket = null;
        if (socket == null) {
            return false;
        }
        closeQuietly(socket);
        return true;
    }
}