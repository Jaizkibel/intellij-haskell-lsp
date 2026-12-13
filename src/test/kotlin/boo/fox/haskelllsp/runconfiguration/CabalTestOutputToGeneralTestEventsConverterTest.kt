package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.process.ProcessOutputType
import com.intellij.execution.testframework.sm.runner.SMTRunnerConsoleProperties
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import jetbrains.buildServer.messages.serviceMessages.*
import org.junit.jupiter.api.Test
import kotlin.test.assertTrue

@TestApplication
class CabalTestOutputToGeneralTestEventsConverterTest {

    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    private class RecordingVisitor : ServiceMessageVisitor {
        val events = mutableListOf<String>()

        override fun visitTestSuiteStarted(suiteStarted: TestSuiteStarted) {
            events.add("SUITE_START:${suiteStarted.suiteName}")
        }

        override fun visitTestSuiteFinished(suiteFinished: TestSuiteFinished) {
            events.add("SUITE_FINISH:${suiteFinished.suiteName}")
        }

        override fun visitTestStarted(testStarted: TestStarted) {
            events.add("TEST_START:${testStarted.testName}")
        }

        override fun visitTestFinished(testFinished: TestFinished) {
            events.add("TEST_FINISH:${testFinished.testName}(${testFinished.testDuration ?: 0}ms)")
        }

        override fun visitTestFailed(testFailed: TestFailed) {
            events.add("TEST_FAIL:${testFailed.testName}")
        }

        override fun visitTestIgnored(testIgnored: TestIgnored) {
            events.add("TEST_IGNORED:${testIgnored.testName}")
        }

        override fun visitTestStdOut(testStdOut: TestStdOut) {}
        override fun visitTestStdErr(testStdErr: TestStdErr) {}
        override fun visitPublishArtifacts(publishArtifacts: PublishArtifacts) {}
        override fun visitProgressMessage(progressMessage: ProgressMessage) {}
        override fun visitProgressStart(progressStart: ProgressStart) {}
        override fun visitProgressFinish(progressFinish: ProgressFinish) {}
        override fun visitBuildStatus(buildStatus: BuildStatus) {}
        override fun visitBuildNumber(buildNumber: BuildNumber) {}
        override fun visitBuildStatisticValue(buildStatisticValue: BuildStatisticValue) {}
        override fun visitMessageWithStatus(message: Message) {}
        override fun visitBlockOpened(blockOpened: BlockOpened) {}
        override fun visitBlockClosed(blockClosed: BlockClosed) {}
        override fun visitCompilationStarted(compilationStarted: CompilationStarted) {}
        override fun visitCompilationFinished(compilationFinished: CompilationFinished) {}
        override fun visitServiceMessage(serviceMessage: ServiceMessage) {}
    }

    private fun createConverter(): Pair<CabalTestOutputToGeneralTestEventsConverter, RecordingVisitor> {
        val config = CabalRunConfiguration(project, CabalConfigurationFactory(CabalRunConfigurationType()), "Test")
        val properties = SMTRunnerConsoleProperties(config, "Cabal", com.intellij.execution.executors.DefaultRunExecutor.getRunExecutorInstance())
        val converter = CabalTestOutputToGeneralTestEventsConverter("Cabal", properties)
        val visitor = RecordingVisitor()
        return Pair(converter, visitor)
    }

    @Test
    fun testHspecSpecdocOutput() {
        val (converter, visitor) = createConverter()

        val output = """
            Build profile: -w ghc-9.6.6 -O1
            Running 1 test suites...
            Test suite my-spec: RUNNING...
            Math
              addition
                adds positive numbers [✔]
                handles zeros [✔]
              division
                divides evenly [✔]
                fails on zero [✘]
                pending edge case [ ]
            Test suite my-spec: FAIL
            1 of 1 test suites (0 succeeded)
        """.trimIndent() + "\n"

        converter.processServiceMessages(output, ProcessOutputType.STDOUT, visitor)

        assertTrue(visitor.events.contains("SUITE_START:my-spec"))
        assertTrue(visitor.events.contains("SUITE_START:Math"))
        assertTrue(visitor.events.contains("SUITE_START:addition"))
        assertTrue(visitor.events.contains("TEST_START:adds positive numbers"))
        assertTrue(visitor.events.contains("TEST_FINISH:adds positive numbers(0ms)"))
        assertTrue(visitor.events.contains("TEST_START:handles zeros"))
        assertTrue(visitor.events.contains("SUITE_START:division"))
        assertTrue(visitor.events.contains("TEST_START:divides evenly"))
        assertTrue(visitor.events.contains("TEST_START:fails on zero"))
        assertTrue(visitor.events.contains("TEST_FAIL:fails on zero"))
        assertTrue(visitor.events.contains("TEST_START:pending edge case"))
        assertTrue(visitor.events.contains("TEST_IGNORED:pending edge case"))
        assertTrue(visitor.events.contains("SUITE_FINISH:my-spec"))
    }

