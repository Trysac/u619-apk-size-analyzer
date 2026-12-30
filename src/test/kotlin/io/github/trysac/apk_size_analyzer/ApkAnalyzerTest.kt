package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path

class ApkAnalyzerTest {
    @TempDir
    lateinit var tempDir: Path

    private fun createDexHeader(
        methodIds: Int,
        fieldIds: Int,
        typeIds: Int,
        stringIds: Int,
    ): ByteArray {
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
        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        buffer.position(56)
        buffer.putInt(stringIds)
        buffer.position(64)
        buffer.putInt(typeIds)
        buffer.position(80)
        buffer.putInt(fieldIds)
        buffer.position(88)
        buffer.putInt(methodIds)
        return header
    }

    @Test
    fun `analyze categorizes entries and computes sizes`() {
        val apk = tempDir.resolve("test.apk")
        val entries =
            listOf(
                Triple("classes.dex", createDexHeader(10, 20, 30, 40), false),
                Triple("res/icon.png", ByteArray(100), false),
                Triple("resources.arsc", ByteArray(200), false),
                Triple("assets/data.txt", ByteArray(50), false),
                Triple("lib/arm64-v8a/libtest.so", ByteArray(300), true),
                Triple("lib/x86/libtest.so", ByteArray(300), false),
                Triple("META-INF/CERT.RSA", ByteArray(80), false),
                Triple("random.file", ByteArray(10), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)

        val report = ApkAnalyzer().analyze(apk)

        val dex = report.perCategory[Category.DEX]!!
        assertEquals(112, dex.rawBytes)
        val resources = report.perCategory[Category.RESOURCES]!!
        assertEquals(300, resources.rawBytes)
        val native = report.perCategory[Category.NATIVE]!!
        assertEquals(600, native.rawBytes)
        val assets = report.perCategory[Category.ASSETS]!!
        assertEquals(50, assets.rawBytes)
        val signature = report.perCategory[Category.SIGNATURE]!!
        assertEquals(80, signature.rawBytes)
        val other = report.perCategory[Category.OTHER]!!
        assertEquals(10, other.rawBytes)

        val nativeByAbi = report.nativeByAbi
        assertEquals(2, nativeByAbi.size)
        val arm = nativeByAbi["arm64-v8a"]!!
        assertEquals(300, arm.rawBytes)
        assertEquals(NativeLibraryInfo(rawBytes = 300, compressedBytes = arm.compressedBytes, stored = true), arm)
        val x86 = nativeByAbi["x86"]!!
        assertEquals(300, x86.rawBytes)
        assertEquals(false, x86.stored)
    }

    @Test
    fun `analyze parses dex headers and method count`() {
        val apk = tempDir.resolve("test.apk")
        val dex1 = createDexHeader(100, 200, 300, 400)
        val dex2 = createDexHeader(200, 300, 400, 500)
        val entries =
            listOf(
                Triple("classes.dex", dex1, false),
                Triple("classes2.dex", dex2, false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)
        val report = ApkAnalyzer().analyze(apk)
        assertEquals(2, report.dexInfo.size)
        assertEquals(100, report.dexInfo[0].methodIds)
        assertEquals(200, report.dexInfo[1].methodIds)
        assertEquals(300, report.methodCount)
        assertEquals(200 / 65536.0, report.methodLimitUsage, 0.0001)
    }

    @Test
    fun `analyze reads every classes dex file into a SizeReport`() {
        val apk = tempDir.resolve("multidex.apk")
        val entries =
            listOf(
                Triple("classes.dex", createDexHeader(10, 1, 1, 1), false),
                Triple("classes2.dex", createDexHeader(20, 1, 1, 1), false),
                Triple("classes3.dex", createDexHeader(30, 1, 1, 1), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)

        // Every classes*.dex file in the archive is parsed and its methods are summed.
        val report: SizeReport = ApkAnalyzer().analyze(apk)

        assertEquals(
            listOf("classes.dex", "classes2.dex", "classes3.dex"),
            report.dexInfo.map { it.fileName },
        )
        assertEquals(60, report.methodCount)
    }

    @Test
    fun `analyze detects duplicates`() {
        val apk = tempDir.resolve("test.apk")
        val duplicateData = ByteArray(100) { 1 }
        val entries =
            listOf(
                Triple("a.bin", duplicateData, false),
                Triple("b.bin", duplicateData, false),
                Triple("c.bin", ByteArray(100) { 2 }, false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)
        val report = ApkAnalyzer().analyze(apk)
        assertEquals(1, report.duplicates.size)
        val dupGroup = report.duplicates[0]
        assertEquals(listOf("a.bin", "b.bin"), dupGroup.filePaths)
        assert(dupGroup.savedBytes > 0)
    }

    @Test
    fun `analyze saves the larger compressed copy of duplicated empty files`() {
        val apk = tempDir.resolve("empty.apk")
        val entries =
            listOf(
                Triple("a.bin", ByteArray(0), true),
                Triple("b.bin", ByteArray(0), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)
        val report = ApkAnalyzer().analyze(apk)
        assertEquals(1, report.duplicates.size)
        val dupGroup = report.duplicates[0]
        assertEquals(listOf("a.bin", "b.bin"), dupGroup.filePaths)
        // Stored copy: 0 compressed bytes. Deflated copy: 2 bytes for an empty deflate stream.
        assertEquals(2L, dupGroup.savedBytes)
    }

    @Test
    fun `analyze throws ArchiveLimitException on too many entries`() {
        val apk = tempDir.resolve("test.apk")
        val analyzer = ApkAnalyzer(maxEntries = 2)
        val entries =
            listOf(
                Triple("a", ByteArray(1), false),
                Triple("b", ByteArray(1), false),
                Triple("c", ByteArray(1), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)
        assertThrows(ArchiveLimitException::class.java) { analyzer.analyze(apk) }
    }

    @Test
    fun `analyze throws ArchiveLimitException when entry expands beyond declared size`() {
        val apk = tempDir.resolve("test.apk")
        java.util.zip.ZipOutputStream(Files.newOutputStream(apk)).use { zos ->
            val entry = java.util.zip.ZipEntry("bad.bin")
            zos.putNextEntry(entry)
            zos.write(ByteArray(10))
            zos.closeEntry()
        }
        // Patch the central directory so the entry declares fewer uncompressed bytes than it expands to.
        val bytes = Files.readAllBytes(apk)
        val cenSignature = byteArrayOf(0x50, 0x4b, 0x01, 0x02)
        var patched = false
        for (index in 0..bytes.size - cenSignature.size) {
            val isSignature = cenSignature.indices.all { bytes[index + it] == cenSignature[it] }
            if (isSignature) {
                // Uncompressed size is stored at offset 24 of the central directory header.
                bytes[index + 24] = 5
                bytes[index + 25] = 0
                bytes[index + 26] = 0
                bytes[index + 27] = 0
                patched = true
            }
        }
        assertTrue(patched)
        Files.write(apk, bytes)
        assertThrows(ArchiveLimitException::class.java) { ApkAnalyzer().analyze(apk) }
    }

    @Test
    fun `analyze throws DexFormatException on wrong magic`() {
        val apk = tempDir.resolve("test.apk")
        val badDex = ByteArray(112) // all zeros
        val entries = listOf(Triple("classes.dex", badDex, false))
        TestArchiveBuilder.buildArchive(apk, entries)
        assertThrows(DexFormatException::class.java) { ApkAnalyzer().analyze(apk) }
    }

    @Test
    fun `analyze accepts modern dex versions`() {
        for (version in listOf("035", "037", "038", "039", "040", "041")) {
            val apk = tempDir.resolve("dex-$version.apk")
            val header = createDexHeader(10, 20, 30, 40)
            val magic = "dex\n$version\u0000".toByteArray(Charsets.US_ASCII)
            System.arraycopy(magic, 0, header, 0, magic.size)
            TestArchiveBuilder.buildArchive(apk, listOf(Triple("classes.dex", header, false)))
            val report = ApkAnalyzer().analyze(apk)
            assertEquals(1, report.dexInfo.size)
            assertEquals(10, report.dexInfo[0].methodIds)
        }
    }

    @Test
    fun `analyze rejects garbage and out-of-range magic`() {
        val garbageDex = ByteArray(112) { 'x'.code.toByte() }
        val garbageApk = tempDir.resolve("garbage.apk")
        TestArchiveBuilder.buildArchive(garbageApk, listOf(Triple("classes.dex", garbageDex, false)))
        assertThrows(DexFormatException::class.java) { ApkAnalyzer().analyze(garbageApk) }

        val outOfRange = createDexHeader(10, 20, 30, 40)
        val badMagic = "dex\n999\u0000".toByteArray(Charsets.US_ASCII)
        System.arraycopy(badMagic, 0, outOfRange, 0, badMagic.size)
        val outOfRangeApk = tempDir.resolve("out-of-range.apk")
        TestArchiveBuilder.buildArchive(outOfRangeApk, listOf(Triple("classes.dex", outOfRange, false)))
        assertThrows(DexFormatException::class.java) { ApkAnalyzer().analyze(outOfRangeApk) }
    }

    @Test
    fun `non classes dex files are classified by their location`() {
        val apk = tempDir.resolve("other-dex.apk")
        val entries =
            listOf(
                Triple("assets/other.dex", ByteArray(64) { 7 }, false),
                Triple("res/raw/secondary.dex", ByteArray(32) { 8 }, false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)

        val report = ApkAnalyzer().analyze(apk)

        assertEquals(64, report.perCategory[Category.ASSETS]!!.rawBytes)
        assertEquals(32, report.perCategory[Category.RESOURCES]!!.rawBytes)
        assertNull(report.perCategory[Category.DEX])
        assertTrue(report.dexInfo.isEmpty())
        assertEquals(0, report.methodCount)
    }

    @Test
    fun `analyze handles an AAB layout archive`() {
        val aab = tempDir.resolve("base.aab")
        val entries =
            listOf(
                Triple("base/dex/classes.dex", createDexHeader(100, 1, 2, 3), false),
                Triple("base/dex/classes2.dex", createDexHeader(200, 1, 2, 3), false),
                Triple("base/res/layout/main.xml", ByteArray(100), false),
                Triple("base/manifest/AndroidManifest.xml", ByteArray(40), false),
                Triple("base/lib/arm64-v8a/libfoo.so", ByteArray(300), true),
                Triple("base/lib/x86/libfoo.so", ByteArray(300), false),
                Triple("base/assets/data.bin", ByteArray(50), false),
            )
        TestArchiveBuilder.buildArchive(aab, entries)

        val report = ApkAnalyzer().analyze(aab)

        assertEquals(224, report.perCategory[Category.DEX]!!.rawBytes)
        assertEquals(140, report.perCategory[Category.RESOURCES]!!.rawBytes)
        assertEquals(600, report.perCategory[Category.NATIVE]!!.rawBytes)
        assertEquals(50, report.perCategory[Category.ASSETS]!!.rawBytes)
        assertEquals(listOf("base/dex/classes.dex", "base/dex/classes2.dex"), report.dexInfo.map { it.fileName })
        assertEquals(300, report.methodCount)
        assertEquals(200 / 65536.0, report.methodLimitUsage, 0.0001)
        assertEquals(2, report.nativeByAbi.size)
        assertTrue(report.nativeByAbi["arm64-v8a"]!!.stored)
        assertEquals(false, report.nativeByAbi["x86"]!!.stored)
    }

    @Test
    fun `directory entries are not duplicates`() {
        val apk = tempDir.resolve("directories.apk")
        TestArchiveBuilder.buildArchive(
            apk,
            listOf(
                Triple("res/", ByteArray(0), false),
                Triple("assets/", ByteArray(0), false),
            ),
        )

        assertEquals(emptyList<DuplicateGroup>(), ApkAnalyzer().analyze(apk).duplicates)
    }

    @Test
    fun `DEX count above the signed range is rejected`() {
        val apk = tempDir.resolve("counts.apk")
        TestArchiveBuilder.buildArchive(apk, listOf(Triple("classes.dex", createDexHeader(-1, 1, 2, 3), false)))

        assertThrows(DexFormatException::class.java) { ApkAnalyzer().analyze(apk) }
    }

    @Test
    fun `total method count above the Int range is rejected`() {
        val apk = tempDir.resolve("total.apk")
        TestArchiveBuilder.buildArchive(
            apk,
            listOf(
                Triple("classes.dex", createDexHeader(Int.MAX_VALUE, 1, 2, 3), false),
                Triple("classes2.dex", createDexHeader(1, 1, 2, 3), false),
            ),
        )

        assertThrows(DexFormatException::class.java) { ApkAnalyzer().analyze(apk) }
    }
}
