package io.github.trysac.apk_size_analyzer

import java.io.FileInputStream
import java.io.IOException
import java.io.PrintStream
import java.nio.file.InvalidPathException
import java.nio.file.Paths
import java.util.Properties

private const val BUDGET_FLAG = "--budget"
private const val EXPECTED_ARG_COUNT = 3
private const val EXIT_OK = 0
private const val EXIT_BUDGET_EXCEEDED = 1
private const val EXIT_ERROR = 2

/**
 * Entry point for the command-line interface.
 *
 * Usage: `--budget <budget.properties> <archive>`
 */
public fun main(args: Array<String>) {
    val exitCode = run(args, System.out, System.err)
    kotlin.system.exitProcess(exitCode)
}

/**
 * Runs the budget check and returns the process exit code.
 *
 * @param args command-line arguments, must contain `--budget <budget.properties> <archive>`
 * @param out standard output stream for informational messages and exceeded categories
 * @param err standard error stream for error messages
 * @return 0 if all categories fit within budget, 1 if any exceed, 2 on error
 */
public fun run(
    args: Array<String>,
    out: PrintStream,
    err: PrintStream,
): Int {
    if (args.size != EXPECTED_ARG_COUNT || args[0] != BUDGET_FLAG) {
        err.println("Usage: --budget <budget.properties> <archive>")
        return EXIT_ERROR
    }
    val budget = loadBudgetOrNull(args[1], err)
    val report = analyzeOrNull(args[2], err)
    return if (budget == null || report == null) EXIT_ERROR else reportBudget(report, budget, out)
}

/** Loads a budget file, printing a message to [err] and returning `null` when it cannot be read. */
private fun loadBudgetOrNull(
    path: String,
    err: PrintStream,
): Map<Category, Long>? =
    try {
        loadBudget(path)
    } catch (e: IOException) {
        err.println("Failed to load budget file: ${e.message}")
        null
    } catch (e: IllegalArgumentException) {
        err.println("Failed to load budget file: ${e.message}")
        null
    }

/** Analyzes the archive at [path], printing a message to [err] and returning `null` on failure. */
private fun analyzeOrNull(
    path: String,
    err: PrintStream,
): SizeReport? =
    try {
        ApkAnalyzer().analyze(Paths.get(path))
    } catch (e: IOException) {
        err.println("Failed to analyze archive: ${e.message}")
        null
    } catch (e: InvalidPathException) {
        err.println("Failed to analyze archive: ${e.message}")
        null
    } catch (e: ArchiveLimitException) {
        err.println("Failed to analyze archive: ${e.message}")
        null
    } catch (e: DexFormatException) {
        err.println("Failed to analyze archive: ${e.message}")
        null
    }

/** Prints each category that exceeds its budget and returns the matching exit code. */
private fun reportBudget(
    report: SizeReport,
    budget: Map<Category, Long>,
    out: PrintStream,
): Int {
    var exceeded = false
    for (category in Category.entries) {
        val categorySize = report.perCategory[category]?.compressedBytes ?: 0L
        val categoryBudget = budget[category] ?: Long.MAX_VALUE
        if (categorySize > categoryBudget) {
            out.println(
                "Category ${category.displayName} exceeds budget: " +
                    "actual $categorySize, budget $categoryBudget",
            )
            exceeded = true
        }
    }
    return if (exceeded) EXIT_BUDGET_EXCEEDED else EXIT_OK
}

/**
 * Loads a budget properties file mapping category names to maximum compressed bytes.
 *
 * An unknown key or an invalid value is an error, so a typo cannot disable a limit silently.
 */
private fun loadBudget(path: String): Map<Category, Long> {
    val props = Properties()
    FileInputStream(path).use { props.load(it) }
    return props.stringPropertyNames().associate { key ->
        val category =
            requireNotNull(Category.entries.find { it.displayName == key }) { "unknown category '$key'" }
        val limit =
            requireNotNull(
                props
                    .getProperty(key)
                    .trim()
                    .toLongOrNull()
                    ?.takeIf { it >= 0 },
            ) {
                "the budget of '$key' is not a valid byte count"
            }
        category to limit
    }
}
