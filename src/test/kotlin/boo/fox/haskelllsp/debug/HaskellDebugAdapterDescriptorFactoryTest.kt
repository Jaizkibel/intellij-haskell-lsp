package boo.fox.haskelllsp.debug

import com.intellij.execution.configurations.ConfigurationType
import com.intellij.execution.executors.DefaultDebugExecutor
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.redhat.devtools.lsp4ij.dap.DebugAdapterManager
import com.redhat.devtools.lsp4ij.dap.DebugMode
import com.redhat.devtools.lsp4ij.dap.configurations.DAPRunConfiguration
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HaskellDebugAdapterDescriptorFactoryTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val project by projectFixture

    @Test
    fun testLaunchConfigurations() {
        val factory = HaskellDebugAdapterDescriptorFactory()
        val configurations = factory.launchConfigurations

        assertEquals(1, configurations.size)
        val launch = configurations.single()
        assertEquals(HaskellDebugAdapterDescriptorFactory.LAUNCH_CONFIGURATION_ID, launch.id)
        assertEquals(DebugMode.LAUNCH, launch.type)
        assertNotNull(launch.content)
        assertTrue(launch.content.contains("projectRoot"))
        assertTrue(launch.content.contains("entryFile"))
        assertTrue(launch.content.contains(HaskellDebugLaunchParameters.FILE_PLACEHOLDER))
        assertTrue(launch.content.contains(HaskellDebugLaunchParameters.WORKSPACE_FOLDER_PLACEHOLDER))
    }

    @Test
    fun testCanRunOnlyForDebugExecutor() {
        val factory = HaskellDebugAdapterDescriptorFactory()

        // Debug-only: keeps the DAP configuration out of the gutter's
        // Run sub-dropdown (and other non-debug executor menus).
        assertTrue(factory.canRun(DefaultDebugExecutor.EXECUTOR_ID))
        assertFalse(factory.canRun(DefaultRunExecutor.EXECUTOR_ID))
        assertFalse(factory.canRun("Coverage"))
    }

    @Test
    fun testServerReadyPatternMatchesHdbOutput() {
        // `hdb server` prints "Running DAP server on <port>..." once listening.
        assertEquals("Running DAP server on ", HaskellDebugAdapterDescriptor.SERVER_READY_PATTERN)
    }

    @Test
    fun testServerId() {
        assertEquals("haskellDebugAdapter", HaskellDebugAdapterDescriptor.SERVER_ID)
    }

    @Test
    fun testIsHaskellDebuggableFile() {
        // Code-driven debuggability replaces the language/file-name-pattern
        // mappings (which caused LSP-registry "not available" warnings).
        assertTrue(isHaskellDebuggableFile(LightVirtualFile("Main.hs")))
        assertTrue(isHaskellDebuggableFile(LightVirtualFile("Main.lhs")))
        assertTrue(isHaskellDebuggableFile(LightVirtualFile("MAIN.HS")))
        assertFalse(isHaskellDebuggableFile(LightVirtualFile("Main.txt")))
        assertFalse(isHaskellDebuggableFile(LightVirtualFile("Makefile")))
    }

    @Test
    fun testIsHdbAvailableForProject() {
        assertTrue(isHdbAvailableForProject(project) { _, _ -> true })
        assertFalse(isHdbAvailableForProject(project) { _, _ -> false })
    }

    @Test
    fun testPrepareConfigurationSetsProjectRootAsWorkingDirectory() {
        val definition = DebugAdapterManager.getInstance()
            .getDebugAdapterServerById(HaskellDebugAdapterDescriptor.SERVER_ID)
        assertNotNull(definition)
        val factory = definition.factory
        assertTrue(factory is HaskellDebugAdapterDescriptorFactory)

        val dapType = ConfigurationType.CONFIGURATION_TYPE_EP.extensionList
            .first { it.javaClass.simpleName == "DAPConfigurationType" }
        val config = dapType.configurationFactories[0].createTemplateConfiguration(project) as DAPRunConfiguration
        config.workingDirectory = ""

        val file = LightVirtualFile("Main.hs")
        assertTrue(factory.prepareConfiguration(config, file, project))

        val expectedRoot = project.basePath?.takeIf { it.isNotBlank() }
            ?: project.guessProjectDir()?.path
        assertNotNull(expectedRoot)
        assertEquals(expectedRoot, config.workingDirectory)
    }

    @Test
    fun testPrepareConfigurationPreservesExistingWorkingDirectory() {
        val definition = DebugAdapterManager.getInstance()
            .getDebugAdapterServerById(HaskellDebugAdapterDescriptor.SERVER_ID)
        assertNotNull(definition)
        val factory = definition.factory

        val dapType = ConfigurationType.CONFIGURATION_TYPE_EP.extensionList
            .first { it.javaClass.simpleName == "DAPConfigurationType" }
        val config = dapType.configurationFactories[0].createTemplateConfiguration(project) as DAPRunConfiguration
        config.workingDirectory = "/custom/workdir"

        val file = LightVirtualFile("Main.hs")
        assertTrue(factory.prepareConfiguration(config, file, project))
        assertEquals("/custom/workdir", config.workingDirectory)
    }
}
