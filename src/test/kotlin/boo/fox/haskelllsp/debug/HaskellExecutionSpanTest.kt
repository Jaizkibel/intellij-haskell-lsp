package boo.fox.haskelllsp.debug

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.impl.DocumentMarkupModel
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.util.TextRange
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.xdebugger.ui.DebuggerColors
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@TestApplication
class HaskellExecutionSpanTest {
    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture
    private val line = """  putStrLn ("fib(5) = " ++ show (fibonacci 5))"""

    @Test
    fun successiveStopsSelectDifferentExpressionsOnTheSameLine() {
        val document = EditorFactory.getInstance().createDocument(line)
        val stops = listOf(
            Triple(3, 47, """putStrLn ("fib(5) = " ++ show (fibonacci 5))"""),
            Triple(13, 46, """"fib(5) = " ++ show (fibonacci 5)"""),
            Triple(28, 46, "show (fibonacci 5)"),
            Triple(34, 45, "fibonacci 5")
        )
        for ((start, end, expected) in stops) {
            val range = assertNotNull(HaskellSourceSpan(1, start, 1, end).toTextRange(document))
            assertEquals(expected, document.getText(range))
        }
    }

    @Test
    fun tabAndSupplementaryCharacterUseGhcColumnsAcrossLines() {
        val document = EditorFactory.getInstance().createDocument("\t\"${String(Character.toChars(0x1F642))}\" ++ show\n\t\t(fibonacci 5)")
        val range = assertNotNull(HaskellSourceSpan(1, 16, 2, 30).toTextRange(document))
        assertEquals("show\n\t\t(fibonacci 5)", document.getText(range))
    }

    @Test
    fun invalidSpansLeaveOnlyTheExecutionLine() {
        val document = EditorFactory.getInstance().createDocument("\tf x\n  y")
        listOf(
            HaskellSourceSpan(0, 9, 1, 12),
            HaskellSourceSpan(1, 0, 1, 12),
            HaskellSourceSpan(1, 4, 1, 12),
            HaskellSourceSpan(1, 9, 1, 13),
            HaskellSourceSpan(1, 9, 3, 1),
            HaskellSourceSpan(2, 3, 1, 9),
            HaskellSourceSpan(1, 9, 1, 9)
        ).forEach { assertNull(it.toTextRange(document), it.toString()) }
    }

    @Test
    fun replacingAndClearingTheExpressionKeepsTheNativeLine() {
        val testProject = project
        ApplicationManager.getApplication().invokeAndWait {
            val document = EditorFactory.getInstance().createDocument(line)
            val markup = DocumentMarkupModel.forDocument(document, testProject, true)
            val executionLine = markup.addLineHighlighter(
                DebuggerColors.EXECUTIONPOINT_ATTRIBUTES, 0, DebuggerColors.EXECUTION_LINE_HIGHLIGHTERLAYER
            )
            val highlighter = HaskellExecutionSpanHighlighter(testProject)
            try {
                highlighter.show(document, TextRange(2, 46))
                val first = markup.allHighlighters.single { it !== executionLine }
                highlighter.show(document, TextRange(33, 44))

                assertFalse(first.isValid)
                val current = markup.allHighlighters.single { it !== executionLine }
                assertEquals(HighlighterTargetArea.EXACT_RANGE, current.targetArea)
                assertEquals("fibonacci 5", document.getText(TextRange(current.startOffset, current.endOffset)))

                highlighter.clear()
                assertEquals(listOf(executionLine), markup.allHighlighters.toList())
            } finally {
                highlighter.clear()
                executionLine.dispose()
            }
        }
    }
}
