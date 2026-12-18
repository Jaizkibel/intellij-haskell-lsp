package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType

class HpackSyntaxHighlighter : SyntaxHighlighterBase() {
    companion object {
        val Key: TextAttributesKey = createTextAttributesKey("HPACK_KEY", DefaultLanguageHighlighterColors.KEYWORD)
        val String: TextAttributesKey = createTextAttributesKey("HPACK_STRING", DefaultLanguageHighlighterColors.STRING)
        val Comment: TextAttributesKey = createTextAttributesKey("HPACK_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT)
        val Punctuation: TextAttributesKey = createTextAttributesKey("HPACK_PUNCTUATION", DefaultLanguageHighlighterColors.PREDEFINED_SYMBOL)
        val Dash: TextAttributesKey = createTextAttributesKey("HPACK_DASH", DefaultLanguageHighlighterColors.OPERATION_SIGN)
        val BlockScalar: TextAttributesKey = createTextAttributesKey("HPACK_BLOCK_SCALAR", DefaultLanguageHighlighterColors.STRING)
        val Error: TextAttributesKey = createTextAttributesKey("HPACK_ERROR", HighlighterColors.BAD_CHARACTER)

        private val KEY_KEYS = pack(Key)
        private val STRING_KEYS = pack(String)
        private val COMMENT_KEYS = pack(Comment)
        private val PUNCT_KEYS = pack(Punctuation)
        private val DASH_KEYS = pack(Dash)
        private val BLOCK_KEYS = pack(BlockScalar)
        private val ERROR_KEYS = pack(Error)
        private val EMPTY_KEYS = emptyArray<TextAttributesKey>()
    }

    override fun getHighlightingLexer(): Lexer = boo.fox.haskelllsp.hpack.lexer.HpackLexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return when (tokenType) {
            HpackTokens.KEY -> KEY_KEYS
            HpackTokens.PLAIN, HpackTokens.STRING -> STRING_KEYS
            HpackTokens.COMMENT -> COMMENT_KEYS
            HpackTokens.COLON, HpackTokens.COMMA,
            HpackTokens.LBRACKET, HpackTokens.RBRACKET,
            HpackTokens.LBRACE, HpackTokens.RBRACE -> PUNCT_KEYS
            HpackTokens.DASH -> DASH_KEYS
            HpackTokens.BLOCK_TEXT -> BLOCK_KEYS
            HpackTokens.BAD_STRING, HpackTokens.BAD, TokenType.BAD_CHARACTER -> ERROR_KEYS
            else -> EMPTY_KEYS
        }
    }
}
