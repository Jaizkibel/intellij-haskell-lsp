package boo.fox.haskelllsp.project

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HaskellProjectGeneratorTest {

    @Test
    fun `test generate executable project without nix flake`() {
        val tempDir = Files.createTempDirectory("haskell-test-exec").toFile()
        try {
            val config = HaskellProjectConfig(
                name = "test-app",
                projectType = HaskellProjectType.EXECUTABLE,
                languageEdition = HaskellLanguageEdition.GHC2021,
                includeTests = false,
                addNixFlake = false
            )

            val created = HaskellProjectGenerator.generateProject(tempDir, config)

            val cabalFile = File(tempDir, "test-app.cabal")
            assertTrue(cabalFile.exists())
            val cabalContent = cabalFile.readText()
            assertTrue(cabalContent.contains("name:               test-app"))
            assertTrue(cabalContent.contains("executable test-app"))
            assertTrue(cabalContent.contains("hs-source-dirs:   app"))
            assertTrue(cabalContent.contains("default-language: GHC2021"))
            assertFalse(cabalContent.contains("library"))
            assertFalse(cabalContent.contains("test-suite"))

            val mainFile = File(tempDir, "app/Main.hs")
            assertTrue(mainFile.exists())
            assertTrue(mainFile.readText().contains("module Main where"))
            assertTrue(mainFile.readText().contains("putStrLn \"Hello, Haskell!\""))

            val cabalProjectFile = File(tempDir, "cabal.project")
            assertTrue(cabalProjectFile.exists())
            assertEquals("packages: .\n", cabalProjectFile.readText())

            val gitignoreFile = File(tempDir, ".gitignore")
            assertTrue(gitignoreFile.exists())
            assertTrue(gitignoreFile.readText().contains("dist-newstyle/"))

            val licenseFile = File(tempDir, "LICENSE")
            assertTrue(licenseFile.exists())

            val changelogFile = File(tempDir, "CHANGELOG.md")
            assertTrue(changelogFile.exists())

            assertFalse(File(tempDir, "flake.nix").exists())
            assertFalse(File(tempDir, ".envrc").exists())
            assertFalse(File(tempDir, "src").exists())
            assertFalse(File(tempDir, "test").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test generate library project with tests and nix flake and direnv`() {
        val tempDir = Files.createTempDirectory("haskell-test-lib").toFile()
        try {
            val config = HaskellProjectConfig(
                name = "my-awesome-lib",
                projectType = HaskellProjectType.LIBRARY,
                languageEdition = HaskellLanguageEdition.GHC2024,
                includeTests = true,
                addNixFlake = true,
                addDirenv = true
            )

            val created = HaskellProjectGenerator.generateProject(tempDir, config)

            val cabalFile = File(tempDir, "my-awesome-lib.cabal")
            assertTrue(cabalFile.exists())
            val cabalContent = cabalFile.readText()
            assertTrue(cabalContent.contains("name:               my-awesome-lib"))
            assertTrue(cabalContent.contains("library"))
            assertTrue(cabalContent.contains("exposed-modules:  MyAwesomeLib"))
            assertTrue(cabalContent.contains("hs-source-dirs:   src"))
            assertTrue(cabalContent.contains("default-language: GHC2024"))
            assertTrue(cabalContent.contains("test-suite my-awesome-lib-test"))
            assertFalse(cabalContent.contains("executable my-awesome-lib"))

            val libFile = File(tempDir, "src/MyAwesomeLib.hs")
            assertTrue(libFile.exists())
            val libContent = libFile.readText()
            assertTrue(libContent.contains("module MyAwesomeLib (myAwesomeLibFunc) where"))

            val testFile = File(tempDir, "test/Main.hs")
            assertTrue(testFile.exists())

            val flakeFile = File(tempDir, "flake.nix")
            assertTrue(flakeFile.exists())
            val flakeContent = flakeFile.readText()
            assertTrue(flakeContent.contains("description = \"my-awesome-lib development environment\";"))
            assertTrue(flakeContent.contains("hspkgs.ghc"))
            assertTrue(flakeContent.contains("hspkgs.cabal-install"))
            assertTrue(flakeContent.contains("hspkgs.haskell-language-server"))

            val envrcFile = File(tempDir, ".envrc")
            assertTrue(envrcFile.exists())
            assertEquals("use flake\n", envrcFile.readText())

            assertFalse(File(tempDir, "app").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `test generate executable and library project with nix flake without direnv`() {
        val tempDir = Files.createTempDirectory("haskell-test-both").toFile()
        try {
            val config = HaskellProjectConfig(
                name = "full-proj",
                projectType = HaskellProjectType.EXECUTABLE_AND_LIBRARY,
                languageEdition = HaskellLanguageEdition.HASKELL2010,
                includeTests = true,
                addNixFlake = true,
                addDirenv = false
            )

            val created = HaskellProjectGenerator.generateProject(tempDir, config)

            val cabalFile = File(tempDir, "full-proj.cabal")
            assertTrue(cabalFile.exists())
            val cabalContent = cabalFile.readText()
            assertTrue(cabalContent.contains("name:               full-proj"))
            assertTrue(cabalContent.contains("library"))
            assertTrue(cabalContent.contains("executable full-proj"))
            assertTrue(cabalContent.contains("test-suite full-proj-test"))
            assertTrue(cabalContent.contains("default-language: Haskell2010"))

            val mainFile = File(tempDir, "app/Main.hs")
            assertTrue(mainFile.exists())
            val mainContent = mainFile.readText()
            assertTrue(mainContent.contains("import qualified FullProj"))
            assertTrue(mainContent.contains("FullProj.fullProjFunc"))

            val libFile = File(tempDir, "src/FullProj.hs")
            assertTrue(libFile.exists())

            val testFile = File(tempDir, "test/Main.hs")
            assertTrue(testFile.exists())

            val flakeFile = File(tempDir, "flake.nix")
            assertTrue(flakeFile.exists())

            assertFalse(File(tempDir, ".envrc").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
