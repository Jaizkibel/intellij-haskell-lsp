package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.settings.HaskellLspSettings
import boo.fox.haskelllsp.util.HaskellToolResolver
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.configurations.RuntimeConfigurationError
import com.intellij.execution.process.CapturingProcessAdapter
import com.intellij.execution.process.CapturingProcessHandler
import com.intellij.execution.process.ProcessOutput
import com.intellij.openapi.util.SystemInfo
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.jdom.Element
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@TestApplication
class RunghcRunConfigurationTest {

    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    @Test
    fun testConfigurationCreation() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project)
        assertTrue(config is RunghcRunConfiguration, "Configuration should be RunghcRunConfiguration")
        val runghcConfig = config as RunghcRunConfiguration
        assertEquals(RunghcMode.Direct, runghcConfig.options.mode)
        assertEquals("", runghcConfig.options.script)
        assertEquals("", runghcConfig.options.interpreterArguments)
        assertEquals("", runghcConfig.options.programArguments)
        assertEquals("", runghcConfig.options.workingDirectory)
        assertEquals("", runghcConfig.options.runghcPath)
    }

    @Test
    fun testCabalOptionsRoundTripAndLegacyDefault() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val original = factory.createTemplateConfiguration(project) as RunghcRunConfiguration
        val restored = factory.createTemplateConfiguration(project) as RunghcRunConfiguration
        val legacy = Element("configuration")
        original.writeExternal(legacy)

        original.options.mode = RunghcMode.CabalComponent
        original.options.cabalComponent = "demo:lib:demo"
        val saved = Element("configuration")
        original.writeExternal(saved)
        restored.readExternal(saved)
        assertEquals(RunghcMode.CabalComponent, restored.options.mode)
        assertEquals("demo:lib:demo", restored.options.cabalComponent)

        restored.readExternal(legacy)
        assertEquals(RunghcMode.Direct, restored.options.mode)
    }

    @Test
    fun testCabalModeRequiresOneComponentAndAScript() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration
        config.options.mode = RunghcMode.CabalComponent

        assertTrue(assertFailsWith<RuntimeConfigurationError> { config.checkConfiguration() }
            .message.orEmpty().contains("Select a Cabal component"))
        config.options.cabalComponent = "demo:lib:demo --offline"
        assertTrue(assertFailsWith<RuntimeConfigurationError> { config.checkConfiguration() }
            .message.orEmpty().contains("one Cabal component selector"))
        config.options.cabalComponent = "demo:lib:demo"
        assertTrue(assertFailsWith<ExecutionException> { config.startScriptProcess() }
            .message.orEmpty().contains("Select a Haskell script"))
    }

    @Test
    fun testLooseScriptUsesCabalComponent(@TempDir workspace: Path) {
        assumeTrue(!SystemInfo.isWindows, "Uses a native Unix Cabal installation")
        val cabal = HaskellToolResolver.findCabal()
        assumeTrue(cabal != null && HaskellToolResolver.findExecutable("ghc") != null, "Cabal and GHC are required")
        val version = CapturingProcessHandler(GeneralCommandLine(requireNotNull(cabal), "--numeric-version")).runProcess(5_000)
        val cabalVersion = version.stdout.trim().split('.').mapNotNull(String::toIntOrNull)
        assumeTrue(version.exitCode == 0 && cabalVersion.size >= 2 &&
            (cabalVersion[0] > 3 || cabalVersion[0] == 3 && cabalVersion[1] >= 12), "Cabal 3.12+ is required")

        fun write(path: String, text: String): Path {
            val file = workspace.resolve(path)
            file.parent.createDirectories()
            file.writeText(text.trimIndent() + "\n")
            return file
        }

        write("cabal.project", """
            packages: app dep
            active-repositories: :none
            offline: True
        """)
        val cabalConfig = write("cabal.config", "store-dir: $workspace/store")
        write("dep/local-dep.cabal", """
            cabal-version: 3.0
            name: local-dep
            version: 0.1.0.0
            library
              exposed-modules: LocalDep
              build-depends: base
              default-language: Haskell2010
        """)
        write("dep/LocalDep.hs", """
            module LocalDep where
            value = "local dependency"
        """)
        write("app/demo.cabal", """
            cabal-version: 3.0
            name: demo
            version: 0.1.0.0
            executable demo
              main-is: Main.hs
              hs-source-dirs: src
              other-modules: PrivateHelper
              build-depends: base, directory, local-dep
              default-language: Haskell2010
              default-extensions: LambdaCase
              ghc-options: -Werror -main-is start
        """)
        write("app/src/Main.hs", """
            module Main where
            start = putStrLn "wrong entry point"
        """)
        write("app/src/PrivateHelper.hs", """
            module PrivateHelper where
            import LocalDep (value)
            message = (\case Just x -> x; Nothing -> "wrong") (Just value)
        """)
        write("scripts with spaces/Run Me.hs", """
            import PrivateHelper (message)
            import System.Directory (doesFileExist)
            import System.Environment (getArgs, getEnv, getProgName)
            import System.Exit (ExitCode(..), exitWith)
            main = do
              args <- getArgs
              print args
              putStrLn message
              putStrLn =<< getLine
              putStrLn =<< getProgName
              putStrLn =<< getEnv "RUNGHCTestValue"
              print =<< doesFileExist "demo.cabal"
              if "--fail" `elem` args then exitWith (ExitFailure 7) else pure ()
        """)
        val responsePath = workspace.resolve("response-path")
        val cabalWrapper = write("test-cabal", """
            #!/bin/sh
            for arg do
                case "${'$'}arg" in
                    --repl-options=@*) printf '%s' "${'$'}{arg#--repl-options=@}" > "${'$'}RUNGHCTestResponse" ;;
                esac
            done
            exec "${'$'}RUNGHCTestCabal" "${'$'}@"
        """).toFile()
        assertTrue(cabalWrapper.setExecutable(true))

        val settings = HaskellLspSettings.getInstance()
        val previousCabal = settings.cabalPath
        try {
            settings.cabalPath = cabalWrapper.path
            val factory = RunghcRunConfigurationType().configurationFactories[0]
            val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration
            config.options.mode = RunghcMode.CabalComponent
            config.options.cabalComponent = "demo:exe:demo"
            config.options.workingDirectory = workspace.toString()
            config.options.script = "scripts with spaces/Run Me.hs"
            config.options.interpreterArguments = "-v0"
            config.options.programArguments = """"one two" "" "a\"b" a\b "line${"\n"}break""""
            config.options.envs = mutableMapOf(
                "CABAL_CONFIG" to cabalConfig.toString(),
                "RUNGHCTestCabal" to cabal,
                "RUNGHCTestResponse" to responsePath.toString(),
                "RUNGHCTestValue" to "environment works"
            )

            val success = runScript(config)
            assertEquals(0, success.exitCode, success.stderr)
            val scriptOutput = listOf(
                "local dependency", "stdin works", "Run Me.hs", "environment works", "True"
            )
            assertEquals(listOf("""["one two","","a\"b","a\\b","line\nbreak"]""") + scriptOutput,
                success.stdoutLines.takeLast(6))
            assertFalse(Path.of(responsePath.readText()).exists(), "The response file should be deleted after success")

            config.options.programArguments = "--fail"
            val failure = runScript(config)
            assertTrue(failure.exitCode != 0, failure.stdout)
            assertEquals(listOf("""["--fail"]""") + scriptOutput, failure.stdoutLines.takeLast(6))
            assertFalse(Path.of(responsePath.readText()).exists(), "The response file should be deleted after failure")
        } finally {
            settings.cabalPath = previousCabal
        }
    }

    private fun runScript(config: RunghcRunConfiguration): ProcessOutput {
        val handler = config.startScriptProcess()
        val collector = CapturingProcessAdapter()
        handler.addProcessListener(collector)
        handler.startNotify()
        try {
            handler.processInput!!.bufferedWriter().use { it.write("stdin works\n") }
            assertTrue(handler.waitFor(60_000), "Cabal script did not terminate: ${collector.output.stderr}")
            return collector.output
        } finally {
            if (!handler.isProcessTerminated) handler.destroyProcess()
        }
    }

    @Test
    fun testOptionsMutationAndPersistence() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        config.options.script = "/tmp/myproject/Main.hs"
        config.options.interpreterArguments = "-package attoparsec -i src"
        config.options.programArguments = "--verbose input.txt"
        config.options.workingDirectory = "/tmp/myproject"
        config.options.runghcPath = "/custom/bin/runghc"
        config.options.envs = mutableMapOf("FOO" to "BAR", "DEBUG" to "1")
        config.options.isPassParentEnvs = false

        assertEquals("/tmp/myproject/Main.hs", config.options.script)
        assertEquals("-package attoparsec -i src", config.options.interpreterArguments)
        assertEquals("--verbose input.txt", config.options.programArguments)
        assertEquals("/tmp/myproject", config.options.workingDirectory)
        assertEquals("/custom/bin/runghc", config.options.runghcPath)
        assertEquals("BAR", config.options.envs["FOO"])
        assertEquals("1", config.options.envs["DEBUG"])
        assertFalse(config.options.isPassParentEnvs)
    }

    @Test
    fun testBuildCommandLineArgumentOrder() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        config.options.script = "/tmp/myproject/Main.hs"
        config.options.interpreterArguments = "-package attoparsec"
        config.options.programArguments = "--verbose input.txt"

        val cmd = config.buildCommandLine()
        val params = cmd.parametersList.parameters

        // runghc [interpreter args] <script> [program args]
        val scriptIndex = params.indexOf("/tmp/myproject/Main.hs")
        assertTrue(scriptIndex >= 0, "Command should contain the script path")
        assertTrue(params.indexOf("-package") in 0 until scriptIndex, "Interpreter args should precede the script")
        assertTrue(params.indexOf("attoparsec") in 0 until scriptIndex, "Interpreter args should precede the script")
        assertTrue(params.indexOf("--verbose") > scriptIndex, "Program args should follow the script")
        assertTrue(params.indexOf("input.txt") > scriptIndex, "Program args should follow the script")
        val exeName = File(cmd.exePath).name
        assertTrue(exeName == "runghc" || exeName == "runghc.exe", "Executable should be runghc, was $exeName")
    }

    @Test
    fun testEffectiveWorkingDirectory() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        assertEquals(project.basePath, config.getEffectiveWorkingDirectory())

        config.options.workingDirectory = "/custom/haskell/dir"
        assertEquals("/custom/haskell/dir", config.getEffectiveWorkingDirectory())
    }

    @Test
    fun testCustomRunghcExecutableResolution() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        val tempFile = File.createTempFile("custom-runghc", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        config.options.runghcPath = tempFile.absolutePath
        assertEquals(tempFile.absolutePath, config.findRunghcExecutable())

        val cmd = config.buildCommandLine()
        assertEquals(tempFile.absolutePath, cmd.exePath)
    }

    @Test
    fun testGlobalRunghcSettingFallback() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        val tempFile = File.createTempFile("global-runghc", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val settings = HaskellLspSettings.getInstance()
        val originalRunghcPath = settings.runghcPath
        try {
            settings.runghcPath = tempFile.absolutePath
            config.options.runghcPath = ""
            assertEquals(tempFile.absolutePath, config.findRunghcExecutable())
        } finally {
            settings.runghcPath = originalRunghcPath
        }
    }

    @Test
    fun testSuggestedName() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        assertEquals("runghc", config.suggestedName())

        config.options.script = "/tmp/myproject/app/Main.hs"
        assertEquals("Main.hs", config.suggestedName())

        config.options.script = "Script.lhs"
        assertEquals("Script.lhs", config.suggestedName())
    }

    @Test
    fun testIsGeneratedName() {
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as RunghcRunConfiguration

        config.options.script = "/tmp/myproject/Main.hs"

        config.name = "Main.hs"
        assertTrue(config.isGeneratedName)

        config.name = "Runghc"
        assertTrue(config.isGeneratedName)

        config.name = "Unnamed"
        assertTrue(config.isGeneratedName)
        config.name = ""
        assertTrue(config.isGeneratedName)

        config.name = "My Custom Configuration"
        assertFalse(config.isGeneratedName)
    }
}
