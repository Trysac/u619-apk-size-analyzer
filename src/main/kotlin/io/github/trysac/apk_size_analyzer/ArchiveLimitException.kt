package io.github.trysac.apk_size_analyzer

/**
 * Thrown when an archive exceeds a safety limit, such as the maximum number of entries or
 * an entry expanding beyond its declared uncompressed size.
 */
public class ArchiveLimitException(
    message: String,
) : RuntimeException(message)
