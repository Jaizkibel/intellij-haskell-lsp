package boo.fox.haskelllsp.language

import boo.fox.haskelllsp.language.psi.HaskellTypes
import com.intellij.lang.BracePair
import com.intellij.lang.PairedBraceMatcher
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.tree.TokenSet

class HaskellPairedBraceMatcher : PairedBraceMatcher {
    override fun getPairs(): Array<BracePair> = PAIRS

    override fun isPairedBracesAllowedBeforeType(
        lbraceType: IElementType,
        contextType: IElementType?,
    ): Boolean {
        return contextType == null || ALLOWED_BEFORE.contains(contextType)
    }

    override fun getCodeConstructStart(file: PsiFile, openingBraceOffset: Int): Int {
        return openingBraceOffset
    }

    companion object {
        private val PAIRS = arrayOf(
            BracePair(HaskellTypes.HS_LEFT_PAREN, HaskellTypes.HS_RIGHT_PAREN, true),
            BracePair(HaskellTypes.HS_LEFT_BRACKET, HaskellTypes.HS_RIGHT_BRACKET, true),
            BracePair(HaskellTypes.HS_LEFT_BRACE, HaskellTypes.HS_RIGHT_BRACE, true),
        )

        private val ALLOWED_BEFORE = TokenSet.create(
            TokenType.WHITE_SPACE,
            HaskellTypes.HS_NEWLINE,
            HaskellTypes.HS_COMMENT,
            HaskellTypes.HS_NCOMMENT,
            HaskellTypes.HS_NOT_TERMINATED_COMMENT,
            HaskellTypes.HS_HADDOCK,
            HaskellTypes.HS_NHADDOCK,
            HaskellTypes.HS_COMMA,
            HaskellTypes.HS_SEMICOLON,
            HaskellTypes.HS_DOT,
            HaskellTypes.HS_LEFT_BRACE,
            HaskellTypes.HS_RIGHT_PAREN,
            HaskellTypes.HS_RIGHT_BRACKET,
            HaskellTypes.HS_RIGHT_BRACE,
        )
    }
}
