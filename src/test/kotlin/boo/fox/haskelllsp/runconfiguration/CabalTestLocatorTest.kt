package boo.fox.haskelllsp.runconfiguration

import com.intellij.openapi.application.ReadAction
import com.intellij.openapi.project.Project
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightFixture
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.psi.PsiElement
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.junit5.TestApplication
import com.intellij.testFramework.junit5.fixture.TestFixture
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@TestApplication
class CabalTestLocatorTest {

    private val projectFixture: TestFixture<Project> = codeInsightProjectFixture()
    private val myFixture by codeInsightFixture(projectFixture)

    @Test
    fun testCoordinateParsing() {
        val coord1 = CabalTestLocator.parseFilePathWithCoordinates("test/Spec.hs:24:5")
        assertEquals("test/Spec.hs", coord1.filePath)
        assertEquals(24, coord1.line)
        assertEquals(5, coord1.column)

        val coord2 = CabalTestLocator.parseFilePathWithCoordinates("MathSpec.hs:10")
        assertEquals("MathSpec.hs", coord2.filePath)
        assertEquals(10, coord2.line)
        assertEquals(-1, coord2.column)

        val coord3 = CabalTestLocator.parseFilePathWithCoordinates("/absolute/path/test.hs")
        assertEquals("/absolute/path/test.hs", coord3.filePath)
        assertEquals(-1, coord3.line)
        assertEquals(-1, coord3.column)
    }

    @Test
    fun testGetLocationForCreatedFile() {
        val psiFile = myFixture.addFileToProject("test/MathSpec.hs", "module MathSpec where\n\n-- Line 3\nspec = undefined")
        val locator = CabalTestLocator()
        val locations = ReadAction.compute<MutableList<com.intellij.execution.Location<PsiElement>>, RuntimeException> {
            locator.getLocation(
                "file",
                "test/MathSpec.hs:3:1",
                myFixture.project,
                GlobalSearchScope.projectScope(myFixture.project)
            )
        }

        ReadAction.compute<Unit, RuntimeException> {
            assertEquals(1, locations.size)
            val location = locations.first()
            assertNotNull(location.psiElement)
            assertEquals(psiFile.virtualFile, location.psiElement.containingFile.virtualFile)
            Unit
        }
    }
}
