package boo.fox.haskelllsp.hpack

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement

class HpackFoldingBuilder : FoldingBuilderEx() {
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val result = ArrayList<FoldingDescriptor>()
        val seen = HashSet<TextRange>()

        fun add(start: Int, end: Int) {
            if (start < 0 || end > document.textLength || start >= end) return
            if (document.getLineNumber(start) >= document.getLineNumber(end)) return
            val range = TextRange(start, end)
            if (seen.add(range)) result.add(FoldingDescriptor(root, range))
        }

        val lineCount = document.lineCount
        data class Line(val start: Int, val end: Int, val indent: Int, val text: String)
        val lines = List(lineCount) { index ->
            val start = document.getLineStartOffset(index)
            val end = document.getLineEndOffset(index)
            val text = document.getText(TextRange(start, end))
            var indent = 0
            for (c in text) {
                when (c) {
                    ' ' -> indent++
                    '\t' -> indent = ((indent / 8) + 1) * 8
                    else -> break
                }
            }
            Line(start, end, indent, text)
        }

        for (i in lines.indices) {
            val line = lines[i]
            val trimmed = line.text.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
            var lastContent = i
            var j = i + 1
            while (j < lines.size) {
                val next = lines[j]
                val nextTrimmed = next.text.trim()
                if (nextTrimmed.isEmpty() || nextTrimmed.startsWith("#")) {
                    j++
                    continue
                }
                if (next.indent > line.indent) {
                    lastContent = j
                    j++
                    continue
                }
                // Indentless sequence directly below a mapping key.
                if (next.indent == line.indent && trimmed.endsWith(":") && nextTrimmed.startsWith("-")) {
                    lastContent = j
                    j++
                    continue
                }
                break
            }
            if (lastContent > i) {
                add(line.start, lines[lastContent].end)
            }
        }

        return result.toTypedArray()
    }

    override fun getPlaceholderText(node: ASTNode): String = "..."

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false
}
