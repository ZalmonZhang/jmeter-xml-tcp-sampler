# Security Policy

## Supported versions

| Version | Supported |
| --- | --- |
| 0.1.x | Yes |
| Older / unreleased snapshots | No |

Security fixes are made on `main` and released as a new patch version.

## Reporting a vulnerability

Please do **not** open a public issue for a suspected vulnerability.

Use GitHub's private vulnerability reporting:

1. Open <https://github.com/ZalmonZhang/jmeter-xml-tcp-sampler/security/advisories/new>.
2. Describe the issue, affected version, reproduction steps, and impact.
3. Include a minimal JMX file or code sample if it helps, with secrets removed.

If private reporting is unavailable, open a public issue that asks for a
private contact channel and contains no exploit details.

Please include:

- Plugin version and JMeter/Java versions.
- The relevant sampler configuration.
- Whether the issue affects confidentiality, integrity, or availability.
- Any known workaround.

## Scope

In scope:

- The sampler, GUI, frame codec, and build/release configuration in this
  repository.
- Socket lifecycle, timeout handling, response size limits, and JTL
  sanitization.
- XML parsing in the GUI formatter.

Out of scope:

- Vulnerabilities in Apache JMeter, Java, RSyntaxTextArea, or the target XML TCP
  server. Report those to the respective maintainers.
- Plain-TCP traffic exposure. This plugin does not provide TLS; use a trusted
  network, VPN, or tunnel when traffic must be protected.
- Secrets placed in JMX files or JTL results by users.

## Security notes for users

- Treat JTL files as sensitive. When `saveResponse=true`, response XML is copied
  into `responseMessage`, and it may contain account data or tokens.
- The plugin sends exactly the configured bytes. It does not redact secrets from
  `samplerData` or `responseData`.
- XML formatting rejects DOCTYPE declarations and external entities, but the
  plugin does not validate or sanitize response XML beyond the JTL copy.
- Response frames are capped at 32 MiB; request size is limited by available
  memory and the configured prefix width.
- Long connections are reused per JMeter thread. A stale connection causes the
  current sample to fail and is closed before the next sample.

## Disclosure

The maintainer will acknowledge a report on a best-effort basis, investigate,
and coordinate a fix and disclosure. No response-time SLA is guaranteed. Please
allow reasonable time for a fix before publishing details.