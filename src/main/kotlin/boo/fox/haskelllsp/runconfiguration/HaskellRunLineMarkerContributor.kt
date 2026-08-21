package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.lineMarker.ExecutorAction
import com.intellij.execution.lineMarker.RunLineMarkerContributor
import com.intellij.icons.AllIcons
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement

class HaskellRunLineMarkerContributor : RunLineMarkerContributor() {
    override fun getInfo(element: PsiElement): Info? {
        if (element !is LeafPsiElement) return null

        // Only target 'main' identifiers in Haskell source files
        val text = element.text
        if (text != "main") return null

        val containingFile = element.containingFile ?: return null
        val fileName = containingFile.name
        if (!fileName.endsWith(".hs") && !fileName.endsWith(".lhs")) return null

        // Check if this element is part of a main function definition
        val parent = element.parent ?: return null
        val parentText = parent.text
        if (parentText.startsWith("main") && (parentText.contains("=") || parentText.contains("::"))) {
            val actions = ExecutorAction.getActions(0)
            return Info(
                AllIcons.RunConfigurations.TestState.Run,
                actions
            ) { "Run 'Cabal'" }
        }

        return null
    }
}
