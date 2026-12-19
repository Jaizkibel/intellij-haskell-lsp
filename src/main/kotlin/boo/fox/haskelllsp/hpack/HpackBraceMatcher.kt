package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import com.intellij.lang.BracePair
import com.intellij.lang.PairedBraceMatcher
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IElementType

class HpackBraceMatcher : PairedBraceMatcher {
    override fun getPairs(): Array<BracePair> = PAIRS

    override fun isPairedBracesAllowedBeforeType(lbraceType: IElementType, contextType: IElementType?): Boolean = true

    override fun getCodeConstructStart(file: PsiFile, openingBraceOffset: Int): Int = openingBraceOffset

    companion object {
        private val PAIRS = arrayOf(
            BracePair(HpackTokens.LBRACKET, HpackTokens.RBRACKET, true),
            BracePair(HpackTokens.LBRACE, HpackTokens.RBRACE, true),
        )
    }
}
