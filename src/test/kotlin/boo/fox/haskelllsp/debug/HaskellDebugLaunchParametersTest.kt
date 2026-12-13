package boo.fox.haskelllsp.debug

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HaskellDebugLaunchParametersTest {

    @Test
    fun testBuildParametersDefaults() {
        val params = HaskellDebugLaunchParameters.buildParameters(
            file = "/home/user/proj/app/Main.hs",
            workspaceFolder = "/home/user/proj"
        )
        assertEquals("/home/user/proj", params["projectRoot"])
        assertEquals("app/Main.hs", params["entryFile"])
        assertEquals("main", params["entryPoint"])
        assertEquals(emptyList<String>(), params["entryArgs"])
        assertEquals(emptyList<String>(), params["extraGhcArgs"])
    }

    @Test
    fun testBuildParametersOutsideWorkspaceUsesAbsoluteEntryFile() {
        val params = HaskellDebugLaunchParameters.buildParameters(
            file = "/elsewhere/Main.hs",
            workspaceFolder = "/home/user/proj"
        )
        assertEquals("/elsewhere/Main.hs", params["entryFile"])
    }

    @Test
    fun testBuildParametersWindowsPaths() {
        val params = HaskellDebugLaunchParameters.buildParameters(
            file = "C:\\Users\\user\\proj\\app\\Main.hs",
            workspaceFolder = "C:\\Users\\user\\proj"
        )
        assertEquals("app/Main.hs", params["entryFile"])
    }

    @Test
    fun testRelativizeEntryFile() {
        assertEquals(
            "Main.hs",
            HaskellDebugLaunchParameters.relativizeEntryFile("/proj/Main.hs", "/proj")
        )
        assertEquals(
            "Main.hs",
            HaskellDebugLaunchParameters.relativizeEntryFile("/proj/Main.hs", "/proj/")
        )
        assertEquals(
            "/other/Main.hs",
            HaskellDebugLaunchParameters.relativizeEntryFile("/other/Main.hs", "/proj")
        )
        // A sibling directory sharing a string prefix must not be relativized.
        assertEquals(
            "/proj2/Main.hs",
            HaskellDebugLaunchParameters.relativizeEntryFile("/proj2/Main.hs", "/proj")
        )
        assertEquals(
            "",
            HaskellDebugLaunchParameters.relativizeEntryFile("", "/proj")
        )
    }

    @Test
    fun testLaunchJsonRoundTrip() {
        val json = HaskellDebugLaunchParameters.buildLaunchJson(
            entryPoint = "runApp",
            entryArgs = listOf("--verbose", "hello world"),
            extraGhcArgs = listOf("-O0", "-fdebugger")
        )
        assertTrue(json.contains(HaskellDebugLaunchParameters.WORKSPACE_FOLDER_PLACEHOLDER))
        assertTrue(json.contains(HaskellDebugLaunchParameters.FILE_PLACEHOLDER))

        val parsed = HaskellDebugLaunchParameters.parseLaunchJson(json)
        assertEquals("runApp", parsed.entryPoint)
        assertEquals(listOf("--verbose", "hello world"), parsed.entryArgs)
        assertEquals(listOf("-O0", "-fdebugger"), parsed.extraGhcArgs)
    }

    @Test
    fun testLaunchJsonEscapingRoundTrip() {
        val tricky = listOf("C:\\path\\with \"quotes\"")
        val json = HaskellDebugLaunchParameters.buildLaunchJson(entryArgs = tricky)
        val parsed = HaskellDebugLaunchParameters.parseLaunchJson(json)
        assertEquals(tricky, parsed.entryArgs)
    }

    @Test
    fun testParseLaunchJsonDefaults() {
        val parsed = HaskellDebugLaunchParameters.parseLaunchJson(null)
        assertEquals("main", parsed.entryPoint)
        assertTrue(parsed.entryArgs.isEmpty())
        assertTrue(parsed.extraGhcArgs.isEmpty())

        val blank = HaskellDebugLaunchParameters.parseLaunchJson("{}")
        assertEquals("main", blank.entryPoint)
    }

    @Test
    fun testDefaultLaunchJsonParsesToDefaults() {
        val parsed = HaskellDebugLaunchParameters.parseLaunchJson(
            HaskellDebugLaunchParameters.DEFAULT_LAUNCH_JSON
        )
        assertEquals("main", parsed.entryPoint)
        assertTrue(parsed.entryArgs.isEmpty())
        assertTrue(parsed.extraGhcArgs.isEmpty())
    }
}
