package boo.fox.haskelllsp.hpack

import com.intellij.codeInsight.daemon.impl.HighlightInfo
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@TestApplication
class HpackSemanticAnnotatorTest {
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private fun highlight(text: String, vararg files: Pair<String, String>): List<HighlightInfo> {
        for ((path, content) in files) {
            myFixture.addFileToProject(path, content)
        }
        myFixture.configureByText("package.yaml", text)
        return myFixture.doHighlighting()
    }

    private fun messages(infos: List<HighlightInfo>): List<String> =
        infos.filter { !it.description.isNullOrBlank() }.map { it.description }

    @Test
    fun `valid package yaml produces no diagnostics`() {
        val text = """
            name: demo
            version: 0.1.0
            license: BSD3
            license-file: LICENSE
            extra-source-files:
              - README.md
            data-files:
              - data/*.txt
            dependencies:
              - base >=4.14 && <5
            default-extensions:
              - OverloadedStrings
            flags:
              with-pg:
                manual: true
                default: false
            library:
              source-dirs: src
              exposed-modules:
                - Demo
                - Demo.Util
              other-modules: []
              dependencies: [base]
              when:
                - condition: flag(with-pg)
                  then:
                    ghc-options: -Wall
            executables:
              demo:
                source-dirs: app
                main: Main.hs
                other-modules: []
                dependencies: base
        """.trimIndent()
        val infos = highlight(
            text,
            "LICENSE" to "license",
            "README.md" to "readme",
            "data/a.txt" to "a",
            "src/Demo.hs" to "module Demo where",
            "src/Demo/Util.hs" to "module Demo.Util where",
            "app/Main.hs" to "module Main where\nmain = pure ()",
        )
        assertEquals(emptyList(), messages(infos))
    }

    @Test
    fun `reports unknown and duplicate keys`() {
        val text = """
            name: demo
            unknown-key: 1
            name: duplicate
        """.trimIndent()
        val messages = messages(highlight(text))
        assertTrue(messages.any { it.contains("Unknown key 'unknown-key'") }, messages.toString())
        assertTrue(messages.any { it.contains("Duplicate key 'name'") }, messages.toString())
    }

    @Test
    fun `reports wrong value kinds`() {
        val text = """
            name: [demo]
            library: []
            flags:
              foo: not-a-mapping
        """.trimIndent()
        val messages = messages(highlight(text))
        assertTrue(messages.any { it.contains("Expected scalar for key 'name'") }, messages.toString())
        assertTrue(messages.any { it.contains("Expected mapping for key 'library'") }, messages.toString())
        assertTrue(messages.any { it.contains("Expected a mapping for section 'foo'") }, messages.toString())
    }

    @Test
    fun `warns about missing package name`() {
        val messages = messages(highlight("version: 1.0\n"))
        assertTrue(messages.any { it.contains("Missing required field 'name'") }, messages.toString())
    }

    @Test
    fun `validates booleans dependencies and extensions`() {
        val text = """
            name: demo
            dependencies:
              - !!!
            default-extensions:
              - NotARealExtension
            flags:
              foo:
                manual: maybe
                default: true
        """.trimIndent()
        val messages = messages(highlight(text))
        assertTrue(messages.any { it.contains("Invalid dependency name") }, messages.toString())
        assertTrue(messages.any { it.contains("Unknown GHC extension: NotARealExtension") }, messages.toString())
        assertTrue(messages.any { it.contains("Expected a boolean value") }, messages.toString())
    }

    @Test
    fun `validates when blocks`() {
        val text = """
            name: demo
            library:
              when:
                - condition: flag(with-pg)
                  then:
                    ghc-options: -Wall
                - condition: flag(
                  then:
                    ghc-options: -Wall
                - condition: flag(foo)
        """.trimIndent()
        val messages = messages(highlight(text))
        assertTrue(messages.any { it.contains("Unbalanced parentheses in condition") }, messages.toString())
        assertTrue(messages.any { it.contains("Missing required field 'then'") }, messages.toString())
    }

