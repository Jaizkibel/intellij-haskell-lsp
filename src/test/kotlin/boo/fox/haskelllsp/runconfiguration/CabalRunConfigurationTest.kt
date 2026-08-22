package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.settings.HaskellLspSettings
import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File

class CabalRunConfigurationTest : BasePlatformTestCase() {
    fun testConfigurationCreation() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project)
        assertTrue("Configuration should be CabalRunConfiguration", config is CabalRunConfiguration)
        val cabalConfig = config as CabalRunConfiguration
        assertEquals("test", cabalConfig.options.command)
        assertEquals(TestFramework.AutoDetect, cabalConfig.options.testFramework)
        assertEquals("", cabalConfig.options.targets)
        assertEquals("", cabalConfig.options.cabalArguments)
        assertEquals("", cabalConfig.options.testOptions)
        assertEquals("", cabalConfig.options.cabalPath)
    }

    fun testOptionsMutationAndPersistence() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        config.options.command = "v2-test"
        config.options.targets = "my-package:test:spec"
        config.options.cabalArguments = "--enable-tests -j4"
        config.options.testOptions = "-p \"Math\""
        config.options.testFramework = TestFramework.Hspec
        config.options.workingDirectory = "/tmp/myproject"
        config.options.cabalPath = "/custom/bin/cabal"
        config.options.envs = mutableMapOf("FOO" to "BAR", "DEBUG" to "1")
        config.options.isPassParentEnvs = false

        assertEquals("v2-test", config.options.command)
        assertEquals("my-package:test:spec", config.options.targets)
        assertEquals("--enable-tests -j4", config.options.cabalArguments)
        assertEquals("-p \"Math\"", config.options.testOptions)
        assertEquals(TestFramework.Hspec, config.options.testFramework)
        assertEquals("/tmp/myproject", config.options.workingDirectory)
        assertEquals("/custom/bin/cabal", config.options.cabalPath)
        assertEquals("BAR", config.options.envs["FOO"])
        assertEquals("1", config.options.envs["DEBUG"])
        assertFalse(config.options.isPassParentEnvs)
    }

    fun testBuildCommandLineForTest() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        config.options.command = "test"
        config.options.targets = "unit-tests"
        config.options.cabalArguments = "-j"
        config.options.testOptions = "-p Math"
        config.options.testFramework = TestFramework.AutoDetect

        val (cmd, xmlFile) = config.buildCommandLine()
        assertNull(xmlFile)

        val cmdString = cmd.commandLineString
        assertTrue("Command should contain 'test'", cmd.parametersList.parameters.contains("test"))
        assertTrue("Command should contain target 'unit-tests'", cmd.parametersList.parameters.contains("unit-tests"))
        assertTrue("Command should contain '-j'", cmd.parametersList.parameters.contains("-j"))
        assertTrue("Command should contain '--test-show-details=always'", cmd.parametersList.parameters.contains("--test-show-details=always"))
        assertTrue("Command should contain '--test-option=-p'", cmd.parametersList.parameters.contains("--test-option=-p"))
        assertTrue("Command should contain '--test-option=Math'", cmd.parametersList.parameters.contains("--test-option=Math"))
    }

    fun testBuildCommandLineForTastyAntXml() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        config.options.command = "test"
        config.options.testFramework = TestFramework.TastyAntXml

        val (cmd, xmlFile) = config.buildCommandLine()
        assertNotNull(xmlFile)
        assertTrue(xmlFile!!.exists())

        val xmlParam = cmd.parametersList.parameters.find { it.startsWith("--test-option=--xml=") }
        assertNotNull("Should contain --test-option=--xml parameter", xmlParam)
        assertTrue("XML path should match created temp file", xmlParam!!.contains(xmlFile.absolutePath))
    }

    fun testBuildCommandLineForNonTestCommand() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        config.options.command = "run"
        config.options.targets = "my-executable"
        config.options.cabalArguments = "--flag-foo"

        val (cmd, xmlFile) = config.buildCommandLine()
        assertNull(xmlFile)
        assertTrue(cmd.parametersList.parameters.contains("run"))
        assertTrue(cmd.parametersList.parameters.contains("my-executable"))
        assertTrue(cmd.parametersList.parameters.contains("--flag-foo"))
        assertFalse(cmd.parametersList.parameters.contains("--test-show-details=always"))
    }

    fun testEffectiveWorkingDirectory() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        // When unset, falls back to project base path
        assertEquals(project.basePath, config.getEffectiveWorkingDirectory())

        // When set, uses custom path
        config.options.workingDirectory = "/custom/haskell/dir"
        assertEquals("/custom/haskell/dir", config.getEffectiveWorkingDirectory())
    }

    fun testCustomCabalExecutableResolution() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        val tempFile = File.createTempFile("custom-cabal", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        config.options.cabalPath = tempFile.absolutePath
        assertEquals(tempFile.absolutePath, config.findCabalExecutable())

        val (cmd, _) = config.buildCommandLine()
        assertEquals(tempFile.absolutePath, cmd.exePath)
    }

    fun testGlobalCabalSettingFallback() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        val tempFile = File.createTempFile("global-cabal", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val settings = HaskellLspSettings.getInstance()
        val originalCabalPath = settings.cabalPath
        try {
            settings.cabalPath = tempFile.absolutePath
            config.options.cabalPath = ""
            assertEquals(tempFile.absolutePath, config.findCabalExecutable())
        } finally {
            settings.cabalPath = originalCabalPath
        }
    }

    fun testBuildCommandLineWithDirenv() {
        val workDir = "/home/rocko/Dev/rocky-haven"
        if (File(workDir).exists()) {
            val factory = CabalRunConfigurationType().configurationFactories[0]
            val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration
            config.options.workingDirectory = workDir
            config.options.command = "run"

            val (cmd, _) = config.buildCommandLine()
            assertTrue(File(cmd.exePath).isAbsolute)
            assertTrue(File(cmd.exePath).exists())
            assertTrue(cmd.environment.containsKey("PATH"))
            assertFalse(cmd.environment.containsKey("passAsFile"))
            assertFalse(cmd.environment.containsKey("buildCommandPath"))
        }
    }

    fun testSuggestedName() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        // Default command is "test", no targets
        assertEquals("cabal test", config.suggestedName())

        // Command "run" with targets
        config.options.command = "run"
        config.options.targets = "my-executable"
        assertEquals("cabal run my-executable", config.suggestedName())

        // Command "build" without targets
        config.options.command = "build"
        config.options.targets = ""
        assertEquals("cabal build", config.suggestedName())

        // Command "bench" with targets
        config.options.command = "bench"
        config.options.targets = "my-bench"
        assertEquals("cabal bench my-bench", config.suggestedName())

        // Command "clean"
        config.options.command = "clean"
        config.options.targets = ""
        assertEquals("cabal clean", config.suggestedName())

        // Command with "cabal" already prefixing
        config.options.command = "cabal test"
        config.options.targets = "unit"
        assertEquals("cabal test unit", config.suggestedName())

        // Empty command falls back to "test"
        config.options.command = ""
        config.options.targets = ""
        assertEquals("cabal test", config.suggestedName())
    }

    fun testIsGeneratedName() {
        val factory = CabalRunConfigurationType().configurationFactories[0]
        val config = factory.createTemplateConfiguration(project) as CabalRunConfiguration

        // Matches suggestedName ("cabal test")
        config.name = "cabal test"
        assertTrue(config.isGeneratedName)

        // Matches factory default name "Cabal"
        config.name = "Cabal"
        assertTrue(config.isGeneratedName)

        // Matches "Unnamed" or empty
        config.name = "Unnamed"
        assertTrue(config.isGeneratedName)
        config.name = ""
        assertTrue(config.isGeneratedName)

        // Custom name
        config.name = "My Custom Configuration"
        assertFalse(config.isGeneratedName)
    }
}