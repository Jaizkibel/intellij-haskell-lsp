package boo.fox.haskelllsp.hpack.parser

import boo.fox.haskelllsp.hpack.lexer.HpackRawToken
import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import boo.fox.haskelllsp.hpack.lexer.HpackTokenizer
import boo.fox.haskelllsp.hpack.psi.HpackTypes
import com.intellij.lang.ASTNode
import com.intellij.lang.PsiBuilder
import com.intellij.lang.PsiParser
import com.intellij.psi.tree.IElementType

private sealed class AstNode(val start: Int, val end: Int) {
    abstract val type: IElementType
    open val children: List<AstNode> get() = emptyList()
}

private class AstMapping(children: List<AstNode>, start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.MAPPING
    override val children: List<AstNode> = children
}

private class AstEntry(
    val key: AstKey,
    val value: AstNode?,
    start: Int = key.start,
    end: Int = value?.end ?: key.end,
) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.ENTRY
    override val children: List<AstNode> = listOfNotNull(key, value)
}

private class AstKey(start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.KEY
}

private class AstScalar(start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.SCALAR
}

private class AstSequence(children: List<AstNode>, start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.SEQUENCE
    override val children: List<AstNode> = children
}

private class AstSequenceItem(val value: AstNode?, start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.SEQUENCE_ITEM
    override val children: List<AstNode> = listOfNotNull(value)
}

private class AstError(val message: String, start: Int, end: Int) : AstNode(start, end) {
    override val type: IElementType = HpackTypes.ERROR
}

class HpackParser : PsiParser {
    override fun parse(root: IElementType, builder: PsiBuilder): ASTNode {
        val tokens = HpackTokenizer.tokenize(builder.originalText)
        val lines = groupMeaningfulLines(tokens)
        val parser = BlockParser(tokens, lines)
        val nodes = parser.parseRoot()
        val rootMarker = builder.mark()
        val emitter = PsiEmitter(builder, tokens)
        emitter.emit(nodes)
        rootMarker.done(root)
        return builder.getTreeBuilt()
    }
}

private data class ParsedLine(
    val indent: Int,
    val contentTokens: List<Int>,
    val tokenStart: Int,
    val tokenEnd: Int,
    val isBlockText: Boolean,
    val startOffset: Int,
)

private fun groupMeaningfulLines(tokens: List<HpackRawToken>): List<ParsedLine> {
    val result = ArrayList<ParsedLine>()
    var i = 0
    while (i < tokens.size) {
        val lineStartToken = i
        val lineStartOffset = tokens[i].start
        val lineTokens = ArrayList<Int>()
        while (i < tokens.size) {
            lineTokens.add(i)
            val isNewline = tokens[i].type == HpackTokens.NEWLINE
            i++
            if (isNewline) break
        }
        val lineEndToken = i

        if (lineTokens.isEmpty()) continue
        val firstToken = tokens[lineTokens.first()]
        if (firstToken.type == HpackTokens.BLOCK_TEXT) {
            result.add(
                ParsedLine(
                    indent = HpackTokenizer.indentWidth(firstToken.text),
                    contentTokens = listOf(lineTokens.first()),
                    tokenStart = lineStartToken,
                    tokenEnd = lineEndToken,
                    isBlockText = true,
                    startOffset = lineStartOffset,
                )
            )
            continue
        }

        var indent = 0
        var content = ArrayList<Int>()
        for (tokenIndex in lineTokens) {
            val token = tokens[tokenIndex]
            when (token.type) {
                HpackTokens.WHITESPACE -> if (content.isEmpty()) indent = HpackTokenizer.indentWidth(token.text)
                HpackTokens.NEWLINE -> {}
                HpackTokens.COMMENT -> {}
                else -> content.add(tokenIndex)
            }
        }
        if (content.isEmpty()) continue
        result.add(
            ParsedLine(
                indent = indent,
                contentTokens = content,
                tokenStart = lineStartToken,
                tokenEnd = lineEndToken,
                isBlockText = false,
                startOffset = lineStartOffset,
            )
        )
    }
    return result
}

