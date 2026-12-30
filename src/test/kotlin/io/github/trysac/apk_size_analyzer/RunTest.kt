package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

class RunTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `exit codes follow the budget`() {
        val apk = tempDir.resolve("test.apk")
        val entries =
            listOf(
                Triple("classes.dex", ByteArray(112).also { it.fillWithDexHeader() }, false),
                Triple("res/a", ByteArray(100), false),
            )
        TestArchiveBuilder.buildArchive(apk, entries)

        // budget with all categories large
        val budgetOk = tempDir.resolve("budget_ok.properties")
        Files.writeString(
            budgetOk,
            "dex=100000\nresources=100000\nnative=100000\nassets=100000\nsignature=100000\nother=100000\n",
        )
        val outOk = ByteArrayOutputStream()
        val errOk = ByteArrayOutputStream()
        val exitOk =
            run(arrayOf("--budget", budgetOk.toString(), apk.toString()), PrintStream(outOk), PrintStream(errOk))
        assertEquals(0, exitOk)
        assertEquals("", outOk.toString())
        assertEquals("", errOk.toString())

        // budget with small dex
        val budgetFail = tempDir.resolve("budget_fail.properties")
        Files.writeString(
            budgetFail,
            "dex=10\nresources=100000\nnative=100000\nassets=100000\nsignature=100000\nother=100000\n",
        )
        val outFail = ByteArrayOutputStream()
        val errFail = ByteArrayOutputStream()
        val exitFail =
            run(arrayOf("--budget", budgetFail.toString(), apk.toString()), PrintStream(outFail), PrintStream(errFail))
        assertEquals(1, exitFail)
        val output = outFail.toString()
        assert(output.contains("Category dex exceeds budget"))
        assertEquals("", errFail.toString())

        // unreadable archive
        val outErr = ByteArrayOutputStream()
        val errErr = ByteArrayOutputStream()
        val exitErr =
            run(
                arrayOf("--budget", budgetOk.toString(), tempDir.resolve("nonexistent.apk").toString()),
                PrintStream(outErr),
                PrintStream(errErr),
            )
        assertEquals(2, exitErr)
        assert(errErr.toString().contains("Failed to analyze archive"))
        assertEquals("", outErr.toString())
    }
}

private fun ByteArray.fillWithDexHeader() {
    val magic =
        byteArrayOf('d'.code.toByte(), 'e'.code.toByte(), 'x'.code.toByte(), '\n'.code.toByte(), 0x30, 0x33, 0x35, 0x00)
    System.arraycopy(magic, 0, this, 0, 8)
    val buffer =
        java.nio.ByteBuffer
            .wrap(this)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN)
    buffer.position(56)
    buffer.putInt(1)
    buffer.position(64)
    buffer.putInt(2)
    buffer.position(80)
    buffer.putInt(3)
    buffer.position(88)
    buffer.putInt(4)
}
