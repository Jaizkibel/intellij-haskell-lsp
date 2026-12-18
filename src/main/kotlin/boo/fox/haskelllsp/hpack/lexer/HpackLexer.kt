package boo.fox.haskelllsp.hpack.lexer

import com.intellij.lexer.LexerBase
import com.intellij.psi.tree.IElementType

data class HpackRawToken(
    val type: IElementType,
    val start: Int,
    val end: Int,
    val text: CharSequence,
)

object HpackTokenizer {
    fun tokenize(text: CharSequence): List<HpackRawToken> {
        val tokens = ArrayList<HpackRawToken>()
        val length = text.length
        var pos = 0
        var blockScalarBaseIndent = -1

        fun add(type: IElementType, start: Int, end: Int) {
            if (end > start) {
                tokens.add(HpackRawToken(type, start, end, text.subSequence(start, end)))
            }
        }

        while (pos < length) {
            val lineStart = pos
            var i = pos
            while (i < length && text[i] != '\n' && text[i] != '\r') i++
            val lineEnd = i
            var newlineEnd = i
            if (i < length && text[i] == '\r') {
                newlineEnd = if (i + 1 < length && text[i + 1] == '\n') i + 2 else i + 1
            } else if (i < length && text[i] == '\n') {
                newlineEnd = i + 1
            }
            pos = newlineEnd

            if (blockScalarBaseIndent >= 0) {
                val rawLine = text.subSequence(lineStart, lineEnd)
                val trimmed = rawLine.trim()
                val indent = indentWidth(rawLine)
                if (trimmed.isEmpty() || indent > blockScalarBaseIndent) {
                    add(HpackTokens.BLOCK_TEXT, lineStart, lineEnd)
                    add(HpackTokens.NEWLINE, lineEnd, newlineEnd)
                    continue
                }
                blockScalarBaseIndent = -1
            }

            var contentStart = lineStart
            while (contentStart < lineEnd && (text[contentStart] == ' ' || text[contentStart] == '\t')) {
                contentStart++
            }

            val lineIndent = indentWidth(text.subSequence(lineStart, contentStart))
            val contentIsBlank = contentStart >= lineEnd || contentStart >= lineEnd ||
                text.subSequence(contentStart, lineEnd).all { it == ' ' || it == '\t' || it == '\r' }

            if (contentIsBlank) {
                add(HpackTokens.WHITESPACE, lineStart, lineEnd)
                add(HpackTokens.NEWLINE, lineEnd, newlineEnd)
                continue
            }

            add(HpackTokens.WHITESPACE, lineStart, contentStart)
            val pendingBlock = lexLineContent(text, contentStart, lineEnd, lineIndent, tokens)
            add(HpackTokens.NEWLINE, lineEnd, newlineEnd)
            if (pendingBlock >= 0) {
                blockScalarBaseIndent = pendingBlock
            }
        }
        return tokens
    }

    fun indentWidth(text: CharSequence): Int {
        var width = 0
        for (c in text) {
            when (c) {
                ' ' -> width++
                '\t' -> width = ((width / 8) + 1) * 8
                else -> break
            }
        }
        return width
    }

    private fun lexLineContent(
        text: CharSequence,
        start: Int,
        end: Int,
        lineIndent: Int,
        tokens: MutableList<HpackRawToken>,
    ): Int {
        fun add(type: IElementType, a: Int, b: Int) {
            if (b > a) tokens.add(HpackRawToken(type, a, b, text.subSequence(a, b)))
        }

        fun skipSpaces(from: Int): Int {
            var p = from
            while (p < end && (text[p] == ' ' || text[p] == '\t')) p++
            add(HpackTokens.WHITESPACE, from, p)
            return p
        }

        var i = start
        if (i < end && text[i] == '-' && (i + 1 >= end || text[i + 1] == ' ' || text[i + 1] == '\t')) {
            add(HpackTokens.DASH, i, i + 1)
            i = skipSpaces(i + 1)
            if (i >= end) return -1
        }

        if (i < end && text[i] == '#') {
            add(HpackTokens.COMMENT, i, end)
            return -1
        }

        // Determine whether the line (or the remainder after a sequence dash) starts a mapping entry.
        val colonIndex = findBlockKeyColon(text, i, end)
        if (colonIndex >= 0) {
            var keyEnd = colonIndex
            while (keyEnd > i && (text[keyEnd - 1] == ' ' || text[keyEnd - 1] == '\t')) keyEnd--
            if (keyEnd > i) {
                add(HpackTokens.KEY, i, keyEnd)
                add(HpackTokens.WHITESPACE, keyEnd, colonIndex)
                add(HpackTokens.COLON, colonIndex, colonIndex + 1)
                return lexValue(text, skipSpaces(colonIndex + 1), end, lineIndent, tokens)
            }
        }

        return lexValue(text, skipSpaces(i), end, lineIndent, tokens)
    }

