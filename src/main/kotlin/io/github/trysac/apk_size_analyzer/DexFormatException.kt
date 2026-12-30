package io.github.trysac.apk_size_analyzer

/**
 * Thrown when a DEX file has an invalid header, for example a wrong magic number.
 */
public class DexFormatException(
    message: String,
) : RuntimeException(message)
