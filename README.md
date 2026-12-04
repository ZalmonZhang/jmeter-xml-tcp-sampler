# JMeter XML TCP Sampler

[![CI](https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/actions/workflows/ci.yml/badge.svg)](https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/ZalmonZhang/jmeter-xml-tcp-sampler)](https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/releases)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

A standalone Apache JMeter sampler for generic XML messages over raw TCP,
including protocols that frame messages with an optional ASCII length prefix.
It sends one request frame and reads one response frame per sample, with
configurable length prefixes, terminators, encodings, and short/long connection
handling.

**中文摘要：** 这是一个通用的 JMeter XML TCP Sampler 插件，支持短/长连接、
ASCII 十进制/十六进制长度位、CRLF/LF/CR/无结束符、UTF-8/GBK、XML 编辑与
格式化，并可选把清理后的 XML 响应写入 CSV JTL 的 `responseMessage`。产物为
Java 8 字节码，已在 JMeter 5.6.3 上验证。

## Features

- Native JMeter sampler (`com.zai.jmeter.sampler.XMLTCPSampler`) with a Swing
  GUI (`com.zai.jmeter.sampler.XMLTCPSamplerGui`).
- Short connection mode: connect, send one frame, read one response, close.
- Long connection mode: one reusable socket per JMeter thread and target.
- Length prefix modes:
  - ASCII decimal, zero-padded, 2 to 12 digits.
  - ASCII uppercase hexadecimal, zero-padded, 2 to 12 digits.
  - No length prefix.
- Optional "length includes itself" mode.
- Terminators: CRLF, LF, CR, or none.
- Request/response encodings: UTF-8 or GBK.
- XML request editor with format and minify actions.
- Compact `zz - XML TCP Sampler` menu label, with a small `Help on this plugin`
  link beside the XML format buttons.
- Optional sanitized XML response in the CSV JTL `responseMessage` field.
- JMeter variables and functions such as `${accountNo}` and `${__UUID}` work in
  sampler fields, including port and timeout fields.
- Java 8 bytecode; no runtime dependencies beyond JMeter and the
  RSyntaxTextArea library already bundled with JMeter.

## Compatibility

| Component | Supported / tested |
| --- | --- |
| Apache JMeter | 5.6.x, tested with 5.6.3 |
| Java runtime | Java 8+ (plugin classes are Java 8 / class file 52) |
| Build JDK | JDK 17 or 21 recommended; Maven uses `maven.compiler.release=8` |
| GUI dependency | RSyntaxTextArea, bundled with JMeter 5.6.3 |
| Operating system | Any OS supported by JMeter |

The sampler is compiled against JMeter 5.6.3. Older JMeter versions may work,
but they are not part of the test matrix.

## Installation

1. Download `jmeter-xml-tcp-sampler-0.1.0.jar` from the
   [releases page](https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/releases).
2. Copy it into `$JMETER_HOME/lib/ext/`.
3. Restart JMeter.
4. Add **Sampler → zz - XML TCP Sampler** to a Thread Group.

```bash
cp jmeter-xml-tcp-sampler-0.1.0.jar "$JMETER_HOME/lib/ext/"
```

```powershell
Copy-Item .\jmeter-xml-tcp-sampler-0.1.0.jar "$env:JMETER_HOME\lib\ext\"
```

Do not copy the plugin jar into `lib/`; JMeter loads plugins from `lib/ext/`.

## Build

### Maven

Requirements: JDK 17 or 21 and Maven 3.6.3+.

```bash
mvn -B verify
```

The build creates `target/jmeter-xml-tcp-sampler-0.1.0.jar`, runs the unit
tests, and writes `Implementation-Version: 0.1.0` to the manifest. The compiled
classes target Java 8 (`major version: 52`).

### Local JMeter installation (no Maven)

`build.ps1` and `build.sh` compile directly against the jars in a local JMeter
installation. They read `JMETER_HOME` and `JAVA_HOME`, or accept explicit
arguments.

```powershell
# Windows PowerShell
$env:JMETER_HOME = "C:\apache-jmeter-5.6.3"
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21"
.\build.ps1
.\build.ps1 -Install   # optional: copy to %JMETER_HOME%\lib\ext
```

```bash
# Linux / macOS / Git Bash
export JMETER_HOME=/opt/apache-jmeter-5.6.3
export JAVA_HOME=/opt/jdk-21
./build.sh
./build.sh --install  # optional: copy to $JMETER_HOME/lib/ext
```

Both scripts write `build/jmeter-xml-tcp-sampler-<version>.jar`. The scripts
use `--release 8` on JDK 9+ and fall back to `-source 8 -target 8` on JDK 8.

## GUI fields

| GUI field | JMX property | Default | Notes |
| --- | --- | --- | --- |
| Target server | `XMLTCPSampler.server` | `127.0.0.1` | Hostname or IP; variables/functions allowed. |
| Port | `XMLTCPSampler.port` | `19000` | 1–65535; variables/functions allowed. |
| Connection mode | `XMLTCPSampler.connectionMode` | `short` | `short` or `long`. |
| Length mode | `XMLTCPSampler.lengthMode` | `decimal` | `decimal`, `hex`, or `none`. |
| Length digits | `XMLTCPSampler.lengthDigits` | `8` | 2–12 when a prefix is used. |
| Length includes self | `XMLTCPSampler.lengthIncludesSelf` | `false` | Add the prefix width to the declared length. |
| Terminator | `XMLTCPSampler.terminator` | `CRLF` | `CRLF`, `LF`, `CR`, or `NONE`. |
| Encoding | `XMLTCPSampler.requestEncoding` | `UTF-8` | `UTF-8` or `GBK`; other values fall back to UTF-8. |
| Connect timeout | `XMLTCPSampler.connectTimeout` | `20000` | Milliseconds. |
| Response timeout | `XMLTCPSampler.responseTimeout` | `60000` | Milliseconds. |
| Request XML | `XMLTCPSampler.request` | empty | Request body without the terminator. |
| Save response to JTL | `XMLTCPSampler.saveResponse` | `false` | Put sanitized response XML into `responseMessage`. |

