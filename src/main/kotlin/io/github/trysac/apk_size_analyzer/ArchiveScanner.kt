package io.github.trysac.apk_size_analyzer

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

private const val BUFFER_SIZE: Int = 8192
private const val MAX_TOTAL_UNCOMPRESSED_BYTES: Long = 1_073_741_824L
private const val METHOD_ID_LIMIT: Double = 65536.0

/**
 * Streams through an archive once, enforcing size limits and collecting the data for a [SizeReport].
 *
 * @param maxEntries maximum number of entries allowed in the archive
 */
internal class ArchiveScanner(
    private val maxEntries: Int,
) {
    /**
     * Scans the archive at [path].
     *
     * @throws ArchiveLimitException if the archive exceeds [maxEntries] or an entry expands
     * beyond its declared size
     * @throws DexFormatException if a DEX file has an invalid header
     * @throws IOException if the archive cannot be read
     */
    fun scan(path: Path): SizeReport {
        val state = AnalysisState()
        ZipFile(path.toFile()).use { zip ->
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                if (state.entryCount >= maxEntries) {
                    throw ArchiveLimitException("Archive contains more than $maxEntries entries")
                }
                readEntry(zip, entries.nextElement(), state)
            }
        }
        return buildReport(path, state)
    }

    /** Reads a single entry and records its sizes, hash and metadata in [state]. */
    private fun readEntry(
        zip: ZipFile,
        entry: ZipEntry,
        state: AnalysisState,
    ) {
        state.entryCount++
        val name = entry.name
        val category = EntryCategorizer.categorize(name)
        val content = readContent(zip, entry, category == Category.DEX, state)
        val compressedSize = entry.compressedSize
        state.totalCompressedSize += compressedSize

        val current = state.categorySizes.getOrPut(category) { CategorySize(0, 0) }
        state.categorySizes[category] =
            CategorySize(current.rawBytes + content.uncompressedSize, current.compressedBytes + compressedSize)

        if (category == Category.NATIVE) {
            recordNativeLibrary(entry, content, compressedSize, state)
        }
        if (category == Category.DEX) {
            recordDex(entry, content, state)
        }
        if (!entry.isDirectory) {
            state.entriesByHash
                .getOrPut(content.hash) { mutableListOf() }
                .add(ZipEntryInfo(name, compressedSize))
        }
    }

    /** Streams an entry through a digest, enforcing the archive limits, and returns its content summary. */
    private fun readContent(
        zip: ZipFile,
        entry: ZipEntry,
        collectDexHeader: Boolean,
        state: AnalysisState,
    ): EntryContent {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        val dexHeader = if (collectDexHeader) ByteArray(DEX_HEADER_SIZE) else null
        var bytesRead = 0L
        var headerBytesRead = 0
        zip.getInputStream(entry).use { input ->
            while (true) {
                val count = input.read(buffer)
                if (count == -1) break
                bytesRead += count
                state.totalUncompressedSize += count
                checkLimits(entry, bytesRead, state.totalUncompressedSize)
                digest.update(buffer, 0, count)
                if (dexHeader != null && headerBytesRead < dexHeader.size) {
                    val toCopy = minOf(count, dexHeader.size - headerBytesRead)
                    System.arraycopy(buffer, 0, dexHeader, headerBytesRead, toCopy)
                    headerBytesRead += toCopy
                }
            }
        }
        val hash = digest.digest().joinToString("") { "%02x".format(it) }
        return EntryContent(bytesRead, hash, dexHeader)
    }

    /** Throws [ArchiveLimitException] when an entry or the archive expands too far. */
    private fun checkLimits(
        entry: ZipEntry,
        bytesRead: Long,
        totalUncompressed: Long,
    ) {
        if (entry.size >= 0 && bytesRead > entry.size) {
            throw ArchiveLimitException("Entry ${entry.name} expands beyond declared uncompressed size")
        }
        if (totalUncompressed > MAX_TOTAL_UNCOMPRESSED_BYTES) {
            throw ArchiveLimitException("Total uncompressed size exceeds 1 GiB limit")
        }
    }

    /** Records a native library entry under its ABI. */
    private fun recordNativeLibrary(
        entry: ZipEntry,
        content: EntryContent,
        compressedSize: Long,
        state: AnalysisState,
    ) {
        val abi = EntryCategorizer.abi(entry.name) ?: return
        val current = state.nativeByAbi[abi] ?: NativeLibraryInfo(0, 0, false)
        state.nativeByAbi[abi] =
            NativeLibraryInfo(
                current.rawBytes + content.uncompressedSize,
                current.compressedBytes + compressedSize,
                current.stored || entry.method == ZipEntry.STORED,
            )
    }

    /** Parses the header of a DEX entry and records it in [state]. */
    private fun recordDex(
        entry: ZipEntry,
        content: EntryContent,
        state: AnalysisState,
    ) {
        if (content.uncompressedSize < DEX_HEADER_SIZE) {
            throw DexFormatException("DEX file ${entry.name} is too short (${content.uncompressedSize} bytes)")
        }
        val header = content.dexHeader ?: throw DexFormatException("DEX file ${entry.name} has no header")
        val counts = DexHeaderParser.parse(header)
        state.dexInfos.add(
            DexInfo(
                fileName = entry.name,
                methodIds = counts.methodIds,
                fieldIds = counts.fieldIds,
                typeIds = counts.typeIds,
                stringIds = counts.stringIds,
            ),
        )
    }

    /** Builds the final report from the recorded [state]. */
    private fun buildReport(
        path: Path,
        state: AnalysisState,
    ): SizeReport {
        val totalArchiveSize = Files.size(path)
        val zipOverhead = totalArchiveSize - state.totalCompressedSize
        val dexInfos = state.dexInfos
        val methodCount = dexInfos.sumOf { it.methodIds.toLong() }
        if (methodCount > Int.MAX_VALUE) {
            throw DexFormatException("the DEX files declare more than ${Int.MAX_VALUE} method IDs in total")
        }
        val maxMethodIds = dexInfos.maxOfOrNull { it.methodIds } ?: 0
        val methodLimitUsage = maxMethodIds / METHOD_ID_LIMIT
        return SizeReport(
            perCategory = state.categorySizes,
            nativeByAbi = state.nativeByAbi,
            dexInfo = dexInfos,
            methodCount = methodCount.toInt(),
            methodLimitUsage = methodLimitUsage,
            duplicates = findDuplicates(state.entriesByHash),
            totalArchiveSize = totalArchiveSize,
            zipOverhead = zipOverhead,
        )
    }

    /** Groups entries that share a SHA-256 hash and computes the savings of deduplicating them. */
    private fun findDuplicates(entriesByHash: Map<String, List<ZipEntryInfo>>): List<DuplicateGroup> {
        val duplicates = mutableListOf<DuplicateGroup>()
        for (entries in entriesByHash.values) {
            if (entries.size > 1) {
                val minCompressed = entries.minOf { it.compressedSize }
                val savedBytes = entries.sumOf { it.compressedSize } - minCompressed
                duplicates.add(DuplicateGroup(entries.map { it.name }, savedBytes))
            }
        }
        return duplicates
    }

    /** Mutable state collected while streaming through an archive. */
    private class AnalysisState {
        var entryCount: Int = 0
        var totalCompressedSize: Long = 0
        var totalUncompressedSize: Long = 0
        val categorySizes: MutableMap<Category, CategorySize> = mutableMapOf()
        val nativeByAbi: MutableMap<String, NativeLibraryInfo> = mutableMapOf()
        val dexInfos: MutableList<DexInfo> = mutableListOf()
        val entriesByHash: MutableMap<String, MutableList<ZipEntryInfo>> = mutableMapOf()
    }

    /** Summary of the streamed content of a single entry. */
    private data class EntryContent(
        val uncompressedSize: Long,
        val hash: String,
        val dexHeader: ByteArray?,
    )

    /** Internal record for duplicate detection. */
    private data class ZipEntryInfo(
        val name: String,
        val compressedSize: Long,
    )
}
