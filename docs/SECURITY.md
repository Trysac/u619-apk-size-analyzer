# Security notes

## Threat model

Defended:
- Archive entry count: `ApkAnalyzer` stops with `ArchiveLimitException` when an archive has more than `maxEntries` entries; the default is `DEFAULT_MAX_ENTRIES = 100_000`.
- Uncompressed data: streaming reads stop with `ArchiveLimitException` when total uncompressed bytes exceed 1 GiB (`1_073_741_824` bytes) or when an entry emits more bytes than its declared uncompressed size (when that size is non-negative).
- DEX headers: `classes*.dex` entries shorter than 112 bytes or with a magic outside `dex\n035\0` through `dex\n041\0` are rejected with `DexFormatException`.
- Memory use: entries are streamed through an 8 KiB buffer for SHA-256 rather than fully materialized; only the first 112 bytes of a DEX entry are retained for parsing.
- Dependencies: the library uses only the Kotlin standard library and `java.util.zip`/`java.security` at runtime; there is no network code in the source.

Not defended:
- `compare` reads ZIP entry sizes through `ZipFile` and does not apply `maxEntries`, the 1 GiB total uncompressed limit, or the per-entry expansion check; it also does not parse DEX headers.
- The analyzer does not verify archive authenticity, signatures, or that a ZIP is well-formed beyond what `java.util.zip` checks; malformed archives surface as `IOException`.
- DEX parsing reads only the fixed 112-byte header. It does not validate the rest of a DEX file, resource contents, assets, or native libraries.
- The CLI reads the paths given on the command line with the permissions of the process; it does not sandbox filesystem access or limit budget file size.
- No secret storage or remote service is involved. The tool does not encrypt data and does not protect against an attacker who can already read or modify the archive or budget file.

## Publishing

Releases are git tags. Registry publishing is prepared with metadata and a dry run but is not uploaded. Signing keys or namespace credentials are not stored in the repository.
