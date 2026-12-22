package boo.fox.haskelllsp.hpack

import com.intellij.lang.Language

class HpackLanguage : Language("hpack") {
    companion object {
        val INSTANCE = HpackLanguage()
    }
}
