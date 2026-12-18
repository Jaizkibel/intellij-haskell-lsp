package boo.fox.haskelllsp.hpack

import boo.fox.haskelllsp.Icons
import com.intellij.openapi.fileTypes.LanguageFileType
import javax.swing.Icon

class HpackFileType : LanguageFileType(HpackLanguage.INSTANCE) {
    companion object {
        val INSTANCE = HpackFileType()
    }

    override fun getName(): String = "hpack package.yaml"

    override fun getDescription(): String = "hpack package.yaml file"

    override fun getDefaultExtension(): String = "yaml"

    override fun getIcon(): Icon = Icons.Cabal
}
