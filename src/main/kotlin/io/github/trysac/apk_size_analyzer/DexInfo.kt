package io.github.trysac.apk_size_analyzer

/**
 * Header information of a single DEX file.
 *
 * @property fileName name of the DEX file inside the archive
 * @property methodIds number of method IDs
 * @property fieldIds number of field IDs
 * @property typeIds number of type IDs
 * @property stringIds number of string IDs
 */
public data class DexInfo(
    public val fileName: String,
    public val methodIds: Int,
    public val fieldIds: Int,
    public val typeIds: Int,
    public val stringIds: Int,
)
