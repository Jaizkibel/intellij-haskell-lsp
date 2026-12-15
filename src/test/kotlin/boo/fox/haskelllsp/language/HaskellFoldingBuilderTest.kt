package boo.fox.haskelllsp.language

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@TestApplication
class HaskellFoldingBuilderTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)
    private val builder = HaskellFoldingBuilder()

    private fun foldRanges(text: String): Set<TextRange> {
        myFixture.configureByText("Test.hs", text)
        val document = myFixture.editor.document
        return ReadAction.compute<Set<TextRange>, RuntimeException> {
            builder.buildFoldRegions(myFixture.file, document, false)
                .map { it.range }
                .toSet()
        }
    }

    @Test
    fun testFoldsMultilineBlockComment() {
        val text = "main = 1\n{- first line\nsecond line -}\n"
        val ranges = foldRanges(text)
        val expected = TextRange(text.indexOf("{-"), text.indexOf("-}") + 2)
        assertTrue(expected in ranges, "Expected block comment fold $expected in $ranges")
    }

    @Test
    fun testFoldsMatchedMultilineBrackets() {
        val text = "main = (\n  1 +\n  2\n)\n"
        val ranges = foldRanges(text)
        val expected = TextRange(text.indexOf('('), text.indexOf(')') + 1)
        assertTrue(expected in ranges, "Expected bracket fold $expected in $ranges")
    }

    @Test
    fun testFoldsImportBlock() {
        val text = "module Main where\nimport Data.List\nimport Data.Maybe\n\nmain = 1\n"
        val ranges = foldRanges(text)
        val expected = TextRange(
            text.indexOf("import Data.List"),
            text.indexOf("import Data.Maybe") + "import Data.Maybe".length,
        )
        assertTrue(expected in ranges, "Expected import fold $expected in $ranges")
    }

    @Test
    fun testFoldsIndentedDoBlock() {
        val text = "main = do\n  putStrLn \"a\"\n  putStrLn \"b\"\n"
        val ranges = foldRanges(text)
        val expected = TextRange(0, text.trimEnd().length)
        assertTrue(expected in ranges, "Expected declaration/do fold $expected in $ranges")
    }

    @Test
    fun testMalformedCodeDoesNotFail() {
        val text = "main = do\n  foo = (\n  bar = [1, 2\n"
        val ranges = foldRanges(text)
        // Unmatched brackets are ignored, but the indented declaration still folds.
        assertEquals(setOf(TextRange(0, text.trimEnd().length)), ranges)
    }

    @Test
    fun testIncompleteTypeSignatureWithTrailingComment() {
        // This used to make HLS reject textDocument/foldingRange with GetCodeRange.
        val text = "divTestWithRecovery :: Int -> Int -> Int -> -- IO Int\n\nmain = do\n  pure ()\n"
        val ranges = foldRanges(text)
        val expected = TextRange(text.indexOf("main = do"), text.trimEnd().length)
        assertTrue(expected in ranges, "Expected fold for following do block $expected in $ranges")
    }
}
