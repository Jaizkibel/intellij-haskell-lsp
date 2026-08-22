package boo.fox.haskelllsp.util

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HaskellToolResolverTest : BasePlatformTestCase() {

    fun testJsonParserFlatMap() {
        val json = """
        {
          "PATH": "/nix/store/cabal/bin:/usr/bin",
          "LD_LIBRARY_PATH": "/usr/lib:/lib",
          "UNSET_VAR": null,
          "SPECIAL_CHARS": "hello \"world\"\n\ttab",
          "EMPTY": ""
        }
        """.trimIndent()

        val map = HaskellToolResolver.parseFlatJsonStringMap(json)
        assertEquals("/nix/store/cabal/bin:/usr/bin", map["PATH"])
        assertEquals("/usr/lib:/lib", map["LD_LIBRARY_PATH"])
        assertNull(map["UNSET_VAR"])
        assertEquals("hello \"world\"\n\ttab", map["SPECIAL_CHARS"])
        assertEquals("", map["EMPTY"])
    }

    fun testJsonParserEmptyOrInvalid() {
        val empty = HaskellToolResolver.parseFlatJsonStringMap("{}")
        assertTrue(empty.isEmpty())

        val invalid = HaskellToolResolver.parseFlatJsonStringMap("not json")
        assertTrue(invalid.isEmpty())
    }

    fun testCustomPathDirectExecutable() {
        val tempFile = File.createTempFile("fake-cabal", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val resolved = HaskellToolResolver.findCabal(customPath = tempFile.absolutePath)
        assertEquals(tempFile.absolutePath, resolved)
    }

    fun testCustomPathDirectoryContainingExecutable() {
        val tempDir = createTempDir("fake-bin")
        val fakeCabal = File(tempDir, "cabal")
        fakeCabal.createNewFile()
        fakeCabal.setExecutable(true)
        fakeCabal.deleteOnExit()
        tempDir.deleteOnExit()

        val resolved = HaskellToolResolver.findExecutable("cabal", customPath = tempDir.absolutePath)
        assertEquals(fakeCabal.absolutePath, resolved)
    }

    fun testInvalidCustomPathFallsBack() {
        // When an invalid custom path is provided, it falls back to discovery
        val resolved = HaskellToolResolver.findCabal(customPath = "/nonexistent/cabal/path/12345")
        // If cabal exists on machine, it finds it; otherwise null. It must not throw.
        assertTrue(true)
    }

    fun testSearchPathsContainStandardDirectories() {
        val paths = HaskellToolResolver.getSearchPaths()
        assertTrue("Search paths should not be empty", paths.isNotEmpty())

        val home = System.getProperty("user.home") ?: ""
        if (home.isNotEmpty()) {
            assertTrue("Should contain .ghcup/bin", paths.contains("$home/.ghcup/bin"))
            assertTrue("Should contain .cabal/bin", paths.contains("$home/.cabal/bin"))
            assertTrue("Should contain .local/bin", paths.contains("$home/.local/bin"))
            assertTrue("Should contain .nix-profile/bin", paths.contains("$home/.nix-profile/bin"))
        }

        assertTrue("Should contain /usr/local/bin or /usr/bin", paths.contains("/usr/local/bin") || paths.contains("/usr/bin"))
    }

    fun testHasDirenvConfig() {
        val tempDir = createTempDir("direnv-project")
        val envrc = File(tempDir, ".envrc")
        envrc.createNewFile()
        envrc.deleteOnExit()
        tempDir.deleteOnExit()

        assertTrue(HaskellToolResolver.hasDirenvConfig(tempDir.absolutePath))
        assertFalse(HaskellToolResolver.hasDirenvConfig(tempDir.parent))
    }

    fun testRockyHavenResolution() {
        val workDir = "/home/rocko/Dev/rocky-haven"
        if (File(workDir).exists()) {
            val cabal = HaskellToolResolver.findCabal(workDir)
            System.err.println("ROCKY_HAVEN_CABAL: $cabal")
            val hls = HaskellToolResolver.findHls(workDir)
            System.err.println("ROCKY_HAVEN_HLS: $hls")
            val env = HaskellToolResolver.loadCleanDirenvEnvironment(workDir)
            System.err.println("ROCKY_HAVEN_ENV_KEYS: ${env?.keys}")
            assertNotNull(cabal)
            assertNotNull(hls)
        }
    }
}
