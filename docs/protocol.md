# Protocol Notes

This document describes the wire format implemented by
`com.zai.jmeter.sampler.XMLTCPSampler`. It is intentionally narrow: one request
frame and one response frame per JMeter sample.

## Frame layout

```text
 offset 0                     offset lengthDigits
 +----------------------------+--------------------------------------+
 | ASCII length prefix        | request/response bytes + terminator  |
 +----------------------------+--------------------------------------+
```

The length prefix is optional. When present it is zero-padded ASCII and has a
fixed width of 2 to 12 characters.

## Request encoding

Given a request body `request`, terminator `terminator`, encoding `charset`,
prefix width `digits`, and the `includesSelf` flag:

```text
payload = (request with one trailing line break removed) + terminator
body    = payload.getBytes(charset)
length  = body.length + (includesSelf ? digits : 0)
prefix  = zeroPadded(toString(length, radix), digits)
frame   = prefix.getBytes(US_ASCII) + body
```

`radix` is 10 for decimal mode, 16 for hexadecimal mode, or 0 for no prefix.
Hexadecimal digits are uppercase. The length is always a byte count after
encoding; multi-byte characters change the length.

### Length prefix modes

| `lengthMode` | Prefix | Notes |
| --- | --- | --- |
| `decimal` | ASCII `0`–`9` | Default. Width 2–12. |
| `hex` | ASCII `0`–`9`, `A`–`F` | Width 2–12; uppercase. |
| `none` | none | The terminator or connection close delimits the frame. |

When a prefix is used, a computed length that does not fit in `digits`
characters fails the sample before any bytes are sent.

### Includes-self mode

Some XML TCP stacks define the declared length as the total frame length, including
the prefix itself. In that case the prefix value is:

```text
declared = payloadLength + lengthDigits
```

On the response side the sampler subtracts `lengthDigits` before reading the
body. For example, with 8 digits and payload `<a/>\r\n` (6 bytes):

| Mode | Prefix | Frame |
| --- | --- | --- |
| Excludes self | `00000006` | `00000006<a/>\r\n` |
| Includes self | `00000014` | `00000014<a/>\r\n` |

## Terminators

| JMeter value | Bytes | Display in sampler data |
| --- | --- | --- |
| `CRLF` | `0D 0A` | `\r\n` |
| `LF` | `0A` | `\n` |
| `CR` | `0D` | `\r` |
| `NONE` | none | `无` |

The terminator is appended to the request and is included in the declared
length. If the request text already ends with CR, LF, or CRLF, one trailing line
break is removed first. This prevents an editor-inserted newline from producing
`CRLF CRLF` when the configured terminator is CRLF. The request is not otherwise
trimmed.

On response, the configured terminator is removed from the end of the body if
it is present. If the endpoint uses a different terminator than the configured
one, the bytes are left untouched.

## Response decoding

### Length-prefixed responses

1. Read exactly `lengthDigits` bytes.
2. Parse them as an unsigned integer in the configured radix.
3. If `includesSelf` is enabled, subtract `lengthDigits`.
4. Reject negative lengths and lengths above 32 MiB.
5. Read exactly that many bytes.
6. Strip the configured terminator.

A short read, an invalid prefix, or an out-of-range length fails the sample with
response code `500`.

### Responses without a length prefix

- With a terminator: read incrementally until the first occurrence of the
  terminator, then remove it. The terminator may span reads (for CRLF).
- Without a terminator: read until the server closes the connection.

The no-prefix/no-terminator combination is intended for request/response
servers that close after each response. It should not be used with a persistent
connection, because the sampler would wait for the server to close.

All response modes enforce a 32 MiB limit.

## Connection lifecycle

### Short connection (`connectionMode=short`)

1. Create a socket.
2. Connect with `connectTimeout`.
3. Set `SO_TIMEOUT` to `responseTimeout`.
4. Write the request and flush.
5. Read one response frame.
6. Close the socket in all cases.

### Long connection (`connectionMode=long`)

Sockets are cached in a `ThreadLocal` map keyed by `host:port`. A JMeter thread
reuses a socket for consecutive samples to the same target. The socket is
closed and removed from the cache after an I/O error or timeout, so the next
sample reconnects. `threadFinished()` closes every cached socket for that
thread. `interrupt()` closes the socket currently used by the sampler instance.

Long connections are per thread. Two JMeter threads never share a socket.

## Sample result mapping

| Situation | `success` | `responseCode` | `responseMessage` |
| --- | --- | --- | --- |
| Frame read | `true` | `200` | `OK`, or sanitized XML when enabled |
| Socket/read timeout | `false` | `504` | `timeout: ...` |
| Other I/O or validation error | `false` | `500` | exception or validation text |

`responseData` contains the raw decoded response bytes. `samplerData` contains
a diagnostic summary and the actual request frame, which is useful when
debugging length prefixes.

## JTL sanitization

When `saveResponse=true`, the XML response placed in `responseMessage` is
cleaned for CSV consumers:

1. CR, LF, and TAB become spaces.
2. Comma becomes semicolon.
3. The string is trimmed.
4. The string is truncated to 60,000 characters.

This affects only the JTL copy. Assertions and `responseData` still see the
original response.

## Interoperability checklist

Before pointing the sampler at a new XML TCP endpoint, confirm:

- Decimal or hexadecimal prefix, and the exact prefix width.
- Whether the declared length includes the prefix.
- Whether the terminator is CRLF, LF, CR, or absent.
- Whether the length counts bytes after character encoding.
- Whether the server keeps the connection open after the response.
- Whether the response is length-prefixed or terminated.
- Whether the endpoint expects a token or other handshake field in the XML.
- The maximum response size (the sampler caps it at 32 MiB).