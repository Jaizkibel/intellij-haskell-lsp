package boo.fox.haskelllsp.hpack.psi

import boo.fox.haskelllsp.hpack.lexer.HpackElementType
import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement

object HpackTypes {
    @JvmField val MAPPING = HpackElementType("HP_MAPPING")
    @JvmField val ENTRY = HpackElementType("HP_ENTRY")
    @JvmField val KEY = HpackElementType("HP_KEY_NODE")
    @JvmField val SCALAR = HpackElementType("HP_SCALAR")
    @JvmField val SEQUENCE = HpackElementType("HP_SEQUENCE")
    @JvmField val SEQUENCE_ITEM = HpackElementType("HP_SEQUENCE_ITEM")
    @JvmField val ERROR = HpackElementType("HP_ERROR")

    object Factory {
        fun createElement(node: ASTNode): PsiElement {
            return when (node.elementType) {
                MAPPING -> HpackMapping(node)
                ENTRY -> HpackEntry(node)
                KEY -> HpackKey(node)
                SCALAR -> HpackScalar(node)
                SEQUENCE -> HpackSequence(node)
                SEQUENCE_ITEM -> HpackSequenceItem(node)
                ERROR -> HpackError(node)
                else -> throw IllegalArgumentException("Unknown hpack element type: ${node.elementType}")
            }
        }
    }
}
