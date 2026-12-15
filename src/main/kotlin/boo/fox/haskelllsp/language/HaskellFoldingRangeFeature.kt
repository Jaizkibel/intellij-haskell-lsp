package boo.fox.haskelllsp.language

import com.intellij.psi.PsiFile
import com.redhat.devtools.lsp4ij.client.features.LSPFoldingRangeFeature

/**
 * Disables LSP4IJ's folding range feature for HLS.
 *
 * HLS fails the `textDocument/foldingRange` request with
 * `codeRange: Rule Failed: GetCodeRange` whenever the file has a syntax error.
 * LSP4IJ logs that server error as an internal error for every such request.
 * Folding is served locally by [HaskellFoldingBuilder] instead, independently
 * of the server's ability to parse the file.
 */
class HaskellFoldingRangeFeature : LSPFoldingRangeFeature() {

    override fun isEnabled(file: PsiFile): Boolean = false

    override fun isSupported(file: PsiFile): Boolean = false

    override fun isFoldingRangeSupported(file: PsiFile): Boolean = false
}
