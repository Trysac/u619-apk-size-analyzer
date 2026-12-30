package io.github.trysac.apk_size_analyzer

/** Kind of change between two archives for a single entry. */
public enum class ChangeType {
    /** Entry was added in the new archive. */
    ADDED,

    /** Entry was removed from the new archive. */
    REMOVED,

    /** Entry exists in both archives but its size changed. */
    CHANGED,
}

/**
 * Difference of a single entry between two archives.
 *
 * @property path entry path inside the archive
 * @property oldSize uncompressed size in the old archive (0 for added entries)
 * @property newSize uncompressed size in the new archive (0 for removed entries)
 * @property sizeDiff absolute difference between [newSize] and [oldSize]
 * @property changeType type of change
 */
public data class SizeDiff(
    public val path: String,
    public val oldSize: Long,
    public val newSize: Long,
    public val sizeDiff: Long,
    public val changeType: ChangeType,
)

/**
 * Result of [ApkAnalyzer.compare].
 *
 * Each list is sorted by [SizeDiff.sizeDiff] in descending order.
 *
 * @property added entries present only in the new archive
 * @property removed entries present only in the old archive
 * @property changed entries present in both archives with a different size
 */
public data class SizeComparison(
    public val added: List<SizeDiff>,
    public val removed: List<SizeDiff>,
    public val changed: List<SizeDiff>,
)
