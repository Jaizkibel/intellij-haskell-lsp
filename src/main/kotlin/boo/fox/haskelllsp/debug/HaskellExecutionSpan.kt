package boo.fox.haskelllsp.debug

import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.impl.DocumentMarkupModel
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.TextRange
import com.intellij.xdebugger.ui.DebuggerColors

internal data class HaskellSourceSpan(
    val startLine: Int,
    val startColumn: Int,
    val endLine: Int,
    val endColumn: Int
) {
    fun toTextRange(document: Document): TextRange? {
        val start = offsetAt(document, startLine, startColumn) ?: return null
        val end = offsetAt(document, endLine, endColumn) ?: return null
        return if (start < end) TextRange(start, end) else null
    }

    private fun offsetAt(document: Document, line: Int, column: Int): Int? {
        if (line < 1 || line > document.lineCount || column < 1) return null
        val text = document.immutableCharSequence
        val lineEnd = document.getLineEndOffset(line - 1)
        var offset = document.getLineStartOffset(line - 1)
        var sourceColumn = 1
        // hdb uses GHC source columns: code points with tab stops every eight columns.
        while (offset < lineEnd && sourceColumn < column) {
            val codePoint = Character.codePointAt(text, offset)
            sourceColumn += if (codePoint == '\t'.code) 8 - (sourceColumn - 1) % 8 else 1
            offset += Character.charCount(codePoint)
        }
        return offset.takeIf { sourceColumn == column }
    }
}

internal class HaskellExecutionSpanHighlighter(private val project: Project) {
    private var highlight: RangeHighlighter? = null

    fun show(document: Document, range: TextRange) {
        clear()
        highlight = DocumentMarkupModel.forDocument(document, project, true).addRangeHighlighter(
            DebuggerColors.SMART_STEP_INTO_TARGET,
            range.startOffset,
            range.endOffset,
            DebuggerColors.EXECUTION_LINE_HIGHLIGHTERLAYER + 1,
            HighlighterTargetArea.EXACT_RANGE
        ).also { it.setEditorFilter { editor -> editor.editorKind == EditorKind.MAIN_EDITOR } }
    }

    fun clear() {
        highlight?.dispose()
        highlight = null
    }
}
