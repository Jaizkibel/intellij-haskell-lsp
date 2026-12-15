package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.language.psi.HaskellTypes
import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.IElementType

/**
 * Syntax-based folding for Haskell.
 *
 * HLS' `textDocument/foldingRange` returns an internal error
 * (`codeRange: Rule Failed: GetCodeRange`) whenever the file does not parse,
 * which is exactly when folding is still useful while editing. Building the
 * regions locally from the document tokens and layout avoids that request and
 * keeps folding working even with syntactically broken code.
 */
class HaskellFoldingBuilder : FoldingBuilderEx() {

    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val descriptors = ArrayList<FoldingDescriptor>()
        val seenRanges = HashSet<TextRange>()

        fun addRange(start: Int, end: Int) {
            if (start < 0 || end > document.textLength || start >= end) {
                return
            }
            if (document.getLineNumber(start) >= document.getLineNumber(end)) {
                return
            }
            val range = TextRange(start, end)
            if (seenRanges.add(range)) {
                descriptors.add(FoldingDescriptor(root, range))
            }
        }

        collectTokenFolds(document, ::addRange)
        collectLineFolds(document, ::addRange)

        return descriptors.toTypedArray()
    }

    private fun collectTokenFolds(document: Document, addRange: (Int, Int) -> Unit) {
        val lexer = HaskellLexerAdapter()
        lexer.start(document.charsSequence)

        val bracketStack = ArrayDeque<Pair<IElementType, Int>>()
        var pragmaStart = -1

        while (true) {
            val tokenType = lexer.tokenType ?: break
            val start = lexer.tokenStart
            val end = lexer.tokenEnd
            when (tokenType) {
                HaskellTypes.HS_NCOMMENT,
                HaskellTypes.HS_NHADDOCK,
                HaskellTypes.HS_COMMENT,
                HaskellTypes.HS_HADDOCK,
                HaskellTypes.HS_NOT_TERMINATED_COMMENT,
                HaskellTypes.HS_NOT_TERMINATED_QQ_EXPRESSION,
                HaskellTypes.HS_QUASIQUOTE -> addRange(start, end)

                HaskellTypes.HS_PRAGMA_START -> pragmaStart = start
                HaskellTypes.HS_PRAGMA_END -> {
                    if (pragmaStart >= 0) {
                        addRange(pragmaStart, end)
                        pragmaStart = -1
                    }
                }

                HaskellTypes.HS_LEFT_PAREN -> bracketStack.addLast(tokenType to start)
                HaskellTypes.HS_LEFT_BRACKET -> bracketStack.addLast(tokenType to start)
                HaskellTypes.HS_LEFT_BRACE -> bracketStack.addLast(tokenType to start)

                HaskellTypes.HS_RIGHT_PAREN -> matchBracket(bracketStack, HaskellTypes.HS_LEFT_PAREN, end, addRange)
                HaskellTypes.HS_RIGHT_BRACKET -> matchBracket(bracketStack, HaskellTypes.HS_LEFT_BRACKET, end, addRange)
                HaskellTypes.HS_RIGHT_BRACE -> matchBracket(bracketStack, HaskellTypes.HS_LEFT_BRACE, end, addRange)
            }
            lexer.advance()
        }
    }

    private fun matchBracket(
        stack: ArrayDeque<Pair<IElementType, Int>>,
        opening: IElementType,
        end: Int,
        addRange: (Int, Int) -> Unit,
    ) {
        // Tolerate mismatched brackets in incomplete code: discard unmatched
        // inner openers until a matching one is found (or nothing is left).
        while (stack.isNotEmpty()) {
            val (type, start) = stack.removeLast()
            if (type == opening) {
                addRange(start, end)
                return
            }
        }
    }

    private fun collectLineFolds(document: Document, addRange: (Int, Int) -> Unit) {
        val lineCount = document.lineCount
        val lines = List(lineCount) { index ->
            LineInfo(
                start = document.getLineStartOffset(index),
                end = document.getLineEndOffset(index),
                indent = lineIndent(document, index),
                text = document.getText(TextRange(document.getLineStartOffset(index), document.getLineEndOffset(index))),
            )
        }

        foldImportBlocks(lines, addRange)
        foldTopLevelDeclarations(lines, addRange)
        foldIndentedBlocks(lines, addRange)
    }

    private fun foldImportBlocks(
        lines: List<LineInfo>,
        addRange: (Int, Int) -> Unit,
    ) {
        var blockStart = -1
        var blockEnd = -1

        fun flush() {
            if (blockStart >= 0 && blockEnd > blockStart) {
                addRange(lines[blockStart].start, lines[blockEnd].end)
            }
            blockStart = -1
            blockEnd = -1
        }

        for (i in lines.indices) {
            val info = lines[i]
            val trimmed = info.text.trim()
            if (info.indent == 0 && (trimmed == "import" || trimmed.startsWith("import "))) {
                if (blockStart < 0) {
                    blockStart = i
                }
                blockEnd = i
            } else if (trimmed.isNotEmpty() && info.indent == 0) {
                flush()
            }
        }
        flush()
    }

    private fun foldTopLevelDeclarations(
        lines: List<LineInfo>,
        addRange: (Int, Int) -> Unit,
    ) {
        var i = 0
        while (i < lines.size) {
            val startInfo = lines[i]
            val trimmed = startInfo.text.trim()
            val isImport = trimmed == "import" || trimmed.startsWith("import ")
            if (startInfo.indent != 0 || trimmed.isEmpty() || isImport) {
                i++
                continue
            }

            var lastContentLine = i
            var j = i + 1
            while (j < lines.size) {
                val info = lines[j]
                val lineTrimmed = info.text.trim()
                if (lineTrimmed.isNotEmpty() && info.indent == 0) {
                    break
                }
                if (lineTrimmed.isNotEmpty()) {
                    lastContentLine = j
                }
                j++
            }
            if (lastContentLine > i) {
                addRange(startInfo.start, lines[lastContentLine].end)
            }
            i = if (j > i) j else i + 1
        }
    }

    private fun foldIndentedBlocks(
        lines: List<LineInfo>,
        addRange: (Int, Int) -> Unit,
    ) {
        val blockIntroducers = listOf("where", "do", "of", "let", "then", "else", "=", "->")

        for (i in lines.indices) {
            val info = lines[i]
            val trimmed = info.text.trimEnd()
            if (trimmed.isEmpty()) {
                continue
            }
            val content = trimmed.trim()
            if (content.startsWith("--")) {
                continue
            }
            val introducesBlock = blockIntroducers.any { content.endsWith(it) }
            if (!introducesBlock) {
                continue
            }

            var lastContentLine = i
            var j = i + 1
            while (j < lines.size) {
                val next = lines[j]
                val nextTrimmed = next.text.trim()
                if (nextTrimmed.isNotEmpty()) {
                    if (next.indent <= info.indent) {
                        break
                    }
                    lastContentLine = j
                }
                j++
            }
            if (lastContentLine > i) {
                addRange(info.start, lines[lastContentLine].end)
            }
        }
    }

    private fun lineIndent(document: Document, line: Int): Int {
        val start = document.getLineStartOffset(line)
        val end = document.getLineEndOffset(line)
        val text = document.charsSequence
        var indent = 0
        for (i in start until end) {
            when (text[i]) {
                ' ' -> indent++
                '\t' -> indent += 4
                else -> return indent
            }
        }
        return indent
    }

    override fun getPlaceholderText(node: ASTNode): String = "..."

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false

    private data class LineInfo(
        val start: Int,
        val end: Int,
        val indent: Int,
        val text: String,
    )
}
