package boo.fox.haskelllsp.runconfiguration

import com.intellij.psi.PsiFile

/**
 * Shared heuristic for detecting a Haskell file that defines `main`
 * (used by the Cabal and runghc run configuration producers).
 */
object HaskellMainFileDetector {

    fun isMainFile(psiFile: PsiFile): Boolean {
        val name = psiFile.name
        if (name.equals("Main.hs", ignoreCase = true)) {
            return true
        }
        val text = try { psiFile.text } catch (_: Exception) { "" }
        return text.contains("main =") || text.contains("main::")
    }
}
