package boo.fox.haskelllsp.language

import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiFile
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.redhat.devtools.lsp4ij.LanguageServersRegistry
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@TestApplication
class HaskellSemanticTokensColorsProviderTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private val provider = HaskellSemanticTokensColorsProvider()
    private lateinit var psiFile: PsiFile

    @BeforeEach
    fun setUp() {
        psiFile = myFixture.configureByText("Test.hs", "")
    }

    private fun key(tokenType: String) =
        provider.getTextAttributesKey(tokenType, emptyList(), psiFile)

    @Test
    fun testTypesAndConstructorsUseHaskellConstructorColor() {
        listOf("namespace", "type", "class", "enum", "interface", "struct", "enumMember", "macro")
            .forEach { assertEquals(HaskellSyntaxHighlighter.Constructor, key(it), it) }
    }

    @Test
    fun testValuesUseHaskellVariableColor() {
        listOf("variable", "parameter", "typeParameter", "property")
            .forEach { assertEquals(HaskellSyntaxHighlighter.Variable, key(it), it) }
    }

    @Test
    fun testFunctionsUseHaskellFunctionColor() {
        listOf("function", "method")
            .forEach { assertEquals(HaskellSyntaxHighlighter.FunctionName, key(it), it) }
    }

    @Test
    fun testLiteralsAndOperators() {
        assertEquals(HaskellSyntaxHighlighter.Keyword, key("keyword"))
        assertEquals(HaskellSyntaxHighlighter.Comment, key("comment"))
        assertEquals(HaskellSyntaxHighlighter.String, key("string"))
        assertEquals(HaskellSyntaxHighlighter.Number, key("number"))
        assertEquals(HaskellSyntaxHighlighter.Operator, key("operator"))
    }

    @Test
    fun testUnknownTokenTypesFallBackToNativeHighlighting() {
        assertNull(key("unknown"))
    }

    @Test
    fun testProviderIsRegisteredForHaskellLanguageServer() {
        val definition = LanguageServersRegistry.getInstance().getServerDefinition("haskellLanguageServer")
        assertNotNull(definition)
        assertTrue(
            definition!!.semanticTokensColorsProvider is HaskellSemanticTokensColorsProvider,
            "semanticTokensColorsProvider must be registered in plugin.xml",
        )
    }
}
