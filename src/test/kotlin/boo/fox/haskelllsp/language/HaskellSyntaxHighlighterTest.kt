package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.language.psi.HaskellTypes
import com.intellij.psi.TokenType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HaskellSyntaxHighlighterTest {

    private val highlighter = HaskellSyntaxHighlighter()

    @Test
    fun testHighlightingLexer() {
        val lexer = highlighter.highlightingLexer
        assertTrue("Highlighting lexer should be HaskellLexerAdapter", lexer is HaskellLexerAdapter)
    }

    @Test
    fun testKeywords() {
        val keywordTokens = listOf(
            HaskellTypes.HS_CASE,
            HaskellTypes.HS_CLASS,
            HaskellTypes.HS_DATA,
            HaskellTypes.HS_DEFAULT,
            HaskellTypes.HS_DERIVING,
            HaskellTypes.HS_DO,
            HaskellTypes.HS_ELSE,
            HaskellTypes.HS_FORALL,
            HaskellTypes.HS_FOREIGN_EXPORT,
            HaskellTypes.HS_FOREIGN_IMPORT,
            HaskellTypes.HS_IF,
            HaskellTypes.HS_IMPORT,
            HaskellTypes.HS_IN,
            HaskellTypes.HS_INFIX,
            HaskellTypes.HS_INFIXL,
            HaskellTypes.HS_INFIXR,
            HaskellTypes.HS_INSTANCE,
            HaskellTypes.HS_LET,
            HaskellTypes.HS_MODULE,
            HaskellTypes.HS_NEWTYPE,
            HaskellTypes.HS_OF,
            HaskellTypes.HS_THEN,
            HaskellTypes.HS_TYPE,
            HaskellTypes.HS_TYPE_FAMILY,
            HaskellTypes.HS_TYPE_INSTANCE,
            HaskellTypes.HS_WHERE
        )

        for (token in keywordTokens) {
            val highlights = highlighter.getTokenHighlights(token)
            assertEquals("Token $token should highlight as KEYWORD", 1, highlights.size)
            assertEquals(HaskellSyntaxHighlighter.Keyword, highlights[0])
        }
    }

    @Test
    fun testLiterals() {
        val numberTokens = listOf(
            HaskellTypes.HS_DECIMAL,
            HaskellTypes.HS_HEXADECIMAL,
            HaskellTypes.HS_OCTAL,
            HaskellTypes.HS_FLOAT
        )
        for (token in numberTokens) {
            val highlights = highlighter.getTokenHighlights(token)
            assertEquals("Token $token should highlight as NUMBER", 1, highlights.size)
            assertEquals(HaskellSyntaxHighlighter.Number, highlights[0])
        }

        val stringHighlights = highlighter.getTokenHighlights(HaskellTypes.HS_STRING_LITERAL)
        assertEquals(1, stringHighlights.size)
        assertEquals(HaskellSyntaxHighlighter.String, stringHighlights[0])

        val charHighlights = highlighter.getTokenHighlights(HaskellTypes.HS_CHARACTER_LITERAL)
        assertEquals(1, charHighlights.size)
        assertEquals(HaskellSyntaxHighlighter.Character, charHighlights[0])
    }

    @Test
    fun testComments() {
        assertEquals(HaskellSyntaxHighlighter.Comment, highlighter.getTokenHighlights(HaskellTypes.HS_COMMENT)[0])
        assertEquals(HaskellSyntaxHighlighter.BlockComment, highlighter.getTokenHighlights(HaskellTypes.HS_NCOMMENT)[0])
        assertEquals(HaskellSyntaxHighlighter.DocComment, highlighter.getTokenHighlights(HaskellTypes.HS_HADDOCK)[0])
        assertEquals(HaskellSyntaxHighlighter.BlockDocComment, highlighter.getTokenHighlights(HaskellTypes.HS_NHADDOCK)[0])
    }

    @Test
    fun testIdentifiersAndConstructors() {
        assertEquals(HaskellSyntaxHighlighter.Constructor, highlighter.getTokenHighlights(HaskellTypes.HS_CON_ID)[0])
        assertEquals(HaskellSyntaxHighlighter.Variable, highlighter.getTokenHighlights(HaskellTypes.HS_VAR_ID)[0])
    }

    @Test
    fun testConstructorFallsBackToAColoredAttribute() {
        // Several bundled color schemes (e.g. Dark) leave CLASS_NAME uncolored, which used to
        // make all types and constructors render as plain text in the editor.
        assertSame(
            com.intellij.openapi.editor.DefaultLanguageHighlighterColors.INSTANCE_FIELD,
            HaskellSyntaxHighlighter.Constructor.fallbackAttributeKey
        )
    }

    @Test
    fun testOperatorsAndReservedSymbols() {
        val reservedSymbols = listOf(
            HaskellTypes.HS_COLON_COLON,
            HaskellTypes.HS_LEFT_ARROW,
            HaskellTypes.HS_RIGHT_ARROW,
            HaskellTypes.HS_DOUBLE_RIGHT_ARROW
        )
        for (token in reservedSymbols) {
            val highlights = highlighter.getTokenHighlights(token)
            assertEquals("Token $token should highlight as RESERVED_SYMBOL", 1, highlights.size)
            assertEquals(HaskellSyntaxHighlighter.ReservedSymbol, highlights[0])
        }

        val operators = listOf(
            HaskellTypes.HS_VARSYM_ID,
            HaskellTypes.HS_CONSYM_ID,
            HaskellTypes.HS_EQUAL,
            HaskellTypes.HS_AT,
            HaskellTypes.HS_BACKSLASH,
            HaskellTypes.HS_VERTICAL_BAR,
            HaskellTypes.HS_TILDE,
            HaskellTypes.HS_DASH,
            HaskellTypes.HS_HASH,
            HaskellTypes.HS_QUOTE,
            HaskellTypes.HS_BACKQUOTE
        )
        for (token in operators) {
            val highlights = highlighter.getTokenHighlights(token)
            assertEquals("Token $token should highlight as OPERATOR", 1, highlights.size)
            assertEquals(HaskellSyntaxHighlighter.Operator, highlights[0])
        }
    }

    @Test
    fun testPunctuation() {
        assertEquals(HaskellSyntaxHighlighter.Parentheses, highlighter.getTokenHighlights(HaskellTypes.HS_LEFT_PAREN)[0])
        assertEquals(HaskellSyntaxHighlighter.Parentheses, highlighter.getTokenHighlights(HaskellTypes.HS_RIGHT_PAREN)[0])
        assertEquals(HaskellSyntaxHighlighter.Brace, highlighter.getTokenHighlights(HaskellTypes.HS_LEFT_BRACE)[0])
        assertEquals(HaskellSyntaxHighlighter.Brace, highlighter.getTokenHighlights(HaskellTypes.HS_RIGHT_BRACE)[0])
        assertEquals(HaskellSyntaxHighlighter.Bracket, highlighter.getTokenHighlights(HaskellTypes.HS_LEFT_BRACKET)[0])
        assertEquals(HaskellSyntaxHighlighter.Bracket, highlighter.getTokenHighlights(HaskellTypes.HS_RIGHT_BRACKET)[0])
        assertEquals(HaskellSyntaxHighlighter.Comma, highlighter.getTokenHighlights(HaskellTypes.HS_COMMA)[0])
        assertEquals(HaskellSyntaxHighlighter.Semicolon, highlighter.getTokenHighlights(HaskellTypes.HS_SEMICOLON)[0])
        assertEquals(HaskellSyntaxHighlighter.Dot, highlighter.getTokenHighlights(HaskellTypes.HS_DOT)[0])
    }

    @Test
    fun testPragmasAndDirectives() {
        assertEquals(HaskellSyntaxHighlighter.Pragma, highlighter.getTokenHighlights(HaskellTypes.HS_PRAGMA_START)[0])
        assertEquals(HaskellSyntaxHighlighter.Pragma, highlighter.getTokenHighlights(HaskellTypes.HS_PRAGMA_END)[0])
        assertEquals(HaskellSyntaxHighlighter.Pragma, highlighter.getTokenHighlights(HaskellTypes.HS_ONE_PRAGMA)[0])
        assertEquals(HaskellSyntaxHighlighter.Pragma, highlighter.getTokenHighlights(HaskellTypes.HS_PRAGMA_SEP)[0])

        assertEquals(HaskellSyntaxHighlighter.Directive, highlighter.getTokenHighlights(HaskellTypes.HS_DIRECTIVE)[0])
        assertEquals(HaskellSyntaxHighlighter.Directive, highlighter.getTokenHighlights(HaskellTypes.HS_INCLUDE_DIRECTIVE)[0])

        assertEquals(HaskellSyntaxHighlighter.Quasiquote, highlighter.getTokenHighlights(HaskellTypes.HS_QUASIQUOTE)[0])
    }

    @Test
    fun testErrorsAndBadCharacters() {
        assertEquals(HaskellSyntaxHighlighter.Illegal, highlighter.getTokenHighlights(TokenType.BAD_CHARACTER)[0])
        assertEquals(HaskellSyntaxHighlighter.Illegal, highlighter.getTokenHighlights(HaskellTypes.HS_NOT_TERMINATED_COMMENT)[0])
        assertEquals(HaskellSyntaxHighlighter.Illegal, highlighter.getTokenHighlights(HaskellTypes.HS_NOT_TERMINATED_QQ_EXPRESSION)[0])
    }

    @Test
    fun testEmptyHighlights() {
        assertEquals(0, highlighter.getTokenHighlights(TokenType.WHITE_SPACE).size)
        assertEquals(0, highlighter.getTokenHighlights(HaskellTypes.HS_NEWLINE).size)
        assertEquals(0, highlighter.getTokenHighlights(HaskellTypes.HS_UNDERSCORE).size)
        assertEquals(0, highlighter.getTokenHighlights(null).size)
    }

    @Test
    fun testArrayCaching() {
        // Repeated calls must return the same cached array instance (zero allocation)
        val first = highlighter.getTokenHighlights(HaskellTypes.HS_DATA)
        val second = highlighter.getTokenHighlights(HaskellTypes.HS_DATA)
        assertSame("Cached array must be returned for zero-allocation performance", first, second)
    }
}
