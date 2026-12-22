package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.lexer.HpackLexer
import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import boo.fox.haskelllsp.hpack.lexer.HpackTokenizer
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@TestApplication
class HpackLexerTest {
    @Test
    fun `tokenizes mapping keys and values`() {
        val tokens = HpackTokenizer.tokenize("name: example\nversion: 0.5\n")
        val types = tokens.map { it.type }
        assertTrue(types.contains(HpackTokens.KEY))
        assertTrue(types.contains(HpackTokens.COLON))
        assertTrue(types.contains(HpackTokens.PLAIN))
        assertEquals("name", tokens.first { it.type == HpackTokens.KEY }.text.toString())
        assertEquals("example", tokens.filter { it.type == HpackTokens.PLAIN }[0].text.toString())
    }

    @Test
    fun `tokenizes comments and flow sequences`() {
        val tokens = HpackTokenizer.tokenize("other-modules: [Expr, ShuntingYard] # comment\n")
        val plain = tokens.filter { it.type == HpackTokens.PLAIN }.map { it.text.toString() }
        assertEquals(listOf("Expr", "ShuntingYard"), plain)
        assertEquals(1, tokens.count { it.type == HpackTokens.COMMENT })
        assertEquals(1, tokens.count { it.type == HpackTokens.LBRACKET })
        assertEquals(1, tokens.count { it.type == HpackTokens.RBRACKET })
        assertEquals(1, tokens.count { it.type == HpackTokens.COMMA })
    }

    @Test
    fun `tokenizes sequence dash and inline mapping`() {
        val tokens = HpackTokenizer.tokenize("- condition: flag(with-pg)\n  then:\n")
        assertTrue(tokens.any { it.type == HpackTokens.DASH })
        val keys = tokens.filter { it.type == HpackTokens.KEY }.map { it.text.toString() }
        assertEquals(listOf("condition", "then"), keys)
    }

    @Test
    fun `tokenizes block scalar content literally`() {
        val tokens = HpackTokenizer.tokenize("description: |\n  line # not a comment\n  second\nname: x\n")
        val block = tokens.filter { it.type == HpackTokens.BLOCK_TEXT }
        assertEquals(2, block.size)
        assertTrue(block[0].text.contains("# not a comment"))
        assertEquals(0, tokens.count { it.type == HpackTokens.COMMENT })
    }

    @Test
    fun `lexer advances over all tokens`() {
        val lexer = HpackLexer()
        val text = "name: x\nexecutables:\n  app:\n    main: Main.hs\n"
        lexer.start(text)
        var count = 0
        while (lexer.tokenType != null) {
            assertTrue(lexer.tokenEnd > lexer.tokenStart)
            lexer.advance()
            count++
            if (count > 1000) error("Lexer did not finish")
        }
        assertEquals(HpackTokenizer.tokenize(text).size, count)
    }

    @Test
    fun `indent width handles spaces and tabs`() {
        assertEquals(4, HpackTokenizer.indentWidth("    "))
        assertEquals(8, HpackTokenizer.indentWidth("\t"))
        assertEquals(8, HpackTokenizer.indentWidth("    \t"))
    }
}
