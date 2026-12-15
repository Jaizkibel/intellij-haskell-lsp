package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.util.HaskellToolResolver
import com.intellij.openapi.diagnostic.logger
import java.io.File
import java.nio.file.Files
import java.time.Year
import java.util.concurrent.TimeUnit

object HaskellProjectGenerator {
    private val LOG = logger<HaskellProjectGenerator>()
    private const val HPACK_TIMEOUT_SECONDS = 30L

    fun generateProject(targetDir: File, config: HaskellProjectConfig): List<File> {
        val createdFiles = mutableListOf<File>()

        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }

        // 1. <package-name>.cabal
        val cabalFile = File(targetDir, config.cabalFileName)
        writeFile(cabalFile, generateCabal(config))
        createdFiles.add(cabalFile)

        // 1b. package.yaml (hpack)
        if (config.useHpack) {
            val packageYamlFile = File(targetDir, "package.yaml")
            writeFile(packageYamlFile, generatePackageYaml(config))
            createdFiles.add(packageYamlFile)
        }

        // 2. cabal.project
        val cabalProjectFile = File(targetDir, "cabal.project")
        writeFile(cabalProjectFile, generateCabalProject())
        createdFiles.add(cabalProjectFile)

        // 3. LICENSE
        val licenseFile = File(targetDir, "LICENSE")
        writeFile(licenseFile, generateLicense(config))
        createdFiles.add(licenseFile)

        // 4. CHANGELOG.md
        val changelogFile = File(targetDir, "CHANGELOG.md")
        writeFile(changelogFile, generateChangelog(config))
        createdFiles.add(changelogFile)

        // 5. .gitignore
        val gitignoreFile = File(targetDir, ".gitignore")
        writeFile(gitignoreFile, generateGitignore())
        createdFiles.add(gitignoreFile)

        // 6. Source files based on project type
        when (config.projectType) {
            HaskellProjectType.EXECUTABLE -> {
                val appDir = File(targetDir, "app")
                appDir.mkdirs()
                val mainFile = File(appDir, "Main.hs")
                writeFile(mainFile, generateMainHs(config))
                createdFiles.add(mainFile)
            }
            HaskellProjectType.LIBRARY -> {
                val srcDir = File(targetDir, "src")
                srcDir.mkdirs()
                val libFile = File(srcDir, "${config.moduleName}.hs")
                writeFile(libFile, generateLibHs(config))
                createdFiles.add(libFile)
            }
            HaskellProjectType.EXECUTABLE_AND_LIBRARY -> {
                val srcDir = File(targetDir, "src")
                srcDir.mkdirs()
                val libFile = File(srcDir, "${config.moduleName}.hs")
                writeFile(libFile, generateLibHs(config))
                createdFiles.add(libFile)

                val appDir = File(targetDir, "app")
                appDir.mkdirs()
                val mainFile = File(appDir, "Main.hs")
                writeFile(mainFile, generateMainHs(config))
                createdFiles.add(mainFile)
            }
        }

        // 7. Test suite if requested
        if (config.includeTests && config.projectType != HaskellProjectType.EXECUTABLE) {
            val testDir = File(targetDir, "test")
            testDir.mkdirs()
            val testFile = File(testDir, "Main.hs")
            writeFile(testFile, generateTestMainHs(config))
            createdFiles.add(testFile)
        } else if (config.includeTests && config.projectType == HaskellProjectType.EXECUTABLE) {
            val testDir = File(targetDir, "test")
            testDir.mkdirs()
            val testFile = File(testDir, "Main.hs")
            writeFile(testFile, generateTestMainHs(config))
            createdFiles.add(testFile)
        }

        // 8. Nix flake if requested
        if (config.addNixFlake) {
            val flakeFile = File(targetDir, "flake.nix")
            writeFile(flakeFile, generateFlakeNix(config))
            createdFiles.add(flakeFile)

            if (config.addDirenv) {
                val envrcFile = File(targetDir, ".envrc")
                writeFile(envrcFile, generateEnvrc())
                createdFiles.add(envrcFile)
            }
        }

        if (config.useHpack) {
            runHpack(targetDir)
        }

