# Contributing

Thank you for considering a contribution to JMeter XML TCP Sampler.

## Code of conduct

By participating, you agree to follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
Be respectful, assume good intent, and keep discussions focused on the project.

## Reporting bugs and requesting features

- Search existing issues before opening a new one.
- Use the bug report or feature request template.
- Include the JMeter version, Java version, operating system, connection mode,
  length mode, terminator, and a minimal JMX snippet when possible.
- Remove tokens, account numbers, hostnames, and other sensitive values from
  logs and test plans.
- Report security vulnerabilities privately as described in
  [SECURITY.md](SECURITY.md), not in a public issue.

## Development setup

Requirements:

- JDK 17 or 21 for the Maven build (the produced classes target Java 8).
- Maven 3.6.3 or newer.
- Apache JMeter 5.6.3 for integration checks and the GUI.

```bash
mvn -B verify
```

This compiles the plugin, runs the JUnit 5 tests, and creates
`target/jmeter-xml-tcp-sampler-0.1.0.jar` with Java 8 bytecode.

To test in JMeter, copy the jar into `$JMETER_HOME/lib/ext/` and restart
JMeter. For a quick local build against an existing JMeter installation, use
`build.ps1` or `build.sh` as described in the README.

## Compatibility rules

These are release-blocking requirements:

- Keep the package `com.zai.jmeter.sampler`.
- Keep the sampler class `com.zai.jmeter.sampler.XMLTCPSampler` and the GUI class
  `com.zai.jmeter.sampler.XMLTCPSamplerGui` unchanged. Existing JMX files and
  GoMeter imports depend on these FQCNs.
- Keep the JMX property names in `XMLTCPSampler.*` stable.
- Keep the code source-compatible with Java 8. Do not use `String.stripTrailing`,
  `List.of`, `Map.of`, `var`, `Files.readString`, records, or other Java 9+
  APIs.
- Do not bundle JMeter or RSyntaxTextArea classes in the plugin jar.

If a protocol change is unavoidable, document the compatibility impact and add
a migration note to the changelog.

## Tests and protocol changes

- Add or update tests in `src/test/java` for any change to frame encoding,
  length calculation, terminators, response parsing, or JTL sanitization.
- `TCPFrameCodec` is intentionally free of JMeter dependencies; prefer adding
  pure-Java tests there.
- Run `mvn -B verify` before opening a pull request.
- If you can, run `examples/basic.jmx` against a local XML TCP-compatible endpoint
  with JMeter 5.6.3 and confirm 0 errors.
- Do not commit `build/`, `target/`, `.class`, `.jar`, JTL files, or JMeter logs.

## Pull requests

1. Fork the repository and create a topic branch from `main`.
2. Make a focused change with tests and documentation.
3. Use a clear commit message, for example `fix: handle CRLF split across reads`.
4. Open a pull request and fill in the template.
5. Confirm that CI passes.

Keep pull requests small when possible. Refactors that are unrelated to a bug
or feature should be separate.

## Style

- Follow the existing Java style: four spaces, braces on the same line, no wildcard
  imports.
- Keep user-facing GUI text consistent with the existing Chinese labels.
- Keep documentation in English, with Chinese summaries where useful.
- Prefer standard Java APIs and avoid new runtime dependencies.
- Add a short comment only where the wire-format behavior is not obvious.

## License

By contributing, you agree that your contribution is licensed under the Apache
License, Version 2.0, and that you have the right to submit it. No separate CLA
is required.