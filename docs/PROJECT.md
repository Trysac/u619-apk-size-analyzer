# Project record

## Objective

Break down the size of APK and AAB files by DEX, resources, native libraries and assets, and compare two builds with a budget.

## Scope

In scope: reading APK and AAB ZIP archives; reporting raw and compressed bytes for the `dex`, `resources`, `native`, `assets`, `signature` and `other` categories; grouping native libraries by ABI and recording whether they are stored; parsing the 112-byte header of each `classes*.dex` file for method, field, type and string ID counts; summing method IDs and computing the largest DEX method count as a fraction of 65536; detecting duplicate entries by SHA-256 and calculating potential savings; comparing two archives by uncompressed entry size; and a command-line budget check with exit codes 0, 1 and 2.

Out of scope: splitting size by class or package, decoding resources, estimating the download size of a store, and running on Android devices, emulators or other platforms. The build is a plain Kotlin/JVM library; the Android SDK, Compose and Kotlin Multiplatform plugins are not used. Registry publishing is prepared with metadata and a dry run but is not uploaded.

## Timeline

| Date | Event                                                                          |
| ---- | ------------------------------------------------------------------------------ |
| 2026 | Repository `u619-apk-size-analyzer` created from the factory utility template. |

## Effort metrics

| Metric                  | Value               |
| ----------------------- | ------------------- |
| Tokens (input / output) | 2129839 / 143445    |
| Hours (human)           | pending measurement |
| Cost (USD)              | 0.1915              |
