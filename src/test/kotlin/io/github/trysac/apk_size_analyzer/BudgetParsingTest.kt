package io.github.trysac.apk_size_analyzer

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path

class BudgetParsingTest {
    @TempDir
    lateinit var tempDir: Path

    @Test
    fun `unknown category is an error, exit 2`() {
        assertBudgetRejected("natve=10\n", "unknown category 'natve'")
    }

    @Test
    fun `negative budget is an error, exit 2`() {
        assertBudgetRejected("resources=-1\n", "the budget of 'resources' is not a valid byte count")
    }

    @Test
    fun `budget value beyond Long range is an error, exit 2`() {
        assertBudgetRejected("resources=9223372036854775808\n", "the budget of 'resources' is not a valid byte count")
    }

    private fun assertBudgetRejected(
        content: String,
        reason: String,
    ) {
        val apk = tempDir.resolve("test.apk")
        TestArchiveBuilder.buildArchive(apk, listOf(Triple("res/a", ByteArray(100), false)))
        val budget = tempDir.resolve("budget.properties")
        Files.writeString(budget, content)
        val out = ByteArrayOutputStream()
        val err = ByteArrayOutputStream()
        val exit = run(arrayOf("--budget", budget.toString(), apk.toString()), PrintStream(out), PrintStream(err))
        assertEquals(2, exit)
        assertTrue(err.toString().contains("Failed to load budget file: $reason"))
        assertEquals("", out.toString())
    }
}
