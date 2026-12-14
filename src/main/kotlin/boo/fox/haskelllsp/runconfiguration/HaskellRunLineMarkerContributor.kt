package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.lineMarker.ExecutorAction
import com.intellij.execution.lineMarker.RunLineMarkerContributor
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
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

        // The `main` token sits several levels below its declaration
        // (varid -> q_name -> ... -> type_signature/expression), whose text
        // starts with `main` and contains `=` (definition) or `::` (signature).
        // Walk up to (but not into) the file looking for that declaration;
        // stopping below the file avoids matching a mere usage of `main`
        // in a file that itself starts with a `main` declaration.
        var ancestor: PsiElement? = element.parent
        while (ancestor != null && ancestor !is PsiFile) {
            val ancestorText = ancestor.text.trimStart()
            if (ancestorText.startsWith("main") && (ancestorText.contains("=") || ancestorText.contains("::"))) {
                val actions = ExecutorAction.getActions(0).map { action ->
                    withoutDebugAdapterEntries(action)
                }.toTypedArray()
                return Info(
                    AllIcons.RunConfigurations.TestState.Run,
                    actions
                ) { "Run/Debug" }
            }
            ancestor = ancestor.parent
        }

        return null
    }

    /**
     * Replaces the platform Run executor action with [HaskellRunContextAction]
     * so Debug Adapter Protocol configurations don't appear in the Run
     * sub-dropdown. Other executors (Debug, Coverage, ...) keep the
     * platform's default actions.
     */
    private fun withoutDebugAdapterEntries(action: AnAction): AnAction {
        val executorAction = action as? ExecutorAction ?: return action
        val executor = executorAction.executor
        if (executor.id != DefaultRunExecutor.EXECUTOR_ID) return action
        return ExecutorAction.wrap(HaskellRunContextAction(executor), executor, executorAction.order)
    }
}
