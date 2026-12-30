package io.github.trysac.apk_size_analyzer

import java.io.IOException
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Analyzes APK and AAB archives for size, DEX information, duplicates, and differences.
 */
public class ApkAnalyzer(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) {
    /** Defaults and limits used by [ApkAnalyzer]. */
    public companion object {
        /** Default maximum number of entries allowed in an archive. */
        public const val DEFAULT_MAX_ENTRIES: Int = 100_000
    }

    /**
     * Analyzes the archive at [path] and returns a [SizeReport].
     *
     * @throws ArchiveLimitException if the archive exceeds [maxEntries] or an entry expands
     * beyond its declared size
     * @throws DexFormatException if a DEX file has an invalid header
     * @throws IOException if the archive cannot be read
     */
    public fun analyze(path: Path): SizeReport = ArchiveScanner(maxEntries).scan(path)

    /**
     * Compares two archives and returns differences sorted by size difference.
     *
     * @param oldPath path to the old archive
     * @param newPath path to the new archive
     * @return a [SizeComparison] with added, removed, and changed entries
     * @throws IOException if either archive cannot be read
     */
    public fun compare(
        oldPath: Path,
        newPath: Path,
    ): SizeComparison {
        val oldEntries = getEntrySizes(oldPath)
        val newEntries = getEntrySizes(newPath)

        val added = mutableListOf<SizeDiff>()
        val removed = mutableListOf<SizeDiff>()
        val changed = mutableListOf<SizeDiff>()

        for ((name, newSize) in newEntries) {
            val oldSize = oldEntries[name]
            if (oldSize == null) {
                added.add(SizeDiff(name, 0, newSize, newSize, ChangeType.ADDED))
            } else if (oldSize != newSize) {
                changed.add(SizeDiff(name, oldSize, newSize, Math.abs(newSize - oldSize), ChangeType.CHANGED))
            }
        }
        for ((name, oldSize) in oldEntries) {
            if (!newEntries.containsKey(name)) {
                removed.add(SizeDiff(name, oldSize, 0, oldSize, ChangeType.REMOVED))
            }
        }

        val sortByDiff = compareByDescending<SizeDiff> { it.sizeDiff }
        return SizeComparison(
            added = added.sortedWith(sortByDiff),
            removed = removed.sortedWith(sortByDiff),
            changed = changed.sortedWith(sortByDiff),
        )
    }

    /** Returns a map from entry name to uncompressed size for the archive at [path]. */
    private fun getEntrySizes(path: Path): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        ZipFile(path.toFile()).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                result[entry.name] = entry.size
            }
        }
        return result
    }
}