    private fun findBlockKeyColon(text: CharSequence, start: Int, end: Int): Int {
        if (start >= end) return -1
        var i = start
        if (text[i] == '"' || text[i] == '\'') {
            val quote = text[i]
            i++
            while (i < end) {
                val c = text[i]
                if (quote == '"' && c == '\\' && i + 1 < end) {
                    i += 2
                    continue
                }
                if (c == quote) {
                    i++
                    break
                }
                i++
            }
            while (i < end && (text[i] == ' ' || text[i] == '\t')) i++
            if (i < end && text[i] == ':') return i
            return -1
        }
        while (i < end) {
            val c = text[i]
            if (c == '#' && (i == start || text[i - 1] == ' ' || text[i - 1] == '\t')) return -1
            if (c == ':' && (i + 1 >= end || text[i + 1] == ' ' || text[i + 1] == '\t')) return i
            if (c == '[' || c == ']' || c == '{' || c == '}') return -1
            i++
        }
        return -1
    }

    private fun lexValue(
        text: CharSequence,
        start: Int,
        end: Int,
        lineIndent: Int,
        tokens: MutableList<HpackRawToken>,
    ): Int {
        fun add(type: IElementType, a: Int, b: Int) {
            if (b > a) tokens.add(HpackRawToken(type, a, b, text.subSequence(a, b)))
        }

        fun skipSpaces(from: Int): Int {
            var p = from
            while (p < end && (text[p] == ' ' || text[p] == '\t')) p++
            add(HpackTokens.WHITESPACE, from, p)
            return p
        }

        var i = skipSpaces(start)
        if (i >= end) return -1
        if (text[i] == '#') {
            add(HpackTokens.COMMENT, i, end)
            return -1
        }

        if (text[i] == '[' || text[i] == '{') {
            lexFlow(text, i, end, tokens)
            return -1
        }

        if (text[i] == '"' || text[i] == '\'') {
            val quoteEnd = lexQuoted(text, i, end, tokens)
            i = skipSpaces(quoteEnd)
            if (i < end) {
                if (text[i] == '#') {
                    add(HpackTokens.COMMENT, i, end)
                } else {
                    add(HpackTokens.PLAIN, i, end)
                }
            }
            return -1
        }

        // Block scalar indicator: |, >, |-, >+, |2, etc.
        var valueEnd = i
        var commentStart = end
        while (valueEnd < end) {
            val c = text[valueEnd]
            if (c == '#' && valueEnd > i && (text[valueEnd - 1] == ' ' || text[valueEnd - 1] == '\t')) {
                commentStart = valueEnd
                break
            }
            valueEnd++
        }
        while (valueEnd > i && (text[valueEnd - 1] == ' ' || text[valueEnd - 1] == '\t')) valueEnd--

        val rawValue = text.subSequence(i, valueEnd).toString()
        val blockIndicator = rawValue.startsWith("|") || rawValue.startsWith(">")
        val blockPattern = blockIndicator && rawValue.drop(1).all { it == '-' || it == '+' || it.isDigit() }
        if (blockPattern) {
            add(HpackTokens.PLAIN, i, valueEnd)
            add(HpackTokens.WHITESPACE, valueEnd, commentStart)
            if (commentStart < end) add(HpackTokens.COMMENT, commentStart, end)
            return lineIndent
        }

        add(HpackTokens.PLAIN, i, valueEnd)
        add(HpackTokens.WHITESPACE, valueEnd, commentStart)
        if (commentStart < end) add(HpackTokens.COMMENT, commentStart, end)
        return -1
    }

