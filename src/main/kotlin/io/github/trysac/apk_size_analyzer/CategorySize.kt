package io.github.trysac.apk_size_analyzer

/**
 * Byte counts for a single [Category].
 *
 * @property rawBytes sum of uncompressed entry sizes in the category
 * @property compressedBytes sum of compressed entry sizes in the category
 */
public data class CategorySize(
    public val rawBytes: Long,
    public val compressedBytes: Long,
)
