# Testing

## Running

```sh
./gradlew test       # JUnit 5 and jqwik tests
java scripts/Check.java
```

## Policy

Tests are JUnit 5 example tests and one jqwik property test. They build APK/AAB-like ZIP archives in memory with `ZipOutputStream` and 112-byte DEX headers. They assert returned values, thrown exceptions, CLI exit codes and CLI output. No test uses the network, wall clock or remote services. The property test checks that the sum of compressed category sizes plus `zipOverhead` equals `totalArchiveSize` for random archives.

## Tiers

There is one local test tier. No test is tagged or conditionally skipped, and no external tool or download is required.

## Layout

Tests are in `src/test/kotlin/io/github/trysac/apk_size_analyzer/`:
- `ApkAnalyzerTest.kt` covers category classification and sizes, native ABI grouping and stored flags, DEX header parsing and method counting, duplicate detection, `ArchiveLimitException` for too many entries and for an entry expanding beyond its declared size, `DexFormatException` for wrong, garbage and out-of-range magic, acceptance of DEX versions 035 through 041, non-`classes*.dex` files classified by location, and an AAB layout archive.
- `ApkAnalyzerPropertiesTest.kt` is the jqwik property test for the archive size sum rule.
- `CompareTest.kt` covers added, removed and changed entries sorted by size difference and empty differences for equal archives.
- `RunTest.kt` covers `run` exit codes 0, 1 and 2, stdout messages for exceeded categories, and stderr messages for archive errors.
- `ProcessTest.kt` starts `io.github.trysac.apk_size_analyzer.MainKt` as a separate `java` process with the test class path and asserts exit code 1, the exceeded-category message on stdout, and empty stderr.
- `TestArchiveBuilder.kt` builds the in-memory ZIP archives used by the tests, including entries stored without compression.

No separate `src/test/resources/fixtures/` directory is present.
