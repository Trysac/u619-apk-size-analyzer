package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

class ProcessTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `run as separate process returns correct exit code and output`() {
        val apk = tempDir.resolve("test.apk")
        val entries =
            listOf(
                Triple("classes.dex", createValidDexHeader(), false),
                Triple("res/a", ByteArray(100), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)

        val budgetFile = tempDir.resolve("budget.properties")
        Files.writeString(
            budgetFile,
            "dex=10\nresources=100000\nnative=100000\nassets=100000\nsignature=100000\nother=100000\n",
        )

        val classpath = System.getProperty("java.class.path")
        val mainClass = "io.github.trysac.apk_size_analyzer.MainKt"
        val process =
            ProcessBuilder(
                "java",
                "-cp",
                classpath,
                mainClass,
                "--budget",
                budgetFile.toString(),
                apk.toString(),
            ).redirectErrorStream(false).start()
        val output = process.inputStream.bufferedReader().readText()
        val error = process.errorStream.bufferedReader().readText()
        val exitCode = process.waitFor()
        assertEquals(1, exitCode)
        assertTrue(output.contains("Category dex exceeds budget"))
        assertEquals("", error)
    }

    private fun createValidDexHeader(): ByteArray {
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
            java.nio.ByteBuffer
                .wrap(header)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN)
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