    @Test
    fun testHspecAsciiOutput() {
        val (converter, visitor) = createConverter()

        val output = """
            Test suite ascii-test: RUNNING...
            Feature
              test pass [v]
              test fail [x]
            Test suite ascii-test: PASS
        """.trimIndent() + "\n"

        converter.processServiceMessages(output, ProcessOutputType.STDOUT, visitor)

        assertTrue(visitor.events.contains("SUITE_START:ascii-test"))
        assertTrue(visitor.events.contains("TEST_START:test pass"))
        assertTrue(visitor.events.contains("TEST_FINISH:test pass(0ms)"))
        assertTrue(visitor.events.contains("TEST_START:test fail"))
        assertTrue(visitor.events.contains("TEST_FAIL:test fail"))
        assertTrue(visitor.events.contains("SUITE_FINISH:ascii-test"))
    }

    @Test
    fun testTastyConsoleOutput() {
        val (converter, visitor) = createConverter()

        val output = """
            Test suite tasty-suite: RUNNING...
            Unit Tests
              First test: OK (0.01s)
              Second test: FAIL (0.02s)
                expected: True
                 but got: False
              Third test: OK (15ms)
            Test suite tasty-suite: PASS
        """.trimIndent() + "\n"

        converter.processServiceMessages(output, ProcessOutputType.STDOUT, visitor)

        assertTrue(visitor.events.contains("SUITE_START:tasty-suite"))
        assertTrue(visitor.events.contains("SUITE_START:Unit Tests"))
        assertTrue(visitor.events.contains("TEST_START:First test"))
        assertTrue(visitor.events.contains("TEST_FINISH:First test(10ms)"))
        assertTrue(visitor.events.contains("TEST_START:Second test"))
        assertTrue(visitor.events.contains("TEST_FAIL:Second test"))
        assertTrue(visitor.events.contains("TEST_FINISH:Second test(20ms)"))
        assertTrue(visitor.events.contains("TEST_START:Third test"))
        assertTrue(visitor.events.contains("TEST_FINISH:Third test(15ms)"))
        assertTrue(visitor.events.contains("SUITE_FINISH:tasty-suite"))
    }

    @Test
    fun testChunkedStreamingBuffer() {
        val (converter, visitor) = createConverter()

        // Send partial chunks across multiple calls
        converter.processServiceMessages("Test suite streaming-test: RUN", ProcessOutputType.STDOUT, visitor)
        converter.processServiceMessages("NING...\n  MyGroup\n    my test", ProcessOutputType.STDOUT, visitor)
        converter.processServiceMessages(" [✔]\nTest suite streaming-test: PASS\n", ProcessOutputType.STDOUT, visitor)

        assertTrue(visitor.events.contains("SUITE_START:streaming-test"))
        assertTrue(visitor.events.contains("SUITE_START:MyGroup"))
        assertTrue(visitor.events.contains("TEST_START:my test"))
        assertTrue(visitor.events.contains("TEST_FINISH:my test(0ms)"))
        assertTrue(visitor.events.contains("SUITE_FINISH:streaming-test"))
    }

    @Test
    fun testAnsiEscapeStripping() {
        val (converter, visitor) = createConverter()

        // ANSI colored output
        val coloredOutput = "\u001B[32mTest suite colored: RUNNING...\u001B[0m\n  \u001B[32mgreen test [✔]\u001B[0m\nTest suite colored: PASS\n"
        converter.processServiceMessages(coloredOutput, ProcessOutputType.STDOUT, visitor)

        assertTrue(visitor.events.contains("SUITE_START:colored"))
        assertTrue(visitor.events.contains("TEST_START:green test"))
        assertTrue(visitor.events.contains("TEST_FINISH:green test(0ms)"))
        assertTrue(visitor.events.contains("SUITE_FINISH:colored"))
    }
}