private class BlockParser(
    private val tokens: List<HpackRawToken>,
    private val lines: List<ParsedLine>,
) {
    private var li = 0

    private val ParsedLine.startsDash: Boolean
        get() = contentTokens.isNotEmpty() && tokens[contentTokens[0]].type == HpackTokens.DASH

    fun parseRoot(): List<AstNode> {
        val result = ArrayList<AstNode>()
        while (li < lines.size) {
            val before = li
            val line = lines[li]
            val node = when {
                line.startsKey() -> parseMapping(line.indent)
                else -> {
                    val errorNode = errorForLine("Expected a mapping entry (key: value)")
                    li++
                    errorNode
                }
            }
            result.add(node)
            if (li == before) li++
        }
        return result
    }

    private fun ParsedLine.startsKey(): Boolean {
        return contentTokens.size >= 2 &&
            tokens[contentTokens[0]].type == HpackTokens.KEY &&
            tokens[contentTokens[1]].type == HpackTokens.COLON
    }

    private fun ParsedLine.hasKeyAt(offset: Int): Boolean {
        return contentTokens.size >= offset + 2 &&
            tokens[contentTokens[offset]].type == HpackTokens.KEY &&
            tokens[contentTokens[offset + 1]].type == HpackTokens.COLON
    }

    private fun parseMapping(indent: Int): AstMapping {
        val children = ArrayList<AstNode>()
        while (li < lines.size) {
            val line = lines[li]
            if (line.isBlockText) break
            if (line.indent < indent) break
            if (line.indent > indent) {
                val errorNode = errorForLine("Unexpected indentation")
                children.add(errorNode)
                li++
                continue
            }
            if (line.startsDash) break
            if (!line.startsKey()) {
                val errorNode = errorForLine("Expected a mapping entry (key: value)")
                children.add(errorNode)
                li++
                continue
            }
            val entry = parseEntryAtLine(line, indent)
            children.add(entry)
            if (children.size > 100000) break
        }
        val start = children.firstOrNull()?.start ?: currentTokenStart()
        val end = children.lastOrNull()?.end ?: start
        return AstMapping(children, start, end)
    }

    private fun parseSequence(indent: Int): AstSequence {
        val children = ArrayList<AstNode>()
        val sequenceStart = currentTokenStart()
        while (li < lines.size) {
            val line = lines[li]
            if (line.isBlockText) break
            if (line.indent != indent || !line.startsDash) break
            val before = li
            val dashToken = line.contentTokens[0]
            val rest = line.contentTokens.drop(1)
            var value: AstNode? = null

            if (rest.isNotEmpty() && rest.size >= 2 &&
                tokens[rest[0]].type == HpackTokens.KEY &&
                tokens[rest[1]].type == HpackTokens.COLON
            ) {
                val keyToken = rest[0]
                val keyColumn = tokens[keyToken].start - line.startOffset
                val firstEntry = parseEntryFromTokens(
                    line = line,
                    keyToken = rest[0],
                    colonToken = rest[1],
                    valueTokenIndices = rest.drop(2),
                    mappingIndent = keyColumn,
                    currentLineIndex = li,
                )
                val mappingChildren = ArrayList<AstNode>()
                mappingChildren.add(firstEntry)
                while (li < lines.size &&
                    lines[li].indent == keyColumn &&
                    !lines[li].startsDash &&
                    lines[li].startsKey()
                ) {
                    mappingChildren.add(parseEntryAtLine(lines[li], keyColumn))
                }
                val mappingStart = firstEntry.start
                val mappingEnd = mappingChildren.lastOrNull()?.end ?: firstEntry.end
                value = AstMapping(mappingChildren, mappingStart, mappingEnd)
            } else if (rest.isNotEmpty()) {
                value = parseInlineValue(rest, line, indent)
                if (li <= before) li = before + 1
            } else {
                val next = lines.getOrNull(before + 1)
                if (next != null && next.indent > indent) {
                    li = before + 1
                    value = parseBlock()
                } else {
                    li = before + 1
                }
            }

            val end = value?.end ?: (dashToken + 1)
            children.add(AstSequenceItem(value, dashToken, end))
            if (li <= before) li = before + 1
        }
        val end = children.lastOrNull()?.end ?: sequenceStart
        return AstSequence(children, sequenceStart, end)
    }

    private fun parseEntryAtLine(line: ParsedLine, mappingIndent: Int): AstNode {
        return parseEntryFromTokens(
            line = line,
            keyToken = line.contentTokens[0],
            colonToken = line.contentTokens[1],
            valueTokenIndices = line.contentTokens.drop(2),
            mappingIndent = mappingIndent,
            currentLineIndex = li,
        )
    }

    private fun parseEntryFromTokens(
        line: ParsedLine,
        keyToken: Int,
        colonToken: Int,
        valueTokenIndices: List<Int>,
        mappingIndent: Int,
        currentLineIndex: Int,
    ): AstNode {
        val keyNode = AstKey(keyToken, keyToken + 1)
        var value: AstNode? = null
        if (valueTokenIndices.isNotEmpty()) {
            value = parseInlineValue(valueTokenIndices, line, mappingIndent)
            if (li <= currentLineIndex) li = currentLineIndex + 1
        } else {
            val nextIndex = currentLineIndex + 1
            val next = lines.getOrNull(nextIndex)
            if (next != null && next.indent > mappingIndent && !next.isBlockText) {
                li = nextIndex
                value = parseBlock()
            } else if (next != null && next.indent == mappingIndent && next.startsDash) {
                li = nextIndex
                value = parseSequence(mappingIndent)
            } else {
                li = nextIndex
            }
        }
        val end = value?.end ?: (colonToken + 1)
        return AstEntry(keyNode, value, keyToken, end)
    }

    private fun parseBlock(): AstNode {
        val line = lines[li]
        return when {
            line.isBlockText -> {
                val t = line.contentTokens.first()
                li++
                AstScalar(t, t + 1)
            }
            line.startsDash -> parseSequence(line.indent)
            line.startsKey() -> parseMapping(line.indent)
            else -> parseScalarBlock(line.indent)
        }
    }

    private fun parseScalarBlock(indent: Int): AstScalar {
        val startLine = lines[li]
        val startToken = startLine.contentTokens.first()
        var lastLine = startLine
        li++
        while (li < lines.size) {
            val line = lines[li]
            if (line.isBlockText) break
            if (line.indent < indent) break
            if (line.startsDash || line.startsKey()) break
            lastLine = line
            li++
        }
        val endToken = lastLine.contentTokens.last() + 1
        return AstScalar(startToken, endToken)
    }

    private fun parseInlineValue(valueTokens: List<Int>, line: ParsedLine, mappingIndent: Int): AstNode {
        val currentLineIndex = li
        val first = valueTokens.first()
        val firstType = tokens[first].type
        if (firstType == HpackTokens.LBRACKET || firstType == HpackTokens.LBRACE) {
            val flow = parseFlow(valueTokens)
            if (li <= currentLineIndex) li = currentLineIndex + 1
            return flow
        }

        val last = valueTokens.last()
        var end = last + 1
        val text = tokens[first].text.toString().trim()
        val isBlockIndicator = firstType == HpackTokens.PLAIN &&
            (text.startsWith("|") || text.startsWith(">")) &&
            text.drop(1).all { it == '-' || it == '+' || it.isDigit() }

        if (isBlockIndicator) {
            var next = currentLineIndex + 1
            while (next < lines.size && lines[next].isBlockText) {
                end = lines[next].contentTokens.last() + 1
                next++
            }
            li = next
            return AstScalar(first, end)
        }

        li = currentLineIndex + 1
        return AstScalar(first, end)
    }

    private class FlowParser(
        private val tokens: List<HpackRawToken>,
        private val indices: List<Int>,
    ) {
        var p = 0

        fun parse(): AstNode? = parseValue()

        private fun peek(): HpackRawToken? {
            val idx = indices.getOrNull(p) ?: return null
            return tokens[idx]
        }

        private fun tokenIndex(): Int = indices[p]

        private fun parseValue(): AstNode? {
            val token = peek() ?: return null
            return when (token.type) {
                HpackTokens.LBRACKET -> parseSequence()
                HpackTokens.LBRACE -> parseMapping()
                HpackTokens.COMMA, HpackTokens.RBRACKET, HpackTokens.RBRACE -> null
                else -> parseScalar()
            }
        }

        private fun parseSequence(): AstSequence {
            val start = tokenIndex()
            p++ // [
            val items = ArrayList<AstNode>()
            while (p < indices.size) {
                val token = peek() ?: break
                if (token.type == HpackTokens.RBRACKET) {
                    val close = tokenIndex()
                    p++
                    return AstSequence(items, start, close + 1)
                }
                if (token.type == HpackTokens.COMMA) {
                    p++
                    continue
                }
                val value = parseValue()
                if (value != null) {
                    items.add(AstSequenceItem(value, value.start, value.end))
                } else {
                    p++
                }
            }
            val end = indices.lastOrNull()?.plus(1) ?: (start + 1)
            return AstSequence(items, start, end)
        }

        private fun parseMapping(): AstMapping {
            val start = tokenIndex()
            p++ // {
            val children = ArrayList<AstNode>()
            while (p < indices.size) {
                val token = peek() ?: break
                if (token.type == HpackTokens.RBRACE) {
                    val close = tokenIndex()
                    p++
                    return AstMapping(children, start, close + 1)
                }
                if (token.type == HpackTokens.COMMA) {
                    p++
                    continue
                }
                val keyToken = tokenIndex()
                val keyNode = AstKey(keyToken, keyToken + 1)
                p++
                var value: AstNode? = null
                if (p < indices.size && peek()?.type == HpackTokens.COLON) {
                    p++
                    value = parseValue()
                }
                children.add(AstEntry(keyNode, value))
            }
            val end = indices.lastOrNull()?.plus(1) ?: (start + 1)
            return AstMapping(children, start, end)
        }

        private fun parseScalar(): AstScalar {
            val start = tokenIndex()
            var last = start
            while (p < indices.size) {
                val token = peek() ?: break
                if (token.type == HpackTokens.COMMA ||
                    token.type == HpackTokens.RBRACKET ||
                    token.type == HpackTokens.RBRACE ||
                    token.type == HpackTokens.COLON
                ) {
                    break
                }
                last = tokenIndex()
                p++
            }
            return AstScalar(start, last + 1)
        }
    }

    private fun parseFlow(valueTokens: List<Int>): AstNode {
        val parser = FlowParser(tokens, valueTokens)
        return parser.parse() ?: AstScalar(valueTokens.first(), valueTokens.last() + 1)
    }

    private fun errorForLine(message: String): AstNode {
        val line = lines[li]
        val start = line.contentTokens.first()
        val end = line.contentTokens.last() + 1
        return AstError(message, start, end)
    }

    private fun currentTokenStart(): Int {
        return lines.getOrNull(li)?.contentTokens?.firstOrNull() ?: 0
    }
}

