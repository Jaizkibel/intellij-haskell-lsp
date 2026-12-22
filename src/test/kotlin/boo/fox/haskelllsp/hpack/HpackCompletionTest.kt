package boo.fox.haskelllsp.hpack

import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@TestApplication
class HpackCompletionTest {
    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private fun complete(text: String, vararg files: Pair<String, String>): List<String> {
        for ((path, content) in files) {
            myFixture.addFileToProject(path, content)
        }
        myFixture.configureByText("package.yaml", text)
        myFixture.completeBasic()
        return myFixture.lookupElementStrings ?: emptyList()
    }

    @Test
    fun `completes root keys`() {
        val strings = complete("name: demo\n<caret>")
        assertTrue("version" in strings, strings.toString())
        assertTrue("library" in strings, strings.toString())
        assertTrue("executables" in strings, strings.toString())
        assertFalse("name" in strings, "already present key should be filtered: $strings")
    }

    @Test
    fun `completes component keys`() {
        val strings = complete("name: demo\nexecutables:\n  app:\n    <caret>")
        assertTrue("main" in strings, strings.toString())
        assertTrue("source-dirs" in strings, strings.toString())
        assertTrue("dependencies" in strings, strings.toString())
        assertFalse("exposed-modules" in strings, strings.toString())
    }

    @Test
    fun `completes directories for source-dirs`() {
        val strings = complete(
            "name: demo\nexecutables:\n  app:\n    source-dirs: <caret>",
            "app/Main.hs" to "module Main where",
            "src/Lib.hs" to "module Lib where",
        )
        assertTrue("app" in strings, strings.toString())
        assertTrue("src" in strings, strings.toString())
    }

    @Test
    fun `completes directories in block sequence items`() {
        val strings = complete(
            "name: demo\nlibrary:\n  source-dirs:\n    - <caret>",
            "app/Main.hs" to "module Main where",
            "src/Lib.hs" to "module Lib where",
        )
        assertTrue("app" in strings, strings.toString())
        assertTrue("src" in strings, strings.toString())
    }

    @Test
    fun `completes files in block sequence items for globs`() {
        val strings = complete(
            "name: demo\ndata-files:\n  - <caret>",
            "data/a.txt" to "a",
            "docs/b.md" to "b",
        )
        assertTrue("data/a.txt" in strings, strings.toString())
        assertTrue("docs/b.md" in strings, strings.toString())
    }

    @Test
    fun `completes nested paths while editing existing directory value`() {
        val strings = complete(
            "name: demo\nlibrary:\n  source-dirs: src/a<caret>",
            "src/app/A.hs" to "module A where",
            "src/asset/B.hs" to "module B where",
        )
        assertTrue("src/app" in strings, strings.toString())
        assertTrue("src/asset" in strings, strings.toString())
    }

    @Test
    fun `completes quoted block sequence paths`() {
        val strings = complete(
            "name: demo\ndata-files:\n  - \"da<caret>",
            "data/a.txt" to "a",
            "data/b.txt" to "b",
        )
        assertTrue("data/a.txt" in strings, strings.toString())
        assertTrue("data/b.txt" in strings, strings.toString())
    }

    @Test
    fun `completes flow sequence paths`() {
        val strings = complete(
            "name: demo\ndata-files: [README.md, da<caret>]",
            "README.md" to "readme",
            "data/a.txt" to "a",
            "data/b.txt" to "b",
        )
        assertTrue("data/a.txt" in strings, strings.toString())
        assertTrue("data/b.txt" in strings, strings.toString())
    }

    @Test
    fun `completes files for main relative to source-dirs`() {
        val strings = complete(
            "name: demo\nexecutables:\n  app:\n    source-dirs: app\n    main: <caret>",
            "app/Main.hs" to "module Main where",
            "src/Other.hs" to "module Other where",
        )
        assertTrue("Main.hs" in strings, strings.toString())
        assertFalse("Other.hs" in strings, strings.toString())
    }

    @Test
    fun `completes module names from source-dirs`() {
        val strings = complete(
            "name: demo\nlibrary:\n  source-dirs: src\n  exposed-modules: <caret>",
            "src/Demo.hs" to "module Demo where",
            "src/Foo/Bar.hs" to "module Foo.Bar where",
        )
        assertTrue("Demo" in strings, strings.toString())
        assertTrue("Foo.Bar" in strings, strings.toString())
    }

    @Test
    fun `completes extensions`() {
        val extensions = complete("name: demo\ndefault-extensions: <caret>")
        assertTrue("OverloadedStrings" in extensions, extensions.toString())
    }

    @Test
    fun `completes booleans for flag options`() {
        val strings = complete(
            "name: demo\nflags:\n  foo:\n    manual: <caret>",
        )
        assertTrue("True" in strings, strings.toString())
        assertTrue("False" in strings, strings.toString())
    }

    @Test
    fun `completes internal packages for dependencies`() {
        val strings = complete(
            "name: demo\nexecutables:\n  app:\n    main: Main.hs\ndependencies: <caret>",
        )
        assertTrue("demo" in strings, strings.toString())
        assertTrue("app" in strings, strings.toString())
    }

    @Test
    fun `completes condition flag expressions`() {
        val strings = complete(
            "name: demo\nflags:\n  with-pg:\n    manual: true\nlibrary:\n  when:\n    - condition: <caret>",
        )
        assertTrue("flag(with-pg)" in strings, strings.toString())
    }
}
