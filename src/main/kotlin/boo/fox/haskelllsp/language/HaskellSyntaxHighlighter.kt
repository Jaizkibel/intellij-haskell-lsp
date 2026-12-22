package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.language.psi.HaskellTypes
import com.intellij.lexer.Lexer
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType

class HaskellSyntaxHighlighter : SyntaxHighlighterBase() {
    companion object {
        val Illegal: TextAttributesKey = createTextAttributesKey("HS_ILLEGAL", HighlighterColors.BAD_CHARACTER)
        val Comment: TextAttributesKey = createTextAttributesKey("HS_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT)
        val BlockComment: TextAttributesKey = createTextAttributesKey("HS_NCOMMENT", DefaultLanguageHighlighterColors.BLOCK_COMMENT)
        val DocComment: TextAttributesKey = createTextAttributesKey("HS_HADDOCK", DefaultLanguageHighlighterColors.DOC_COMMENT)
        val BlockDocComment: TextAttributesKey = createTextAttributesKey("HS_NHADDOCK", DefaultLanguageHighlighterColors.DOC_COMMENT)
        val String: TextAttributesKey = createTextAttributesKey("HS_STRING", DefaultLanguageHighlighterColors.STRING)
        val Character: TextAttributesKey = createTextAttributesKey("HS_CHARACTER", DefaultLanguageHighlighterColors.STRING)
        val Number: TextAttributesKey = createTextAttributesKey("HS_NUMBER", DefaultLanguageHighlighterColors.NUMBER)
        val Keyword: TextAttributesKey = createTextAttributesKey("HS_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD)
        val FunctionName: TextAttributesKey = createTextAttributesKey("HS_FUNCTION_NAME", DefaultLanguageHighlighterColors.FUNCTION_DECLARATION)
        val Parentheses: TextAttributesKey = createTextAttributesKey("HS_PARENTHESES", DefaultLanguageHighlighterColors.PARENTHESES)
        val Brace: TextAttributesKey = createTextAttributesKey("HS_BRACE", DefaultLanguageHighlighterColors.BRACES)
        val Bracket: TextAttributesKey = createTextAttributesKey("HS_BRACKET", DefaultLanguageHighlighterColors.BRACKETS)
        val Comma: TextAttributesKey = createTextAttributesKey("HS_COMMA", DefaultLanguageHighlighterColors.COMMA)
        val Semicolon: TextAttributesKey = createTextAttributesKey("HS_SEMICOLON", DefaultLanguageHighlighterColors.SEMICOLON)
        val Dot: TextAttributesKey = createTextAttributesKey("HS_DOT", DefaultLanguageHighlighterColors.DOT)
        val Variable: TextAttributesKey = createTextAttributesKey("HS_VARIABLE", DefaultLanguageHighlighterColors.IDENTIFIER)
        // CLASS_NAME is intentionally left without a color by several bundled schemes (e.g. the
        // default Dark scheme), which made all type/constructor tokens render as plain text.
        val Constructor: TextAttributesKey = createTextAttributesKey("HS_CONSTRUCTOR", DefaultLanguageHighlighterColors.INSTANCE_FIELD)
        val Operator: TextAttributesKey = createTextAttributesKey("HS_OPERATOR", DefaultLanguageHighlighterColors.OPERATION_SIGN)
        val ReservedSymbol: TextAttributesKey = createTextAttributesKey("HS_SYMBOL", DefaultLanguageHighlighterColors.PREDEFINED_SYMBOL)
        val Pragma: TextAttributesKey = createTextAttributesKey("HS_PRAGMA", DefaultLanguageHighlighterColors.METADATA)
        val Directive: TextAttributesKey = createTextAttributesKey("HS_DIRECTIVE", DefaultLanguageHighlighterColors.METADATA)
        val Quasiquote: TextAttributesKey = createTextAttributesKey("HS_QUASI_QUOTES", DefaultLanguageHighlighterColors.METADATA)
        val Default: TextAttributesKey = createTextAttributesKey("HS_DEFAULT", HighlighterColors.TEXT)

        private val ILLEGAL_KEYS = pack(Illegal)
        private val COMMENT_KEYS = pack(Comment)
        private val BLOCK_COMMENT_KEYS = pack(BlockComment)
        private val DOC_COMMENT_KEYS = pack(DocComment)
        private val BLOCK_DOC_COMMENT_KEYS = pack(BlockDocComment)
        private val STRING_KEYS = pack(String)
        private val CHARACTER_KEYS = pack(Character)
        private val NUMBER_KEYS = pack(Number)
        private val KEYWORD_KEYS = pack(Keyword)
        private val PARENTHESES_KEYS = pack(Parentheses)
        private val BRACE_KEYS = pack(Brace)
        private val BRACKET_KEYS = pack(Bracket)
        private val COMMA_KEYS = pack(Comma)
        private val SEMICOLON_KEYS = pack(Semicolon)
        private val DOT_KEYS = pack(Dot)
        private val VARIABLE_KEYS = pack(Variable)
        private val CONSTRUCTOR_KEYS = pack(Constructor)
        private val OPERATOR_KEYS = pack(Operator)
        private val RESERVED_SYMBOL_KEYS = pack(ReservedSymbol)
        private val PRAGMA_KEYS = pack(Pragma)
        private val DIRECTIVE_KEYS = pack(Directive)
        private val QUASIQUOTE_KEYS = pack(Quasiquote)
        private val EMPTY_KEYS = emptyArray<TextAttributesKey>()
    }

    override fun getHighlightingLexer(): Lexer {
        return HaskellLexerAdapter()
    }

    override fun getTokenHighlights(tokenType: IElementType): Array<out TextAttributesKey> {
        return when (tokenType) {
            TokenType.BAD_CHARACTER,
            HaskellTypes.HS_NOT_TERMINATED_COMMENT,
            HaskellTypes.HS_NOT_TERMINATED_QQ_EXPRESSION -> ILLEGAL_KEYS

            HaskellTypes.HS_COMMENT -> COMMENT_KEYS
            HaskellTypes.HS_NCOMMENT -> BLOCK_COMMENT_KEYS
            HaskellTypes.HS_HADDOCK -> DOC_COMMENT_KEYS
            HaskellTypes.HS_NHADDOCK -> BLOCK_DOC_COMMENT_KEYS

            HaskellTypes.HS_STRING_LITERAL,
            HaskellTypes.HS_DOUBLE_QUOTES -> STRING_KEYS
            HaskellTypes.HS_CHARACTER_LITERAL -> CHARACTER_KEYS

            HaskellTypes.HS_DECIMAL,
            HaskellTypes.HS_HEXADECIMAL,
            HaskellTypes.HS_OCTAL,
            HaskellTypes.HS_FLOAT -> NUMBER_KEYS

            HaskellTypes.HS_IMPORT,
            HaskellTypes.HS_MODULE,
            HaskellTypes.HS_WHERE,
            HaskellTypes.HS_DO,
            HaskellTypes.HS_LET,
            HaskellTypes.HS_IN,
            HaskellTypes.HS_OF,
            HaskellTypes.HS_THEN,
            HaskellTypes.HS_ELSE,
            HaskellTypes.HS_CASE,
            HaskellTypes.HS_IF,
            HaskellTypes.HS_DATA,
            HaskellTypes.HS_TYPE,
            HaskellTypes.HS_NEWTYPE,
            HaskellTypes.HS_CLASS,
            HaskellTypes.HS_INSTANCE,
            HaskellTypes.HS_DEFAULT,
            HaskellTypes.HS_DERIVING,
            HaskellTypes.HS_FORALL,
            HaskellTypes.HS_INFIX,
            HaskellTypes.HS_INFIXL,
            HaskellTypes.HS_INFIXR,
            HaskellTypes.HS_TYPE_FAMILY,
            HaskellTypes.HS_TYPE_INSTANCE,
            HaskellTypes.HS_FOREIGN_EXPORT,
            HaskellTypes.HS_FOREIGN_IMPORT -> KEYWORD_KEYS

            HaskellTypes.HS_LEFT_PAREN,
            HaskellTypes.HS_RIGHT_PAREN -> PARENTHESES_KEYS

            HaskellTypes.HS_LEFT_BRACE,
            HaskellTypes.HS_RIGHT_BRACE -> BRACE_KEYS

            HaskellTypes.HS_LEFT_BRACKET,
            HaskellTypes.HS_RIGHT_BRACKET -> BRACKET_KEYS

            HaskellTypes.HS_COMMA -> COMMA_KEYS
            HaskellTypes.HS_SEMICOLON -> SEMICOLON_KEYS
            HaskellTypes.HS_DOT -> DOT_KEYS

            HaskellTypes.HS_CON_ID -> CONSTRUCTOR_KEYS
            HaskellTypes.HS_CONSYM_ID -> OPERATOR_KEYS
            HaskellTypes.HS_VAR_ID -> VARIABLE_KEYS
            HaskellTypes.HS_VARSYM_ID -> OPERATOR_KEYS

            HaskellTypes.HS_COLON_COLON,
            HaskellTypes.HS_LEFT_ARROW,
            HaskellTypes.HS_RIGHT_ARROW,
            HaskellTypes.HS_DOUBLE_RIGHT_ARROW -> RESERVED_SYMBOL_KEYS

            HaskellTypes.HS_EQUAL,
            HaskellTypes.HS_AT,
            HaskellTypes.HS_BACKSLASH,
            HaskellTypes.HS_VERTICAL_BAR,
            HaskellTypes.HS_TILDE,
            HaskellTypes.HS_DASH,
            HaskellTypes.HS_HASH,
            HaskellTypes.HS_QUOTE,
            HaskellTypes.HS_BACKQUOTE -> OPERATOR_KEYS

            HaskellTypes.HS_PRAGMA_START,
            HaskellTypes.HS_PRAGMA_END,
            HaskellTypes.HS_ONE_PRAGMA,
            HaskellTypes.HS_PRAGMA_SEP -> PRAGMA_KEYS

            HaskellTypes.HS_DIRECTIVE,
            HaskellTypes.HS_INCLUDE_DIRECTIVE -> DIRECTIVE_KEYS

            HaskellTypes.HS_QUASIQUOTE -> QUASIQUOTE_KEYS

            HaskellTypes.HS_UNDERSCORE,
            HaskellTypes.HS_LIST_COMPREHENSION,
            HaskellTypes.HS_NEWLINE,
            TokenType.WHITE_SPACE -> EMPTY_KEYS

            else -> EMPTY_KEYS
        }
    }
}
