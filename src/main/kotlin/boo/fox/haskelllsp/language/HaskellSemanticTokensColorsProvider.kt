package boo.fox.haskelllsp.language

import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.psi.PsiFile
import com.redhat.devtools.lsp4ij.features.semanticTokens.SemanticTokensColorsProvider

/**
 * Maps the semantic token types reported by haskell-language-server to the
 * [TextAttributesKey]s of the Haskell syntax highlighter.
 *
 * Without this provider LSP4IJ falls back to its own `LSP_*` keys, which are not
 * configurable from the Haskell color settings page and are rendered as plain text
 * by some color schemes (e.g. the default Dark scheme does not define a color for
 * class names). As a result, types/functions lost their highlighting in the editor
 * even though the Haskell color settings page showed them correctly.
 */
class HaskellSemanticTokensColorsProvider : SemanticTokensColorsProvider {
    override fun getTextAttributesKey(
        tokenType: String,
        tokenModifiers: List<String>,
        file: PsiFile,
    ): TextAttributesKey? = when (tokenType) {
        // Module names and types/classes/constructors
        "namespace",
        "type",
        "class",
        "enum",
        "interface",
        "struct",
        "enumMember",
        "macro" -> HaskellSyntaxHighlighter.Constructor

        // Values
        "variable",
        "parameter",
        "typeParameter",
        "property" -> HaskellSyntaxHighlighter.Variable

        // Function-like bindings
        "function",
        "method" -> HaskellSyntaxHighlighter.FunctionName

        "keyword",
        "modifier" -> HaskellSyntaxHighlighter.Keyword

        "comment" -> HaskellSyntaxHighlighter.Comment
        "string",
        "regexp" -> HaskellSyntaxHighlighter.String
        "number" -> HaskellSyntaxHighlighter.Number
        "operator" -> HaskellSyntaxHighlighter.Operator

        else -> null
    }
}