The **Format XML** and **Minify XML** buttons only transform the editor text;
they do not change the wire protocol. XML parsing is configured to reject
DOCTYPE declarations and external entities.

The legacy `XMLTCPSampler.useLengthPrefix` property is still recognized when
`XMLTCPSampler.lengthMode` is missing. Existing JMX files and GoMeter imports
that use the original field names remain compatible.

See [docs/jmx-properties.md](docs/jmx-properties.md) for the complete property
reference.

## Frame format

A request frame is:

```text
+----------------------+-------------------------------+
| ASCII length prefix  | request bytes + terminator     |
+----------------------+-------------------------------+
```

```text
payload  = UTF8_or_GBK(request + terminator)
length   = byteLength(payload) + (lengthIncludesSelf ? lengthDigits : 0)
prefix   = zeroPadded(length, lengthDigits, decimalOrHex)
frame    = ASCII(prefix) + payload
```

- The length is a byte count, not a character count.
- Decimal prefixes contain ASCII digits; hexadecimal prefixes use uppercase
  ASCII `A`–`F`.
- The terminator is part of the payload and is included in the declared length.
- If the request text already ends with CR, LF, or CRLF, one trailing line
  break is removed before the configured terminator is appended.
- Examples for the request `<a/>` with CRLF and an 8-digit decimal prefix:

| Mode | Declared length | Frame prefix |
| --- | --- | --- |
| Excludes prefix | 6 (`<a/>` + CRLF) | `00000006<a/>\r\n` |
| Includes prefix | 14 (6 + 8) | `00000014<a/>\r\n` |

Response handling:

1. Read exactly `lengthDigits` bytes and parse the declared length.
2. If "includes self" is enabled, subtract `lengthDigits`.
3. Read exactly that many bytes.
4. Remove the configured terminator from the end of the body, if present.
5. Enforce a 32 MiB response limit per sample.

With no length prefix and a terminator, the sampler reads until the first
terminator. With no prefix and no terminator, it reads until the server closes
the connection.

See [docs/protocol.md](docs/protocol.md) for details and examples.

## JTL response behavior

When **Save response to JTL** is enabled:

- The response body is decoded with the configured encoding.
- Carriage returns, line feeds, and tabs become spaces.
- Commas become semicolons so the value is safe in a CSV JTL.
- Leading/trailing whitespace is trimmed.
- The value is truncated to 60,000 characters.
- The cleaned string is stored in the sample's `responseMessage`.

When the option is disabled, `responseMessage` is `OK` and the full response is
still available in `responseData` (subject to JMeter's own save settings).

To include the column in a CSV JTL from the command line:

```bash
jmeter -n -t examples/basic.jmx -l result.jtl \
  -Jjmeter.save.saveservice.response_message=true
```

The plugin deliberately does not change the response body used for assertions;
only the JTL copy is sanitized.

## Example

[`examples/basic.jmx`](examples/basic.jmx) is a minimal test plan:

- 1 virtual user, 1 second ramp-up, 3 iterations.
- Target `127.0.0.1:19000`.
- 8-digit decimal length, excludes prefix, CRLF, UTF-8, short connection.
- `saveResponse=true`.

The example assumes an XML TCP-compatible TCP endpoint is listening on
`127.0.0.1:19000`. Replace the host, port, request, `token`, and account number
with values for your environment. The `token` value `esb-demo-token` is a
placeholder used by the local demo endpoint.

Run it headlessly:

```bash
jmeter -n -t examples/basic.jmx -l result.jtl \
  -Jjmeter.save.saveservice.response_message=true
```

With the demo endpoint used during development, the plan produced 3 samples,
0 errors, and XML responses such as:

```text
<response><header><code>0000</code><message>OK</message>...</header>...</response>
```

## Limitations

- One request and one response per sample; no multiplexing or asynchronous
  correlation.
- Long connections are reused only within a JMeter thread and target. There is
  no cross-thread connection pool.
- Plain TCP only: no TLS, HTTP, authentication handshake, compression, or
  message-level signing.
- Transport success is reported as response code `200` when a response frame is
  read. Business errors inside the XML do not fail the sample automatically;
  add a Response Assertion for fields such as `<code>0000</code>`.
- With no length prefix and no terminator, the server must close the connection
  after each response.
- The Swing UI labels are Chinese; this documentation is English-first.
- The 32 MiB response limit and 60,000-character JTL limit are intentional
  safeguards.
- This project implements a generic protocol style and is not affiliated with
  any specific vendor or standards body.

## Development

```bash
mvn -B verify          # compile, run 22 unit tests, package the jar
```

Unit tests use JUnit 5 and cover length encoding, prefix width and overflow,
terminator handling, frame reading, and JTL sanitization. The wire-format logic
lives in `TCPFrameCodec`, which has no JMeter dependencies.

When changing the sampler:

- Keep the package `com.zai.jmeter.sampler` and the class names
  `XMLTCPSampler` and `XMLTCPSamplerGui` unchanged; existing JMX files and
  GoMeter imports depend on them.
- Keep Java 8 source compatibility.
- Add tests for protocol changes.
- Do not commit `build/`, `target/`, `.class`, or `.jar` files.

See [CONTRIBUTING.md](CONTRIBUTING.md) for the pull-request workflow.

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE) and
[NOTICE](NOTICE).

Copyright 2026 ZalmonZhang.