package dev.todomd.core

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parse budgets from PLAN.md §9/R2.10: a typical 100-task document must parse in under 5 ms
 * and a ~1 MB pathological document in under 100 ms (best of several runs after warm-up).
 */
class ParseBenchmarkTest {
    private fun typicalDocument(tasks: Int): String = buildString {
        append("# Benchmark\n\n")
        var section = 0
        for (i in 0 until tasks) {
            if (i % 25 == 0) {
                append("## Section ")
                append(section++)
                append("\n")
            }
            val state = if (i % 3 == 0) "x" else " "
            append("- [")
            append(state)
            append("] task number ")
            append(i)
            append(" with **bold** and a [link](https://example.com/")
            append(i)
            append(")\n")
            if (i % 5 == 0) {
                append("  continuation line for task ")
                append(i)
                append("\n")
            }
            if (i % 10 == 0) {
                append("  - [/] nested item ")
                append(i)
                append("\n")
            }
        }
    }

    private fun pathologicalDocument(targetChars: Int): String {
        val sb = StringBuilder(targetChars + 2048)
        var section = 0
        while (sb.length < targetChars) {
            sb.append("# Section ").append(section++).append("\n")
            for (i in 0 until 40) {
                sb.append("- [ ] task ").append(i)
                    .append(" with **bold** text and a [link](https://example.com/").append(i).append(")\n")
                if (i % 4 == 0) {
                    sb.append("  continuation line for task ").append(i).append("\n")
                }
                if (i % 10 == 0) {
                    sb.append("  - [x] nested task ").append(i).append("\n")
                }
            }
            sb.append("\nPlain prose paragraph line for section ").append(section).append(".\n\n")
            sb.append("```\n- [ ] code task not parsed\n```\n")
        }
        return sb.toString()
    }

    private fun bestNanos(runs: Int, warmup: Int, block: () -> Unit): Long {
        repeat(warmup) { block() }
        var best = Long.MAX_VALUE
        repeat(runs) {
            val start = System.nanoTime()
            block()
            val elapsed = System.nanoTime() - start
            if (elapsed < best) best = elapsed
        }
        return best
    }

    @Test
    fun typical100TaskDocumentParsesUnder5Ms() {
        val text = typicalDocument(100)
        val source = SourceFile.fromText(text)
        // Sanity: the benchmark input is parsed as intended.
        val doc = MarkdownParser.parse(source)
        assertTrue(doc.allBlocks().filterIsInstance<Task>().size >= 110)

        val best = bestNanos(runs = 20, warmup = 50) { MarkdownParser.parse(source) }
        val ms = best / 1_000_000.0
        println("BENCH typical 100 tasks: ${text.length} chars, ${source.lines.size} lines, best ${"%.3f".format(ms)} ms")
        assertTrue("typical parse took $ms ms (budget 5 ms)", best < 5_000_000L)
    }

    @Test
    fun oneMegabytePathologicalDocumentParsesUnder100Ms() {
        val text = pathologicalDocument(1_000_000)
        assertTrue(text.length >= 1_000_000)
        val source = SourceFile.fromText(text)
        val parsedOnce = MarkdownParser.parse(source)
        assertTrue(parsedOnce.allBlocks().size > 1000)

        val best = bestNanos(runs = 5, warmup = 3) { MarkdownParser.parse(source) }
        val ms = best / 1_000_000.0
        println("BENCH ~1MB pathological: ${text.length} chars, ${source.lines.size} lines, best ${"%.2f".format(ms)} ms")
        assertTrue("1 MB parse took $ms ms (budget 100 ms)", best < 100_000_000L)
    }
}
