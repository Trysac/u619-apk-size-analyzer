package io.github.trysac.apk_size_analyzer

/**
 * Byte counts and storage method for native libraries of a single ABI.
 *
 * @property rawBytes sum of uncompressed sizes of `.so` files for this ABI
 * @property compressedBytes sum of compressed sizes of `.so` files for this ABI
 * @property stored `true` if at least one library for this ABI is stored without compression
 */
public data class NativeLibraryInfo(
    public val rawBytes: Long,
    public val compressedBytes: Long,
    public val stored: Boolean,
)
