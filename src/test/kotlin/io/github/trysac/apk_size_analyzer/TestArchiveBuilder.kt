package io.github.trysac.apk_size_analyzer

import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Helper to build in-memory APK/AAB-like ZIP archives for tests. */
internal object TestArchiveBuilder {
    /**
     * Builds a ZIP archive in memory with the given [entries]. Each entry is a triple of name,
     * data and whether it is stored without compression.
     */
    fun buildArchiveBytes(entries: List<Triple<String, ByteArray, Boolean>>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zos ->
            for ((name, data, stored) in entries) {
                val entry = ZipEntry(name)
                if (stored) {
                    entry.method = ZipEntry.STORED
                    entry.size = data.size.toLong()
                    entry.compressedSize = data.size.toLong()
                    val crc = CRC32()
                    crc.update(data)
                    entry.crc = crc.value
                }
                zos.putNextEntry(entry)
                zos.write(data)
                zos.closeEntry()
            }
        }
        return output.toByteArray()
    }

    /**
     * Creates a ZIP file at [target] with the given [entries]. Each entry is a pair of name and data.
     * Entries with [stored] set to true are stored without compression.
     */
    fun buildArchive(
        target: Path,
        entries: List<Triple<String, ByteArray, Boolean>>,
    ) {
        Files.write(target, buildArchiveBytes(entries))
    }
}
