# Architecture

`apk-size-analyzer` is a plain Kotlin/JVM library. It reads ZIP archives (APK/AAB) as streams, enforcing
entry count and size limits, categorizes entries, parses DEX headers, computes SHA-256 for duplicate
detection, and provides a command-line budget checker.

Key design decisions:
- Stream-based reading with explicit limits to prevent zip bombs.
- No external dependencies; uses `java.util.zip` and standard library only.
- Public API is small: `ApkAnalyzer`, `SizeReport`, `Category`, `DexInfo`, `SizeDiff`,
  `ArchiveLimitException`, `DexFormatException`, and `run`.
- Categorization follows Android packaging conventions: `classes*.dex` as DEX, `res/` and
  `resources.arsc` as resources, `assets/` as assets, `lib/` as native, `META-INF/*` signatures, rest other.
- Native libraries grouped by ABI extracted from path segments.
- DEX header parsing reads first 112 bytes and extracts method/field/type/string ID counts.
- Duplicate detection uses SHA-256 of uncompressed content, with potential savings calculated as
  sum of compressed sizes minus the smallest compressed size in each group.
- Comparison between archives is based on entry uncompressed sizes; differences sorted by absolute
  size difference descending.
