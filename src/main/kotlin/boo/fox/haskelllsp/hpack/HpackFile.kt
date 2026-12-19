package boo.fox.haskelllsp.hpack

import com.intellij.extapi.psi.PsiFileBase
import com.intellij.psi.FileViewProvider

class HpackFile(viewProvider: FileViewProvider) : PsiFileBase(viewProvider, HpackLanguage.INSTANCE) {
    override fun getFileType() = HpackFileType.INSTANCE
    override fun toString() = "hpack package.yaml File"
}
