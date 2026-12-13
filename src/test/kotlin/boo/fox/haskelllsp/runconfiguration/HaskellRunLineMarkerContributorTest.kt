package boo.fox.haskelllsp.runconfiguration

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiRecursiveElementWalkingVisitor
import com.intellij.psi.impl.source.tree.LeafPsiElement
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@TestApplication
class HaskellRunLineMarkerContributorTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    private val contributor = HaskellRunLineMarkerContributor()

    @Test
    fun testInfoForMainTypeSignatureAndDefinition() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmain :: IO ()\nmain = do\n  putStrLn \"hi\"\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        // Both the type signature and the definition of `main` get a gutter icon.
        assertEquals(listOf(true, true), infos)
    }

    @Test
    fun testNoInfoForMainUsage() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nother :: IO ()\nother = main\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertEquals(listOf(false), infos)
    }

    @Test
    fun testNoInfoForSimilarlyNamedIdentifier() {
        val file = myFixture.configureByText(
            "Main.hs",
            "module Main where\n\nmainly :: Int\nmainly = 42\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertTrue(infos.isEmpty())
        assertNull(infos.firstOrNull())
    }

    @Test
    fun testInfoWithoutModuleHeader() {
        val file = myFixture.configureByText(
            "Main.hs",
            "main :: IO ()\nmain = pure ()\n"
        )

        val infos = ReadAction.compute<List<Boolean>, RuntimeException> {
            findMainLeaves(file).map { contributor.getInfo(it) != null }
        }

        assertEquals(listOf(true, true), infos)
        assertNotNull(infos)
    }

    private fun findMainLeaves(file: PsiFile): List<PsiElement> {
        val leaves = mutableListOf<PsiElement>()
        file.accept(object : PsiRecursiveElementWalkingVisitor() {
            override fun visitElement(element: PsiElement) {
                if (element is LeafPsiElement && element.text == "main") {
                    leaves.add(element)
                }
                super.visitElement(element)
            }
        })
        return leaves
    }
}
