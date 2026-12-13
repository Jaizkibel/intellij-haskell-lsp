package boo.fox.haskelllsp.debug

import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.junit5.TestApplication
import com.redhat.devtools.lsp4ij.dap.DebugMode
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class HaskellDebugAdapterDescriptorFactoryTest {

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
}
