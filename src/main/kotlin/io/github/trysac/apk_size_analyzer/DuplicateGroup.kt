package io.github.trysac.apk_size_analyzer

/**
 * A group of files with identical SHA-256 hashes.
 *
 * @property filePaths paths of the duplicate files
 * @property savedBytes bytes that would be saved if all but one copy were removed
 */
public data class DuplicateGroup(
    public val filePaths: List<String>,
    public val savedBytes: Long,
)
