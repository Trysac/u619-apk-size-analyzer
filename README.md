# apk-size-analyzer

An app can grow by 8 MB in one release and the store page is the first place where somebody notices. This Kotlin/JVM library and command-line tool break down APK and AAB archives by DEX, resources, native libraries, assets, signatures and other entries; they also compare two archives and check per-category budgets.

## Installation

The package is not published. Build from the repository:

```bash
git clone https://github.com/Trysac/u619-apk-size-analyzer.git
cd u619-apk-size-analyzer
./gradlew build
```

## Usage

Library:

```kotlin
import io.github.trysac.apk_size_analyzer.ApkAnalyzer
import io.github.trysac.apk_size_analyzer.Category
import java.nio.file.Paths

fun main() {
    val report = ApkAnalyzer().analyze(Paths.get("app.apk"))
    println(report.perCategory[Category.DEX]?.compressedBytes)
    println(report.methodCount)
}
```

CLI budget check:

```bash
STDLIB=$(find ~/.gradle/caches -name 'kotlin-stdlib-*.jar' | head -n 1)
java -cp build/classes/kotlin/main:build/resources/main:$STDLIB \
  io.github.trysac.apk_size_analyzer.MainKt \
  --budget budget.properties app.apk
```

`budget.properties`:

```properties
dex=10000000
resources=20000000
native=5000000
assets=2000000
signature=100000
other=500000
```

### Public API

`io.github.trysac.apk_size_analyzer.ApkAnalyzer(maxEntries: Int = 100_000)`:
- `analyze(path: Path): SizeReport` scans the archive once. It throws `ArchiveLimitException` when the archive has more than `maxEntries` entries, when total uncompressed data exceeds 1 GiB (`1_073_741_824` bytes), or when an entry reads past its declared uncompressed size; it throws `DexFormatException` for a `classes*.dex` entry shorter than 112 bytes, with a magic outside `dex\n035\0` through `dex\n041\0`, or with an ID count above `Int.MAX_VALUE`; it throws `IOException` when the archive cannot be read.
- `compare(oldPath: Path, newPath: Path): SizeComparison` compares uncompressed entry sizes from the central directories. It returns `added`, `removed` and `changed` lists, each sorted by `sizeDiff` descending. It does not enforce `maxEntries` or the uncompressed-size limits and does not parse DEX files. It throws `IOException` when either archive cannot be read.

`SizeReport` fields: `perCategory: Map<Category, CategorySize>`, `nativeByAbi: Map<String, NativeLibraryInfo>`, `dexInfo: List<DexInfo>`, `methodCount: Int`, `methodLimitUsage: Double`, `duplicates: List<DuplicateGroup>`, `totalArchiveSize: Long`, `zipOverhead: Long`.

`Category` values and budget keys: `DEX` (`dex`), `RESOURCES` (`resources`), `NATIVE` (`native`), `ASSETS` (`assets`), `SIGNATURE` (`signature`), `OTHER` (`other`). Each `CategorySize` has `rawBytes` and `compressedBytes`.

Categorization uses Android packaging paths: `classes*.dex` is DEX; `res/`, `resources.arsc`, `resources.pb` and `AndroidManifest.xml` are resources; `assets/` is assets; `lib/` is native. In an AAB the same paths count inside each top-level module folder, such as `base/res/`, `base/dex/classes.dex` and `base/manifest/AndroidManifest.xml`. A folder nested deeper, such as `assets/www/res/`, belongs to its parent; `META-INF/` files ending in `.RSA`, `.DSA`, `.EC`, `.SF` or `.MF` are signatures; everything else is other.

Native libraries are grouped by the path segment after `lib` (`lib/arm64-v8a/libfoo.so` gives `arm64-v8a`); `NativeLibraryInfo.stored` is `true` when at least one library in that ABI is stored without compression.

Each `classes*.dex` header yields `DexInfo` with `methodIds`, `fieldIds`, `typeIds` and `stringIds`. `methodCount` sums `methodIds` across DEX files; `methodLimitUsage` is the largest single DEX `methodIds` divided by `65536.0`.

`duplicates` contains groups of files (not directory entries) whose uncompressed contents have the same SHA-256 hash. `DuplicateGroup.savedBytes` is the sum of compressed sizes in the group minus the smallest compressed size.

`run(args: Array<String>, out: PrintStream, err: PrintStream): Int` is the testable CLI entry point; `main` calls it and exits with the result. The only accepted form is `--budget <budget.properties> <archive>`. Exit codes: `0` when every category's compressed size is within its budget, `1` when at least one category exceeds its budget (each is printed to `out` as `Category <name> exceeds budget: actual <bytes>, budget <bytes>`), `2` for bad arguments or a budget/archive error. Budget keys are the category display names; missing keys impose no limit; an unknown key or a value that is not a non-negative byte count is an error. Errors are printed to `err`.

Security notes: see [docs/SECURITY.md](docs/SECURITY.md).

## What was tested

The logic ran on the JVM only. Nothing ran on a device, an emulator or iOS.

## How to verify

```bash
./gradlew test
java scripts/Check.java
```

The process test starts the CLI as a separate `java` process with the test class path and asserts its exit code and output.
