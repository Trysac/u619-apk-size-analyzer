package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class CompareTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `differences are sorted by size`() {
        val oldApk = tempDir.resolve("old.apk")
        val newApk = tempDir.resolve("new.apk")

        // Entries are written so added, removed and changed are encountered in ascending diff order.
        val oldEntries =
            listOf(
                Triple("a.txt", ByteArray(100), false), // changed to 150 -> diff 50
                Triple("b.txt", ByteArray(200), false), // changed to 320 -> diff 120
                Triple("e.txt", ByteArray(50), false), // removed diff 50
                Triple("c.txt", ByteArray(300), false), // removed diff 300
            )
        val newEntries =
            listOf(
                Triple("a.txt", ByteArray(150), false),
                Triple("b.txt", ByteArray(320), false),
                Triple("d2.txt", ByteArray(100), false), // added diff 100
                Triple("d1.txt", ByteArray(400), false), // added diff 400
            )
        TestArchiveBuilder.buildArchive(oldApk, oldEntries)
        TestArchiveBuilder.buildArchive(newApk, newEntries)

        val comparison = ApkAnalyzer().compare(oldApk, newApk)

        assertEquals(listOf("d1.txt", "d2.txt"), comparison.added.map { it.path })
        assertEquals(listOf(400L, 100L), comparison.added.map { it.sizeDiff })

        assertEquals(listOf("c.txt", "e.txt"), comparison.removed.map { it.path })
        assertEquals(listOf(300L, 50L), comparison.removed.map { it.sizeDiff })

        assertEquals(listOf("b.txt", "a.txt"), comparison.changed.map { it.path })
        assertEquals(listOf(120L, 50L), comparison.changed.map { it.sizeDiff })

        for (list in listOf(comparison.added, comparison.removed, comparison.changed)) {
            val diffs = list.map { it.sizeDiff }
            assertTrue(diffs == diffs.sortedDescending())
        }
    }

    @Test
    fun `equal archives give empty differences`() {
        val oldApk = tempDir.resolve("old.apk")
        val newApk = tempDir.resolve("new.apk")
        val entries =
            listOf(
                Triple("a.txt", ByteArray(100), false),
                Triple("b.txt", ByteArray(200), true),
                Triple("res/c.xml", ByteArray(50), false),
            )
        TestArchiveBuilder.buildArchive(oldApk, entries)
        TestArchiveBuilder.buildArchive(newApk, entries)

        val comparison = ApkAnalyzer().compare(oldApk, newApk)

        assertEquals(emptyList<SizeDiff>(), comparison.added)
        assertEquals(emptyList<SizeDiff>(), comparison.removed)
        assertEquals(emptyList<SizeDiff>(), comparison.changed)
    }
}
