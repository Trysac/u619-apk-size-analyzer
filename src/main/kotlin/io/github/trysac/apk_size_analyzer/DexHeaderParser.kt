package io.github.trysac.apk_size_analyzer

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Size in bytes of the DEX header read from each `classes*.dex` entry. */
internal const val DEX_HEADER_SIZE: Int = 112

/** ID counts read from a DEX header. */
internal data class DexInfoCounts(
    val methodIds: Int,
    val fieldIds: Int,
    val typeIds: Int,
    val stringIds: Int,
)

/** Parses the fixed header of a DEX file. */
internal object DexHeaderParser {
    private const val STRING_ID_COUNT_OFFSET: Int = 56
    private const val TYPE_ID_COUNT_OFFSET: Int = 64
    private const val FIELD_ID_COUNT_OFFSET: Int = 80
    private const val METHOD_ID_COUNT_OFFSET: Int = 88
    private const val MAGIC_LENGTH: Int = 8
    private val MAGIC_PREFIX: ByteArray =
        byteArrayOf('d'.code.toByte(), 'e'.code.toByte(), 'x'.code.toByte(), '\n'.code.toByte())
    private const val VERSION_OFFSET: Int = 4
    private const val VERSION_LENGTH: Int = 3
    private const val VERSION_TERMINATOR_OFFSET: Int = 7
    private const val MIN_DEX_VERSION: Int = 35
    private const val MAX_DEX_VERSION: Int = 41

    /**
     * Parses the first [DEX_HEADER_SIZE] bytes of a DEX file and returns its ID counts.
     *
     * Accepts any supported DEX magic such as `dex\n035\0` through `dex\n041\0`.
     *
     * @throws DexFormatException if the magic number is not a valid DEX magic or a count is out of range
     */
    fun parse(header: ByteArray): DexInfoCounts {
        validateMagic(header)
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(STRING_ID_COUNT_OFFSET)
        val stringIds = buffer.int
        buffer.position(TYPE_ID_COUNT_OFFSET)
        val typeIds = buffer.int
        buffer.position(FIELD_ID_COUNT_OFFSET)
        val fieldIds = buffer.int
        buffer.position(METHOD_ID_COUNT_OFFSET)
        val methodIds = buffer.int
        if (minOf(methodIds, fieldIds, minOf(typeIds, stringIds)) < 0) {
            throw DexFormatException("DEX header has an ID count above ${Int.MAX_VALUE}")
        }
        return DexInfoCounts(methodIds, fieldIds, typeIds, stringIds)
    }

    /** Accepts the magic shape `dex\n` + three ASCII version digits + NUL, within the supported range. */
    private fun validateMagic(header: ByteArray) {
        val hasPrefix =
            header.size >= MAGIC_LENGTH && MAGIC_PREFIX.indices.all { header[it] == MAGIC_PREFIX[it] }
        val version =
            if (hasPrefix && header[VERSION_TERMINATOR_OFFSET] == 0.toByte()) {
                String(header, VERSION_OFFSET, VERSION_LENGTH, Charsets.US_ASCII)
                    .toIntOrNull()
                    ?.takeIf { it in MIN_DEX_VERSION..MAX_DEX_VERSION }
            } else {
                null
            }
        if (version == null) {
            val shown = header.copyOfRange(0, minOf(header.size, MAGIC_LENGTH))
            throw DexFormatException("Invalid DEX magic: ${shown.toHex()}")
        }
    }

    /** Renders a byte array as lowercase hexadecimal. */
    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