        return createdFiles
    }

    internal fun runHpack(targetDir: File): Boolean {
        val hpack = HaskellToolResolver.findHpack(targetDir.absolutePath) ?: return false
        return try {
            val process = ProcessBuilder(hpack, "--force")
                .directory(targetDir)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(HPACK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                LOG.debug("hpack timed out in ${targetDir.absolutePath}")
                return false
            }
            if (process.exitValue() != 0) {
                val output = process.inputStream.bufferedReader().use { it.readText() }
                LOG.debug("hpack failed in ${targetDir.absolutePath}: $output")
                false
            } else {
                true
            }
        } catch (e: Exception) {
            LOG.debug("Failed to run hpack in ${targetDir.absolutePath}", e)
            false
        }
    }

    private fun writeFile(file: File, content: String) {
        file.parentFile?.mkdirs()
        Files.writeString(file.toPath(), content)
    }

    fun generateCabal(config: HaskellProjectConfig): String {
        val pkg = config.cabalPackageName
        val mod = config.moduleName
        val edition = config.languageEdition.displayName

        val sb = StringBuilder()
        sb.appendLine("cabal-version:      3.0")
        sb.appendLine("name:               $pkg")
        sb.appendLine("version:            0.1.0.0")
        sb.appendLine("synopsis:           A new Haskell project")
        sb.appendLine("license:            BSD-3-Clause")
        sb.appendLine("license-file:       LICENSE")
        sb.appendLine("author:             ${config.author}")
        sb.appendLine("category:           Development")
        sb.appendLine("build-type:         Simple")
        sb.appendLine("extra-doc-files:    CHANGELOG.md")
        sb.appendLine()
        sb.appendLine("common warnings")
        sb.appendLine("    ghc-options: -Wall")
        sb.appendLine()

        when (config.projectType) {
            HaskellProjectType.EXECUTABLE -> {
                sb.appendLine("executable $pkg")
                sb.appendLine("    import:           warnings")
                sb.appendLine("    main-is:          Main.hs")
                sb.appendLine("    build-depends:    base >= 4.14 && < 5")
                sb.appendLine("    hs-source-dirs:   app")
                sb.appendLine("    default-language: $edition")
            }
            HaskellProjectType.LIBRARY -> {
                sb.appendLine("library")
                sb.appendLine("    import:           warnings")
                sb.appendLine("    exposed-modules:  $mod")
                sb.appendLine("    build-depends:    base >= 4.14 && < 5")
                sb.appendLine("    hs-source-dirs:   src")
                sb.appendLine("    default-language: $edition")
            }
            HaskellProjectType.EXECUTABLE_AND_LIBRARY -> {
                sb.appendLine("library")
                sb.appendLine("    import:           warnings")
                sb.appendLine("    exposed-modules:  $mod")
                sb.appendLine("    build-depends:    base >= 4.14 && < 5")
                sb.appendLine("    hs-source-dirs:   src")
                sb.appendLine("    default-language: $edition")
                sb.appendLine()
                sb.appendLine("executable $pkg")
                sb.appendLine("    import:           warnings")
                sb.appendLine("    main-is:          Main.hs")
                sb.appendLine("    build-depends:")
                sb.appendLine("        base >= 4.14 && < 5,")
                sb.appendLine("        $pkg")
                sb.appendLine("    hs-source-dirs:   app")
                sb.appendLine("    default-language: $edition")
            }
        }

        if (config.includeTests) {
            sb.appendLine()
            sb.appendLine("test-suite $pkg-test")
            sb.appendLine("    import:           warnings")
            sb.appendLine("    default-language: $edition")
            sb.appendLine("    type:             exitcode-stdio-1.0")
            sb.appendLine("    hs-source-dirs:   test")
            sb.appendLine("    main-is:          Main.hs")
            sb.appendLine("    build-depends:")
            if (config.projectType == HaskellProjectType.EXECUTABLE) {
                sb.appendLine("        base >= 4.14 && < 5")
            } else {
                sb.appendLine("        base >= 4.14 && < 5,")
                sb.appendLine("        $pkg")
            }
        }

        return sb.toString()
    }

    fun generatePackageYaml(config: HaskellProjectConfig): String {
        val pkg = config.cabalPackageName
        val mod = config.moduleName
        val edition = config.languageEdition.displayName

        val sb = StringBuilder()
        sb.appendLine("name: $pkg")
        sb.appendLine("version: 0.1.0.0")
        sb.appendLine("synopsis: A new Haskell project")
        sb.appendLine("license: BSD-3-Clause")
        sb.appendLine("license-file: LICENSE")
        sb.appendLine("author: ${config.author}")
        sb.appendLine("category: Development")
        sb.appendLine("extra-doc-files:")
        sb.appendLine("- CHANGELOG.md")
        sb.appendLine("ghc-options:")
        sb.appendLine("- -Wall")
        sb.appendLine("language: $edition")

        when (config.projectType) {
            HaskellProjectType.EXECUTABLE -> {
                sb.appendLine()
                sb.appendLine("executables:")
                sb.appendLine("  $pkg:")
                sb.appendLine("    main: Main.hs")
                sb.appendLine("    source-dirs: app")
                sb.appendLine("    dependencies:")
                sb.appendLine("    - base >= 4.14 && < 5")
            }
            HaskellProjectType.LIBRARY -> {
                sb.appendLine()
                sb.appendLine("library:")
                sb.appendLine("  source-dirs: src")
                sb.appendLine("  exposed-modules:")
                sb.appendLine("  - $mod")
                sb.appendLine("  dependencies:")
                sb.appendLine("  - base >= 4.14 && < 5")
            }
            HaskellProjectType.EXECUTABLE_AND_LIBRARY -> {
                sb.appendLine()
                sb.appendLine("library:")
                sb.appendLine("  source-dirs: src")
                sb.appendLine("  exposed-modules:")
                sb.appendLine("  - $mod")
                sb.appendLine("  dependencies:")
                sb.appendLine("  - base >= 4.14 && < 5")
                sb.appendLine()
                sb.appendLine("executables:")
                sb.appendLine("  $pkg:")
                sb.appendLine("    main: Main.hs")
                sb.appendLine("    source-dirs: app")
                sb.appendLine("    dependencies:")
                sb.appendLine("    - base >= 4.14 && < 5")
                sb.appendLine("    - $pkg")
            }
        }

        if (config.includeTests) {
            sb.appendLine()
            sb.appendLine("tests:")
            sb.appendLine("  $pkg-test:")
            sb.appendLine("    main: Main.hs")
            sb.appendLine("    source-dirs: test")
            sb.appendLine("    dependencies:")
            sb.appendLine("    - base >= 4.14 && < 5")
            if (config.projectType != HaskellProjectType.EXECUTABLE) {
                sb.appendLine("    - $pkg")
            }
        }

        return sb.toString()
    }

    fun generateCabalProject(): String = "packages: .\n"

    fun generateMainHs(config: HaskellProjectConfig): String {
        return when (config.projectType) {
            HaskellProjectType.EXECUTABLE_AND_LIBRARY -> """
                module Main where

                import qualified ${config.moduleName} (${config.moduleName.replaceFirstChar { it.lowercase() }}Func)

                main :: IO ()
                main = do
                  putStrLn "Hello, Haskell!"
                  ${config.moduleName}.${config.moduleName.replaceFirstChar { it.lowercase() }}Func
            """.trimIndent() + "\n"
            else -> """
                module Main where

                main :: IO ()
                main = putStrLn "Hello, Haskell!"
            """.trimIndent() + "\n"
        }
    }

    fun generateLibHs(config: HaskellProjectConfig): String {
        val funcName = config.moduleName.replaceFirstChar { it.lowercase() } + "Func"
        return """
            module ${config.moduleName} ($funcName) where

            $funcName :: IO ()
            $funcName = putStrLn "$funcName"
        """.trimIndent() + "\n"
    }

    fun generateTestMainHs(config: HaskellProjectConfig): String {
        return """
            module Main (main) where

            main :: IO ()
            main = putStrLn "Test suite not yet implemented."
        """.trimIndent() + "\n"
    }

    fun generateLicense(config: HaskellProjectConfig): String {
        val year = Year.now().value
        return """
            Copyright (c) $year, ${config.author}
            All rights reserved.

            Redistribution and use in source and binary forms, with or without
            modification, are permitted provided that the following conditions are met:

            1. Redistributions of source code must retain the above copyright notice, this
               list of conditions and the following disclaimer.

            2. Redistributions in binary form must reproduce the above copyright notice,
               this list of conditions and the following disclaimer in the documentation
               and/or other materials provided with the distribution.

            3. Neither the name of the copyright holder nor the names of its
               contributors may be used to endorse or promote products derived from
               this software without specific prior written permission.

            THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
            AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
            IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
            DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE
            FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL
            DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR
            SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER
            CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY,
            OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
            OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
        """.trimIndent() + "\n"
    }

    fun generateChangelog(config: HaskellProjectConfig): String {
        return """
            # Changelog for `${config.cabalPackageName}`

            ## 0.1.0.0

            - Initial release
        """.trimIndent() + "\n"
    }

    fun generateGitignore(): String {
        return """
            dist-newstyle/
            .direnv/
            *.o
            *.hi
            *.dyn_o
            *.dyn_hi
            .hls/
            .bsp/
        """.trimIndent() + "\n"
    }

    fun generateFlakeNix(config: HaskellProjectConfig): String {
        val pkg = config.cabalPackageName
        return """
            {
              description = "$pkg development environment";

              inputs = {
                nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
                flake-utils.url = "github:numtide/flake-utils";
              };

              outputs = { self, nixpkgs, flake-utils }:
                flake-utils.lib.eachDefaultSystem (system:
                  let
                    pkgs = nixpkgs.legacyPackages.${'$'}{system};
                    hspkgs = pkgs.haskellPackages;
                  in {
                    devShells.default = pkgs.mkShell {
                      name = "$pkg";

                      packages = [
                        hspkgs.ghc
                        hspkgs.cabal-install
                        hspkgs.haskell-language-server
                        ${if (config.useHpack) "hspkgs.hpack\n                        " else ""}pkgs.zlib
                      ];

                      shellHook = ''
                        echo "Haskell development environment loaded for $pkg"
                        echo "GHC: $(${'$'}(which ghc 2>/dev/null && ghc --numeric-version 2>/dev/null || echo 'not found'))"
                        echo "Cabal: $(${'$'}(which cabal 2>/dev/null && cabal --numeric-version 2>/dev/null || echo 'not found'))"
                      '';
                    };
                  });
            }
        """.trimIndent() + "\n"
    }

    fun generateEnvrc(): String = "use flake\n"
}
