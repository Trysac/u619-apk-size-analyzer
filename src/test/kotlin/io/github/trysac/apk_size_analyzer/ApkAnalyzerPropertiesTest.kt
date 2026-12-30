package io.github.trysac.apk_size_analyzer

import net.jqwik.api.ForAll
import net.jqwik.api.Property
import net.jqwik.api.constraints.Size
import org.junit.jupiter.api.Assertions.assertEquals
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

class ApkAnalyzerPropertiesTest {
    @Property
    fun `sum of compressed category sizes plus zip overhead equals total archive size`(
        @ForAll @Size(max = 20) entries: List<Int>,
    ) {
        val dir = Files.createTempDirectory("apk-size-prop")
        try {
            val apk = dir.resolve("prop.apk")
            val zipEntries = mutableListOf<Triple<String, ByteArray, Boolean>>()
            val templates = listOf("res/a%d", "assets/b%d", "lib/arm64-v8a/c%d.so", "META-INF/CERT%d.RSA", "other%d")
            for ((index, rawSize) in entries.withIndex()) {
                val size = Math.floorMod(rawSize, 21)
                val isDex = index == 0
                val categoryPath = if (isDex) "classes.dex" else templates[index % templates.size].format(index)
                val data = if (isDex) validDexHeader() else ByteArray(size)
                zipEntries.add(Triple(categoryPath, data, false))
            }
            TestArchiveBuilder.buildArchive(apk, zipEntries)

            val report = ApkAnalyzer().analyze(apk)
            val sumCompressed = report.perCategory.values.sumOf { it.compressedBytes }
            assertEquals(report.totalArchiveSize, sumCompressed + report.zipOverhead)
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private fun validDexHeader(): ByteArray {
        val header = ByteArray(112)
        val magic =
            byteArrayOf(
                'd'.code.toByte(),
                'e'.code.toByte(),
                'x'.code.toByte(),
                '\n'.code.toByte(),
                0x30,
                0x33,
                0x35,
                0x00,
            )
        System.arraycopy(magic, 0, header, 0, 8)
        val buffer =
            ByteBuffer
                .wrap(header)
                .order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(56)
        buffer.putInt(1)
        buffer.position(64)
        buffer.putInt(2)
        buffer.position(80)
        buffer.putInt(3)
        buffer.position(88)
        buffer.putInt(4)
        return header
    }
}
