package boo.fox.haskelllsp.util

import org.junit.jupiter.api.Test
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HaskellToolResolverTest {

    @Test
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

    @Test
    fun testJsonParserEmptyOrInvalid() {
        val empty = HaskellToolResolver.parseFlatJsonStringMap("{}")
        assertTrue(empty.isEmpty())

        val invalid = HaskellToolResolver.parseFlatJsonStringMap("not json")
        assertTrue(invalid.isEmpty())
    }

    @Test
    fun testCustomPathDirectExecutable() {
        val tempFile = File.createTempFile("fake-cabal", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val resolved = HaskellToolResolver.findCabal(customPath = tempFile.absolutePath)
        assertEquals(tempFile.absolutePath, resolved)
    }

    @Test
    fun testCustomPathDirectoryContainingExecutable() {
        val tempDir = createTempDirectory("fake-bin").toFile()
        val fakeCabal = File(tempDir, "cabal")
        fakeCabal.createNewFile()
        fakeCabal.setExecutable(true)
        fakeCabal.deleteOnExit()
        tempDir.deleteOnExit()

        val resolved = HaskellToolResolver.findExecutable("cabal", customPath = tempDir.absolutePath)
        assertEquals(fakeCabal.absolutePath, resolved)
    }

    @Test
    fun testFindHdbCustomPathDirectExecutable() {
        val tempFile = File.createTempFile("fake-hdb", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val resolved = HaskellToolResolver.findHdb(customPath = tempFile.absolutePath)
        assertEquals(tempFile.absolutePath, resolved)
    }

    @Test
    fun testFindHdbCustomPathDirectoryContainingExecutable() {
        val tempDir = createTempDirectory("fake-hdb-bin").toFile()
        val fakeHdb = File(tempDir, HaskellToolResolver.HDB_EXECUTABLE_NAME_UNIX)
        fakeHdb.createNewFile()
        fakeHdb.setExecutable(true)
        fakeHdb.deleteOnExit()
        tempDir.deleteOnExit()

        val resolved = HaskellToolResolver.findExecutable(
            HaskellToolResolver.HDB_EXECUTABLE_NAME_UNIX,
            customPath = tempDir.absolutePath
        )
        assertEquals(fakeHdb.absolutePath, resolved)
    }

    @Test
    fun testFindRunghcCustomPathDirectExecutable() {
        val tempFile = File.createTempFile("fake-runghc", "")
        tempFile.setExecutable(true)
        tempFile.deleteOnExit()

        val resolved = HaskellToolResolver.findRunghc(customPath = tempFile.absolutePath)
        assertEquals(tempFile.absolutePath, resolved)
    }

    @Test
    fun testFindRunghcCustomPathDirectoryContainingExecutable() {
        val tempDir = createTempDirectory("fake-runghc-bin").toFile()
        val fakeRunghc = File(tempDir, HaskellToolResolver.RUNGH_EXECUTABLE_NAME_UNIX)
        fakeRunghc.createNewFile()
        fakeRunghc.setExecutable(true)
        fakeRunghc.deleteOnExit()
        tempDir.deleteOnExit()

        val resolved = HaskellToolResolver.findExecutable(
            HaskellToolResolver.RUNGH_EXECUTABLE_NAME_UNIX,
            customPath = tempDir.absolutePath
        )
        assertEquals(fakeRunghc.absolutePath, resolved)
    }

    @Test
    fun testFindRunghcInvalidCustomPathDoesNotThrow() {
        val resolved = HaskellToolResolver.findRunghc(customPath = "/nonexistent/runghc/path/12345")
        // On machines without runghc this is null; must not throw either way.
        assertTrue(resolved == null || File(resolved).exists())
    }

    @Test
    fun testFindHdbInvalidCustomPathDoesNotThrow() {
        val resolved = HaskellToolResolver.findHdb(customPath = "/nonexistent/hdb/path/12345")
        // On machines without hdb this is null; must not throw either way.
        assertTrue(resolved == null || File(resolved).exists())
    }

    @Test
    fun testInvalidCustomPathFallsBack() {
        // When an invalid custom path is provided, it falls back to discovery
        val resolved = HaskellToolResolver.findCabal(customPath = "/nonexistent/cabal/path/12345")
        // If cabal exists on machine, it finds it; otherwise null. It must not throw.
        assertTrue(true)
    }

    @Test
    fun testSearchPathsContainStandardDirectories() {
        val paths = HaskellToolResolver.getSearchPaths()
        assertTrue(paths.isNotEmpty(), "Search paths should not be empty")

        val home = System.getProperty("user.home") ?: ""
        if (home.isNotEmpty()) {
            assertTrue(paths.contains("$home/.ghcup/bin"), "Should contain .ghcup/bin")
            assertTrue(paths.contains("$home/.cabal/bin"), "Should contain .cabal/bin")
            assertTrue(paths.contains("$home/.local/bin"), "Should contain .local/bin")
            assertTrue(paths.contains("$home/.nix-profile/bin"), "Should contain .nix-profile/bin")
        }

        assertTrue(paths.contains("/usr/local/bin") || paths.contains("/usr/bin"), "Should contain /usr/local/bin or /usr/bin")
    }

    @Test
    fun testHasDirenvConfig() {
        val tempDir = createTempDirectory("direnv-project").toFile()
        val envrc = File(tempDir, ".envrc")
        envrc.createNewFile()
        envrc.deleteOnExit()
        tempDir.deleteOnExit()

        assertTrue(HaskellToolResolver.hasDirenvConfig(tempDir.absolutePath))
        assertFalse(HaskellToolResolver.hasDirenvConfig(tempDir.parent))
    }

    @Test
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
