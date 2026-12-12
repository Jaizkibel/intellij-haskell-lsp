package boo.fox.haskelllsp.language

import com.intellij.psi.PsiFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.redhat.devtools.lsp4ij.LanguageServersRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

class HaskellSemanticTokensColorsProviderTest : BasePlatformTestCase() {
    private val provider = HaskellSemanticTokensColorsProvider()
    private lateinit var psiFile: PsiFile

    override fun setUp() {
        super.setUp()
        psiFile = myFixture.configureByText("Test.hs", "")
    }

    private fun key(tokenType: String) =
        provider.getTextAttributesKey(tokenType, emptyList(), psiFile)

    fun testTypesAndConstructorsUseHaskellConstructorColor() {
        listOf("namespace", "type", "class", "enum", "interface", "struct", "enumMember", "macro")
            .forEach { assertEquals(it, HaskellSyntaxHighlighter.Constructor, key(it)) }
    }

    fun testValuesUseHaskellVariableColor() {
        listOf("variable", "parameter", "typeParameter", "property")
            .forEach { assertEquals(it, HaskellSyntaxHighlighter.Variable, key(it)) }
    }

    fun testFunctionsUseHaskellFunctionColor() {
        listOf("function", "method")
            .forEach { assertEquals(it, HaskellSyntaxHighlighter.FunctionName, key(it)) }
    }

    fun testLiteralsAndOperators() {
        assertEquals(HaskellSyntaxHighlighter.Keyword, key("keyword"))
        assertEquals(HaskellSyntaxHighlighter.Comment, key("comment"))
        assertEquals(HaskellSyntaxHighlighter.String, key("string"))
        assertEquals(HaskellSyntaxHighlighter.Number, key("number"))
        assertEquals(HaskellSyntaxHighlighter.Operator, key("operator"))
    }

    fun testUnknownTokenTypesFallBackToNativeHighlighting() {
        assertNull(key("unknown"))
    }

    fun testProviderIsRegisteredForHaskellLanguageServer() {
        val definition = LanguageServersRegistry.getInstance().getServerDefinition("haskellLanguageServer")
        assertNotNull(definition)
        assertTrue(
            "semanticTokensColorsProvider must be registered in plugin.xml",
            definition!!.semanticTokensColorsProvider is HaskellSemanticTokensColorsProvider,
        )
    }
}