private class PsiEmitter(
    private val builder: PsiBuilder,
    private val tokens: List<HpackRawToken>,
) {
    private var cursor = 0

    fun emit(nodes: List<AstNode>) {
        for (node in nodes) {
            consumeUntil(node.start)
            emitNode(node)
        }
        consumeUntil(tokens.size)
    }

    private fun syncCursorWithBuilder() {
        if (builder.eof()) {
            cursor = tokens.size
            return
        }
        val offset = builder.currentOffset
        while (cursor < tokens.size && tokens[cursor].end <= offset) {
            cursor++
        }
    }

    private fun consumeUntil(target: Int) {
        while (cursor < target && cursor < tokens.size) {
            syncCursorWithBuilder()
            if (cursor >= target || cursor >= tokens.size || builder.eof()) break
            builder.advanceLexer()
            syncCursorWithBuilder()
        }
        syncCursorWithBuilder()
    }

    private fun emitNode(node: AstNode) {
        consumeUntil(node.start)
        val marker = builder.mark()
        if (node is AstError) {
            consumeUntil(node.end)
            marker.error(node.message)
            return
        }
        for (child in node.children) {
            consumeUntil(child.start)
            emitNode(child)
        }
        consumeUntil(node.end)
        marker.done(node.type)
    }
}
