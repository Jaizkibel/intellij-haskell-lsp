package boo.fox.haskelllsp.hpack.lexer

import boo.fox.haskelllsp.hpack.HpackLanguage
import com.intellij.psi.tree.IElementType

class HpackElementType(debugName: String) : IElementType(debugName, HpackLanguage.INSTANCE) {
    override fun toString(): String = "HpackElementType.$debugName"
}

object HpackTokens {
    @JvmField val WHITESPACE = HpackElementType("HP_WHITESPACE")
    @JvmField val NEWLINE = HpackElementType("HP_NEWLINE")
    @JvmField val COMMENT = HpackElementType("HP_COMMENT")
    @JvmField val KEY = HpackElementType("HP_KEY")
    @JvmField val PLAIN = HpackElementType("HP_PLAIN")
    @JvmField val STRING = HpackElementType("HP_STRING")
    @JvmField val BLOCK_TEXT = HpackElementType("HP_BLOCK_TEXT")
    @JvmField val DASH = HpackElementType("HP_DASH")
    @JvmField val COLON = HpackElementType("HP_COLON")
    @JvmField val COMMA = HpackElementType("HP_COMMA")
    @JvmField val LBRACKET = HpackElementType("HP_LBRACKET")
    @JvmField val RBRACKET = HpackElementType("HP_RBRACKET")
    @JvmField val LBRACE = HpackElementType("HP_LBRACE")
    @JvmField val RBRACE = HpackElementType("HP_RBRACE")
    @JvmField val BAD_STRING = HpackElementType("HP_BAD_STRING")
    @JvmField val BAD = HpackElementType("HP_BAD")
}