    @Test
    fun `rejects main in library`() {
        val messages = messages(
            highlight(
                "name: demo\nlibrary:\n  main: Main.hs\n",
                "Main.hs" to "module Main where",
            )
        )
        assertTrue(messages.any { it.contains("'main' is not allowed in library sections") }, messages.toString())
    }

    @Test
    fun `rejects tab indentation`() {
        val messages = messages(highlight("name: demo\nlibrary:\n\tsource-dirs: src\n"))
        assertTrue(messages.any { it.contains("Tabs are not allowed") }, messages.toString())
    }

    @Test
    fun `reports unclosed flow brackets`() {
        val messages = messages(highlight("name: demo\nlibrary:\n  exposed-modules: [Demo\n"))
        assertTrue(messages.any { it.contains("Unclosed flow bracket") }, messages.toString())
    }

    @Test
    fun `reports parser errors`() {
        val messages = messages(highlight("name demo\n"))
        assertTrue(messages.any { it.contains("Expected a mapping entry") }, messages.toString())
    }

    @Test
    fun `checks existing and missing file and directory elements`() {
        val text = """
            name: demo
            library:
              source-dirs: src
              exposed-modules: Demo
              other-modules: Missing.Module
              dependencies: base
            executables:
              app:
                source-dirs: app
                main: Main.hs
        """.trimIndent()
        val infos = highlight(
            text,
            "src/Demo.hs" to "module Demo where",
            "app/Main.hs" to "module Main where\nmain = pure ()",
        )
        val messages = messages(infos)
        assertTrue(messages.any { it.contains("Module not found: Missing.Module") }, messages.toString())
        assertTrue(messages.none { it.contains("Module not found: Demo") }, messages.toString())
    }

    @Test
    fun `reports missing directory`() {
        val missingMessages = messages(
            highlight(
                "name: demo\nlibrary:\n  source-dirs: nope\n  exposed-modules: Demo\n",
            )
        )
        assertTrue(missingMessages.any { it.contains("Directory not found: nope") }, missingMessages.toString())
    }

    @Test
    fun `resolves main relative to source dirs`() {
        val infos = highlight(
            """
            name: demo
            executables:
              app:
                source-dirs: app
                main: Main.hs
            data-files:
              - data/*.txt
            """.trimIndent(),
            "app/Main.hs" to "module Main where\nmain = pure ()",
            "data/a.txt" to "a",
        )
        assertEquals(emptyList(), messages(infos))
    }

    @Test
    fun `warns when glob matches no files`() {
        val missing = messages(
            highlight(
                "name: demo\ndata-files:\n  - data/*.missing\n",
                "data/a.txt" to "a",
            )
        )
        assertTrue(missing.any { it.contains("No files match pattern: data/*.missing") }, missing.toString())
    }

    @Test
    fun `reports directory where file expected`() {
        val wrongKind = messages(
            highlight(
                "name: demo\nlicense-file: src\n",
                "src/A.hs" to "module A where",
            )
        )
        assertTrue(wrongKind.any { it.contains("Expected a file, but found a directory: src") }, wrongKind.toString())
    }

    @Test
    fun `reports missing main file`() {
        val messages = messages(
            highlight(
                "name: demo\nexecutables:\n  app:\n    source-dirs: app\n    main: Main.hs\n",
                "app/Other.hs" to "module Other where",
            )
        )
        assertTrue(messages.any { it.contains("Main file not found: Main.hs") }, messages.toString())
    }

    @Test
    fun `checks severity of unknown keys versus errors`() {
        val infos = highlight("name: demo\nfoo: bar\n")
        val unknown = infos.first { it.description?.contains("Unknown key 'foo'") == true }
        assertEquals(HighlightSeverity.WARNING, unknown.severity)
    }
}
