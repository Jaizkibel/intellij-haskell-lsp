package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.process.ProcessOutputType
import com.intellij.execution.testframework.TestConsoleProperties
import com.intellij.execution.testframework.sm.runner.OutputToGeneralTestEventsConverter
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.util.Key
import jetbrains.buildServer.messages.serviceMessages.*
import java.util.ArrayDeque

class CabalTestOutputToGeneralTestEventsConverter(
    testFrameworkName: String,
    consoleProperties: TestConsoleProperties
) : OutputToGeneralTestEventsConverter(testFrameworkName, consoleProperties) {

    private val log: Logger = Logger.getInstance(CabalTestOutputToGeneralTestEventsConverter::class.java)

    private val lineBuffer = StringBuilder()
    private var activeCabalSuite: String? = null
    private val suiteStack = ArrayDeque<SuiteNode>()
    private var inFailuresSection = false
    private var currentFailedTestName: String? = null
    private var currentFailureLocation: String? = null

    data class SuiteNode(val name: String, val indent: Int)

    public override fun processServiceMessages(text: String, outputType: Key<*>, visitor: ServiceMessageVisitor): Boolean {
        if (outputType == ProcessOutputType.STDERR) {
            return super.processServiceMessages(text, outputType, visitor)
        }

        lineBuffer.append(text)
        val content = lineBuffer.toString()
        val lastNewline = content.lastIndexOf('\n')
        if (lastNewline >= 0) {
            val completeLines = content.substring(0, lastNewline).split('\n')
            lineBuffer.delete(0, lastNewline + 1)
            for (line in completeLines) {
                processLine(line, outputType, visitor)
            }
        }

        return super.processServiceMessages(text, outputType, visitor)
    }

    internal fun processLine(rawLine: String, outputType: Key<*>, visitor: ServiceMessageVisitor) {
        val cleanLine = stripAnsi(rawLine)
        if (cleanLine.isBlank()) {
            return
        }

        // 1. Cabal Test Suite lifecycle: RUNNING...
        CABAL_SUITE_RUNNING.matchEntire(cleanLine.trim())?.let { match ->
            val suiteName = match.groupValues[1].trim()
            closeAllSuites(visitor)
            activeCabalSuite = suiteName
            inFailuresSection = false
            visitor.visitTestSuiteStarted(TestSuiteStarted(suiteName))
            return
        }

        // 2. Cabal Test Suite lifecycle: PASS / FAIL
        CABAL_SUITE_FINISHED.matchEntire(cleanLine.trim())?.let { match ->
            val suiteName = match.groupValues[1].trim()
            closeNestedSuites(visitor)
            if (activeCabalSuite == suiteName) {
                visitor.visitTestSuiteFinished(TestSuiteFinished(suiteName))
                activeCabalSuite = null
            }
            inFailuresSection = false
            return
        }

        // Ignore Cabal summary / info headers
        if (isCabalNoiseLine(cleanLine)) {
            return
        }

        // 3. Track Failures summary section
        if (cleanLine.trim().equals("Failures:", ignoreCase = true)) {
            inFailuresSection = true
            closeNestedSuites(visitor)
            return
        }

        if (inFailuresSection) {
            processFailureSectionLine(cleanLine)
            return
        }

        val indent = countIndent(cleanLine)
        val trimmed = cleanLine.trim()

        // 4. Hspec standard test format: e.g. "it handles edge case [✔]" or "[✘]" or "[ ]" or "[v]" or "[x]"
        HSPEC_TEST_BRACKETS.matchEntire(trimmed)?.let { match ->
            val testName = match.groupValues[1].trim()
            val rawMark = match.groupValues[2]
            val statusMark = rawMark.trim()

            popSuitesAtOrDeeperThan(indent, visitor)
            visitor.visitTestStarted(TestStarted(testName, true, null))

            when {
                statusMark == "✘" || statusMark.equals("x", ignoreCase = true) || statusMark.equals("FAILED", ignoreCase = true) -> {
                    visitor.visitTestFailed(TestFailed(testName, "Test failed"))
                }
                statusMark.isEmpty() || rawMark == " " || statusMark.equals("PENDING", ignoreCase = true) || statusMark == "?" -> {
                    visitor.visitTestIgnored(TestIgnored(testName, "Pending"))
                }
            }
            visitor.visitTestFinished(TestFinished(testName, 0))
            return
        }

        // 5. Hspec checks format: e.g. "my test: [OK]" / "my test: [FAILED]"
        HSPEC_TEST_CHECKS.matchEntire(trimmed)?.let { match ->
            val testName = match.groupValues[1].trim()
            val status = match.groupValues[2].trim()

            popSuitesAtOrDeeperThan(indent, visitor)
            visitor.visitTestStarted(TestStarted(testName, true, null))
            if (status.equals("FAILED", ignoreCase = true)) {
                visitor.visitTestFailed(TestFailed(testName, "Test failed"))
            } else if (status.equals("PENDING", ignoreCase = true)) {
                visitor.visitTestIgnored(TestIgnored(testName, "Pending"))
            }
            visitor.visitTestFinished(TestFinished(testName, 0))
            return
        }

        // 6. Tasty test format: e.g. "Test Name: OK (0.01s)" or "Test Name: FAIL"
        TASTY_TEST.matchEntire(trimmed)?.let { match ->
            val testName = match.groupValues[1].trim()
            val status = match.groupValues[2].trim()
            val durationText = match.groupValues[3].takeIf { it.isNotEmpty() }
            val durationMs = parseDurationToMillis(durationText)

            popSuitesAtOrDeeperThan(indent, visitor)
            visitor.visitTestStarted(TestStarted(testName, true, null))
            if (status.equals("FAIL", ignoreCase = true)) {
                visitor.visitTestFailed(TestFailed(testName, "Test failed"))
            }
            visitor.visitTestFinished(TestFinished(testName, durationMs))
            return
        }

        // 7. Group / Context / Describe block header (if active Cabal suite is running)
        if (activeCabalSuite != null && isLikelyGroupHeader(trimmed)) {
            popSuitesAtOrDeeperThan(indent, visitor)
            visitor.visitTestSuiteStarted(TestSuiteStarted(trimmed))
            suiteStack.addLast(SuiteNode(trimmed, indent))
        }
    }

    private fun processFailureSectionLine(line: String) {
        val trimmed = line.trim()
        
        // Match failure location: e.g. "test/Spec.hs:24:7:"
        FAILURE_LOCATION_PATTERN.find(trimmed)?.let { match ->
            val file = match.groupValues[1]
            val lineNum = match.groupValues[2]
            val colNum = match.groupValues[3].takeIf { it.isNotEmpty() } ?: "1"
            currentFailureLocation = "file://$file:$lineNum:$colNum"
            return
        }

        // Match failure index header: e.g. "1) MyModule feature description fails on invalid input"
        FAILURE_HEADER_PATTERN.matchEntire(trimmed)?.let { match ->
            currentFailedTestName = match.groupValues[1].trim()
            return
        }
    }

    private fun popSuitesAtOrDeeperThan(indent: Int, visitor: ServiceMessageVisitor) {
        while (suiteStack.isNotEmpty() && suiteStack.last().indent >= indent) {
            val closed = suiteStack.removeLast()
            visitor.visitTestSuiteFinished(TestSuiteFinished(closed.name))
        }
    }

    private fun closeNestedSuites(visitor: ServiceMessageVisitor) {
        while (suiteStack.isNotEmpty()) {
            val closed = suiteStack.removeLast()
            visitor.visitTestSuiteFinished(TestSuiteFinished(closed.name))
        }
    }

    private fun closeAllSuites(visitor: ServiceMessageVisitor) {
        closeNestedSuites(visitor)
        activeCabalSuite?.let {
            visitor.visitTestSuiteFinished(TestSuiteFinished(it))
            activeCabalSuite = null
        }
    }

    companion object {
        private val ANSI_REGEX = Regex("""\u001B\[[0-9;]*[a-zA-Z]|\u001B\([B0]""")
        private val CABAL_SUITE_RUNNING = Regex("""^Test suite\s+(.+?):\s+RUNNING\.\.\.$""")
        private val CABAL_SUITE_FINISHED = Regex("""^Test suite\s+(.+?):\s+(PASS|FAIL|ERROR)$""")
        
        // Matches: "handles basic case [✔]", "edge case [✘]", "pending [ ]", "test [v]", "test [x]"
        private val HSPEC_TEST_BRACKETS = Regex("""^(.*?)\s*\[([✔✘vx\s]|OK|FAILED|PENDING|\?)]$""")
        
        // Matches: "handles basic case: [OK]", "edge case: [FAILED]"
        private val HSPEC_TEST_CHECKS = Regex("""^(.*?):\s*\[(OK|FAILED|PENDING)]$""")
        
        // Matches Tasty: "Addition: OK (0.01s)" or "Division: FAIL (0.05s)" or "Property: OK"
        private val TASTY_TEST = Regex("""^(.*?):\s*(OK|FAIL)(?:\s*\(([0-9.]+(?:m?s))\))?$""", RegexOption.IGNORE_CASE)

        private val FAILURE_LOCATION_PATTERN = Regex("""^([^\s:]+\.hs):(\d+)(?::(\d+))?:?""")
        private val FAILURE_HEADER_PATTERN = Regex("""^\d+\)\s+(.+)$""")

        fun stripAnsi(text: String): String = ANSI_REGEX.replace(text, "")

        fun countIndent(line: String): Int {
            var count = 0
            for (ch in line) {
                when (ch) {
                    ' ' -> count++
                    '\t' -> count += 4
                    else -> break
                }
            }
            return count
        }

        fun parseDurationToMillis(durationText: String?): Int {
            if (durationText == null) return 0
            return try {
                if (durationText.endsWith("ms", ignoreCase = true)) {
                    durationText.removeSuffix("ms").removeSuffix("MS").toDouble().toInt()
                } else if (durationText.endsWith("s", ignoreCase = true)) {
                    (durationText.removeSuffix("s").removeSuffix("S").toDouble() * 1000).toInt()
                } else {
                    0
                }
            } catch (_: Exception) {
                0
            }
        }

        fun isCabalNoiseLine(line: String): Boolean {
            val trimmed = line.trim()
            return trimmed.startsWith("Build profile:") ||
                   trimmed.startsWith("Resolving dependencies...") ||
                   trimmed.startsWith("Build and test choices:") ||
                   trimmed.startsWith("Preprocessing test suite") ||
                   trimmed.startsWith("Building test suite") ||
                   trimmed.startsWith("Linking ") ||
                   trimmed.startsWith("Running ") && trimmed.endsWith("test suites...") ||
                   trimmed.startsWith("Test suite logged to:") ||
                   trimmed.matches(Regex("""^\d+ of \d+ test suites.*""")) ||
                   trimmed.matches(Regex("""^\[\d+ of \d+].*""")) ||
                   trimmed.startsWith("Finished in ") ||
                   trimmed.matches(Regex("""^\d+ examples?, \d+ failures?.*""")) ||
                   trimmed.matches(Regex("""^All \d+ tests passed.*""")) ||
                   trimmed.matches(Regex("""^\d+ out of \d+ tests failed.*"""))
        }

        fun isLikelyGroupHeader(trimmed: String): Boolean {
            if (trimmed.isEmpty()) return false
            if (trimmed.startsWith("---") || trimmed.startsWith("===") || trimmed.startsWith("***")) return false
            if (trimmed.startsWith("Test suite")) return false
            if (trimmed.startsWith("Failures:")) return false
            return true
        }
    }
}