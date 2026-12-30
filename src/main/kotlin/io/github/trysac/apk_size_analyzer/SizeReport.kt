package io.github.trysac.apk_size_analyzer

/**
 * Result of [ApkAnalyzer.analyze].
 *
 * @property perCategory byte counts per [Category]
 * @property nativeByAbi byte counts for native libraries grouped by ABI
 * @property dexInfo parsed DEX headers for each DEX file
 * @property methodCount total number of method IDs across all DEX files
 * @property methodLimitUsage largest DEX method count divided by 65536
 * @property duplicates duplicate file groups and potential savings
 * @property totalArchiveSize size of the archive file in bytes
 * @property zipOverhead bytes not accounted for by compressed entry data, such as central directory overhead
 */
public data class SizeReport(
    public val perCategory: Map<Category, CategorySize>,
    public val nativeByAbi: Map<String, NativeLibraryInfo>,
    public val dexInfo: List<DexInfo>,
    public val methodCount: Int,
    public val methodLimitUsage: Double,
    public val duplicates: List<DuplicateGroup>,
    public val totalArchiveSize: Long,
    public val zipOverhead: Long,
)
