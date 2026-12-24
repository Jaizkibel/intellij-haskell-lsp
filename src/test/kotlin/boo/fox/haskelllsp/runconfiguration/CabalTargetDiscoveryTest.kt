package boo.fox.haskelllsp.runconfiguration

import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertNull

@TestApplication
class CabalTargetDiscoveryTest {
    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun parsesAllComponentKindsIgnoringCommonStanzasAndConditionals() {
        val parsed = parseCabalFile(
            """
            -- executable commented-out
            name: demo-package
            cabal-version: 3.0

            library
              exposed-modules: Demo

            library helpers
              exposed-modules: Helpers

            foreign-library demo-ffi
              type: native-shared

            common shared
              ghc-options: -Wall

            executable demo-exe
              main-is: Main.hs
              if flag(extra)
                executable nested-not-a-target

            test-suite demo-spec
              type: exitcode-stdio-1.0

            benchmark demo-bench
              type: exitcode-stdio-1.0
            """.trimIndent(),
            fallbackPackageName = "fallback"
        )

        assertEquals("demo-package", parsed.packageName)
        assertEquals(
            listOf(
                CabalTarget("demo-package", "demo-package", CabalTargetKind.LIBRARY),
                CabalTarget("demo-package", "helpers", CabalTargetKind.LIBRARY),
                CabalTarget("demo-package", "demo-ffi", CabalTargetKind.FOREIGN_LIBRARY),
                CabalTarget("demo-package", "demo-exe", CabalTargetKind.EXECUTABLE),
                CabalTarget("demo-package", "demo-spec", CabalTargetKind.TEST_SUITE),
                CabalTarget("demo-package", "demo-bench", CabalTargetKind.BENCHMARK)
            ),
            parsed.targets
        )
    }

    @Test
    fun qualifiesOnlyTargetNamesThatCollideAcrossPackages() {
        val targets = CabalTargetDiscovery.buildCabalTargets(
            listOf(
                CabalTarget("package-a", "tool", CabalTargetKind.EXECUTABLE),
                CabalTarget("package-b", "tool", CabalTargetKind.EXECUTABLE),
                CabalTarget("package-a", "spec", CabalTargetKind.TEST_SUITE),
                CabalTarget("package-b", "spec", CabalTargetKind.TEST_SUITE),
                CabalTarget("package-a", "worker", CabalTargetKind.EXECUTABLE),
                CabalTarget("package-a", "unit", CabalTargetKind.TEST_SUITE)
            )
        )

        assertEquals(
            listOf("package-a:exe:tool", "package-b:exe:tool", "worker"),
            targets.executables
        )
        assertEquals(
            listOf("package-a:test:spec", "package-b:test:spec", "unit"),
            targets.testSuites
        )
    }

    @Test
    fun parsesPackagesAndOptionalPackagesFromCabalProject() {
        val specs = parseCabalProjectPackageSpecs(
            """
            -- project settings
            packages: ./package-a package-b,
              packages/*/*.cabal -- multiline field

            optional-packages: optional-package
            tests: True
            """.trimIndent()
        )

        assertEquals(
            listOf("./package-a", "package-b", "packages/*/*.cabal", "optional-package"),
            specs
        )
    }

    @Test
    fun mapsRunAndTestCommandsToTargetKinds() {
        assertEquals(CabalTargetKind.EXECUTABLE, cabalTargetKindForCommand("run"))
        assertEquals(CabalTargetKind.EXECUTABLE, cabalTargetKindForCommand("v2-run"))
        assertEquals(CabalTargetKind.TEST_SUITE, cabalTargetKindForCommand("test"))
        assertEquals(CabalTargetKind.TEST_SUITE, cabalTargetKindForCommand("v2-test"))
        assertNull(cabalTargetKindForCommand("bench"))
    }

    @Test
    fun discoversTargetsFromCabalProjectPackages() {
        writeFile(
            "cabal.project",
            """
            packages: packages/*/*.cabal package-b
            """.trimIndent()
        )
        writeFile(
            "packages/package-a/package-a.cabal",
            """
            name: package-a
            library
            executable shared
            test-suite spec
            """.trimIndent()
        )
        writeFile(
            "package-b/package-b.cabal",
            """
            name: package-b
            library shared
            executable shared
            test-suite spec
            """.trimIndent()
        )
        writeFile(
            "unlisted/unlisted.cabal",
            """
            name: unlisted
            executable should-not-appear
            """.trimIndent()
        )

        val targets = CabalTargetDiscovery.discover(project, tempDir.toString())

        assertEquals(
            listOf("package-a:exe:shared", "package-b:exe:shared"),
            targets.executables
        )
        assertEquals(
            listOf("package-a:test:spec", "package-b:test:spec"),
            targets.testSuites
        )
        assertEquals(
            listOf(
                "package-a:exe:shared", "package-a:lib:package-a", "package-a:test:spec",
                "package-b:exe:shared", "package-b:lib:shared", "package-b:test:spec"
            ),
            targets.components
        )
    }

    @Test
    fun fallsBackToScanningProjectRootAndSkipsBuildDirectories() {
        writeFile(
            "app/app.cabal",
            """
            name: app
            executable app-exe
            test-suite app-test
            """.trimIndent()
        )
        writeFile(
            "dist-newstyle/built.cabal",
            """
            name: built
            executable stale-exe
            """.trimIndent()
        )

        val targets = CabalTargetDiscovery.discover(project, tempDir.toString())

        assertEquals(listOf("app-exe"), targets.executables)
        assertEquals(listOf("app-test"), targets.testSuites)
    }

    @Test
    fun usesConfiguredWorkingDirectoryAsDiscoveryRoot() {
        writeFile(
            "package-a/package-a.cabal",
            """
            name: package-a
            executable a-exe
            """.trimIndent()
        )
        writeFile(
            "package-b/package-b.cabal",
            """
            name: package-b
            executable b-exe
            """.trimIndent()
        )

        val targets = CabalTargetDiscovery.discover(
            project,
            tempDir.resolve("package-a").toString()
        )

        assertEquals(listOf("a-exe"), targets.executables)
    }

    private fun writeFile(relativePath: String, content: String) {
        val file = tempDir.resolve(relativePath)
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
