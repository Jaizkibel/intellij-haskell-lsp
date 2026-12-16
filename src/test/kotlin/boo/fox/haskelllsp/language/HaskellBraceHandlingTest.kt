package boo.fox.haskelllsp.language

import com.intellij.codeInsight.CodeInsightSettings
import com.intellij.codeInsight.highlighting.BraceMatchingUtil
import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@TestApplication
class HaskellBraceHandlingTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private var autoInsertPairBracket = true

    @BeforeEach
    fun saveAutoInsertSetting() {
        autoInsertPairBracket = CodeInsightSettings.getInstance().AUTOINSERT_PAIR_BRACKET
        CodeInsightSettings.getInstance().AUTOINSERT_PAIR_BRACKET = true
    }

    @AfterEach
    fun restoreAutoInsertSetting() {
        CodeInsightSettings.getInstance().AUTOINSERT_PAIR_BRACKET = autoInsertPairBracket
    }

    private fun editorText(): String {
        return ReadAction.compute<String, RuntimeException> { myFixture.editor.document.text }
    }

    private fun caretOffset(): Int {
        return ReadAction.compute<Int, RuntimeException> { myFixture.editor.caretModel.offset }
    }

    private fun assertAutoInserted(opener: String, closer: String) {
        myFixture.configureByText("Test.hs", "main = <caret>\n")
        myFixture.type(opener)
        assertEquals("main = $opener$closer\n", editorText())
        assertEquals("main = $opener".length, caretOffset())
    }

    @Test
    fun testAutoInsertsParentheses() = assertAutoInserted("(", ")")

    @Test
    fun testAutoInsertsBrackets() = assertAutoInserted("[", "]")

    @Test
    fun testAutoInsertsBraces() = assertAutoInserted("{", "}")

    @Test
    fun testDoesNotAutoInsertInString() {
        myFixture.configureByText("Test.hs", "main = \"<caret>\"\n")
        myFixture.type("(")
        assertEquals("main = \"(\"\n", editorText())
    }

    @Test
    fun testDoesNotAutoInsertInLineComment() {
        myFixture.configureByText("Test.hs", "main = 1 -- <caret>\n")
        myFixture.type("(")
        assertEquals("main = 1 -- (\n", editorText())
    }

    @Test
    fun testDoesNotAutoInsertInBlockComment() {
        myFixture.configureByText("Test.hs", "main = 1 {- <caret> -}\n")
        myFixture.type("{")
        assertEquals("main = 1 {- { -}\n", editorText())
    }

    @Test
    fun testTypingClosingBracketSkipsOverExistingOne() {
        myFixture.configureByText("Test.hs", "main = (1<caret>)\n")
        myFixture.type(")")
        assertEquals("main = (1)\n", editorText())
        assertEquals("main = (1)".length, caretOffset())
    }

    private fun matchedOffset(textWithCaret: String, forward: Boolean): Int {
        myFixture.configureByText("Test.hs", textWithCaret)
        return ReadAction.compute<Int, RuntimeException> {
            BraceMatchingUtil.getMatchedBraceOffset(myFixture.editor, forward, myFixture.file)
        }
    }

    private fun hasMatchingBrace(textWithCaret: String): Boolean {
        myFixture.configureByText("Test.hs", textWithCaret)
        return ReadAction.compute<Boolean, RuntimeException> {
            BraceMatchingUtil.computeHighlightingAndNavigationContext(
                myFixture.editor,
                myFixture.file,
            ) != null
        }
    }

    @Test
    fun testHighlightsMatchingClosingBracketFromOpening() {
        val text = "main = (a [b] c)\n"
        val offset = matchedOffset("main = <caret>(a [b] c)\n", forward = true)
        assertEquals(text.indexOf(')'), offset)
    }

    @Test
    fun testHighlightsMatchingOpeningBracketFromClosing() {
        val text = "main = (a [b] c)\n"
        val offset = matchedOffset("main = (a [b] c<caret>)\n", forward = false)
        assertEquals(text.indexOf('('), offset)
    }

    @Test
    fun testDoesNotMatchBracketInString() {
        assertFalse(hasMatchingBrace("main = \"<caret>(\" ++ \")\"\n"))
    }

    @Test
    fun testDoesNotMatchBracketInComment() {
        assertFalse(hasMatchingBrace("main = 1 -- <caret>(\n"))
    }

    @Test
    fun testMatchesNestedBrackets() {
        val text = "main = (a [b {c}])\n"
        assertEquals(text.indexOf(')'), matchedOffset("main = <caret>(a [b {c}])\n", forward = true))
        assertEquals(text.indexOf(']'), matchedOffset("main = (a <caret>[b {c}])\n", forward = true))
        assertEquals(text.indexOf('}'), matchedOffset("main = (a [b <caret>{c}])\n", forward = true))
        assertEquals(text.indexOf('['), matchedOffset("main = (a [b {c}<caret>])\n", forward = false))
    }

    @Test
    fun testIgnoresBracketsInCommentsWhenMatching() {
        val text = "main = (1 {- ) -} + 2)\n"
        assertEquals(text.lastIndexOf(')'), matchedOffset("main = <caret>(1 {- ) -} + 2)\n", forward = true))
    }

    @Test
    fun testIgnoresBracketsInStringsWhenMatching() {
        val text = "main = (\"]\" ++ \"x\")\n"
        assertEquals(text.lastIndexOf(')'), matchedOffset("main = <caret>(\"]\" ++ \"x\")\n", forward = true))
    }
}
