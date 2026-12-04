# JMX Property Reference

All properties are stored on the sampler element and use the prefix
`XMLTCPSampler.`. Existing JMX files and GoMeter imports that use these names
remain compatible.

| Property | Type | Default | Accepted values | Notes |
| --- | --- | --- | --- | --- |
| `XMLTCPSampler.server` | string | `127.0.0.1` | Hostname or IP | Trimmed before connecting. Variables/functions allowed. |
| `XMLTCPSampler.port` | int | `19000` | 1–65535 | Variables/functions allowed. |
| `XMLTCPSampler.request` | string | empty | XML/text | Request body only; the plugin adds the length prefix and terminator. |
| `XMLTCPSampler.connectionMode` | string | `short` | `short`, `long` | Any value other than `long` (case-insensitive) is treated as short. |
| `XMLTCPSampler.lengthMode` | string | `decimal` | `decimal`, `hex`, `none` | If empty or missing, falls back to `useLengthPrefix`. |
| `XMLTCPSampler.lengthDigits` | int | `8` | 2–12 | Ignored when `lengthMode=none`. |
| `XMLTCPSampler.lengthIncludesSelf` | boolean | `false` | `true`, `false` | Adds the prefix width to the declared length. |
| `XMLTCPSampler.terminator` | string | `CRLF` | `CRLF`, `LF`, `CR`, `NONE` | Case-insensitive; unknown values fall back to CRLF. |
| `XMLTCPSampler.requestEncoding` | string | `UTF-8` | `UTF-8`, `GBK` | `GBK` is matched case-insensitively; all other values use UTF-8. |
| `XMLTCPSampler.connectTimeout` | int | `20000` | milliseconds | Passed to `Socket.connect`. |
| `XMLTCPSampler.responseTimeout` | int | `60000` | milliseconds | Passed to `Socket.setSoTimeout`. |
| `XMLTCPSampler.saveResponse` | boolean | `false` | `true`, `false` | Sanitized response XML in JTL `responseMessage`. |
| `XMLTCPSampler.useLengthPrefix` | boolean | `true` | `true`, `false` | Legacy fallback when `lengthMode` is absent or empty. `true` means decimal. |

## Legacy behavior

Older JMX files may contain only `XMLTCPSampler.useLengthPrefix` and no
`XMLTCPSampler.lengthMode`. The sampler treats such files as follows:

| `lengthMode` | `useLengthPrefix` | Effective mode |
| --- | --- | --- |
| missing/empty | missing/true | decimal |
| missing/empty | false | none |
| `decimal` | any | decimal |
| `hex` | any | hex |
| `none` | any | none |

New test plans should set `lengthMode` explicitly. The GUI reads the legacy flag
when opening older test plans but writes the new `lengthMode` field.

## JMeter variables and functions

Sampler properties participate in JMeter's normal pre-compilation. Values such
as the following are resolved at sample time, once per iteration:

```xml
<stringProp name="XMLTCPSampler.server">${xml-tcpHost}</stringProp>
<stringProp name="XMLTCPSampler.port">${xml-tcpPort}</stringProp>
<stringProp name="XMLTCPSampler.request">&lt;request&gt;
  &lt;seqNo&gt;${__counter(FALSE,)}&lt;/seqNo&gt;
  &lt;msgId&gt;${__UUID}&lt;/msgId&gt;
  &lt;acctNo&gt;${accountNo}&lt;/acctNo&gt;
&lt;/request&gt;</stringProp>
```

This includes the port and timeout fields because JMeter converts any string
property containing a variable or function into a runtime function property
before the sampler reads it.

## Minimal JMX snippet

```xml
<com.zai.jmeter.sampler.XMLTCPSampler
    guiclass="com.zai.jmeter.sampler.XMLTCPSamplerGui"
    testclass="com.zai.jmeter.sampler.XMLTCPSampler"
    testname="XML TCP Query">
  <stringProp name="XMLTCPSampler.server">127.0.0.1</stringProp>
  <stringProp name="XMLTCPSampler.port">19000</stringProp>
  <stringProp name="XMLTCPSampler.connectionMode">short</stringProp>
  <stringProp name="XMLTCPSampler.lengthMode">decimal</stringProp>
  <intProp name="XMLTCPSampler.lengthDigits">8</intProp>
  <boolProp name="XMLTCPSampler.lengthIncludesSelf">false</boolProp>
  <stringProp name="XMLTCPSampler.terminator">CRLF</stringProp>
  <stringProp name="XMLTCPSampler.requestEncoding">UTF-8</stringProp>
  <stringProp name="XMLTCPSampler.connectTimeout">20000</stringProp>
  <stringProp name="XMLTCPSampler.responseTimeout">60000</stringProp>
  <boolProp name="XMLTCPSampler.saveResponse">true</boolProp>
  <stringProp name="XMLTCPSampler.request">&lt;request&gt;...&lt;/request&gt;</stringProp>
</com.zai.jmeter.sampler.XMLTCPSampler>
```

## Validation failures

The sample fails before opening a socket when:

- `port` is outside 1–65535.
- `server` is empty.
- `lengthDigits` is outside 2–12 while a prefix is enabled.
- The encoded length does not fit in `lengthDigits`.
- `lengthMode` is not one of the supported values.

These failures use response code `500` and do not send any bytes. They are
visible in the JMeter results tree and JTL. See
[protocol.md](protocol.md) for the byte-level rules.