    private fun lexQuoted(
        text: CharSequence,
        start: Int,
        end: Int,
        tokens: MutableList<HpackRawToken>,
    ): Int {
        val quote = text[start]
        var i = start + 1
        while (i < end) {
            val c = text[i]
            if (quote == '"' && c == '\\' && i + 1 < end) {
                i += 2
                continue
            }
            if (c == quote) {
                i++
                tokens.add(HpackRawToken(HpackTokens.STRING, start, i, text.subSequence(start, i)))
                return i
            }
            i++
        }
        tokens.add(HpackRawToken(HpackTokens.BAD_STRING, start, end, text.subSequence(start, end)))
        return end
    }

    private fun lexFlow(
        text: CharSequence,
        start: Int,
        end: Int,
        tokens: MutableList<HpackRawToken>,
    ) {
        fun add(type: IElementType, a: Int, b: Int) {
            if (b > a) tokens.add(HpackRawToken(type, a, b, text.subSequence(a, b)))
        }

        var i = start
        while (i < end) {
            val c = text[i]
            when {
                c == ' ' || c == '\t' -> {
                    val s = i
                    while (i < end && (text[i] == ' ' || text[i] == '\t')) i++
                    add(HpackTokens.WHITESPACE, s, i)
                }
                c == '#' && (i == start || text[i - 1] == ' ' || text[i - 1] == '\t') -> {
                    add(HpackTokens.COMMENT, i, end)
                    return
                }
                c == '[' -> {
                    add(HpackTokens.LBRACKET, i, i + 1)
                    i++
                }
                c == ']' -> {
                    add(HpackTokens.RBRACKET, i, i + 1)
                    i++
                }
                c == '{' -> {
                    add(HpackTokens.LBRACE, i, i + 1)
                    i++
                }
                c == '}' -> {
                    add(HpackTokens.RBRACE, i, i + 1)
                    i++
                }
                c == ',' -> {
                    add(HpackTokens.COMMA, i, i + 1)
                    i++
                }
                c == ':' && (i + 1 >= end || text[i + 1] == ' ' || text[i + 1] == '\t' || text[i + 1] == ',' || text[i + 1] == ']' || text[i + 1] == '}') -> {
                    add(HpackTokens.COLON, i, i + 1)
                    i++
                }
                c == '"' || c == '\'' -> {
                    i = lexQuoted(text, i, end, tokens)
                }
                else -> {
                    val s = i
                    while (i < end) {
                        val ch = text[i]
                        if (ch == ',' || ch == '[' || ch == ']' || ch == '{' || ch == '}' || ch == '"' || ch == '\'') break
                        if (ch == ':' && (i + 1 >= end || text[i + 1] == ' ' || text[i + 1] == '\t' || text[i + 1] == ',' || text[i + 1] == ']' || text[i + 1] == '}')) break
                        i++
                    }
                    var e = i
                    while (e > s && (text[e - 1] == ' ' || text[e - 1] == '\t')) e--
                    if (e > s) {
                        add(HpackTokens.PLAIN, s, e)
                        if (e < i) add(HpackTokens.WHITESPACE, e, i)
                    }
                }
            }
        }
    }
}

class HpackLexer : LexerBase() {
    private var buffer: CharSequence = ""
    private var bufferEnd = 0
    private var tokens: List<HpackRawToken> = emptyList()
    private var index = 0

    override fun start(buffer: CharSequence, startOffset: Int, endOffset: Int, initialState: Int) {
        this.buffer = buffer
        this.bufferEnd = endOffset
        this.tokens = HpackTokenizer.tokenize(buffer.subSequence(0, endOffset))
        this.index = if (initialState <= 0) 0 else (initialState - 1).coerceIn(0, tokens.size)
    }

    override fun getState(): Int = index + 1

    override fun getTokenType(): IElementType? = tokens.getOrNull(index)?.type

    override fun getTokenStart(): Int = tokens.getOrNull(index)?.start ?: bufferEnd

    override fun getTokenEnd(): Int = tokens.getOrNull(index)?.end ?: bufferEnd

    override fun advance() {
        if (index < tokens.size) index++
    }

    override fun getBufferSequence(): CharSequence = buffer

    override fun getBufferEnd(): Int = bufferEnd
}
