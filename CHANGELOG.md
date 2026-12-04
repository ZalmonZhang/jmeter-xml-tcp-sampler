# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project follows [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.1.0] - 2026-12-04

### Added

- Initial public release of the JMeter XML TCP Sampler.
- Native JMeter sampler and Swing GUI:
  `com.zai.jmeter.sampler.XMLTCPSampler` and
  `com.zai.jmeter.sampler.XMLTCPSamplerGui`.
- Short and long TCP connection modes.
- ASCII decimal and uppercase hexadecimal length prefixes, 2–12 digits,
  zero-padded, with optional length-includes-self behavior.
- CRLF, LF, CR, and no-terminator framing.
- UTF-8 and GBK request/response encoding.
- XML request editor with format and minify actions.
- Optional sanitized XML response in the CSV JTL `responseMessage` field.
- Maven build producing `jmeter-xml-tcp-sampler-0.1.0.jar`, with JMeter
  dependencies in `provided` scope and `Implementation-Version` in the manifest.
- `build.ps1` and `build.sh` local build scripts that compile against an
  existing JMeter installation.
- Minimal `examples/basic.jmx` test plan for `127.0.0.1:19000`.
- Protocol and JMX property documentation.
- JUnit 5 tests for length prefixes, terminators, frame reading, and JTL
  sanitization.
- GitHub Actions CI and release workflows, issue templates, and contribution
  and security policies.

### Changed

- Target Java 8 bytecode explicitly with `maven.compiler.release=8`.
- Split the wire codec into the package-private, JMeter-independent
  `TCPFrameCodec` to make protocol behavior unit testable.
- Use the compact `zz - XML TCP Sampler` menu label and a small GitHub help
  link beside the XML format buttons.
- Keep the request note in the group title instead of a separate hint or
  hover tooltip.

### Fixed

- Removed hard-coded absolute JMeter/JDK paths from the local build script.
- Avoided leaking long-connection sockets when a sample fails.
- Corrected interrupt handling to return the boolean required by JMeter's
  `Interruptible` contract.

### Security

- XML formatting rejects DOCTYPE declarations and external entities.
- JTL response copies are sanitized and truncated to avoid malformed CSV rows
  and oversized result fields.

[0.1.0]: https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/releases/tag/v0.1.0