package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.settings.HaskellLspSettings
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertEquals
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
        assertEquals("", runghcConfig.options.script)
        assertEquals("", runghcConfig.options.interpreterArguments)
        assertEquals("", runghcConfig.options.programArguments)
        assertEquals("", runghcConfig.options.workingDirectory)
        assertEquals("", runghcConfig.options.runghcPath)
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
