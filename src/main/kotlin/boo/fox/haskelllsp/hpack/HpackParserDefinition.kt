package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.hpack.lexer.HpackLexer
import boo.fox.haskelllsp.hpack.lexer.HpackTokens
import boo.fox.haskelllsp.hpack.parser.HpackParser
import boo.fox.haskelllsp.hpack.psi.HpackTypes
import com.intellij.lang.ASTNode
import com.intellij.lang.ParserDefinition
import com.intellij.lang.PsiParser
import com.intellij.lexer.Lexer
import com.intellij.openapi.project.Project
import com.intellij.psi.FileViewProvider
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.tree.IFileElementType
import com.intellij.psi.tree.TokenSet

class HpackParserDefinition : ParserDefinition {
    private val FILE = IFileElementType(HpackLanguage.INSTANCE)

    override fun createLexer(project: Project?): Lexer = HpackLexer()

    override fun createParser(project: Project?): PsiParser = HpackParser()

    override fun getFileNodeType(): IFileElementType = FILE

    override fun getCommentTokens(): TokenSet = TokenSet.create(HpackTokens.COMMENT)

    override fun getStringLiteralElements(): TokenSet = TokenSet.create(HpackTokens.STRING)

    override fun createElement(node: ASTNode): PsiElement = HpackTypes.Factory.createElement(node)

    override fun createFile(viewProvider: FileViewProvider): PsiFile = HpackFile(viewProvider)
}
